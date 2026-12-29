package com.muzrc.vplayermy.ui.screens.folders

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.muzrc.vplayermy.core.media.MediaPermissionHelper
import com.muzrc.vplayermy.core.prefs.AppPreferences
import com.muzrc.vplayermy.data.model.FolderSortOption
import com.muzrc.vplayermy.data.model.MediaPermissionState
import com.muzrc.vplayermy.data.model.VideoFolder
import com.muzrc.vplayermy.data.model.VideoItem
import com.muzrc.vplayermy.data.repository.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FoldersViewModel(
    private val context: Context,
    private val repository: VideoRepository,
    private val preferences: AppPreferences
) : ViewModel() {

    private val _permissionState = MutableStateFlow(MediaPermissionHelper.checkPermissionState(context))
    val permissionState: StateFlow<MediaPermissionState> = _permissionState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isSearchActive = MutableStateFlow(false)
    val isSearchActive: StateFlow<Boolean> = _isSearchActive.asStateFlow()

    val isGridView: StateFlow<Boolean> = preferences.isGridViewFlow
    val isScanning: StateFlow<Boolean> = repository.isScanning
    val scanError: StateFlow<String?> = repository.scanError
    val continueWatching: StateFlow<VideoItem?> = repository.continueWatching

    val folderSortOption: StateFlow<FolderSortOption> = preferences.folderSortKeyFlow
        .combine(MutableStateFlow(Unit)) { key, _ -> FolderSortOption.fromKey(key) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, FolderSortOption.fromKey(preferences.folderSortKey))

    val sortedFolders: StateFlow<List<VideoFolder>> = combine(
        repository.folders,
        folderSortOption
    ) { folders, sort ->
        when (sort) {
            FolderSortOption.NAME_ASC -> folders.sortedBy { it.name.lowercase() }
            FolderSortOption.DATE_DESC -> folders.sortedByDescending { it.latestModifiedMs }
            FolderSortOption.SIZE_DESC -> folders.sortedByDescending { it.totalSizeBytes }
            FolderSortOption.COUNT_DESC -> folders.sortedByDescending { it.videoCount }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val searchResults: StateFlow<List<VideoItem>> = combine(
        repository.visibleVideos,
        _searchQuery
    ) { videos, query ->
        val trimmed = query.trim()
        if (trimmed.isEmpty()) emptyList()
        else videos.filter {
            it.title.contains(trimmed, ignoreCase = true) ||
                it.displayName.contains(trimmed, ignoreCase = true) ||
                it.folderName.contains(trimmed, ignoreCase = true)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        refreshPermissionAndScan()
    }

    fun refreshPermissionAndScan() {
        _permissionState.value = MediaPermissionHelper.checkPermissionState(context)
        if (_permissionState.value != MediaPermissionState.DENIED) {
            repository.refreshVideos()
        }
    }

    fun refreshLibrary() {
        _permissionState.value = MediaPermissionHelper.checkPermissionState(context)
        repository.refreshVideos()
    }

    fun setSearchActive(active: Boolean) {
        _isSearchActive.value = active
        if (!active) _searchQuery.value = ""
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFolderSort(option: FolderSortOption) {
        preferences.folderSortKey = option.key
    }

    fun toggleGridView() {
        preferences.isGridView = !preferences.isGridView
    }

    fun hideFolder(folder: VideoFolder) {
        viewModelScope.launch {
            repository.hideFolder(folder.id, folder.name)
        }
    }

    fun unhideFolder(folderId: String) {
        viewModelScope.launch {
            repository.unhideFolder(folderId)
        }
    }

    fun toggleWatched(video: VideoItem) {
        viewModelScope.launch {
            repository.toggleWatched(video)
        }
    }

    fun onVideoDeleted(uri: String) {
        viewModelScope.launch {
            repository.removeProgressByUri(uri)
            repository.refreshVideos()
        }
    }

    fun clearScanError() {
        repository.clearScanError()
    }

    class Factory(
        private val context: Context,
        private val repository: VideoRepository,
        private val preferences: AppPreferences
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FoldersViewModel(context.applicationContext, repository, preferences) as T
        }
    }
}
