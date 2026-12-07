package com.example

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import org.json.JSONArray
import kotlin.math.abs
import kotlin.math.hypot

class RGBKeyboardService : InputMethodService() {

    private enum class PanelMode {
        KEYBOARD,
        DASHBOARD,
        FONTS,
        EMOJI,
        CLIPBOARD,
        NUMPAD,
        SETTINGS
    }

    private var currentThemeIndex = 0
    private var currentFontStyle = FontStyle.NORMAL
    private var currentTypingMode = TypingMode.HINGLISH_TO_HINDI
    private var autoConvertOnSpace = true
    private var keyPopupEnabled = true
    private var glideTypingEnabled = true
    private var autoSuggestionsEnabled = true
    private var reflectWaveEnabled = true
    private var borderGlowMode = BorderGlowMode.RAINBOW
    private var keySoundEnabled = true
    private var keyVibrationEnabled = true
    private var voiceLanguage = "en-IN"

    private var isUppercase = false
    private var isSymbolsMode = false
    private var panelMode = PanelMode.KEYBOARD
    private var tapColorCounter = 0
    private var lastWaveTapTimeMs = 0L

    // Live composing & suggestion state
    private val currentWordRaw = StringBuilder()
    private val clauseRawWords = mutableListOf<String>()
    private var lastCommittedClauseEnglish = ""
    private var lastCommittedGlideWord = ""
    private var previousCommittedWord = ""
    private var currentSuggestions: List<String> = emptyList()

    // Glide swipe state
    private var glideTrackingStarted = false
    private var glideActive = false
    private var glideDownX = 0f
    private var glideDownY = 0f
    private var glideStartLetter = ""
    private val glidePathLetters = StringBuilder()
    private var glideLastAccent = AndroidColor.parseColor("#FF0018")

    // Voice typing
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListeningVoice = false
    private var voiceStatusText: String? = null

    private var rootLayout: FixedHeightFrameLayout? = null
    private var contentLayout: LinearLayout? = null
    private var topBarContainer: LinearLayout? = null
    private var keysContainer: LinearLayout? = null
    private var copyButtonView: TextView? = null
    private var rgbBorderOverlay: RgbBorderOverlayView? = null
    private var popupTextView: TextView? = null

    private val registeredKeyViews = mutableListOf<View>()
    private val registeredLetterKeys = mutableListOf<Pair<String, View>>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var backspaceRunnable: Runnable? = null

