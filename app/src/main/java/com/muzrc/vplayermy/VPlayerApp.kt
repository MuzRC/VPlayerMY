package com.muzrc.vplayermy

import android.app.Application
import android.content.Context
import com.muzrc.vplayermy.core.locale.LocaleHelper
import com.muzrc.vplayermy.core.prefs.AppPreferences

class VPlayerApp : Application() {

    lateinit var preferences: AppPreferences
        private set

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(base))
    }

    override fun onCreate() {
        super.onCreate()
        preferences = AppPreferences(this)
    }
}
