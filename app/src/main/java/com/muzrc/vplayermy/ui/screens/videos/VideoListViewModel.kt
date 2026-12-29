package com.muzrc.vplayermy.ui.screens.videos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.muzrc.vplayermy.core.prefs.AppPreferences
import com.muzrc.vplayermy.data.model.VideoItem
import com.muzrc.vplayermy.data.model.VideoSortOption
import com.muzrc.vplayermy.data.repository.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class VideoListViewModel(
    private val folderId: String,
    private val repository: VideoRepository,
    private val preferences: AppPreferences
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isSearchActive = MutableStateFlow(false)
    val isSearchActive: StateFlow<Boolean> = _isSearchActive.asStateFlow()

    val isGridView: StateFlow<Boolean> = preferences.isGridViewFlow
    val isScanning: StateFlow<Boolean> = repository.isScanning

    val sortOption: StateFlow<VideoSortOption> = preferences.videoSortKeyFlow
        .combine(MutableStateFlow(Unit)) { key, _ -> VideoSortOption.fromKey(key) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, VideoSortOption.fromKey(preferences.videoSortKey))

    val folderVideos: StateFlow<List<VideoItem>> = combine(
        repository.allVideos,
        sortOption,
        _searchQuery
    ) { all, sort, query ->
        val trimmed = query.trim()
        val filtered = all.filter { video ->
            video.folderId == folderId && (
                trimmed.isEmpty() ||
                    video.title.contains(trimmed, ignoreCase = true) ||
                    video.displayName.contains(trimmed, ignoreCase = true)
                )
        }
        when (sort) {
            VideoSortOption.DATE_DESC -> filtered.sortedByDescending { it.dateModifiedMs }
            VideoSortOption.NAME_ASC -> filtered.sortedBy { it.title.lowercase() }
            VideoSortOption.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
            VideoSortOption.DURATION_DESC -> filtered.sortedByDescending { it.durationMs }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun setSearchActive(active: Boolean) {
        _isSearchActive.value = active
        if (!active) _searchQuery.value = ""
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSortOption(option: VideoSortOption) {
        preferences.videoSortKey = option.key
    }

    fun toggleGridView() {
        preferences.isGridView = !preferences.isGridView
    }

    fun refresh() {
        repository.refreshVideos()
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

    class Factory(
        private val folderId: String,
        private val repository: VideoRepository,
        private val preferences: AppPreferences
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VideoListViewModel(folderId, repository, preferences) as T
        }
    }
}
