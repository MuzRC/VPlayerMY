package com.muzrc.vplayermy.core.player

import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.media.MediaCodecList
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Rational
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import com.muzrc.vplayermy.core.prefs.DecoderPreference
import com.muzrc.vplayermy.core.prefs.SubtitleBgStyle
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import java.util.Locale

enum class AspectMode(val resizeMode: Int) {
    FIT(AspectRatioFrameLayout.RESIZE_MODE_FIT),
    FILL(AspectRatioFrameLayout.RESIZE_MODE_FILL),
    ZOOM(AspectRatioFrameLayout.RESIZE_MODE_ZOOM);

    fun next(): AspectMode {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }
}

enum class OrientationMode(val requestedOrientation: Int) {
    AUTO(ActivityInfo.SCREEN_ORIENTATION_SENSOR),
    LANDSCAPE(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE),
    PORTRAIT(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT);

    fun next(): OrientationMode {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }
}

data class PlaybackTrackInfo(
    val groupIndex: Int,
    val trackIndex: Int,
    val trackType: Int,
    val displayLabel: String,
    val detail: String,
    val isSelected: Boolean,
    val isSupported: Boolean
)

data class ExternalSubtitle(
    val uri: Uri,
    val displayName: String,
    val mimeType: String
)

data class DecoderRuntimeInfo(
    val videoDecoderName: String = "",
    val isVideoSoftware: Boolean = false,
    val audioDecoderName: String = "",
    val isAudioSoftware: Boolean = false,
    val videoFormatSummary: String = "",
    val audioFormatSummary: String = "",
    val videoWidth: Int = 0,
    val videoHeight: Int = 0
) {
    val activeVideoKnown: Boolean get() = videoDecoderName.isNotBlank()
    val badgeIsSw: Boolean get() = if (activeVideoKnown) isVideoSoftware else isAudioSoftware
    val hasAnyDecoder: Boolean get() = videoDecoderName.isNotBlank() || audioDecoderName.isNotBlank()
}

@OptIn(UnstableApi::class)
object PlayerEngineHelper {

    val PLAYBACK_SPEEDS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
    val ZOOM_STEPS = listOf(1.0f, 1.5f, 2.0f, 3.0f, 4.0f)
    const val MIN_ZOOM = 1.0f
    const val MAX_ZOOM = 4.0f

    fun createRenderersFactory(
        context: Context,
        decoderPreference: DecoderPreference
    ): RenderersFactory {
        val extensionMode = when (decoderPreference) {
            DecoderPreference.AUTO_HW_FIRST -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
            DecoderPreference.FORCE_SW -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
        }
        val delegate = NextRenderersFactory(context).apply {
            setExtensionRendererMode(extensionMode)
            setEnableDecoderFallback(true)
        }
        return RenderersFactory {
            eventHandler,
            videoRendererEventListener,
            audioRendererEventListener,
            textRendererOutput,
            metadataRendererOutput ->
            val baseRenderers = delegate.createRenderers(
                eventHandler,
                videoRendererEventListener,
                audioRendererEventListener,
                textRendererOutput,
                metadataRendererOutput
            )
            val mjpegRenderer: Renderer = MjpegVideoRenderer(eventHandler, videoRendererEventListener)
            // Dalam mod Auto (HW Dahulu), letakkan MjpegVideoRenderer di hadapan supaya trek
            // video/mjpeg dashcam tidak dirampas oleh MediaCodec yang kaku, manakala codec lain
            // (AVC/HEVC/VP9/AV1) tetap melalui laluan HW seperti biasa.
            if (decoderPreference == DecoderPreference.AUTO_HW_FIRST) {
                arrayOf<Renderer>(mjpegRenderer) + baseRenderers
            } else {
                baseRenderers + mjpegRenderer
            }
        }
    }

    fun isDecoderSoftware(decoderName: String): Boolean {
        val lower = decoderName.lowercase(Locale.US)
        if (lower.isBlank()) return false
        if (lower.contains("ffmpeg") ||
            lower.contains("mjpeg") ||
            lower.contains("dav1d") ||
            lower.contains("libvpx") ||
            lower.contains("libopus")
        ) {
            return true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val match = runCatching {
                MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos
                    .firstOrNull { it.name.equals(decoderName, ignoreCase = true) }
            }.getOrNull()
            if (match != null) {
                return match.isSoftwareOnly || !match.isHardwareAccelerated
            }
        }
        return lower.startsWith("omx.google.") ||
            lower.startsWith("c2.android.") ||
            lower.contains(".sw.") ||
            lower.contains("software")
    }

    fun buildVideoFormatSummary(format: Format): String {
        val parts = mutableListOf<String>()
        if (format.width > 0 && format.height > 0) {
            parts.add("${format.width}×${format.height}")
        }
        val mime = format.sampleMimeType
        if (!mime.isNullOrBlank()) {
            parts.add(mime.substringAfter('/').uppercase(Locale.US))
        }
        if (!format.codecs.isNullOrBlank()) {
            parts.add(format.codecs!!)
        }
        if (format.frameRate > 0f) {
            parts.add(String.format(Locale.US, "%.0f fps", format.frameRate))
        }
        if (format.bitrate > 0) {
            val mbps = format.bitrate / 1_000_000f
            parts.add(String.format(Locale.US, "%.1f Mbps", mbps))
        }
        return parts.joinToString(" • ")
    }

