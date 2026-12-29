package com.muzrc.vplayermy.data.model

data class VideoItem(
    val id: Long,
    val uri: String,
    val displayName: String,
    val title: String,
    val folderId: String,
    val folderName: String,
    val folderPath: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateModifiedMs: Long,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val container: String,
    val resumePositionMs: Long = 0L,
    val isWatched: Boolean = false,
    val lastPlayedAt: Long = 0L,
    val isNew: Boolean = false
) {
    val progressFraction: Float
        get() = if (durationMs > 0L && resumePositionMs > 0L && !isWatched) {
            (resumePositionMs.toFloat() / durationMs.toFloat()).coerceIn(0.02f, 0.99f)
        } else {
            0f
        }

    val hasResumeProgress: Boolean
        get() = !isWatched && resumePositionMs > 1000L && (durationMs <= 0L || resumePositionMs < durationMs - 2000L)
}

data class VideoFolder(
    val id: String,
    val name: String,
    val path: String,
    val videoCount: Int,
    val totalDurationMs: Long,
    val totalSizeBytes: Long,
    val latestModifiedMs: Long,
    val previewUri: String?,
    val unwatchedCount: Int
)

enum class VideoSortOption(val key: String) {
    DATE_DESC("date_desc"),
    NAME_ASC("name_asc"),
    SIZE_DESC("size_desc"),
    DURATION_DESC("duration_desc");

    companion object {
        fun fromKey(key: String?): VideoSortOption =
            entries.firstOrNull { it.key == key } ?: DATE_DESC
    }
}

enum class FolderSortOption(val key: String) {
    NAME_ASC("name_asc"),
    DATE_DESC("date_desc"),
    SIZE_DESC("size_desc"),
    COUNT_DESC("count_desc");

    companion object {
        fun fromKey(key: String?): FolderSortOption =
            entries.firstOrNull { it.key == key } ?: NAME_ASC
    }
}

enum class MediaPermissionState {
    GRANTED,
    PARTIAL,
    DENIED
}
