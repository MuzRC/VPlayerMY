package com.muzrc.vplayermy.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muzrc.vplayermy.BuildConfig
import com.muzrc.vplayermy.R
import com.muzrc.vplayermy.core.media.FormatUtils
import com.muzrc.vplayermy.core.updater.UpdateCheckResult
import com.muzrc.vplayermy.service.ApkDownloadState
import com.muzrc.vplayermy.ui.theme.StatusError
import com.muzrc.vplayermy.ui.theme.StatusSuccess
import com.muzrc.vplayermy.ui.theme.StatusWarning

@Composable
fun UpdateDialog(
    isChecking: Boolean,
    checkResult: UpdateCheckResult?,
    downloadState: ApkDownloadState,
    canInstallPackages: Boolean,
    onStartDownload: (url: String, versionName: String) -> Unit,
    onCancelDownload: () -> Unit,
    onInstallNow: (filePath: String) -> Unit,
    onGrantInstallPermission: () -> Unit,
    onRetryCheck: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDownloading = downloadState is ApkDownloadState.Downloading

    AlertDialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        icon = {
            val (icon, tint) = when {
                downloadState is ApkDownloadState.Completed -> Icons.Rounded.InstallMobile to StatusSuccess
                downloadState is ApkDownloadState.Failed || checkResult is UpdateCheckResult.Error ->
                    Icons.Rounded.ErrorOutline to StatusError
                checkResult is UpdateCheckResult.UpToDate -> Icons.Rounded.CheckCircle to StatusSuccess
                else -> Icons.Rounded.SystemUpdate to MaterialTheme.colorScheme.primary
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            val titleText = when {
                downloadState is ApkDownloadState.Downloading ->
                    stringResource(R.string.update_dialog_downloading, downloadState.versionName)
                downloadState is ApkDownloadState.Completed ->
                    stringResource(R.string.update_dialog_ready, downloadState.versionName)
                downloadState is ApkDownloadState.Failed ->
                    stringResource(R.string.update_dialog_failed)
                isChecking -> stringResource(R.string.update_dialog_checking)
                checkResult is UpdateCheckResult.UpdateAvailable ->
                    stringResource(R.string.update_dialog_available, checkResult.info.latestVersion)
                checkResult is UpdateCheckResult.UpToDate ->
                    stringResource(R.string.update_dialog_up_to_date)
                checkResult is UpdateCheckResult.Error ->
                    stringResource(R.string.update_dialog_failed)
                else -> stringResource(R.string.action_check_update)
            }
            Text(text = titleText, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    downloadState is ApkDownloadState.Downloading -> {
                        Text(
                            text = stringResource(R.string.update_screen_off_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (downloadState.totalBytes > 0L) {
                            LinearProgressIndicator(
                                progress = { (downloadState.progressPercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "${FormatUtils.formatFileSize(downloadState.downloadedBytes)} / ${FormatUtils.formatFileSize(downloadState.totalBytes)} (${downloadState.progressPercent}%)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text(
                                text = FormatUtils.formatFileSize(downloadState.downloadedBytes),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    downloadState is ApkDownloadState.Completed -> {
                        Text(
                            text = stringResource(R.string.update_ready_body),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (!canInstallPackages) {
                            Surface(
                                color = StatusWarning.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(R.string.update_perm_install_needed),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusWarning,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }

                    downloadState is ApkDownloadState.Failed -> {
                        Text(
                            text = downloadState.reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    isChecking -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                            Text(
                                text = stringResource(R.string.update_checking_github),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    checkResult is UpdateCheckResult.UpToDate -> {
                        Text(
                            text = stringResource(
                                R.string.update_up_to_date_body,
                                checkResult.currentVersion,
                                checkResult.currentCode
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    checkResult is UpdateCheckResult.Error -> {
                        Text(
                            text = stringResource(R.string.update_check_error_body, checkResult.message),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    checkResult is UpdateCheckResult.UpdateAvailable -> {
                        val info = checkResult.info
                        Text(
                            text = stringResource(
                                R.string.update_version_compare,
                                BuildConfig.VERSION_NAME,
                                BuildConfig.VERSION_CODE,
                                info.latestVersion,
                                info.versionCode
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.update_abi_selected, info.matchedAbi),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        if (info.releaseNotes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.update_release_notes_label),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = info.releaseNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            when {
                downloadState is ApkDownloadState.Downloading -> {
                    TextButton(onClick = onCancelDownload) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                downloadState is ApkDownloadState.Completed -> {
                    if (canInstallPackages) {
                        Button(onClick = { onInstallNow(downloadState.filePath) }) {
                            Icon(
                                imageVector = Icons.Rounded.InstallMobile,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.update_btn_install_now))
                        }
                    } else {
                        Button(onClick = onGrantInstallPermission) {
                            Text(stringResource(R.string.update_btn_allow_install))
                        }
                    }
                }
                downloadState is ApkDownloadState.Failed || checkResult is UpdateCheckResult.Error -> {
                    TextButton(onClick = onRetryCheck) {
                        Text(stringResource(R.string.player_error_retry))
                    }
                }
                checkResult is UpdateCheckResult.UpdateAvailable -> {
                    Button(
                        onClick = {
                            onStartDownload(
                                checkResult.info.downloadUrl,
                                checkResult.info.latestVersion
                            )
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.update_btn_download_install))
                    }
                }
                else -> {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            }
        },
        dismissButton = {
            if (downloadState is ApkDownloadState.Completed ||
                downloadState is ApkDownloadState.Failed ||
                checkResult is UpdateCheckResult.UpdateAvailable ||
                checkResult is UpdateCheckResult.Error
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_close))
                }
            }
        }
    )
}
