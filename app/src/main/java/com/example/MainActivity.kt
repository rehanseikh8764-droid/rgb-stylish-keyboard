package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.WindowManager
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
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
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
    val activity = context as? Activity

    var testTextValue by remember { mutableStateOf(TextFieldValue("")) }
    var typingMode by remember { mutableStateOf(KeyboardPrefs.getTypingMode(context)) }
    var currentThemeIndex by remember { mutableStateOf(KeyboardPrefs.getThemeIndex(context)) }
    var currentFontStyle by remember { mutableStateOf(KeyboardPrefs.getFontStyle(context)) }
    var glideTypingEnabled by remember { mutableStateOf(KeyboardPrefs.isGlideTypingEnabled(context)) }
    var autoSuggestionsEnabled by remember { mutableStateOf(KeyboardPrefs.isAutoSuggestionsEnabled(context)) }
    var autoConvertOnSpace by remember { mutableStateOf(KeyboardPrefs.isAutoConvert(context)) }
    var keyPopupEnabled by remember { mutableStateOf(KeyboardPrefs.isPopupEnabled(context)) }
    var reflectWaveEnabled by remember { mutableStateOf(KeyboardPrefs.isReflectWaveEnabled(context)) }
    var borderGlowMode by remember { mutableStateOf(KeyboardPrefs.getBorderGlowMode(context)) }
    var voiceLanguage by remember { mutableStateOf(KeyboardPrefs.getVoiceLanguage(context)) }

    var currentWordRaw by remember { mutableStateOf("") }
    val clauseRawWords = remember { mutableStateListOf<String>() }
    var lastCommittedClauseEnglish by remember { mutableStateOf("") }
    var lastCommittedGlideWord by remember { mutableStateOf("") }
    var previousCommittedWord by remember { mutableStateOf("") }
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
        colors = listOf(Color(0xFF0055FF), Color(0xFFFF0018), Color(0xFF00CC22), Color(0xFFFFD000))
    )

    fun refreshSuggestions(word: String) {
        suggestions = HinglishTranslator.suggestionsForTyping(
            currentWordRaw = word,
            clauseWords = clauseRawWords,
            typingMode = typingMode,
            autoSuggestionsEnabled = autoSuggestionsEnabled,
            previousCommittedWord = previousCommittedWord
        )
    }

    fun insertAtCursor(txt: String) {
        val t = testTextValue.text
        val start = testTextValue.selection.min.coerceIn(0, t.length)
        val end = testTextValue.selection.max.coerceIn(start, t.length)
        val nextText = t.substring(0, start) + txt + t.substring(end)
        testTextValue = TextFieldValue(
            text = nextText,
            selection = TextRange(start + txt.length)
        )
    }

    fun replaceBeforeCursor(expectedSuffix: String, replacement: String) {
        val t = testTextValue.text
        val cursor = testTextValue.selection.start.coerceIn(0, t.length)
        if (expectedSuffix.isNotEmpty() && cursor >= expectedSuffix.length && t.substring(cursor - expectedSuffix.length, cursor) == expectedSuffix) {
            val prefixStart = cursor - expectedSuffix.length
            val nextText = t.substring(0, prefixStart) + replacement + t.substring(cursor)
            testTextValue = TextFieldValue(
                text = nextText,
                selection = TextRange(prefixStart + replacement.length)
            )
        } else {
            insertAtCursor(replacement)
        }
    }

    fun deleteBeforeCursor(count: Int) {
        val t = testTextValue.text
        val start = testTextValue.selection.min.coerceIn(0, t.length)
        val end = testTextValue.selection.max.coerceIn(start, t.length)
        if (end > start) {
            val nextText = t.removeRange(start, end)
            testTextValue = TextFieldValue(text = nextText, selection = TextRange(start))
        } else if (start > 0) {
            val removeStart = (start - count).coerceAtLeast(0)
            val nextText = t.removeRange(removeStart, start)
            testTextValue = TextFieldValue(text = nextText, selection = TextRange(removeStart))
        }
    }

    fun moveCursorBySteps(dxSteps: Int, dySteps: Int) {
        val t = testTextValue.text
        if (t.isEmpty()) return
        currentWordRaw = ""
        lastCommittedGlideWord = ""
        clauseRawWords.clear()
        lastCommittedClauseEnglish = ""

        var pos = (testTextValue.selection.start + dxSteps).coerceIn(0, t.length)
        if (dySteps != 0) {
            val lines = t.split('\n')
            var lineIdx = 0
            var offsetInLine = pos
            var running = 0
            for (idx in lines.indices) {
                val len = lines[idx].length
                if (pos <= running + len) {
                    lineIdx = idx
                    offsetInLine = pos - running
                    break
                }
                running += len + 1
            }
            val targetLine = (lineIdx + dySteps).coerceIn(0, lines.lastIndex)
            var targetStart = 0
            for (idx in 0 until targetLine) {
                targetStart += lines[idx].length + 1
            }
            pos = (targetStart + offsetInLine.coerceAtMost(lines[targetLine].length)).coerceIn(0, t.length)
        }
        testTextValue = testTextValue.copy(selection = TextRange(pos))
    }

    fun startSpeechRecognition() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            voiceStatusText = "Speech recognizer unavailable"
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
                    voiceStatusText = "Tap Mic again (code $error)"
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
                        insertAtCursor("$output ")
                        previousCommittedWord = spoken.substringAfterLast(' ')
                        currentWordRaw = ""
                        clauseRawWords.clear()
                        lastCommittedClauseEnglish = ""
                        lastCommittedGlideWord = ""
                        refreshSuggestions("")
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
            voiceStatusText = "Mic unavailable"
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

    DisposableEffect(isListeningVoice, activity) {
        val win = activity?.window
        if (isListeningVoice) {
            win?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            win?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            win?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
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
                    title = "Tap Reflect Wave",
                    subtitle = "Deep Red → Blue → Green → Yellow wave across key borders",
                    checked = reflectWaveEnabled,
                    accentColor = activeTheme.accentColor
                ) {
                    reflectWaveEnabled = it
                    KeyboardPrefs.setReflectWaveEnabled(context, it)
                }

                Text("Key Border Always-On Color", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFC2C6D6))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (mode in BorderGlowMode.entries) {
                        val selected = mode == borderGlowMode
                        val chipColor = Color(mode.previewHex)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) chipColor else Color(0xFF1A1B24))
                                .border(0.8.dp, if (selected) chipColor else Color(0xFF2C2F3E), RoundedCornerShape(8.dp))
                                .clickable {
                                    borderGlowMode = mode
                                    KeyboardPrefs.setBorderGlowMode(context, mode)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                mode.label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected && mode == BorderGlowMode.DEEP_YELLOW) Color.Black else Color.White
                            )
                        }
                    }
                }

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
                    subtitle = "3-slot suggestions from 1st letter (p → please | people | problem)",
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

                // Voice Lang + Tap Wave Palette Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tap Wave Palette & Voice", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFC2C6D6))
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
                                color = if (selected && th.accentColor == Color(0xFFFFD000)) Color.Black else Color.White
                            )
                        }
                    }
                }
            }

            // Test Typing Input Box (supports Spacebar cursor drag & editing)
            OutlinedTextField(
                value = testTextValue,
                onValueChange = { testTextValue = it },
                placeholder = {
                    Text(
                        when (typingMode) {
                            TypingMode.HINGLISH_TO_HINDI -> "Try 'dog', 'cat', 'p' or drag Spacebar to move cursor..."
                            TypingMode.HINGLISH_TO_ENGLISH -> "Type Hinglish or drag Spacebar to edit cursor..."
                            TypingMode.ENGLISH -> "Type or Glide swipe (drag Spacebar for cursor)..."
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
                previousCommittedWord = ""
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
            reflectWaveEnabled = reflectWaveEnabled,
            onToggleReflectWave = {
                reflectWaveEnabled = it
                KeyboardPrefs.setReflectWaveEnabled(context, it)
            },
            borderGlowMode = borderGlowMode,
            onSelectBorderGlowMode = { mode ->
                borderGlowMode = mode
                KeyboardPrefs.setBorderGlowMode(context, mode)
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
                    val formatted = if (typingMode == TypingMode.ENGLISH) UnicodeFontUtil.convert(cand, currentFontStyle) else cand
                    val next = "$formatted "
                    replaceBeforeCursor(lastCommittedGlideWord, next)
                    lastCommittedGlideWord = next
                    previousCommittedWord = cand
                    refreshSuggestions("")
                } else {
                    when (typingMode) {
                        TypingMode.ENGLISH -> {
                            val styledPrefix = UnicodeFontUtil.convert(currentWordRaw, currentFontStyle)
                            replaceBeforeCursor(styledPrefix, UnicodeFontUtil.convert(cand, currentFontStyle) + " ")
                            previousCommittedWord = cand
                        }
                        TypingMode.HINGLISH_TO_HINDI -> {
                            replaceBeforeCursor(currentWordRaw, "$cand ")
                            previousCommittedWord = currentWordRaw
                        }
                        TypingMode.HINGLISH_TO_ENGLISH -> {
                            replaceBeforeCursor(currentWordRaw, "")
                            val nextCommitted = "$cand "
                            replaceBeforeCursor(lastCommittedClauseEnglish, nextCommitted)
                            lastCommittedClauseEnglish = nextCommitted
                            previousCommittedWord = cand
                        }
                    }
                    currentWordRaw = ""
                    refreshSuggestions("")
                }
            },
            onCharPressed = { ch, isLetter ->
                lastCommittedGlideWord = ""
                if (!isLetter) {
                    currentWordRaw = ""
                    if (ch in listOf(".", "!", "?", ",")) {
                        clauseRawWords.clear()
                        lastCommittedClauseEnglish = ""
                        previousCommittedWord = ""
                    }
                    insertAtCursor(UnicodeFontUtil.convert(ch, currentFontStyle))
                    suggestions = emptyList()
                } else if (typingMode == TypingMode.ENGLISH) {
                    currentWordRaw += ch
                    insertAtCursor(UnicodeFontUtil.convert(ch, currentFontStyle))
                    refreshSuggestions(currentWordRaw)
                } else {
                    currentWordRaw += ch
                    insertAtCursor(ch)
                    refreshSuggestions(currentWordRaw)
                }
            },
            onGlideWordCommitted = { candidates ->
                val best = candidates.firstOrNull() ?: return@InteractiveRgbKeyboardPreview
                currentWordRaw = ""
                val formatted = if (typingMode == TypingMode.ENGLISH) UnicodeFontUtil.convert(best, currentFontStyle) else best
                val committed = "$formatted "
                insertAtCursor(committed)
                lastCommittedGlideWord = committed
                previousCommittedWord = best
                suggestions = candidates
            },
            onSpacePressed = {
                lastCommittedGlideWord = ""
                val word = currentWordRaw
                if (word.isEmpty() || !autoConvertOnSpace || typingMode == TypingMode.ENGLISH) {
                    insertAtCursor(" ")
                    if (word.isNotEmpty()) previousCommittedWord = word
                    currentWordRaw = ""
                    refreshSuggestions("")
                } else {
                    when (typingMode) {
                        TypingMode.HINGLISH_TO_HINDI -> {
                            val hindi = HinglishTranslator.transliterateToHindi(word).primary
                            replaceBeforeCursor(word, "$hindi ")
                        }
                        TypingMode.HINGLISH_TO_ENGLISH -> {
                            replaceBeforeCursor(word, "")
                            clauseRawWords.add(word)
                            val eng = HinglishTranslator.translateHinglishToEnglish(clauseRawWords.joinToString(" ")).primaryTranslation
                            val committed = "$eng "
                            replaceBeforeCursor(lastCommittedClauseEnglish, committed)
                            lastCommittedClauseEnglish = committed
                        }
                        TypingMode.ENGLISH -> Unit
                    }
                    previousCommittedWord = word
                    currentWordRaw = ""
                    refreshSuggestions("")
                }
            },
            onMoveCursor = { dxSteps, dySteps ->
                moveCursorBySteps(dxSteps, dySteps)
            },
            onPunctuationPressed = { punct ->
                lastCommittedGlideWord = ""
                val word = currentWordRaw
                if (word.isNotEmpty() && autoConvertOnSpace && typingMode != TypingMode.ENGLISH) {
                    when (typingMode) {
                        TypingMode.HINGLISH_TO_HINDI -> {
                            replaceBeforeCursor(word, HinglishTranslator.transliterateToHindi(word).primary + punct)
                        }
                        TypingMode.HINGLISH_TO_ENGLISH -> {
                            replaceBeforeCursor(word, "")
                            clauseRawWords.add(word)
                            val eng = HinglishTranslator.translateHinglishToEnglish(clauseRawWords.joinToString(" ")).primaryTranslation
                            replaceBeforeCursor(lastCommittedClauseEnglish, eng + punct)
                        }
                        TypingMode.ENGLISH -> Unit
                    }
                } else {
                    insertAtCursor(punct)
                }
                currentWordRaw = ""
                clauseRawWords.clear()
                lastCommittedClauseEnglish = ""
                previousCommittedWord = ""
                suggestions = emptyList()
            },
            onBackspace = {
                lastCommittedGlideWord = ""
                if (currentWordRaw.isNotEmpty()) {
                    if (typingMode == TypingMode.ENGLISH) {
                        val dropCount = UnicodeFontUtil.convert(currentWordRaw.last().toString(), currentFontStyle).length
                        currentWordRaw = currentWordRaw.dropLast(1)
                        deleteBeforeCursor(dropCount)
                        refreshSuggestions(currentWordRaw)
                    } else {
                        currentWordRaw = currentWordRaw.dropLast(1)
                        deleteBeforeCursor(1)
                        refreshSuggestions(currentWordRaw)
                    }
                } else {
                    clauseRawWords.clear()
                    lastCommittedClauseEnglish = ""
                    deleteBeforeCursor(1)
                }
            },
            onEnter = {
                lastCommittedGlideWord = ""
                val word = currentWordRaw
                if (word.isNotEmpty() && autoConvertOnSpace && typingMode != TypingMode.ENGLISH) {
                    when (typingMode) {
                        TypingMode.HINGLISH_TO_HINDI -> {
                            replaceBeforeCursor(word, HinglishTranslator.transliterateToHindi(word).primary)
                        }
                        TypingMode.HINGLISH_TO_ENGLISH -> {
                            replaceBeforeCursor(word, "")
                            clauseRawWords.add(word)
                            val eng = HinglishTranslator.translateHinglishToEnglish(clauseRawWords.joinToString(" ")).primaryTranslation
                            replaceBeforeCursor(lastCommittedClauseEnglish, eng)
                        }
                        TypingMode.ENGLISH -> Unit
                    }
                }
                insertAtCursor("\n")
                currentWordRaw = ""
                clauseRawWords.clear()
                lastCommittedClauseEnglish = ""
                previousCommittedWord = ""
                suggestions = emptyList()
            },
            onDirectTextInsert = { txt ->
                currentWordRaw = ""
                lastCommittedGlideWord = ""
                suggestions = emptyList()
                insertAtCursor(txt)
            },
            currentText = testTextValue.text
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
