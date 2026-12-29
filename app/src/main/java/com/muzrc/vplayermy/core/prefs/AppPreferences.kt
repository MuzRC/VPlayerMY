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

enum class PlayerStartOrientation(val key: String) {
    AUTO_VIDEO("auto_video"),
    LANDSCAPE("landscape"),
    SYSTEM("system");

    companion object {
        fun fromKey(key: String?): PlayerStartOrientation =
            entries.firstOrNull { it.key == key } ?: AUTO_VIDEO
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

    private val _resumeBehaviorFlow = MutableStateFlow(
        ResumeBehavior.fromKey(prefs.getString(KEY_RESUME_BEHAVIOR, ResumeBehavior.ALWAYS_RESUME.key))
    )
    val resumeBehaviorFlow: StateFlow<ResumeBehavior> = _resumeBehaviorFlow.asStateFlow()

    private val _autoPlayNextFlow = MutableStateFlow(prefs.getBoolean(KEY_AUTO_PLAY_NEXT, false))
    val autoPlayNextFlow: StateFlow<Boolean> = _autoPlayNextFlow.asStateFlow()

    private val _doubleTapSeekSecondsFlow = MutableStateFlow(prefs.getInt(KEY_DOUBLE_TAP_SECONDS, 10))
    val doubleTapSeekSecondsFlow: StateFlow<Int> = _doubleTapSeekSecondsFlow.asStateFlow()

    private val _decoderPreferenceFlow = MutableStateFlow(
        DecoderPreference.fromKey(prefs.getString(KEY_DECODER_PREF, DecoderPreference.AUTO_HW_FIRST.key))
    )
    val decoderPreferenceFlow: StateFlow<DecoderPreference> = _decoderPreferenceFlow.asStateFlow()

    private val _playerStartOrientationFlow = MutableStateFlow(
        PlayerStartOrientation.fromKey(
            prefs.getString(KEY_PLAYER_START_ORIENTATION, PlayerStartOrientation.AUTO_VIDEO.key)
        )
    )
    val playerStartOrientationFlow: StateFlow<PlayerStartOrientation> = _playerStartOrientationFlow.asStateFlow()

    private val _subtitleTextSizeSpFlow = MutableStateFlow(prefs.getFloat(KEY_SUBTITLE_SIZE_SP, 18f))
    val subtitleTextSizeSpFlow: StateFlow<Float> = _subtitleTextSizeSpFlow.asStateFlow()

    private val _subtitleBgStyleFlow = MutableStateFlow(
        SubtitleBgStyle.fromKey(prefs.getString(KEY_SUBTITLE_BG, SubtitleBgStyle.SEMI_DARK.key))
    )
    val subtitleBgStyleFlow: StateFlow<SubtitleBgStyle> = _subtitleBgStyleFlow.asStateFlow()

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
        get() = _resumeBehaviorFlow.value
        set(value) {
            prefs.edit().putString(KEY_RESUME_BEHAVIOR, value.key).apply()
            _resumeBehaviorFlow.value = value
        }

    var autoPlayNext: Boolean
        get() = _autoPlayNextFlow.value
        set(value) {
            prefs.edit().putBoolean(KEY_AUTO_PLAY_NEXT, value).apply()
            _autoPlayNextFlow.value = value
        }

    var doubleTapSeekSeconds: Int
        get() = _doubleTapSeekSecondsFlow.value
        set(value) {
            val clamped = value.coerceIn(5, 30)
            prefs.edit().putInt(KEY_DOUBLE_TAP_SECONDS, clamped).apply()
            _doubleTapSeekSecondsFlow.value = clamped
        }

    var decoderPreference: DecoderPreference
        get() = _decoderPreferenceFlow.value
        set(value) {
            prefs.edit().putString(KEY_DECODER_PREF, value.key).apply()
            _decoderPreferenceFlow.value = value
        }

    var playerStartOrientation: PlayerStartOrientation
        get() = _playerStartOrientationFlow.value
        set(value) {
            prefs.edit().putString(KEY_PLAYER_START_ORIENTATION, value.key).apply()
            _playerStartOrientationFlow.value = value
        }

    var subtitleTextSizeSp: Float
        get() = _subtitleTextSizeSpFlow.value
        set(value) {
            val clamped = value.coerceIn(12f, 32f)
            prefs.edit().putFloat(KEY_SUBTITLE_SIZE_SP, clamped).apply()
            _subtitleTextSizeSpFlow.value = clamped
        }

    var subtitleBgStyle: SubtitleBgStyle
        get() = _subtitleBgStyleFlow.value
        set(value) {
            prefs.edit().putString(KEY_SUBTITLE_BG, value.key).apply()
            _subtitleBgStyleFlow.value = value
        }

    companion object {
        private const val PREFS_NAME = "vplayermy_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_RESUME_BEHAVIOR = "resume_behavior"
        private const val KEY_AUTO_PLAY_NEXT = "auto_play_next"
        private const val KEY_DOUBLE_TAP_SECONDS = "double_tap_seconds"
        private const val KEY_DECODER_PREF = "decoder_preference"
        private const val KEY_PLAYER_START_ORIENTATION = "player_start_orientation"
        private const val KEY_IS_GRID_VIEW = "is_grid_view"
        private const val KEY_FOLDER_SORT = "folder_sort_key"
        private const val KEY_VIDEO_SORT = "video_sort_key"
        private const val KEY_SUBTITLE_SIZE_SP = "subtitle_text_size_sp"
        private const val KEY_SUBTITLE_BG = "subtitle_bg_style"
    }
}
