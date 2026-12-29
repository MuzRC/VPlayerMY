package com.muzrc.vplayermy.core.prefs

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val key: String) {
    DARK("dark"),
    AMOLED("amoled"),
    SYSTEM("system");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: DARK
    }
}

enum class ResumeBehavior(val key: String) {
    ALWAYS_RESUME("resume"),
    ASK_FIRST("ask"),
    START_OVER("restart");

    companion object {
        fun fromKey(key: String?): ResumeBehavior =
            entries.firstOrNull { it.key == key } ?: ALWAYS_RESUME
    }
}

enum class DecoderPreference(val key: String) {
    AUTO_HW_FIRST("auto_hw"),
    FORCE_SW("force_sw");

    companion object {
        fun fromKey(key: String?): DecoderPreference =
            entries.firstOrNull { it.key == key } ?: AUTO_HW_FIRST
    }
}

enum class SubtitleBgStyle(val key: String) {
    TRANSPARENT("transparent"),
    SEMI_DARK("semi_dark"),
    DROP_SHADOW("drop_shadow");

    companion object {
        fun fromKey(key: String?): SubtitleBgStyle =
            entries.firstOrNull { it.key == key } ?: SEMI_DARK
    }
}

class AppPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(loadThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _isGridViewFlow = MutableStateFlow(prefs.getBoolean(KEY_IS_GRID_VIEW, false))
    val isGridViewFlow: StateFlow<Boolean> = _isGridViewFlow.asStateFlow()

    private val _folderSortKeyFlow = MutableStateFlow(prefs.getString(KEY_FOLDER_SORT, "name_asc") ?: "name_asc")
    val folderSortKeyFlow: StateFlow<String> = _folderSortKeyFlow.asStateFlow()

    private val _videoSortKeyFlow = MutableStateFlow(prefs.getString(KEY_VIDEO_SORT, "date_desc") ?: "date_desc")
    val videoSortKeyFlow: StateFlow<String> = _videoSortKeyFlow.asStateFlow()

    private fun loadThemeMode(): ThemeMode =
        ThemeMode.fromKey(prefs.getString(KEY_THEME_MODE, ThemeMode.DARK.key))

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.key).apply()
        _themeMode.value = mode
    }

    var isGridView: Boolean
        get() = _isGridViewFlow.value
        set(value) {
            prefs.edit().putBoolean(KEY_IS_GRID_VIEW, value).apply()
            _isGridViewFlow.value = value
        }

    var folderSortKey: String
        get() = _folderSortKeyFlow.value
        set(value) {
            prefs.edit().putString(KEY_FOLDER_SORT, value).apply()
            _folderSortKeyFlow.value = value
        }

    var videoSortKey: String
        get() = _videoSortKeyFlow.value
        set(value) {
            prefs.edit().putString(KEY_VIDEO_SORT, value).apply()
            _videoSortKeyFlow.value = value
        }

    var resumeBehavior: ResumeBehavior
        get() = ResumeBehavior.fromKey(prefs.getString(KEY_RESUME_BEHAVIOR, ResumeBehavior.ALWAYS_RESUME.key))
        set(value) = prefs.edit().putString(KEY_RESUME_BEHAVIOR, value.key).apply()

    var autoPlayNext: Boolean
        get() = prefs.getBoolean(KEY_AUTO_PLAY_NEXT, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_PLAY_NEXT, value).apply()

    var doubleTapSeekSeconds: Int
        get() = prefs.getInt(KEY_DOUBLE_TAP_SECONDS, 10)
        set(value) = prefs.edit().putInt(KEY_DOUBLE_TAP_SECONDS, value.coerceIn(5, 30)).apply()

    var decoderPreference: DecoderPreference
        get() = DecoderPreference.fromKey(prefs.getString(KEY_DECODER_PREF, DecoderPreference.AUTO_HW_FIRST.key))
        set(value) = prefs.edit().putString(KEY_DECODER_PREF, value.key).apply()

    var subtitleTextSizeSp: Float
        get() = prefs.getFloat(KEY_SUBTITLE_SIZE_SP, 18f)
        set(value) = prefs.edit().putFloat(KEY_SUBTITLE_SIZE_SP, value.coerceIn(12f, 32f)).apply()

    var subtitleBgStyle: SubtitleBgStyle
        get() = SubtitleBgStyle.fromKey(prefs.getString(KEY_SUBTITLE_BG, SubtitleBgStyle.SEMI_DARK.key))
        set(value) = prefs.edit().putString(KEY_SUBTITLE_BG, value.key).apply()

    companion object {
        private const val PREFS_NAME = "vplayermy_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_RESUME_BEHAVIOR = "resume_behavior"
        private const val KEY_AUTO_PLAY_NEXT = "auto_play_next"
        private const val KEY_DOUBLE_TAP_SECONDS = "double_tap_seconds"
        private const val KEY_DECODER_PREF = "decoder_preference"
        private const val KEY_IS_GRID_VIEW = "is_grid_view"
        private const val KEY_FOLDER_SORT = "folder_sort_key"
        private const val KEY_VIDEO_SORT = "video_sort_key"
        private const val KEY_SUBTITLE_SIZE_SP = "subtitle_text_size_sp"
        private const val KEY_SUBTITLE_BG = "subtitle_bg_style"
    }
}
