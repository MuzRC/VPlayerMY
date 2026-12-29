package com.muzrc.vplayermy.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SubtitlesOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muzrc.vplayermy.R
import com.muzrc.vplayermy.core.media.FormatUtils
import com.muzrc.vplayermy.core.player.DecoderRuntimeInfo
import com.muzrc.vplayermy.core.player.ExternalSubtitle
import com.muzrc.vplayermy.core.player.PlaybackTrackInfo
import com.muzrc.vplayermy.core.player.PlayerEngineHelper
import com.muzrc.vplayermy.core.prefs.DecoderPreference
import com.muzrc.vplayermy.core.prefs.SubtitleBgStyle
import com.muzrc.vplayermy.data.model.VideoItem
import com.muzrc.vplayermy.ui.theme.StatusError
import com.muzrc.vplayermy.ui.theme.StatusSuccess
import com.muzrc.vplayermy.ui.theme.StatusWarning
import kotlin.math.roundToInt

enum class PlayerSheetTab(val index: Int) {
    AUDIO(0),
    SUBTITLES(1),
    SPEED(2),
    DECODER(3)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerOptionsBottomSheet(
    initialTab: PlayerSheetTab,
    video: VideoItem?,
    audioTracks: List<PlaybackTrackInfo>,
    subtitleTracks: List<PlaybackTrackInfo>,
    subtitlesDisabled: Boolean,
    externalSubtitle: ExternalSubtitle?,
    subtitleSizeSp: Float,
    subtitleBgStyle: SubtitleBgStyle,
    playbackSpeed: Float,
    decoderPreference: DecoderPreference,
    decoderInfo: DecoderRuntimeInfo,
    onSelectAudioTrack: (PlaybackTrackInfo) -> Unit,
    onDisableSubtitles: () -> Unit,
    onSelectSubtitleTrack: (PlaybackTrackInfo) -> Unit,
    onPickExternalSubtitle: () -> Unit,
    onSubtitleSizeChange: (Float) -> Unit,
    onSubtitleBgStyleChange: (SubtitleBgStyle) -> Unit,
    onSpeedSelected: (Float) -> Unit,
    onDecoderModeSelected: (DecoderPreference) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.index) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp)
        ) {
            Text(
                text = stringResource(R.string.player_options_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            text = stringResource(R.string.tab_audio),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            text = stringResource(R.string.tab_subtitles),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = {
                        Text(
                            text = stringResource(R.string.tab_speed),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = {
                        Text(
                            text = stringResource(R.string.tab_decoder),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (selectedTab) {
                    0 -> AudioTracksContent(
                        tracks = audioTracks,
                        onSelect = {
                            onSelectAudioTrack(it)
                            onDismiss()
                        }
                    )
                    1 -> SubtitlesContent(
                        tracks = subtitleTracks,
                        subtitlesDisabled = subtitlesDisabled,
                        externalSubtitle = externalSubtitle,
                        sizeSp = subtitleSizeSp,
                        bgStyle = subtitleBgStyle,
                        onDisable = {
                            onDisableSubtitles()
                            onDismiss()
                        },
                        onSelect = {
                            onSelectSubtitleTrack(it)
                            onDismiss()
                        },
                        onPickExternal = {
                            onPickExternalSubtitle()
                        },
                        onSizeChange = onSubtitleSizeChange,
                        onBgStyleChange = onSubtitleBgStyleChange
                    )
                    2 -> SpeedContent(
                        currentSpeed = playbackSpeed,
                        onSelect = {
                            onSpeedSelected(it)
                            onDismiss()
                        }
                    )
                    3 -> DecoderContent(
                        video = video,
                        decoderPreference = decoderPreference,
                        decoderInfo = decoderInfo,
                        onSelectMode = {
                            onDecoderModeSelected(it)
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioTracksContent(
    tracks: List<PlaybackTrackInfo>,
    onSelect: (PlaybackTrackInfo) -> Unit
) {
    if (tracks.isEmpty()) {
        Text(
            text = stringResource(R.string.track_none_found),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 12.dp)
        )
        return
    }
    tracks.forEach { track ->
        TrackRow(
            title = track.displayLabel,
            subtitle = buildString {
                append(track.detail)
                if (!track.isSupported) {
                    if (isNotEmpty()) append(" • ")
                    append(stringResource(R.string.track_unsupported))
                }
            },
            selected = track.isSelected,
            enabled = track.isSupported,
            onClick = { if (track.isSupported) onSelect(track) }
        )
    }
}

@Composable
private fun SubtitlesContent(
    tracks: List<PlaybackTrackInfo>,
    subtitlesDisabled: Boolean,
    externalSubtitle: ExternalSubtitle?,
    sizeSp: Float,
    bgStyle: SubtitleBgStyle,
    onDisable: () -> Unit,
    onSelect: (PlaybackTrackInfo) -> Unit,
    onPickExternal: () -> Unit,
    onSizeChange: (Float) -> Unit,
    onBgStyleChange: (SubtitleBgStyle) -> Unit
) {
    OutlinedButton(
        onClick = onPickExternal,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = Icons.Rounded.FolderOpen,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.subtitle_load_external))
    }

    if (externalSubtitle != null) {
        Text(
            text = stringResource(R.string.subtitle_external_loaded, externalSubtitle.displayName),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onDisable)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.SubtitlesOff,
            contentDescription = null,
            tint = if (subtitlesDisabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.subtitle_off),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (subtitlesDisabled) FontWeight.SemiBold else FontWeight.Normal,
            color = if (subtitlesDisabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (subtitlesDisabled) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }

    tracks.forEach { track ->
        TrackRow(
            title = track.displayLabel,
            subtitle = track.detail,
            selected = !subtitlesDisabled && track.isSelected,
            enabled = track.isSupported,
            onClick = { if (track.isSupported) onSelect(track) }
        )
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

    Text(
        text = stringResource(R.string.subtitle_size_label, sizeSp.roundToInt()),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium
    )
    Slider(
        value = sizeSp,
        onValueChange = onSizeChange,
        valueRange = 12f..32f,
        steps = 9
    )

    Text(
        text = stringResource(R.string.subtitle_bg_label),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = bgStyle == SubtitleBgStyle.TRANSPARENT,
            onClick = { onBgStyleChange(SubtitleBgStyle.TRANSPARENT) },
            label = { Text(stringResource(R.string.subtitle_bg_transparent)) }
        )
        FilterChip(
            selected = bgStyle == SubtitleBgStyle.SEMI_DARK,
            onClick = { onBgStyleChange(SubtitleBgStyle.SEMI_DARK) },
            label = { Text(stringResource(R.string.subtitle_bg_semi_dark)) }
        )
        FilterChip(
            selected = bgStyle == SubtitleBgStyle.DROP_SHADOW,
            onClick = { onBgStyleChange(SubtitleBgStyle.DROP_SHADOW) },
            label = { Text(stringResource(R.string.subtitle_bg_drop_shadow)) }
        )
    }
}

@Composable
private fun SpeedContent(
    currentSpeed: Float,
    onSelect: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PlayerEngineHelper.PLAYBACK_SPEEDS.forEach { speed ->
            val selected = kotlin.math.abs(speed - currentSpeed) < 0.01f
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(speed) }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = PlayerEngineHelper.formatSpeedLabel(speed),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun DecoderContent(
    video: VideoItem?,
    decoderPreference: DecoderPreference,
    decoderInfo: DecoderRuntimeInfo,
    onSelectMode: (DecoderPreference) -> Unit
) {
    Text(
        text = stringResource(R.string.decoder_mode_label),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = decoderPreference == DecoderPreference.AUTO_HW_FIRST,
            onClick = { onSelectMode(DecoderPreference.AUTO_HW_FIRST) },
            label = { Text(stringResource(R.string.decoder_mode_auto_hw)) }
        )
        FilterChip(
            selected = decoderPreference == DecoderPreference.FORCE_SW,
            onClick = { onSelectMode(DecoderPreference.FORCE_SW) },
            label = { Text(stringResource(R.string.decoder_mode_force_sw)) }
        )
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

    val initText = stringResource(R.string.decoder_active_none)
    val hwBadge = stringResource(R.string.decoder_badge_hw)
    val swBadge = stringResource(R.string.decoder_badge_sw)

    DecoderDetailRow(
        label = stringResource(R.string.decoder_video_label),
        value = if (decoderInfo.videoDecoderName.isNotBlank()) {
            val tag = if (decoderInfo.isVideoSoftware) swBadge else hwBadge
            "[$tag] ${decoderInfo.videoDecoderName}"
        } else initText,
        highlightColor = when {
            !decoderInfo.activeVideoKnown -> MaterialTheme.colorScheme.onSurfaceVariant
            decoderInfo.isVideoSoftware -> StatusWarning
            else -> StatusSuccess
        }
    )

    DecoderDetailRow(
        label = stringResource(R.string.decoder_audio_label),
        value = if (decoderInfo.audioDecoderName.isNotBlank()) {
            val tag = if (decoderInfo.isAudioSoftware) swBadge else hwBadge
            "[$tag] ${decoderInfo.audioDecoderName}"
        } else initText,
        highlightColor = when {
            decoderInfo.audioDecoderName.isBlank() -> MaterialTheme.colorScheme.onSurfaceVariant
            decoderInfo.isAudioSoftware -> StatusWarning
            else -> StatusSuccess
        }
    )

    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

    Text(
        text = stringResource(R.string.decoder_codec_info),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold
    )

    if (decoderInfo.videoFormatSummary.isNotBlank()) {
        DecoderDetailRow(
            label = stringResource(R.string.decoder_video_format),
            value = decoderInfo.videoFormatSummary
        )
    }
    if (decoderInfo.audioFormatSummary.isNotBlank()) {
        DecoderDetailRow(
            label = stringResource(R.string.decoder_audio_format),
            value = decoderInfo.audioFormatSummary
        )
    }
    if (video != null) {
        val fileMeta = FormatUtils.buildMetaLine(
            width = video.width,
            height = video.height,
            container = video.container,
            sizeBytes = video.sizeBytes
        )
        if (fileMeta.isNotEmpty()) {
            DecoderDetailRow(
                label = stringResource(R.string.info_container),
                value = fileMeta
            )
        }
    }
}

@Composable
private fun TrackRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    selected -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DecoderDetailRow(
    label: String,
    value: String,
    highlightColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = highlightColor
        )
    }
}

@Composable
fun ResumePromptDialog(
    positionMs: Long,
    onResume: () -> Unit,
    onRestart: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onRestart,
        title = { Text(stringResource(R.string.resume_dialog_title)) },
        text = {
            Text(
                stringResource(
                    R.string.resume_dialog_body,
                    FormatUtils.formatDuration(positionMs)
                )
            )
        },
        confirmButton = {
            TextButton(onClick = onResume) {
                Text(stringResource(R.string.resume_dialog_continue))
            }
        },
        dismissButton = {
            TextButton(onClick = onRestart) {
                Text(stringResource(R.string.resume_dialog_restart))
            }
        }
    )
}

@Composable
fun PlayerErrorOverlay(
    errorState: PlaybackErrorState,
    video: VideoItem?,
    onTrySoftwareMode: () -> Unit,
    onRetry: () -> Unit,
    onOpenExternal: () -> Unit,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.88f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = StatusError,
                    modifier = Modifier.size(40.dp)
                )
                Text(
                    text = stringResource(R.string.player_error_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.player_error_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = errorState.codeName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = StatusWarning
                        )
                        if (errorState.message.isNotBlank()) {
                            Text(
                                text = errorState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (video != null) {
                            val meta = FormatUtils.buildMetaLine(
                                width = video.width,
                                height = video.height,
                                container = video.container,
                                sizeBytes = video.sizeBytes
                            )
                            if (meta.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (!errorState.wasSoftwareMode) {
                    Button(
                        onClick = onTrySoftwareMode,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.player_error_try_sw))
                    }
                }

                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.player_error_retry))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = onBack) {
                        Text(stringResource(R.string.action_back))
                    }
                    TextButton(onClick = onOpenExternal) {
                        Text(stringResource(R.string.player_error_open_external))
                    }
                }
            }
        }
    }
}
