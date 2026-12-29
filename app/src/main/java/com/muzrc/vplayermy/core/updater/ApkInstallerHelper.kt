package com.muzrc.vplayermy.core.updater

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.muzrc.vplayermy.BuildConfig
import java.io.File
import java.io.RandomAccessFile

object ApkInstallerHelper {

    private const val UPDATES_SUBDIR = "updates"
    private const val APK_FILENAME = "VPlayerMY-update.apk"
    private const val APK_TMP_FILENAME = "VPlayerMY-update.apk.tmp"

    fun getUpdatesDir(context: Context): File {
        return File(context.cacheDir, UPDATES_SUBDIR).apply {
            if (!exists()) mkdirs()
        }
    }

    fun getTargetApkFile(context: Context): File =
        File(getUpdatesDir(context), APK_FILENAME)

    fun getTempApkFile(context: Context): File =
        File(getUpdatesDir(context), APK_TMP_FILENAME)

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    /**
     * Sahkan fail APK lengkap (bukan kosong dan mempunyai pengepala ZIP/APK 'PK')
     * di thread IO sebelum pemasang sistem dilancarkan.
     */
    fun isValidApkFile(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() < 1024L) return false
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                val b0 = raf.read()
                val b1 = raf.read()
                b0 == 0x50 && b1 == 0x4B // 'P' 'K'
            }
        }.getOrDefault(false)
    }

    fun buildInstallIntent(context: Context, apkFile: File): Intent {
        val contentUri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
    }

    /**
     * Melancarkan pemasang sistem secara selamat tanpa menyekat thread UI atau
     * membekukan aplikasi (elak install freeze).
     */
    fun launchInstall(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists()) return false
        if (!canRequestPackageInstalls(context)) {
            openInstallPermissionSettings(context)
            return false
        }
        return runCatching {
            val intent = buildInstallIntent(context, apkFile)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun isAppInForeground(): Boolean {
        val info = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(info)
        return info.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }
}
