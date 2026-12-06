package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val requestMicOnStart = intent?.getBooleanExtra("request_mic_permission", false) == true
        setContent {
            MyApplicationTheme(darkTheme = true) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF0E0F14)
                ) {
                    MainScreen(requestMicOnStart = requestMicOnStart)
                }
            }
        }
    }
}

@Composable
fun MainScreen(requestMicOnStart: Boolean = false) {
    val context = LocalContext.current

    var testText by remember { mutableStateOf("") }
    var typingMode by remember { mutableStateOf(KeyboardPrefs.getTypingMode(context)) }
    var currentThemeIndex by remember { mutableStateOf(KeyboardPrefs.getThemeIndex(context)) }
    var currentFontStyle by remember { mutableStateOf(KeyboardPrefs.getFontStyle(context)) }
    var glideTypingEnabled by remember { mutableStateOf(KeyboardPrefs.isGlideTypingEnabled(context)) }
    var autoSuggestionsEnabled by remember { mutableStateOf(KeyboardPrefs.isAutoSuggestionsEnabled(context)) }
    var autoConvertOnSpace by remember { mutableStateOf(KeyboardPrefs.isAutoConvert(context)) }
    var keyPopupEnabled by remember { mutableStateOf(KeyboardPrefs.isPopupEnabled(context)) }
    var voiceLanguage by remember { mutableStateOf(KeyboardPrefs.getVoiceLanguage(context)) }

    var currentWordRaw by remember { mutableStateOf("") }
    val clauseRawWords = remember { mutableStateListOf<String>() }
    var lastCommittedClauseEnglish by remember { mutableStateOf("") }
    var lastCommittedGlideWord by remember { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var isListeningVoice by remember { mutableStateOf(false) }
    var voiceStatusText by remember { mutableStateOf<String?>(null) }
    var activeRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    val activeTheme = KeyboardThemes.all.getOrElse(currentThemeIndex) { KeyboardThemes.all[0] }
    val gradientBrush = Brush.linearGradient(
        colors = listOf(Color(0xFF00B0FF), Color(0xFFFF1744), Color(0xFF00FF66))
    )

    fun refreshSuggestions(word: String) {
        suggestions = HinglishTranslator.suggestionsForTyping(
            currentWordRaw = word,
            clauseWords = clauseRawWords,
            typingMode = typingMode,
            autoSuggestionsEnabled = autoSuggestionsEnabled
        )
    }

    fun startSpeechRecognition() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            voiceStatusText = "Speech recognizer unavailable on device"
            return
        }
        try {
            activeRecognizer?.destroy()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            activeRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListeningVoice = true; voiceStatusText = null
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { isListeningVoice = false }
                override fun onError(error: Int) {
                    isListeningVoice = false
                    voiceStatusText = "Tap 🎤 again (code $error)"
                }
                override fun onResults(results: Bundle?) {
                    isListeningVoice = false
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()
                    if (!spoken.isNullOrEmpty()) {
                        val output = when (typingMode) {
                            TypingMode.ENGLISH -> UnicodeFontUtil.convert(spoken, currentFontStyle)
                            TypingMode.HINGLISH_TO_HINDI -> spoken
                            TypingMode.HINGLISH_TO_ENGLISH -> HinglishTranslator.translateHinglishToEnglish(spoken).primaryTranslation
                        }
                        testText += "$output "
                        currentWordRaw = ""
                        clauseRawWords.clear()
                        lastCommittedClauseEnglish = ""
                        lastCommittedGlideWord = ""
                        suggestions = emptyList()
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (typingMode == TypingMode.HINGLISH_TO_HINDI) "hi-IN" else voiceLanguage)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            isListeningVoice = true
            voiceStatusText = null
            recognizer.startListening(intent)
        } catch (e: Exception) {
            isListeningVoice = false
            voiceStatusText = "Mic unavailable: ${e.message ?: "error"}"
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) startSpeechRecognition() else voiceStatusText = "Mic permission denied"
    }

    LaunchedEffect(requestMicOnStart) {
        if (requestMicOnStart && !hasMicPermission) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try { activeRecognizer?.destroy() } catch (_: Exception) {}
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header Card with Custom Icon Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, gradientBrush, RoundedCornerShape(14.dp))
                    .background(Color(0xFF161720), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.rgb_keyboard_icon_1796578421701),
                        contentDescription = "RGB Keyboard App Icon",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "RGB Neon Font Keyboard",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Slow RGB Glow • Glide Swipe • Hinglish ↔ Hindi/English",
                            fontSize = 11.5.sp,
                            color = Color(0xFF9EA2B0)
                        )
                    }
                }
            }

            // Setup & Mic Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("enable_keyboard_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF28152B)),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, tint = Color(0xFFFF2A6D), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("1. Enable", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
                }

                Button(
                    onClick = {
                        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                        imm.showInputMethodPicker()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("select_keyboard_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF142438)),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("2. Select", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
                }

                Button(
                    onClick = {
                        if (hasMicPermission) {
                            if (isListeningVoice) {
                                activeRecognizer?.stopListening()
                                isListeningVoice = false
                            } else {
                                startSpeechRecognition()
                            }
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier
                        .weight(0.9f)
                        .height(48.dp)
                        .testTag("mic_permission_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (hasMicPermission) Color(0xFF132D24) else Color(0xFF2A1F14)
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Icon(
                        Icons.Default.Mic,
                        contentDescription = "Voice Typing",
                        tint = if (hasMicPermission) Color(0xFF00FF66) else Color(0xFFFFB300),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (hasMicPermission) "Mic OK" else "Allow Mic",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }

            // Polished Keyboard Settings Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF15161F))
                    .border(0.8.dp, Color(0xFF262938), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Keyboard, contentDescription = null, tint = activeTheme.accentColor, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Keyboard Settings",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                // 3-Way Typing Mode Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (mode in TypingMode.entries) {
                        val selected = mode == typingMode
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) Color(0xFF1F2738) else Color(0xFF1A1B24))
                                .border(
                                    if (selected) 1.2.dp else 0.7.dp,
                                    if (selected) activeTheme.accentColor else Color(0xFF2C2F3E),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    typingMode = mode
                                    KeyboardPrefs.setTypingMode(context, mode)
                                    currentWordRaw = ""
                                    clauseRawWords.clear()
                                    lastCommittedClauseEnglish = ""
                                    lastCommittedGlideWord = ""
                                    suggestions = emptyList()
                                }
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = mode.label,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) activeTheme.accentColor else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = mode.subtitle,
                                fontSize = 9.sp,
                                color = Color(0xFF8E93A6),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFF242736), thickness = 0.7.dp)

                // Clean Switch Rows
                AppSettingSwitchRow(
                    title = "Glide Typing (Swipe)",
                    subtitle = "Slide across keys to type words fast",
                    checked = glideTypingEnabled,
                    accentColor = activeTheme.accentColor
                ) {
                    glideTypingEnabled = it
                    KeyboardPrefs.setGlideTypingEnabled(context, it)
                }

                AppSettingSwitchRow(
                    title = "Auto-Suggestions",
                    subtitle = "Prefix suggestions (e.g. proff → professional)",
                    checked = autoSuggestionsEnabled,
                    accentColor = activeTheme.accentColor
                ) {
                    autoSuggestionsEnabled = it
                    KeyboardPrefs.setAutoSuggestionsEnabled(context, it)
                }

                AppSettingSwitchRow(
                    title = "Auto-Convert Hinglish on Space",
                    subtitle = "Instant dog → डॉग / Hinglish → English",
                    checked = autoConvertOnSpace,
                    accentColor = activeTheme.accentColor
                ) {
                    autoConvertOnSpace = it
                    KeyboardPrefs.setAutoConvert(context, it)
                }

                AppSettingSwitchRow(
                    title = "Key Press Popup Preview",
                    subtitle = "Floating letter badge above pressed keys",
                    checked = keyPopupEnabled,
                    accentColor = activeTheme.accentColor
                ) {
                    keyPopupEnabled = it
                    KeyboardPrefs.setPopupEnabled(context, it)
                }

                // Voice Lang + RGB Theme Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("RGB Theme & Voice", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFC2C6D6))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF1D2230))
                            .border(0.7.dp, activeTheme.accentColor, RoundedCornerShape(8.dp))
                            .clickable {
                                voiceLanguage = if (voiceLanguage == "hi-IN") "en-IN" else "hi-IN"
                                KeyboardPrefs.setVoiceLanguage(context, voiceLanguage)
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            "Mic: ${if (voiceLanguage == "hi-IN") "हिंदी" else "English/Hinglish"}",
                            fontSize = 11.sp,
                            color = activeTheme.accentColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (i in KeyboardThemes.all.indices) {
                        val th = KeyboardThemes.all[i]
                        val selected = i == currentThemeIndex
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) th.accentColor else Color(0xFF1A1B24))
                                .border(0.8.dp, if (selected) th.accentColor else Color(0xFF2C2F3E), RoundedCornerShape(8.dp))
                                .clickable {
                                    currentThemeIndex = i
                                    KeyboardPrefs.setThemeIndex(context, i)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                th.name,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) Color.Black else Color.White
                            )
                        }
                    }
                }
            }

            // Test Typing Input Box
            OutlinedTextField(
                value = testText,
                onValueChange = { testText = it },
                placeholder = {
                    Text(
                        when (typingMode) {
                            TypingMode.HINGLISH_TO_HINDI -> "Try 'dog', 'cat', 'proff' or swipe across keys..."
                            TypingMode.HINGLISH_TO_ENGLISH -> "Type Hinglish (e.g. 'kya kar rahe ho') or swipe..."
                            TypingMode.ENGLISH -> "Type or Glide swipe (try 'proff' → professional)..."
                        },
                        color = Color(0xFF6E7280),
                        fontSize = 12.5.sp
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 82.dp, max = 120.dp)
                    .testTag("test_typing_input"),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = activeTheme.accentColor,
                    unfocusedBorderColor = Color(0xFF2B2D3A),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedContainerColor = Color(0xFF13141C),
                    unfocusedContainerColor = Color(0xFF13141C)
                )
            )
        }

        InteractiveRgbKeyboardPreview(
            typingMode = typingMode,
            onSelectTypingMode = { mode ->
                typingMode = mode
                KeyboardPrefs.setTypingMode(context, mode)
                currentWordRaw = ""
                clauseRawWords.clear()
                lastCommittedClauseEnglish = ""
                lastCommittedGlideWord = ""
                suggestions = emptyList()
            },
            currentThemeIndex = currentThemeIndex,
            onSelectTheme = { idx ->
                currentThemeIndex = idx
                KeyboardPrefs.setThemeIndex(context, idx)
            },
            currentFontStyle = currentFontStyle,
            onSelectFontStyle = { style ->
                currentFontStyle = style
                KeyboardPrefs.setFontStyle(context, style)
            },
            glideTypingEnabled = glideTypingEnabled,
            onToggleGlideTyping = {
                glideTypingEnabled = it
                KeyboardPrefs.setGlideTypingEnabled(context, it)
            },
            autoSuggestionsEnabled = autoSuggestionsEnabled,
            onToggleAutoSuggestions = {
                autoSuggestionsEnabled = it
                KeyboardPrefs.setAutoSuggestionsEnabled(context, it)
            },
            autoConvertOnSpace = autoConvertOnSpace,
            onToggleAutoConvert = {
                autoConvertOnSpace = it
                KeyboardPrefs.setAutoConvert(context, it)
            },
            keyPopupEnabled = keyPopupEnabled,
            onToggleKeyPopup = {
                keyPopupEnabled = it
                KeyboardPrefs.setPopupEnabled(context, it)
            },
            voiceLanguage = voiceLanguage,
            onToggleVoiceLanguage = {
                voiceLanguage = if (voiceLanguage == "hi-IN") "en-IN" else "hi-IN"
                KeyboardPrefs.setVoiceLanguage(context, voiceLanguage)
            },
            isListeningVoice = isListeningVoice,
            voiceStatusText = voiceStatusText,
            onMicClick = {
                if (hasMicPermission) {
                    if (isListeningVoice) {
                        activeRecognizer?.stopListening()
                        isListeningVoice = false
                    } else {
                        startSpeechRecognition()
                    }
                } else {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            suggestions = suggestions,
            onPickSuggestion = { cand ->
                if (lastCommittedGlideWord.isNotEmpty() && currentWordRaw.isEmpty()) {
                    if (testText.endsWith(lastCommittedGlideWord)) {
                        testText = testText.dropLast(lastCommittedGlideWord.length)
                    }
                    val formatted = if (typingMode == TypingMode.ENGLISH) UnicodeFontUtil.convert(cand, currentFontStyle) else cand
                    val next = "$formatted "
                    testText += next
                    lastCommittedGlideWord = next
                    suggestions = emptyList()
                } else {
                    when (typingMode) {
                        TypingMode.ENGLISH -> {
                            val styledPrefix = UnicodeFontUtil.convert(currentWordRaw, currentFontStyle)
                            if (styledPrefix.isNotEmpty() && testText.endsWith(styledPrefix)) {
                                testText = testText.dropLast(styledPrefix.length)
                            }
                            testText += UnicodeFontUtil.convert(cand, currentFontStyle) + " "
                        }
                        TypingMode.HINGLISH_TO_HINDI -> {
                            if (currentWordRaw.isNotEmpty() && testText.endsWith(currentWordRaw)) {
                                testText = testText.dropLast(currentWordRaw.length)
                            }
                            testText += "$cand "
                        }
                        TypingMode.HINGLISH_TO_ENGLISH -> {
                            if (currentWordRaw.isNotEmpty() && testText.endsWith(currentWordRaw)) {
                                testText = testText.dropLast(currentWordRaw.length)
                            }
                            if (lastCommittedClauseEnglish.isNotEmpty() && testText.endsWith(lastCommittedClauseEnglish)) {
                                testText = testText.dropLast(lastCommittedClauseEnglish.length)
                            }
                            val nextCommitted = "$cand "
                            testText += nextCommitted
                            lastCommittedClauseEnglish = nextCommitted
                        }
                    }
                    currentWordRaw = ""
                    suggestions = emptyList()
                }
            },
            onCharPressed = { ch, isLetter ->
                lastCommittedGlideWord = ""
                if (!isLetter) {
                    currentWordRaw = ""
                    if (ch in listOf(".", "!", "?", ",")) {
                        clauseRawWords.clear()
                        lastCommittedClauseEnglish = ""
                    }
                    testText += UnicodeFontUtil.convert(ch, currentFontStyle)
                    suggestions = emptyList()
                } else if (typingMode == TypingMode.ENGLISH) {
                    currentWordRaw += ch
                    testText += UnicodeFontUtil.convert(ch, currentFontStyle)
                    refreshSuggestions(currentWordRaw)
                } else {
                    currentWordRaw += ch
                    testText += ch
                    refreshSuggestions(currentWordRaw)
                }
            },
            onGlideWordCommitted = { candidates ->
                val best = candidates.firstOrNull() ?: return@InteractiveRgbKeyboardPreview
                currentWordRaw = ""
                val formatted = if (typingMode == TypingMode.ENGLISH) UnicodeFontUtil.convert(best, currentFontStyle) else best
                val committed = "$formatted "
                testText += committed
                lastCommittedGlideWord = committed
                suggestions = candidates
            },
            onSpacePressed = {
                lastCommittedGlideWord = ""
                val word = currentWordRaw
                if (word.isEmpty() || !autoConvertOnSpace || typingMode == TypingMode.ENGLISH) {
                    testText += " "
                    currentWordRaw = ""
                    suggestions = emptyList()
                } else {
                    if (testText.endsWith(word)) {
                        testText = testText.dropLast(word.length)
                    }
                    when (typingMode) {
                        TypingMode.HINGLISH_TO_HINDI -> {
                            val hindi = HinglishTranslator.transliterateToHindi(word).primary
                            testText += "$hindi "
                        }
                        TypingMode.HINGLISH_TO_ENGLISH -> {
                            clauseRawWords.add(word)
                            val eng = HinglishTranslator.translateHinglishToEnglish(clauseRawWords.joinToString(" ")).primaryTranslation
                            if (lastCommittedClauseEnglish.isNotEmpty() && testText.endsWith(lastCommittedClauseEnglish)) {
                                testText = testText.dropLast(lastCommittedClauseEnglish.length)
                            }
                            val committed = "$eng "
                            testText += committed
                            lastCommittedClauseEnglish = committed
                        }
                        TypingMode.ENGLISH -> Unit
                    }
                    currentWordRaw = ""
                    suggestions = emptyList()
                }
            },
            onPunctuationPressed = { punct ->
                lastCommittedGlideWord = ""
                val word = currentWordRaw
                if (word.isNotEmpty() && autoConvertOnSpace && typingMode != TypingMode.ENGLISH) {
                    if (testText.endsWith(word)) {
                        testText = testText.dropLast(word.length)
                    }
                    when (typingMode) {
                        TypingMode.HINGLISH_TO_HINDI -> testText += HinglishTranslator.transliterateToHindi(word).primary + punct
                        TypingMode.HINGLISH_TO_ENGLISH -> {
                            clauseRawWords.add(word)
                            val eng = HinglishTranslator.translateHinglishToEnglish(clauseRawWords.joinToString(" ")).primaryTranslation
                            if (lastCommittedClauseEnglish.isNotEmpty() && testText.endsWith(lastCommittedClauseEnglish)) {
                                testText = testText.dropLast(lastCommittedClauseEnglish.length)
                            }
                            testText += eng + punct
                        }
                        TypingMode.ENGLISH -> Unit
                    }
                } else {
                    testText += punct
                }
                currentWordRaw = ""
                clauseRawWords.clear()
                lastCommittedClauseEnglish = ""
                suggestions = emptyList()
            },
            onBackspace = {
                lastCommittedGlideWord = ""
                if (currentWordRaw.isNotEmpty()) {
                    if (typingMode == TypingMode.ENGLISH) {
                        val dropCount = UnicodeFontUtil.convert(currentWordRaw.last().toString(), currentFontStyle).length
                        currentWordRaw = currentWordRaw.dropLast(1)
                        if (testText.length >= dropCount) testText = testText.dropLast(dropCount)
                        refreshSuggestions(currentWordRaw)
                    } else {
                        currentWordRaw = currentWordRaw.dropLast(1)
                        if (testText.isNotEmpty()) testText = testText.dropLast(1)
                        refreshSuggestions(currentWordRaw)
                    }
                } else {
                    clauseRawWords.clear()
                    lastCommittedClauseEnglish = ""
                    if (testText.isNotEmpty()) testText = testText.dropLast(1)
                }
            },
            onEnter = {
                lastCommittedGlideWord = ""
                val word = currentWordRaw
                if (word.isNotEmpty() && autoConvertOnSpace && typingMode != TypingMode.ENGLISH) {
                    if (testText.endsWith(word)) {
                        testText = testText.dropLast(word.length)
                    }
                    when (typingMode) {
                        TypingMode.HINGLISH_TO_HINDI -> testText += HinglishTranslator.transliterateToHindi(word).primary
                        TypingMode.HINGLISH_TO_ENGLISH -> {
                            clauseRawWords.add(word)
                            val eng = HinglishTranslator.translateHinglishToEnglish(clauseRawWords.joinToString(" ")).primaryTranslation
                            if (lastCommittedClauseEnglish.isNotEmpty() && testText.endsWith(lastCommittedClauseEnglish)) {
                                testText = testText.dropLast(lastCommittedClauseEnglish.length)
                            }
                            testText += eng
                        }
                        TypingMode.ENGLISH -> Unit
                    }
                }
                testText += "\n"
                currentWordRaw = ""
                clauseRawWords.clear()
                lastCommittedClauseEnglish = ""
                suggestions = emptyList()
            },
            onDirectTextInsert = { txt ->
                currentWordRaw = ""
                lastCommittedGlideWord = ""
                suggestions = emptyList()
                testText += txt
            },
            currentText = testText
        )
    }
}

@Composable
private fun AppSettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF1A1B24))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(text = title, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            Text(text = subtitle, fontSize = 10.sp, color = Color(0xFF8E93A6))
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = accentColor,
                uncheckedThumbColor = Color(0xFFB0B5C4),
                uncheckedTrackColor = Color(0xFF2B2E3D)
            )
        )
    }
}
