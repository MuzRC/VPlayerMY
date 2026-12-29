package com.muzrc.vplayermy.core.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Jambatan ringan antara MainActivity dan PlayerScreen untuk pengurusan mod
 * Picture-in-Picture (PiP) tanpa menyimpan rujukan terus kepada Context/View.
 */
class PipController(
    private val enterPipRequest: (videoWidth: Int, videoHeight: Int, isPlaying: Boolean) -> Boolean,
    private val updatePipAction: (videoWidth: Int, videoHeight: Int, isPlaying: Boolean) -> Unit
) {
    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode: StateFlow<Boolean> = _isInPipMode.asStateFlow()

    private var onTogglePlayPause: (() -> Unit)? = null

    fun onPipModeChanged(inPip: Boolean) {
        _isInPipMode.value = inPip
    }

    fun registerTogglePlayPauseHandler(handler: (() -> Unit)?) {
        onTogglePlayPause = handler
    }

    fun dispatchTogglePlayPause() {
        onTogglePlayPause?.invoke()
    }

    fun requestEnterPip(videoWidth: Int, videoHeight: Int, isPlaying: Boolean): Boolean {
        return enterPipRequest(videoWidth, videoHeight, isPlaying)
    }

    fun syncPipParams(videoWidth: Int, videoHeight: Int, isPlaying: Boolean) {
        if (_isInPipMode.value) {
            updatePipAction(videoWidth, videoHeight, isPlaying)
        }
    }
}
