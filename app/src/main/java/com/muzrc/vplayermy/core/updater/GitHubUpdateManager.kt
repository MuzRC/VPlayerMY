package com.muzrc.vplayermy.core.updater

import android.os.Build
import com.muzrc.vplayermy.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val latestVersion: String,
    val versionCode: Int,
    val releaseNotes: String,
    val downloadUrl: String,
    val matchedAbi: String
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String, val currentCode: Int) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object GitHubUpdateManager {

    private const val VERSION_JSON_URL =
        "https://raw.githubusercontent.com/MuzRC/VPlayerMY/main/version.json"

    suspend fun checkForUpdate(): UpdateCheckResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val urlWithBust = "$VERSION_JSON_URL?t=${System.currentTimeMillis()}"
            connection = (URL(urlWithBust).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 15_000
                useCaches = false
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("User-Agent", "VPlayerMY-Updater/${BuildConfig.VERSION_NAME}")
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Error("HTTP $code")
            }

            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(body)

            val latestVersion = json.optString("latestVersion", "").trim()
            val remoteVersionCode = json.optInt("versionCode", -1)
            val releaseNotes = json.optString("releaseNotes", "").trim()
            val defaultUrl = json.optString("downloadUrl", "").trim()
            val abiUrlsJson = json.optJSONObject("abiUrls")

            if (latestVersion.isEmpty() || remoteVersionCode <= 0) {
                return@withContext UpdateCheckResult.Error("Invalid version.json format")
            }

            if (remoteVersionCode <= BuildConfig.VERSION_CODE) {
                return@withContext UpdateCheckResult.UpToDate(
                    currentVersion = BuildConfig.VERSION_NAME,
                    currentCode = BuildConfig.VERSION_CODE
                )
            }

            val (selectedUrl, selectedAbi) = selectBestAbiUrl(abiUrlsJson, defaultUrl)
            if (selectedUrl.isBlank()) {
                return@withContext UpdateCheckResult.Error("No compatible APK download URL found")
            }

            UpdateCheckResult.UpdateAvailable(
                AppUpdateInfo(
                    latestVersion = latestVersion,
                    versionCode = remoteVersionCode,
                    releaseNotes = releaseNotes,
                    downloadUrl = selectedUrl,
                    matchedAbi = selectedAbi
                )
            )
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.localizedMessage ?: "Network error")
        } finally {
            connection?.disconnect()
        }
    }

    private fun selectBestAbiUrl(abiUrls: JSONObject?, fallbackUrl: String): Pair<String, String> {
        if (abiUrls != null) {
            for (abi in Build.SUPPORTED_ABIS) {
                val url = abiUrls.optString(abi, "").trim()
                if (url.isNotEmpty()) {
                    return url to abi
                }
            }
            val universal = abiUrls.optString("universal", "").trim()
            if (universal.isNotEmpty()) {
                return universal to "universal"
            }
        }
        return fallbackUrl to (Build.SUPPORTED_ABIS.firstOrNull() ?: "default")
    }
}
