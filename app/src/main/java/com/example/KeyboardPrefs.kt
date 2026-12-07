package com.example

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color

enum class TypingMode(val label: String, val shortBadge: String, val subtitle: String) {
    HINGLISH_TO_HINDI("abc → हिंदी", "अ", "Hinglish type -> Exact Hindi"),
    HINGLISH_TO_ENGLISH("Hinglish → English", "⇄", "Hinglish type -> Pure English"),
    ENGLISH("English", "EN", "English + Stylish Fonts")
}

enum class BorderGlowMode(val label: String, val previewHex: Long) {
    OFF("Off", 0xFF2B2E3D),
    RAINBOW("Rainbow", 0xFFFF0033),
    DEEP_RED("Deep Red", 0xFFE50014),
    DEEP_BLUE("Deep Blue", 0xFF0055FF),
    DEEP_GREEN("Deep Green", 0xFF00C820),
    DEEP_YELLOW("Deep Yellow", 0xFFFFD000)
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
    // 100% Deep Saturated colors (ZERO white, ZERO pastel washed-out tones)
    val sequentialCyclePalettesInt: Array<IntArray> = arrayOf(
        // Tap 1: Deep Saturated Red
        intArrayOf(
            AndroidColor.parseColor("#B70000"),
            AndroidColor.parseColor("#FF0018"),
            AndroidColor.parseColor("#D50000")
        ),
        // Tap 2: Deep Saturated Blue
        intArrayOf(
            AndroidColor.parseColor("#0022CC"),
            AndroidColor.parseColor("#0055FF"),
            AndroidColor.parseColor("#0099FF")
        ),
        // Tap 3: Deep Saturated Green
        intArrayOf(
            AndroidColor.parseColor("#008F11"),
            AndroidColor.parseColor("#00CC22"),
            AndroidColor.parseColor("#00E639")
        ),
        // Tap 4: Deep Saturated Yellow
        intArrayOf(
            AndroidColor.parseColor("#E68A00"),
            AndroidColor.parseColor("#FFD000"),
            AndroidColor.parseColor("#FFAA00")
        )
    )

    val deepRainbowInt: IntArray = intArrayOf(
        AndroidColor.parseColor("#FF0018"),
        AndroidColor.parseColor("#FF6D00"),
        AndroidColor.parseColor("#FFD000"),
        AndroidColor.parseColor("#00CC22"),
        AndroidColor.parseColor("#0055FF"),
        AndroidColor.parseColor("#9D00FF"),
        AndroidColor.parseColor("#FF0018")
    )

    val all: List<RgbThemeSpec> = listOf(
        RgbThemeSpec(
            name = "RGB Cycle (R→B→G→Y)",
            accentInt = AndroidColor.parseColor("#0066FF"),
            waveColorsInt = deepRainbowInt,
            isSequentialCycle = true
        ),
        RgbThemeSpec(
            name = "Rainbow Wave",
            accentInt = AndroidColor.parseColor("#FF0018"),
            waveColorsInt = deepRainbowInt,
            isSequentialCycle = true
        ),
        RgbThemeSpec(
            name = "Neon Pink",
            accentInt = AndroidColor.parseColor("#FF1493"),
            waveColorsInt = intArrayOf(
                AndroidColor.parseColor("#B0005A"),
                AndroidColor.parseColor("#FF1493"),
                AndroidColor.parseColor("#FF0055")
            )
        ),
        RgbThemeSpec(
            name = "Cyber Blue",
            accentInt = AndroidColor.parseColor("#0077FF"),
            waveColorsInt = sequentialCyclePalettesInt[1]
        ),
        RgbThemeSpec(
            name = "Gold",
            accentInt = AndroidColor.parseColor("#FFD000"),
            waveColorsInt = sequentialCyclePalettesInt[3]
        ),
        RgbThemeSpec(
            name = "Matrix Green",
            accentInt = AndroidColor.parseColor("#00CC22"),
            waveColorsInt = sequentialCyclePalettesInt[2]
        ),
        RgbThemeSpec(
            name = "Deep Red",
            accentInt = AndroidColor.parseColor("#FF0018"),
            waveColorsInt = sequentialCyclePalettesInt[0]
        )
    )

