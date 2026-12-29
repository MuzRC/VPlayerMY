package com.muzrc.vplayermy.core.media

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object FormatUtils {

    private val sizeDecimal = DecimalFormat("#,##0.#")
    private val sevenDaysMs = TimeUnit.DAYS.toMillis(7)

    fun formatDuration(durationMs: Long): String {
        val safeMs = durationMs.coerceAtLeast(0L)
        val totalSeconds = safeMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatRemainingTime(positionMs: Long, durationMs: Long): String {
        if (durationMs <= 0L) return formatDuration(positionMs)
        val remaining = (durationMs - positionMs).coerceAtLeast(0L)
        return formatDuration(remaining)
    }

    fun formatFileSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        if (safe < 1024L) return "$safe B"
        val kb = safe / 1024.0
        if (kb < 1024.0) return "${sizeDecimal.format(kb)} KB"
        val mb = kb / 1024.0
        if (mb < 1024.0) return "${sizeDecimal.format(mb)} MB"
        val gb = mb / 1024.0
        return "${sizeDecimal.format(gb)} GB"
    }

    fun formatResolution(width: Int, height: Int): String {
        if (width <= 0 || height <= 0) return ""
        val shortSide = minOf(width, height)
        val longSide = maxOf(width, height)
        return when {
            shortSide >= 2160 || longSide >= 3840 -> "4K"
            shortSide >= 1440 || longSide >= 2560 -> "1440p"
            shortSide >= 1080 || longSide >= 1900 -> "1080p"
            shortSide >= 720 || longSide >= 1260 -> "720p"
            shortSide >= 480 || longSide >= 840 -> "480p"
            shortSide >= 360 -> "360p"
            else -> "${width}x${height}"
        }
    }

    fun extractContainer(displayName: String, mimeType: String): String {
        val dotIndex = displayName.lastIndexOf('.')
        if (dotIndex != -1 && dotIndex < displayName.length - 1) {
            val ext = displayName.substring(dotIndex + 1).trim().uppercase(Locale.US)
            if (ext.length in 2..5) {
                return ext
            }
        }
        return when {
            mimeType.contains("matroska", ignoreCase = true) -> "MKV"
            mimeType.contains("mp4", ignoreCase = true) -> "MP4"
            mimeType.contains("webm", ignoreCase = true) -> "WEBM"
            mimeType.contains("avi", ignoreCase = true) || mimeType.contains("msvideo", ignoreCase = true) -> "AVI"
            mimeType.contains("flv", ignoreCase = true) -> "FLV"
            mimeType.contains("quicktime", ignoreCase = true) -> "MOV"
            mimeType.contains("3gpp", ignoreCase = true) -> "3GP"
            mimeType.contains("mp2t", ignoreCase = true) -> "TS"
            else -> "VIDEO"
        }
    }

    fun formatDateShort(timestampMs: Long): String {
        if (timestampMs <= 0L) return "-"
        val formatter = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        return formatter.format(Date(timestampMs))
    }

    fun isVideoNew(dateModifiedMs: Long): Boolean {
        if (dateModifiedMs <= 0L) return false
        val age = System.currentTimeMillis() - dateModifiedMs
        return age in 0..sevenDaysMs
    }

    fun buildMetaLine(width: Int, height: Int, container: String, sizeBytes: Long): String {
        val parts = mutableListOf<String>()
        val res = formatResolution(width, height)
        if (res.isNotEmpty()) parts.add(res)
        if (container.isNotEmpty()) parts.add(container)
        if (sizeBytes > 0L) parts.add(formatFileSize(sizeBytes))
        return parts.joinToString(" • ")
    }
}
