package com.example

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.provider.MediaStore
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
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.MyApplicationTheme
import kotlin.math.PI
import kotlin.math.sin

class MainActivity : ComponentActivity() {
    private var incomingIntentSignal by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent, fromOnCreate = true)
        val requestMicOnStart = intent?.getBooleanExtra("request_mic_permission", false) == true
        val requestTreeOnStart = intent?.getBooleanExtra("request_screenshot_tree", false) == true
        setContent {
            MyApplicationTheme(darkTheme = true) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF0E0F14)
                ) {
                    KeyboardMainScreen(
                        requestMicOnStart = requestMicOnStart,
                        requestScreenshotTreeOnStart = requestTreeOnStart,
                        incomingIntentSignal = incomingIntentSignal
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent, fromOnCreate = false)
        incomingIntentSignal++
    }

    private fun handleIncomingIntent(intent: Intent?, fromOnCreate: Boolean) {
        if (intent == null) return
        val imageUris = ScreenshotClipboardHelper.extractImageUrisFromIntent(intent)
        if (imageUris.isNotEmpty()) {
            for (u in imageUris) {
                ScreenshotClipboardHelper.cachePickedImageAsScreenshot(this, u, "Screenshot")
            }
            if (!fromOnCreate) {
                intent.removeExtra("request_screenshot_tree")
            }
        }
    }
}

