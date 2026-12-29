package com.muzrc.vplayermy.core.locale

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import java.util.Locale

enum class AppLanguage(val code: String) {
    MALAY("ms"),
    ENGLISH("en"),
    SYSTEM("system");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: MALAY
    }
}

object LocaleHelper {
    private const val PREFS_NAME = "vplayermy_prefs"
    private const val KEY_LANGUAGE = "app_language"

    fun getSavedLanguage(context: Context): AppLanguage {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_LANGUAGE, AppLanguage.MALAY.code)
        return AppLanguage.fromCode(saved)
    }

    fun setLanguage(context: Context, language: AppLanguage) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LANGUAGE, language.code).apply()
    }

    fun wrapContext(base: Context): Context {
        val language = getSavedLanguage(base)
        val targetLocale = resolveLocale(language)
        Locale.setDefault(targetLocale)

        val config = Configuration(base.resources.configuration)
        config.setLocale(targetLocale)
        config.setLayoutDirection(targetLocale)
        return base.createConfigurationContext(config)
    }

    private fun resolveLocale(language: AppLanguage): Locale {
        return when (language) {
            AppLanguage.MALAY -> Locale("ms", "MY")
            AppLanguage.ENGLISH -> Locale.ENGLISH
            AppLanguage.SYSTEM -> {
                val sysConfig = Resources.getSystem().configuration
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    sysConfig.locales.get(0) ?: Locale.getDefault()
                } else {
                    @Suppress("DEPRECATION")
                    sysConfig.locale ?: Locale.getDefault()
                }
            }
        }
    }
}
