package com.muzrc.vplayermy.ui.screens.player

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.ui.PlayerView
import com.muzrc.vplayermy.R
import com.muzrc.vplayermy.core.media.FormatUtils
import com.muzrc.vplayermy.core.player.AspectMode
import com.muzrc.vplayermy.core.player.OrientationMode
import com.muzrc.vplayermy.core.player.PipController
import com.muzrc.vplayermy.core.player.PlaybackTrackInfo
import com.muzrc.vplayermy.core.player.PlayerEngineHelper
import com.muzrc.vplayermy.core.player.SavedScreenshot
import com.muzrc.vplayermy.core.player.ScreenshotResult
import com.muzrc.vplayermy.core.player.VideoScreenshotHelper
import com.muzrc.vplayermy.core.prefs.DecoderPreference
import com.muzrc.vplayermy.ui.theme.StatusSuccess
import com.muzrc.vplayermy.ui.theme.StatusWarning
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private sealed class GestureHudState {
    data class Brightness(val fraction: Float) : GestureHudState()
    data class Volume(val fraction: Float) : GestureHudState()
    data class Seek(val targetMs: Long, val durationMs: Long, val deltaMs: Long) : GestureHudState()
    data class Zoom(val scale: Float) : GestureHudState()
}

private enum class ActiveDragAxis {
    NONE,
    HORIZONTAL_SEEK,
    VERTICAL_BRIGHTNESS,
    VERTICAL_VOLUME,
    PAN_ZOOMED,
    PINCH_ZOOM
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    pipController: PipController,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    val currentVideo by viewModel.currentVideo.collectAsState()
    val decoderPreference by viewModel.decoderPreference.collectAsState()
    val decoderInfo by viewModel.decoderInfo.collectAsState()
    val aspectMode by viewModel.aspectMode.collectAsState()
    val zoomScale by viewModel.zoomScale.collectAsState()
    val panX by viewModel.panX.collectAsState()
    val panY by viewModel.panY.collectAsState()
    val orientationMode by viewModel.orientationMode.collectAsState()
    val playbackSpeed by viewModel.playbackSpeed.collectAsState()
    val externalSubtitle by viewModel.externalSubtitle.collectAsState()
    val subtitleSizeSp by viewModel.subtitleSizeSp.collectAsState()
    val subtitleBgStyle by viewModel.subtitleBgStyle.collectAsState()
    val errorState by viewModel.errorState.collectAsState()
    val pendingResumeMs by viewModel.pendingResumePromptMs.collectAsState()
    val isInPipMode by pipController.isInPipMode.collectAsState()

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showUnlockButton by remember { mutableStateOf(false) }
    var controlsTouchTick by remember { mutableIntStateOf(0) }

    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var isUserDraggingSeek by remember { mutableStateOf(false) }
    var dragSeekMs by remember { mutableLongStateOf(0L) }

    var hasVideoTrack by remember(currentVideo?.uri, decoderPreference) { mutableStateOf(false) }
    var hasRenderedFirstFrame by remember(currentVideo?.uri, decoderPreference) { mutableStateOf(false) }

    var audioTracks by remember { mutableStateOf<List<PlaybackTrackInfo>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<PlaybackTrackInfo>>(emptyList()) }
    var subtitlesDisabled by remember { mutableStateOf(false) }

