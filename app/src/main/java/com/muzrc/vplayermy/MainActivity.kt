package com.muzrc.vplayermy

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.muzrc.vplayermy.core.locale.LocaleHelper
import com.muzrc.vplayermy.ui.navigation.VPlayerNavGraph
import com.muzrc.vplayermy.ui.theme.VPlayerTheme

class MainActivity : ComponentActivity() {

    private var pendingExternalUri by mutableStateOf<Uri?>(null)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingExternalUri = extractVideoUri(intent)

        val app = application as VPlayerApp
        val currentLanguage = LocaleHelper.getSavedLanguage(this)

        setContent {
            val themeMode by app.preferences.themeMode.collectAsState()

            VPlayerTheme(themeMode = themeMode) {
                VPlayerNavGraph(
                    preferences = app.preferences,
                    repository = app.videoRepository,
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
}