    private var clipboardManager: ClipboardManager? = null
    private val clipboardHistory = mutableListOf<String>()
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        readPrimaryClipIntoHistory()
    }

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        syncPrefsFromStorage()
        mainHandler.post { rebuildAllUi() }
    }

    private fun activeTheme(): RgbThemeSpec =
        KeyboardThemes.all.getOrElse(currentThemeIndex) { KeyboardThemes.all[0] }

    override fun onCreate() {
        super.onCreate()
        syncPrefsFromStorage()
        KeyboardPrefs.prefs(this).registerOnSharedPreferenceChangeListener(prefsListener)
        loadClipboardHistory()
        try {
            clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboardManager?.addPrimaryClipChangedListener(clipListener)
            readPrimaryClipIntoHistory()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onDestroy() {
        try {
            updateMicScreenAwake(false)
            KeyboardPrefs.prefs(this).unregisterOnSharedPreferenceChangeListener(prefsListener)
            clipboardManager?.removePrimaryClipChangedListener(clipListener)
            destroySpeechRecognizer()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        super.onDestroy()
    }

    private fun syncPrefsFromStorage() {
        currentTypingMode = KeyboardPrefs.getTypingMode(this)
        currentFontStyle = KeyboardPrefs.getFontStyle(this)
        currentThemeIndex = KeyboardPrefs.getThemeIndex(this)
        autoConvertOnSpace = KeyboardPrefs.isAutoConvert(this)
        keyPopupEnabled = KeyboardPrefs.isPopupEnabled(this)
        glideTypingEnabled = KeyboardPrefs.isGlideTypingEnabled(this)
        autoSuggestionsEnabled = KeyboardPrefs.isAutoSuggestionsEnabled(this)
        reflectWaveEnabled = KeyboardPrefs.isReflectWaveEnabled(this)
        borderGlowMode = KeyboardPrefs.getBorderGlowMode(this)
        keySoundEnabled = KeyboardPrefs.isKeySoundEnabled(this)
        keyVibrationEnabled = KeyboardPrefs.isKeyVibrationEnabled(this)
        voiceLanguage = KeyboardPrefs.getVoiceLanguage(this)
    }

    private fun updateMicScreenAwake(awake: Boolean) {
        try {
            rootLayout?.keepScreenOn = awake
            val win = window?.window ?: return
            if (awake) {
                win.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                win.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        } catch (_: Exception) {
        }
    }

    private fun loadClipboardHistory() {
        try {
            val prefs = KeyboardPrefs.prefs(this)
            val jsonStr = prefs.getString("clip_history", null) ?: return
            val arr = JSONArray(jsonStr)
            clipboardHistory.clear()
            for (i in 0 until arr.length()) {
                val item = arr.optString(i)
                if (item.isNotEmpty()) clipboardHistory.add(item)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun saveClipboardHistory() {
        try {
            val arr = JSONArray()
            for (item in clipboardHistory) arr.put(item)
            KeyboardPrefs.prefs(this).edit().putString("clip_history", arr.toString()).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun addToClipboardHistory(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        clipboardHistory.remove(trimmed)
        clipboardHistory.add(0, trimmed)
        if (clipboardHistory.size > 15) {
            clipboardHistory.subList(15, clipboardHistory.size).clear()
        }
        saveClipboardHistory()
    }

    private fun readPrimaryClipIntoHistory() {
        try {
            val clip = clipboardManager?.primaryClip ?: return
            if (clip.itemCount > 0) {
                val text = clip.getItemAt(0).coerceToText(this)?.toString()
                if (!text.isNullOrBlank()) {
                    addToClipboardHistory(text)
                    if (panelMode == PanelMode.CLIPBOARD) {
                        mainHandler.post { rebuildAllUi() }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun copyCurrentTextToClipboard() {
        try {
            val ic = currentInputConnection
            val selected = ic?.getSelectedText(0)?.toString()
            val textToCopy = if (!selected.isNullOrEmpty()) {
                selected
            } else {
                ic?.getExtractedText(ExtractedTextRequest(), 0)?.text?.toString()
            }
            if (!textToCopy.isNullOrEmpty()) {
                val cm = clipboardManager ?: (getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
                cm?.setPrimaryClip(ClipData.newPlainText("RGB Keyboard", textToCopy))
                addToClipboardHistory(textToCopy)
                showCopyFeedback("Copied!")
            } else {
                showCopyFeedback("Empty")
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun showCopyFeedback(msg: String) {
        copyButtonView?.text = msg
        mainHandler.postDelayed({ copyButtonView?.text = "✂ Copy" }, 1000)
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onConfigureWindow(win: Window, isFullscreen: Boolean, isKeyboardVisible: Boolean) {
        super.onConfigureWindow(win, isFullscreen, isKeyboardVisible)
        if (!isFullscreen) {
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            win.setGravity(Gravity.BOTTOM)
        }
    }

    override fun onCreateInputView(): View {
        try {
            syncPrefsFromStorage()
            val density = resources.displayMetrics.density
            val heightPx = (312 * density).toInt()
            val hPad = (4 * density).toInt()
            val vPad = (4 * density).toInt()

            val root = FixedHeightFrameLayout(this, heightPx).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx)
                setBackgroundColor(AndroidColor.parseColor("#0B0B0F"))
            }
            rootLayout = root

            // Attach Glide Swipe interception cleanly on the root keyboard container (requires crossing onto another letter key)
            val swipeSlopPx = 28f * density
            root.glideInterceptHandler = { ev ->
                handleGlideIntercept(ev, swipeSlopPx)
            }
            root.glideTouchHandler = { ev ->
                handleGlideTouch(ev)
            }

            val content = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    heightPx,
                    Gravity.BOTTOM
                )
                setPadding(hPad, vPad, hPad, vPad)
            }
            contentLayout = content
            root.addView(content)

            val overlay = RgbBorderOverlayView(this) { registeredKeyViews }.apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                updateLightingConfig(borderGlowMode, reflectWaveEnabled)
            }
            rgbBorderOverlay = overlay
            root.addView(overlay)

            val popup = TextView(this).apply {
                textSize = 24f
                setTextColor(AndroidColor.WHITE)
                gravity = Gravity.CENTER
                visibility = View.GONE
                elevation = 24f * density
            }
            popupTextView = popup
            root.addView(
                popup,
                FrameLayout.LayoutParams((46 * density).toInt(), (52 * density).toInt())
            )

            rebuildAllUi()
            return root
        } catch (e: Exception) {
            e.printStackTrace()
            return createFallbackView()
        }
    }

    private fun findLetterAtRootCoords(rx: Float, ry: Float): Pair<String, View>? {
        val root = rootLayout ?: return null
        val rootLoc = intArrayOf(0, 0)
        root.getLocationInWindow(rootLoc)
        val winX = rootLoc[0] + rx
        val winY = rootLoc[1] + ry
        val vLoc = intArrayOf(0, 0)
        val rect = RectF()
        for ((letter, view) in registeredLetterKeys) {
            if (!view.isShown || view.width <= 0 || view.height <= 0) continue
            view.getLocationInWindow(vLoc)
            rect.set(
                vLoc[0].toFloat(),
                vLoc[1].toFloat(),
                (vLoc[0] + view.width).toFloat(),
                (vLoc[1] + view.height).toFloat()
            )
            if (rect.contains(winX, winY)) {
                return letter to view
            }
        }
        return null
    }

    private fun handleGlideIntercept(ev: MotionEvent, swipeSlopPx: Float): Boolean {
        if (!glideTypingEnabled || panelMode != PanelMode.KEYBOARD || isSymbolsMode) {
            return false
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                glideTrackingStarted = false
                glideActive = false
                glideStartLetter = ""
                glidePathLetters.clear()
                val hit = findLetterAtRootCoords(ev.x, ev.y)
                if (hit != null) {
                    glideTrackingStarted = true
                    glideDownX = ev.x
                    glideDownY = ev.y
                    glideStartLetter = hit.first.lowercase()
                    glidePathLetters.append(glideStartLetter)
                }
                return false
            }
            MotionEvent.ACTION_MOVE -> {
                if (!glideTrackingStarted) return false
                if (glideActive) return true
                val dist = hypot(ev.x - glideDownX, ev.y - glideDownY)
                if (dist > swipeSlopPx) {
                    val currentHit = findLetterAtRootCoords(ev.x, ev.y)
                    if (currentHit != null && currentHit.first.lowercase() != glideStartLetter) {
                        glideActive = true
                        hideKeyPopup()
                        rgbBorderOverlay?.setPressedKey(null, activeTheme().accentInt)
                        glideLastAccent = KeyboardThemes.nextTapAccentInt(currentThemeIndex, tapColorCounter)
                        rgbBorderOverlay?.addGlidePoint(glideDownX, glideDownY, glideLastAccent)
                        rgbBorderOverlay?.addGlidePoint(ev.x, ev.y, glideLastAccent)
                        return true
                    }
                }
                return false
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                glideTrackingStarted = false
                return glideActive
            }
        }
        return false
    }

    private fun handleGlideTouch(ev: MotionEvent): Boolean {
        if (!glideActive) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                rgbBorderOverlay?.addGlidePoint(ev.x, ev.y, glideLastAccent)
                val hit = findLetterAtRootCoords(ev.x, ev.y)
                if (hit != null) {
                    val ch = hit.first.lowercase()
                    if (glidePathLetters.isEmpty() || glidePathLetters.last().toString() != ch) {
                        glidePathLetters.append(ch)
                        glideLastAccent = triggerSequentialRgbWave(hit.second)
                        val candidates = HinglishTranslator.decodeGlidePath(glidePathLetters.toString(), currentTypingMode)
                        if (candidates.isNotEmpty()) {
                            currentSuggestions = candidates
                            refreshTopSuggestionBarOnly()
                        }
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                val path = glidePathLetters.toString()
                glideActive = false
                glideTrackingStarted = false
                glidePathLetters.clear()
                rgbBorderOverlay?.clearGlideTrail()
                commitGlideResult(path)
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                glideActive = false
                glideTrackingStarted = false
                glidePathLetters.clear()
                rgbBorderOverlay?.clearGlideTrail()
                return true
            }
        }
        return true
    }

    private fun commitGlideResult(path: String) {
        val ic = currentInputConnection ?: return
        val candidates = HinglishTranslator.decodeGlidePath(path, currentTypingMode)
        val best = candidates.firstOrNull() ?: return
        finalizeComposingWordIfNeeded()

        val formatted = if (currentTypingMode == TypingMode.ENGLISH) {
            UnicodeFontUtil.convert(best, currentFontStyle)
        } else {
            best
        }
        val textToInsert = "$formatted "
        ic.commitText(textToInsert, 1)
        lastCommittedGlideWord = textToInsert
        previousCommittedWord = best
        currentSuggestions = candidates
        refreshTopSuggestionBarOnly()
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        try {
            super.onStartInputView(info, restarting)
            syncPrefsFromStorage()
            resetComposingBuffers()
            readPrimaryClipIntoHistory()
            rebuildAllUi()
            rootLayout?.post {
                val r = rootLayout ?: return@post
                if (r.width > 0 && r.height > 0 && reflectWaveEnabled) {
                    val c = KeyboardThemes.nextTapWaveColorsInt(currentThemeIndex, tapColorCounter++)
                    rgbBorderOverlay?.addWave(r.width / 2f, r.height * 0.65f, c)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        stopVoiceRecognition()
        updateMicScreenAwake(false)
        resetComposingBuffers()
    }

    private fun resetComposingBuffers() {
        currentWordRaw.clear()
        clauseRawWords.clear()
        lastCommittedClauseEnglish = ""
        lastCommittedGlideWord = ""
        previousCommittedWord = ""
        currentSuggestions = emptyList()
    }

    private fun createFallbackView(): View {
        val density = resources.displayMetrics.density
        val heightPx = (312 * density).toInt()
        return FixedHeightFrameLayout(this, heightPx).apply {
            setBackgroundColor(AndroidColor.parseColor("#0B0B0F"))
            val title = TextView(this@RGBKeyboardService).apply {
                text = "RGB Keyboard"
                textSize = 14f
                setTextColor(AndroidColor.parseColor("#00E5FF"))
                gravity = Gravity.CENTER
            }
            addView(title, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }
    }

    private fun showKeyPopup(anchorView: View, text: String) {
        val root = rootLayout ?: return
        val popup = popupTextView ?: return
        if (!keyPopupEnabled || glideActive || text.length > 2 || text == "space" || text == "⌫" || text == "⏎" || text == "⇧" || text == "⬆" || text == "😀") {
            popup.visibility = View.GONE
            return
        }

        val density = resources.displayMetrics.density
        val popupW = (46 * density).toInt()
        val popupH = (52 * density).toInt()

        popup.text = text
        popup.background = GradientDrawable().apply {
            setColor(AndroidColor.parseColor("#282A36"))
            cornerRadius = 10f * density
            setStroke((1f * density).toInt().coerceAtLeast(1), KeyboardThemes.nextTapAccentInt(currentThemeIndex, tapColorCounter))
        }

        val anchorLoc = intArrayOf(0, 0)
        val rootLoc = intArrayOf(0, 0)
        anchorView.getLocationInWindow(anchorLoc)
        root.getLocationInWindow(rootLoc)

        val relLeft = anchorLoc[0] - rootLoc[0]
        val relTop = anchorLoc[1] - rootLoc[1]

        val targetX = (relLeft + anchorView.width / 2f - popupW / 2f)
            .coerceIn(4f * density, (root.width - popupW - 4f * density).coerceAtLeast(4f * density))
        val targetY = (relTop - popupH - 4f * density).coerceAtLeast(2f * density)

        popup.layoutParams = FrameLayout.LayoutParams(popupW, popupH)
        popup.x = targetX
        popup.y = targetY
        popup.visibility = View.VISIBLE
    }

    private fun hideKeyPopup() {
        popupTextView?.visibility = View.GONE
    }

    private fun triggerSequentialRgbWave(view: View): Int {
        val now = SystemClock.uptimeMillis()
        val isRapidMultiTap = (now - lastWaveTapTimeMs) < 380L
        lastWaveTapTimeMs = now

        val colorIndex = tapColorCounter++
        val waveColors = KeyboardThemes.nextTapWaveColorsInt(currentThemeIndex, colorIndex, isRapidMultiTap)
        val accentInt = KeyboardThemes.nextTapAccentInt(currentThemeIndex, colorIndex)
        if (!reflectWaveEnabled) return accentInt
        try {
            val overlay = rgbBorderOverlay ?: return accentInt
            val vLoc = intArrayOf(0, 0)
            val oLoc = intArrayOf(0, 0)
            view.getLocationInWindow(vLoc)
            overlay.getLocationInWindow(oLoc)
            val cx = (vLoc[0] - oLoc[0]) + view.width / 2f
            val cy = (vLoc[1] - oLoc[1]) + view.height / 2f
            overlay.addWave(cx, cy, waveColors)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return accentInt
    }

    private fun rebuildAllUi() {
        val content = contentLayout ?: return
        content.removeAllViews()
        registeredKeyViews.clear()
        registeredLetterKeys.clear()
        rgbBorderOverlay?.updateLightingConfig(borderGlowMode, reflectWaveEnabled)

        val density = resources.displayMetrics.density

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (38 * density).toInt()).apply {
                bottomMargin = (3 * density).toInt()
            }
            gravity = Gravity.CENTER_VERTICAL
        }
        topBarContainer = topBar
        content.addView(topBar)

        if (panelMode == PanelMode.KEYBOARD) {
            buildMainTopSuggestionBar(topBar, density)
            buildQuickEmojiStrip(content, density)
        } else {
            buildDashboardTopHeaderBar(topBar, density)
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            gravity = Gravity.CENTER_HORIZONTAL
        }
        keysContainer = container
        content.addView(container)

        when (panelMode) {
            PanelMode.KEYBOARD -> buildQwertyRows(container, density)
            PanelMode.DASHBOARD -> buildDashboardPanel(container, density)
            PanelMode.FONTS -> buildFontsPanel(container, density)
            PanelMode.EMOJI -> buildEmojiGrid(container, density)
            PanelMode.CLIPBOARD -> buildClipboardPanel(container, density)
            PanelMode.NUMPAD -> buildNumpadPanel(container, density)
            PanelMode.SETTINGS -> buildSettingsPanel(container, density)
        }
    }

    private fun refreshTopSuggestionBarOnly() {
        val topBar = topBarContainer ?: return
        if (panelMode != PanelMode.KEYBOARD) return
        topBar.removeAllViews()
        buildMainTopSuggestionBar(topBar, resources.displayMetrics.density)
    }

    private fun buildMainTopSuggestionBar(topBar: LinearLayout, density: Float) {
        val theme = activeTheme()

        // Left: ⊞ Grid Menu Button (No RGB keycap border glow)
        val gridBtn = TextView(this).apply {
            text = "⊞"
            textSize = 20f
            setTextColor(AndroidColor.parseColor("#E6E8F0"))
            gravity = Gravity.CENTER
            background = createPillBackground(AndroidColor.parseColor("#161820"), AndroidColor.parseColor("#262834"), 8f, density)
            isClickable = true
            isFocusable = true
            setOnClickListener {
                panelMode = PanelMode.DASHBOARD
                rebuildAllUi()
            }
            layoutParams = LinearLayout.LayoutParams((38 * density).toInt(), (34 * density).toInt()).apply {
                marginEnd = (4 * density).toInt()
            }
        }
        topBar.addView(gridBtn)

        // Center: Always show 3 distinct Left | Center | Right suggestions while typing/predicting; NO Listening text banner
        val centerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(0, (34 * density).toInt(), 1f)
            gravity = Gravity.CENTER_VERTICAL
        }

        if (!voiceStatusText.isNullOrEmpty() && !isListeningVoice) {
            val statusTv = TextView(this).apply {
                text = voiceStatusText
                textSize = 11.5f
                setTextColor(theme.accentInt)
                gravity = Gravity.CENTER
                maxLines = 1
                setOnClickListener {
                    voiceStatusText = null
                    refreshTopSuggestionBarOnly()
                }
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT)
            }
            centerRow.addView(statusTv)
        } else if (currentSuggestions.isNotEmpty()) {
            for (idx in 0 until 3) {
                val cand = currentSuggestions.getOrNull(idx)
                if (idx > 0) {
                    centerRow.addView(View(this).apply {
                        layoutParams = LinearLayout.LayoutParams((1 * density).toInt(), (18 * density).toInt())
                        setBackgroundColor(AndroidColor.parseColor("#2E3140"))
                    })
                }
                val candBtn = TextView(this).apply {
                    text = cand ?: ""
                    textSize = 13.5f
                    maxLines = 1
                    typeface = if (idx == 0) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    setTextColor(if (idx == 0) theme.accentInt else AndroidColor.WHITE)
                    gravity = Gravity.CENTER
                    setPadding((4 * density).toInt(), 0, (4 * density).toInt(), 0)
                    isClickable = cand != null
                    isFocusable = cand != null
                    if (cand != null) {
                        setOnClickListener { commitSuggestionCandidate(cand) }
                    }
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                }
                centerRow.addView(candBtn)
            }
        } else {
            val modeChip = TextView(this).apply {
                text = when (currentTypingMode) {
                    TypingMode.HINGLISH_TO_HINDI -> "abc → हिंदी"
                    TypingMode.HINGLISH_TO_ENGLISH -> "Hinglish → Eng"
                    TypingMode.ENGLISH -> if (currentFontStyle == FontStyle.NORMAL) "English" else currentFontStyle.displayName
                }
                textSize = 11.5f
                setTextColor(theme.accentInt)
                gravity = Gravity.CENTER
                maxLines = 1
                setPadding((8 * density).toInt(), 0, (8 * density).toInt(), 0)
                background = createPillBackground(AndroidColor.parseColor("#161820"), AndroidColor.parseColor("#262834"), 8f, density)
                isClickable = true
                isFocusable = true
                setOnClickListener { cycleTypingMode() }
                layoutParams = LinearLayout.LayoutParams(0, (30 * density).toInt(), 1.3f).apply {
                    marginEnd = (4 * density).toInt()
                }
            }
            centerRow.addView(modeChip)

            val clipBtn = TextView(this).apply {
                text = "📋"
                textSize = 14f
                gravity = Gravity.CENTER
                background = createPillBackground(AndroidColor.parseColor("#161820"), AndroidColor.parseColor("#262834"), 8f, density)
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    readPrimaryClipIntoHistory()
                    panelMode = PanelMode.CLIPBOARD
                    rebuildAllUi()
                }
                layoutParams = LinearLayout.LayoutParams((36 * density).toInt(), (30 * density).toInt()).apply {
                    marginEnd = (4 * density).toInt()
                }
            }
            centerRow.addView(clipBtn)

            val copyBtn = TextView(this).apply {
                text = "✂ Copy"
                textSize = 11f
                setTextColor(AndroidColor.WHITE)
                gravity = Gravity.CENTER
                setPadding((6 * density).toInt(), 0, (6 * density).toInt(), 0)
                background = createPillBackground(AndroidColor.parseColor("#161820"), AndroidColor.parseColor("#262834"), 8f, density)
                isClickable = true
                isFocusable = true
                setOnClickListener { copyCurrentTextToClipboard() }
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (30 * density).toInt())
            }
            copyButtonView = copyBtn
            centerRow.addView(copyBtn)
        }

        topBar.addView(centerRow)

        // Sleek Non-Emoji Vector Microphone Button (NO RGB border glow, NO tap wave)
        val micBgColor = if (isListeningVoice) AndroidColor.parseColor("#E50014") else AndroidColor.parseColor("#222530")
        val micBorderColor = if (isListeningVoice) AndroidColor.parseColor("#FF2A40") else AndroidColor.parseColor("#35394A")
        val micContainer = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(micBgColor)
                setStroke((1.2f * density).toInt().coerceAtLeast(1), micBorderColor)
            }
            isClickable = true
            isFocusable = true
            contentDescription = if (isListeningVoice) "Stop Voice Input" else "Start Voice Input"
            setOnClickListener { toggleVoiceTyping() }
            layoutParams = LinearLayout.LayoutParams((34 * density).toInt(), (34 * density).toInt()).apply {
                marginStart = (4 * density).toInt()
            }
        }
        val micIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_mic_sleek)
            setColorFilter(if (isListeningVoice) AndroidColor.WHITE else AndroidColor.parseColor("#E6E8F0"))
            scaleType = ImageView.ScaleType.FIT_CENTER
            val p = (7 * density).toInt()
            setPadding(p, p, p, p)
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        micContainer.addView(micIcon)
        topBar.addView(micContainer)
    }

    private fun buildQuickEmojiStrip(content: LinearLayout, density: Float) {
        val strip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (30 * density).toInt()).apply {
                bottomMargin = (3 * density).toInt()
            }
            gravity = Gravity.CENTER_VERTICAL
        }

        val emojiScroll = HorizontalScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            isHorizontalScrollBarEnabled = false
        }
        val emojiRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val quickEmojis = listOf("😀", "😂", "❤️", "🙏", "😍", "🥰", "🤣", "👍", "😭", "😁", "🔥", "✨", "🙌", "😎")
        for (em in quickEmojis) {
            val eb = TextView(this).apply {
                text = em
                textSize = 17.5f
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    // Emojis intentionally do NOT trigger RGB waves
                    finalizeComposingWordIfNeeded()
                    currentInputConnection?.commitText(em, 1)
                }
            }
            emojiRow.addView(eb, LinearLayout.LayoutParams((35 * density).toInt(), (28 * density).toInt()))
        }
        emojiScroll.addView(emojiRow)
        strip.addView(emojiScroll)

        val moreBtn = TextView(this).apply {
            text = "•••"
            textSize = 12f
            setTextColor(AndroidColor.parseColor("#A5A9B8"))
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            setOnClickListener {
                panelMode = PanelMode.EMOJI
                rebuildAllUi()
            }
            layoutParams = LinearLayout.LayoutParams((34 * density).toInt(), (28 * density).toInt())
        }
        strip.addView(moreBtn)
        content.addView(strip)
    }

    private fun buildDashboardTopHeaderBar(topBar: LinearLayout, density: Float) {
        val theme = activeTheme()

        fun addNavIcon(label: String, isActive: Boolean, isBoldA: Boolean = false, onClick: (View) -> Unit) {
            val tv = TextView(this).apply {
                text = label
                textSize = if (isBoldA) 18f else 16f
                typeface = if (isBoldA) Typeface.SERIF else Typeface.DEFAULT
                setTextColor(if (isActive) theme.accentInt else AndroidColor.parseColor("#E6E8F0"))
                gravity = Gravity.CENTER
                background = if (isActive) {
                    createPillBackground(AndroidColor.parseColor("#1E222E"), theme.accentInt, 8f, density)
                } else {
                    null
                }
                isClickable = true
                isFocusable = true
                setOnClickListener { onClick(it) }
                layoutParams = LinearLayout.LayoutParams(0, (34 * density).toInt(), 1f).apply {
                    marginEnd = (2 * density).toInt()
                }
            }
            topBar.addView(tv)
        }

        addNavIcon("←", false) { panelMode = PanelMode.KEYBOARD; rebuildAllUi() }
        addNavIcon("😀", panelMode == PanelMode.EMOJI) { panelMode = PanelMode.EMOJI; rebuildAllUi() }
        addNavIcon("📋", panelMode == PanelMode.CLIPBOARD) {
            readPrimaryClipIntoHistory(); panelMode = PanelMode.CLIPBOARD; rebuildAllUi()
        }
        addNavIcon("𝐀", panelMode == PanelMode.FONTS, isBoldA = true) {
            panelMode = PanelMode.FONTS; rebuildAllUi()
        }
        addNavIcon("A⇄अ", panelMode == PanelMode.DASHBOARD) {
            panelMode = PanelMode.DASHBOARD; rebuildAllUi()
        }
        addNavIcon("⚙", panelMode == PanelMode.SETTINGS) {
            panelMode = PanelMode.SETTINGS; rebuildAllUi()
        }

        // Non-emoji vector mic slot in dashboard header
        val micSlot = FrameLayout(this).apply {
            background = if (isListeningVoice) {
                createPillBackground(AndroidColor.parseColor("#E50014"), AndroidColor.parseColor("#FF2A40"), 8f, density)
            } else null
            isClickable = true
            isFocusable = true
            setOnClickListener {
                panelMode = PanelMode.KEYBOARD
                rebuildAllUi()
                toggleVoiceTyping()
            }
            layoutParams = LinearLayout.LayoutParams(0, (34 * density).toInt(), 1f)
        }
        val micImg = ImageView(this).apply {
            setImageResource(R.drawable.ic_mic_sleek)
            setColorFilter(if (isListeningVoice) AndroidColor.WHITE else AndroidColor.parseColor("#E6E8F0"))
            scaleType = ImageView.ScaleType.FIT_CENTER
            val p = (8 * density).toInt()
            setPadding(p, p, p, p)
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        micSlot.addView(micImg)
        topBar.addView(micSlot)
    }

    private fun buildDashboardPanel(container: LinearLayout, density: Float) {
        val theme = activeTheme()

        val actionStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (54 * density).toInt()).apply {
                bottomMargin = (6 * density).toInt()
            }
            gravity = Gravity.CENTER
        }

        fun addQuickTool(icon: String, label: String, onClick: () -> Unit) {
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    triggerSequentialRgbWave(it)
                    onClick()
                }
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            }
            col.addView(TextView(this).apply {
                text = icon; textSize = 17f; setTextColor(AndroidColor.WHITE); gravity = Gravity.CENTER
            })
            col.addView(TextView(this).apply {
                text = label; textSize = 10.5f; setTextColor(AndroidColor.parseColor("#9EA3B2")); gravity = Gravity.CENTER; maxLines = 1
            })
            actionStrip.addView(col)
        }

        addQuickTool("𝐀", "Stylish Text") { panelMode = PanelMode.FONTS; rebuildAllUi() }
        addQuickTool("😀", "Emoji") { panelMode = PanelMode.EMOJI; rebuildAllUi() }
        addQuickTool("📋", "Clipboard") { readPrimaryClipIntoHistory(); panelMode = PanelMode.CLIPBOARD; rebuildAllUi() }
        addQuickTool("1234", "Num Pad") { panelMode = PanelMode.NUMPAD; rebuildAllUi() }
        addQuickTool("🎨", "Settings") { panelMode = PanelMode.SETTINGS; rebuildAllUi() }
        container.addView(actionStrip)

        val rowA = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                bottomMargin = (6 * density).toInt()
            }
        }
        rowA.addView(
            createModePreviewCard(
                title = "abc → हिंदी",
                previewLine1 = "dog → डॉग",
                previewLine2 = "cat → कैट",
                isSelected = currentTypingMode == TypingMode.HINGLISH_TO_HINDI,
                accentColor = theme.accentInt,
                density = density
            ) { selectTypingMode(TypingMode.HINGLISH_TO_HINDI) }
        )
        rowA.addView(
            createModePreviewCard(
                title = "Hinglish → English",
                previewLine1 = "kya haal hai",
                previewLine2 = "→ How are you?",
                isSelected = currentTypingMode == TypingMode.HINGLISH_TO_ENGLISH,
                accentColor = theme.accentInt,
                density = density
            ) { selectTypingMode(TypingMode.HINGLISH_TO_ENGLISH) }
        )
        container.addView(rowA)

        val rowB = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        rowB.addView(
            createModePreviewCard(
                title = "English",
                previewLine1 = "q w e r t y",
                previewLine2 = "Glide & Suggest",
                isSelected = currentTypingMode == TypingMode.ENGLISH,
                accentColor = theme.accentInt,
                density = density
            ) { selectTypingMode(TypingMode.ENGLISH) }
        )
        rowB.addView(
            createModePreviewCard(
                title = "𝐀 Stylish Fonts (${currentFontStyle.displayName})",
                previewLine1 = "𝐁𝐨𝐥𝐝  𝐼𝑡𝑎𝑙𝑖𝑐",
                previewLine2 = "𝔊𝔬𝔱𝔥𝔦𝔠  🅑🅤🅑🅑🅛🅔",
                isSelected = currentFontStyle != FontStyle.NORMAL,
                accentColor = theme.accentInt,
                density = density
            ) { panelMode = PanelMode.FONTS; rebuildAllUi() }
        )
        container.addView(rowB)
    }

    private fun createModePreviewCard(
        title: String,
        previewLine1: String,
        previewLine2: String,
        isSelected: Boolean,
        accentColor: Int,
        density: Float,
        onClick: () -> Unit
    ): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                marginStart = (4 * density).toInt()
                marginEnd = (4 * density).toInt()
            }
            setPadding((6 * density).toInt(), (4 * density).toInt(), (6 * density).toInt(), (4 * density).toInt())
            isClickable = true
            isFocusable = true
            setOnClickListener {
                onClick()
            }
        }

        val previewBox = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            background = GradientDrawable().apply {
                setColor(AndroidColor.parseColor("#181A22"))
                cornerRadius = 10f * density
                setStroke(
                    ((if (isSelected) 1.5f else 0.8f) * density).toInt().coerceAtLeast(1),
                    if (isSelected) accentColor else AndroidColor.parseColor("#2B2E3D")
                )
            }
            setPadding((6 * density).toInt(), (6 * density).toInt(), (6 * density).toInt(), (6 * density).toInt())
        }

        val innerTextCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        innerTextCol.addView(TextView(this).apply {
            text = previewLine1; textSize = 12f; setTextColor(AndroidColor.parseColor("#D8DBE6")); gravity = Gravity.CENTER; maxLines = 1
        })
        innerTextCol.addView(TextView(this).apply {
            text = previewLine2; textSize = 11.5f; setTextColor(accentColor); gravity = Gravity.CENTER; maxLines = 1
        })
        previewBox.addView(innerTextCol)

        if (isSelected) {
            previewBox.addView(TextView(this).apply {
                text = "✓"
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(AndroidColor.BLACK)
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(AndroidColor.WHITE)
                }
                layoutParams = FrameLayout.LayoutParams((20 * density).toInt(), (20 * density).toInt(), Gravity.TOP or Gravity.END)
            })
        }

        card.addView(previewBox)
        card.addView(TextView(this).apply {
            text = title
            textSize = 11.5f
            maxLines = 1
            typeface = if (isSelected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            setTextColor(if (isSelected) AndroidColor.WHITE else AndroidColor.parseColor("#B8BCC8"))
            gravity = Gravity.CENTER
            setPadding(0, (3 * density).toInt(), 0, 0)
        })
        return card
    }

    private fun buildFontsPanel(container: LinearLayout, density: Float) {
        val theme = activeTheme()
        container.addView(TextView(this).apply {
            text = "𝐀 Select Stylish Font (Applies to English typing)"
            textSize = 11.5f
            setTextColor(theme.accentInt)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, (4 * density).toInt())
        })

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val grid = GridLayout(this).apply {
            columnCount = 2
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        for (style in FontStyle.entries) {
            val isSelected = style == currentFontStyle
            val sample = if (style == FontStyle.NORMAL) "Normal abc" else UnicodeFontUtil.convert("Abc 123", style)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    setColor(if (isSelected) AndroidColor.parseColor("#1D2430") else AndroidColor.parseColor("#181A22"))
                    cornerRadius = 8f * density
                    setStroke(
                        ((if (isSelected) 1.3f else 0.8f) * density).toInt().coerceAtLeast(1),
                        if (isSelected) theme.accentInt else AndroidColor.parseColor("#2B2E3D")
                    )
                }
                setPadding((8 * density).toInt(), (6 * density).toInt(), (8 * density).toInt(), (6 * density).toInt())
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    currentFontStyle = style
                    KeyboardPrefs.setFontStyle(this@RGBKeyboardService, style)
                    if (style != FontStyle.NORMAL && currentTypingMode != TypingMode.ENGLISH) {
                        currentTypingMode = TypingMode.ENGLISH
                        KeyboardPrefs.setTypingMode(this@RGBKeyboardService, TypingMode.ENGLISH)
                    }
                    panelMode = PanelMode.KEYBOARD
                    rebuildAllUi()
                }
            }
            card.addView(TextView(this).apply {
                text = style.displayName; textSize = 13f
                setTextColor(if (isSelected) theme.accentInt else AndroidColor.WHITE); gravity = Gravity.CENTER
            })
            card.addView(TextView(this).apply {
                text = sample; textSize = 11f
                setTextColor(AndroidColor.parseColor("#9DA2B3")); gravity = Gravity.CENTER
            })
            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = (48 * density).toInt()
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins((3 * density).toInt(), (3 * density).toInt(), (3 * density).toInt(), (3 * density).toInt())
            }
            grid.addView(card, params)
        }
        scroll.addView(grid)
        container.addView(scroll)
    }

    private fun buildSettingsPanel(container: LinearLayout, density: Float) {
        val theme = activeTheme()
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setPadding((4 * density).toInt(), (2 * density).toInt(), (4 * density).toInt(), (6 * density).toInt())
        }

        // Clean organized Settings cards inside IME
        list.addView(createSettingsToggleRow(
            title = "Tap Reflect Wave",
            subtitle = "Deep Red → Blue → Green → Yellow wave across key borders",
            checked = reflectWaveEnabled,
            accentColor = theme.accentInt,
            density = density
        ) {
            reflectWaveEnabled = !reflectWaveEnabled
            KeyboardPrefs.setReflectWaveEnabled(this, reflectWaveEnabled)
            rgbBorderOverlay?.updateLightingConfig(borderGlowMode, reflectWaveEnabled)
            rebuildAllUi()
        })

        list.addView(TextView(this).apply {
            text = "Key Border Always-On Color"
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(AndroidColor.parseColor("#B8BCC8"))
            setPadding((4 * density).toInt(), (4 * density).toInt(), 0, (4 * density).toInt())
        })

        val glowRow = HorizontalScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (36 * density).toInt()).apply {
                bottomMargin = (6 * density).toInt()
            }
            isHorizontalScrollBarEnabled = false
        }
        val glowInner = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (mode in BorderGlowMode.entries) {
            val selected = mode == borderGlowMode
            val chipColor = mode.previewHex.toInt()
            val chip = TextView(this).apply {
                text = mode.label
                textSize = 11.5f
                typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(
                    if (selected && (mode == BorderGlowMode.DEEP_YELLOW)) AndroidColor.BLACK
                    else AndroidColor.WHITE
                )
                gravity = Gravity.CENTER
                setPadding((12 * density).toInt(), 0, (12 * density).toInt(), 0)
                background = createPillBackground(
                    if (selected) chipColor else AndroidColor.parseColor("#181A22"),
                    if (selected) chipColor else AndroidColor.parseColor("#2B2D3A"),
                    8f,
                    density
                )
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    borderGlowMode = mode
                    KeyboardPrefs.setBorderGlowMode(this@RGBKeyboardService, mode)
                    rgbBorderOverlay?.updateLightingConfig(borderGlowMode, reflectWaveEnabled)
                    rebuildAllUi()
                }
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (32 * density).toInt()).apply {
                    marginEnd = (6 * density).toInt()
                }
            }
            glowInner.addView(chip)
        }
        glowRow.addView(glowInner)
        list.addView(glowRow)

        list.addView(createSettingsToggleRow(
            title = "Glide Typing (Swipe)",
            subtitle = "Slide finger across letters to type words smoothly",
            checked = glideTypingEnabled,
            accentColor = theme.accentInt,
            density = density
        ) {
            glideTypingEnabled = !glideTypingEnabled
            KeyboardPrefs.setGlideTypingEnabled(this, glideTypingEnabled)
            rebuildAllUi()
        })

        list.addView(createSettingsToggleRow(
            title = "Auto-Suggestions Bar",
            subtitle = "3-slot suggestions from 1st letter (p → please | people | problem)",
            checked = autoSuggestionsEnabled,
            accentColor = theme.accentInt,
            density = density
        ) {
            autoSuggestionsEnabled = !autoSuggestionsEnabled
            KeyboardPrefs.setAutoSuggestionsEnabled(this, autoSuggestionsEnabled)
            rebuildAllUi()
        })

        list.addView(createSettingsToggleRow(
            title = "Auto-Convert Hinglish on Space",
            subtitle = "Convert word/sentence to Hindi or English on Space",
            checked = autoConvertOnSpace,
            accentColor = theme.accentInt,
            density = density
        ) {
            autoConvertOnSpace = !autoConvertOnSpace
            KeyboardPrefs.setAutoConvert(this, autoConvertOnSpace)
            rebuildAllUi()
        })

        list.addView(createSettingsToggleRow(
            title = "Key Press Popup Preview",
            subtitle = "Show floating letter preview bubble when tapping keys",
            checked = keyPopupEnabled,
            accentColor = theme.accentInt,
            density = density
        ) {
            keyPopupEnabled = !keyPopupEnabled
            KeyboardPrefs.setPopupEnabled(this, keyPopupEnabled)
            rebuildAllUi()
        })

        list.addView(createSettingsToggleRow(
            title = "Key Tap Sound",
            subtitle = "Play crisp click sound on keyboard & dialer taps",
            checked = keySoundEnabled,
            accentColor = theme.accentInt,
            density = density
        ) {
            keySoundEnabled = !keySoundEnabled
            KeyboardPrefs.setKeySoundEnabled(this, keySoundEnabled)
            rebuildAllUi()
        })

        list.addView(createSettingsToggleRow(
            title = "Key Tap Vibration",
            subtitle = "Haptic feedback on keyboard & dialer taps",
            checked = keyVibrationEnabled,
            accentColor = theme.accentInt,
            density = density
        ) {
            keyVibrationEnabled = !keyVibrationEnabled
            KeyboardPrefs.setKeyVibrationEnabled(this, keyVibrationEnabled)
            rebuildAllUi()
        })

        list.addView(createSettingsToggleRow(
            title = "Voice Mic Language",
            subtitle = if (voiceLanguage == "hi-IN") "Currently: Hindi (hi-IN)" else "Currently: English / Hinglish (en-IN)",
            checked = voiceLanguage == "hi-IN",
            accentColor = theme.accentInt,
            density = density
        ) {
            voiceLanguage = if (voiceLanguage == "hi-IN") "en-IN" else "hi-IN"
            KeyboardPrefs.setVoiceLanguage(this, voiceLanguage)
            rebuildAllUi()
        })

        list.addView(TextView(this).apply {
            text = "Tap Wave Palette"
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(AndroidColor.parseColor("#B8BCC8"))
            setPadding((4 * density).toInt(), (6 * density).toInt(), 0, (4 * density).toInt())
        })

        val themeRow = HorizontalScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (38 * density).toInt()).apply {
                bottomMargin = (8 * density).toInt()
            }
            isHorizontalScrollBarEnabled = false
        }
        val themeInner = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (i in KeyboardThemes.all.indices) {
            val th = KeyboardThemes.all[i]
            val selected = i == currentThemeIndex
            val chip = TextView(this).apply {
                text = th.name
                textSize = 11.5f
                typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (selected && th.accentInt == AndroidColor.parseColor("#FFD000")) AndroidColor.BLACK else AndroidColor.WHITE)
                gravity = Gravity.CENTER
                setPadding((12 * density).toInt(), 0, (12 * density).toInt(), 0)
                background = createPillBackground(
                    if (selected) th.accentInt else AndroidColor.parseColor("#181A22"),
                    if (selected) th.accentInt else AndroidColor.parseColor("#2B2D3A"),
                    8f,
                    density
                )
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    currentThemeIndex = i
                    KeyboardPrefs.setThemeIndex(this@RGBKeyboardService, i)
                    rgbBorderOverlay?.updateLightingConfig(borderGlowMode, reflectWaveEnabled)
                    rebuildAllUi()
                }
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (34 * density).toInt()).apply {
                    marginEnd = (6 * density).toInt()
                }
            }
            themeInner.addView(chip)
        }
        themeRow.addView(themeInner)
        list.addView(themeRow)

        val openAppBtn = TextView(this).apply {
            text = "⚙ Open Full App Settings"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(theme.accentInt)
            gravity = Gravity.CENTER
            background = createPillBackground(AndroidColor.parseColor("#181A22"), theme.accentInt, 10f, density)
            isClickable = true
            isFocusable = true
            setOnClickListener {
                val intent = Intent(this@RGBKeyboardService, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
            }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (42 * density).toInt())
        }
        list.addView(openAppBtn)

        scroll.addView(list)
        container.addView(scroll)
    }

    private fun createSettingsToggleRow(
        title: String,
        subtitle: String,
        checked: Boolean,
        accentColor: Int,
        density: Float,
        onClick: () -> Unit
    ): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = createPillBackground(AndroidColor.parseColor("#161820"), AndroidColor.parseColor("#252836"), 10f, density)
            setPadding((12 * density).toInt(), (9 * density).toInt(), (12 * density).toInt(), (9 * density).toInt())
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (6 * density).toInt()
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }

        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = (10 * density).toInt()
            }
        }
        textCol.addView(TextView(this).apply {
            text = title
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(AndroidColor.WHITE)
        })
        textCol.addView(TextView(this).apply {
            text = subtitle
            textSize = 10.5f
            setTextColor(AndroidColor.parseColor("#8E93A6"))
        })
        row.addView(textCol)

        row.addView(TextView(this).apply {
            text = if (checked) "ON" else "OFF"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(if (checked) AndroidColor.BLACK else AndroidColor.parseColor("#B0B5C4"))
            gravity = Gravity.CENTER
            background = createPillBackground(
                if (checked) accentColor else AndroidColor.parseColor("#252836"),
                if (checked) accentColor else AndroidColor.parseColor("#35394A"),
                14f,
                density
            )
            layoutParams = LinearLayout.LayoutParams((48 * density).toInt(), (26 * density).toInt())
        })
        return row
    }

    private fun buildNumpadPanel(container: LinearLayout, density: Float) {
        val theme = activeTheme()
        val rowHeight = (46 * density).toInt()
        val gap = (3 * density).toInt()
        val rows = listOf(
            listOf("1", "2", "3", "+"),
            listOf("4", "5", "6", "-"),
            listOf("7", "8", "9", "*"),
            listOf(".", "0", "⌫", "⏎")
        )
        for (r in rows) {
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, rowHeight).apply {
                    setMargins(0, gap, 0, gap)
                }
                gravity = Gravity.CENTER
            }
            for (k in r) {
                when (k) {
                    "⌫" -> rowLayout.addView(createBackspaceKey(1f, theme, gap, rowHeight))
                    "⏎" -> rowLayout.addView(createSpecialKey("⏎", 1f, theme, gap, rowHeight, labelSizeSp = 18f, isAccentIcon = true) { handleEnter() })
                    else -> rowLayout.addView(createLetterKey(k, 1f, theme, gap, rowHeight, null, trackForGlide = false))
                }
            }
            container.addView(rowLayout)
        }
    }

    private fun buildQwertyRows(container: LinearLayout, density: Float) {
        val theme = activeTheme()
        val row1 = if (isSymbolsMode) listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
        else if (isUppercase) listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P")
        else listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")

        val row2 = if (isSymbolsMode) listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/")
        else if (isUppercase) listOf("A", "S", "D", "F", "G", "H", "J", "K", "L")
        else listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")

        val row3Letters = if (isSymbolsMode) listOf("*", "\"", "'", ":", ";", "!", "?", ",")
        else if (isUppercase) listOf("Z", "X", "C", "V", "B", "N", "M")
        else listOf("z", "x", "c", "v", "b", "n", "m")

        val rowHeight = (49 * density).toInt()
        val vGap = (2 * density).toInt()
        val hGap = (2 * density).toInt()

        container.addView(createKeyRow(row1, theme, !isSymbolsMode, rowHeight, vGap, hGap))

        val row2View = createKeyRow(row2, theme, false, rowHeight, vGap, hGap)
        if (!isSymbolsMode) {
            val sidePad = (15 * density).toInt()
            row2View.setPadding(sidePad, 0, sidePad, 0)
        }
        container.addView(row2View)

        val row3Layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, rowHeight).apply {
                setMargins(0, vGap, 0, vGap)
            }
            gravity = Gravity.CENTER
        }
        row3Layout.addView(createSpecialKey(if (isUppercase) "⇧" else "⬆", 1.35f, theme, hGap, rowHeight) {
            isUppercase = !isUppercase
            rebuildAllUi()
        })
        for (k in row3Letters) {
            row3Layout.addView(createLetterKey(k, 1.0f, theme, hGap, rowHeight, null, trackForGlide = !isSymbolsMode))
        }
        row3Layout.addView(createBackspaceKey(1.35f, theme, hGap, rowHeight))
        container.addView(row3Layout)

        val row4Layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, rowHeight).apply {
                setMargins(0, vGap, 0, vGap)
            }
            gravity = Gravity.CENTER
        }

        row4Layout.addView(createSpecialKey(if (isSymbolsMode) "ABC" else "?123", 1.25f, theme, hGap, rowHeight, labelSizeSp = 13f) {
            isSymbolsMode = !isSymbolsMode
            rebuildAllUi()
        })

        row4Layout.addView(createSpecialKey("😀", 0.95f, theme, hGap, rowHeight, labelSizeSp = 15f, enableRgbBorder = false) {
            panelMode = PanelMode.EMOJI
            rebuildAllUi()
        })

        row4Layout.addView(createSpecialKey(currentTypingMode.shortBadge, 0.95f, theme, hGap, rowHeight, labelSizeSp = 14f, isAccentIcon = true) {
            cycleTypingMode()
        })

        val spaceLabel = when (currentTypingMode) {
            TypingMode.HINGLISH_TO_HINDI -> "abc → हिंदी"
            TypingMode.HINGLISH_TO_ENGLISH -> "Hinglish → English"
            TypingMode.ENGLISH -> "RGB Keyboard"
        }
        row4Layout.addView(createSpecialKey(spaceLabel, 3.6f, theme, hGap, rowHeight, labelSizeSp = 12f, isSpace = true) {
            handleSpaceKey()
        })

        row4Layout.addView(createSpecialKey(".", 0.95f, theme, hGap, rowHeight, labelSizeSp = 18f) {
            handlePunctuation(".")
        })

        row4Layout.addView(createSpecialKey("⏎", 1.4f, theme, hGap, rowHeight, labelSizeSp = 18f, isAccentIcon = true) {
            handleEnter()
        })

        container.addView(row4Layout)
    }

    private fun buildClipboardPanel(container: LinearLayout, density: Float) {
        val theme = activeTheme()
        val actionHeight = (38 * density).toInt()
        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, actionHeight).apply {
                bottomMargin = (4 * density).toInt()
            }
            gravity = Gravity.CENTER_VERTICAL
        }

        actionRow.addView(createSpecialKey("✂ Copy Text", 1.2f, theme, (2 * density).toInt(), actionHeight, labelSizeSp = 12f) {
            copyCurrentTextToClipboard()
            rebuildAllUi()
        })

        actionRow.addView(createSpecialKey("📋 Paste Latest", 1.3f, theme, (2 * density).toInt(), actionHeight, labelSizeSp = 12f, isAccentIcon = true) {
            readPrimaryClipIntoHistory()
            val latest = clipboardHistory.firstOrNull()
            if (!latest.isNullOrEmpty()) {
                finalizeComposingWordIfNeeded()
                currentInputConnection?.commitText(latest, 1)
            }
        })

        actionRow.addView(createSpecialKey("🗑 Clear", 0.9f, theme, (2 * density).toInt(), actionHeight, labelSizeSp = 12f) {
            clipboardHistory.clear()
            saveClipboardHistory()
            rebuildAllUi()
        })
        container.addView(actionRow)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val listCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        if (clipboardHistory.isEmpty()) {
            listCol.addView(TextView(this).apply {
                text = "Clipboard is empty. Tap '✂ Copy Text' or copy anything to paste here."
                textSize = 12f
                setTextColor(AndroidColor.parseColor("#8A8D9A"))
                gravity = Gravity.CENTER
                setPadding(16, 40, 16, 40)
            })
        } else {
            for (clipText in clipboardHistory) {
                val itemView = TextView(this).apply {
                    text = clipText.replace("\n", " ")
                    maxLines = 2
                    textSize = 13f
                    setTextColor(AndroidColor.WHITE)
                    background = createIdleKeyBackground(AndroidColor.parseColor("#1A1B22"), 8f)
                    setPadding((12 * density).toInt(), (10 * density).toInt(), (12 * density).toInt(), (10 * density).toInt())
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        finalizeComposingWordIfNeeded()
                        currentInputConnection?.commitText(clipText, 1)
                    }
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = (4 * density).toInt()
                    }
                }
                listCol.addView(itemView)
            }
        }
        scroll.addView(listCol)
        container.addView(scroll)
    }

    private fun buildEmojiGrid(container: LinearLayout, density: Float) {
        val emojis = listOf(
            "😀", "😂", "😍", "🥳", "😎", "🔥", "❤️", "👍", "🙏", "✨",
            "🚀", "💪", "🎉", "💯", "⭐", "👏", "🙌", "💥", "👑", "🌹",
            "😊", "😉", "😘", "🤩", "😜", "😱", "🤔", "😴", "😇", "🍕",
            "☕", "🍺", "🎧", "🎮", "⚽", "🏀", "🚗", "💡", "💎", "💻"
        )

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val gridLayout = GridLayout(this).apply {
            columnCount = 8
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setPadding(4, 2, 4, 2)
        }

        for (emoji in emojis) {
            val btn = TextView(this).apply {
                text = emoji
                textSize = 19f
                gravity = Gravity.CENTER
                background = createIdleKeyBackground(AndroidColor.parseColor("#1A1B22"), 8f)
                setOnClickListener {
                    // Emojis intentionally NEVER trigger RGB border glow or waves
                    finalizeComposingWordIfNeeded()
                    currentInputConnection?.commitText(emoji, 1)
                }
            }
            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = (42 * density).toInt()
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins((2 * density).toInt(), (2 * density).toInt(), (2 * density).toInt(), (2 * density).toInt())
            }
            gridLayout.addView(btn, params)
        }
        scroll.addView(gridLayout)
        container.addView(scroll)
    }

    private fun createKeyRow(
        keys: List<String>,
        theme: RgbThemeSpec,
        hasNumberHints: Boolean,
        rowHeight: Int,
        vGap: Int,
        hGap: Int
    ): LinearLayout {
        val numberHints = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, rowHeight).apply {
                setMargins(0, vGap, 0, vGap)
            }
            gravity = Gravity.CENTER

            for (i in keys.indices) {
                val hint = if (hasNumberHints && i < numberHints.size) numberHints[i] else null
                addView(createLetterKey(keys[i], 1.0f, theme, hGap, rowHeight, hint, trackForGlide = !isSymbolsMode))
            }
        }
    }

    private fun createLetterKey(
        k: String,
        weight: Float,
        theme: RgbThemeSpec,
        hGap: Int,
        rowHeight: Int,
        numberHint: String?,
        trackForGlide: Boolean
    ): View {
        val keyLayout = FrameLayout(this).apply {
            background = createIdleKeyBackground(AndroidColor.parseColor("#1A1B22"), 8f)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(0, rowHeight, weight).apply {
                setMargins(hGap, 0, hGap, 0)
            }
        }
        registeredKeyViews.add(keyLayout)
        if (trackForGlide && k.length == 1 && (k[0] in 'a'..'z' || k[0] in 'A'..'Z')) {
            registeredLetterKeys.add(k to keyLayout)
        }

        keyLayout.addView(TextView(this).apply {
            text = k
            textSize = 18f
            setTextColor(AndroidColor.WHITE)
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        })

        if (numberHint != null) {
            val density = resources.displayMetrics.density
            keyLayout.addView(TextView(this).apply {
                text = numberHint
                textSize = 9f
                setTextColor(AndroidColor.parseColor("#8A8D9A"))
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                ).apply {
                    marginEnd = (4 * density).toInt()
                    topMargin = (1 * density).toInt()
                }
            })
        }

        keyLayout.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    showKeyPopup(v, k)
                    KeyFeedbackHelper.trigger(this, v, keySoundEnabled, keyVibrationEnabled)
                    val tapAccent = triggerSequentialRgbWave(v)
                    rgbBorderOverlay?.setPressedKey(v, tapAccent)
                }
                MotionEvent.ACTION_UP -> {
                    hideKeyPopup()
                    rgbBorderOverlay?.setPressedKey(null, theme.accentInt)
                    if (!glideActive) {
                        handleCharacterPress(k)
                    }
                }
                MotionEvent.ACTION_CANCEL -> {
                    hideKeyPopup()
                    rgbBorderOverlay?.setPressedKey(null, theme.accentInt)
                }
            }
            true
        }

        return keyLayout
    }

    private fun sendCursorDpadEvent(keyCode: Int) {
        val ic = currentInputConnection ?: return
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    private fun createSpecialKey(
        label: String,
        weight: Float,
        theme: RgbThemeSpec,
        hGap: Int,
        rowHeight: Int,
        labelSizeSp: Float = 14f,
        isAccentIcon: Boolean = false,
        isSpace: Boolean = false,
        enableRgbBorder: Boolean = true,
        onClick: () -> Unit
    ): View {
        val density = resources.displayMetrics.density
        val bgColor = if (isSpace) AndroidColor.parseColor("#1A1B22") else AndroidColor.parseColor("#14151B")
        val keyLayout = FrameLayout(this).apply {
            background = createIdleKeyBackground(bgColor, 8f)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(0, rowHeight, weight).apply {
                setMargins(hGap, 0, hGap, 0)
            }
        }
        if (enableRgbBorder) {
            registeredKeyViews.add(keyLayout)
        }

        keyLayout.addView(TextView(this).apply {
            text = label
            textSize = labelSizeSp
            setTextColor(
                when {
                    isAccentIcon -> theme.accentInt
                    isSpace -> AndroidColor.parseColor("#9A9DAA")
                    else -> AndroidColor.WHITE
                }
            )
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        })

        var spaceDownX = 0f
        var spaceDownY = 0f
        var spaceStepX = 0f
        var spaceStepY = 0f
        var isSpaceDraggingCursor = false

        keyLayout.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    spaceDownX = event.x
                    spaceDownY = event.y
                    spaceStepX = event.x
                    spaceStepY = event.y
                    isSpaceDraggingCursor = false
                    KeyFeedbackHelper.trigger(this, v, keySoundEnabled, keyVibrationEnabled)
                    if (enableRgbBorder) {
                        val tapAccent = triggerSequentialRgbWave(v)
                        rgbBorderOverlay?.setPressedKey(v, tapAccent)
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (isSpace) {
                        val dxTotal = event.x - spaceDownX
                        val dyTotal = event.y - spaceDownY
                        if (!isSpaceDraggingCursor && (abs(dxTotal) >= 12f * density || abs(dyTotal) >= 22f * density)) {
                            isSpaceDraggingCursor = true
                            finalizeComposingWordIfNeeded()
                        }
                        if (isSpaceDraggingCursor) {
                            val stepXPx = 11f * density
                            while (event.x - spaceStepX >= stepXPx) {
                                sendCursorDpadEvent(KeyEvent.KEYCODE_DPAD_RIGHT)
                                spaceStepX += stepXPx
                            }
                            while (spaceStepX - event.x >= stepXPx) {
                                sendCursorDpadEvent(KeyEvent.KEYCODE_DPAD_LEFT)
                                spaceStepX -= stepXPx
                            }
                            val stepYPx = 20f * density
                            while (event.y - spaceStepY >= stepYPx) {
                                sendCursorDpadEvent(KeyEvent.KEYCODE_DPAD_DOWN)
                                spaceStepY += stepYPx
                            }
                            while (spaceStepY - event.y >= stepYPx) {
                                sendCursorDpadEvent(KeyEvent.KEYCODE_DPAD_UP)
                                spaceStepY -= stepYPx
                            }
                        }
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (enableRgbBorder) {
                        rgbBorderOverlay?.setPressedKey(null, theme.accentInt)
                    }
                    if (!isSpaceDraggingCursor) {
                        onClick()
                    }
                    isSpaceDraggingCursor = false
                }
                MotionEvent.ACTION_CANCEL -> {
                    if (enableRgbBorder) {
                        rgbBorderOverlay?.setPressedKey(null, theme.accentInt)
                    }
                    isSpaceDraggingCursor = false
                }
            }
            true
        }

        return keyLayout
    }

    private fun createBackspaceKey(
        weight: Float,
        theme: RgbThemeSpec,
        hGap: Int,
        rowHeight: Int
    ): View {
        val keyLayout = FrameLayout(this).apply {
            background = createIdleKeyBackground(AndroidColor.parseColor("#14151B"), 8f)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(0, rowHeight, weight).apply {
                setMargins(hGap, 0, hGap, 0)
            }
        }
        registeredKeyViews.add(keyLayout)

        keyLayout.addView(TextView(this).apply {
            text = "⌫"
            textSize = 15f
            setTextColor(AndroidColor.WHITE)
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        })

        keyLayout.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    KeyFeedbackHelper.trigger(this, v, keySoundEnabled, keyVibrationEnabled)
                    val tapAccent = triggerSequentialRgbWave(v)
                    rgbBorderOverlay?.setPressedKey(v, tapAccent)
                    handleBackspace()
                    backspaceRunnable?.let { mainHandler.removeCallbacks(it) }
                    val repeat = object : Runnable {
                        override fun run() {
                            handleBackspace()
                            triggerSequentialRgbWave(v)
                            mainHandler.postDelayed(this, 75)
                        }
                    }
                    backspaceRunnable = repeat
                    mainHandler.postDelayed(repeat, 380)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    rgbBorderOverlay?.setPressedKey(null, theme.accentInt)
                    backspaceRunnable?.let { mainHandler.removeCallbacks(it) }
                    backspaceRunnable = null
                }
            }
            true
        }
        return keyLayout
    }

    // Ultra-sleek thin idle border around dark keycaps
    private fun createIdleKeyBackground(color: Int, radiusDp: Float): GradientDrawable {
        val density = resources.displayMetrics.density
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = radiusDp * density
            setStroke(1, AndroidColor.parseColor("#20222C"))
        }
    }

    private fun createPillBackground(fillColor: Int, strokeColor: Int, radiusDp: Float, density: Float): GradientDrawable {
        return GradientDrawable().apply {
            setColor(fillColor)
            cornerRadius = radiusDp * density
            setStroke(1, strokeColor)
        }
    }

    private fun selectTypingMode(mode: TypingMode) {
        finalizeComposingWordIfNeeded()
        resetComposingBuffers()
        currentTypingMode = mode
        KeyboardPrefs.setTypingMode(this, mode)
        panelMode = PanelMode.KEYBOARD
        rebuildAllUi()
    }

    private fun cycleTypingMode() {
        val modes = TypingMode.entries
        val nextIdx = (modes.indexOf(currentTypingMode) + 1) % modes.size
        selectTypingMode(modes[nextIdx])
    }

    private fun handleCharacterPress(k: String) {
        val ic = currentInputConnection ?: return
        lastCommittedGlideWord = ""
        val isLetter = !isSymbolsMode && k.length == 1 && (k[0] in 'a'..'z' || k[0] in 'A'..'Z')

        if (!isLetter) {
            finalizeComposingWordIfNeeded()
            if (k in listOf(".", "!", "?", ",")) {
                clauseRawWords.clear()
                lastCommittedClauseEnglish = ""
            }
            ic.commitText(UnicodeFontUtil.convert(k, currentFontStyle), 1)
            currentSuggestions = emptyList()
            refreshTopSuggestionBarOnly()
            return
        }

        val c = if (isUppercase) k[0].uppercaseChar() else k[0]
        if (currentTypingMode == TypingMode.ENGLISH) {
            val styledChar = UnicodeFontUtil.convert(c.toString(), currentFontStyle)
            currentWordRaw.append(c)
            ic.commitText(styledChar, 1)
            updateLiveSuggestions()
        } else {
            currentWordRaw.append(c)
            ic.setComposingText(currentWordRaw.toString(), 1)
            updateLiveSuggestions()
        }
    }

    private fun updateLiveSuggestions() {
        currentSuggestions = HinglishTranslator.suggestionsForTyping(
            currentWordRaw = currentWordRaw.toString(),
            clauseWords = clauseRawWords,
            typingMode = currentTypingMode,
            autoSuggestionsEnabled = autoSuggestionsEnabled,
            previousCommittedWord = previousCommittedWord
        )
        refreshTopSuggestionBarOnly()
    }

    private fun commitSuggestionCandidate(candidate: String) {
        val ic = currentInputConnection ?: return

        // If user just swiped a glide word and taps an alternative suggestion, replace that swiped word cleanly!
        if (lastCommittedGlideWord.isNotEmpty() && currentWordRaw.isEmpty()) {
            ic.deleteSurroundingText(lastCommittedGlideWord.length, 0)
            val replacement = if (currentTypingMode == TypingMode.ENGLISH) {
                UnicodeFontUtil.convert(candidate, currentFontStyle) + " "
            } else {
                "$candidate "
            }
            ic.commitText(replacement, 1)
            lastCommittedGlideWord = replacement
            previousCommittedWord = candidate
            updateLiveSuggestions()
            return
        }

        when (currentTypingMode) {
            TypingMode.ENGLISH -> {
                val styledPrefix = UnicodeFontUtil.convert(currentWordRaw.toString(), currentFontStyle)
                if (styledPrefix.isNotEmpty()) {
                    ic.deleteSurroundingText(styledPrefix.length, 0)
                }
                ic.commitText(UnicodeFontUtil.convert(candidate, currentFontStyle) + " ", 1)
                previousCommittedWord = candidate
                currentWordRaw.clear()
                updateLiveSuggestions()
            }
            TypingMode.HINGLISH_TO_HINDI -> {
                ic.setComposingText(candidate, 1)
                ic.finishComposingText()
                ic.commitText(" ", 1)
                previousCommittedWord = currentWordRaw.toString()
                currentWordRaw.clear()
                updateLiveSuggestions()
            }
            TypingMode.HINGLISH_TO_ENGLISH -> {
                ic.setComposingText("", 1)
                ic.finishComposingText()
                if (lastCommittedClauseEnglish.isNotEmpty()) {
                    ic.deleteSurroundingText(lastCommittedClauseEnglish.length, 0)
                }
                val newText = "$candidate "
                ic.commitText(newText, 1)
                lastCommittedClauseEnglish = newText
                previousCommittedWord = candidate
                currentWordRaw.clear()
                updateLiveSuggestions()
            }
        }
    }

    private fun handleSpaceKey() {
        val ic = currentInputConnection ?: return
        val word = currentWordRaw.toString()
        lastCommittedGlideWord = ""

        if (word.isEmpty()) {
            ic.commitText(" ", 1)
            return
        }

        if (currentTypingMode == TypingMode.ENGLISH || !autoConvertOnSpace) {
            if (currentTypingMode != TypingMode.ENGLISH) ic.finishComposingText()
            ic.commitText(" ", 1)
            previousCommittedWord = word
            currentWordRaw.clear()
            updateLiveSuggestions()
            return
        }

        when (currentTypingMode) {
            TypingMode.HINGLISH_TO_HINDI -> {
                val hindiWord = HinglishTranslator.transliterateToHindi(word).primary
                ic.setComposingText(hindiWord, 1)
                ic.finishComposingText()
                ic.commitText(" ", 1)
                previousCommittedWord = word
                currentWordRaw.clear()
                updateLiveSuggestions()
            }
            TypingMode.HINGLISH_TO_ENGLISH -> {
                clauseRawWords.add(word)
                val fullEnglish = HinglishTranslator.translateHinglishToEnglish(clauseRawWords.joinToString(" ")).primaryTranslation
                ic.setComposingText("", 1)
                ic.finishComposingText()
                if (lastCommittedClauseEnglish.isNotEmpty()) {
                    ic.deleteSurroundingText(lastCommittedClauseEnglish.length, 0)
                }
                val committed = "$fullEnglish "
                ic.commitText(committed, 1)
                lastCommittedClauseEnglish = committed
                previousCommittedWord = word
                currentWordRaw.clear()
                updateLiveSuggestions()
            }
            TypingMode.ENGLISH -> Unit
        }
    }

    private fun handlePunctuation(punct: String) {
        val ic = currentInputConnection ?: return
        val word = currentWordRaw.toString()
        if (word.isNotEmpty() && autoConvertOnSpace && currentTypingMode != TypingMode.ENGLISH) {
            when (currentTypingMode) {
                TypingMode.HINGLISH_TO_HINDI -> {
                    val hindiWord = HinglishTranslator.transliterateToHindi(word).primary
                    ic.setComposingText(hindiWord, 1)
                    ic.finishComposingText()
                }
                TypingMode.HINGLISH_TO_ENGLISH -> {
                    clauseRawWords.add(word)
                    val fullEnglish = HinglishTranslator.translateHinglishToEnglish(clauseRawWords.joinToString(" ")).primaryTranslation
                    ic.setComposingText("", 1)
                    ic.finishComposingText()
                    if (lastCommittedClauseEnglish.isNotEmpty()) {
                        ic.deleteSurroundingText(lastCommittedClauseEnglish.length, 0)
                    }
                    ic.commitText(fullEnglish, 1)
                }
                TypingMode.ENGLISH -> Unit
            }
        } else if (currentTypingMode != TypingMode.ENGLISH) {
            ic.finishComposingText()
        }
        ic.commitText(punct, 1)
        resetComposingBuffers()
        refreshTopSuggestionBarOnly()
    }

    private fun finalizeComposingWordIfNeeded() {
        val ic = currentInputConnection ?: return
        if (currentWordRaw.isNotEmpty()) {
            if (currentTypingMode != TypingMode.ENGLISH) {
                ic.finishComposingText()
            }
            currentWordRaw.clear()
            currentSuggestions = emptyList()
        }
    }

    private fun handleBackspace() {
        val ic = currentInputConnection ?: return
        try {
            lastCommittedGlideWord = ""
            if (currentWordRaw.isNotEmpty()) {
                if (currentTypingMode == TypingMode.ENGLISH) {
                    val removedCharLen = UnicodeFontUtil.convert(currentWordRaw.last().toString(), currentFontStyle).length
                    currentWordRaw.deleteCharAt(currentWordRaw.length - 1)
                    ic.deleteSurroundingText(removedCharLen, 0)
                    updateLiveSuggestions()
                    return
                }
                currentWordRaw.deleteCharAt(currentWordRaw.length - 1)
                if (currentWordRaw.isEmpty()) {
                    ic.setComposingText("", 1)
                    ic.finishComposingText()
                    currentSuggestions = emptyList()
                    refreshTopSuggestionBarOnly()
                } else {
                    ic.setComposingText(currentWordRaw.toString(), 1)
                    updateLiveSuggestions()
                }
                return
            }

            clauseRawWords.clear()
            lastCommittedClauseEnglish = ""
            val selectedText = ic.getSelectedText(0)
            if (!selectedText.isNullOrEmpty()) {
                ic.commitText("", 1)
            } else {
                ic.deleteSurroundingText(1, 0)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun handleEnter() {
        val ic = currentInputConnection ?: return
        try {
            if (currentWordRaw.isNotEmpty() && autoConvertOnSpace && currentTypingMode != TypingMode.ENGLISH) {
                handlePunctuation("")
            } else {
                finalizeComposingWordIfNeeded()
                resetComposingBuffers()
                refreshTopSuggestionBarOnly()
            }

            val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
            when (action) {
                EditorInfo.IME_ACTION_SEARCH -> ic.performEditorAction(EditorInfo.IME_ACTION_SEARCH)
                EditorInfo.IME_ACTION_SEND -> ic.performEditorAction(EditorInfo.IME_ACTION_SEND)
                EditorInfo.IME_ACTION_NEXT -> ic.performEditorAction(EditorInfo.IME_ACTION_NEXT)
                EditorInfo.IME_ACTION_DONE -> ic.performEditorAction(EditorInfo.IME_ACTION_DONE)
                else -> ic.commitText("\n", 1)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun toggleVoiceTyping() {
        if (isListeningVoice) {
            stopVoiceRecognition()
            return
        }

        val hasMicPerm = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!hasMicPerm) {
            voiceStatusText = "Enable Mic Permission in App Settings"
            refreshTopSuggestionBarOnly()
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra("request_mic_permission", true)
            }
            startActivity(intent)
            return
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            voiceStatusText = "Voice recognition unavailable on device"
            refreshTopSuggestionBarOnly()
            return
        }

        try {
            destroySpeechRecognizer()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListeningVoice = true
                    voiceStatusText = null
                    updateMicScreenAwake(true)
                    refreshTopSuggestionBarOnly()
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    isListeningVoice = false
                    updateMicScreenAwake(false)
                    refreshTopSuggestionBarOnly()
                }
                override fun onError(error: Int) {
                    isListeningVoice = false
                    updateMicScreenAwake(false)
                    voiceStatusText = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "Tap Mic again"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected"
                        else -> "Mic error ($error), tap again"
                    }
                    refreshTopSuggestionBarOnly()
                }
                override fun onResults(results: Bundle?) {
                    isListeningVoice = false
                    updateMicScreenAwake(false)
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()
                    if (!spoken.isNullOrEmpty()) commitSpokenText(spoken)
                    refreshTopSuggestionBarOnly()
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (currentTypingMode == TypingMode.HINGLISH_TO_HINDI) "hi-IN" else voiceLanguage)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            isListeningVoice = true
            voiceStatusText = null
            updateMicScreenAwake(true)
            refreshTopSuggestionBarOnly()
            recognizer.startListening(intent)
        } catch (e: Exception) {
            isListeningVoice = false
            updateMicScreenAwake(false)
            voiceStatusText = "Mic unavailable"
            refreshTopSuggestionBarOnly()
        }
    }

    private fun stopVoiceRecognition() {
        try {
            isListeningVoice = false
            updateMicScreenAwake(false)
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
        refreshTopSuggestionBarOnly()
    }

    private fun destroySpeechRecognizer() {
        try { speechRecognizer?.destroy() } catch (_: Exception) {}
        speechRecognizer = null
    }

    private fun commitSpokenText(spoken: String) {
        val ic = currentInputConnection ?: return
        finalizeComposingWordIfNeeded()
        val finalOutput = when (currentTypingMode) {
            TypingMode.ENGLISH -> UnicodeFontUtil.convert(spoken, currentFontStyle)
            TypingMode.HINGLISH_TO_HINDI -> spoken
            TypingMode.HINGLISH_TO_ENGLISH -> HinglishTranslator.translateHinglishToEnglish(spoken).primaryTranslation
        }
        ic.commitText("$finalOutput ", 1)
    }
}
