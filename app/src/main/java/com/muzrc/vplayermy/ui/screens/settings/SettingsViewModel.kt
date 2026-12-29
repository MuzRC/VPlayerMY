package com.muzrc.vplayermy.ui.screens.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.muzrc.vplayermy.core.diagnostics.DeviceDecoderReport
import com.muzrc.vplayermy.core.diagnostics.HardwareDecoderDiagnostics
import com.muzrc.vplayermy.core.media.MediaPermissionHelper
import com.muzrc.vplayermy.core.prefs.AppPreferences
import com.muzrc.vplayermy.core.prefs.DecoderPreference
import com.muzrc.vplayermy.core.prefs.PlayerStartOrientation
import com.muzrc.vplayermy.core.prefs.ResumeBehavior
import com.muzrc.vplayermy.core.prefs.SubtitleBgStyle
import com.muzrc.vplayermy.core.prefs.ThemeMode
import com.muzrc.vplayermy.core.updater.ApkInstallerHelper
import com.muzrc.vplayermy.core.updater.GitHubUpdateManager
import com.muzrc.vplayermy.core.updater.UpdateCheckResult
import com.muzrc.vplayermy.data.model.MediaPermissionState
import com.muzrc.vplayermy.data.repository.VideoRepository
import com.muzrc.vplayermy.service.ApkDownloadService
import com.muzrc.vplayermy.service.ApkDownloadState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PermissionsOverview(
    val mediaState: MediaPermissionState = MediaPermissionState.DENIED,
    val canInstallPackages: Boolean = false,
    val notificationGranted: Boolean = true
)

class SettingsViewModel(
    private val context: Context,
    private val preferences: AppPreferences,
    private val repository: VideoRepository
) : ViewModel() {

    val themeMode = preferences.themeMode
    val isGridView = preferences.isGridViewFlow
    val resumeBehavior = preferences.resumeBehaviorFlow
    val autoPlayNext = preferences.autoPlayNextFlow
    val doubleTapSeekSeconds = preferences.doubleTapSeekSecondsFlow
    val decoderPreference = preferences.decoderPreferenceFlow
    val playerStartOrientation = preferences.playerStartOrientationFlow
    val subtitleTextSizeSp = preferences.subtitleTextSizeSpFlow
    val subtitleBgStyle = preferences.subtitleBgStyleFlow

    val hiddenFolders = repository.hiddenFolders
    val allVideos = repository.allVideos
    val downloadState: StateFlow<ApkDownloadState> = ApkDownloadService.downloadState

    private val _cacheBytes = MutableStateFlow(0L)
    val cacheBytes: StateFlow<Long> = _cacheBytes.asStateFlow()

    private val _decoderReport = MutableStateFlow<DeviceDecoderReport?>(null)
    val decoderReport: StateFlow<DeviceDecoderReport?> = _decoderReport.asStateFlow()

    private val _permissionsOverview = MutableStateFlow(PermissionsOverview())
    val permissionsOverview: StateFlow<PermissionsOverview> = _permissionsOverview.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private val _updateCheckResult = MutableStateFlow<UpdateCheckResult?>(null)
    val updateCheckResult: StateFlow<UpdateCheckResult?> = _updateCheckResult.asStateFlow()

    init {
        refreshCacheSize()
        refreshPermissions()
        loadDecoderReport()
        if (downloadState.value !is ApkDownloadState.Idle) {
            _showUpdateDialog.value = true
        }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            _cacheBytes.value = repository.getThumbnailCacheSizeBytes()
        }
    }

    fun refreshPermissions() {
        val mediaState = MediaPermissionHelper.checkPermissionState(context)
        val canInstall = ApkInstallerHelper.canRequestPackageInstalls(context)
        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        _permissionsOverview.value = PermissionsOverview(
            mediaState = mediaState,
            canInstallPackages = canInstall,
            notificationGranted = notifGranted
        )
    }

    private fun loadDecoderReport() {
        viewModelScope.launch {
            _decoderReport.value = HardwareDecoderDiagnostics.inspectDeviceDecoders()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        preferences.setThemeMode(mode)
    }

    fun setGridView(enabled: Boolean) {
        preferences.isGridView = enabled
    }

    fun setResumeBehavior(behavior: ResumeBehavior) {
        preferences.resumeBehavior = behavior
    }

    fun setAutoPlayNext(enabled: Boolean) {
        preferences.autoPlayNext = enabled
    }

    fun setDoubleTapSeekSeconds(seconds: Int) {
        preferences.doubleTapSeekSeconds = seconds
    }

    fun setDecoderPreference(pref: DecoderPreference) {
        preferences.decoderPreference = pref
    }

    fun setPlayerStartOrientation(orientation: PlayerStartOrientation) {
        preferences.playerStartOrientation = orientation
    }

    fun setSubtitleTextSize(sizeSp: Float) {
        preferences.subtitleTextSizeSp = sizeSp
    }

    fun setSubtitleBgStyle(style: SubtitleBgStyle) {
        preferences.subtitleBgStyle = style
    }

    fun rescanLibrary() {
        repository.refreshVideos()
    }

    fun clearThumbnailCache(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.clearThumbnailCache()
            _cacheBytes.value = repository.getThumbnailCacheSizeBytes()
            onComplete()
        }
    }

    fun unhideFolder(folderId: String) {
        viewModelScope.launch {
            repository.unhideFolder(folderId)
        }
    }

    fun unhideAllFolders() {
        viewModelScope.launch {
            repository.unhideAllFolders()
        }
    }

    fun checkForUpdateManually() {
        refreshPermissions()
        _showUpdateDialog.value = true
        if (downloadState.value is ApkDownloadState.Downloading) return
        if (downloadState.value is ApkDownloadState.Failed) {
            ApkDownloadService.resetState()
        }
        _isCheckingUpdate.value = true
        _updateCheckResult.value = null
        viewModelScope.launch {
            val result = GitHubUpdateManager.checkForUpdate()
            _updateCheckResult.value = result
            _isCheckingUpdate.value = false
        }
    }

    fun startApkDownload(url: String, versionName: String) {
        ApkDownloadService.startDownload(context, url, versionName)
    }

    fun cancelApkDownload() {
        ApkDownloadService.cancelDownload(context)
    }

    fun dismissUpdateDialog() {
        if (downloadState.value !is ApkDownloadState.Downloading) {
            _showUpdateDialog.value = false
            if (downloadState.value is ApkDownloadState.Failed) {
                ApkDownloadService.resetState()
            }
        }
    }

    class Factory(
        private val context: Context,
        private val preferences: AppPreferences,
        private val repository: VideoRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(
                context = context.applicationContext,
                preferences = preferences,
                repository = repository
            ) as T
        }
    }
}