    var sheetTab by remember { mutableStateOf<PlayerSheetTab?>(null) }
    var gestureHud by remember { mutableStateOf<GestureHudState?>(null) }
    var zoomToastTick by remember { mutableIntStateOf(0) }
    var doubleTapBadge by remember { mutableStateOf<Pair<Boolean, Int>?>(null) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    // Keadaan tangkapan skrin (screenshot)
    var isCapturingScreenshot by remember { mutableStateOf(false) }
    var showShutterFlash by remember { mutableStateOf(false) }
    var latestScreenshot by remember { mutableStateOf<SavedScreenshot?>(null) }

    val initialBrightness = remember { activity?.window?.attributes?.screenBrightness ?: -1f }
    var activeBrightness by remember { mutableFloatStateOf(initialBrightness) }

    val msgNoExternal = stringResource(R.string.player_msg_no_external_app)
    val msgInvalidSub = stringResource(R.string.subtitle_external_invalid)
    val msgPipUnavailable = stringResource(R.string.player_pip_unavailable)
    val msgSwitchingSw = stringResource(R.string.decoder_switching_sw)
    val msgSwitchingHw = stringResource(R.string.decoder_switching_hw)
    val msgAutoFallbackSw = stringResource(R.string.decoder_auto_fallback_sw)
    val msgScreenshotShareChooser = stringResource(R.string.screenshot_share_chooser)
    val msgShareError = stringResource(R.string.msg_share_error)

    val exoPlayer = remember(decoderPreference) {
        val renderersFactory = PlayerEngineHelper.createRenderersFactory(context, decoderPreference)
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        ExoPlayer.Builder(context, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(viewModel.doubleTapSeekSeconds * 1000L)
            .setSeekForwardIncrementMs(viewModel.doubleTapSeekSeconds * 1000L)
            .build()
    }

    val latestPlayer by rememberUpdatedState(exoPlayer)
    val latestInPip by rememberUpdatedState(isInPipMode)
    val latestIsLocked by rememberUpdatedState(isLocked)
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestDecoderInfo by rememberUpdatedState(decoderInfo)
    val latestSheetOpen by rememberUpdatedState(sheetTab != null)
    val latestZoom by rememberUpdatedState(zoomScale)
    val latestPanX by rememberUpdatedState(panX)
    val latestPanY by rememberUpdatedState(panY)

    val openSubtitleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val resolved = PlayerEngineHelper.resolveExternalSubtitle(context, uri)
            if (resolved != null) {
                subtitlesDisabled = false
                viewModel.setExternalSubtitle(resolved, latestPlayer.currentPosition)
                Toast.makeText(
                    context,
                    context.getString(R.string.subtitle_external_loaded, resolved.displayName),
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(context, msgInvalidSub, Toast.LENGTH_SHORT).show()
            }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                hasRenderedFirstFrame = true
                isBuffering = false
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                playerViewRef?.keepScreenOn = playing
                pipController.syncPipParams(
                    latestDecoderInfo.videoWidth,
                    latestDecoderInfo.videoHeight,
                    playing
                )
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                } else if (playbackState == Player.STATE_ENDED) {
                    val dur = exoPlayer.duration.coerceAtLeast(0L)
                    if (viewModel.autoPlayNext && viewModel.hasNext()) {
                        viewModel.playNext(dur, dur, endedNaturally = true)
                    } else {
                        viewModel.saveProgress(dur, dur, isEnded = true)
                        controlsVisible = true
                    }
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    viewModel.updateDecoderInfo {
                        it.copy(videoWidth = videoSize.width, videoHeight = videoSize.height)
                    }
                    pipController.syncPipParams(videoSize.width, videoSize.height, latestIsPlaying)
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                audioTracks = PlayerEngineHelper.extractTracks(tracks, C.TRACK_TYPE_AUDIO) { idx ->
                    context.getString(R.string.track_default_audio, idx)
                }
                subtitleTracks = PlayerEngineHelper.extractTracks(tracks, C.TRACK_TYPE_TEXT) { idx ->
                    context.getString(R.string.track_default_subtitle, idx)
                }

                var foundVideoTrack = false
                var hasSupportedVideoTrack = false
                var detectedVideoFormat: Format? = null
                var detectedAudioFormat: Format? = null
                var isSelectedRawPcmAudio = false

                for (group in tracks.groups) {
                    when (group.type) {
                        C.TRACK_TYPE_VIDEO -> {
                            for (i in 0 until group.length) {
                                foundVideoTrack = true
                                val fmt = group.getTrackFormat(i)
                                if (detectedVideoFormat == null || group.isTrackSelected(i)) {
                                    detectedVideoFormat = fmt
                                }
                                if (group.isTrackSupported(i)) {
                                    hasSupportedVideoTrack = true
                                }
                            }
                        }
                        C.TRACK_TYPE_AUDIO -> {
                            for (i in 0 until group.length) {
                                val fmt = group.getTrackFormat(i)
                                if (detectedAudioFormat == null || group.isTrackSelected(i)) {
                                    detectedAudioFormat = fmt
                                }
                                if (group.isTrackSelected(i) &&
                                    fmt.sampleMimeType.equals(MimeTypes.AUDIO_RAW, ignoreCase = true)
                                ) {
                                    isSelectedRawPcmAudio = true
                                }
                            }
                        }
                    }
                }

                hasVideoTrack = foundVideoTrack

                viewModel.updateDecoderInfo { info ->
                    var next = info
                    val vFmt = detectedVideoFormat
                    if (vFmt != null) {
                        if (next.videoFormatSummary.isBlank()) {
                            next = next.copy(videoFormatSummary = PlayerEngineHelper.buildVideoFormatSummary(vFmt))
                        }
                        if (next.videoWidth <= 0 && vFmt.width > 0 && vFmt.height > 0) {
                            next = next.copy(videoWidth = vFmt.width, videoHeight = vFmt.height)
                        }
                    }
                    val aFmt = detectedAudioFormat
                    if (aFmt != null && next.audioFormatSummary.isBlank()) {
                        next = next.copy(audioFormatSummary = PlayerEngineHelper.buildAudioFormatSummary(aFmt))
                    }
                    if (isSelectedRawPcmAudio && next.audioDecoderName.isBlank()) {
                        next = next.copy(
                            audioDecoderName = "PCM (AudioSink)",
                            isAudioSoftware = false
                        )
                    }
                    next
                }

                if (foundVideoTrack && !hasSupportedVideoTrack) {
                    if (viewModel.tryAutoFallbackToSoftware(exoPlayer.currentPosition)) {
                        Toast.makeText(context, msgAutoFallbackSw, Toast.LENGTH_SHORT).show()
                        return
                    }
                    val mimeDesc = detectedVideoFormat?.let {
                        PlayerEngineHelper.buildVideoFormatSummary(it).ifBlank { it.sampleMimeType.orEmpty() }
                    }.orEmpty().ifBlank { "unknown" }
                    isBuffering = false
                    viewModel.reportError(
                        codeName = "UNSUPPORTED_VIDEO_CODEC",
                        message = context.getString(R.string.player_error_unsupported_codec, mimeDesc)
                    )
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                viewModel.saveProgress(pos, exoPlayer.duration.coerceAtLeast(0L))
                if (viewModel.tryAutoFallbackToSoftware(pos)) {
                    Toast.makeText(context, msgAutoFallbackSw, Toast.LENGTH_SHORT).show()
                    return
                }
                viewModel.reportError(
                    codeName = error.errorCodeName,
                    message = error.localizedMessage.orEmpty()
                )
            }
        }

        val analyticsListener = object : AnalyticsListener {
            override fun onVideoDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long
            ) {
                viewModel.updateDecoderInfo {
                    it.copy(
                        videoDecoderName = decoderName,
                        isVideoSoftware = PlayerEngineHelper.isDecoderSoftware(decoderName)
                    )
                }
            }

            override fun onAudioDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long
            ) {
                viewModel.updateDecoderInfo {
                    it.copy(
                        audioDecoderName = decoderName,
                        isAudioSoftware = PlayerEngineHelper.isDecoderSoftware(decoderName)
                    )
                }
            }

            override fun onVideoInputFormatChanged(
                eventTime: AnalyticsListener.EventTime,
                format: Format,
                decoderReuseEvaluation: DecoderReuseEvaluation?
            ) {
                viewModel.updateDecoderInfo {
                    it.copy(
                        videoFormatSummary = PlayerEngineHelper.buildVideoFormatSummary(format),
                        videoWidth = if (format.width > 0) format.width else it.videoWidth,
                        videoHeight = if (format.height > 0) format.height else it.videoHeight
                    )
                }
            }

            override fun onAudioInputFormatChanged(
                eventTime: AnalyticsListener.EventTime,
                format: Format,
                decoderReuseEvaluation: DecoderReuseEvaluation?
            ) {
                viewModel.updateDecoderInfo {
                    it.copy(audioFormatSummary = PlayerEngineHelper.buildAudioFormatSummary(format))
                }
            }
        }

