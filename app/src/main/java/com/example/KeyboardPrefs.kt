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
    RAINBOW("Rainbow", 0xFFFF2A6D),
    SKY_BLUE("Sky Blue", 0xFF38BDF8),
    DEEP_RED("Deep Red", 0xFFE50014),
    DEEP_BLUE("Deep Blue", 0xFF0055FF),
    DEEP_GREEN("Deep Green", 0xFF00C820),
    DEEP_YELLOW("Deep Yellow", 0xFFFFD000)
}

enum class KeyboardSize(val label: String, val keyRowHeightDp: Int, val previewHeightDp: Int) {
    COMPACT("Compact", 48, 302),
    STANDARD("Standard", 54, 332),
    TALL("Tall", 61, 366)
}

enum class KeyboardAppearance(val label: String) {
    DARK("Dark"),
    WHITE("White")
}

enum class OneHandedMode(val label: String) {
    OFF("Standard"),
    LEFT("Left Hand"),
    RIGHT("Right Hand")
}

enum class SettingsCategory(val title: String, val shortLabel: String) {
    GENERAL("General & Modes", "General"),
    TYPING("Typing & Glide", "Typing"),
    RGB_GLOW("RGB Lighting", "RGB Glow"),
    LAYOUT("Layout & Size", "Layout")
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
        // Tap 1: Crisp Neon Crimson
        intArrayOf(
            AndroidColor.parseColor("#D50022"),
            AndroidColor.parseColor("#FF1744"),
            AndroidColor.parseColor("#FF5252")
        ),
        // Tap 2: Luminous Sky Blue (Aasmani)
        intArrayOf(
            AndroidColor.parseColor("#0EA5E9"),
            AndroidColor.parseColor("#38BDF8"),
            AndroidColor.parseColor("#7DD3FC")
        ),
        // Tap 3: Crisp Emerald Green
        intArrayOf(
            AndroidColor.parseColor("#00A838"),
            AndroidColor.parseColor("#00E676"),
            AndroidColor.parseColor("#69F0AE")
        ),
        // Tap 4: Warm Amber Gold
        intArrayOf(
            AndroidColor.parseColor("#FFA000"),
            AndroidColor.parseColor("#FFD000"),
            AndroidColor.parseColor("#FFE57F")
        )
    )

    val deepRainbowInt: IntArray = intArrayOf(
        AndroidColor.parseColor("#FF2A6D"),
        AndroidColor.parseColor("#FF7A00"),
        AndroidColor.parseColor("#FFD000"),
        AndroidColor.parseColor("#00E676"),
        AndroidColor.parseColor("#38BDF8"),
        AndroidColor.parseColor("#7C4DFF"),
        AndroidColor.parseColor("#FF2A6D")
    )

    val skyBlueWaveInt: IntArray = intArrayOf(
        AndroidColor.parseColor("#0EA5E9"),
        AndroidColor.parseColor("#38BDF8"),
        AndroidColor.parseColor("#7DD3FC")
    )

    val all: List<RgbThemeSpec> = listOf(
        RgbThemeSpec(
            name = "RGB Cycle (R→B→G→Y)",
            accentInt = AndroidColor.parseColor("#38BDF8"),
            waveColorsInt = deepRainbowInt,
            isSequentialCycle = true
        ),
        RgbThemeSpec(
            name = "Sky Blue",
            accentInt = AndroidColor.parseColor("#38BDF8"),
            waveColorsInt = skyBlueWaveInt
        ),
        RgbThemeSpec(
            name = "Rainbow Wave",
            accentInt = AndroidColor.parseColor("#FF2A6D"),
            waveColorsInt = deepRainbowInt,
            isSequentialCycle = false
        ),
        RgbThemeSpec(
            name = "Neon Pink",
            accentInt = AndroidColor.parseColor("#FF2A85"),
            waveColorsInt = intArrayOf(
                AndroidColor.parseColor("#C2005E"),
                AndroidColor.parseColor("#FF2A85"),
                AndroidColor.parseColor("#FF66B2")
            )
        ),
        RgbThemeSpec(
            name = "Cyber Blue",
            accentInt = AndroidColor.parseColor("#0077FF"),
            waveColorsInt = intArrayOf(
                AndroidColor.parseColor("#0033CC"),
                AndroidColor.parseColor("#0077FF"),
                AndroidColor.parseColor("#38BDF8")
            )
        ),
        RgbThemeSpec(
            name = "Gold",
            accentInt = AndroidColor.parseColor("#FFD000"),
            waveColorsInt = sequentialCyclePalettesInt[3]
        ),
        RgbThemeSpec(
            name = "Matrix Green",
            accentInt = AndroidColor.parseColor("#00E676"),
            waveColorsInt = sequentialCyclePalettesInt[2]
        ),
        RgbThemeSpec(
            name = "Deep Red",
            accentInt = AndroidColor.parseColor("#FF1744"),
            waveColorsInt = sequentialCyclePalettesInt[0]
        )
    )

    fun isLightAccent(colorInt: Int): Boolean {
        val r = AndroidColor.red(colorInt) / 255.0
        val g = AndroidColor.green(colorInt) / 255.0
        val b = AndroidColor.blue(colorInt) / 255.0
        val luminance = 0.299 * r + 0.587 * g + 0.114 * b
        return luminance > 0.58
    }

    fun nextTapWaveColorsInt(themeIndex: Int, tapIndex: Int, isRapidMultiTap: Boolean = false): IntArray {
        val spec = all.getOrElse(themeIndex) { all[0] }
        return if (spec.isSequentialCycle) {
            if (isRapidMultiTap) {
                val shift = tapIndex % (deepRainbowInt.size - 1)
                IntArray(deepRainbowInt.size) { i ->
                    deepRainbowInt[(i + shift) % (deepRainbowInt.size - 1)]
                }
            } else {
                sequentialCyclePalettesInt[tapIndex % sequentialCyclePalettesInt.size]
            }
        } else if (spec.waveColorsInt === deepRainbowInt) {
            val shift = tapIndex % (deepRainbowInt.size - 1)
            IntArray(deepRainbowInt.size) { i ->
                deepRainbowInt[(i + shift) % (deepRainbowInt.size - 1)]
            }
        } else {
            spec.waveColorsInt
        }
    }

    fun nextTapAccentInt(themeIndex: Int, tapIndex: Int): Int {
        val spec = all.getOrElse(themeIndex) { all[0] }
        return if (spec.isSequentialCycle || spec.waveColorsInt === deepRainbowInt) {
            when (tapIndex % 4) {
                0 -> AndroidColor.parseColor("#FF1744")
                1 -> AndroidColor.parseColor("#38BDF8")
                2 -> AndroidColor.parseColor("#00E676")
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
            BorderGlowMode.SKY_BLUE -> intArrayOf(AndroidColor.parseColor("#38BDF8"))
            BorderGlowMode.DEEP_RED -> intArrayOf(AndroidColor.parseColor("#E50014"))
            BorderGlowMode.DEEP_BLUE -> intArrayOf(AndroidColor.parseColor("#0055FF"))
            BorderGlowMode.DEEP_GREEN -> intArrayOf(AndroidColor.parseColor("#00C820"))
            BorderGlowMode.DEEP_YELLOW -> intArrayOf(AndroidColor.parseColor("#FFD000"))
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
    const val KEY_NUMBER_ROW_ENABLED = "number_row_enabled"
    const val KEY_KEYBOARD_SIZE = "keyboard_size"
    const val KEY_ONE_HANDED_MODE = "one_handed_mode"
    const val KEY_RECENT_EMOJIS = "recent_emojis"
    const val KEY_RECENT_SCREENSHOT_URI = "recent_screenshot_uri"
    const val KEY_RECENT_SCREENSHOT_LABEL = "recent_screenshot_label"
    const val KEY_RECENT_SCREENSHOT_TIME = "recent_screenshot_time"
    const val KEY_RGB_ENABLED = "rgb_enabled"
    const val KEY_APPEARANCE = "keyboard_appearance"
    const val KEY_SPELL_CHECK_WAVE = "spell_check_wave_enabled"
    const val KEY_LEARNED_WORDS = "user_learned_words_v1"
    const val KEY_LEARNED_BIGRAMS = "user_learned_bigrams_v1"
    const val KEY_SCREENSHOT_TREE_URIS = "screenshot_tree_uris_v1"
    const val KEY_LAST_SAF_SYNC_MS = "last_saf_screenshot_sync_ms"
    const val KEY_SEEN_SAF_DOC_IDS = "seen_saf_doc_ids_v1"

    @Volatile
    private var cachedLearnedWords: MutableMap<String, Int>? = null
    @Volatile
    private var cachedRankedWordsList: List<String>? = null
    @Volatile
    private var cachedBigrams: MutableMap<String, MutableList<String>>? = null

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

    fun isNumberRowEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_NUMBER_ROW_ENABLED, true)

    fun setNumberRowEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_NUMBER_ROW_ENABLED, enabled).apply()
    }

    fun getKeyboardSize(context: Context): KeyboardSize {
        val raw = prefs(context).getString(KEY_KEYBOARD_SIZE, KeyboardSize.STANDARD.name)
        return KeyboardSize.entries.firstOrNull { it.name == raw } ?: KeyboardSize.STANDARD
    }

    fun setKeyboardSize(context: Context, size: KeyboardSize) {
        prefs(context).edit().putString(KEY_KEYBOARD_SIZE, size.name).apply()
    }

    fun getOneHandedMode(context: Context): OneHandedMode {
        val raw = prefs(context).getString(KEY_ONE_HANDED_MODE, OneHandedMode.OFF.name)
        return OneHandedMode.entries.firstOrNull { it.name == raw } ?: OneHandedMode.OFF
    }

    fun setOneHandedMode(context: Context, mode: OneHandedMode) {
        prefs(context).edit().putString(KEY_ONE_HANDED_MODE, mode.name).apply()
    }

    fun getRecentEmojis(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_RECENT_EMOJIS, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split("\u001F").filter { it.isNotEmpty() }
    }

    fun recordRecentEmoji(context: Context, emoji: String) {
        val current = getRecentEmojis(context).toMutableList()
        current.remove(emoji)
        current.add(0, emoji)
        val trimmed = current.take(24)
        prefs(context).edit().putString(KEY_RECENT_EMOJIS, trimmed.joinToString("\u001F")).apply()
    }

    fun getRecentScreenshotUri(context: Context): String? =
        prefs(context).getString(KEY_RECENT_SCREENSHOT_URI, null)?.takeIf { it.isNotBlank() }

    fun getRecentScreenshotLabel(context: Context): String =
        prefs(context).getString(KEY_RECENT_SCREENSHOT_LABEL, "Screenshot") ?: "Screenshot"

    fun getRecentScreenshotTime(context: Context): Long =
        prefs(context).getLong(KEY_RECENT_SCREENSHOT_TIME, 0L)

    fun setRecentScreenshot(context: Context, uriString: String, label: String = "Screenshot") {
        prefs(context).edit()
            .putString(KEY_RECENT_SCREENSHOT_URI, uriString)
            .putString(KEY_RECENT_SCREENSHOT_LABEL, label)
            .putLong(KEY_RECENT_SCREENSHOT_TIME, System.currentTimeMillis())
            .apply()
    }

    fun clearRecentScreenshot(context: Context) {
        prefs(context).edit()
            .remove(KEY_RECENT_SCREENSHOT_URI)
            .remove(KEY_RECENT_SCREENSHOT_LABEL)
            .remove(KEY_RECENT_SCREENSHOT_TIME)
            .apply()
    }

    fun getScreenshotTreeUris(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_SCREENSHOT_TREE_URIS, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split("\u001F").filter { it.isNotBlank() }
    }

    fun hasScreenshotTreeUri(context: Context): Boolean =
        getScreenshotTreeUris(context).isNotEmpty()

    fun addScreenshotTreeUri(context: Context, uriStr: String) {
        if (uriStr.isBlank()) return
        val list = getScreenshotTreeUris(context).toMutableList()
        list.remove(uriStr)
        list.add(0, uriStr)
        prefs(context).edit()
            .putString(KEY_SCREENSHOT_TREE_URIS, list.take(5).joinToString("\u001F"))
            .apply()
    }

    fun removeScreenshotTreeUri(context: Context, uriStr: String) {
        val list = getScreenshotTreeUris(context).toMutableList()
        if (list.remove(uriStr)) {
            prefs(context).edit()
                .putString(KEY_SCREENSHOT_TREE_URIS, list.joinToString("\u001F"))
                .apply()
        }
    }

    fun isRgbEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_RGB_ENABLED, true)

    fun setRgbEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_RGB_ENABLED, enabled).apply()
    }

    fun getAppearance(context: Context): KeyboardAppearance {
        val raw = prefs(context).getString(KEY_APPEARANCE, KeyboardAppearance.DARK.name)
        return KeyboardAppearance.entries.firstOrNull { it.name == raw } ?: KeyboardAppearance.DARK
    }

    fun setAppearance(context: Context, appearance: KeyboardAppearance) {
        prefs(context).edit().putString(KEY_APPEARANCE, appearance.name).apply()
    }

    fun isSpellCheckWaveEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SPELL_CHECK_WAVE, true)

    fun setSpellCheckWaveEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_SPELL_CHECK_WAVE, enabled).apply()
    }

    fun isLearnableWord(raw: String): Boolean {
        val clean = raw.trim().trim('.', ',', '!', '?', ':', ';', '"', '\'', '(', ')')
        if (clean.length !in 2..26) return false
        if (!clean.any { it.isLetter() }) return false
        if (clean.any { it in '\u0900'..'\u097F' }) return true
        // Filter random keyboard mashing (4+ identical consecutive chars or 7+ consonant-only letters)
        var repeatRun = 1
        for (i in 1 until clean.length) {
            if (clean[i].lowercaseChar() == clean[i - 1].lowercaseChar()) {
                repeatRun++
                if (repeatRun >= 4) return false
            } else {
                repeatRun = 1
            }
        }
        val asciiLetters = clean.filter { it in 'a'..'z' || it in 'A'..'Z' }.lowercase()
        if (asciiLetters.length >= 7 && asciiLetters.none { it in "aeiouy" }) {
            return false
        }
        return true
    }

    @Synchronized
    fun getLearnedWordCounts(context: Context): Map<String, Int> {
        cachedLearnedWords?.let { return it }
        val map = LinkedHashMap<String, Int>()
        try {
            val raw = prefs(context).getString(KEY_LEARNED_WORDS, "") ?: ""
            if (raw.isNotBlank()) {
                val arr = org.json.JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val w = obj.optString("w").trim()
                    val c = obj.optInt("c", 1).coerceAtLeast(1)
                    if (isLearnableWord(w)) {
                        map[w] = c
                    }
                }
            }
        } catch (_: Exception) {
        }
        cachedLearnedWords = map
        return map
    }

    @Synchronized
    fun getLearnedWordsRanked(context: Context): List<String> {
        cachedRankedWordsList?.let { return it }
        val map = getLearnedWordCounts(context)
        val ranked = map.entries
            .sortedByDescending { it.value }
            .map { it.key }
        cachedRankedWordsList = ranked
        return ranked
    }

    @Synchronized
    fun getLearnedBigrams(context: Context): Map<String, List<String>> {
        cachedBigrams?.let { return it }
        val map = LinkedHashMap<String, MutableList<String>>()
        try {
            val raw = prefs(context).getString(KEY_LEARNED_BIGRAMS, "") ?: ""
            if (raw.isNotBlank()) {
                val obj = org.json.JSONObject(raw)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val arr = obj.optJSONArray(k) ?: continue
                    val list = mutableListOf<String>()
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i).trim()
                        if (item.isNotEmpty()) list.add(item)
                    }
                    if (list.isNotEmpty()) map[k] = list
                }
            }
        } catch (_: Exception) {
        }
        cachedBigrams = map
        return map
    }

    @Synchronized
    fun recordLearnedWord(context: Context, rawWord: String, previousWord: String = "") {
        val clean = rawWord.trim().trim('.', ',', '!', '?', ':', ';', '"', '\'', '(', ')')
        if (!isLearnableWord(clean)) return

        val currentMap = LinkedHashMap(getLearnedWordCounts(context))
        val existingKey = currentMap.keys.firstOrNull { it.equals(clean, ignoreCase = false) }
            ?: currentMap.keys.firstOrNull { it.equals(clean, ignoreCase = true) }

        if (existingKey != null) {
            val count = (currentMap.remove(existingKey) ?: 1) + 1
            // Put updated word at the front for recency, keep user's latest casing if mixed/proper
            val reordered = LinkedHashMap<String, Int>()
            reordered[clean] = count
            reordered.putAll(currentMap)
            cachedLearnedWords = reordered
        } else {
            val reordered = LinkedHashMap<String, Int>()
            reordered[clean] = 1
            reordered.putAll(currentMap)
            if (reordered.size > 600) {
                val toDrop = reordered.entries.sortedBy { it.value }.take(reordered.size - 600).map { it.key }
                for (d in toDrop) reordered.remove(d)
            }
            cachedLearnedWords = reordered
        }
        cachedRankedWordsList = null

        try {
            val arr = org.json.JSONArray()
            for ((w, c) in cachedLearnedWords ?: emptyMap()) {
                arr.put(org.json.JSONObject().put("w", w).put("c", c))
            }
            prefs(context).edit().putString(KEY_LEARNED_WORDS, arr.toString()).apply()
        } catch (_: Exception) {
        }

        val prevClean = previousWord.trim().lowercase()
        if (prevClean.length >= 2 && prevClean.any { it.isLetter() }) {
            val bigrams = LinkedHashMap<String, MutableList<String>>()
            for ((k, v) in getLearnedBigrams(context)) {
                bigrams[k] = v.toMutableList()
            }
            val list = bigrams.getOrPut(prevClean) { mutableListOf() }
            list.removeAll { it.equals(clean, ignoreCase = true) }
            list.add(0, clean)
            if (list.size > 8) list.subList(8, list.size).clear()
            if (bigrams.size > 250) {
                val firstKey = bigrams.keys.firstOrNull()
                if (firstKey != null) bigrams.remove(firstKey)
            }
            cachedBigrams = bigrams
            try {
                val obj = org.json.JSONObject()
                for ((k, v) in bigrams) {
                    obj.put(k, org.json.JSONArray(v))
                }
                prefs(context).edit().putString(KEY_LEARNED_BIGRAMS, obj.toString()).apply()
            } catch (_: Exception) {
            }
        }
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