@Composable
fun KeyboardMainScreen(
    requestMicOnStart: Boolean = false,
    requestScreenshotTreeOnStart: Boolean = false,
    incomingIntentSignal: Int = 0
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current

    var testTextValue by remember { mutableStateOf(TextFieldValue("")) }
    var selectedSettingsCategory by remember { mutableStateOf(SettingsCategory.GENERAL) }

    var typingMode by remember { mutableStateOf(KeyboardPrefs.getTypingMode(context)) }
    var currentThemeIndex by remember { mutableStateOf(KeyboardPrefs.getThemeIndex(context)) }
    var currentFontStyle by remember { mutableStateOf(KeyboardPrefs.getFontStyle(context)) }
    var glideTypingEnabled by remember { mutableStateOf(KeyboardPrefs.isGlideTypingEnabled(context)) }
    var autoSuggestionsEnabled by remember { mutableStateOf(KeyboardPrefs.isAutoSuggestionsEnabled(context)) }
    var autoConvertOnSpace by remember { mutableStateOf(KeyboardPrefs.isAutoConvert(context)) }
    var keyPopupEnabled by remember { mutableStateOf(KeyboardPrefs.isPopupEnabled(context)) }
    var reflectWaveEnabled by remember { mutableStateOf(KeyboardPrefs.isReflectWaveEnabled(context)) }
    var borderGlowMode by remember { mutableStateOf(KeyboardPrefs.getBorderGlowMode(context)) }
    var keySoundEnabled by remember { mutableStateOf(KeyboardPrefs.isKeySoundEnabled(context)) }
    var keyVibrationEnabled by remember { mutableStateOf(KeyboardPrefs.isKeyVibrationEnabled(context)) }
    var voiceLanguage by remember { mutableStateOf(KeyboardPrefs.getVoiceLanguage(context)) }
    var numberRowEnabled by remember { mutableStateOf(KeyboardPrefs.isNumberRowEnabled(context)) }
    var keyboardSize by remember { mutableStateOf(KeyboardPrefs.getKeyboardSize(context)) }
    var oneHandedMode by remember { mutableStateOf(KeyboardPrefs.getOneHandedMode(context)) }
    var rgbEnabled by remember { mutableStateOf(KeyboardPrefs.isRgbEnabled(context)) }
    var appearance by remember { mutableStateOf(KeyboardPrefs.getAppearance(context)) }
    var spellCheckWaveEnabled by remember { mutableStateOf(KeyboardPrefs.isSpellCheckWaveEnabled(context)) }

    var recentScreenshotUri by remember { mutableStateOf(KeyboardPrefs.getRecentScreenshotUri(context)) }
    var hasAutoScreenshot by remember { mutableStateOf(KeyboardPrefs.hasScreenshotTreeUri(context)) }
    val uploadedScreenshots = remember { mutableStateListOf<Pair<String, Bitmap?>>() }
    var uploadStatusBadge by remember { mutableStateOf<String?>(null) }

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

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val cachedUri = ScreenshotClipboardHelper.cachePickedImageAsScreenshot(context, uri, "Screenshot")
            if (cachedUri != null) {
                recentScreenshotUri = cachedUri.toString()
                uploadStatusBadge = "Screenshot ready on top bar"
            }
        }
    }

    val screenshotTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            KeyboardPrefs.addScreenshotTreeUri(context, treeUri.toString())
            hasAutoScreenshot = true
            ScreenshotClipboardHelper.syncFromSafScreenshotTrees(context, onFirstGrant = true)
            recentScreenshotUri = KeyboardPrefs.getRecentScreenshotUri(context)
            uploadStatusBadge = "Auto-screenshot capture enabled"
        }
    }

    fun launchAutoScreenshotFolderPicker() {
        val initialUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            DocumentsContract.buildDocumentUri(
                "com.android.externalstorage.documents",
                "primary:Pictures/Screenshots"
            )
        } else {
            null
        }
        try {
            screenshotTreeLauncher.launch(initialUri)
        } catch (_: Exception) {
            screenshotTreeLauncher.launch(null)
        }
    }

    LaunchedEffect(incomingIntentSignal) {
        val curIntent = activity?.intent
        if (curIntent?.getBooleanExtra("request_screenshot_tree", false) == true) {
            curIntent.removeExtra("request_screenshot_tree")
            launchAutoScreenshotFolderPicker()
        } else if (curIntent?.getBooleanExtra("request_mic_permission", false) == true && !hasMicPermission) {
            curIntent.removeExtra("request_mic_permission")
            // handled below if needed
        }
        recentScreenshotUri = KeyboardPrefs.getRecentScreenshotUri(context)
    }

    LaunchedEffect(requestScreenshotTreeOnStart) {
        if (requestScreenshotTreeOnStart) {
            activity?.intent?.removeExtra("request_screenshot_tree")
            launchAutoScreenshotFolderPicker()
        }
    }

    // Sync primary clip, SAF Screenshots folder, shared prefs & Android 14+ ScreenCaptureCallback immediately on any screenshot
    DisposableEffect(lifecycleOwner, context, activity) {
        val mainHandler = Handler(Looper.getMainLooper())
        val syncClipAndRefresh: () -> Unit = {
            ScreenshotClipboardHelper.syncAllScreenshotSources(context)
            recentScreenshotUri = KeyboardPrefs.getRecentScreenshotUri(context)
            hasAutoScreenshot = KeyboardPrefs.hasScreenshotTreeUri(context)
        }
        val scheduleRetries: () -> Unit = {
            mainHandler.post(syncClipAndRefresh)
            mainHandler.postDelayed(syncClipAndRefresh, 250L)
            mainHandler.postDelayed(syncClipAndRefresh, 700L)
            mainHandler.postDelayed(syncClipAndRefresh, 1400L)
            mainHandler.postDelayed(syncClipAndRefresh, 2200L)
            mainHandler.postDelayed(syncClipAndRefresh, 3200L)
            mainHandler.postDelayed(syncClipAndRefresh, 4500L)
        }

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scheduleRetries()
                rgbEnabled = KeyboardPrefs.isRgbEnabled(context)
                reflectWaveEnabled = KeyboardPrefs.isReflectWaveEnabled(context)
                borderGlowMode = KeyboardPrefs.getBorderGlowMode(context)
                appearance = KeyboardPrefs.getAppearance(context)
                spellCheckWaveEnabled = KeyboardPrefs.isSpellCheckWaveEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
            scheduleRetries()
        }
        try {
            cm?.addPrimaryClipChangedListener(clipListener)
        } catch (_: Exception) {
        }

        val mediaObs = object : ContentObserver(mainHandler) {
            override fun onChange(selfChange: Boolean) {
                onChange(selfChange, null)
            }

            override fun onChange(selfChange: Boolean, uri: Uri?) {
                super.onChange(selfChange, uri)
                scheduleRetries()
            }
        }
        try {
            context.contentResolver.registerContentObserver(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                true,
                mediaObs
            )
        } catch (_: Exception) {
        }

        val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            mainHandler.post {
                recentScreenshotUri = KeyboardPrefs.getRecentScreenshotUri(context)
                hasAutoScreenshot = KeyboardPrefs.hasScreenshotTreeUri(context)
                rgbEnabled = KeyboardPrefs.isRgbEnabled(context)
                reflectWaveEnabled = KeyboardPrefs.isReflectWaveEnabled(context)
                borderGlowMode = KeyboardPrefs.getBorderGlowMode(context)
                appearance = KeyboardPrefs.getAppearance(context)
                spellCheckWaveEnabled = KeyboardPrefs.isSpellCheckWaveEnabled(context)
            }
        }
        KeyboardPrefs.prefs(context).registerOnSharedPreferenceChangeListener(prefsListener)

        var screenCaptureCb: Activity.ScreenCaptureCallback? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && activity != null) {
            val cb = Activity.ScreenCaptureCallback {
                scheduleRetries()
            }
            screenCaptureCb = cb
            try {
                activity.registerScreenCaptureCallback(context.mainExecutor, cb)
            } catch (_: Exception) {
            }
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mainHandler.removeCallbacksAndMessages(null)
            KeyboardPrefs.prefs(context).unregisterOnSharedPreferenceChangeListener(prefsListener)
            try {
                context.contentResolver.unregisterContentObserver(mediaObs)
            } catch (_: Exception) {
            }
            try {
                cm?.removePrimaryClipChangedListener(clipListener)
            } catch (_: Exception) {
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && activity != null && screenCaptureCb != null) {
                try {
                    activity.unregisterScreenCaptureCallback(screenCaptureCb)
                } catch (_: Exception) {
                }
            }
        }
    }

    fun refreshSuggestions(word: String) {
        suggestions = HinglishTranslator.suggestionsForTyping(
            currentWordRaw = word,
            clauseWords = clauseRawWords,
            typingMode = typingMode,
            autoSuggestionsEnabled = autoSuggestionsEnabled,
            previousCommittedWord = previousCommittedWord,
            learnedWords = KeyboardPrefs.getLearnedWordsRanked(context),
            learnedBigrams = KeyboardPrefs.getLearnedBigrams(context)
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
                override fun onEndOfSpeech() {
                    isListeningVoice = false
                    voiceStatusText = null
                }
                override fun onError(error: Int) {
                    isListeningVoice = false
                    voiceStatusText = null
                }
                override fun onResults(results: Bundle?) {
                    isListeningVoice = false
                    voiceStatusText = null
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()
                    if (!spoken.isNullOrEmpty()) {
                        val output = when (typingMode) {
                            TypingMode.ENGLISH -> UnicodeFontUtil.convert(spoken, currentFontStyle)
                            TypingMode.HINGLISH_TO_HINDI -> spoken
                            TypingMode.HINGLISH_TO_ENGLISH -> HinglishTranslator.translateHinglishToEnglish(spoken).primaryTranslation
                        }
                        insertAtCursor("$output ")
                        for (tok in spoken.split(" ")) {
                            if (tok.length >= 2) {
                                KeyboardPrefs.recordLearnedWord(context, tok, previousCommittedWord)
                                previousCommittedWord = tok
                            }
                        }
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
        } catch (_: Exception) {
            isListeningVoice = false
            voiceStatusText = null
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
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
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
                        .border(1.dp, gradientBrush, RoundedCornerShape(14.dp))
                        .background(Color(0xFF161720), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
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
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "RGB Neon Font Keyboard",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "24 Stylish Fonts • All Symbols • Glide Swipe • Hinglish",
                                fontSize = 11.sp,
                                color = Color(0xFF9EA2B0),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                        Text("1. Enable", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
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
                        Text("2. Select", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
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
                            .weight(0.95f)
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

                // Categorized Professional Keyboard Settings Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF15161F))
                        .border(0.8.dp, Color(0xFF262938), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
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
                        Text(
                            text = selectedSettingsCategory.title,
                            fontSize = 10.5.sp,
                            color = Color(0xFF8E93A6)
                        )
                    }

                    // Clean 4-Tab Category Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (cat in SettingsCategory.entries) {
                            val selected = cat == selectedSettingsCategory
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (selected) activeTheme.accentColor else Color(0xFF1D1F2C))
                                    .border(
                                        0.8.dp,
                                        if (selected) activeTheme.accentColor else Color(0xFF2C3042),
                                        RoundedCornerShape(9.dp)
                                    )
                                    .clickable { selectedSettingsCategory = cat }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = cat.shortLabel,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected && KeyboardThemes.isLightAccent(activeTheme.accentInt)) Color(0xFF081420) else Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = Color(0xFF242736), thickness = 0.7.dp)

                    when (selectedSettingsCategory) {
                        SettingsCategory.GENERAL -> {
                            Text("Typing Mode", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFC2C6D6))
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
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) activeTheme.accentColor else Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = mode.subtitle,
                                            fontSize = 8.5.sp,
                                            color = Color(0xFF8E93A6),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            AppSettingSwitchRow(
                                title = "Auto-Convert Hinglish on Space",
                                subtitle = "Instant hinglish → हिंदी / English conversion",
                                checked = autoConvertOnSpace,
                                accentColor = activeTheme.accentColor
                            ) {
                                autoConvertOnSpace = it
                                KeyboardPrefs.setAutoConvert(context, it)
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF1A1B24))
                                    .clickable {
                                        voiceLanguage = if (voiceLanguage == "hi-IN") "en-IN" else "hi-IN"
                                        KeyboardPrefs.setVoiceLanguage(context, voiceLanguage)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Voice Typing Language", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                    Text("Tap to switch English (India) / Hindi", fontSize = 10.sp, color = Color(0xFF8E93A6))
                                }
                                Text(
                                    text = if (voiceLanguage == "hi-IN") "हिन्दी (hi-IN)" else "English (en-IN)",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = activeTheme.accentColor
                                )
                            }
                        }

                        SettingsCategory.TYPING -> {
                            AppSettingSwitchRow(
                                title = "Red Spell-Check Wave",
                                subtitle = "Underline misspelled words only",
                                checked = spellCheckWaveEnabled,
                                accentColor = activeTheme.accentColor
                            ) {
                                spellCheckWaveEnabled = it
                                KeyboardPrefs.setSpellCheckWaveEnabled(context, it)
                            }

                            AppSettingSwitchRow(
                                title = "Glide Typing (Swipe)",
                                subtitle = "Accurate start-to-end swipe across keys",
                                checked = glideTypingEnabled,
                                accentColor = activeTheme.accentColor
                            ) {
                                glideTypingEnabled = it
                                KeyboardPrefs.setGlideTypingEnabled(context, it)
                            }

                            AppSettingSwitchRow(
                                title = "Auto-Suggestions Bar",
                                subtitle = "Scrollable predictions & learned words on top bar",
                                checked = autoSuggestionsEnabled,
                                accentColor = activeTheme.accentColor
                            ) {
                                autoSuggestionsEnabled = it
                                KeyboardPrefs.setAutoSuggestionsEnabled(context, it)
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

                            AppSettingSwitchRow(
                                title = "Key Tap Sound",
                                subtitle = "Play click sound on keyboard taps",
                                checked = keySoundEnabled,
                                accentColor = activeTheme.accentColor
                            ) {
                                keySoundEnabled = it
                                KeyboardPrefs.setKeySoundEnabled(context, it)
                            }

                            AppSettingSwitchRow(
                                title = "Key Tap Vibration",
                                subtitle = "Haptic feedback on keyboard taps",
                                checked = keyVibrationEnabled,
                                accentColor = activeTheme.accentColor
                            ) {
                                keyVibrationEnabled = it
                                KeyboardPrefs.setKeyVibrationEnabled(context, it)
                            }
                        }

                        SettingsCategory.RGB_GLOW -> {
                            AppSettingSwitchRow(
                                title = "RGB Lighting",
                                subtitle = "Turn typing ocean-wave lighting ON or OFF",
                                checked = rgbEnabled,
                                accentColor = activeTheme.accentColor
                            ) {
                                rgbEnabled = it
                                KeyboardPrefs.setRgbEnabled(context, it)
                                if (it && !reflectWaveEnabled) {
                                    reflectWaveEnabled = true
                                    KeyboardPrefs.setReflectWaveEnabled(context, true)
                                }
                            }

                            Text("Keyboard Background Mode", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFC2C6D6))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                for (ap in KeyboardAppearance.entries) {
                                    val selected = ap == appearance
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(if (selected) activeTheme.accentColor else Color(0xFF1A1B24))
                                            .border(0.8.dp, if (selected) activeTheme.accentColor else Color(0xFF2C2F3E), RoundedCornerShape(9.dp))
                                            .clickable {
                                                appearance = ap
                                                KeyboardPrefs.setAppearance(context, ap)
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${ap.label} Mode",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected && KeyboardThemes.isLightAccent(activeTheme.accentInt)) Color(0xFF081420) else Color.White
                                        )
                                    }
                                }
                            }

                            AppSettingSwitchRow(
                                title = "Tap Reflect Wave",
                                subtitle = "Deep Red → Blue → Green → Yellow wave across key borders",
                                checked = rgbEnabled && reflectWaveEnabled,
                                accentColor = activeTheme.accentColor
                            ) {
                                reflectWaveEnabled = it
                                KeyboardPrefs.setReflectWaveEnabled(context, it)
                                if (it && !rgbEnabled) {
                                    rgbEnabled = true
                                    KeyboardPrefs.setRgbEnabled(context, true)
                                }
                            }

                            Text("Tap Wave Palette", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFC2C6D6))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val isWaveOff = !reflectWaveEnabled || !rgbEnabled
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isWaveOff) Color(0xFF2B2E3D) else Color(0xFF1A1B24))
                                        .border(0.8.dp, if (isWaveOff) activeTheme.accentColor else Color(0xFF2C2F3E), RoundedCornerShape(8.dp))
                                        .clickable {
                                            reflectWaveEnabled = false
                                            KeyboardPrefs.setReflectWaveEnabled(context, false)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        "Off",
                                        fontSize = 11.sp,
                                        fontWeight = if (isWaveOff) FontWeight.Bold else FontWeight.Normal,
                                        color = Color.White
                                    )
                                }
                                for (i in KeyboardThemes.all.indices) {
                                    val th = KeyboardThemes.all[i]
                                    val selected = !isWaveOff && i == currentThemeIndex
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (selected) th.accentColor else Color(0xFF1A1B24))
                                            .border(0.8.dp, if (selected) th.accentColor else Color(0xFF2C2F3E), RoundedCornerShape(8.dp))
                                            .clickable {
                                                currentThemeIndex = i
                                                KeyboardPrefs.setThemeIndex(context, i)
                                                if (!reflectWaveEnabled) {
                                                    reflectWaveEnabled = true
                                                    KeyboardPrefs.setReflectWaveEnabled(context, true)
                                                }
                                                if (!rgbEnabled) {
                                                    rgbEnabled = true
                                                    KeyboardPrefs.setRgbEnabled(context, true)
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            th.name,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selected && KeyboardThemes.isLightAccent(th.accentInt)) Color(0xFF081420) else Color.White
                                        )
                                    }
                                }
                            }

                            Text("Always-On Key Border Glow", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFC2C6D6))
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
                                            color = if (selected && KeyboardThemes.isLightAccent(chipColor.toArgb())) Color(0xFF081420) else Color.White
                                        )
                                    }
                                }
                            }
                        }

                        SettingsCategory.LAYOUT -> {
                            AppSettingSwitchRow(
                                title = "Dedicated Number Row (1–0)",
                                subtitle = "Always show top 1–0 row above letters",
                                checked = numberRowEnabled,
                                accentColor = activeTheme.accentColor
                            ) {
                                numberRowEnabled = it
                                KeyboardPrefs.setNumberRowEnabled(context, it)
                            }

                            Text("Keyboard Size", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFC2C6D6))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                for (sz in KeyboardSize.entries) {
                                    val selected = sz == keyboardSize
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (selected) activeTheme.accentColor else Color(0xFF1A1B24))
                                            .border(0.8.dp, if (selected) activeTheme.accentColor else Color(0xFF2C2F3E), RoundedCornerShape(8.dp))
                                            .clickable {
                                                keyboardSize = sz
                                                KeyboardPrefs.setKeyboardSize(context, sz)
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            sz.label,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected && KeyboardThemes.isLightAccent(activeTheme.accentInt)) Color(0xFF081420) else Color.White
                                        )
                                    }
                                }
                            }

                            Text("One-Handed Mode", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFC2C6D6))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                for (oh in OneHandedMode.entries) {
                                    val selected = oh == oneHandedMode
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (selected) activeTheme.accentColor else Color(0xFF1A1B24))
                                            .border(0.8.dp, if (selected) activeTheme.accentColor else Color(0xFF2C2F3E), RoundedCornerShape(8.dp))
                                            .clickable {
                                                oneHandedMode = oh
                                                KeyboardPrefs.setOneHandedMode(context, oh)
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            oh.label,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected && KeyboardThemes.isLightAccent(activeTheme.accentInt)) Color(0xFF081420) else Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Test Typing & Screenshot Upload Area
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF13141C))
                        .border(0.8.dp, Color(0xFF2B2D3A), RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = uploadStatusBadge ?: "Test Area",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (uploadStatusBadge != null) activeTheme.accentColor else Color(0xFFB5BAC9),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (hasAutoScreenshot) Color(0xFF132D24) else Color(0xFF1D2030))
                                .border(
                                    0.7.dp,
                                    if (hasAutoScreenshot) Color(0xFF00CC66) else activeTheme.accentColor,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { launchAutoScreenshotFolderPicker() }
                                .padding(horizontal = 7.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (hasAutoScreenshot) "Auto ✓" else "+ Auto Shot",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (hasAutoScreenshot) Color(0xFF00FF88) else Color.White
                            )
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1D2030))
                                .border(0.7.dp, Color(0xFF32374E), RoundedCornerShape(8.dp))
                                .clickable {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .padding(horizontal = 7.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Pick Screenshot", tint = Color(0xFF00E5FF), modifier = Modifier.size(13.dp))
                            Text("Pick", fontSize = 10.sp, color = Color.White)
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1D2030))
                                .border(0.7.dp, activeTheme.accentColor.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                .clickable {
                                    val sampleBmp = createSampleScreenshotBitmap(activeTheme.accentInt)
                                    val saved = ScreenshotClipboardHelper.saveBitmapAsScreenshot(context, sampleBmp, "Screenshot")
                                    sampleBmp.recycle()
                                    if (saved != null) {
                                        recentScreenshotUri = saved.toString()
                                        uploadStatusBadge = "Screenshot captured — tap top bar pill"
                                    }
                                }
                                .padding(horizontal = 7.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "Test Screenshot", tint = activeTheme.accentColor, modifier = Modifier.size(13.dp))
                            Text("Test", fontSize = 10.sp, color = Color.White)
                        }
                        if (testTextValue.text.isNotEmpty() || uploadedScreenshots.isNotEmpty()) {
                            Text(
                                text = "Clear",
                                fontSize = 10.5.sp,
                                color = Color(0xFFFF5252),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clickable {
                                        testTextValue = TextFieldValue("")
                                        uploadedScreenshots.clear()
                                        uploadStatusBadge = null
                                        currentWordRaw = ""
                                        clauseRawWords.clear()
                                        lastCommittedClauseEnglish = ""
                                        lastCommittedGlideWord = ""
                                        previousCommittedWord = ""
                                        suggestions = emptyList()
                                    }
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (uploadedScreenshots.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uploadedScreenshots.forEachIndexed { idx, (_, bmp) ->
                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.dp, activeTheme.accentColor, RoundedCornerShape(8.dp))
                                        .background(Color(0xFF1A1D28))
                                ) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Uploaded Screenshot",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(3.dp)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xAA000000))
                                            .clickable { uploadedScreenshots.removeAt(idx) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(11.dp))
                                    }
                                }
                            }
                        }
                    }

                    var testTextLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
                    val testBoxBg = if (appearance == KeyboardAppearance.WHITE) Color(0xFFFFFFFF) else Color(0xFF0E1017)
                    val testBoxTextColor = if (appearance == KeyboardAppearance.WHITE) Color(0xFF14161F) else Color.White
                    val testBoxPlaceholderColor = if (appearance == KeyboardAppearance.WHITE) Color(0xFF7B8296) else Color(0xFF6E7280)
                    val testBoxBorder = if (appearance == KeyboardAppearance.WHITE) Color(0xFFC8CEDB) else activeTheme.accentColor.copy(alpha = 0.7f)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 78.dp, max = 128.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(testBoxBg)
                            .border(1.dp, testBoxBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        if (testTextValue.text.isEmpty()) {
                            Text(
                                text = "Type or swipe here (e.g. A-F-T-A-B, Bha) to test RGB Keyboard...",
                                color = testBoxPlaceholderColor,
                                fontSize = 13.sp
                            )
                        }
                        BasicTextField(
                            value = testTextValue,
                            onValueChange = { nextVal ->
                                val cursorOnlyMoved = nextVal.text == testTextValue.text && nextVal.selection != testTextValue.selection
                                testTextValue = nextVal
                                if (cursorOnlyMoved) {
                                    currentWordRaw = ""
                                    clauseRawWords.clear()
                                    lastCommittedClauseEnglish = ""
                                    lastCommittedGlideWord = ""
                                    val before = nextVal.text.substring(0, nextVal.selection.start.coerceIn(0, nextVal.text.length))
                                    previousCommittedWord = before.trimEnd().substringAfterLast(' ', "")
                                    refreshSuggestions("")
                                }
                            },
                            textStyle = TextStyle(
                                color = testBoxTextColor,
                                fontSize = 16.sp,
                                lineHeight = 28.sp,
                                fontWeight = FontWeight.Normal
                            ),
                            cursorBrush = SolidColor(activeTheme.accentColor),
                            onTextLayout = { testTextLayout = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .testTag("test_typing_input")
                                .drawBehind {
                                    val layout = testTextLayout ?: return@drawBehind
                                    val rawText = testTextValue.text
                                    if (!spellCheckWaveEnabled || rawText.isEmpty()) return@drawBehind
                                    if (typingMode == TypingMode.HINGLISH_TO_HINDI) return@drawBehind

                                    val learnedWords = KeyboardPrefs.getLearnedWordsRanked(context)
                                    val wordRegex = Regex("\\S+")
                                    val wavelength = 6.2.dp.toPx()
                                    val amplitude = 2.0.dp.toPx()
                                    val waveStroke = 1.65.dp.toPx()
                                    val waveOffsetY = 3.6.dp.toPx()
                                    val stepPx = 1.5.dp.toPx().coerceAtLeast(2f)

                                    for (match in wordRegex.findAll(rawText)) {
                                        if (HinglishTranslator.isKnownValidWord(match.value, learnedWords)) continue
                                        val wStart = match.range.first
                                        val wEndExclusive = (match.range.last + 1).coerceAtMost(rawText.length)
                                        if (wStart >= wEndExclusive) continue
                                        if (currentWordRaw.isNotEmpty() && wEndExclusive == rawText.length) continue

                                        val firstLine = layout.getLineForOffset(wStart)
                                        val lastLine = layout.getLineForOffset((wEndExclusive - 1).coerceAtLeast(wStart))
                                        for (line in firstLine..lastLine) {
                                            val segStart = maxOf(wStart, layout.getLineStart(line))
                                            val segEnd = minOf(wEndExclusive, layout.getLineEnd(line, visibleEnd = true))
                                            if (segEnd <= segStart) continue

                                            var minLeft = Float.MAX_VALUE
                                            var maxRight = 0f
                                            for (idx in segStart until segEnd) {
                                                val box = layout.getBoundingBox(idx)
                                                if (box.width > 0f || box.left > 0f) {
                                                    if (box.left < minLeft) minLeft = box.left
                                                    if (box.right > maxRight) maxRight = box.right
                                                }
                                            }
                                            if (minLeft == Float.MAX_VALUE || maxRight <= minLeft) continue

                                            val baseY = (layout.getLineBaseline(line) + waveOffsetY)
                                                .coerceAtMost(layout.getLineBottom(line) - amplitude - 0.5f)
                                            val path = Path()
                                            var x = minLeft
                                            path.moveTo(x, baseY)
                                            while (x < maxRight) {
                                                x = (x + stepPx).coerceAtMost(maxRight)
                                                val angle = ((x - minLeft) / wavelength) * 2.0 * PI
                                                val y = baseY - (sin(angle) * amplitude).toFloat()
                                                path.lineTo(x, y)
                                            }
                                            drawPath(
                                                path = path,
                                                color = Color(0xFFFF0018),
                                                style = Stroke(
                                                    width = waveStroke,
                                                    cap = StrokeCap.Round,
                                                    join = StrokeJoin.Round
                                                )
                                            )
                                        }
                                    }
                                }
                        )
                    }
                }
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
                rgbEnabled = rgbEnabled,
                onToggleRgbEnabled = {
                    rgbEnabled = it
                    KeyboardPrefs.setRgbEnabled(context, it)
                    if (it && !reflectWaveEnabled) {
                        reflectWaveEnabled = true
                        KeyboardPrefs.setReflectWaveEnabled(context, true)
                    }
                },
                appearance = appearance,
                onSelectAppearance = {
                    appearance = it
                    KeyboardPrefs.setAppearance(context, it)
                },
                spellCheckWaveEnabled = spellCheckWaveEnabled,
                onToggleSpellCheckWave = {
                    spellCheckWaveEnabled = it
                    KeyboardPrefs.setSpellCheckWaveEnabled(context, it)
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
                keySoundEnabled = keySoundEnabled,
                onToggleKeySound = {
                    keySoundEnabled = it
                    KeyboardPrefs.setKeySoundEnabled(context, it)
                },
                keyVibrationEnabled = keyVibrationEnabled,
                onToggleKeyVibration = {
                    keyVibrationEnabled = it
                    KeyboardPrefs.setKeyVibrationEnabled(context, it)
                },
                voiceLanguage = voiceLanguage,
                onToggleVoiceLanguage = {
                    voiceLanguage = if (voiceLanguage == "hi-IN") "en-IN" else "hi-IN"
                    KeyboardPrefs.setVoiceLanguage(context, voiceLanguage)
                },
                numberRowEnabled = numberRowEnabled,
                onToggleNumberRow = {
                    numberRowEnabled = it
                    KeyboardPrefs.setNumberRowEnabled(context, it)
                },
                keyboardSize = keyboardSize,
                onSelectKeyboardSize = { size ->
                    keyboardSize = size
                    KeyboardPrefs.setKeyboardSize(context, size)
                },
                oneHandedMode = oneHandedMode,
                onSelectOneHandedMode = { mode ->
                    oneHandedMode = mode
                    KeyboardPrefs.setOneHandedMode(context, mode)
                },
                isListeningVoice = isListeningVoice,
                voiceStatusText = voiceStatusText,
                onMicClick = {
                    if (hasMicPermission) {
                        if (isListeningVoice) {
                            activeRecognizer?.stopListening()
                            isListeningVoice = false
                            voiceStatusText = null
                        } else {
                            startSpeechRecognition()
                        }
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                suggestions = suggestions,
                onClearSuggestions = {
                    suggestions = emptyList()
                    currentWordRaw = ""
                },
                onPickSuggestion = { cand ->
                    if (lastCommittedGlideWord.isNotEmpty() && currentWordRaw.isEmpty()) {
                        val formatted = if (typingMode == TypingMode.ENGLISH) UnicodeFontUtil.convert(cand, currentFontStyle) else cand
                        val next = "$formatted "
                        replaceBeforeCursor(lastCommittedGlideWord, next)
                        KeyboardPrefs.recordLearnedWord(context, cand, previousCommittedWord)
                        lastCommittedGlideWord = next
                        previousCommittedWord = cand
                        refreshSuggestions("")
                    } else {
                        when (typingMode) {
                            TypingMode.ENGLISH -> {
                                val styledPrefix = UnicodeFontUtil.convert(currentWordRaw, currentFontStyle)
                                replaceBeforeCursor(styledPrefix, UnicodeFontUtil.convert(cand, currentFontStyle) + " ")
                                KeyboardPrefs.recordLearnedWord(context, cand, previousCommittedWord)
                                previousCommittedWord = cand
                            }
                            TypingMode.HINGLISH_TO_HINDI -> {
                                replaceBeforeCursor(currentWordRaw, "$cand ")
                                KeyboardPrefs.recordLearnedWord(context, cand, previousCommittedWord)
                                if (currentWordRaw.length >= 2) KeyboardPrefs.recordLearnedWord(context, currentWordRaw, previousCommittedWord)
                                previousCommittedWord = currentWordRaw.ifEmpty { cand }
                            }
                            TypingMode.HINGLISH_TO_ENGLISH -> {
                                replaceBeforeCursor(currentWordRaw, "")
                                val nextCommitted = "$cand "
                                replaceBeforeCursor(lastCommittedClauseEnglish, nextCommitted)
                                KeyboardPrefs.recordLearnedWord(context, cand, previousCommittedWord)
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
                    KeyboardPrefs.recordLearnedWord(context, best, previousCommittedWord)
                    lastCommittedGlideWord = committed
                    previousCommittedWord = best
                    suggestions = candidates
                },
                onSpacePressed = {
                    lastCommittedGlideWord = ""
                    val word = currentWordRaw
                    if (word.isEmpty() || !autoConvertOnSpace || typingMode == TypingMode.ENGLISH) {
                        insertAtCursor(" ")
                        if (word.isNotEmpty()) {
                            if (KeyboardPrefs.isLearnableWord(word)) {
                                KeyboardPrefs.recordLearnedWord(context, word, previousCommittedWord)
                            }
                            previousCommittedWord = word
                        }
                        currentWordRaw = ""
                        refreshSuggestions("")
                    } else {
                        when (typingMode) {
                            TypingMode.HINGLISH_TO_HINDI -> {
                                val hindi = HinglishTranslator.transliterateToHindi(word).primary
                                replaceBeforeCursor(word, "$hindi ")
                                KeyboardPrefs.recordLearnedWord(context, hindi, previousCommittedWord)
                                KeyboardPrefs.recordLearnedWord(context, word, previousCommittedWord)
                            }
                            TypingMode.HINGLISH_TO_ENGLISH -> {
                                replaceBeforeCursor(word, "")
                                clauseRawWords.add(word)
                                val eng = HinglishTranslator.translateHinglishToEnglish(clauseRawWords.joinToString(" ")).primaryTranslation
                                val committed = "$eng "
                                replaceBeforeCursor(lastCommittedClauseEnglish, committed)
                                KeyboardPrefs.recordLearnedWord(context, word, previousCommittedWord)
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
                onSelectAll = {
                    val len = testTextValue.text.length
                    testTextValue = testTextValue.copy(selection = TextRange(0, len))
                },
                onPunctuationPressed = { punct ->
                    lastCommittedGlideWord = ""
                    val word = currentWordRaw
                    if (word.isNotEmpty() && autoConvertOnSpace && typingMode != TypingMode.ENGLISH) {
                        when (typingMode) {
                            TypingMode.HINGLISH_TO_HINDI -> {
                                val hindi = HinglishTranslator.transliterateToHindi(word).primary
                                replaceBeforeCursor(word, hindi + punct)
                                KeyboardPrefs.recordLearnedWord(context, hindi, previousCommittedWord)
                                KeyboardPrefs.recordLearnedWord(context, word, previousCommittedWord)
                            }
                            TypingMode.HINGLISH_TO_ENGLISH -> {
                                replaceBeforeCursor(word, "")
                                clauseRawWords.add(word)
                                val eng = HinglishTranslator.translateHinglishToEnglish(clauseRawWords.joinToString(" ")).primaryTranslation
                                replaceBeforeCursor(lastCommittedClauseEnglish, eng + punct)
                                KeyboardPrefs.recordLearnedWord(context, word, previousCommittedWord)
                            }
                            TypingMode.ENGLISH -> Unit
                        }
                    } else {
                        if (KeyboardPrefs.isLearnableWord(word)) {
                            KeyboardPrefs.recordLearnedWord(context, word, previousCommittedWord)
                        }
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
                                val hindi = HinglishTranslator.transliterateToHindi(word).primary
                                replaceBeforeCursor(word, hindi)
                                KeyboardPrefs.recordLearnedWord(context, hindi, previousCommittedWord)
                                KeyboardPrefs.recordLearnedWord(context, word, previousCommittedWord)
                            }
                            TypingMode.HINGLISH_TO_ENGLISH -> {
                                replaceBeforeCursor(word, "")
                                clauseRawWords.add(word)
                                val eng = HinglishTranslator.translateHinglishToEnglish(clauseRawWords.joinToString(" ")).primaryTranslation
                                replaceBeforeCursor(lastCommittedClauseEnglish, eng)
                                KeyboardPrefs.recordLearnedWord(context, word, previousCommittedWord)
                            }
                            TypingMode.ENGLISH -> Unit
                        }
                    } else if (KeyboardPrefs.isLearnableWord(word)) {
                        KeyboardPrefs.recordLearnedWord(context, word, previousCommittedWord)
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
                currentText = testTextValue.text,
                recentScreenshotUri = recentScreenshotUri,
                onDismissScreenshot = {
                    KeyboardPrefs.clearRecentScreenshot(context)
                    recentScreenshotUri = null
                    uploadStatusBadge = null
                },
                onUploadScreenshot = { uriStr ->
                    val thumb = ScreenshotClipboardHelper.loadThumbnail(context, uriStr, 260)
                    uploadedScreenshots.add(0, uriStr to thumb)
                    try {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newUri(context.contentResolver, "Screenshot", android.net.Uri.parse(uriStr)))
                    } catch (_: Exception) {
                    }
                    KeyboardPrefs.clearRecentScreenshot(context)
                    recentScreenshotUri = null
                    uploadStatusBadge = "Screenshot uploaded to Test Area"
                },
                hasAutoScreenshotAccess = hasAutoScreenshot,
                onRequestAutoScreenshotAccess = { launchAutoScreenshotFolderPicker() }
            )
        }
    }
}

private fun createSampleScreenshotBitmap(accentInt: Int): Bitmap {
    val w = 360
    val h = 220
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, w.toFloat(), h.toFloat(),
            intArrayOf(0xFF0E101A.toInt(), 0xFF191D2E.toInt(), 0xFF121521.toInt()),
            null,
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
        color = accentInt
    }
    canvas.drawRoundRect(RectF(8f, 8f, w - 8f, h - 8f), 18f, 18f, borderPaint)

    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF202538.toInt() }
    canvas.drawRoundRect(RectF(24f, 30f, w - 24f, 96f), 14f, 14f, cardPaint)
    canvas.drawRoundRect(RectF(24f, 114f, w - 90f, 160f), 12f, 12f, cardPaint)

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textSize = 24f
        isFakeBoldText = true
    }
    canvas.drawText("RGB SCREENSHOT", 42f, 70f, textPaint)

    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentInt
        textSize = 16f
        isFakeBoldText = true
    }
    canvas.drawText("Tap pill to upload", 42f, 144f, subPaint)
    return bmp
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
