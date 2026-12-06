package com.example

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color

enum class TypingMode(val label: String, val shortBadge: String, val subtitle: String) {
    HINGLISH_TO_HINDI("abc → हिंदी", "अ", "Hinglish type -> Correct Hindi"),
    HINGLISH_TO_ENGLISH("Hinglish → English", "⇄", "Hinglish type -> Pure English"),
    ENGLISH("English", "EN", "English + Stylish Fonts")
}

data class RgbThemeSpec(
    val name: String,
    val accentInt: Int,
    val waveColorsInt: IntArray,
    val isSequentialCycle: Boolean = false
) {
    val accentColor: Color get() = Color(accentInt)
    val waveColors: List<Color> get() = waveColorsInt.map { Color(it) }
}

object KeyboardThemes {
    val sequentialCyclePalettesInt: Array<IntArray> = arrayOf(
        // 1st tap: Vivid Blue
        intArrayOf(
            AndroidColor.parseColor("#007BFF"),
            AndroidColor.parseColor("#00B0FF"),
            AndroidColor.parseColor("#00E5FF")
        ),
        // 2nd tap: Vivid Red
        intArrayOf(
            AndroidColor.parseColor("#FF1744"),
            AndroidColor.parseColor("#FF2A6D"),
            AndroidColor.parseColor("#FF5252")
        ),
        // 3rd tap: Vivid Green
        intArrayOf(
            AndroidColor.parseColor("#00C853"),
            AndroidColor.parseColor("#00FF66"),
            AndroidColor.parseColor("#69F0AE")
        )
    )

    val all: List<RgbThemeSpec> = listOf(
        RgbThemeSpec(
            name = "RGB Cycle (B→R→G)",
            accentInt = AndroidColor.parseColor("#00E5FF"),
            waveColorsInt = intArrayOf(
                AndroidColor.parseColor("#00B0FF"),
                AndroidColor.parseColor("#FF1744"),
                AndroidColor.parseColor("#00FF66"),
                AndroidColor.parseColor("#2979FF"),
                AndroidColor.parseColor("#FF2A6D"),
                AndroidColor.parseColor("#00E676")
            ),
            isSequentialCycle = true
        ),
        RgbThemeSpec(
            name = "Rainbow Wave",
            accentInt = AndroidColor.parseColor("#FF2A6D"),
            waveColorsInt = intArrayOf(
                AndroidColor.parseColor("#FF2A6D"),
                AndroidColor.parseColor("#FF7A00"),
                AndroidColor.parseColor("#FFE600"),
                AndroidColor.parseColor("#00FF87"),
                AndroidColor.parseColor("#00E5FF"),
                AndroidColor.parseColor("#3D5AFE"),
                AndroidColor.parseColor("#B5179E")
            ),
            isSequentialCycle = true
        ),
        RgbThemeSpec(
            name = "Neon Pink",
            accentInt = AndroidColor.parseColor("#FF2A6D"),
            waveColorsInt = intArrayOf(
                AndroidColor.parseColor("#FF2A6D"),
                AndroidColor.parseColor("#FF5CA8"),
                AndroidColor.parseColor("#FF99CC"),
                AndroidColor.parseColor("#D500F9"),
                AndroidColor.parseColor("#AA00FF")
            )
        ),
        RgbThemeSpec(
            name = "Cyber Blue",
            accentInt = AndroidColor.parseColor("#00E5FF"),
            waveColorsInt = intArrayOf(
                AndroidColor.parseColor("#00E5FF"),
                AndroidColor.parseColor("#29B6F6"),
                AndroidColor.parseColor("#00B0FF"),
                AndroidColor.parseColor("#00FFCC"),
                AndroidColor.parseColor("#3D5AFE")
            )
        ),
        RgbThemeSpec(
            name = "Gold",
            accentInt = AndroidColor.parseColor("#FFD740"),
            waveColorsInt = intArrayOf(
                AndroidColor.parseColor("#FFD740"),
                AndroidColor.parseColor("#FFAB00"),
                AndroidColor.parseColor("#FFE57F"),
                AndroidColor.parseColor("#FF9100"),
                AndroidColor.parseColor("#FFD740")
            )
        ),
        RgbThemeSpec(
            name = "Matrix Green",
            accentInt = AndroidColor.parseColor("#00FF87"),
            waveColorsInt = intArrayOf(
                AndroidColor.parseColor("#00FF87"),
                AndroidColor.parseColor("#69F0AE"),
                AndroidColor.parseColor("#00E676"),
                AndroidColor.parseColor("#B9F6CA"),
                AndroidColor.parseColor("#00C853")
            )
        )
    )

