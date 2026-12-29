package com.muzrc.vplayermy.core.diagnostics

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class CodecSupportEntry(
    val displayName: String,
    val mimeType: String,
    val hasHardwareDecoder: Boolean,
    val hardwareDecoderNames: List<String>,
    val softwareDecoderNames: List<String>
)

data class DeviceDecoderReport(
    val ffmpegExtensionAvailable: Boolean,
    val media3VersionLabel: String,
    val totalHwVideoDecoders: Int,
    val totalSwVideoDecoders: Int,
    val totalAudioDecoders: Int,
    val keyVideoCodecs: List<CodecSupportEntry>
)

object HardwareDecoderDiagnostics {

    private val KEY_VIDEO_CODECS = listOf(
        "H.264 / AVC" to "video/avc",
        "H.265 / HEVC" to "video/hevc",
        "VP9" to "video/x-vnd.on2.vp9",
        "AV1" to "video/av01",
        "VP8" to "video/x-vnd.on2.vp8",
        "MPEG-4" to "video/mp4v-es"
    )

    suspend fun inspectDeviceDecoders(): DeviceDecoderReport = withContext(Dispatchers.IO) {
        val ffmpegAvailable = runCatching {
            Class.forName("io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory")
            true
        }.getOrDefault(false)

        val codecInfos = runCatching {
            MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos.toList()
        }.getOrDefault(emptyList())

        val hwVideoSet = linkedSetOf<String>()
        val swVideoSet = linkedSetOf<String>()
        val audioDecoderSet = linkedSetOf<String>()

        val hwByMime = mutableMapOf<String, MutableList<String>>()
        val swByMime = mutableMapOf<String, MutableList<String>>()

        for (info in codecInfos) {
            if (info.isEncoder) continue
            val isHw = isHardwareCodec(info)
            for (type in info.supportedTypes) {
                val mime = type.lowercase(Locale.US)
                if (mime.startsWith("video/")) {
                    if (isHw) {
                        hwVideoSet.add(info.name)
                        hwByMime.getOrPut(mime) { mutableListOf() }.add(info.name)
                    } else {
                        swVideoSet.add(info.name)
                        swByMime.getOrPut(mime) { mutableListOf() }.add(info.name)
                    }
                } else if (mime.startsWith("audio/")) {
                    audioDecoderSet.add(info.name)
                }
            }
        }

        val entries = KEY_VIDEO_CODECS.map { (label, mime) ->
            val hwList = hwByMime[mime]?.distinct().orEmpty()
            val swList = swByMime[mime]?.distinct().orEmpty()
            CodecSupportEntry(
                displayName = label,
                mimeType = mime,
                hasHardwareDecoder = hwList.isNotEmpty(),
                hardwareDecoderNames = hwList,
                softwareDecoderNames = swList
            )
        }

        DeviceDecoderReport(
            ffmpegExtensionAvailable = ffmpegAvailable,
            media3VersionLabel = "Media3 1.7.1 + NextLib FFmpeg 1.7.1-0.9.0",
            totalHwVideoDecoders = hwVideoSet.size,
            totalSwVideoDecoders = swVideoSet.size,
            totalAudioDecoders = audioDecoderSet.size,
            keyVideoCodecs = entries
        )
    }

    private fun isHardwareCodec(info: MediaCodecInfo): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return info.isHardwareAccelerated && !info.isSoftwareOnly
        }
        val lower = info.name.lowercase(Locale.US)
        return !lower.startsWith("omx.google.") &&
            !lower.startsWith("c2.android.") &&
            !lower.contains(".sw.") &&
            !lower.contains("software")
    }
}
