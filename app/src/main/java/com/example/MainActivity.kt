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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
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
    var autoConvertOnSpace by remember { mutableStateOf(KeyboardPrefs.isAutoConvert(context)) }
    var voiceLanguage by remember { mutableStateOf(KeyboardPrefs.getVoiceLanguage(context)) }

    // Live Hinglish composing state for the in-app preview
    var currentWordRaw by remember { mutableStateOf("") }
    val clauseRawWords = remember { mutableStateListOf<String>() }
    var lastCommittedClauseEnglish by remember { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }

    // Voice typing state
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
        suggestions = when (typingMode) {
            TypingMode.HINGLISH_TO_HINDI -> {
                if (word.isEmpty()) emptyList()
                else HinglishTranslator.transliterateToHindi(word).alternatives.take(3)
            }
            TypingMode.HINGLISH_TO_ENGLISH -> {
                val combined = (clauseRawWords + word).filter { it.isNotBlank() }.joinToString(" ")
                if (combined.isEmpty()) emptyList()
                else HinglishTranslator.translateHinglishToEnglish(combined).suggestions.take(3)
            }
            TypingMode.ENGLISH -> emptyList()
        }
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
                    isListeningVoice = true
                    voiceStatusText = null
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    isListeningVoice = false
                }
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
        if (granted) {
            startSpeechRecognition()
        } else {
            voiceStatusText = "Mic permission denied"
        }
    }

    LaunchedEffect(requestMicOnStart) {
        if (requestMicOnStart && !hasMicPermission) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                activeRecognizer?.destroy()
            } catch (_: Exception) {
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
    ) {
        // Scrollable Setup + Settings + Test Input Area
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, gradientBrush, RoundedCornerShape(14.dp))
                    .background(Color(0xFF161720), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Keyboard,
                        contentDescription = "Keyboard Icon",
                        tint = activeTheme.accentColor,
                        modifier = Modifier.size(32.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "RGB Neon Font Keyboard",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Tap keys: Blue → Red → Green glow • Hinglish ↔ Hindi/English",
                            fontSize = 11.5.sp,
                            color = Color(0xFF9EA2B0)
                        )
                    }
                }
            }

            // Setup & Mic Buttons Row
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

            // Keyboard Settings Card (Hinglish->Hindi, Hinglish->English, Themes, Voice)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF15161F))
                    .border(1.dp, Color(0xFF262938), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Typing & Translation Settings",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                // Typing Mode 3-Way Selector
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
                                    if (selected) 1.5.dp else 1.dp,
                                    if (selected) activeTheme.accentColor else Color(0xFF2C2F3E),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    typingMode = mode
                                    KeyboardPrefs.setTypingMode(context, mode)
                                    currentWordRaw = ""
                                    clauseRawWords.clear()
                                    lastCommittedClauseEnglish = ""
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

                // Auto-Convert + Voice Lang Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF1A1B24))
                            .clickable {
                                autoConvertOnSpace = !autoConvertOnSpace
                                KeyboardPrefs.setAutoConvert(context, autoConvertOnSpace)
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Auto-Convert Space", fontSize = 11.5.sp, color = Color.White, modifier = Modifier.weight(1f))
                        Text(
                            if (autoConvertOnSpace) "ON" else "OFF",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (autoConvertOnSpace) Color(0xFF00FF66) else Color(0xFF8E93A6)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF1A1B24))
                            .clickable {
                                voiceLanguage = if (voiceLanguage == "hi-IN") "en-IN" else "hi-IN"
                                KeyboardPrefs.setVoiceLanguage(context, voiceLanguage)
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Voice: ${if (voiceLanguage == "hi-IN") "हिंदी" else "EN"}",
                            fontSize = 11.5.sp,
                            color = activeTheme.accentColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // RGB Themes Strip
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
                                .border(1.dp, if (selected) th.accentColor else Color(0xFF2C2F3E), RoundedCornerShape(8.dp))
                                .clickable {
                                    currentThemeIndex = i
                                    KeyboardPrefs.setThemeIndex(context, i)
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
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
                            TypingMode.HINGLISH_TO_HINDI -> "Hinglish type karo (e.g. 'kya hal hai') → हिंदी mein badlega..."
                            TypingMode.HINGLISH_TO_ENGLISH -> "Hinglish type karo (e.g. 'kya kar rahe ho') → Pure English..."
                            TypingMode.ENGLISH -> "Type with stylish fonts (open ⊞ → 𝐀 for Bold fonts) or tap 🎤..."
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

        // Bottom-Docked Interactive RGB Keyboard (Strict 312dp height matching Screenshot 1 & 2)
        InteractiveRgbKeyboardPreview(
            typingMode = typingMode,
            onSelectTypingMode = { mode ->
                typingMode = mode
                KeyboardPrefs.setTypingMode(context, mode)
                currentWordRaw = ""
                clauseRawWords.clear()
                lastCommittedClauseEnglish = ""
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
            autoConvertOnSpace = autoConvertOnSpace,
            onToggleAutoConvert = { enabled ->
                autoConvertOnSpace = enabled
                KeyboardPrefs.setAutoConvert(context, enabled)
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
                when (typingMode) {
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
                    TypingMode.ENGLISH -> Unit
                }
                currentWordRaw = ""
                suggestions = emptyList()
            },
            onCharPressed = { ch, isLetter ->
                if (typingMode == TypingMode.ENGLISH || !isLetter) {
                    if (!isLetter) {
                        currentWordRaw = ""
                        if (ch in listOf(".", "!", "?", ",")) {
                            clauseRawWords.clear()
                            lastCommittedClauseEnglish = ""
                        }
                    }
                    testText += UnicodeFontUtil.convert(ch, currentFontStyle)
                    suggestions = emptyList()
                } else {
                    currentWordRaw += ch
                    testText += ch
                    refreshSuggestions(currentWordRaw)
                }
            },
            onSpacePressed = {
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
                val word = currentWordRaw
                if (word.isNotEmpty() && autoConvertOnSpace && typingMode != TypingMode.ENGLISH) {
                    if (testText.endsWith(word)) {
                        testText = testText.dropLast(word.length)
                    }
                    when (typingMode) {
                        TypingMode.HINGLISH_TO_HINDI -> {
                            testText += HinglishTranslator.transliterateToHindi(word).primary + punct
                        }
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
                if (currentWordRaw.isNotEmpty()) {
                    currentWordRaw = currentWordRaw.dropLast(1)
                    if (testText.isNotEmpty()) testText = testText.dropLast(1)
                    refreshSuggestions(currentWordRaw)
                } else {
                    clauseRawWords.clear()
                    lastCommittedClauseEnglish = ""
                    if (testText.isNotEmpty()) testText = testText.dropLast(1)
                }
            },
            onEnter = {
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
                suggestions = emptyList()
                testText += txt
            },
            currentText = testText
        )
    }
}
