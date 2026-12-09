package com.example

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.Color as AndroidColor
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.SuggestionSpan
import android.view.ContextThemeWrapper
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
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import kotlin.math.abs
import kotlin.math.hypot

class RGBKeyboardService : InputMethodService() {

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
    private var numberRowEnabled = true
    private var keyboardSize = KeyboardSize.STANDARD
    private var oneHandedMode = OneHandedMode.OFF
    private var rgbEnabled = true
    private var appearance = KeyboardAppearance.DARK
    private var spellCheckWaveEnabled = true

    private var isUppercase = false
    private var isSymbolsMode = false
    private var symbolPage = 0 // 0, 1, 2
    private var panelMode = ImePanelMode.KEYBOARD
    private var settingsCategory = SettingsCategory.GENERAL
    private var fontsSubTab = 0
    private var selectedEmojiCat = 1
    private var selectedSymbolCat = 0

    private var tapColorCounter = 0
    private var lastWaveTapTimeMs = 0L

    // Live composing & suggestion state + cursor synchronization
    private val currentWordRaw = StringBuilder()
    private val clauseRawWords = mutableListOf<String>()
    private var lastCommittedClauseEnglish = ""
    private var lastCommittedGlideWord = ""
    private var previousCommittedWord = ""
    private var currentSuggestions: List<String> = emptyList()
    private var trackedCursorStart = 0
    private var trackedCursorEnd = 0
    private var lastSelfEditUptimeMs = 0L

    // Glide swipe state (with corner/dwell samples)
    private var glideTrackingStarted = false
    private var glideActive = false
    private var glideDownX = 0f
    private var glideDownY = 0f
    private var glideStartLetter = '\u0000'
    private val glideSamples = mutableListOf<GlidePointSample>()
    private var glideLastAccent = AndroidColor.parseColor("#FF0018")

    // Voice typing
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListeningVoice = false
    private var transientTopStatus: String? = null

    private var rootLayout: FixedHeightFrameLayout? = null
    private var contentLayout: LinearLayout? = null
    private var topBarContainer: LinearLayout? = null
    private var keysContainer: LinearLayout? = null
    private var rgbBorderOverlay: RgbBorderOverlayView? = null
    private var popupTextView: TextView? = null

    private val registeredKeyViews = mutableListOf<View>()
    private val registeredLetterKeys = mutableListOf<Pair<String, View>>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var backspaceRunnable: Runnable? = null

