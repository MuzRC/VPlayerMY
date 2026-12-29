package com.muzrc.vplayermy.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "video_progress")
data class VideoProgressEntity(
    @PrimaryKey
    val uri: String,
    val title: String,
    val folderId: String,
    val folderName: String,
    val positionMs: Long,
    val durationMs: Long,
    val isWatched: Boolean,
    val lastPlayedAt: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val container: String
)

@Entity(tableName = "hidden_folders")
data class HiddenFolderEntity(
    @PrimaryKey
    val folderId: String,
    val folderName: String,
    val hiddenAt: Long
)
