package com.muzrc.vplayermy.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.muzrc.vplayermy.BuildConfig
import com.muzrc.vplayermy.MainActivity
import com.muzrc.vplayermy.R
import com.muzrc.vplayermy.core.locale.LocaleHelper
import com.muzrc.vplayermy.core.media.FormatUtils
import com.muzrc.vplayermy.core.updater.ApkInstallerHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

sealed class ApkDownloadState {
    data object Idle : ApkDownloadState()
    data class Downloading(
        val versionName: String,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val progressPercent: Int
    ) : ApkDownloadState()
    data class Completed(
        val versionName: String,
        val filePath: String,
        val requiresInstallPermission: Boolean
    ) : ApkDownloadState()
    data class Failed(
        val versionName: String,
        val reason: String
    ) : ApkDownloadState()
}

class ApkDownloadService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(base))
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL_DOWNLOAD -> {
                cancelActiveDownload()
                return START_NOT_STICKY
            }
            ACTION_START_DOWNLOAD -> {
                val url = intent.getStringExtra(EXTRA_DOWNLOAD_URL).orEmpty()
                val version = intent.getStringExtra(EXTRA_VERSION_NAME).orEmpty()
                if (url.isBlank()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForegroundCompat(
                    buildProgressNotification(
                        versionName = version,
                        percent = 0,
                        indeterminate = true,
                        detailText = getString(R.string.update_notif_connecting)
                    )
                )
                beginDownload(url, version)
            }
            else -> {
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        releaseWakeLock()
        downloadJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun beginDownload(downloadUrl: String, versionName: String) {
        downloadJob?.cancel()
        autoInstallPending.set(false)
        acquireWakeLock()

        _downloadState.value = ApkDownloadState.Downloading(
            versionName = versionName,
            downloadedBytes = 0L,
            totalBytes = -1L,
            progressPercent = 0
        )

        downloadJob = serviceScope.launch {
            val tmpFile = ApkInstallerHelper.getTempApkFile(this@ApkDownloadService)
            val targetFile = ApkInstallerHelper.getTargetApkFile(this@ApkDownloadService)
            var connection: HttpURLConnection? = null

            try {
                if (tmpFile.exists()) tmpFile.delete()

                connection = openWithRedirects(downloadUrl)
                val responseCode = connection.responseCode
                if (responseCode !in 200..299) {
                    throw IllegalStateException("HTTP $responseCode")
                }

                val totalBytes = connection.contentLengthLong
                var downloadedBytes = 0L
                var lastUiUpdateMs = 0L
                var lastNotifUpdateMs = 0L

                connection.inputStream.use { input ->
                    FileOutputStream(tmpFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (isActive) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloadedBytes += read

                            val now = System.currentTimeMillis()
                            val pct = if (totalBytes > 0L) {
                                ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            } else {
                                -1
                            }

                            if (now - lastUiUpdateMs >= 180L) {
                                lastUiUpdateMs = now
                                _downloadState.value = ApkDownloadState.Downloading(
                                    versionName = versionName,
                                    downloadedBytes = downloadedBytes,
                                    totalBytes = totalBytes,
                                    progressPercent = pct.coerceAtLeast(0)
                                )
                            }

                            if (now - lastNotifUpdateMs >= 650L) {
                                lastNotifUpdateMs = now
                                val detail = if (totalBytes > 0L) {
                                    "${FormatUtils.formatFileSize(downloadedBytes)} / ${FormatUtils.formatFileSize(totalBytes)} ($pct%)"
                                } else {
                                    FormatUtils.formatFileSize(downloadedBytes)
                                }
                                notifyManager().notify(
                                    NOTIFICATION_ID_PROGRESS,
                                    buildProgressNotification(
                                        versionName = versionName,
                                        percent = pct.coerceAtLeast(0),
                                        indeterminate = pct < 0,
                                        detailText = detail
                                    )
                                )
                            }
                        }
                        output.flush()
                    }
                }

                if (!isActive) {
                    tmpFile.delete()
                    return@launch
                }

                // Sahkan fail APK lengkap di thread IO (elak I/O pada main thread / install freeze)
                if (!ApkInstallerHelper.isValidApkFile(tmpFile)) {
                    tmpFile.delete()
                    throw IllegalStateException(getString(R.string.update_err_corrupt_apk))
                }

                if (targetFile.exists()) targetFile.delete()
                if (!tmpFile.renameTo(targetFile)) {
                    tmpFile.copyTo(targetFile, overwrite = true)
                    tmpFile.delete()
                }

                val canInstall = ApkInstallerHelper.canRequestPackageInstalls(this@ApkDownloadService)
                autoInstallPending.set(true)

                // Hentikan servis latar depan & lepaskan WakeLock dahulu sebelum lancarkan pemasang
                releaseWakeLock()
                ServiceCompat.stopForeground(this@ApkDownloadService, ServiceCompat.STOP_FOREGROUND_REMOVE)

                // Paparkan notifikasi "Sedia Dipasang" (berguna apabila muat turun siap semasa skrin padam)
                postReadyToInstallNotification(versionName, targetFile)

                _downloadState.value = ApkDownloadState.Completed(
                    versionName = versionName,
                    filePath = targetFile.absolutePath,
                    requiresInstallPermission = !canInstall
                )

                // Jika aplikasi di latar depan & kebenaran ada, auto-install jika UI belum menggunakannya
                if (canInstall) {
                    mainHandler.postDelayed({
                        if (ApkInstallerHelper.isAppInForeground() && consumeAutoInstallPending()) {
                            ApkInstallerHelper.launchInstall(applicationContext, targetFile)
                        }
                    }, 350L)
                }

                stopSelf()
            } catch (_: CancellationException) {
                tmpFile.delete()
                _downloadState.value = ApkDownloadState.Idle
                releaseWakeLock()
                ServiceCompat.stopForeground(this@ApkDownloadService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            } catch (e: Exception) {
                tmpFile.delete()
                val msg = e.localizedMessage ?: getString(R.string.update_err_download_failed)
                _downloadState.value = ApkDownloadState.Failed(
                    versionName = versionName,
                    reason = msg
                )
                releaseWakeLock()
                ServiceCompat.stopForeground(this@ApkDownloadService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                postFailedNotification(versionName, msg)
                stopSelf()
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun openWithRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        var redirects = 0
        while (redirects <= MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = false
                useCaches = false
                setRequestProperty("User-Agent", "VPlayerMY-Updater/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Redirect tanpa lokasi (HTTP $code)")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
                redirects++
            } else {
                return conn
            }
        }
        throw IllegalStateException("Terlalu banyak lencongan HTTP")
    }

    private fun cancelActiveDownload() {
        downloadJob?.cancel()
        autoInstallPending.set(false)
        _downloadState.value = ApkDownloadState.Idle
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG).apply {
            setReferenceCounted(false)
            acquire(WAKE_LOCK_TIMEOUT_MS)
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID_PROGRESS,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID_PROGRESS, notification)
        }
    }

    private fun ensureNotificationChannels() {
        val manager = notifyManager()
        val progressChannel = NotificationChannel(
            CHANNEL_DOWNLOAD,
            getString(R.string.update_channel_download),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
        }
        val readyChannel = NotificationChannel(
            CHANNEL_READY,
            getString(R.string.update_channel_ready),
            NotificationManager.IMPORTANCE_DEFAULT
        )
        manager.createNotificationChannel(progressChannel)
        manager.createNotificationChannel(readyChannel)
    }

    private fun buildProgressNotification(
        versionName: String,
        percent: Int,
        indeterminate: Boolean,
        detailText: String
    ): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = Intent(this, ApkDownloadService::class.java).apply {
            action = ACTION_CANCEL_DOWNLOAD
        }
        val cancelPending = PendingIntent.getService(
            this,
            REQ_CANCEL_DOWNLOAD,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_DOWNLOAD)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(getString(R.string.update_notif_downloading_title, versionName))
            .setContentText(detailText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, percent, indeterminate)
            .setContentIntent(openPending)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.action_cancel),
                cancelPending
            )
            .build()
    }

    private fun postReadyToInstallNotification(versionName: String, apkFile: File) {
        val installIntent = ApkInstallerHelper.buildInstallIntent(this, apkFile)
        val installPending = PendingIntent.getActivity(
            this,
            REQ_INSTALL_APK,
            installIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_READY)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(getString(R.string.update_notif_ready_title, versionName))
            .setContentText(getString(R.string.update_notif_ready_body))
            .setAutoCancel(true)
            .setContentIntent(installPending)
            .build()

        notifyManager().notify(NOTIFICATION_ID_READY, notification)
    }

    private fun postFailedNotification(versionName: String, reason: String) {
        val notification = NotificationCompat.Builder(this, CHANNEL_READY)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle(getString(R.string.update_notif_failed_title, versionName))
            .setContentText(reason)
            .setAutoCancel(true)
            .build()

        notifyManager().notify(NOTIFICATION_ID_READY, notification)
    }

    private fun notifyManager(): NotificationManager =
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    companion object {
        private const val ACTION_START_DOWNLOAD = "com.muzrc.vplayermy.action.START_APK_DOWNLOAD"
        private const val ACTION_CANCEL_DOWNLOAD = "com.muzrc.vplayermy.action.CANCEL_APK_DOWNLOAD"
        private const val EXTRA_DOWNLOAD_URL = "extra_download_url"
        private const val EXTRA_VERSION_NAME = "extra_version_name"

        private const val CHANNEL_DOWNLOAD = "vplayermy_update_download"
        private const val CHANNEL_READY = "vplayermy_update_ready"
        private const val NOTIFICATION_ID_PROGRESS = 4201
        private const val NOTIFICATION_ID_READY = 4202
        private const val REQ_OPEN_APP = 4210
        private const val REQ_CANCEL_DOWNLOAD = 4211
        private const val REQ_INSTALL_APK = 4212
        private const val MAX_REDIRECTS = 6
        private const val WAKE_LOCK_TAG = "VPlayerMY:ApkDownloadWakeLock"
        private const val WAKE_LOCK_TIMEOUT_MS = 15L * 60L * 1000L

        private val _downloadState = MutableStateFlow<ApkDownloadState>(ApkDownloadState.Idle)
        val downloadState: StateFlow<ApkDownloadState> = _downloadState.asStateFlow()

        private val autoInstallPending = AtomicBoolean(false)

        fun consumeAutoInstallPending(): Boolean = autoInstallPending.compareAndSet(true, false)

        fun resetState() {
            autoInstallPending.set(false)
            _downloadState.value = ApkDownloadState.Idle
        }

        fun startDownload(context: Context, downloadUrl: String, versionName: String) {
            val intent = Intent(context, ApkDownloadService::class.java).apply {
                action = ACTION_START_DOWNLOAD
                putExtra(EXTRA_DOWNLOAD_URL, downloadUrl)
                putExtra(EXTRA_VERSION_NAME, versionName)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun cancelDownload(context: Context) {
            val intent = Intent(context, ApkDownloadService::class.java).apply {
                action = ACTION_CANCEL_DOWNLOAD
            }
            context.startService(intent)
        }
    }
}