    private var clipboardManager: ClipboardManager? = null
    private val clipEntries = mutableListOf<ClipEntry>()
    private var clipboardSelectionMode = false
    private val selectedClipIds = mutableSetOf<String>()
    private val clipRetryToken = Any()
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        scheduleClipboardSyncRetries()
    }
    private val mediaObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            onChange(selfChange, null)
        }

        override fun onChange(selfChange: Boolean, uri: Uri?) {
            super.onChange(selfChange, uri)
            mainHandler.post { scheduleClipboardSyncRetries() }
        }
    }

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        syncPrefsFromStorage()
        mainHandler.post {
            if (key == KeyboardPrefs.KEY_RECENT_SCREENSHOT_URI ||
                key == KeyboardPrefs.KEY_RECENT_SCREENSHOT_TIME ||
                key == KeyboardPrefs.KEY_RECENT_SCREENSHOT_LABEL ||
                key == KeyboardPrefs.KEY_SCREENSHOT_TREE_URIS ||
                key == "clip_entries_v2"
            ) {
                loadClipboardHistory()
                if (panelMode == ImePanelMode.KEYBOARD) {
                    refreshTopSuggestionBarOnly()
                } else if (panelMode == ImePanelMode.CLIPBOARD) {
                    rebuildAllUi()
                }
            } else {
                rebuildAllUi()
            }
        }
    }

    private fun activeTheme(): RgbThemeSpec =
        KeyboardThemes.all.getOrElse(currentThemeIndex) { KeyboardThemes.all[0] }

    private var cachedSpellSpanCtx: Context? = null

    private fun computeTargetHeightPx(): Int {
        val density = resources.displayMetrics.density
        val rowH = keyboardSize.keyRowHeightDp
        val numH = if (isSymbolsMode) rowH else Math.round(rowH * 0.90f)
        val dpHeight = if (numberRowEnabled || isSymbolsMode) {
            62 + numH + 4 * rowH
        } else {
            58 + 4 * rowH
        }
        return (dpHeight * density).toInt()
    }

    override fun onCreate() {
        setTheme(android.R.style.Theme_DeviceDefault_InputMethod)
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
        try {
            contentResolver.registerContentObserver(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                true,
                mediaObserver
            )
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        try {
            updateMicScreenAwake(false)
            mainHandler.removeCallbacksAndMessages(null)
            KeyboardPrefs.prefs(this).unregisterOnSharedPreferenceChangeListener(prefsListener)
            clipboardManager?.removePrimaryClipChangedListener(clipListener)
            try {
                contentResolver.unregisterContentObserver(mediaObserver)
            } catch (_: Exception) {
            }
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
        numberRowEnabled = KeyboardPrefs.isNumberRowEnabled(this)
        keyboardSize = KeyboardPrefs.getKeyboardSize(this)
        oneHandedMode = KeyboardPrefs.getOneHandedMode(this)
        rgbEnabled = KeyboardPrefs.isRgbEnabled(this)
        appearance = KeyboardPrefs.getAppearance(this)
        spellCheckWaveEnabled = KeyboardPrefs.isSpellCheckWaveEnabled(this)
    }

    private fun isWhiteMode(): Boolean = appearance == KeyboardAppearance.WHITE
    private fun palRootBg(): Int = if (isWhiteMode()) AndroidColor.parseColor("#ECEEF2") else AndroidColor.parseColor("#0B0B0F")
    private fun palKeyBg(): Int = if (isWhiteMode()) AndroidColor.WHITE else AndroidColor.parseColor("#1A1B22")
    private fun palSpecialBg(): Int = if (isWhiteMode()) AndroidColor.parseColor("#D6DAE4") else AndroidColor.parseColor("#14151B")
    private fun palKeyBorder(): Int = if (isWhiteMode()) AndroidColor.parseColor("#C8CEDB") else AndroidColor.parseColor("#20222C")
    private fun palTextPrimary(): Int = if (isWhiteMode()) AndroidColor.parseColor("#14161F") else AndroidColor.WHITE
    private fun palTextSecondary(): Int = if (isWhiteMode()) AndroidColor.parseColor("#5D6375") else AndroidColor.parseColor("#8A8D9A")
    private fun palToolbarTint(): Int = if (isWhiteMode()) AndroidColor.parseColor("#2D3242") else AndroidColor.parseColor("#DADCE8")
    private fun palToolbarBtnBg(): Int = if (isWhiteMode()) AndroidColor.parseColor("#DCE0EA") else AndroidColor.parseColor("#161820")

    private fun resolveSpellSpanContext(): Context {
        cachedSpellSpanCtx?.let { return it }
        val candidates = listOf(
            android.R.style.Theme_DeviceDefault_Light,
            android.R.style.Theme_DeviceDefault,
            android.R.style.Theme_Material_Light,
            android.R.style.Theme_Material
        )
        val baseCtx = applicationContext ?: this
        for (styleRes in candidates) {
            val wrapped = ContextThemeWrapper(baseCtx, styleRes)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val probe = SuggestionSpan(wrapped, arrayOf("spell"), SuggestionSpan.FLAG_MISSPELLED)
                val c = probe.underlineColor
                val r = AndroidColor.red(c)
                val g = AndroidColor.green(c)
                val b = AndroidColor.blue(c)
                val a = AndroidColor.alpha(c)
                if (a > 0 && r >= 150 && r > g + 40 && r > b + 40) {
                    cachedSpellSpanCtx = wrapped
                    return wrapped
                }
            } else {
                cachedSpellSpanCtx = wrapped
                return wrapped
            }
        }
        val fallback = ContextThemeWrapper(baseCtx, android.R.style.Theme_DeviceDefault_Light)
        cachedSpellSpanCtx = fallback
        return fallback
    }

    private fun withSpellWave(text: String): CharSequence {
        if (!spellCheckWaveEnabled || text.isBlank()) return text
        if (currentTypingMode == TypingMode.HINGLISH_TO_HINDI) return text
        return try {
            val spanCtx = resolveSpellSpanContext()
            val learned = KeyboardPrefs.getLearnedWordsRanked(this)
            val ss = SpannableString(text)
            val matches = Regex("\\S+").findAll(text)
            var attached = false
            for (m in matches) {
                val token = m.value
                if (HinglishTranslator.isKnownValidWord(token, learned)) continue
                val corrections = HinglishTranslator.spellCorrectionsForWord(token, 5, learned)
                val suggestionsArray = if (corrections.isNotEmpty()) {
                    corrections.toTypedArray()
                } else {
                    emptyArray()
                }
                ss.setSpan(
                    SuggestionSpan(spanCtx, suggestionsArray, SuggestionSpan.FLAG_MISSPELLED),
                    m.range.first,
                    m.range.last + 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                attached = true
            }
            if (attached) ss else text
        } catch (_: Exception) {
            text
        }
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
        clipEntries.clear()
        clipEntries.addAll(ScreenshotClipboardHelper.loadClipEntries(this))
        selectedClipIds.retainAll(clipEntries.map { it.id }.toSet())
        if (clipEntries.isEmpty()) clipboardSelectionMode = false
    }

    private fun readPrimaryClipIntoHistory() {
        try {
            val prevSc = KeyboardPrefs.getRecentScreenshotUri(this)
            val prevIds = clipEntries.map { it.id }
            val updated = ScreenshotClipboardHelper.syncAllScreenshotSources(this)
            clipEntries.clear()
            clipEntries.addAll(updated)
            selectedClipIds.retainAll(clipEntries.map { it.id }.toSet())
            if (clipEntries.isEmpty()) clipboardSelectionMode = false

            val newSc = KeyboardPrefs.getRecentScreenshotUri(this)
            val newIds = updated.map { it.id }
            if (panelMode == ImePanelMode.CLIPBOARD && prevIds != newIds) {
                mainHandler.post { rebuildAllUi() }
            } else if (newSc != prevSc && panelMode == ImePanelMode.KEYBOARD) {
                mainHandler.post { refreshTopSuggestionBarOnly() }
            }
        } catch (_: Exception) {
        }
    }

    private fun scheduleClipboardSyncRetries() {
        mainHandler.removeCallbacksAndMessages(clipRetryToken)
        readPrimaryClipIntoHistory()
        val delays = longArrayOf(250L, 700L, 1400L, 2200L, 3200L, 4500L)
        for (d in delays) {
            mainHandler.postAtTime({ readPrimaryClipIntoHistory() }, clipRetryToken, SystemClock.uptimeMillis() + d)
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
                val updated = ScreenshotClipboardHelper.addTextClip(this, textToCopy)
                clipEntries.clear()
                clipEntries.addAll(updated)
                showTopToast("Copied!")
            } else {
                showTopToast("Nothing to copy")
            }
        } catch (_: Exception) {
        }
    }

    private fun showTopToast(msg: String) {
        transientTopStatus = msg
        refreshTopSuggestionBarOnly()
        mainHandler.postDelayed({
            if (transientTopStatus == msg) {
                transientTopStatus = null
                refreshTopSuggestionBarOnly()
            }
        }, 1200)
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCreateCandidatesView(): View? = null

    override fun onConfigureWindow(win: Window, isFullscreen: Boolean, isKeyboardVisible: Boolean) {
        super.onConfigureWindow(win, isFullscreen, isKeyboardVisible)
        if (!isFullscreen) {
            win.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
            win.decorView.setPadding(0, 0, 0, 0)
            win.decorView.background = null
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            win.setGravity(Gravity.BOTTOM)
        }
    }

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        if (isFullscreenMode) return
        val root = rootLayout ?: return
        val decor = window?.window?.decorView ?: return
        val rootLoc = IntArray(2)
        val decorLoc = IntArray(2)
        root.getLocationInWindow(rootLoc)
        decor.getLocationInWindow(decorLoc)
        val topY = (rootLoc[1] - decorLoc[1]).coerceAtLeast(0)
        outInsets.contentTopInsets = topY
        outInsets.visibleTopInsets = topY
        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_CONTENT
    }

    override fun onCreateInputView(): View {
        try {
            syncPrefsFromStorage()
            val density = resources.displayMetrics.density
            val heightPx = computeTargetHeightPx()
            val hPad = (2 * density).toInt()
            val vPad = (2 * density).toInt()

            val root = FixedHeightFrameLayout(this, heightPx).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx)
                setBackgroundColor(palRootBg())
                windowFocusChangedHandler = { hasFocus ->
                    if (hasFocus) {
                        scheduleClipboardSyncRetries()
                    }
                }
            }
            rootLayout = root

            val swipeSlopPx = 44f * density
            root.glideInterceptHandler = { ev -> handleGlideIntercept(ev, swipeSlopPx) }
            root.glideTouchHandler = { ev -> handleGlideTouch(ev) }

            val content = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    heightPx,
                    Gravity.TOP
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
                updateLightingConfig(
                    borderGlowMode,
                    rgbEnabled && reflectWaveEnabled
                )
            }
            rgbBorderOverlay = overlay
            root.addView(overlay)

            val popup = TextView(this).apply {
                textSize = 23f
                setTextColor(palTextPrimary())
                gravity = Gravity.CENTER
                visibility = View.GONE
                elevation = 24f * density
            }
            popupTextView = popup
            root.addView(
                popup,
                FrameLayout.LayoutParams((44 * density).toInt(), (50 * density).toInt())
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
        if (!glideTypingEnabled || panelMode != ImePanelMode.KEYBOARD || isSymbolsMode) {
            return false
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                glideTrackingStarted = false
                glideActive = false
                glideStartLetter = '\u0000'
                glideSamples.clear()
                val hit = findLetterAtRootCoords(ev.x, ev.y)
                if (hit != null) {
                    glideTrackingStarted = true
                    glideDownX = ev.x
                    glideDownY = ev.y
                    glideStartLetter = hit.first[0].lowercaseChar()
                    glideSamples.add(GlidePointSample(glideStartLetter, ev.x, ev.y, SystemClock.uptimeMillis()))
                }
                return false
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                // Multi-finger rapid thumb typing must immediately yield back to individual key taps
                glideTrackingStarted = false
                glideActive = false
                glideSamples.clear()
                rgbBorderOverlay?.clearGlideTrail()
                return false
            }
            MotionEvent.ACTION_MOVE -> {
                if (!glideTrackingStarted || ev.pointerCount > 1) return false
                if (glideActive) return true
                val dist = hypot(ev.x - glideDownX, ev.y - glideDownY)
                if (dist > swipeSlopPx) {
                    val currentHit = findLetterAtRootCoords(ev.x, ev.y)
                    if (currentHit != null && currentHit.first[0].lowercaseChar() != glideStartLetter) {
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
                    val ch = hit.first[0].lowercaseChar()
                    val prevCh = glideSamples.lastOrNull()?.letter
                    glideSamples.add(GlidePointSample(ch, ev.x, ev.y, SystemClock.uptimeMillis()))
                    if (prevCh != ch) {
                        glideLastAccent = triggerSequentialRgbWave(hit.second)
                        val (rawPath, pivotPath) = KeyboardDataBank.extractGlidePivots(glideSamples)
                        val candidates = HinglishTranslator.decodeGlidePath(rawPath, currentTypingMode, pivotPath)
                        if (candidates.isNotEmpty()) {
                            currentSuggestions = candidates
                            refreshTopSuggestionBarOnly()
                        }
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                findLetterAtRootCoords(ev.x, ev.y)?.let { endHit ->
                    glideSamples.add(GlidePointSample(endHit.first[0].lowercaseChar(), ev.x, ev.y, SystemClock.uptimeMillis()))
                }
                val (rawPath, pivotPath) = KeyboardDataBank.extractGlidePivots(glideSamples)
                glideActive = false
                glideTrackingStarted = false
                glideSamples.clear()
                rgbBorderOverlay?.clearGlideTrail()
                commitGlideResult(rawPath, pivotPath)
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                glideActive = false
                glideTrackingStarted = false
                glideSamples.clear()
                rgbBorderOverlay?.clearGlideTrail()
                return true
            }
        }
        return true
    }

    private fun commitGlideResult(rawPath: String, pivotPath: String) {
        val ic = currentInputConnection ?: return
        val candidates = HinglishTranslator.decodeGlidePath(rawPath, currentTypingMode, pivotPath)
        val best = candidates.firstOrNull() ?: return
        finalizeComposingWordIfNeeded()

        val formatted = if (currentTypingMode == TypingMode.ENGLISH) {
            UnicodeFontUtil.convert(best, currentFontStyle)
        } else {
            best
        }
        val textToInsert = "$formatted "
        ic.commitText(withSpellWave(textToInsert), 1)
        KeyboardPrefs.recordLearnedWord(this, formatted, previousCommittedWord)
        lastCommittedGlideWord = textToInsert
        previousCommittedWord = best
        currentSuggestions = candidates
        refreshTopSuggestionBarOnly()
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        trackedCursorStart = attribute?.initialSelStart?.coerceAtLeast(0) ?: 0
        trackedCursorEnd = attribute?.initialSelEnd?.coerceAtLeast(0) ?: trackedCursorStart
        resetComposingBuffers()
        scheduleClipboardSyncRetries()
        if (isInputViewShown) {
            mainHandler.post { rebuildAllUi() }
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        try {
            super.onStartInputView(info, restarting)
            setCandidatesViewShown(false)
            syncPrefsFromStorage()
            trackedCursorStart = info?.initialSelStart?.coerceAtLeast(0) ?: 0
            trackedCursorEnd = info?.initialSelEnd?.coerceAtLeast(0) ?: trackedCursorStart
            transientTopStatus = null
            isListeningVoice = false
            resetComposingBuffers()
            scheduleClipboardSyncRetries()
            rebuildAllUi()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        val prevTrackedStart = trackedCursorStart
        val prevTrackedEnd = trackedCursorEnd
        trackedCursorStart = newSelStart
        trackedCursorEnd = newSelEnd

        val now = SystemClock.uptimeMillis()
        val isRecentSelfEdit = (now - lastSelfEditUptimeMs) < 320L
        val jumpedOutsideCandidates = candidatesStart >= 0 &&
            (newSelStart < candidatesStart || newSelStart > candidatesEnd)
        val selectionSpanChanged = newSelStart != newSelEnd
        val externalCursorMove = !isRecentSelfEdit && (newSelStart != prevTrackedStart || newSelEnd != prevTrackedEnd)

        if (selectionSpanChanged || jumpedOutsideCandidates || externalCursorMove) {
            val ic = currentInputConnection
            if (candidatesStart >= 0 || candidatesEnd >= 0) {
                ic?.finishComposingText()
            }
            val hadActiveState = currentWordRaw.isNotEmpty() ||
                clauseRawWords.isNotEmpty() ||
                lastCommittedClauseEnglish.isNotEmpty() ||
                lastCommittedGlideWord.isNotEmpty()
            currentWordRaw.clear()
            clauseRawWords.clear()
            lastCommittedClauseEnglish = ""
            lastCommittedGlideWord = ""
            val before = ic?.getTextBeforeCursor(40, 0)?.toString().orEmpty()
            previousCommittedWord = before.trimEnd().substringAfterLast(' ', "")
            if (hadActiveState || previousCommittedWord.isNotEmpty()) {
                updateLiveSuggestions()
            } else if (currentSuggestions.isNotEmpty()) {
                currentSuggestions = emptyList()
                refreshTopSuggestionBarOnly()
            }
        }
    }

    override fun onWindowShown() {
        super.onWindowShown()
        scheduleClipboardSyncRetries()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        stopVoiceRecognition()
        transientTopStatus = null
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
        val popupW = (44 * density).toInt()
        val popupH = (50 * density).toInt()

        popup.text = text
        popup.setTextColor(palTextPrimary())
        val popupBgColor = if (isWhiteMode()) AndroidColor.WHITE else AndroidColor.parseColor("#282A36")
        val popupStrokeColor = if (rgbEnabled) KeyboardThemes.nextTapAccentInt(currentThemeIndex, tapColorCounter) else palKeyBorder()
        popup.background = GradientDrawable().apply {
            setColor(popupBgColor)
            cornerRadius = 9f * density
            setStroke((1f * density).toInt().coerceAtLeast(1), popupStrokeColor)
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
        val accentInt = KeyboardThemes.nextTapAccentInt(currentThemeIndex, colorIndex)
        if (!rgbEnabled || !reflectWaveEnabled) return if (rgbEnabled) accentInt else activeTheme().accentInt
        val waveColors = KeyboardThemes.nextTapWaveColorsInt(currentThemeIndex, colorIndex, isRapidMultiTap)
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

    private fun buildPanelCallbacks(): ImePanelCallbacks = ImePanelCallbacks(
        activeTheme = { activeTheme() },
        getTypingMode = { currentTypingMode },
        getFontStyle = { currentFontStyle },
        getKeyboardSize = { keyboardSize },
        getOneHandedMode = { oneHandedMode },
        getRgbEnabled = { rgbEnabled },
        onToggleRgbEnabled = {
            rgbEnabled = !rgbEnabled
            KeyboardPrefs.setRgbEnabled(this, rgbEnabled)
            if (rgbEnabled && !reflectWaveEnabled) {
                reflectWaveEnabled = true
                KeyboardPrefs.setReflectWaveEnabled(this, true)
            }
            rebuildAllUi()
        },
        getAppearance = { appearance },
        onToggleAppearance = {
            appearance = if (appearance == KeyboardAppearance.DARK) KeyboardAppearance.WHITE else KeyboardAppearance.DARK
            KeyboardPrefs.setAppearance(this, appearance)
            rebuildAllUi()
        },
        getClipEntries = { clipEntries },
        isClipboardSelectionMode = { clipboardSelectionMode },
        getSelectedClipIds = { selectedClipIds },
        onToggleClipboardSelectionMode = {
            clipboardSelectionMode = !clipboardSelectionMode
            if (!clipboardSelectionMode) selectedClipIds.clear()
            rebuildAllUi()
        },
        onToggleClipSelection = { id ->
            if (!selectedClipIds.remove(id)) {
                selectedClipIds.add(id)
            }
            rebuildAllUi()
        },
        onSelectAllClips = {
            if (selectedClipIds.size == clipEntries.size && clipEntries.isNotEmpty()) {
                selectedClipIds.clear()
            } else {
                selectedClipIds.clear()
                selectedClipIds.addAll(clipEntries.map { it.id })
            }
            rebuildAllUi()
        },
        onTogglePinClip = { id ->
            val updated = ScreenshotClipboardHelper.togglePinEntry(this, id)
            clipEntries.clear()
            clipEntries.addAll(updated)
            rebuildAllUi()
        },
        onPinSelectedClips = {
            if (selectedClipIds.isNotEmpty()) {
                val allSelectedPinned = clipEntries.filter { it.id in selectedClipIds }.all { it.pinned }
                val updated = ScreenshotClipboardHelper.pinEntries(this, selectedClipIds, !allSelectedPinned)
                clipEntries.clear()
                clipEntries.addAll(updated)
                clipboardSelectionMode = false
                selectedClipIds.clear()
                rebuildAllUi()
            }
        },
        onDeleteClipEntry = { id ->
            val updated = ScreenshotClipboardHelper.removeClipEntry(this, id)
            clipEntries.clear()
            clipEntries.addAll(updated)
            selectedClipIds.remove(id)
            if (clipEntries.isEmpty()) clipboardSelectionMode = false
            rebuildAllUi()
        },
        onDeleteSelectedClips = {
            if (selectedClipIds.isNotEmpty()) {
                val updated = ScreenshotClipboardHelper.removeClipEntries(this, selectedClipIds)
                clipEntries.clear()
                clipEntries.addAll(updated)
                selectedClipIds.clear()
                clipboardSelectionMode = false
                rebuildAllUi()
            }
        },
        onClearUnpinnedClips = {
            val updated = ScreenshotClipboardHelper.clearAllClips(this, includePinned = false)
            clipEntries.clear()
            clipEntries.addAll(updated)
            selectedClipIds.retainAll(updated.map { it.id }.toSet())
            if (clipEntries.isEmpty()) clipboardSelectionMode = false
            rebuildAllUi()
        },
        getRecentScreenshotUri = { KeyboardPrefs.getRecentScreenshotUri(this) },
        hasAutoScreenshotAccess = { KeyboardPrefs.hasScreenshotTreeUri(this) },
        onRequestAutoScreenshotAccess = {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra("request_screenshot_tree", true)
            }
            startActivity(intent)
        },
        getRecentEmojis = { KeyboardPrefs.getRecentEmojis(this) },
        getSettingsCategory = { settingsCategory },
        setSettingsCategory = { settingsCategory = it },
        getFontsSubTab = { fontsSubTab },
        setFontsSubTab = { fontsSubTab = it },
        getSelectedEmojiCat = { selectedEmojiCat },
        setSelectedEmojiCat = { selectedEmojiCat = it },
        getSelectedSymbolCat = { selectedSymbolCat },
        setSelectedSymbolCat = { selectedSymbolCat = it },
        onOpenPanel = { next ->
            if (next != ImePanelMode.CLIPBOARD) {
                clipboardSelectionMode = false
                selectedClipIds.clear()
            }
            panelMode = next
            rebuildAllUi()
        },
        onSelectTypingMode = { mode -> selectTypingMode(mode) },
        onSelectFontStyle = { style ->
            currentFontStyle = style
            KeyboardPrefs.setFontStyle(this, style)
            if (style != FontStyle.NORMAL && currentTypingMode != TypingMode.ENGLISH) {
                currentTypingMode = TypingMode.ENGLISH
                KeyboardPrefs.setTypingMode(this, TypingMode.ENGLISH)
            }
            panelMode = ImePanelMode.KEYBOARD
            rebuildAllUi()
        },
        onInsertText = { txt ->
            finalizeComposingWordIfNeeded()
            currentInputConnection?.commitText(withSpellWave(txt), 1)
        },
        onInsertEmoji = { em ->
            KeyboardPrefs.recordRecentEmoji(this, em)
            finalizeComposingWordIfNeeded()
            currentInputConnection?.commitText(em, 1)
        },
        onCopyCurrent = {
            copyCurrentTextToClipboard()
            rebuildAllUi()
        },
        onUploadScreenshot = { uri ->
            val result = ScreenshotClipboardHelper.commitScreenshotToApp(this, currentInputConnection, currentInputEditorInfo, uri)
            KeyboardPrefs.clearRecentScreenshot(this)
            clipboardSelectionMode = false
            selectedClipIds.clear()
            panelMode = ImePanelMode.KEYBOARD
            rebuildAllUi()
            showTopToast(result)
        },
        onDismissScreenshot = {
            KeyboardPrefs.clearRecentScreenshot(this)
            rebuildAllUi()
        },
        onSendDpad = { keyCode -> sendCursorDpadEvent(keyCode) },
        onSelectAll = {
            currentInputConnection?.performContextMenuAction(android.R.id.selectAll)
        },
        onBackspace = { handleBackspace() },
        onCycleKeyboardSize = {
            val all = KeyboardSize.entries
            keyboardSize = all[(all.indexOf(keyboardSize) + 1) % all.size]
            KeyboardPrefs.setKeyboardSize(this, keyboardSize)
            rebuildAllUi()
        },
        onCycleOneHanded = {
            val all = OneHandedMode.entries
            oneHandedMode = all[(all.indexOf(oneHandedMode) + 1) % all.size]
            KeyboardPrefs.setOneHandedMode(this, oneHandedMode)
            rebuildAllUi()
        },
        onRefreshUi = { rebuildAllUi() },
        onTriggerWave = { v -> triggerSequentialRgbWave(v) },
        onOpenFullApp = {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }
    )

    private fun rebuildAllUi() {
        val content = contentLayout ?: return
        val root = rootLayout
        val density = resources.displayMetrics.density
        val targetHeightPx = computeTargetHeightPx()

        if (root != null) {
            root.setBackgroundColor(palRootBg())
            if (root.targetHeightPx != targetHeightPx) {
                root.targetHeightPx = targetHeightPx
                root.layoutParams = root.layoutParams?.apply { height = targetHeightPx }
                root.requestLayout()
                (root.parent as? View)?.requestLayout()
                window?.window?.decorView?.requestLayout()
            }
        }

        val screenW = resources.displayMetrics.widthPixels
        val contentW = when (oneHandedMode) {
            OneHandedMode.OFF -> FrameLayout.LayoutParams.MATCH_PARENT
            OneHandedMode.LEFT, OneHandedMode.RIGHT -> (screenW * 0.85f).toInt()
        }
        val contentGrav = when (oneHandedMode) {
            OneHandedMode.OFF -> Gravity.TOP
            OneHandedMode.LEFT -> Gravity.TOP or Gravity.START
            OneHandedMode.RIGHT -> Gravity.TOP or Gravity.END
        }
        content.layoutParams = FrameLayout.LayoutParams(contentW, targetHeightPx, contentGrav)

        content.removeAllViews()
        registeredKeyViews.clear()
        registeredLetterKeys.clear()
        rgbBorderOverlay?.updateLightingConfig(
            borderGlowMode,
            rgbEnabled && reflectWaveEnabled
        )

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (36 * density).toInt()).apply {
                bottomMargin = (2 * density).toInt()
            }
            gravity = Gravity.CENTER_VERTICAL
        }
        topBarContainer = topBar
        content.addView(topBar)

        if (panelMode == ImePanelMode.KEYBOARD) {
            buildMainTopSuggestionBar(topBar, density)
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

        val cb = buildPanelCallbacks()
        when (panelMode) {
            ImePanelMode.KEYBOARD -> buildQwertyRows(container, density)
            ImePanelMode.MORE_TOOLS -> ImePanelBuilders.buildMoreToolsPanel(this, container, density, cb)
            ImePanelMode.MODES -> ImePanelBuilders.buildModesPanel(this, container, density, cb)
            ImePanelMode.FONTS -> ImePanelBuilders.buildFontsPanel(this, container, density, cb)
            ImePanelMode.ALL_SYMBOLS -> ImePanelBuilders.buildAllSymbolsPanel(this, container, density, cb)
            ImePanelMode.EMOJI -> ImePanelBuilders.buildEmojiPanel(this, container, density, cb)
            ImePanelMode.CLIPBOARD -> ImePanelBuilders.buildClipboardPanel(this, container, density, cb)
            ImePanelMode.TEXT_EDIT -> ImePanelBuilders.buildTextEditPanel(this, container, density, cb)
            ImePanelMode.NUMPAD -> buildNumpadPanel(container, density)
            ImePanelMode.SETTINGS -> ImePanelBuilders.buildCategorizedSettingsPanel(this, container, density, cb) { key ->
                when (key) {
                    "sound" -> { keySoundEnabled = !keySoundEnabled; KeyboardPrefs.setKeySoundEnabled(this, keySoundEnabled) }
                    "vibration" -> { keyVibrationEnabled = !keyVibrationEnabled; KeyboardPrefs.setKeyVibrationEnabled(this, keyVibrationEnabled) }
                    "voice_lang" -> {
                        voiceLanguage = if (voiceLanguage == "hi-IN") "en-IN" else "hi-IN"
                        KeyboardPrefs.setVoiceLanguage(this, voiceLanguage)
                    }
                    "glide" -> { glideTypingEnabled = !glideTypingEnabled; KeyboardPrefs.setGlideTypingEnabled(this, glideTypingEnabled) }
                    "suggestions" -> { autoSuggestionsEnabled = !autoSuggestionsEnabled; KeyboardPrefs.setAutoSuggestionsEnabled(this, autoSuggestionsEnabled) }
                    "autoconvert" -> { autoConvertOnSpace = !autoConvertOnSpace; KeyboardPrefs.setAutoConvert(this, autoConvertOnSpace) }
                    "popup" -> { keyPopupEnabled = !keyPopupEnabled; KeyboardPrefs.setPopupEnabled(this, keyPopupEnabled) }
                    "reflect" -> {
                        val next = !(rgbEnabled && reflectWaveEnabled)
                        reflectWaveEnabled = next
                        KeyboardPrefs.setReflectWaveEnabled(this, next)
                        if (next && !rgbEnabled) {
                            rgbEnabled = true
                            KeyboardPrefs.setRgbEnabled(this, true)
                        }
                    }
                    "number_row" -> { numberRowEnabled = !numberRowEnabled; KeyboardPrefs.setNumberRowEnabled(this, numberRowEnabled) }
                    "rgb_master" -> {
                        rgbEnabled = !rgbEnabled
                        KeyboardPrefs.setRgbEnabled(this, rgbEnabled)
                        if (rgbEnabled && !reflectWaveEnabled) {
                            reflectWaveEnabled = true
                            KeyboardPrefs.setReflectWaveEnabled(this, true)
                        }
                    }
                    "spell_wave" -> { spellCheckWaveEnabled = !spellCheckWaveEnabled; KeyboardPrefs.setSpellCheckWaveEnabled(this, spellCheckWaveEnabled) }
                }
                rebuildAllUi()
            }
        }
        rgbBorderOverlay?.invalidateKeyRects()
    }

    private fun refreshTopSuggestionBarOnly() {
        val topBar = topBarContainer ?: return
        if (panelMode != ImePanelMode.KEYBOARD) return
        topBar.removeAllViews()
        buildMainTopSuggestionBar(topBar, resources.displayMetrics.density)
    }

    private fun buildMainTopSuggestionBar(topBar: LinearLayout, density: Float) {
        val theme = activeTheme()
        val recentScUri = KeyboardPrefs.getRecentScreenshotUri(this)

        val centerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(0, (34 * density).toInt(), 1f)
            gravity = Gravity.CENTER_VERTICAL
        }

        val statusMsg = transientTopStatus

        if (statusMsg != null) {
            centerRow.addView(TextView(this).apply {
                text = statusMsg
                textSize = 11.5f
                setTextColor(theme.accentInt)
                gravity = Gravity.CENTER
                maxLines = 1
                setOnClickListener {
                    transientTopStatus = null
                    refreshTopSuggestionBarOnly()
                }
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT)
            })
        } else if (recentScUri != null) {
            // Compact screenshot thumbnail chip on toolbar + quick Clipboard button; mic & ••• remain accessible
            val scPill = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = ImePanelBuilders.pillBg(palToolbarBtnBg(), theme.accentInt, 10f, density)
                setPadding((5 * density).toInt(), 0, (5 * density).toInt(), 0)
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    val res = ScreenshotClipboardHelper.commitScreenshotToApp(this@RGBKeyboardService, currentInputConnection, currentInputEditorInfo, recentScUri)
                    KeyboardPrefs.clearRecentScreenshot(this@RGBKeyboardService)
                    refreshTopSuggestionBarOnly()
                    showTopToast(res)
                }
                layoutParams = LinearLayout.LayoutParams(0, (32 * density).toInt(), 1f).apply {
                    marginEnd = (4 * density).toInt()
                }
            }
            val bmp = ScreenshotClipboardHelper.loadThumbnail(this, recentScUri, 96)
            if (bmp != null) {
                scPill.addView(ImageView(this).apply {
                    setImageBitmap(bmp)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    layoutParams = LinearLayout.LayoutParams((26 * density).toInt(), (26 * density).toInt()).apply {
                        marginEnd = (6 * density).toInt()
                    }
                })
            } else {
                scPill.addView(ImageView(this).apply {
                    setImageResource(R.drawable.ic_clipboard_clean)
                    setColorFilter(theme.accentInt)
                    layoutParams = LinearLayout.LayoutParams((18 * density).toInt(), (18 * density).toInt()).apply {
                        marginEnd = (6 * density).toInt()
                    }
                })
            }
            scPill.addView(TextView(this).apply {
                text = "Tap to Upload"
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(palTextPrimary())
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            scPill.addView(TextView(this).apply {
                text = "✕"
                textSize = 11f
                setTextColor(palToolbarTint())
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(palSpecialBg())
                }
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    KeyboardPrefs.clearRecentScreenshot(this@RGBKeyboardService)
                    refreshTopSuggestionBarOnly()
                }
                layoutParams = LinearLayout.LayoutParams((22 * density).toInt(), (22 * density).toInt())
            })
            centerRow.addView(scPill)

            val clipBtn = FrameLayout(this).apply {
                background = ImePanelBuilders.pillBg(palToolbarBtnBg(), palKeyBorder(), 8f, density)
                isClickable = true
                isFocusable = true
                contentDescription = "Clipboard"
                setOnClickListener {
                    readPrimaryClipIntoHistory()
                    panelMode = ImePanelMode.CLIPBOARD
                    rebuildAllUi()
                }
                layoutParams = LinearLayout.LayoutParams((34 * density).toInt(), (32 * density).toInt())
            }
            clipBtn.addView(ImageView(this).apply {
                setImageResource(R.drawable.ic_clipboard_clean)
                setColorFilter(palToolbarTint())
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = FrameLayout.LayoutParams((17 * density).toInt(), (17 * density).toInt(), Gravity.CENTER)
            })
            centerRow.addView(clipBtn)
        } else if (currentSuggestions.isNotEmpty()) {
            val collapseBtn = TextView(this).apply {
                text = "‹"
                textSize = 20f
                setTextColor(palToolbarTint())
                gravity = Gravity.CENTER
                background = ImePanelBuilders.pillBg(palToolbarBtnBg(), palKeyBorder(), 8f, density)
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    currentSuggestions = emptyList()
                    refreshTopSuggestionBarOnly()
                }
                layoutParams = LinearLayout.LayoutParams((32 * density).toInt(), (32 * density).toInt()).apply {
                    marginEnd = (4 * density).toInt()
                }
            }
            centerRow.addView(collapseBtn)

            val suggScroll = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            }
            val suggStrip = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
            val minChipW = (76 * density).toInt()
            val chipPadH = (12 * density).toInt()
            currentSuggestions.forEachIndexed { idx, cand ->
                if (idx > 0) {
                    suggStrip.addView(View(this).apply {
                        layoutParams = LinearLayout.LayoutParams((1 * density).toInt(), (18 * density).toInt())
                        setBackgroundColor(palKeyBorder())
                    })
                }
                val candBtn = TextView(this).apply {
                    text = cand
                    textSize = 13.5f
                    maxLines = 1
                    minWidth = minChipW
                    typeface = if (idx == 0) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    setTextColor(if (idx == 0) theme.accentInt else palTextPrimary())
                    gravity = Gravity.CENTER
                    setPadding(chipPadH, 0, chipPadH, 0)
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { commitSuggestionCandidate(cand) }
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT)
                }
                suggStrip.addView(candBtn)
            }
            suggScroll.addView(suggStrip)
            centerRow.addView(suggScroll)
        } else {
            // Samsung-style 4 clean vector toolbar icons (NO emojis)
            fun addVectorToolIcon(resId: Int, desc: String, tintColor: Int, onClick: () -> Unit) {
                val frame = FrameLayout(this).apply {
                    isClickable = true
                    isFocusable = true
                    contentDescription = desc
                    setOnClickListener { onClick() }
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                }
                frame.addView(ImageView(this).apply {
                    setImageResource(resId)
                    setColorFilter(tintColor)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    layoutParams = FrameLayout.LayoutParams((19 * density).toInt(), (19 * density).toInt(), Gravity.CENTER)
                })
                centerRow.addView(frame)
            }
            fun addTextToolIcon(label: String, tintColor: Int, onClick: () -> Unit) {
                centerRow.addView(TextView(this).apply {
                    text = label
                    textSize = 15f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(tintColor)
                    gravity = Gravity.CENTER
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { onClick() }
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                })
            }
            addVectorToolIcon(R.drawable.ic_emoji_clean, "Emojis", palToolbarTint()) {
                panelMode = ImePanelMode.EMOJI
                rebuildAllUi()
            }
            addTextToolIcon("A⇄अ", theme.accentInt) {
                panelMode = ImePanelMode.MODES
                rebuildAllUi()
            }
            addVectorToolIcon(R.drawable.ic_clipboard_clean, "Clipboard", palToolbarTint()) {
                readPrimaryClipIntoHistory()
                panelMode = ImePanelMode.CLIPBOARD
                rebuildAllUi()
            }
            addVectorToolIcon(R.drawable.ic_settings_clean, "Settings", palToolbarTint()) {
                settingsCategory = SettingsCategory.GENERAL
                panelMode = ImePanelMode.SETTINGS
                rebuildAllUi()
            }
        }
        topBar.addView(centerRow)

        // Sleek Non-Emoji Vector Microphone Button
        val micBgColor = if (isListeningVoice) AndroidColor.parseColor("#E50014") else palKeyBg()
        val micBorderColor = if (isListeningVoice) AndroidColor.parseColor("#FF2A40") else palKeyBorder()
        val micContainer = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(micBgColor)
                setStroke((1f * density).toInt().coerceAtLeast(1), micBorderColor)
            }
            isClickable = true
            isFocusable = true
            contentDescription = if (isListeningVoice) "Stop Voice Input" else "Start Voice Input"
            setOnClickListener { toggleVoiceTyping() }
            layoutParams = LinearLayout.LayoutParams((32 * density).toInt(), (32 * density).toInt()).apply {
                marginStart = (4 * density).toInt()
            }
        }
        micContainer.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_mic_sleek)
            setColorFilter(if (isListeningVoice) AndroidColor.WHITE else palToolbarTint())
            scaleType = ImageView.ScaleType.FIT_CENTER
            val p = (7 * density).toInt()
            setPadding(p, p, p, p)
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        })
        topBar.addView(micContainer)

        // Rightmost 3-Dots (•••) Overflow Menu Button
        topBar.addView(TextView(this).apply {
            text = "•••"
            textSize = 12f
            setTextColor(palToolbarTint())
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(palToolbarBtnBg())
            }
            isClickable = true
            isFocusable = true
            contentDescription = "More Keyboard Tools"
            setOnClickListener {
                panelMode = ImePanelMode.MORE_TOOLS
                rebuildAllUi()
            }
            layoutParams = LinearLayout.LayoutParams((32 * density).toInt(), (32 * density).toInt()).apply {
                marginStart = (4 * density).toInt()
            }
        })
    }

    private fun buildDashboardTopHeaderBar(topBar: LinearLayout, density: Float) {
        val theme = activeTheme()
        val activeBg = if (isWhiteMode()) AndroidColor.WHITE else AndroidColor.parseColor("#1E222E")

        fun addNavTextIcon(label: String, isActive: Boolean, isBoldA: Boolean = false, onClick: (View) -> Unit) {
            val tv = TextView(this).apply {
                text = label
                textSize = if (isBoldA) 16f else 13.5f
                typeface = if (isBoldA) Typeface.SERIF else Typeface.DEFAULT
                setTextColor(if (isActive) theme.accentInt else palToolbarTint())
                gravity = Gravity.CENTER
                maxLines = 1
                background = if (isActive) {
                    ImePanelBuilders.pillBg(activeBg, theme.accentInt, 8f, density)
                } else null
                isClickable = true
                isFocusable = true
                setOnClickListener { onClick(it) }
                layoutParams = LinearLayout.LayoutParams(0, (32 * density).toInt(), 1f).apply {
                    marginEnd = (2 * density).toInt()
                }
            }
            topBar.addView(tv)
        }

        fun addNavVectorIcon(resId: Int, desc: String, isActive: Boolean, onClick: (View) -> Unit) {
            val frame = FrameLayout(this).apply {
                background = if (isActive) {
                    ImePanelBuilders.pillBg(activeBg, theme.accentInt, 8f, density)
                } else null
                isClickable = true
                isFocusable = true
                contentDescription = desc
                setOnClickListener { onClick(it) }
                layoutParams = LinearLayout.LayoutParams(0, (32 * density).toInt(), 1f).apply {
                    marginEnd = (2 * density).toInt()
                }
            }
            frame.addView(ImageView(this).apply {
                setImageResource(resId)
                setColorFilter(if (isActive) theme.accentInt else palToolbarTint())
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = FrameLayout.LayoutParams((18 * density).toInt(), (18 * density).toInt(), Gravity.CENTER)
            })
            topBar.addView(frame)
        }

        addNavTextIcon("←", false) { panelMode = ImePanelMode.KEYBOARD; rebuildAllUi() }
        addNavVectorIcon(R.drawable.ic_emoji_clean, "Emojis", panelMode == ImePanelMode.EMOJI) {
            panelMode = ImePanelMode.EMOJI; rebuildAllUi()
        }
        addNavVectorIcon(R.drawable.ic_clipboard_clean, "Clipboard", panelMode == ImePanelMode.CLIPBOARD) {
            readPrimaryClipIntoHistory(); panelMode = ImePanelMode.CLIPBOARD; rebuildAllUi()
        }
        addNavTextIcon("𝐀", panelMode == ImePanelMode.FONTS, isBoldA = true) {
            panelMode = ImePanelMode.FONTS; rebuildAllUi()
        }
        addNavTextIcon("@#₹", panelMode == ImePanelMode.ALL_SYMBOLS) {
            panelMode = ImePanelMode.ALL_SYMBOLS; rebuildAllUi()
        }
        addNavVectorIcon(R.drawable.ic_settings_clean, "Settings", panelMode == ImePanelMode.SETTINGS) {
            panelMode = ImePanelMode.SETTINGS; rebuildAllUi()
        }
        addNavTextIcon("•••", panelMode == ImePanelMode.MORE_TOOLS) {
            panelMode = ImePanelMode.MORE_TOOLS; rebuildAllUi()
        }
    }

    private fun buildNumpadPanel(container: LinearLayout, density: Float) {
        val theme = activeTheme()
        val rowHeight = (keyboardSize.keyRowHeightDp * density).toInt()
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
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                    setMargins(0, gap, 0, gap)
                }
                gravity = Gravity.CENTER
            }
            for (k in r) {
                when (k) {
                    "⌫" -> rowLayout.addView(createBackspaceKey(1f, theme, gap, ViewGroup.LayoutParams.MATCH_PARENT))
                    "⏎" -> rowLayout.addView(createEnterActionKey(1f, theme, gap, ViewGroup.LayoutParams.MATCH_PARENT))
                    else -> rowLayout.addView(createLetterKey(k, 1f, theme, gap, ViewGroup.LayoutParams.MATCH_PARENT, null, trackForGlide = false))
                }
            }
            container.addView(rowLayout)
        }
    }

    private fun buildQwertyRows(container: LinearLayout, density: Float) {
        val theme = activeTheme()
        val rowHeight = (keyboardSize.keyRowHeightDp * density).toInt()
        val numRowHeight = if (isSymbolsMode) rowHeight else (rowHeight * 0.90f).toInt()
        val vGap = (2f * density).toInt()
        val hGap = (1f * density).toInt()

        // Row 0: Dedicated Number Row (or Symbol Page Row 1)
        if (numberRowEnabled || isSymbolsMode) {
            val row0 = if (isSymbolsMode) {
                when (symbolPage) {
                    0 -> KeyboardDataBank.symbolPage1Row1
                    1 -> KeyboardDataBank.symbolPage2Row1
                    else -> KeyboardDataBank.symbolPage3Row1
                }
            } else {
                listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
            }
            val r0Layout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, numRowHeight).apply {
                    setMargins(0, vGap, 0, vGap)
                }
                gravity = Gravity.CENTER
            }
            for (k in row0) {
                r0Layout.addView(createLetterKey(k, 1f, theme, hGap, numRowHeight, null, trackForGlide = false, textSizeSp = if (isSymbolsMode) 19f else 17f))
            }
            container.addView(r0Layout)
        }

        // Row 1: QWERTY or Symbol Page Row 2
        val row1 = if (isSymbolsMode) {
            when (symbolPage) {
                0 -> KeyboardDataBank.symbolPage1Row2
                1 -> KeyboardDataBank.symbolPage2Row2
                else -> KeyboardDataBank.symbolPage3Row2
            }
        } else if (isUppercase) listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P")
        else listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")

        container.addView(createKeyRow(row1, theme, !isSymbolsMode && !numberRowEnabled, rowHeight, vGap, hGap))

        // Row 2: ASDFGHJKL (wider square-ish boxes) or Symbol Page Row 3
        val row2 = if (isSymbolsMode) {
            when (symbolPage) {
                0 -> KeyboardDataBank.symbolPage1Row3
                1 -> KeyboardDataBank.symbolPage2Row3
                else -> KeyboardDataBank.symbolPage3Row3
            }
        } else if (isUppercase) listOf("A", "S", "D", "F", "G", "H", "J", "K", "L")
        else listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")

        val row2Layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, rowHeight).apply {
                setMargins(0, vGap, 0, vGap)
            }
            gravity = Gravity.CENTER
        }
        if (isSymbolsMode) {
            row2Layout.addView(createSpecialKey("${symbolPage + 1}/3", 1.3f, theme, hGap, rowHeight, labelSizeSp = 12f, isAccentIcon = true) {
                symbolPage = (symbolPage + 1) % 3
                rebuildAllUi()
            })
        } else {
            val sidePad = (4 * density).toInt()
            row2Layout.setPadding(sidePad, 0, sidePad, 0)
        }
        for (k in row2) {
            row2Layout.addView(createLetterKey(k, 1f, theme, hGap, rowHeight, null, trackForGlide = !isSymbolsMode))
        }
        if (isSymbolsMode) {
            row2Layout.addView(createSpecialKey("All", 1.3f, theme, hGap, rowHeight, labelSizeSp = 12f, isAccentIcon = true) {
                panelMode = ImePanelMode.ALL_SYMBOLS
                rebuildAllUi()
            })
        }
        container.addView(row2Layout)

        // Row 3: Shift + ZXCVBNM + Backspace
        val row3Letters = if (isSymbolsMode) listOf("(", ")", "\"", "'", ":", ";", "/")
        else if (isUppercase) listOf("Z", "X", "C", "V", "B", "N", "M")
        else listOf("z", "x", "c", "v", "b", "n", "m")

        val row3Layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, rowHeight).apply {
                setMargins(0, vGap, 0, vGap)
            }
            gravity = Gravity.CENTER
        }
        row3Layout.addView(
            createSpecialKey(
                if (isSymbolsMode) "${symbolPage + 1}/3" else if (isUppercase) "⇧" else "⬆",
                1.25f,
                theme,
                hGap,
                rowHeight,
                labelSizeSp = if (isSymbolsMode) 13f else 18f
            ) {
                if (isSymbolsMode) symbolPage = (symbolPage + 1) % 3
                else isUppercase = !isUppercase
                rebuildAllUi()
            }
        )
        for (k in row3Letters) {
            row3Layout.addView(createLetterKey(k, 1.0f, theme, hGap, rowHeight, null, trackForGlide = !isSymbolsMode))
        }
        row3Layout.addView(createBackspaceKey(1.25f, theme, hGap, rowHeight))
        container.addView(row3Layout)

        // Row 4: !#1 | Mode | , | Space | . | ⏎
        val row4Layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, rowHeight).apply {
                setMargins(0, vGap, 0, vGap)
            }
            gravity = Gravity.CENTER
        }
        row4Layout.addView(createSpecialKey(if (isSymbolsMode) "ABC" else "!#1", 1.25f, theme, hGap, rowHeight, labelSizeSp = 13f) {
            isSymbolsMode = !isSymbolsMode
            symbolPage = 0
            rebuildAllUi()
        })
        row4Layout.addView(createSpecialKey(currentTypingMode.shortBadge, 0.95f, theme, hGap, rowHeight, labelSizeSp = 13f, isAccentIcon = true) {
            cycleTypingMode()
        })
        row4Layout.addView(createSpecialKey(",", 0.85f, theme, hGap, rowHeight, labelSizeSp = 18f) {
            handlePunctuation(",")
        })
        val spaceLabel = when (currentTypingMode) {
            TypingMode.HINGLISH_TO_HINDI -> "abc → हिंदी"
            TypingMode.HINGLISH_TO_ENGLISH -> "Hinglish → English"
            TypingMode.ENGLISH -> "English (India)"
        }
        row4Layout.addView(createSpecialKey(spaceLabel, 3.55f, theme, hGap, rowHeight, labelSizeSp = 12f, isSpace = true) {
            handleSpaceKey()
        })
        row4Layout.addView(createSpecialKey(".", 0.85f, theme, hGap, rowHeight, labelSizeSp = 18f) {
            handlePunctuation(".")
        })
        row4Layout.addView(createEnterActionKey(1.4f, theme, hGap, rowHeight))
        container.addView(row4Layout)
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
        trackForGlide: Boolean,
        textSizeSp: Float = 22f
    ): View {
        // Outer wrapper fills 100% of key-row width (zero inter-key dead zones for ultra-light rapid typing)
        val touchWrapper = FrameLayout(this).apply {
            isClickable = true
            isFocusable = true
            setPadding(hGap, 0, hGap, 0)
            layoutParams = LinearLayout.LayoutParams(0, rowHeight, weight)
        }
        val keyLayout = FrameLayout(this).apply {
            background = createIdleKeyBackground(palKeyBg(), 7f)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        touchWrapper.addView(keyLayout)
        registeredKeyViews.add(keyLayout)
        if (trackForGlide && k.length == 1 && (k[0] in 'a'..'z' || k[0] in 'A'..'Z')) {
            registeredLetterKeys.add(k to keyLayout)
        }

        keyLayout.addView(TextView(this).apply {
            text = k
            textSize = textSizeSp
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            setTextColor(palTextPrimary())
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        })

        if (numberHint != null) {
            val density = resources.displayMetrics.density
            keyLayout.addView(TextView(this).apply {
                text = numberHint
                textSize = 9.5f
                setTextColor(palTextSecondary())
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                ).apply {
                    marginEnd = (3.5f * density).toInt()
                    topMargin = (1 * density).toInt()
                }
            })
        }

        touchWrapper.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    showKeyPopup(keyLayout, k)
                    KeyFeedbackHelper.trigger(this, keyLayout, keySoundEnabled, keyVibrationEnabled)
                    val tapAccent = triggerSequentialRgbWave(keyLayout)
                    if (rgbEnabled && reflectWaveEnabled) rgbBorderOverlay?.setPressedKey(keyLayout, tapAccent)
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

        return touchWrapper
    }

    private fun sendCursorDpadEvent(keyCode: Int) {
        val ic = currentInputConnection ?: return
        finalizeComposingWordIfNeeded()
        ic.finishComposingText()
        resetComposingBuffers()
        lastSelfEditUptimeMs = SystemClock.uptimeMillis()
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
        val bgColor = if (isSpace) palKeyBg() else palSpecialBg()
        val keyLayout = FrameLayout(this).apply {
            background = createIdleKeyBackground(bgColor, 7f)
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
                    isSpace -> palTextSecondary()
                    else -> palTextPrimary()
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
                    if (enableRgbBorder && rgbEnabled && reflectWaveEnabled) {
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
            background = createIdleKeyBackground(palSpecialBg(), 7f)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(0, rowHeight, weight).apply {
                setMargins(hGap, 0, hGap, 0)
            }
        }
        registeredKeyViews.add(keyLayout)

        keyLayout.addView(TextView(this).apply {
            text = "⌫"
            textSize = 18f
            setTextColor(palTextPrimary())
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        })

        keyLayout.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    KeyFeedbackHelper.trigger(this, v, keySoundEnabled, keyVibrationEnabled)
                    val tapAccent = triggerSequentialRgbWave(v)
                    if (rgbEnabled && reflectWaveEnabled) rgbBorderOverlay?.setPressedKey(v, tapAccent)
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

    private enum class EnterActionType { NEWLINE, SEARCH, GO, SEND, NEXT, DONE }

    private fun resolveEnterAction(editorInfo: EditorInfo?): EnterActionType {
        val imeOptions = editorInfo?.imeOptions ?: 0
        if ((imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) {
            return EnterActionType.NEWLINE
        }
        val action = imeOptions and EditorInfo.IME_MASK_ACTION
        val isMultiLine = ((editorInfo?.inputType ?: 0) and InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        return when (action) {
            EditorInfo.IME_ACTION_SEARCH -> EnterActionType.SEARCH
            EditorInfo.IME_ACTION_GO -> EnterActionType.GO
            EditorInfo.IME_ACTION_SEND -> EnterActionType.SEND
            EditorInfo.IME_ACTION_NEXT -> EnterActionType.NEXT
            EditorInfo.IME_ACTION_DONE -> if (isMultiLine) EnterActionType.NEWLINE else EnterActionType.DONE
            else -> EnterActionType.NEWLINE
        }
    }

    private fun createEnterActionKey(
        weight: Float,
        theme: RgbThemeSpec,
        hGap: Int,
        rowHeight: Int
    ): View {
        val density = resources.displayMetrics.density
        val actionType = resolveEnterAction(currentInputEditorInfo)
        val isPrimaryAction = actionType == EnterActionType.SEARCH ||
            actionType == EnterActionType.GO ||
            actionType == EnterActionType.SEND

        val bgColor = if (isPrimaryAction) theme.accentInt else palSpecialBg()
        val keyLayout = FrameLayout(this).apply {
            background = createIdleKeyBackground(bgColor, 7f)
            isClickable = true
            isFocusable = true
            contentDescription = when (actionType) {
                EnterActionType.SEARCH -> "Search"
                EnterActionType.GO -> "Go"
                EnterActionType.SEND -> "Send"
                EnterActionType.NEXT -> "Next"
                EnterActionType.DONE -> "Done"
                EnterActionType.NEWLINE -> "Enter"
            }
            layoutParams = LinearLayout.LayoutParams(0, rowHeight, weight).apply {
                setMargins(hGap, 0, hGap, 0)
            }
        }
        registeredKeyViews.add(keyLayout)

        val primaryFg = if (KeyboardThemes.isLightAccent(theme.accentInt)) AndroidColor.parseColor("#081420") else AndroidColor.WHITE
        when (actionType) {
            EnterActionType.SEARCH -> {
                keyLayout.addView(ImageView(this).apply {
                    setImageResource(R.drawable.ic_key_search)
                    setColorFilter(primaryFg)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    layoutParams = FrameLayout.LayoutParams((21 * density).toInt(), (21 * density).toInt(), Gravity.CENTER)
                })
            }
            EnterActionType.SEND -> {
                keyLayout.addView(ImageView(this).apply {
                    setImageResource(R.drawable.ic_key_send)
                    setColorFilter(primaryFg)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    layoutParams = FrameLayout.LayoutParams((20 * density).toInt(), (20 * density).toInt(), Gravity.CENTER)
                })
            }
            EnterActionType.GO -> {
                keyLayout.addView(TextView(this).apply {
                    text = "Go"
                    textSize = 14f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(primaryFg)
                    gravity = Gravity.CENTER
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                })
            }
            EnterActionType.NEXT -> {
                keyLayout.addView(TextView(this).apply {
                    text = "Next"
                    textSize = 12.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(theme.accentInt)
                    gravity = Gravity.CENTER
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                })
            }
            EnterActionType.DONE -> {
                keyLayout.addView(TextView(this).apply {
                    text = "Done"
                    textSize = 12.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(theme.accentInt)
                    gravity = Gravity.CENTER
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                })
            }
            EnterActionType.NEWLINE -> {
                keyLayout.addView(ImageView(this).apply {
                    setImageResource(R.drawable.ic_key_return)
                    setColorFilter(theme.accentInt)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    layoutParams = FrameLayout.LayoutParams((21 * density).toInt(), (21 * density).toInt(), Gravity.CENTER)
                })
            }
        }

        keyLayout.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    KeyFeedbackHelper.trigger(this, v, keySoundEnabled, keyVibrationEnabled)
                    val tapAccent = triggerSequentialRgbWave(v)
                    if (rgbEnabled && reflectWaveEnabled) rgbBorderOverlay?.setPressedKey(v, tapAccent)
                }
                MotionEvent.ACTION_UP -> {
                    rgbBorderOverlay?.setPressedKey(null, theme.accentInt)
                    handleEnter()
                }
                MotionEvent.ACTION_CANCEL -> {
                    rgbBorderOverlay?.setPressedKey(null, theme.accentInt)
                }
            }
            true
        }
        return keyLayout
    }

    private fun createIdleKeyBackground(color: Int, radiusDp: Float): GradientDrawable {
        val density = resources.displayMetrics.density
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = radiusDp * density
            setStroke((0.8f * density).toInt().coerceAtLeast(1), palKeyBorder())
        }
    }

    private fun selectTypingMode(mode: TypingMode) {
        finalizeComposingWordIfNeeded()
        resetComposingBuffers()
        currentTypingMode = mode
        KeyboardPrefs.setTypingMode(this, mode)
        panelMode = ImePanelMode.KEYBOARD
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
        lastSelfEditUptimeMs = SystemClock.uptimeMillis()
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
            // Direct commit (never setComposingText) eliminates Chromium/Chrome cursor snap-back after manual cursor moves
            currentWordRaw.append(c)
            val styledChar = UnicodeFontUtil.convert(c.toString(), currentFontStyle)
            ic.commitText(styledChar, 1)
            updateLiveSuggestions()
        } else {
            currentWordRaw.append(c)
            ic.setComposingText(currentWordRaw.toString(), 1)
            updateLiveSuggestions()
        }
    }

    private fun recordLearnedWordIfValid(rawWord: String, prevWord: String) {
        val clean = rawWord.trim()
        if (KeyboardPrefs.isLearnableWord(clean)) {
            KeyboardPrefs.recordLearnedWord(this, clean, prevWord)
        }
    }

    private fun updateLiveSuggestions() {
        currentSuggestions = HinglishTranslator.suggestionsForTyping(
            currentWordRaw = currentWordRaw.toString(),
            clauseWords = clauseRawWords,
            typingMode = currentTypingMode,
            autoSuggestionsEnabled = autoSuggestionsEnabled,
            previousCommittedWord = previousCommittedWord,
            learnedWords = KeyboardPrefs.getLearnedWordsRanked(this),
            learnedBigrams = KeyboardPrefs.getLearnedBigrams(this)
        )
        refreshTopSuggestionBarOnly()
    }

    private fun commitSuggestionCandidate(candidate: String) {
        val ic = currentInputConnection ?: return
        lastSelfEditUptimeMs = SystemClock.uptimeMillis()

        if (lastCommittedGlideWord.isNotEmpty() && currentWordRaw.isEmpty()) {
            val before = ic.getTextBeforeCursor(lastCommittedGlideWord.length + 2, 0)?.toString().orEmpty()
            if (before.endsWith(lastCommittedGlideWord)) {
                ic.deleteSurroundingText(lastCommittedGlideWord.length, 0)
            }
            val replacement = if (currentTypingMode == TypingMode.ENGLISH) {
                UnicodeFontUtil.convert(candidate, currentFontStyle) + " "
            } else {
                "$candidate "
            }
            ic.commitText(withSpellWave(replacement), 1)
            KeyboardPrefs.recordLearnedWord(this, candidate, previousCommittedWord)
            lastCommittedGlideWord = replacement
            previousCommittedWord = candidate
            updateLiveSuggestions()
            return
        }

        when (currentTypingMode) {
            TypingMode.ENGLISH -> {
                val styledPrefix = UnicodeFontUtil.convert(currentWordRaw.toString(), currentFontStyle)
                if (styledPrefix.isNotEmpty()) {
                    val before = ic.getTextBeforeCursor(styledPrefix.length + 2, 0)?.toString().orEmpty()
                    if (before.endsWith(styledPrefix)) {
                        ic.deleteSurroundingText(styledPrefix.length, 0)
                    }
                }
                val styled = UnicodeFontUtil.convert(candidate, currentFontStyle)
                ic.commitText(withSpellWave("$styled "), 1)
                KeyboardPrefs.recordLearnedWord(this, candidate, previousCommittedWord)
                previousCommittedWord = candidate
                currentWordRaw.clear()
                updateLiveSuggestions()
            }
            TypingMode.HINGLISH_TO_HINDI -> {
                ic.commitText(withSpellWave("$candidate "), 1)
                KeyboardPrefs.recordLearnedWord(this, candidate, previousCommittedWord)
                val raw = currentWordRaw.toString()
                if (raw.length >= 2) KeyboardPrefs.recordLearnedWord(this, raw, previousCommittedWord)
                previousCommittedWord = raw.ifEmpty { candidate }
                currentWordRaw.clear()
                updateLiveSuggestions()
            }
            TypingMode.HINGLISH_TO_ENGLISH -> {
                ic.setComposingText("", 1)
                ic.finishComposingText()
                if (lastCommittedClauseEnglish.isNotEmpty()) {
                    val before = ic.getTextBeforeCursor(lastCommittedClauseEnglish.length + 2, 0)?.toString().orEmpty()
                    if (before.endsWith(lastCommittedClauseEnglish)) {
                        ic.deleteSurroundingText(lastCommittedClauseEnglish.length, 0)
                    }
                }
                val newText = "$candidate "
                ic.commitText(withSpellWave(newText), 1)
                KeyboardPrefs.recordLearnedWord(this, candidate, previousCommittedWord)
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
        lastSelfEditUptimeMs = SystemClock.uptimeMillis()

        if (word.isEmpty()) {
            ic.finishComposingText()
            ic.commitText(" ", 1)
            return
        }

        if (currentTypingMode == TypingMode.ENGLISH) {
            if (spellCheckWaveEnabled && currentFontStyle == FontStyle.NORMAL) {
                val before = ic.getTextBeforeCursor(word.length + 2, 0)?.toString().orEmpty()
                if (before.endsWith(word)) {
                    ic.deleteSurroundingText(word.length, 0)
                    ic.commitText(withSpellWave("$word "), 1)
                } else {
                    ic.commitText(" ", 1)
                }
            } else {
                ic.commitText(" ", 1)
            }
            recordLearnedWordIfValid(word, previousCommittedWord)
            previousCommittedWord = word
            currentWordRaw.clear()
            updateLiveSuggestions()
            return
        }

        if (!autoConvertOnSpace) {
            ic.commitText("$word ", 1)
            recordLearnedWordIfValid(word, previousCommittedWord)
            previousCommittedWord = word
            currentWordRaw.clear()
            updateLiveSuggestions()
            return
        }

        when (currentTypingMode) {
            TypingMode.HINGLISH_TO_HINDI -> {
                val hindiWord = HinglishTranslator.transliterateToHindi(word).primary
                ic.commitText(withSpellWave("$hindiWord "), 1)
                KeyboardPrefs.recordLearnedWord(this, hindiWord, previousCommittedWord)
                KeyboardPrefs.recordLearnedWord(this, word, previousCommittedWord)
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
                    val before = ic.getTextBeforeCursor(lastCommittedClauseEnglish.length + 2, 0)?.toString().orEmpty()
                    if (before.endsWith(lastCommittedClauseEnglish)) {
                        ic.deleteSurroundingText(lastCommittedClauseEnglish.length, 0)
                    }
                }
                val committed = "$fullEnglish "
                ic.commitText(withSpellWave(committed), 1)
                KeyboardPrefs.recordLearnedWord(this, word, previousCommittedWord)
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
        lastSelfEditUptimeMs = SystemClock.uptimeMillis()
        if (word.isNotEmpty() && autoConvertOnSpace && currentTypingMode != TypingMode.ENGLISH) {
            when (currentTypingMode) {
                TypingMode.HINGLISH_TO_HINDI -> {
                    val hindiWord = HinglishTranslator.transliterateToHindi(word).primary
                    ic.commitText(withSpellWave(hindiWord), 1)
                    KeyboardPrefs.recordLearnedWord(this, hindiWord, previousCommittedWord)
                    KeyboardPrefs.recordLearnedWord(this, word, previousCommittedWord)
                }
                TypingMode.HINGLISH_TO_ENGLISH -> {
                    clauseRawWords.add(word)
                    val fullEnglish = HinglishTranslator.translateHinglishToEnglish(clauseRawWords.joinToString(" ")).primaryTranslation
                    ic.setComposingText("", 1)
                    ic.finishComposingText()
                    if (lastCommittedClauseEnglish.isNotEmpty()) {
                        val before = ic.getTextBeforeCursor(lastCommittedClauseEnglish.length + 2, 0)?.toString().orEmpty()
                        if (before.endsWith(lastCommittedClauseEnglish)) {
                            ic.deleteSurroundingText(lastCommittedClauseEnglish.length, 0)
                        }
                    }
                    ic.commitText(withSpellWave(fullEnglish), 1)
                    KeyboardPrefs.recordLearnedWord(this, word, previousCommittedWord)
                }
                TypingMode.ENGLISH -> Unit
            }
        } else if (word.isNotEmpty()) {
            if (currentTypingMode == TypingMode.ENGLISH) {
                ic.finishComposingText()
            } else {
                ic.commitText(withSpellWave(word), 1)
            }
            recordLearnedWordIfValid(word, previousCommittedWord)
        }
        if (punct.isNotEmpty()) {
            ic.commitText(punct, 1)
        }
        resetComposingBuffers()
        refreshTopSuggestionBarOnly()
    }

    private fun finalizeComposingWordIfNeeded() {
        val ic = currentInputConnection ?: return
        if (currentWordRaw.isNotEmpty()) {
            lastSelfEditUptimeMs = SystemClock.uptimeMillis()
            val raw = currentWordRaw.toString()
            if (currentTypingMode == TypingMode.ENGLISH) {
                ic.finishComposingText()
            } else {
                ic.commitText(withSpellWave(raw), 1)
            }
            recordLearnedWordIfValid(raw, previousCommittedWord)
            currentWordRaw.clear()
            currentSuggestions = emptyList()
        }
    }

    private fun handleBackspace() {
        val ic = currentInputConnection ?: return
        try {
            lastCommittedGlideWord = ""
            lastSelfEditUptimeMs = SystemClock.uptimeMillis()
            if (currentWordRaw.isNotEmpty()) {
                val removedChar = currentWordRaw[currentWordRaw.length - 1]
                currentWordRaw.deleteCharAt(currentWordRaw.length - 1)
                if (currentTypingMode == TypingMode.ENGLISH) {
                    val dropLen = UnicodeFontUtil.convert(removedChar.toString(), currentFontStyle).length
                    ic.deleteSurroundingText(dropLen, 0)
                    if (currentWordRaw.isEmpty()) {
                        currentSuggestions = emptyList()
                        refreshTopSuggestionBarOnly()
                    } else {
                        updateLiveSuggestions()
                    }
                } else if (currentWordRaw.isEmpty()) {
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
        } catch (_: Exception) {
        }
    }

    private fun sendEnterKeyFallback(ic: android.view.inputmethod.InputConnection) {
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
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

            when (resolveEnterAction(currentInputEditorInfo)) {
                EnterActionType.SEARCH -> {
                    if (!ic.performEditorAction(EditorInfo.IME_ACTION_SEARCH)) sendEnterKeyFallback(ic)
                }
                EnterActionType.GO -> {
                    if (!ic.performEditorAction(EditorInfo.IME_ACTION_GO)) sendEnterKeyFallback(ic)
                }
                EnterActionType.SEND -> {
                    if (!ic.performEditorAction(EditorInfo.IME_ACTION_SEND)) sendEnterKeyFallback(ic)
                }
                EnterActionType.NEXT -> {
                    if (!ic.performEditorAction(EditorInfo.IME_ACTION_NEXT)) sendEnterKeyFallback(ic)
                }
                EnterActionType.DONE -> {
                    if (!ic.performEditorAction(EditorInfo.IME_ACTION_DONE)) sendEnterKeyFallback(ic)
                }
                EnterActionType.NEWLINE -> {
                    ic.commitText("\n", 1)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun toggleVoiceTyping() {
        if (isListeningVoice) {
            stopVoiceRecognition()
            return
        }

        val hasMicPerm = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!hasMicPerm) {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra("request_mic_permission", true)
            }
            startActivity(intent)
            return
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            showTopToast("Mic unavailable")
            return
        }

        try {
            destroySpeechRecognizer()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListeningVoice = true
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
            updateMicScreenAwake(true)
            refreshTopSuggestionBarOnly()
            recognizer.startListening(intent)
        } catch (_: Exception) {
            isListeningVoice = false
            updateMicScreenAwake(false)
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
        ic.commitText(withSpellWave("$finalOutput "), 1)
        for (tok in finalOutput.split(" ")) {
            if (tok.length >= 2) KeyboardPrefs.recordLearnedWord(this, tok, previousCommittedWord)
        }
    }
}
