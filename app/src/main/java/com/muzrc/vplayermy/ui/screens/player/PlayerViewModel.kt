package com.muzrc.vplayermy.ui.screens.player

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.muzrc.vplayermy.core.media.MediaStoreScanner
import com.muzrc.vplayermy.core.player.AspectMode
import com.muzrc.vplayermy.core.player.DecoderRuntimeInfo
import com.muzrc.vplayermy.core.player.ExternalSubtitle
import com.muzrc.vplayermy.core.player.OrientationMode
import com.muzrc.vplayermy.core.player.PlayerEngineHelper
import com.muzrc.vplayermy.core.prefs.AppPreferences
import com.muzrc.vplayermy.core.prefs.DecoderPreference
import com.muzrc.vplayermy.core.prefs.PlayerStartOrientation
import com.muzrc.vplayermy.core.prefs.ResumeBehavior
import com.muzrc.vplayermy.core.prefs.SubtitleBgStyle
import com.muzrc.vplayermy.data.model.VideoItem
import com.muzrc.vplayermy.data.repository.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PlaybackErrorState(
    val codeName: String,
    val message: String,
    val wasSoftwareMode: Boolean
)

class PlayerViewModel(
    private val context: Context,
    initialUri: String,
    private val fallbackTitle: String,
    private val folderId: String,
    private val repository: VideoRepository,
    private val preferences: AppPreferences
) : ViewModel() {

    private val _currentVideo = MutableStateFlow<VideoItem?>(null)
    val currentVideo: StateFlow<VideoItem?> = _currentVideo.asStateFlow()

    private val _playlist = MutableStateFlow<List<VideoItem>>(emptyList())
    val playlist: StateFlow<List<VideoItem>> = _playlist.asStateFlow()

    private val _initialSeekMs = MutableStateFlow<Long?>(null)
    val initialSeekMs: StateFlow<Long?> = _initialSeekMs.asStateFlow()

    private val _pendingResumePromptMs = MutableStateFlow<Long?>(null)
    val pendingResumePromptMs: StateFlow<Long?> = _pendingResumePromptMs.asStateFlow()

    private val _decoderPreference = MutableStateFlow(preferences.decoderPreference)
    val decoderPreference: StateFlow<DecoderPreference> = _decoderPreference.asStateFlow()

    private val _decoderInfo = MutableStateFlow(DecoderRuntimeInfo())
    val decoderInfo: StateFlow<DecoderRuntimeInfo> = _decoderInfo.asStateFlow()

    private val _aspectMode = MutableStateFlow(AspectMode.FIT)
    val aspectMode: StateFlow<AspectMode> = _aspectMode.asStateFlow()

    private val _zoomScale = MutableStateFlow(PlayerEngineHelper.MIN_ZOOM)
    val zoomScale: StateFlow<Float> = _zoomScale.asStateFlow()

    private val _panX = MutableStateFlow(0f)
    val panX: StateFlow<Float> = _panX.asStateFlow()

    private val _panY = MutableStateFlow(0f)
    val panY: StateFlow<Float> = _panY.asStateFlow()

    private val _orientationMode = MutableStateFlow(
        when (preferences.playerStartOrientation) {
            PlayerStartOrientation.LANDSCAPE -> OrientationMode.LANDSCAPE
            PlayerStartOrientation.AUTO_VIDEO, PlayerStartOrientation.SYSTEM -> OrientationMode.AUTO
        }
    )
    val orientationMode: StateFlow<OrientationMode> = _orientationMode.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _externalSubtitle = MutableStateFlow<ExternalSubtitle?>(null)
    val externalSubtitle: StateFlow<ExternalSubtitle?> = _externalSubtitle.asStateFlow()

    private val _subtitleSizeSp = MutableStateFlow(preferences.subtitleTextSizeSp)
    val subtitleSizeSp: StateFlow<Float> = _subtitleSizeSp.asStateFlow()

    private val _subtitleBgStyle = MutableStateFlow(preferences.subtitleBgStyle)
    val subtitleBgStyle: StateFlow<SubtitleBgStyle> = _subtitleBgStyle.asStateFlow()

    private val _errorState = MutableStateFlow<PlaybackErrorState?>(null)
    val errorState: StateFlow<PlaybackErrorState?> = _errorState.asStateFlow()

    val doubleTapSeekSeconds: Int
        get() = preferences.doubleTapSeekSeconds

    val autoPlayNext: Boolean
        get() = preferences.autoPlayNext

    private var savedResumeCursorMs: Long = 0L
    private var userManuallyRotated: Boolean = false
    private var autoSwFallbackUri: String? = null

    init {
        loadPlaylistAndStart(initialUri)
    }

    private fun loadPlaylistAndStart(targetUri: String) {
        viewModelScope.launch {
            val all = repository.allVideos.value
            val matchingFromAll = all.firstOrNull { it.uri == targetUri }
            val effectiveFolderId = folderId.ifBlank { matchingFromAll?.folderId.orEmpty() }
            if (effectiveFolderId.isNotBlank() && effectiveFolderId != "external_saf") {
                _playlist.value = all.filter { it.folderId == effectiveFolderId }
            }
            openVideoInternal(targetUri, fallbackTitle)
        }
    }

    private suspend fun openVideoInternal(uriString: String, titleHint: String) {
        _errorState.value = null
        _decoderInfo.value = DecoderRuntimeInfo()
        _externalSubtitle.value = null
        _pendingResumePromptMs.value = null
        autoSwFallbackUri = null
        // Kembalikan mod penyahkod ke tetapan lalai & reset zoom bagi setiap video baharu
        _decoderPreference.value = preferences.decoderPreference
        resetZoom()

        val fromLibrary = repository.allVideos.value.firstOrNull { it.uri == uriString }
        val resolved = fromLibrary ?: MediaStoreScanner.querySingleVideo(
            context,
            Uri.parse(uriString)
        ).let { queried ->
            if (titleHint.isNotBlank() && queried.title.isBlank()) {
                queried.copy(title = titleHint)
            } else queried
        }

        if (!userManuallyRotated && preferences.playerStartOrientation == PlayerStartOrientation.AUTO_VIDEO) {
            if (resolved.width > 0 && resolved.height > 0) {
                _orientationMode.value = if (resolved.width >= resolved.height) {
                    OrientationMode.LANDSCAPE
                } else {
                    OrientationMode.PORTRAIT
                }
            }
        }

        val progress = repository.getProgress(uriString)
        val hasValidResume = progress != null &&
            !progress.isWatched &&
            progress.positionMs > 2_000L &&
            (resolved.durationMs <= 0L || progress.positionMs < resolved.durationMs - 3_000L)

        _currentVideo.value = resolved
        if (hasValidResume && progress != null) {
            when (preferences.resumeBehavior) {
                ResumeBehavior.ALWAYS_RESUME -> {
                    savedResumeCursorMs = progress.positionMs
                    _initialSeekMs.value = progress.positionMs
                }
                ResumeBehavior.ASK_FIRST -> {
                    savedResumeCursorMs = progress.positionMs
                    _initialSeekMs.value = 0L
                    _pendingResumePromptMs.value = progress.positionMs
                }
                ResumeBehavior.START_OVER -> {
                    savedResumeCursorMs = 0L
                    _initialSeekMs.value = 0L
                }
            }
        } else {
            savedResumeCursorMs = 0L
            _initialSeekMs.value = 0L
        }
    }

    fun hasPrevious(): Boolean {
        val current = _currentVideo.value ?: return false
        val idx = _playlist.value.indexOfFirst { it.uri == current.uri }
        return idx > 0
    }

    fun hasNext(): Boolean {
        val current = _currentVideo.value ?: return false
        val idx = _playlist.value.indexOfFirst { it.uri == current.uri }
        return idx != -1 && idx < _playlist.value.lastIndex
    }

    fun playPrevious(currentPositionMs: Long, durationMs: Long) {
        val current = _currentVideo.value ?: return
        val list = _playlist.value
        val idx = list.indexOfFirst { it.uri == current.uri }
        if (idx > 0) {
            val prev = list[idx - 1]
            viewModelScope.launch {
                persistProgressSync(current, currentPositionMs, durationMs, forceWatched = false)
                openVideoInternal(prev.uri, prev.title)
            }
        }
    }

    fun playNext(currentPositionMs: Long, durationMs: Long, endedNaturally: Boolean = false): Boolean {
        val current = _currentVideo.value ?: return false
        val list = _playlist.value
        val idx = list.indexOfFirst { it.uri == current.uri }
        if (idx != -1 && idx < list.lastIndex) {
            val next = list[idx + 1]
            viewModelScope.launch {
                persistProgressSync(current, currentPositionMs, durationMs, forceWatched = endedNaturally)
                openVideoInternal(next.uri, next.title)
            }
            return true
        }
        return false
    }

    fun confirmResumeFromPrompt() {
        val pos = _pendingResumePromptMs.value ?: return
        _pendingResumePromptMs.value = null
        _initialSeekMs.value = pos
    }

    fun dismissResumePromptRestart() {
        _pendingResumePromptMs.value = null
        _initialSeekMs.value = 0L
    }

    fun consumeInitialSeek(): Long? {
        val pos = _initialSeekMs.value
        _initialSeekMs.value = null
        return pos
    }

    fun saveProgress(positionMs: Long, durationMs: Long, isEnded: Boolean = false) {
        val video = _currentVideo.value ?: return
        if (positionMs <= 0L && !isEnded) return
        viewModelScope.launch {
            persistProgressSync(video, positionMs, durationMs, forceWatched = isEnded)
        }
    }

    private suspend fun persistProgressSync(
        video: VideoItem,
        positionMs: Long,
        durationMs: Long,
        forceWatched: Boolean
    ) {
        val effectiveDuration = if (durationMs > 0L) durationMs else video.durationMs
        val nearEnd = effectiveDuration > 10_000L && positionMs >= effectiveDuration - 3_000L
        val watched = forceWatched || nearEnd
        val safePos = if (watched) 0L else positionMs.coerceAtLeast(0L)
        savedResumeCursorMs = safePos
        repository.saveProgress(
            video = video.copy(durationMs = effectiveDuration),
            positionMs = safePos,
            isWatched = watched
        )
    }

    fun switchDecoderMode(newMode: DecoderPreference, keepPositionMs: Long) {
        _errorState.value = null
        _decoderInfo.value = DecoderRuntimeInfo()
        savedResumeCursorMs = keepPositionMs.coerceAtLeast(0L)
        _initialSeekMs.value = savedResumeCursorMs
        _decoderPreference.value = newMode
    }

    /**
     * Cuba tukar secara automatik dari Auto (HW) ke Paksa SW (FFmpeg) sekali sahaja
     * bagi video semasa jika HW gagal atau tersangkut, tanpa mengubah tetapan lalai pengguna.
     */
    fun tryAutoFallbackToSoftware(keepPositionMs: Long): Boolean {
        val uri = _currentVideo.value?.uri ?: return false
        if (_decoderPreference.value != DecoderPreference.AUTO_HW_FIRST) return false
        if (autoSwFallbackUri == uri) return false
        autoSwFallbackUri = uri
        switchDecoderMode(DecoderPreference.FORCE_SW, keepPositionMs)
        return true
    }

    fun setExternalSubtitle(subtitle: ExternalSubtitle, keepPositionMs: Long) {
        savedResumeCursorMs = keepPositionMs.coerceAtLeast(0L)
        _initialSeekMs.value = savedResumeCursorMs
        _externalSubtitle.value = subtitle
    }

    fun updateDecoderInfo(transform: (DecoderRuntimeInfo) -> DecoderRuntimeInfo) {
        val updated = transform(_decoderInfo.value)
        _decoderInfo.value = updated
        if (!userManuallyRotated &&
            preferences.playerStartOrientation == PlayerStartOrientation.AUTO_VIDEO &&
            _orientationMode.value == OrientationMode.AUTO &&
            updated.videoWidth > 0 &&
            updated.videoHeight > 0
        ) {
            _orientationMode.value = if (updated.videoWidth >= updated.videoHeight) {
                OrientationMode.LANDSCAPE
            } else {
                OrientationMode.PORTRAIT
            }
        }
    }

    fun cycleAspectMode() {
        _aspectMode.value = _aspectMode.value.next()
    }

    fun cycleZoom(containerWidth: Float, containerHeight: Float): Float {
        val next = PlayerEngineHelper.nextZoomStep(_zoomScale.value)
        if (next <= PlayerEngineHelper.MIN_ZOOM + 0.01f) {
            resetZoom()
            return PlayerEngineHelper.MIN_ZOOM
        }
        updateZoomAndPan(
            newZoom = next,
            newPanX = _panX.value,
            newPanY = _panY.value,
            containerWidth = containerWidth,
            containerHeight = containerHeight
        )
        return next
    }

    fun updateZoomAndPan(
        newZoom: Float,
        newPanX: Float,
        newPanY: Float,
        containerWidth: Float,
        containerHeight: Float
    ) {
        val clampedZoom = newZoom.coerceIn(PlayerEngineHelper.MIN_ZOOM, PlayerEngineHelper.MAX_ZOOM)
        if (clampedZoom <= PlayerEngineHelper.MIN_ZOOM + 0.02f) {
            resetZoom()
            return
        }
        val maxPanX = ((containerWidth * (clampedZoom - 1f)) / 2f).coerceAtLeast(0f)
        val maxPanY = ((containerHeight * (clampedZoom - 1f)) / 2f).coerceAtLeast(0f)
        _zoomScale.value = clampedZoom
        _panX.value = newPanX.coerceIn(-maxPanX, maxPanX)
        _panY.value = newPanY.coerceIn(-maxPanY, maxPanY)
    }

    fun resetZoom() {
        _zoomScale.value = PlayerEngineHelper.MIN_ZOOM
        _panX.value = 0f
        _panY.value = 0f
    }

    fun cycleOrientationMode() {
        userManuallyRotated = true
        _orientationMode.value = _orientationMode.value.next()
    }

    fun setPlaybackSpeed(speed: Float) {
        _playbackSpeed.value = speed.coerceIn(0.5f, 2.0f)
    }

    fun setSubtitleTextSize(sizeSp: Float) {
        val clamped = sizeSp.coerceIn(12f, 32f)
        _subtitleSizeSp.value = clamped
        preferences.subtitleTextSizeSp = clamped
    }

    fun setSubtitleBgStyle(style: SubtitleBgStyle) {
        _subtitleBgStyle.value = style
        preferences.subtitleBgStyle = style
    }

    fun reportError(codeName: String, message: String) {
        _errorState.value = PlaybackErrorState(
            codeName = codeName,
            message = message,
            wasSoftwareMode = _decoderPreference.value == DecoderPreference.FORCE_SW
        )
    }

    fun clearError(keepPositionMs: Long) {
        _errorState.value = null
        _initialSeekMs.value = keepPositionMs.coerceAtLeast(0L)
    }

    class Factory(
        private val context: Context,
        private val initialUri: String,
        private val fallbackTitle: String,
        private val folderId: String,
        private val repository: VideoRepository,
        private val preferences: AppPreferences
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlayerViewModel(
                context = context.applicationContext,
                initialUri = initialUri,
                fallbackTitle = fallbackTitle,
                folderId = folderId,
                repository = repository,
                preferences = preferences
            ) as T
        }
    }
}