    fun buildAudioFormatSummary(format: Format): String {
        val parts = mutableListOf<String>()
        val mime = format.sampleMimeType
        if (!mime.isNullOrBlank()) {
            val codecName = if (mime.equals(MimeTypes.AUDIO_RAW, ignoreCase = true)) {
                "PCM"
            } else {
                mime.substringAfter('/').uppercase(Locale.US)
            }
            parts.add(codecName)
        }
        if (format.channelCount > 0) {
            val ch = when (format.channelCount) {
                1 -> "Mono"
                2 -> "Stereo"
                6 -> "5.1"
                8 -> "7.1"
                else -> "${format.channelCount}ch"
            }
            parts.add(ch)
        }
        if (format.sampleRate > 0) {
            val khz = format.sampleRate / 1000f
            parts.add(String.format(Locale.US, "%.1f kHz", khz))
        }
        if (!format.language.isNullOrBlank() && format.language != "und") {
            parts.add(Locale(format.language!!).displayLanguage.replaceFirstChar { it.uppercase() })
        }
        return parts.joinToString(" • ")
    }

    fun extractTracks(
        tracks: Tracks,
        trackType: Int,
        defaultNameBuilder: (Int) -> String
    ): List<PlaybackTrackInfo> {
        val items = mutableListOf<PlaybackTrackInfo>()
        var counter = 1
        tracks.groups.forEachIndexed { groupIndex, group ->
            if (group.type != trackType) return@forEachIndexed
            for (trackIndex in 0 until group.length) {
                val format = group.getTrackFormat(trackIndex)
                val label = when {
                    !format.label.isNullOrBlank() -> format.label!!
                    !format.language.isNullOrBlank() && format.language != "und" ->
                        Locale(format.language!!).displayLanguage.replaceFirstChar { it.uppercase() }
                    else -> defaultNameBuilder(counter)
                }
                val detail = when (trackType) {
                    C.TRACK_TYPE_AUDIO -> buildAudioFormatSummary(format)
                    C.TRACK_TYPE_TEXT -> format.sampleMimeType?.substringAfter('/')?.uppercase(Locale.US).orEmpty()
                    else -> ""
                }
                items.add(
                    PlaybackTrackInfo(
                        groupIndex = groupIndex,
                        trackIndex = trackIndex,
                        trackType = trackType,
                        displayLabel = label,
                        detail = detail,
                        isSelected = group.isTrackSelected(trackIndex),
                        isSupported = group.isTrackSupported(trackIndex)
                    )
                )
                counter++
            }
        }
        return items
    }

    fun buildCaptionStyle(bgStyle: SubtitleBgStyle): CaptionStyleCompat {
        return when (bgStyle) {
            SubtitleBgStyle.TRANSPARENT -> CaptionStyleCompat(
                Color.WHITE,
                Color.TRANSPARENT,
                Color.TRANSPARENT,
                CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                Color.BLACK,
                null
            )
            SubtitleBgStyle.SEMI_DARK -> CaptionStyleCompat(
                Color.WHITE,
                Color.argb(165, 0, 0, 0),
                Color.TRANSPARENT,
                CaptionStyleCompat.EDGE_TYPE_NONE,
                Color.TRANSPARENT,
                null
            )
            SubtitleBgStyle.DROP_SHADOW -> CaptionStyleCompat(
                Color.WHITE,
                Color.TRANSPARENT,
                Color.TRANSPARENT,
                CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                Color.argb(230, 0, 0, 0),
                null
            )
        }
    }

    fun resolveExternalSubtitle(context: Context, uri: Uri): ExternalSubtitle? {
        var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "subtitle"
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val queried = cursor.getString(idx)
                        if (!queried.isNullOrBlank()) displayName = queried
                    }
                }
            }
        }
        val lowerName = displayName.lowercase(Locale.US)
        val systemMime = context.contentResolver.getType(uri).orEmpty().lowercase(Locale.US)
        val resolvedMime = when {
            lowerName.endsWith(".srt") || systemMime.contains("subrip") || systemMime.endsWith("/srt") ->
                MimeTypes.APPLICATION_SUBRIP
            lowerName.endsWith(".vtt") || systemMime.contains("vtt") ->
                MimeTypes.TEXT_VTT
            lowerName.endsWith(".ass") || lowerName.endsWith(".ssa") ->
                MimeTypes.TEXT_SSA
            else -> return null
        }
        return ExternalSubtitle(
            uri = uri,
            displayName = displayName,
            mimeType = resolvedMime
        )
    }

    fun computePipAspectRatio(width: Int, height: Int): Rational {
        if (width <= 0 || height <= 0) return Rational(16, 9)
        val raw = width.toFloat() / height.toFloat()
        return when {
            raw < 0.42f -> Rational(42, 100)
            raw > 2.38f -> Rational(238, 100)
            else -> Rational(width, height)
        }
    }

    fun formatSpeedLabel(speed: Float): String {
        return if (speed % 1f == 0f) {
            String.format(Locale.US, "%.1fx", speed)
        } else {
            val formatted = String.format(Locale.US, "%.2f", speed).trimEnd('0')
            "${formatted}x"
        }
    }

    fun formatZoomLabel(zoom: Float): String {
        return String.format(Locale.US, "%.1fx", zoom.coerceIn(MIN_ZOOM, MAX_ZOOM))
    }

    fun nextZoomStep(currentZoom: Float): Float {
        return ZOOM_STEPS.firstOrNull { it > currentZoom + 0.05f } ?: MIN_ZOOM
    }
}