    fun nextTapWaveColorsInt(themeIndex: Int, tapIndex: Int, isRapidMultiTap: Boolean = false): IntArray {
        val spec = all.getOrElse(themeIndex) { all[0] }
        return if (spec.isSequentialCycle) {
            if (isRapidMultiTap) {
                // Shift rainbow bands slightly per rapid tap so fast typing produces vibrant moving rainbow rings
                val shift = tapIndex % (deepRainbowInt.size - 1)
                IntArray(deepRainbowInt.size) { i ->
                    deepRainbowInt[(i + shift) % (deepRainbowInt.size - 1)]
                }
            } else {
                sequentialCyclePalettesInt[tapIndex % sequentialCyclePalettesInt.size]
            }
        } else {
            spec.waveColorsInt
        }
    }

    fun nextTapAccentInt(themeIndex: Int, tapIndex: Int): Int {
        val spec = all.getOrElse(themeIndex) { all[0] }
        return if (spec.isSequentialCycle) {
            when (tapIndex % 4) {
                0 -> AndroidColor.parseColor("#FF0018")
                1 -> AndroidColor.parseColor("#0055FF")
                2 -> AndroidColor.parseColor("#00CC22")
                else -> AndroidColor.parseColor("#FFD000")
            }
        } else {
            spec.accentInt
        }
    }

    fun borderColorsForMode(mode: BorderGlowMode): IntArray {
        return when (mode) {
            BorderGlowMode.OFF -> IntArray(0)
            BorderGlowMode.RAINBOW -> deepRainbowInt
            BorderGlowMode.DEEP_RED -> sequentialCyclePalettesInt[0]
            BorderGlowMode.DEEP_BLUE -> sequentialCyclePalettesInt[1]
            BorderGlowMode.DEEP_GREEN -> sequentialCyclePalettesInt[2]
            BorderGlowMode.DEEP_YELLOW -> sequentialCyclePalettesInt[3]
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
    const val KEY_REFLECT_WAVE = "reflect_wave_enabled"
    const val KEY_BORDER_GLOW_MODE = "border_glow_mode"
    const val KEY_SOUND_ENABLED = "key_sound_enabled"
    const val KEY_VIBRATION_ENABLED = "key_vibration_enabled"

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

    fun isReflectWaveEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_REFLECT_WAVE, true)

    fun setReflectWaveEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_REFLECT_WAVE, enabled).apply()
    }

    fun getBorderGlowMode(context: Context): BorderGlowMode {
        val raw = prefs(context).getString(KEY_BORDER_GLOW_MODE, BorderGlowMode.RAINBOW.name)
        return BorderGlowMode.entries.firstOrNull { it.name == raw } ?: BorderGlowMode.RAINBOW
    }

    fun setBorderGlowMode(context: Context, mode: BorderGlowMode) {
        prefs(context).edit().putString(KEY_BORDER_GLOW_MODE, mode.name).apply()
    }

    fun isKeySoundEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SOUND_ENABLED, true)

    fun setKeySoundEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_SOUND_ENABLED, enabled).apply()
    }

    fun isKeyVibrationEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_VIBRATION_ENABLED, true)

    fun setKeyVibrationEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_VIBRATION_ENABLED, enabled).apply()
    }
}

object KeyFeedbackHelper {
    @Suppress("DEPRECATION")
    fun trigger(context: Context, view: android.view.View?, soundEnabled: Boolean, vibrationEnabled: Boolean) {
        if (soundEnabled) {
            try {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
                am?.playSoundEffect(android.media.AudioManager.FX_KEY_CLICK, 0.7f)
            } catch (_: Exception) {
            }
        }
        if (vibrationEnabled) {
            try {
                if (view != null) {
                    view.performHapticFeedback(
                        android.view.HapticFeedbackConstants.KEYBOARD_TAP,
                        android.view.HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
                    )
                } else {
                    val vib = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
                        vm?.defaultVibrator
                    } else {
                        context.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                    }
                    if (vib != null && vib.hasVibrator()) {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                            vib.vibrate(android.os.VibrationEffect.createOneShot(18L, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                        } else {
                            vib.vibrate(18L)
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
    }
}
