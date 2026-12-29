package com.muzrc.vplayermy.data.repository

import android.content.Context
import com.muzrc.vplayermy.VPlayerApp
import com.muzrc.vplayermy.core.media.MediaPermissionHelper
import com.muzrc.vplayermy.core.media.MediaStoreScanner
import com.muzrc.vplayermy.data.local.dao.HiddenFolderDao
import com.muzrc.vplayermy.data.local.dao.VideoProgressDao
import com.muzrc.vplayermy.data.local.entity.HiddenFolderEntity
import com.muzrc.vplayermy.data.local.entity.VideoProgressEntity
import com.muzrc.vplayermy.data.model.MediaPermissionState
import com.muzrc.vplayermy.data.model.VideoFolder
import com.muzrc.vplayermy.data.model.VideoItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class VideoRepository(
    private val context: Context,
    private val progressDao: VideoProgressDao,
    private val hiddenFolderDao: HiddenFolderDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val rawVideos = MutableStateFlow<List<VideoItem>>(emptyList())

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _scanError = MutableStateFlow<String?>(null)
    val scanError: StateFlow<String?> = _scanError.asStateFlow()

    val hiddenFolders: StateFlow<List<HiddenFolderEntity>> =
        hiddenFolderDao.observeAll().stateIn(scope, SharingStarted.Eagerly, emptyList())

    val allVideos: StateFlow<List<VideoItem>> = combine(
        rawVideos,
        progressDao.observeAll()
    ) { scanned, progressList ->
        val progressMap = progressList.associateBy { it.uri }
        scanned.map { video ->
            val p = progressMap[video.uri]
            if (p != null) {
                video.copy(
                    resumePositionMs = p.positionMs,
                    isWatched = p.isWatched,
                    lastPlayedAt = p.lastPlayedAt
                )
            } else {
                video
            }
        }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val visibleVideos: StateFlow<List<VideoItem>> = combine(
        allVideos,
        hiddenFolders
    ) { videos, hidden ->
        val hiddenIds = hidden.map { it.folderId }.toSet()
        videos.filterNot { it.folderId in hiddenIds }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val folders: StateFlow<List<VideoFolder>> = visibleVideos.combine(hiddenFolders) { videos, _ ->
        videos.groupBy { it.folderId }.map { (folderId, list) ->
            val sortedByNewest = list.sortedByDescending { it.dateModifiedMs }
            val representative = sortedByNewest.first()
            VideoFolder(
                id = folderId,
                name = representative.folderName,
                path = representative.folderPath,
                videoCount = list.size,
                totalDurationMs = list.sumOf { it.durationMs },
                totalSizeBytes = list.sumOf { it.sizeBytes },
                latestModifiedMs = representative.dateModifiedMs,
                previewUri = representative.uri,
                unwatchedCount = list.count { !it.isWatched }
            )
        }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val continueWatching: StateFlow<VideoItem?> = combine(
        progressDao.observeLatestUnfinished(),
        visibleVideos
    ) { latest, videos ->
        if (latest == null) return@combine null
        val match = videos.firstOrNull { it.uri == latest.uri }
        match ?: VideoItem(
            id = latest.uri.hashCode().toLong(),
            uri = latest.uri,
            displayName = latest.title,
            title = latest.title,
            folderId = latest.folderId,
            folderName = latest.folderName,
            folderPath = "",
            durationMs = latest.durationMs,
            sizeBytes = latest.sizeBytes,
            dateModifiedMs = latest.lastPlayedAt,
            width = latest.width,
            height = latest.height,
            mimeType = latest.mimeType,
            container = latest.container,
            resumePositionMs = latest.positionMs,
            isWatched = latest.isWatched,
            lastPlayedAt = latest.lastPlayedAt
        )
    }.stateIn(scope, SharingStarted.Eagerly, null)

    fun refreshVideos() {
        val permState = MediaPermissionHelper.checkPermissionState(context)
        if (permState == MediaPermissionState.DENIED) {
            rawVideos.value = emptyList()
            _isScanning.value = false
            return
        }
        scope.launch {
            _isScanning.value = true
            _scanError.value = null
            try {
                rawVideos.value = MediaStoreScanner.scanVideos(context)
            } catch (e: Exception) {
                _scanError.value = e.localizedMessage ?: "Scan failed"
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun clearScanError() {
        _scanError.value = null
    }

    suspend fun getProgress(uri: String): VideoProgressEntity? = progressDao.getByUri(uri)

    suspend fun saveProgress(video: VideoItem, positionMs: Long, isWatched: Boolean) {
        val safePos = if (isWatched) 0L else positionMs.coerceAtLeast(0L)
        progressDao.insertOrReplace(
            VideoProgressEntity(
                uri = video.uri,
                title = video.title,
                folderId = video.folderId,
                folderName = video.folderName,
                positionMs = safePos,
                durationMs = video.durationMs,
                isWatched = isWatched,
                lastPlayedAt = System.currentTimeMillis(),
                sizeBytes = video.sizeBytes,
                width = video.width,
                height = video.height,
                mimeType = video.mimeType,
                container = video.container
            )
        )
    }

    suspend fun toggleWatched(video: VideoItem) {
        saveProgress(
            video = video,
            positionMs = if (!video.isWatched) 0L else video.resumePositionMs,
            isWatched = !video.isWatched
        )
    }

    suspend fun removeProgressByUri(uri: String) {
        progressDao.deleteByUri(uri)
    }

    suspend fun hideFolder(folderId: String, folderName: String) {
        hiddenFolderDao.hideFolder(
            HiddenFolderEntity(
                folderId = folderId,
                folderName = folderName,
                hiddenAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun unhideFolder(folderId: String) {
        hiddenFolderDao.unhideFolder(folderId)
    }

    suspend fun unhideAllFolders() {
        hiddenFolderDao.unhideAll()
    }

    suspend fun getThumbnailCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        val cacheFolder = File(context.cacheDir, VPlayerApp.THUMBNAIL_CACHE_DIR)
        if (!cacheFolder.exists()) return@withContext 0L
        cacheFolder.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }

    suspend fun clearThumbnailCache() = withContext(Dispatchers.IO) {
        val cacheFolder = File(context.cacheDir, VPlayerApp.THUMBNAIL_CACHE_DIR)
        runCatching {
            val loader = coil.Coil.imageLoader(context)
            loader.memoryCache?.clear()
            loader.diskCache?.clear()
        }
        if (cacheFolder.exists()) {
            cacheFolder.deleteRecursively()
        }
    }
}