    fun nextTapWaveColorsInt(themeIndex: Int, tapIndex: Int): IntArray {
        val spec = all.getOrElse(themeIndex) { all[0] }
        return if (spec.isSequentialCycle) {
            sequentialCyclePalettesInt[tapIndex % sequentialCyclePalettesInt.size]
        } else {
            spec.waveColorsInt
        }
    }

    fun nextTapAccentInt(themeIndex: Int, tapIndex: Int): Int {
        val spec = all.getOrElse(themeIndex) { all[0] }
        return if (spec.isSequentialCycle) {
            when (tapIndex % 3) {
                0 -> AndroidColor.parseColor("#00B0FF")
                1 -> AndroidColor.parseColor("#FF2A6D")
                else -> AndroidColor.parseColor("#00FF66")
            }
        } else {
            spec.accentInt
        }
    }
}

object KeyboardPrefs {
    const val PREFS_NAME = "rgb_kb_prefs"
    const val KEY_TYPING_MODE = "typing_mode"
    const val KEY_FONT_STYLE = "font_style"
    const val KEY_THEME_INDEX = "theme_index"
    const val KEY_AUTO_CONVERT = "auto_convert_on_space"
    const val KEY_POPUP_ENABLED = "key_popup_enabled"
    const val KEY_VOICE_LANG = "voice_lang"
    const val KEY_GLIDE_TYPING = "glide_typing_enabled"
    const val KEY_AUTO_SUGGESTIONS = "auto_suggestions_enabled"

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getTypingMode(context: Context): TypingMode {
        val raw = prefs(context).getString(KEY_TYPING_MODE, TypingMode.HINGLISH_TO_HINDI.name)
        return TypingMode.entries.firstOrNull { it.name == raw } ?: TypingMode.HINGLISH_TO_HINDI
    }

    fun setTypingMode(context: Context, mode: TypingMode) {
        prefs(context).edit().putString(KEY_TYPING_MODE, mode.name).apply()
    }

    fun getFontStyle(context: Context): FontStyle {
        val raw = prefs(context).getString(KEY_FONT_STYLE, FontStyle.NORMAL.name)
        return FontStyle.entries.firstOrNull { it.name == raw } ?: FontStyle.NORMAL
    }

    fun setFontStyle(context: Context, style: FontStyle) {
        prefs(context).edit().putString(KEY_FONT_STYLE, style.name).apply()
    }

    fun getThemeIndex(context: Context): Int {
        return prefs(context).getInt(KEY_THEME_INDEX, 0).coerceIn(0, KeyboardThemes.all.lastIndex)
    }

    fun setThemeIndex(context: Context, index: Int) {
        prefs(context).edit().putInt(KEY_THEME_INDEX, index.coerceIn(0, KeyboardThemes.all.lastIndex)).apply()
    }

    fun isAutoConvert(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_CONVERT, true)

    fun setAutoConvert(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_CONVERT, enabled).apply()
    }

    fun isPopupEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_POPUP_ENABLED, true)

    fun setPopupEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_POPUP_ENABLED, enabled).apply()
    }

    fun getVoiceLanguage(context: Context): String =
        prefs(context).getString(KEY_VOICE_LANG, "en-IN") ?: "en-IN"

    fun setVoiceLanguage(context: Context, lang: String) {
        prefs(context).edit().putString(KEY_VOICE_LANG, lang).apply()
    }

    fun isGlideTypingEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_GLIDE_TYPING, true)

    fun setGlideTypingEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_GLIDE_TYPING, enabled).apply()
    }

    fun isAutoSuggestionsEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_SUGGESTIONS, true)

    fun setAutoSuggestionsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_SUGGESTIONS, enabled).apply()
    }
}
