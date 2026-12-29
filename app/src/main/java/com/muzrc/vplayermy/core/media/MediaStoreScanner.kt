package com.muzrc.vplayermy.core.media

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.muzrc.vplayermy.data.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

sealed class DeleteVideoResult {
    data object Deleted : DeleteVideoResult()
    data class NeedsConfirmation(val intentSender: IntentSender) : DeleteVideoResult()
    data class Failed(val reason: String) : DeleteVideoResult()
}

object MediaStoreScanner {

    suspend fun scanVideos(context: Context): List<VideoItem> = withContext(Dispatchers.IO) {
        val result = mutableListOf<VideoItem>()
        val contentResolver = context.contentResolver
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projectionList = mutableListOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.BUCKET_ID,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projectionList.add(MediaStore.Video.Media.RELATIVE_PATH)
        } else {
            @Suppress("DEPRECATION")
            projectionList.add(MediaStore.Video.Media.DATA)
        }

        val sortOrder = "${MediaStore.Video.Media.DATE_MODIFIED} DESC"

        contentResolver.query(
            collection,
            projectionList.toTypedArray(),
            null,
            null,
            sortOrder
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndex(MediaStore.Video.Media._ID)
            val displayNameIdx = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
            val titleIdx = cursor.getColumnIndex(MediaStore.Video.Media.TITLE)
            val durationIdx = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
            val sizeIdx = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
            val dateModIdx = cursor.getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED)
            val dateAddedIdx = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
            val widthIdx = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
            val heightIdx = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
            val mimeIdx = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
            val bucketIdIdx = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_ID)
            val bucketNameIdx = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            val relPathIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
            } else -1
            @Suppress("DEPRECATION")
            val dataIdx = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Video.Media.DATA)
            } else -1

            while (cursor.moveToNext()) {
                if (idIdx < 0) continue
                val id = cursor.getLong(idIdx)
                val uri = ContentUris.withAppendedId(collection, id)
                val displayName = cursor.safeString(displayNameIdx).ifBlank {
                    cursor.safeString(titleIdx).ifBlank { "Video_$id" }
                }
                val title = stripExtension(displayName)
                val durationMs = cursor.safeLong(durationIdx).coerceAtLeast(0L)
                val sizeBytes = cursor.safeLong(sizeIdx).coerceAtLeast(0L)
                val rawDateMod = cursor.safeLong(dateModIdx)
                val rawDateAdded = cursor.safeLong(dateAddedIdx)
                val dateModifiedMs = (if (rawDateMod > 0L) rawDateMod else rawDateAdded) * 1000L
                val width = cursor.safeInt(widthIdx).coerceAtLeast(0)
                val height = cursor.safeInt(heightIdx).coerceAtLeast(0)
                val mimeType = cursor.safeString(mimeIdx).ifBlank { "video/*" }

                val folderPath = when {
                    relPathIdx >= 0 -> cursor.safeString(relPathIdx).trimEnd('/')
                    dataIdx >= 0 -> File(cursor.safeString(dataIdx)).parent.orEmpty()
                    else -> ""
                }
                val rawBucketName = cursor.safeString(bucketNameIdx)
                val folderName = rawBucketName.ifBlank {
                    folderPath.substringAfterLast('/').ifBlank { "Internal" }
                }
                val rawBucketId = cursor.safeString(bucketIdIdx)
                val folderId = rawBucketId.ifBlank {
                    if (folderPath.isNotBlank()) folderPath.hashCode().toString() else folderName
                }

                val container = FormatUtils.extractContainer(displayName, mimeType)

                result.add(
                    VideoItem(
                        id = id,
                        uri = uri.toString(),
                        displayName = displayName,
                        title = title,
                        folderId = folderId,
                        folderName = folderName,
                        folderPath = folderPath,
                        durationMs = durationMs,
                        sizeBytes = sizeBytes,
                        dateModifiedMs = dateModifiedMs,
                        width = width,
                        height = height,
                        mimeType = mimeType,
                        container = container,
                        isNew = FormatUtils.isVideoNew(dateModifiedMs)
                    )
                )
            }
        }
        result
    }

    suspend fun querySingleVideo(context: Context, uri: Uri): VideoItem = withContext(Dispatchers.IO) {
        var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Video"
        var sizeBytes = 0L
        val mimeType = context.contentResolver.getType(uri) ?: "video/*"

        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        val queriedName = cursor.getString(nameIdx)
                        if (!queriedName.isNullOrBlank()) displayName = queriedName
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                    }
                }
            }
        }

        var durationMs = 0L
        var width = 0
        var height = 0
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        } catch (_: Exception) {
            // Sesetengah format luar (contoh: MKV/FLV khas) akan dikendalikan FFmpeg dalam Fasa 3
        } finally {
            runCatching { retriever.release() }
        }

        VideoItem(
            id = uri.toString().hashCode().toLong(),
            uri = uri.toString(),
            displayName = displayName,
            title = stripExtension(displayName),
            folderId = "external_saf",
            folderName = "SAF / External",
            folderPath = "",
            durationMs = durationMs,
            sizeBytes = sizeBytes,
            dateModifiedMs = System.currentTimeMillis(),
            width = width,
            height = height,
            mimeType = mimeType,
            container = FormatUtils.extractContainer(displayName, mimeType)
        )
    }

    fun deleteVideo(context: Context, uriString: String): DeleteVideoResult {
        val uri = Uri.parse(uriString)
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val pendingIntent = MediaStore.createDeleteRequest(
                    context.contentResolver,
                    listOf(uri)
                )
                DeleteVideoResult.NeedsConfirmation(pendingIntent.intentSender)
            } else {
                val rows = context.contentResolver.delete(uri, null, null)
                if (rows > 0) {
                    DeleteVideoResult.Deleted
                } else {
                    DeleteVideoResult.Failed("0 rows deleted")
                }
            }
        } catch (e: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                DeleteVideoResult.NeedsConfirmation(e.userAction.actionIntent.intentSender)
            } else {
                DeleteVideoResult.Failed(e.localizedMessage ?: "Permission denied")
            }
        } catch (e: Exception) {
            DeleteVideoResult.Failed(e.localizedMessage ?: "Unknown error")
        }
    }

    fun shareVideo(
        context: Context,
        uriString: String,
        mimeType: String,
        chooserTitle: String
    ): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType.ifBlank { "video/*" }
                putExtra(Intent.EXTRA_STREAM, Uri.parse(uriString))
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

    private fun stripExtension(name: String): String {
        val dot = name.lastIndexOf('.')
        return if (dot > 0) name.substring(0, dot) else name
    }

    private fun android.database.Cursor.safeString(index: Int): String =
        if (index >= 0 && !isNull(index)) getString(index).orEmpty() else ""

    private fun android.database.Cursor.safeLong(index: Int): Long =
        if (index >= 0 && !isNull(index)) getLong(index) else 0L

    private fun android.database.Cursor.safeInt(index: Int): Int =
        if (index >= 0 && !isNull(index)) getInt(index) else 0
}
