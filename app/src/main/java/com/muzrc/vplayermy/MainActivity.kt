package com.muzrc.vplayermy

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.muzrc.vplayermy.core.locale.LocaleHelper
import com.muzrc.vplayermy.core.player.PipController
import com.muzrc.vplayermy.core.player.PlayerEngineHelper
import com.muzrc.vplayermy.ui.navigation.VPlayerNavGraph
import com.muzrc.vplayermy.ui.theme.VPlayerTheme

class MainActivity : ComponentActivity() {

    private var pendingExternalUri by mutableStateOf<Uri?>(null)
    private lateinit var pipController: PipController

    private val pipActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_PIP_TOGGLE_PLAY) {
                pipController.dispatchTogglePlayPause()
            }
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingExternalUri = extractVideoUri(intent)

        pipController = PipController(
            enterPipRequest = { width, height, isPlaying -> enterPipInternal(width, height, isPlaying) },
            updatePipAction = { width, height, isPlaying -> updatePipParamsInternal(width, height, isPlaying) }
        )

        ContextCompat.registerReceiver(
            this,
            pipActionReceiver,
            IntentFilter(ACTION_PIP_TOGGLE_PLAY),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        val app = application as VPlayerApp
        val currentLanguage = LocaleHelper.getSavedLanguage(this)

        setContent {
            val themeMode by app.preferences.themeMode.collectAsState()

            VPlayerTheme(themeMode = themeMode) {
                VPlayerNavGraph(
                    preferences = app.preferences,
                    repository = app.videoRepository,
                    pipController = pipController,
                    currentLanguage = currentLanguage,
                    externalVideoUri = pendingExternalUri,
                    onConsumeExternalUri = { pendingExternalUri = null },
                    onLanguageSelected = { newLang ->
                        if (newLang != currentLanguage) {
                            LocaleHelper.setLanguage(this, newLang)
                            recreate()
                        }
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(pipActionReceiver) }
        super.onDestroy()
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipController.onPipModeChanged(isInPictureInPictureMode)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val uri = extractVideoUri(intent)
        if (uri != null) {
            pendingExternalUri = uri
        }
    }

    private fun extractVideoUri(intent: Intent?): Uri? {
        if (intent?.action == Intent.ACTION_VIEW) {
            return intent.data
        }
        return null
    }

    private fun buildPipParams(width: Int, height: Int, isPlaying: Boolean): PictureInPictureParams {
        val ratio = PlayerEngineHelper.computePipAspectRatio(width, height)
        val toggleIntent = Intent(ACTION_PIP_TOGGLE_PLAY).setPackage(packageName)
        val pendingIntent = PendingIntent.getBroadcast(
            this,
            REQUEST_PIP_TOGGLE,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val iconRes = if (isPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }
        val label = getString(if (isPlaying) R.string.player_pause else R.string.player_play)
        val action = RemoteAction(
            Icon.createWithResource(this, iconRes),
            label,
            label,
            pendingIntent
        )
        return PictureInPictureParams.Builder()
            .setAspectRatio(ratio)
            .setActions(listOf(action))
            .build()
    }

    private fun enterPipInternal(width: Int, height: Int, isPlaying: Boolean): Boolean {
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            return false
        }
        return runCatching {
            enterPictureInPictureMode(buildPipParams(width, height, isPlaying))
        }.getOrDefault(false)
    }

    private fun updatePipParamsInternal(width: Int, height: Int, isPlaying: Boolean) {
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            return
        }
        runCatching {
            setPictureInPictureParams(buildPipParams(width, height, isPlaying))
        }
    }

    companion object {
        private const val ACTION_PIP_TOGGLE_PLAY = "com.muzrc.vplayermy.ACTION_PIP_TOGGLE_PLAY"
        private const val REQUEST_PIP_TOGGLE = 4101
    }
}
