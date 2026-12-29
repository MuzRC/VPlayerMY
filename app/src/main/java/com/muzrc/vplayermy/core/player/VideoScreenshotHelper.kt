package com.muzrc.vplayermy.core.player

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.muzrc.vplayermy.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

data class SavedScreenshot(
    val uri: Uri,
    val fileName: String,
    val zoomScale: Float
)

sealed class ScreenshotResult {
    data class Success(val screenshot: SavedScreenshot) : ScreenshotResult()
    data class Failure(val reason: String) : ScreenshotResult()
}

@OptIn(UnstableApi::class)
object VideoScreenshotHelper {

    private const val GALLERY_FOLDER = "VPlayerMY"
    private const val MAX_CAPTURE_DIMENSION = 2560

    /**
     * Menangkap bingkai video semasa daripada SurfaceView (melalui PixelCopy API 26+)
     * atau TextureView, memotong tepat kepada kawasan yang sedang dizum/dipan,
     * dan menyimpan sebagai PNG ke Pictures/VPlayerMY pada thread IO.
     */
    suspend fun captureAndSave(
        context: Context,
        playerView: PlayerView,
        videoTitle: String,
        positionMs: Long,
        nativeVideoWidth: Int,
        nativeVideoHeight: Int,
        zoomScale: Float,
        panX: Float,
        panY: Float
    ): ScreenshotResult {
        val videoSurfaceView = playerView.videoSurfaceView
            ?: return ScreenshotResult.Failure("Video surface unavailable")

        val surfW = videoSurfaceView.width
        val surfH = videoSurfaceView.height
        val contW = playerView.width.takeIf { it > 0 } ?: surfW
        val contH = playerView.height.takeIf { it > 0 } ?: surfH

        if (surfW <= 0 || surfH <= 0) {
            return ScreenshotResult.Failure("Video surface not laid out")
        }

        val (captureW, captureH) = computeCaptureDimensions(
            nativeWidth = nativeVideoWidth,
            nativeHeight = nativeVideoHeight,
            surfaceWidth = surfW,
            surfaceHeight = surfH
        )

        val fullBitmap: Bitmap = when (videoSurfaceView) {
            is SurfaceView -> {
                if (!videoSurfaceView.holder.surface.isValid) {
                    return ScreenshotResult.Failure("Surface not ready")
                }
                val targetBitmap = try {
                    Bitmap.createBitmap(captureW, captureH, Bitmap.Config.ARGB_8888)
                } catch (_: OutOfMemoryError) {
                    return ScreenshotResult.Failure("Out of memory")
                }
                val copyCode = requestSurfacePixelCopy(videoSurfaceView, targetBitmap)
                if (copyCode != PixelCopy.SUCCESS) {
                    targetBitmap.recycle()
                    return ScreenshotResult.Failure("PixelCopy error ($copyCode)")
                }
                targetBitmap
            }
            is TextureView -> {
                videoSurfaceView.getBitmap(captureW, captureH)
                    ?: return ScreenshotResult.Failure("TextureView capture failed")
            }
            else -> return ScreenshotResult.Failure("Unsupported video view")
        }

        return withContext(Dispatchers.IO) {
            var croppedBitmap: Bitmap? = null
            try {
                val outputBitmap = cropToVisibleZoomArea(
                    source = fullBitmap,
                    surfaceWidth = surfW.toFloat(),
                    surfaceHeight = surfH.toFloat(),
                    containerWidth = contW.toFloat(),
                    containerHeight = contH.toFloat(),
                    zoom = zoomScale,
                    panX = panX,
                    panY = panY
                )
                if (outputBitmap !== fullBitmap) {
                    croppedBitmap = outputBitmap
                }

                val fileName = buildFileName(videoTitle, positionMs, zoomScale)
                val savedUri = savePngToGallery(context, outputBitmap, fileName)
                    ?: return@withContext ScreenshotResult.Failure("Failed to write PNG file")

                ScreenshotResult.Success(
                    SavedScreenshot(
                        uri = savedUri,
                        fileName = fileName,
                        zoomScale = zoomScale
                    )
                )
            } catch (e: Exception) {
                ScreenshotResult.Failure(e.localizedMessage ?: "Screenshot failed")
            } finally {
                croppedBitmap?.let { if (!it.isRecycled) it.recycle() }
                if (!fullBitmap.isRecycled) fullBitmap.recycle()
            }
        }
    }

    fun shareScreenshot(
        context: Context,
        uri: Uri,
        chooserTitle: String
    ): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun requestSurfacePixelCopy(
        surfaceView: SurfaceView,
        destBitmap: Bitmap
    ): Int = suspendCancellableCoroutine { cont ->
        try {
            PixelCopy.request(
                surfaceView,
                destBitmap,
                { resultCode ->
                    if (cont.isActive) {
                        cont.resume(resultCode)
                    }
                },
                Handler(Looper.getMainLooper())
            )
        } catch (_: Exception) {
            if (cont.isActive) {
                cont.resume(PixelCopy.ERROR_UNKNOWN)
            }
        }
    }

