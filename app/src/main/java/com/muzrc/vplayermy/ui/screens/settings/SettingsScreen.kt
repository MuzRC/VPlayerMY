package com.muzrc.vplayermy.ui.screens.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.muzrc.vplayermy.BuildConfig
import com.muzrc.vplayermy.R
import com.muzrc.vplayermy.core.diagnostics.DeviceDecoderReport
import com.muzrc.vplayermy.core.locale.AppLanguage
import com.muzrc.vplayermy.core.media.FormatUtils
import com.muzrc.vplayermy.core.media.MediaPermissionHelper
import com.muzrc.vplayermy.core.prefs.AppPreferences
import com.muzrc.vplayermy.core.prefs.DecoderPreference
import com.muzrc.vplayermy.core.prefs.PlayerStartOrientation
import com.muzrc.vplayermy.core.prefs.ResumeBehavior
import com.muzrc.vplayermy.core.prefs.SubtitleBgStyle
import com.muzrc.vplayermy.core.prefs.ThemeMode
import com.muzrc.vplayermy.core.updater.ApkInstallerHelper
import com.muzrc.vplayermy.data.model.MediaPermissionState
import com.muzrc.vplayermy.data.repository.VideoRepository
import com.muzrc.vplayermy.service.ApkDownloadService
import com.muzrc.vplayermy.service.ApkDownloadState
import com.muzrc.vplayermy.ui.components.UpdateDialog
import com.muzrc.vplayermy.ui.theme.StatusSuccess
import com.muzrc.vplayermy.ui.theme.StatusWarning
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    repository: VideoRepository,
    currentLanguage: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(context, preferences, repository)
    )

    val themeMode by viewModel.themeMode.collectAsState()
    val isGridView by viewModel.isGridView.collectAsState()
    val resumeBehavior by viewModel.resumeBehavior.collectAsState()
    val autoPlayNext by viewModel.autoPlayNext.collectAsState()
    val doubleTapSeconds by viewModel.doubleTapSeekSeconds.collectAsState()
    val decoderPreference by viewModel.decoderPreference.collectAsState()
    val playerStartOrientation by viewModel.playerStartOrientation.collectAsState()
    val subtitleSizeSp by viewModel.subtitleTextSizeSp.collectAsState()
    val subtitleBgStyle by viewModel.subtitleBgStyle.collectAsState()
    val hiddenFolders by viewModel.hiddenFolders.collectAsState()
    val allVideos by viewModel.allVideos.collectAsState()
    val cacheBytes by viewModel.cacheBytes.collectAsState()
    val decoderReport by viewModel.decoderReport.collectAsState()
    val permissions by viewModel.permissionsOverview.collectAsState()
    val showUpdateDialog by viewModel.showUpdateDialog.collectAsState()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsState()
    val updateCheckResult by viewModel.updateCheckResult.collectAsState()
    val downloadState by viewModel.downloadState.collectAsState()

    var showDecoderDialog by remember { mutableStateOf(false) }

    val msgCacheCleared = stringResource(R.string.setting_cache_cleared)
    val msgInstallLaunchError = stringResource(R.string.update_err_install_launch)

    val mediaPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissions()
        viewModel.rescanLibrary()
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    // Segarkan status kebenaran & saiz cache apabila pengguna kembali dari Tetapan Android
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
                viewModel.refreshCacheSize()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Auto-install automatik apabila muat turun APK selesai (bebas install freeze)
    LaunchedEffect(downloadState) {
        val state = downloadState
        if (state is ApkDownloadState.Completed && ApkDownloadService.consumeAutoInstallPending()) {
            viewModel.refreshPermissions()
            if (ApkInstallerHelper.canRequestPackageInstalls(context)) {
                ApkInstallerHelper.launchInstall(context, File(state.filePath))
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.nav_settings),
                        fontWeight = FontWeight.SemiBold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // =================================================================
            // 1. MAIN BALIK (PLAYBACK)
            // =================================================================
            SettingsSectionCard(
                icon = Icons.Rounded.PlayCircle,
                title = stringResource(R.string.section_playback)
            ) {
                Text(
                    text = stringResource(R.string.setting_resume_behavior),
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
                        selected = resumeBehavior == ResumeBehavior.ALWAYS_RESUME,
                        onClick = { viewModel.setResumeBehavior(ResumeBehavior.ALWAYS_RESUME) },
                        label = { Text(stringResource(R.string.resume_always)) }
                    )
                    FilterChip(
                        selected = resumeBehavior == ResumeBehavior.ASK_FIRST,
                        onClick = { viewModel.setResumeBehavior(ResumeBehavior.ASK_FIRST) },
                        label = { Text(stringResource(R.string.resume_ask)) }
                    )
                    FilterChip(
                        selected = resumeBehavior == ResumeBehavior.START_OVER,
                        onClick = { viewModel.setResumeBehavior(ResumeBehavior.START_OVER) },
                        label = { Text(stringResource(R.string.resume_restart)) }
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.setting_on_video_end),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = stringResource(
                                if (autoPlayNext) R.string.setting_auto_next_on else R.string.setting_auto_next_off
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoPlayNext,
                        onCheckedChange = viewModel::setAutoPlayNext
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Text(
                    text = stringResource(R.string.setting_double_tap_seek),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15).forEach { sec ->
                        FilterChip(
                            selected = doubleTapSeconds == sec,
                            onClick = { viewModel.setDoubleTapSeekSeconds(sec) },
                            label = { Text(stringResource(R.string.seconds_short, sec)) }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Text(
                    text = stringResource(R.string.setting_default_decoder),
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
                        selected = decoderPreference == DecoderPreference.AUTO_HW_FIRST,
                        onClick = { viewModel.setDecoderPreference(DecoderPreference.AUTO_HW_FIRST) },
                        label = { Text(stringResource(R.string.decoder_mode_auto_hw)) }
                    )
                    FilterChip(
                        selected = decoderPreference == DecoderPreference.FORCE_SW,
                        onClick = { viewModel.setDecoderPreference(DecoderPreference.FORCE_SW) },
                        label = { Text(stringResource(R.string.decoder_mode_force_sw)) }
                    )
                }
            }

            // =================================================================
            // 2. PAPARAN (DISPLAY)
            // =================================================================
            SettingsSectionCard(
                icon = Icons.Rounded.Palette,
                title = stringResource(R.string.section_display)
            ) {
                Text(
                    text = stringResource(R.string.section_theme),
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
                        selected = themeMode == ThemeMode.DARK,
                        onClick = { viewModel.setThemeMode(ThemeMode.DARK) },
                        label = { Text(stringResource(R.string.theme_dark)) }
                    )
                    FilterChip(
                        selected = themeMode == ThemeMode.AMOLED,
                        onClick = { viewModel.setThemeMode(ThemeMode.AMOLED) },
                        label = { Text(stringResource(R.string.theme_amoled)) }
                    )
                    FilterChip(
                        selected = themeMode == ThemeMode.SYSTEM,
                        onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) },
                        label = { Text(stringResource(R.string.theme_system)) }
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Text(
                    text = stringResource(R.string.section_language),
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
                        selected = currentLanguage == AppLanguage.MALAY,
                        onClick = { onLanguageSelected(AppLanguage.MALAY) },
                        label = { Text(stringResource(R.string.lang_ms)) }
                    )
                    FilterChip(
                        selected = currentLanguage == AppLanguage.ENGLISH,
                        onClick = { onLanguageSelected(AppLanguage.ENGLISH) },
                        label = { Text(stringResource(R.string.lang_en)) }
                    )
                    FilterChip(
                        selected = currentLanguage == AppLanguage.SYSTEM,
                        onClick = { onLanguageSelected(AppLanguage.SYSTEM) },
                        label = { Text(stringResource(R.string.lang_system)) }
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Text(
                    text = stringResource(R.string.setting_default_view),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isGridView,
                        onClick = { viewModel.setGridView(false) },
                        label = { Text(stringResource(R.string.action_view_list)) }
                    )
                    FilterChip(
                        selected = isGridView,
                        onClick = { viewModel.setGridView(true) },
                        label = { Text(stringResource(R.string.action_view_grid)) }
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Text(
                    text = stringResource(R.string.setting_player_orientation),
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
                        selected = playerStartOrientation == PlayerStartOrientation.AUTO_VIDEO,
                        onClick = { viewModel.setPlayerStartOrientation(PlayerStartOrientation.AUTO_VIDEO) },
                        label = { Text(stringResource(R.string.orient_start_auto_video)) }
                    )
                    FilterChip(
                        selected = playerStartOrientation == PlayerStartOrientation.LANDSCAPE,
                        onClick = { viewModel.setPlayerStartOrientation(PlayerStartOrientation.LANDSCAPE) },
                        label = { Text(stringResource(R.string.orient_landscape)) }
                    )
                    FilterChip(
                        selected = playerStartOrientation == PlayerStartOrientation.SYSTEM,
                        onClick = { viewModel.setPlayerStartOrientation(PlayerStartOrientation.SYSTEM) },
                        label = { Text(stringResource(R.string.orient_start_system)) }
                    )
                }
            }

            // =================================================================
            // 3. SARIKATA (SUBTITLES)
            // =================================================================
            SettingsSectionCard(
                icon = Icons.Rounded.Subtitles,
                title = stringResource(R.string.section_subtitles)
            ) {
                Text(
                    text = stringResource(R.string.subtitle_size_label, subtitleSizeSp.roundToInt()),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Slider(
                    value = subtitleSizeSp,
                    onValueChange = viewModel::setSubtitleTextSize,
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
                        selected = subtitleBgStyle == SubtitleBgStyle.TRANSPARENT,
                        onClick = { viewModel.setSubtitleBgStyle(SubtitleBgStyle.TRANSPARENT) },
                        label = { Text(stringResource(R.string.subtitle_bg_transparent)) }
                    )
                    FilterChip(
                        selected = subtitleBgStyle == SubtitleBgStyle.SEMI_DARK,
                        onClick = { viewModel.setSubtitleBgStyle(SubtitleBgStyle.SEMI_DARK) },
                        label = { Text(stringResource(R.string.subtitle_bg_semi_dark)) }
                    )
                    FilterChip(
                        selected = subtitleBgStyle == SubtitleBgStyle.DROP_SHADOW,
                        onClick = { viewModel.setSubtitleBgStyle(SubtitleBgStyle.DROP_SHADOW) },
                        label = { Text(stringResource(R.string.subtitle_bg_drop_shadow)) }
                    )
                }

                // Pratonton ringkas gaya sarikata
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF101827))
                        .padding(vertical = 14.dp, horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val previewBg = when (subtitleBgStyle) {
                        SubtitleBgStyle.SEMI_DARK -> Color.Black.copy(alpha = 0.65f)
                        SubtitleBgStyle.TRANSPARENT, SubtitleBgStyle.DROP_SHADOW -> Color.Transparent
                    }
                    val previewShadow = when (subtitleBgStyle) {
                        SubtitleBgStyle.DROP_SHADOW -> Shadow(
                            color = Color.Black,
                            offset = Offset(2f, 2f),
                            blurRadius = 4f
                        )
                        SubtitleBgStyle.TRANSPARENT -> Shadow(
                            color = Color.Black,
                            offset = Offset(1f, 1f),
                            blurRadius = 2f
                        )
                        SubtitleBgStyle.SEMI_DARK -> null
                    }
                    Text(
                        text = stringResource(R.string.subtitle_preview_sample),
                        color = Color.White,
                        style = TextStyle(
                            fontSize = subtitleSizeSp.sp,
                            shadow = previewShadow
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(previewBg)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // =================================================================
            // 4. PUSTAKA, STORAN & KEBENARAN (LIBRARY & STORAGE)
            // =================================================================
            SettingsSectionCard(
                icon = Icons.Rounded.Folder,
                title = stringResource(R.string.section_library_storage)
            ) {
                Button(
                    onClick = {
                        viewModel.rescanLibrary()
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.setting_rescan_done, allVideos.size)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.setting_rescan_videos))
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Text(
                    text = stringResource(R.string.setting_thumbnail_cache),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = stringResource(
                        R.string.setting_cache_size,
                        FormatUtils.formatFileSize(cacheBytes)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = {
                        viewModel.clearThumbnailCache {
                            scope.launch { snackbarHostState.showSnackbar(msgCacheCleared) }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.setting_clear_cache))
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.setting_hidden_folders),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    if (hiddenFolders.isNotEmpty()) {
                        TextButton(onClick = { viewModel.unhideAllFolders() }) {
                            Text(stringResource(R.string.setting_unhide_all))
                        }
                    }
                }

                if (hiddenFolders.isEmpty()) {
                    Text(
                        text = stringResource(R.string.setting_no_hidden_folders),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    hiddenFolders.forEach { hidden ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = hidden.folderName,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { viewModel.unhideFolder(hidden.folderId) }) {
                                Text(stringResource(R.string.setting_unhide))
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Text(
                    text = stringResource(R.string.setting_permissions_title),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                PermissionStatusRow(
                    label = stringResource(R.string.perm_item_video),
                    granted = permissions.mediaState == MediaPermissionState.GRANTED,
                    statusText = when (permissions.mediaState) {
                        MediaPermissionState.GRANTED -> stringResource(R.string.perm_status_granted)
                        MediaPermissionState.PARTIAL -> stringResource(R.string.perm_partial_title)
                        MediaPermissionState.DENIED -> stringResource(R.string.perm_status_missing)
                    },
                    onAction = {
                        mediaPermLauncher.launch(MediaPermissionHelper.getRequiredPermissions())
                    }
                )
                PermissionStatusRow(
                    label = stringResource(R.string.perm_item_install_apk),
                    granted = permissions.canInstallPackages,
                    statusText = stringResource(
                        if (permissions.canInstallPackages) R.string.perm_status_granted else R.string.perm_status_missing
                    ),
                    onAction = { ApkInstallerHelper.openInstallPermissionSettings(context) }
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    PermissionStatusRow(
                        label = stringResource(R.string.perm_item_notifications),
                        granted = permissions.notificationGranted,
                        statusText = stringResource(
                            if (permissions.notificationGranted) R.string.perm_status_granted else R.string.perm_status_missing
                        ),
                        onAction = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                    )
                }
            }

            // =================================================================
            // 5. TENTANG APLIKASI & KEMAS KINI MANUAL (ABOUT & MANUAL UPDATE)
            // =================================================================
            SettingsSectionCard(
                icon = Icons.Rounded.Info,
                title = stringResource(R.string.section_about)
            ) {
                AboutInfoLine(
                    label = stringResource(R.string.label_version),
                    value = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
                )
                AboutInfoLine(
                    label = stringResource(R.string.about_engine_label),
                    value = decoderReport?.let { rep ->
                        val status = if (rep.ffmpegExtensionAvailable) {
                            stringResource(R.string.about_ffmpeg_active)
                        } else {
                            stringResource(R.string.about_ffmpeg_missing)
                        }
                        "${rep.media3VersionLabel} • $status"
                    } ?: stringResource(R.string.decoder_active_none)
                )
                AboutInfoLine(
                    label = stringResource(R.string.label_android_sdk),
                    value = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
                )
                AboutInfoLine(
                    label = stringResource(R.string.label_device_abi),
                    value = Build.SUPPORTED_ABIS.joinToString(", ")
                )

                decoderReport?.let { report ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    val hwSupportedSummary = report.keyVideoCodecs
                        .filter { it.hasHardwareDecoder }
                        .joinToString(", ") { it.displayName }
                        .ifBlank { stringResource(R.string.info_unknown) }
                    AboutInfoLine(
                        label = stringResource(R.string.about_hw_summary_label),
                        value = stringResource(
                            R.string.about_hw_summary_value,
                            report.totalHwVideoDecoders,
                            hwSupportedSummary
                        )
                    )
                    OutlinedButton(
                        onClick = { showDecoderDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.about_btn_view_decoders))
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                // Butang Kemas Kini Manual Dalam Aplikasi (Peraturan #8)
                Button(
                    onClick = { viewModel.checkForUpdateManually() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when (downloadState) {
                            is ApkDownloadState.Downloading -> stringResource(R.string.update_btn_view_progress)
                            is ApkDownloadState.Completed -> stringResource(R.string.update_btn_install_now)
                            else -> stringResource(R.string.action_check_update)
                        }
                    )
                }
                Text(
                    text = stringResource(R.string.update_manual_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showDecoderDialog) {
        decoderReport?.let { report ->
            HardwareDecodersDialog(
                report = report,
                onDismiss = { showDecoderDialog = false }
            )
        }
    }

    if (showUpdateDialog) {
        UpdateDialog(
            isChecking = isCheckingUpdate,
            checkResult = updateCheckResult,
            downloadState = downloadState,
            canInstallPackages = permissions.canInstallPackages,
            onStartDownload = { url, version ->
                viewModel.startApkDownload(url, version)
            },
            onCancelDownload = {
                viewModel.cancelApkDownload()
            },
            onInstallNow = { path ->
                val ok = ApkInstallerHelper.launchInstall(context, File(path))
                if (!ok) {
                    viewModel.refreshPermissions()
                    if (ApkInstallerHelper.canRequestPackageInstalls(context)) {
                        scope.launch { snackbarHostState.showSnackbar(msgInstallLaunchError) }
                    }
                }
            },
            onGrantInstallPermission = {
                ApkInstallerHelper.openInstallPermissionSettings(context)
            },
            onRetryCheck = {
                viewModel.checkForUpdateManually()
            },
            onDismiss = {
                viewModel.dismissUpdateDialog()
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            content()
        }
    }
}

@Composable
private fun PermissionStatusRow(
    label: String,
    granted: Boolean,
    statusText: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = if (granted) StatusSuccess else StatusWarning,
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                color = if (granted) StatusSuccess else StatusWarning
            )
        }
        if (!granted) {
            TextButton(onClick = onAction) {
                Text(stringResource(R.string.action_grant_permission))
            }
        }
    }
}

@Composable
private fun AboutInfoLine(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun HardwareDecodersDialog(
    report: DeviceDecoderReport,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.about_decoders_dialog_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(
                        R.string.about_decoders_counts,
                        report.totalHwVideoDecoders,
                        report.totalSwVideoDecoders,
                        report.totalAudioDecoders
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                report.keyVideoCodecs.forEach { entry ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = entry.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stringResource(
                                        if (entry.hasHardwareDecoder) R.string.decoder_badge_hw else R.string.decoder_badge_sw
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (entry.hasHardwareDecoder) StatusSuccess else StatusWarning
                                )
                            }
                            val names = if (entry.hardwareDecoderNames.isNotEmpty()) {
                                entry.hardwareDecoderNames.joinToString(", ")
                            } else if (entry.softwareDecoderNames.isNotEmpty()) {
                                entry.softwareDecoderNames.joinToString(", ")
                            } else {
                                stringResource(R.string.about_ffmpeg_fallback_only)
                            }
                            Text(
                                text = names,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}
