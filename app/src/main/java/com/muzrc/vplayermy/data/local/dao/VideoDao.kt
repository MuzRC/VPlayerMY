package com.muzrc.vplayermy.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.muzrc.vplayermy.data.local.entity.HiddenFolderEntity
import com.muzrc.vplayermy.data.local.entity.VideoProgressEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoProgressDao {

    @Query("SELECT * FROM video_progress ORDER BY lastPlayedAt DESC")
    fun observeAll(): Flow<List<VideoProgressEntity>>

    @Query(
        "SELECT * FROM video_progress " +
            "WHERE isWatched = 0 AND positionMs > 1000 " +
            "ORDER BY lastPlayedAt DESC LIMIT 1"
    )
    fun observeLatestUnfinished(): Flow<VideoProgressEntity?>

    @Query("SELECT * FROM video_progress WHERE uri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): VideoProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(entity: VideoProgressEntity)

    @Query("DELETE FROM video_progress WHERE uri = :uri")
    suspend fun deleteByUri(uri: String)

    @Query("DELETE FROM video_progress")
    suspend fun deleteAll()
}

@Dao
interface HiddenFolderDao {

    @Query("SELECT * FROM hidden_folders ORDER BY folderName ASC")
    fun observeAll(): Flow<List<HiddenFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun hideFolder(entity: HiddenFolderEntity)

    @Query("DELETE FROM hidden_folders WHERE folderId = :folderId")
    suspend fun unhideFolder(folderId: String)

    @Query("DELETE FROM hidden_folders")
    suspend fun unhideAll()
}