    private fun computeCaptureDimensions(
        nativeWidth: Int,
        nativeHeight: Int,
        surfaceWidth: Int,
        surfaceHeight: Int
    ): Pair<Int, Int> {
        var w = if (nativeWidth > 0 && nativeHeight > 0) nativeWidth else surfaceWidth
        var h = if (nativeWidth > 0 && nativeHeight > 0) nativeHeight else surfaceHeight
        val maxSide = maxOf(w, h)
        if (maxSide > MAX_CAPTURE_DIMENSION) {
            val scale = MAX_CAPTURE_DIMENSION.toFloat() / maxSide.toFloat()
            w = (w * scale).roundToInt().coerceAtLeast(1)
            h = (h * scale).roundToInt().coerceAtLeast(1)
        }
        return w.coerceAtLeast(1) to h.coerceAtLeast(1)
    }

    private fun cropToVisibleZoomArea(
        source: Bitmap,
        surfaceWidth: Float,
        surfaceHeight: Float,
        containerWidth: Float,
        containerHeight: Float,
        zoom: Float,
        panX: Float,
        panY: Float
    ): Bitmap {
        val safeZoom = zoom.coerceIn(PlayerEngineHelper.MIN_ZOOM, PlayerEngineHelper.MAX_ZOOM)
        if (safeZoom <= PlayerEngineHelper.MIN_ZOOM + 0.02f &&
            surfaceWidth <= containerWidth + 1f &&
            surfaceHeight <= containerHeight + 1f
        ) {
            return source
        }

        val halfSw = surfaceWidth / 2f
        val halfSh = surfaceHeight / 2f
        val halfCw = containerWidth / 2f
        val halfCh = containerHeight / 2f

        val srcLeft = (halfSw - (halfCw + panX) / safeZoom).coerceIn(0f, surfaceWidth)
        val srcRight = (halfSw + (halfCw - panX) / safeZoom).coerceIn(0f, surfaceWidth)
        val srcTop = (halfSh - (halfCh + panY) / safeZoom).coerceIn(0f, surfaceHeight)
        val srcBottom = (halfSh + (halfCh - panY) / safeZoom).coerceIn(0f, surfaceHeight)

        val bmpW = source.width
        val bmpH = source.height
        val left = ((srcLeft / surfaceWidth) * bmpW).roundToInt().coerceIn(0, bmpW - 1)
        val top = ((srcTop / surfaceHeight) * bmpH).roundToInt().coerceIn(0, bmpH - 1)
        val right = ((srcRight / surfaceWidth) * bmpW).roundToInt().coerceIn(left + 1, bmpW)
        val bottom = ((srcBottom / surfaceHeight) * bmpH).roundToInt().coerceIn(top + 1, bmpH)

        val cropW = right - left
        val cropH = bottom - top
        if (left == 0 && top == 0 && cropW == bmpW && cropH == bmpH) {
            return source
        }
        return Bitmap.createBitmap(source, left, top, cropW, cropH)
    }

    private fun buildFileName(title: String, positionMs: Long, zoomScale: Float): String {
        val cleanTitle = title
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .take(28)
            .ifBlank { "Video" }

        val totalSec = (positionMs.coerceAtLeast(0L)) / 1000L
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        val timeTag = String.format(Locale.US, "%02dm%02ds", mins, secs)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val zoomTag = if (zoomScale > PlayerEngineHelper.MIN_ZOOM + 0.02f) {
            "_" + String.format(Locale.US, "%.1fx", zoomScale).replace('.', 'p')
        } else {
            ""
        }
        return "VPlayerMY_${cleanTitle}_${timeTag}${zoomTag}_${stamp}.png"
    }

    private fun savePngToGallery(context: Context, bitmap: Bitmap, fileName: String): Uri? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/$GALLERY_FOLDER"
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return null
            return try {
                resolver.openOutputStream(uri)?.use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        throw IllegalStateException("PNG compression failed")
                    }
                } ?: throw IllegalStateException("Output stream null")

                val doneValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
                uri
            } catch (_: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                null
            }
        }

        // Android 8 & 9 (API 26-28)
        val hasWritePerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED

        val targetDir = if (hasWritePerm) {
            @Suppress("DEPRECATION")
            val pics = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            File(pics, GALLERY_FOLDER)
        } else {
            // Sandaran dalaman yang sudah diliputi oleh res/xml/file_paths.xml (internal_files)
            File(context.filesDir, "screenshots")
        }

        if (!targetDir.exists()) {
            targetDir.mkdirs()
        }
        val outFile = File(targetDir, fileName)
        FileOutputStream(outFile).use { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                return null
            }
            out.flush()
        }

        if (hasWritePerm) {
            MediaScannerConnection.scanFile(
                context,
                arrayOf(outFile.absolutePath),
                arrayOf("image/png"),
                null
            )
        }

        return FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            outFile
        )
    }
}