        exoPlayer.addListener(listener)
        exoPlayer.addAnalyticsListener(analyticsListener)
        playerViewRef?.player = exoPlayer

        pipController.registerTogglePlayPauseHandler {
            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
        }

        onDispose {
            pipController.registerTogglePlayPauseHandler(null)
            val savePos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val saveDur = exoPlayer.duration.coerceAtLeast(0L)
            if (savePos > 0L) {
                viewModel.saveProgress(savePos, saveDur, isEnded = false)
            }
            exoPlayer.removeListener(listener)
            exoPlayer.removeAnalyticsListener(analyticsListener)
            if (playerViewRef?.player === exoPlayer) {
                playerViewRef?.player = null
            }
            exoPlayer.release()
        }
    }

    LaunchedEffect(
        currentVideo?.uri,
        decoderPreference,
        hasVideoTrack,
        hasRenderedFirstFrame,
        errorState,
        pendingResumeMs
    ) {
        if (decoderPreference == DecoderPreference.AUTO_HW_FIRST &&
            hasVideoTrack &&
            !hasRenderedFirstFrame &&
            errorState == null &&
            pendingResumeMs == null
        ) {
            delay(2_800L)
            if (!hasRenderedFirstFrame &&
                exoPlayer.playWhenReady &&
                exoPlayer.playbackState != Player.STATE_ENDED &&
                viewModel.tryAutoFallbackToSoftware(exoPlayer.currentPosition)
            ) {
                Toast.makeText(context, msgAutoFallbackSw, Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(currentVideo?.uri, exoPlayer, externalSubtitle?.uri) {
        val video = currentVideo ?: return@LaunchedEffect
        val mediaItemBuilder = MediaItem.Builder()
            .setUri(Uri.parse(video.uri))

        val extSub = externalSubtitle
        if (extSub != null) {
            val subConfig = MediaItem.SubtitleConfiguration.Builder(extSub.uri)
                .setMimeType(extSub.mimeType)
                .setLabel(extSub.displayName)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            mediaItemBuilder.setSubtitleConfigurations(listOf(subConfig))
        }

        val resumePos = viewModel.consumeInitialSeek() ?: 0L
        exoPlayer.setMediaItem(mediaItemBuilder.build(), resumePos)
        exoPlayer.setPlaybackSpeed(playbackSpeed)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = pendingResumeMs == null
    }

    LaunchedEffect(pendingResumeMs) {
        if (pendingResumeMs != null) {
            exoPlayer.playWhenReady = false
        }
    }

    LaunchedEffect(playerViewRef, subtitleSizeSp, subtitleBgStyle) {
        playerViewRef?.subtitleView?.apply {
            setApplyEmbeddedStyles(false)
            setStyle(PlayerEngineHelper.buildCaptionStyle(subtitleBgStyle))
            setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, subtitleSizeSp)
        }
    }

    LaunchedEffect(playerViewRef, aspectMode) {
        playerViewRef?.resizeMode = aspectMode.resizeMode
    }

    LaunchedEffect(playerViewRef, zoomScale, panX, panY, isInPipMode) {
        val view = playerViewRef ?: return@LaunchedEffect
        applyVideoZoomTransform(
            playerView = view,
            zoom = if (isInPipMode) PlayerEngineHelper.MIN_ZOOM else zoomScale,
            panX = if (isInPipMode) 0f else panX,
            panY = if (isInPipMode) 0f else panY
        )
    }

    LaunchedEffect(isInPipMode) {
        if (isInPipMode) {
            viewModel.resetZoom()
        }
    }

    LaunchedEffect(exoPlayer, playbackSpeed) {
        exoPlayer.setPlaybackSpeed(playbackSpeed)
    }

    LaunchedEffect(orientationMode) {
        activity?.requestedOrientation = orientationMode.requestedOrientation
    }

    DisposableEffect(activity) {
        val window = activity?.window
        val insetsController = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        insetsController?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
            if (window != null) {
                val params = window.attributes
                params.screenBrightness = initialBrightness
                window.attributes = params
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    val p = latestPlayer
                    viewModel.saveProgress(p.currentPosition, p.duration.coerceAtLeast(0L))
                    if (!latestInPip) {
                        p.pause()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(controlsVisible, isPlaying, isUserDraggingSeek, exoPlayer) {
        while (controlsVisible && !isInPipMode) {
            if (!isUserDraggingSeek) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                durationMs = exoPlayer.duration.coerceAtLeast(0L)
            }
            delay(350L)
        }
    }

    LaunchedEffect(isPlaying, currentVideo?.uri, exoPlayer) {
        while (isPlaying) {
            delay(5_000L)
            viewModel.saveProgress(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, controlsTouchTick, sheetTab, isLocked) {
        if (controlsVisible && isPlaying && !isLocked && sheetTab == null && errorState == null) {
            delay(3_200L)
            controlsVisible = false
        }
    }

    LaunchedEffect(showUnlockButton, isLocked) {
        if (showUnlockButton && isLocked) {
            delay(3_000L)
            showUnlockButton = false
        }
    }

    LaunchedEffect(doubleTapBadge) {
        if (doubleTapBadge != null) {
            delay(750L)
            doubleTapBadge = null
        }
    }

    LaunchedEffect(zoomToastTick) {
        if (zoomToastTick > 0) {
            delay(950L)
            if (gestureHud is GestureHudState.Zoom) {
                gestureHud = null
            }
        }
    }

    LaunchedEffect(showShutterFlash) {
        if (showShutterFlash) {
            delay(140L)
            showShutterFlash = false
        }
    }

    LaunchedEffect(latestScreenshot) {
        if (latestScreenshot != null) {
            delay(4_200L)
            latestScreenshot = null
        }
    }

    fun performExit() {
        viewModel.saveProgress(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
        exoPlayer.pause()
        onBack()
    }

    fun performSeekDelta(deltaMs: Long) {
        val dur = exoPlayer.duration.coerceAtLeast(0L)
        val rawTarget = exoPlayer.currentPosition + deltaMs
        val target = if (dur > 0L) rawTarget.coerceIn(0L, dur) else rawTarget.coerceAtLeast(0L)
        exoPlayer.seekTo(target)
        positionMs = target
        controlsTouchTick++
    }

    fun adjustBrightnessBy(deltaFraction: Float) {
        val window = activity?.window ?: return
        if (activeBrightness < 0f) {
            val sysVal = runCatching {
                Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
            }.getOrDefault(128)
            activeBrightness = (sysVal / 255f).coerceIn(0.05f, 1f)
        }
        val next = (activeBrightness + deltaFraction).coerceIn(0.02f, 1.0f)
        activeBrightness = next
        val attrs = window.attributes
        attrs.screenBrightness = next
        window.attributes = attrs
        gestureHud = GestureHudState.Brightness(next)
    }

    fun openExternalPlayer() {
        val uri = currentVideo?.uri ?: return
        val ok = runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(uri), currentVideo?.mimeType ?: "video/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
        }.isSuccess
        if (!ok) {
            Toast.makeText(context, msgNoExternal, Toast.LENGTH_SHORT).show()
        }
    }

    fun captureScreenshot() {
        val pv = playerViewRef ?: return
        if (isCapturingScreenshot) return
        isCapturingScreenshot = true
        controlsTouchTick++
        val snapTitle = currentVideo?.title ?: "Video"
        val snapPos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val snapW = decoderInfo.videoWidth.takeIf { it > 0 } ?: (currentVideo?.width ?: 0)
        val snapH = decoderInfo.videoHeight.takeIf { it > 0 } ?: (currentVideo?.height ?: 0)
        val snapZoom = zoomScale
        val snapPanX = panX
        val snapPanY = panY

        scope.launch {
            showShutterFlash = true
            when (
                val result = VideoScreenshotHelper.captureAndSave(
                    context = context,
                    playerView = pv,
                    videoTitle = snapTitle,
                    positionMs = snapPos,
                    nativeVideoWidth = snapW,
                    nativeVideoHeight = snapH,
                    zoomScale = snapZoom,
                    panX = snapPanX,
                    panY = snapPanY
                )
            ) {
                is ScreenshotResult.Success -> {
                    latestScreenshot = result.screenshot
                }
                is ScreenshotResult.Failure -> {
                    Toast.makeText(
                        context,
                        context.getString(R.string.screenshot_failed, result.reason),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            isCapturingScreenshot = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .background(Color.Black)
            .onSizeChanged { containerSize = it }
    ) {
        AndroidView(
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.view_player_surface, null) as PlayerView).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    clipChildren = false
                    clipToPadding = false
                    resizeMode = aspectMode.resizeMode
                    player = exoPlayer
                    subtitleView?.apply {
                        setApplyEmbeddedStyles(false)
                        setStyle(PlayerEngineHelper.buildCaptionStyle(subtitleBgStyle))
                        setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, subtitleSizeSp)
                    }
                    applyVideoZoomTransform(this, zoomScale, panX, panY)
                    playerViewRef = this
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
                applyVideoZoomTransform(
                    playerView = view,
                    zoom = if (isInPipMode) PlayerEngineHelper.MIN_ZOOM else zoomScale,
                    panX = if (isInPipMode) 0f else panX,
                    panY = if (isInPipMode) 0f else panY
                )
                playerViewRef = view
            },
            modifier = Modifier.fillMaxSize()
        )

        if (!isInPipMode && errorState == null) {
            val edgeMarginPx = with(density) { 36.dp.toPx() }
            val jumpSeconds = viewModel.doubleTapSeekSeconds

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isLocked) {
                        detectTapGestures(
                            onTap = {
                                if (latestIsLocked) {
                                    showUnlockButton = !showUnlockButton
                                } else {
                                    controlsVisible = !controlsVisible
                                    if (controlsVisible) {
                                        positionMs = latestPlayer.currentPosition.coerceAtLeast(0L)
                                        durationMs = latestPlayer.duration.coerceAtLeast(0L)
                                        controlsTouchTick++
                                    }
                                }
                            },
                            onDoubleTap = { offset ->
                                if (latestIsLocked || containerSize.width <= 0) return@detectTapGestures
                                val relX = offset.x / containerSize.width.toFloat()
                                when {
                                    relX < 0.38f -> {
                                        performSeekDelta(-jumpSeconds * 1000L)
                                        doubleTapBadge = false to jumpSeconds
                                    }
                                    relX > 0.62f -> {
                                        performSeekDelta(jumpSeconds * 1000L)
                                        doubleTapBadge = true to jumpSeconds
                                    }
                                    else -> {
                                        if (latestPlayer.isPlaying) latestPlayer.pause() else latestPlayer.play()
                                        controlsVisible = true
                                        controlsTouchTick++
                                    }
                                }
                            }
                        )
                    }
                    .pointerInput(isLocked, isInPipMode) {
                        if (isLocked || isInPipMode) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val widthPx = containerSize.width.toFloat().coerceAtLeast(1f)
                            val heightPx = containerSize.height.toFloat().coerceAtLeast(1f)

                            if (down.position.y < edgeMarginPx ||
                                down.position.y > heightPx - edgeMarginPx ||
                                down.position.x < edgeMarginPx * 0.6f ||
                                down.position.x > widthPx - edgeMarginPx * 0.6f ||
                                latestSheetOpen
                            ) {
                                return@awaitEachGesture
                            }

                            var axis = ActiveDragAxis.NONE
                            var accumDx = 0f
                            var accumDy = 0f
                            val touchSlop = viewConfiguration.touchSlop
                            val startPosMs = latestPlayer.currentPosition.coerceAtLeast(0L)
                            val totalDurMs = latestPlayer.duration.coerceAtLeast(0L)
                            var seekTargetMs = startPosMs
                            var volumeAccumulator = audioManager
                                .getStreamVolume(AudioManager.STREAM_MUSIC)
                                .toFloat() / maxVolume.toFloat()

                            var prevPinchDist = 0f
                            var prevMidX = 0f
                            var prevMidY = 0f

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) {
                                    if (axis == ActiveDragAxis.HORIZONTAL_SEEK && totalDurMs > 0L) {
                                        latestPlayer.seekTo(seekTargetMs)
                                        positionMs = seekTargetMs
                                    }
                                    if (axis != ActiveDragAxis.NONE) {
                                        gestureHud = null
                                    }
                                    break
                                }

                                if (pressed.size >= 2) {
                                    val p1 = pressed[0].position
                                    val p2 = pressed[1].position
                                    val dist = hypot((p1.x - p2.x).toDouble(), (p1.y - p2.y).toDouble()).toFloat()
                                    val midX = (p1.x + p2.x) / 2f
                                    val midY = (p1.y + p2.y) / 2f

                                    if (axis != ActiveDragAxis.PINCH_ZOOM) {
                                        axis = ActiveDragAxis.PINCH_ZOOM
                                        prevPinchDist = dist
                                        prevMidX = midX
                                        prevMidY = midY
                                    } else if (prevPinchDist > 10f && dist > 10f) {
                                        val factor = dist / prevPinchDist
                                        val nextZoom = (latestZoom * factor).coerceIn(
                                            PlayerEngineHelper.MIN_ZOOM,
                                            PlayerEngineHelper.MAX_ZOOM
                                        )
                                        val nextPanX = latestPanX + (midX - prevMidX)
                                        val nextPanY = latestPanY + (midY - prevMidY)
                                        viewModel.updateZoomAndPan(
                                            newZoom = nextZoom,
                                            newPanX = nextPanX,
                                            newPanY = nextPanY,
                                            containerWidth = widthPx,
                                            containerHeight = heightPx
                                        )
                                        gestureHud = GestureHudState.Zoom(nextZoom)
                                        prevPinchDist = dist
                                        prevMidX = midX
                                        prevMidY = midY
                                    }
                                    pressed.forEach { it.consume() }
                                    continue
                                }

                                if (axis == ActiveDragAxis.PINCH_ZOOM) {
                                    continue
                                }

                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                val delta = change.positionChange()
                                accumDx += delta.x
                                accumDy += delta.y

                                if (axis == ActiveDragAxis.NONE) {
                                    if (abs(accumDx) > touchSlop || abs(accumDy) > touchSlop) {
                                        axis = if (latestZoom > PlayerEngineHelper.MIN_ZOOM + 0.02f) {
                                            ActiveDragAxis.PAN_ZOOMED
                                        } else if (abs(accumDx) > abs(accumDy) * 1.15f) {
                                            ActiveDragAxis.HORIZONTAL_SEEK
                                        } else if (down.position.x < widthPx / 2f) {
                                            ActiveDragAxis.VERTICAL_BRIGHTNESS
                                        } else {
                                            ActiveDragAxis.VERTICAL_VOLUME
                                        }
                                    }
                                }

                                when (axis) {
                                    ActiveDragAxis.PAN_ZOOMED -> {
                                        change.consume()
                                        viewModel.updateZoomAndPan(
                                            newZoom = latestZoom,
                                            newPanX = latestPanX + delta.x,
                                            newPanY = latestPanY + delta.y,
                                            containerWidth = widthPx,
                                            containerHeight = heightPx
                                        )
                                    }
                                    ActiveDragAxis.HORIZONTAL_SEEK -> {
                                        if (totalDurMs > 0L) {
                                            change.consume()
                                            val maxSpanMs = minOf(totalDurMs, 90_000L).coerceAtLeast(15_000L)
                                            val deltaMs = ((accumDx / widthPx) * maxSpanMs).toLong()
                                            seekTargetMs = (startPosMs + deltaMs).coerceIn(0L, totalDurMs)
                                            gestureHud = GestureHudState.Seek(
                                                targetMs = seekTargetMs,
                                                durationMs = totalDurMs,
                                                deltaMs = seekTargetMs - startPosMs
                                            )
                                        }
                                    }
                                    ActiveDragAxis.VERTICAL_BRIGHTNESS -> {
                                        change.consume()
                                        val deltaFrac = -delta.y / (heightPx * 0.72f)
                                        adjustBrightnessBy(deltaFrac)
                                    }
                                    ActiveDragAxis.VERTICAL_VOLUME -> {
                                        change.consume()
                                        val deltaFrac = -delta.y / (heightPx * 0.72f)
                                        volumeAccumulator = (volumeAccumulator + deltaFrac).coerceIn(0f, 1f)
                                        val targetStep = (volumeAccumulator * maxVolume).roundToInt()
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
                                        gestureHud = GestureHudState.Volume(volumeAccumulator)
                                    }
                                    ActiveDragAxis.NONE, ActiveDragAxis.PINCH_ZOOM -> Unit
                                }
                            }
                        }
                    }
            )
        }

        // Kesan kilat halus semasa tangkapan skrin
        AnimatedVisibility(
            visible = showShutterFlash && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.35f))
            )
        }

        if (isBuffering && errorState == null && !isInPipMode) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(44.dp)
            )
        }

        AnimatedVisibility(
            visible = doubleTapBadge != null && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(
                if (doubleTapBadge?.first == true) Alignment.CenterEnd else Alignment.CenterStart
            )
        ) {
            doubleTapBadge?.let { (isForward, secs) ->
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = CircleShape,
                    modifier = Modifier.padding(horizontal = 42.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = if (isForward) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = stringResource(
                                if (isForward) R.string.gesture_seek_forward else R.string.gesture_seek_back,
                                secs
                            ),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        gestureHud?.let { hud ->
            if (!isInPipMode) {
                GestureOverlayHud(
                    hud = hud,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        if (isLocked && !isInPipMode && errorState == null) {
            AnimatedVisibility(
                visible = showUnlockButton,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .safeDrawingPadding()
                    .padding(16.dp)
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.clickable {
                        isLocked = false
                        showUnlockButton = false
                        controlsVisible = true
                        controlsTouchTick++
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LockOpen,
                            contentDescription = stringResource(R.string.player_unlock),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.player_locked_hint),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible && !isLocked && !isInPipMode && errorState == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(104.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                            )
                        )
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(148.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f))
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .safeDrawingPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { performExit() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = Color.White
                            )
                        }
                        Text(
                            text = currentVideo?.title.orEmpty(),
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (decoderInfo.hasAnyDecoder) {
                            val isSw = decoderInfo.badgeIsSw
                            Surface(
                                color = (if (isSw) StatusWarning else StatusSuccess).copy(alpha = 0.25f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .clickable {
                                        controlsTouchTick++
                                        sheetTab = PlayerSheetTab.DECODER
                                    }
                            ) {
                                Text(
                                    text = stringResource(if (isSw) R.string.decoder_badge_sw else R.string.decoder_badge_hw),
                                    color = if (isSw) StatusWarning else StatusSuccess,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                        IconButton(onClick = {
                            controlsTouchTick++
                            sheetTab = PlayerSheetTab.AUDIO
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.Audiotrack,
                                contentDescription = stringResource(R.string.player_audio_tracks),
                                tint = Color.White
                            )
                        }
                        IconButton(onClick = {
                            controlsTouchTick++
                            sheetTab = PlayerSheetTab.SUBTITLES
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.Subtitles,
                                contentDescription = stringResource(R.string.player_subtitles),
                                tint = Color.White
                            )
                        }
                        IconButton(onClick = {
                            controlsTouchTick++
                            sheetTab = PlayerSheetTab.DECODER
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.action_more_options),
                                tint = Color.White
                            )
                        }
                    }

                    if (zoomScale > PlayerEngineHelper.MIN_ZOOM + 0.02f && latestScreenshot == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.clickable {
                                    controlsTouchTick++
                                    viewModel.resetZoom()
                                    gestureHud = GestureHudState.Zoom(PlayerEngineHelper.MIN_ZOOM)
                                    zoomToastTick++
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CenterFocusStrong,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.player_zoom_reset_chip,
                                            PlayerEngineHelper.formatZoomLabel(zoomScale)
                                        ),
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                // Butang Tangkapan Skrin Terapung Ringan (tepi kanan)
                Surface(
                    color = Color.Black.copy(alpha = 0.56f),
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .safeDrawingPadding()
                        .padding(end = 14.dp)
                        .size(46.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !isCapturingScreenshot) {
                            captureScreenshot()
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isCapturingScreenshot) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.PhotoCamera,
                                contentDescription = stringResource(R.string.player_screenshot),
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    if (viewModel.hasPrevious()) {
                        IconButton(
                            onClick = {
                                controlsTouchTick++
                                viewModel.playPrevious(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.4f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = stringResource(R.string.player_previous),
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { performSeekDelta(-viewModel.doubleTapSeekSeconds * 1000L) },
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.4f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Replay10,
                            contentDescription = stringResource(R.string.player_rewind, viewModel.doubleTapSeekSeconds),
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            controlsTouchTick++
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        },
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.9f))
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(if (isPlaying) R.string.player_pause else R.string.player_play),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(40.dp)
                        )
                    }

                    IconButton(
                        onClick = { performSeekDelta(viewModel.doubleTapSeekSeconds * 1000L) },
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.4f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forward10,
                            contentDescription = stringResource(R.string.player_forward, viewModel.doubleTapSeekSeconds),
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    if (viewModel.hasNext()) {
                        IconButton(
                            onClick = {
                                controlsTouchTick++
                                viewModel.playNext(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.4f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = stringResource(R.string.player_next),
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .safeDrawingPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    val shownPos = if (isUserDraggingSeek) dragSeekMs else positionMs
                    val safeMax = durationMs.coerceAtLeast(1L).toFloat()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = FormatUtils.formatDuration(shownPos),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.width(52.dp)
                        )
                        Slider(
                            value = shownPos.toFloat().coerceIn(0f, safeMax),
                            onValueChange = { value ->
                                isUserDraggingSeek = true
                                dragSeekMs = value.toLong()
                                controlsTouchTick++
                            },
                            onValueChangeFinished = {
                                exoPlayer.seekTo(dragSeekMs)
                                positionMs = dragSeekMs
                                isUserDraggingSeek = false
                                controlsTouchTick++
                            },
                            valueRange = 0f..safeMax,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = FormatUtils.formatDuration(durationMs),
                            color = Color.White.copy(alpha = 0.9f),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.width(52.dp)
                        )
                    }

                    val isZoomed = zoomScale > PlayerEngineHelper.MIN_ZOOM + 0.02f

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BottomActionItem(
                            icon = Icons.Rounded.Lock,
                            label = stringResource(R.string.player_lock),
                            onClick = {
                                isLocked = true
                                showUnlockButton = true
                                controlsVisible = false
                            },
                            modifier = Modifier.weight(1f)
                        )
                        BottomActionItem(
                            icon = Icons.Rounded.ScreenRotation,
                            label = stringResource(
                                when (orientationMode) {
                                    OrientationMode.AUTO -> R.string.orient_auto
                                    OrientationMode.LANDSCAPE -> R.string.orient_landscape
                                    OrientationMode.PORTRAIT -> R.string.orient_portrait
                                }
                            ),
                            onClick = {
                                controlsTouchTick++
                                viewModel.cycleOrientationMode()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        BottomActionItem(
                            icon = Icons.Rounded.PictureInPictureAlt,
                            label = "PiP",
                            onClick = {
                                val entered = pipController.requestEnterPip(
                                    videoWidth = decoderInfo.videoWidth,
                                    videoHeight = decoderInfo.videoHeight,
                                    isPlaying = exoPlayer.isPlaying
                                )
                                if (!entered) {
                                    Toast.makeText(context, msgPipUnavailable, Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        BottomActionItem(
                            icon = Icons.Rounded.AspectRatio,
                            label = stringResource(
                                when (aspectMode) {
                                    AspectMode.FIT -> R.string.aspect_fit
                                    AspectMode.FILL -> R.string.aspect_fill
                                    AspectMode.ZOOM -> R.string.aspect_zoom
                                }
                            ),
                            onClick = {
                                controlsTouchTick++
                                viewModel.cycleAspectMode()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        BottomActionItem(
                            icon = Icons.Rounded.ZoomIn,
                            label = if (isZoomed) {
                                PlayerEngineHelper.formatZoomLabel(zoomScale)
                            } else {
                                stringResource(R.string.player_zoom)
                            },
                            highlighted = isZoomed,
                            onClick = {
                                controlsTouchTick++
                                val nextZoom = viewModel.cycleZoom(
                                    containerWidth = containerSize.width.toFloat(),
                                    containerHeight = containerSize.height.toFloat()
                                )
                                gestureHud = GestureHudState.Zoom(nextZoom)
                                zoomToastTick++
                            },
                            modifier = Modifier.weight(1f)
                        )
                        BottomActionItem(
                            icon = Icons.Rounded.Speed,
                            label = PlayerEngineHelper.formatSpeedLabel(playbackSpeed),
                            onClick = {
                                controlsTouchTick++
                                sheetTab = PlayerSheetTab.SPEED
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Cip pengesahan tangkapan skrin dengan butang Kongsi pantas
        AnimatedVisibility(
            visible = latestScreenshot != null && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(top = 56.dp, start = 16.dp, end = 16.dp)
        ) {
            latestScreenshot?.let { shot ->
                val isZoomShot = shot.zoomScale > PlayerEngineHelper.MIN_ZOOM + 0.02f
                val labelText = if (isZoomShot) {
                    stringResource(
                        R.string.screenshot_saved_zoomed,
                        PlayerEngineHelper.formatZoomLabel(shot.zoomScale)
                    )
                } else {
                    stringResource(R.string.screenshot_saved)
                }

                Surface(
                    color = Color.Black.copy(alpha = 0.82f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = StatusSuccess,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = labelText,
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.clickable {
                                val ok = VideoScreenshotHelper.shareScreenshot(
                                    context = context,
                                    uri = shot.uri,
                                    chooserTitle = msgScreenshotShareChooser
                                )
                                if (!ok) {
                                    Toast.makeText(context, msgShareError, Toast.LENGTH_SHORT).show()
                                }
                                latestScreenshot = null
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stringResource(R.string.action_share),
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        errorState?.let { err ->
            if (!isInPipMode) {
                PlayerErrorOverlay(
                    errorState = err,
                    video = currentVideo,
                    onTrySoftwareMode = {
                        Toast.makeText(context, msgSwitchingSw, Toast.LENGTH_SHORT).show()
                        viewModel.switchDecoderMode(DecoderPreference.FORCE_SW, exoPlayer.currentPosition)
                    },
                    onRetry = {
                        viewModel.clearError(exoPlayer.currentPosition)
                        exoPlayer.prepare()
                        exoPlayer.playWhenReady = true
                    },
                    onOpenExternal = { openExternalPlayer() },
                    onBack = { performExit() }
                )
            }
        }
    }

    pendingResumeMs?.let { posMs ->
        if (!isInPipMode) {
            ResumePromptDialog(
                positionMs = posMs,
                onResume = {
                    viewModel.confirmResumeFromPrompt()
                    exoPlayer.seekTo(posMs)
                    exoPlayer.playWhenReady = true
                },
                onRestart = {
                    viewModel.dismissResumePromptRestart()
                    exoPlayer.seekTo(0L)
                    exoPlayer.playWhenReady = true
                }
            )
        }
    }

    sheetTab?.let { activeTab ->
        PlayerOptionsBottomSheet(
            initialTab = activeTab,
            video = currentVideo,
            audioTracks = audioTracks,
            subtitleTracks = subtitleTracks,
            subtitlesDisabled = subtitlesDisabled,
            externalSubtitle = externalSubtitle,
            subtitleSizeSp = subtitleSizeSp,
            subtitleBgStyle = subtitleBgStyle,
            playbackSpeed = playbackSpeed,
            decoderPreference = decoderPreference,
            decoderInfo = decoderInfo,
            onSelectAudioTrack = { track ->
                val group = exoPlayer.currentTracks.groups.getOrNull(track.groupIndex) ?: return@PlayerOptionsBottomSheet
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                    .addOverride(TrackSelectionOverride(group.mediaTrackGroup, track.trackIndex))
                    .build()
            },
            onDisableSubtitles = {
                subtitlesDisabled = true
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
            },
            onSelectSubtitleTrack = { track ->
                subtitlesDisabled = false
                val group = exoPlayer.currentTracks.groups.getOrNull(track.groupIndex) ?: return@PlayerOptionsBottomSheet
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .addOverride(TrackSelectionOverride(group.mediaTrackGroup, track.trackIndex))
                    .build()
            },
            onPickExternalSubtitle = {
                runCatching { openSubtitleLauncher.launch(arrayOf("*/*")) }
                    .onFailure {
                        Toast.makeText(context, msgInvalidSub, Toast.LENGTH_SHORT).show()
                    }
            },
            onSubtitleSizeChange = { viewModel.setSubtitleTextSize(it) },
            onSubtitleBgStyleChange = { viewModel.setSubtitleBgStyle(it) },
            onSpeedSelected = { viewModel.setPlaybackSpeed(it) },
            onDecoderModeSelected = { newMode ->
                if (newMode != decoderPreference) {
                    Toast.makeText(
                        context,
                        if (newMode == DecoderPreference.FORCE_SW) msgSwitchingSw else msgSwitchingHw,
                        Toast.LENGTH_SHORT
                    ).show()
                    viewModel.switchDecoderMode(newMode, exoPlayer.currentPosition)
                }
            },
            onDismiss = {
                sheetTab = null
                controlsTouchTick++
            }
        )
    }
}

@OptIn(UnstableApi::class)
private fun applyVideoZoomTransform(
    playerView: PlayerView,
    zoom: Float,
    panX: Float,
    panY: Float
) {
    val safeZoom = zoom.coerceIn(PlayerEngineHelper.MIN_ZOOM, PlayerEngineHelper.MAX_ZOOM)
    val effectivePanX = if (safeZoom <= PlayerEngineHelper.MIN_ZOOM + 0.01f) 0f else panX
    val effectivePanY = if (safeZoom <= PlayerEngineHelper.MIN_ZOOM + 0.01f) 0f else panY
    val surfaceParent = (playerView.videoSurfaceView?.parent as? View)?.takeIf { it !== playerView }
    val targetView = surfaceParent ?: playerView.videoSurfaceView
    targetView?.apply {
        scaleX = safeZoom
        scaleY = safeZoom
        translationX = effectivePanX
        translationY = effectivePanY
    }
}

@Composable
private fun BottomActionItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier
) {
    val tint = if (highlighted) MaterialTheme.colorScheme.primary else Color.White
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = if (highlighted) tint else Color.White.copy(alpha = 0.9f),
            fontSize = 10.sp,
            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun GestureOverlayHud(
    hud: GestureHudState,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.Black.copy(alpha = 0.72f),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        when (hud) {
            is GestureHudState.Brightness -> {
                val percent = (hud.fraction * 100f).roundToInt().coerceIn(0, 100)
                Column(
                    modifier = Modifier
                        .width(148.dp)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Brightness6,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "${stringResource(R.string.gesture_brightness)} $percent%",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    LinearProgressIndicator(
                        progress = { hud.fraction.coerceIn(0f, 1f) },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.White.copy(alpha = 0.25f),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            is GestureHudState.Volume -> {
                val percent = (hud.fraction * 100f).roundToInt().coerceIn(0, 100)
                Column(
                    modifier = Modifier
                        .width(148.dp)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (percent == 0) Icons.AutoMirrored.Rounded.VolumeMute else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "${stringResource(R.string.gesture_volume)} $percent%",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    LinearProgressIndicator(
                        progress = { hud.fraction.coerceIn(0f, 1f) },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.White.copy(alpha = 0.25f),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            is GestureHudState.Seek -> {
                val sign = if (hud.deltaMs >= 0L) "+" else "-"
                val absDelta = FormatUtils.formatDuration(abs(hud.deltaMs))
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${FormatUtils.formatDuration(hud.targetMs)} / ${FormatUtils.formatDuration(hud.durationMs)}",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$sign$absDelta",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            is GestureHudState.Zoom -> {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ZoomIn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "${stringResource(R.string.player_zoom)} ${PlayerEngineHelper.formatZoomLabel(hud.scale)}",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
