package com.muzrc.vplayermy.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muzrc.vplayermy.R
import com.muzrc.vplayermy.core.media.FormatUtils
import com.muzrc.vplayermy.data.model.VideoItem

@Composable
fun VideoInfoDialog(
    video: VideoItem,
    onDismiss: () -> Unit
) {
    val unknown = stringResource(R.string.info_unknown)
    val resolutionText = if (video.width > 0 && video.height > 0) {
        val label = FormatUtils.formatResolution(video.width, video.height)
        "${video.width} × ${video.height}" + if (label.isNotEmpty()) " ($label)" else ""
    } else {
        unknown
    }
    val watchStatus = when {
        video.isWatched -> stringResource(R.string.status_watched)
        video.hasResumeProgress -> stringResource(
            R.string.status_in_progress,
            FormatUtils.formatDuration(video.resumePositionMs)
        )
        else -> stringResource(R.string.status_unwatched)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.info_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InfoField(stringResource(R.string.info_name), video.displayName)
                InfoField(stringResource(R.string.info_folder), video.folderPath.ifBlank { video.folderName })
                InfoField(stringResource(R.string.info_resolution), resolutionText)
                InfoField(stringResource(R.string.info_container), video.container.ifBlank { unknown })
                InfoField(stringResource(R.string.info_mime), video.mimeType.ifBlank { unknown })
                InfoField(stringResource(R.string.info_size), FormatUtils.formatFileSize(video.sizeBytes))
                InfoField(stringResource(R.string.info_duration), FormatUtils.formatDuration(video.durationMs))
                InfoField(stringResource(R.string.info_modified), FormatUtils.formatDateShort(video.dateModifiedMs))
                InfoField(stringResource(R.string.info_status), watchStatus)
                InfoField(stringResource(R.string.info_uri), video.uri)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
fun ConfirmDeleteDialog(
    video: VideoItem,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_confirm_title)) },
        text = {
            Text(stringResource(R.string.delete_confirm_body, video.displayName))
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text(stringResource(R.string.action_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun InfoField(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
