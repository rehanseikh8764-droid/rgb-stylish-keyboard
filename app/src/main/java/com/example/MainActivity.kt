package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.ui.theme.MyApplicationTheme
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme(darkTheme = true) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF0E0F14)
                ) {
                    MainScreen()
                }
            }
        }
    }
}

private data class PreviewTheme(
    val name: String,
    val accent: Color,
    val waveColors: List<Color>
)

private data class ActiveRgbWave(
    val id: Long,
    val center: Offset,
    val startTimeNanos: Long,
    val colors: List<Color>
)

@Composable
fun MainScreen() {
    val context = LocalContext.current
    var testText by remember { mutableStateOf("") }
    var currentThemeIndex by remember { mutableStateOf(0) }
    var currentFontStyle by remember { mutableStateOf(FontStyle.NORMAL) }
    var isUppercase by remember { mutableStateOf(false) }
    var isSymbolsMode by remember { mutableStateOf(false) }

    val themes = remember {
        listOf(
            PreviewTheme(
                name = "Rainbow Wave",
                accent = Color(0xFF00E5FF),
                waveColors = listOf(
                    Color(0xFFFF2A6D),
                    Color(0xFFFF7A00),
                    Color(0xFFFFE600),
                    Color(0xFF00FF87),
                    Color(0xFF00E5FF),
                    Color(0xFF3D5AFE),
                    Color(0xFFB5179E)
                )
            ),
            PreviewTheme(
                name = "Neon Pink",
                accent = Color(0xFFFF2A6D),
                waveColors = listOf(
                    Color(0xFFFF2A6D),
                    Color(0xFFFF5CA8),
                    Color(0xFFFF99CC),
                    Color(0xFFD500F9),
                    Color(0xFFAA00FF)
                )
            ),
            PreviewTheme(
                name = "Cyber Blue",
                accent = Color(0xFF00E5FF),
                waveColors = listOf(
                    Color(0xFF00E5FF),
                    Color(0xFF29B6F6),
                    Color(0xFF00B0FF),
                    Color(0xFF00FFCC),
                    Color(0xFF3D5AFE)
                )
            ),
            PreviewTheme(
                name = "Gold",
                accent = Color(0xFFFFD740),
                waveColors = listOf(
                    Color(0xFFFFD740),
                    Color(0xFFFFAB00),
                    Color(0xFFFFE57F),
                    Color(0xFFFF9100),
                    Color(0xFFFFD740)
                )
            ),
            PreviewTheme(
                name = "Matrix Green",
                accent = Color(0xFF00FF87),
                waveColors = listOf(
                    Color(0xFF00FF87),
                    Color(0xFF69F0AE),
                    Color(0xFF00E676),
                    Color(0xFFB9F6CA),
                    Color(0xFF00C853)
                )
            )
        )
    }

    val activeTheme = themes[currentThemeIndex]
    val gradientBrush = Brush.linearGradient(
        colors = listOf(Color(0xFFFF0055), Color(0xFF00FFFF), Color(0xFF00FF66))
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
    ) {
        // Top Setup + Live Test Area
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Compact App Header Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, gradientBrush, RoundedCornerShape(16.dp))
                    .background(Color(0xFF161720), RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Keyboard,
                        contentDescription = "Keyboard Icon",
                        tint = Color(0xFF00FFFF),
                        modifier = Modifier.size(36.dp)
                    )
                    Column {
                        Text(
                            text = "RGB Neon Font Keyboard",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Tap keys below to preview live RGB border waves",
                            fontSize = 12.sp,
                            color = Color(0xFF9EA2B0)
                        )
                    }
                }
            }

            // Setup Action Buttons Side-by-Side for compact ergonomic layout
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("enable_keyboard_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF28152B)),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = Color(0xFFFF0055),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "1. Enable IME",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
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
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF00FFFF),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "2. Select IME",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            }

            // Test Typing Box
            OutlinedTextField(
                value = testText,
                onValueChange = { testText = it },
                placeholder = {
                    Text(
                        "Type with stylish fonts using the RGB keyboard below...",
                        color = Color(0xFF6E7280),
                        fontSize = 13.sp
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp, max = 140.dp)
                    .testTag("test_typing_input"),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = activeTheme.accent,
                    unfocusedBorderColor = Color(0xFF2B2D3A),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedContainerColor = Color(0xFF13141C),
                    unfocusedContainerColor = Color(0xFF13141C)
                )
            )
        }

        // Bottom-Docked Interactive RGB Keyboard (Strict 275dp height, Desh Keyboard Shockwave Borders)
        InteractiveRgbKeyboardPreview(
            activeTheme = activeTheme,
            themes = themes,
            currentThemeIndex = currentThemeIndex,
            onSelectTheme = { currentThemeIndex = it },
            currentFontStyle = currentFontStyle,
            onSelectFontStyle = { currentFontStyle = it },
            isUppercase = isUppercase,
            onToggleUppercase = { isUppercase = !isUppercase },
            isSymbolsMode = isSymbolsMode,
            onToggleSymbols = { isSymbolsMode = !isSymbolsMode },
            onCommitText = { textToAdd ->
                val converted = if (!isSymbolsMode && textToAdd.length == 1 && textToAdd[0] in 'a'..'z' || (textToAdd.length == 1 && textToAdd[0] in 'A'..'Z')) {
                    UnicodeFontUtil.convert(textToAdd, currentFontStyle)
                } else {
                    UnicodeFontUtil.convert(textToAdd, currentFontStyle)
                }
                testText += converted
            },
            onBackspace = {
                if (testText.isNotEmpty()) {
                    testText = testText.dropLast(1)
                }
            },
            onEnter = { testText += "\n" },
            currentText = testText
        )
    }
}

@Composable
private fun InteractiveRgbKeyboardPreview(
    activeTheme: PreviewTheme,
    themes: List<PreviewTheme>,
    currentThemeIndex: Int,
    onSelectTheme: (Int) -> Unit,
    currentFontStyle: FontStyle,
    onSelectFontStyle: (FontStyle) -> Unit,
    isUppercase: Boolean,
    onToggleUppercase: () -> Unit,
    isSymbolsMode: Boolean,
    onToggleSymbols: () -> Unit,
    onCommitText: (String) -> Unit,
    onBackspace: () -> Unit,
    onEnter: () -> Unit,
    currentText: String
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val keyRects = remember { mutableStateMapOf<String, Rect>() }
    var keyboardCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val waves = remember { mutableStateListOf<ActiveRgbWave>() }
    var frameTimeNanos by remember { mutableStateOf(0L) }
    var nextWaveId by remember { mutableStateOf(0L) }

    var pressedKeyLabel by remember { mutableStateOf<String?>(null) }
    var pressedKeyRect by remember { mutableStateOf<Rect?>(null) }

    var isClipboardMode by remember { mutableStateOf(false) }
    var copyLabel by remember { mutableStateOf("✂ Copy") }
    val clipHistory = remember { mutableStateListOf<String>() }

    val waveDurationNanos = 1_250_000_000L
    val bandWidthPx = with(density) { 275.dp.toPx() }
    val cornerRadiusPx = with(density) { 8.dp.toPx() }
    val borderStrokePx = with(density) { 1.45.dp.toPx() }
    val glowStrokePx = with(density) { 2.9.dp.toPx() }

    fun syncClipboardHistory() {
        try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clip = cm?.primaryClip
            if (clip != null && clip.itemCount > 0) {
                val txt = clip.getItemAt(0).coerceToText(context)?.toString()?.trim()
                if (!txt.isNullOrEmpty()) {
                    clipHistory.remove(txt)
                    clipHistory.add(0, txt)
                }
            }
        } catch (_: Exception) {
        }
    }

    LaunchedEffect(Unit) {
        syncClipboardHistory()
    }

    LaunchedEffect(copyLabel) {
        if (copyLabel != "✂ Copy") {
            kotlinx.coroutines.delay(1000)
            copyLabel = "✂ Copy"
        }
    }

    LaunchedEffect(waves.size) {
        while (waves.isNotEmpty()) {
            withFrameNanos { now ->
                frameTimeNanos = now
                waves.removeAll { now - it.startTimeNanos >= waveDurationNanos }
            }
        }
    }

    fun spawnWave(center: Offset, colors: List<Color> = activeTheme.waveColors) {
        val now = System.nanoTime()
        frameTimeNanos = now
        waves.add(ActiveRgbWave(nextWaveId++, center, now, colors))
        if (waves.size > 10) {
            waves.removeAt(0)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(312.dp)
            .background(Color(0xFF0B0B0F))
            .onGloballyPositioned { keyboardCoords = it }
            .padding(horizontal = 4.dp, vertical = 5.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // 1. Font & Theme Selector Bar (38dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (style in FontStyle.values()) {
                    val isSelected = style == currentFontStyle
                    Box(
                        modifier = Modifier
                            .height(30.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isSelected) activeTheme.accent else Color(0xFF1A1B22))
                            .border(
                                1.dp,
                                if (isSelected) activeTheme.accent else Color(0xFF2B2D3A),
                                RoundedCornerShape(6.dp)
                            )
                            .clickable {
                                onSelectFontStyle(style)
                                keyboardCoords?.size?.let { s ->
                                    spawnWave(Offset(s.width / 2f, s.height * 0.65f))
                                }
                            }
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = style.displayName,
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) Color.Black else Color.White
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(20.dp)
                        .background(Color(0xFF2E303D))
                )

                for (i in themes.indices) {
                    val th = themes[i]
                    val isSelected = i == currentThemeIndex
                    Box(
                        modifier = Modifier
                            .height(30.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isSelected) th.accent else Color(0xFF1A1B22))
                            .border(
                                1.dp,
                                if (isSelected) th.accent else Color(0xFF2B2D3A),
                                RoundedCornerShape(6.dp)
                            )
                            .clickable {
                                onSelectTheme(i)
                                keyboardCoords?.size?.let { s ->
                                    spawnWave(Offset(s.width / 2f, s.height * 0.65f), th.waveColors)
                                }
                            }
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = th.name,
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) Color.Black else Color.White
                        )
                    }
                }
            }

            // 2. Utility Bar: Fixed [📋 Clipboard] & [✂ Copy] + Quick Emoji Strip (34dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isClipboardMode) activeTheme.accent else Color(0xFF1A1B22))
                        .border(
                            1.dp,
                            if (isClipboardMode) activeTheme.accent else Color(0xFF2B2D3A),
                            RoundedCornerShape(6.dp)
                        )
                        .clickable {
                            syncClipboardHistory()
                            isClipboardMode = !isClipboardMode
                        }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "📋", fontSize = 14.sp)
                }

                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF1A1B22))
                        .border(1.dp, Color(0xFF2B2D3A), RoundedCornerShape(6.dp))
                        .clickable {
                            if (currentText.isNotEmpty()) {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("RGB Keyboard", currentText))
                                clipHistory.remove(currentText.trim())
                                clipHistory.add(0, currentText.trim())
                                copyLabel = "Copied!"
                            } else {
                                copyLabel = "Empty"
                            }
                        }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = copyLabel, fontSize = 11.sp, color = Color.White)
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val quickEmojis = listOf("😀", "😂", "❤️", "🙏", "😍", "🥰", "🤣", "👍", "😭", "😁", "🔥", "✨", "🙌", "😎", "🥳")
                    for (em in quickEmojis) {
                        Box(
                            modifier = Modifier
                                .width(34.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    onCommitText(em)
                                    keyboardCoords?.size?.let { s ->
                                        spawnWave(Offset(s.width / 2f, 50f))
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = em, fontSize = 17.sp)
                        }
                    }
                }
            }

            if (isClipboardMode) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF14151B))
                                .border(1.dp, Color(0xFF282A36), RoundedCornerShape(8.dp))
                                .clickable {
                                    syncClipboardHistory()
                                    clipHistory.firstOrNull()?.let { onCommitText(it) }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("📋 Paste Latest", fontSize = 12.sp, color = activeTheme.accent)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF14151B))
                                .border(1.dp, Color(0xFF282A36), RoundedCornerShape(8.dp))
                                .clickable { clipHistory.clear() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("🗑 Clear", fontSize = 12.sp, color = Color.White)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (clipHistory.isEmpty()) {
                            Text(
                                text = "Clipboard is empty. Copy text using '✂ Copy' above.",
                                fontSize = 12.sp,
                                color = Color(0xFF8A8D9A),
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            for (item in clipHistory) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF1A1B22))
                                        .border(1.dp, Color(0xFF282A36), RoundedCornerShape(8.dp))
                                        .clickable { onCommitText(item) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(text = item, fontSize = 13.sp, color = Color.White, maxLines = 2)
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF14151B))
                            .border(1.dp, activeTheme.accent, RoundedCornerShape(8.dp))
                            .clickable { isClipboardMode = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("⌨ Back to Keyboard", fontSize = 13.sp, color = activeTheme.accent)
                    }
                }
            } else {

            // 3. Key Row 1 (q-p with subtle 1-0 hints) — 46dp
            val row1 = if (isSymbolsMode) listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
            else if (isUppercase) listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P")
            else listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
            val hints = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (i in row1.indices) {
                    val k = row1[i]
                    KeyboardKeyCap(
                        keyId = "r1_$i",
                        label = k,
                        hint = if (!isSymbolsMode) hints[i] else null,
                        modifier = Modifier.weight(1f),
                        keyboardCoordsProvider = { keyboardCoords },
                        onBoundsChanged = { id, rect -> keyRects[id] = rect },
                        onPressDown = { rect ->
                            pressedKeyLabel = k
                            pressedKeyRect = rect
                            spawnWave(rect.center)
                        },
                        onPressRelease = { committed ->
                            pressedKeyLabel = null
                            pressedKeyRect = null
                            if (committed) onCommitText(k)
                        }
                    )
                }
            }

            // 4. Key Row 2 (a-l) — 46dp
            val row2 = if (isSymbolsMode) listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/")
            else if (isUppercase) listOf("A", "S", "D", "F", "G", "H", "J", "K", "L")
            else listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = if (isSymbolsMode) 0.dp else 14.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (i in row2.indices) {
                    val k = row2[i]
                    KeyboardKeyCap(
                        keyId = "r2_$i",
                        label = k,
                        hint = null,
                        modifier = Modifier.weight(1f),
                        keyboardCoordsProvider = { keyboardCoords },
                        onBoundsChanged = { id, rect -> keyRects[id] = rect },
                        onPressDown = { rect ->
                            pressedKeyLabel = k
                            pressedKeyRect = rect
                            spawnWave(rect.center)
                        },
                        onPressRelease = { committed ->
                            pressedKeyLabel = null
                            pressedKeyRect = null
                            if (committed) onCommitText(k)
                        }
                    )
                }
            }

            // 5. Key Row 3 (Shift, z-m, Backspace) — 46dp
            val row3Letters = if (isSymbolsMode) listOf("*", "\"", "'", ":", ";", "!", "?", ",")
            else if (isUppercase) listOf("Z", "X", "C", "V", "B", "N", "M")
            else listOf("z", "x", "c", "v", "b", "n", "m")

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                KeyboardKeyCap(
                    keyId = "r3_shift",
                    label = if (isUppercase) "⇧" else "⬆",
                    hint = null,
                    bgColor = Color(0xFF14151B),
                    modifier = Modifier.weight(1.35f),
                    keyboardCoordsProvider = { keyboardCoords },
                    onBoundsChanged = { id, rect -> keyRects[id] = rect },
                    onPressDown = { rect ->
                        pressedKeyRect = rect
                        spawnWave(rect.center)
                    },
                    onPressRelease = { committed ->
                        pressedKeyRect = null
                        if (committed) onToggleUppercase()
                    }
                )

                for (i in row3Letters.indices) {
                    val k = row3Letters[i]
                    KeyboardKeyCap(
                        keyId = "r3_$i",
                        label = k,
                        hint = null,
                        modifier = Modifier.weight(1f),
                        keyboardCoordsProvider = { keyboardCoords },
                        onBoundsChanged = { id, rect -> keyRects[id] = rect },
                        onPressDown = { rect ->
                            pressedKeyLabel = k
                            pressedKeyRect = rect
                            spawnWave(rect.center)
                        },
                        onPressRelease = { committed ->
                            pressedKeyLabel = null
                            pressedKeyRect = null
                            if (committed) onCommitText(k)
                        }
                    )
                }

                KeyboardKeyCap(
                    keyId = "r3_del",
                    label = "⌫",
                    hint = null,
                    bgColor = Color(0xFF14151B),
                    modifier = Modifier.weight(1.35f),
                    keyboardCoordsProvider = { keyboardCoords },
                    onBoundsChanged = { id, rect -> keyRects[id] = rect },
                    onPressDown = { rect ->
                        pressedKeyRect = rect
                        spawnWave(rect.center)
                    },
                    onPressRelease = { committed ->
                        pressedKeyRect = null
                        if (committed) onBackspace()
                    }
                )
            }

            // 6. Key Row 4 (?123, Emoji, Space, Period, Enter) — 46dp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                KeyboardKeyCap(
                    keyId = "r4_sym",
                    label = if (isSymbolsMode) "ABC" else "?123",
                    hint = null,
                    fontSizeSp = 13,
                    bgColor = Color(0xFF14151B),
                    modifier = Modifier.weight(1.3f),
                    keyboardCoordsProvider = { keyboardCoords },
                    onBoundsChanged = { id, rect -> keyRects[id] = rect },
                    onPressDown = { rect ->
                        pressedKeyRect = rect
                        spawnWave(rect.center)
                    },
                    onPressRelease = { committed ->
                        pressedKeyRect = null
                        if (committed) onToggleSymbols()
                    }
                )

                KeyboardKeyCap(
                    keyId = "r4_emoji",
                    label = "😀",
                    hint = null,
                    fontSizeSp = 15,
                    bgColor = Color(0xFF14151B),
                    modifier = Modifier.weight(1f),
                    keyboardCoordsProvider = { keyboardCoords },
                    onBoundsChanged = { id, rect -> keyRects[id] = rect },
                    onPressDown = { rect ->
                        pressedKeyRect = rect
                        spawnWave(rect.center)
                    },
                    onPressRelease = { committed ->
                        pressedKeyRect = null
                        if (committed) onCommitText("😀")
                    }
                )

                KeyboardKeyCap(
                    keyId = "r4_space",
                    label = "RGB Keyboard",
                    hint = null,
                    fontSizeSp = 12,
                    textColor = Color(0xFF9A9DAA),
                    modifier = Modifier.weight(4.2f),
                    keyboardCoordsProvider = { keyboardCoords },
                    onBoundsChanged = { id, rect -> keyRects[id] = rect },
                    onPressDown = { rect ->
                        pressedKeyRect = rect
                        spawnWave(rect.center)
                    },
                    onPressRelease = { committed ->
                        pressedKeyRect = null
                        if (committed) onCommitText(" ")
                    }
                )

                KeyboardKeyCap(
                    keyId = "r4_dot",
                    label = ".",
                    hint = null,
                    fontSizeSp = 18,
                    bgColor = Color(0xFF14151B),
                    modifier = Modifier.weight(1f),
                    keyboardCoordsProvider = { keyboardCoords },
                    onBoundsChanged = { id, rect -> keyRects[id] = rect },
                    onPressDown = { rect ->
                        pressedKeyRect = rect
                        spawnWave(rect.center)
                    },
                    onPressRelease = { committed ->
                        pressedKeyRect = null
                        if (committed) onCommitText(".")
                    }
                )

                KeyboardKeyCap(
                    keyId = "r4_enter",
                    label = "⏎",
                    hint = null,
                    fontSizeSp = 18,
                    bgColor = Color(0xFF14151B),
                    textColor = activeTheme.accent,
                    modifier = Modifier.weight(1.5f),
                    keyboardCoordsProvider = { keyboardCoords },
                    onBoundsChanged = { id, rect -> keyRects[id] = rect },
                    onPressDown = { rect ->
                        pressedKeyRect = rect
                        spawnWave(rect.center)
                    },
                    onPressRelease = { committed ->
                        pressedKeyRect = null
                        if (committed) onEnter()
                    }
                )
            }
            }
        }

        // Radial RGB Border Shockwave Overlay drawn ONLY along key borders & corners
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(5f)
        ) {
            val now = frameTimeNanos
            val maxDist = hypot(size.width, size.height) * 1.05f
            val rects = keyRects.values.toList()

            for (wave in waves) {
                val elapsed = (now - wave.startTimeNanos).coerceAtLeast(0L).toFloat()
                if (elapsed >= waveDurationNanos) continue
                val progress = (elapsed / waveDurationNanos.toFloat()).coerceIn(0f, 1f)
                val eased = 1f - (1f - progress).pow(1.75f)
                val frontRadius = eased * maxDist
                val outerRadius = (frontRadius + bandWidthPx * 0.5f).coerceAtLeast(2f)
                val innerRadius = (frontRadius - bandWidthPx * 0.65f).coerceAtLeast(0f)

                val alphaFactor = if (progress < 0.25f) 1f else (1f - ((progress - 0.25f) / 0.75f)).coerceIn(0f, 1f)
                val startStop = (innerRadius / outerRadius).coerceIn(0f, 0.90f)
                val span = (1f - startStop).coerceAtLeast(0.10f)

                val colorStops = mutableListOf<Pair<Float, Color>>()
                colorStops.add(startStop to Color.Transparent)
                val n = wave.colors.size
                for (i in 0 until n) {
                    val t = (i + 0.5f) / n.toFloat()
                    val stop = (startStop + t * span * 0.92f).coerceIn(startStop, 0.99f)
                    colorStops.add(stop to wave.colors[i])
                }
                colorStops.add(1f to Color.Transparent)

                val borderBrush = Brush.radialGradient(
                    colorStops = colorStops.toTypedArray(),
                    center = wave.center,
                    radius = outerRadius
                )

                for (r in rects) {
                    drawRoundRect(
                        brush = borderBrush,
                        topLeft = r.topLeft,
                        size = Size(r.width, r.height),
                        cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                        alpha = alphaFactor * 0.21f,
                        style = Stroke(width = glowStrokePx)
                    )
                    drawRoundRect(
                        brush = borderBrush,
                        topLeft = r.topLeft,
                        size = Size(r.width, r.height),
                        cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                        alpha = alphaFactor * 0.85f,
                        style = Stroke(width = borderStrokePx)
                    )
                }
            }

            pressedKeyRect?.let { r ->
                drawRoundRect(
                    color = activeTheme.accent,
                    topLeft = r.topLeft,
                    size = Size(r.width, r.height),
                    cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                    alpha = 0.70f,
                    style = Stroke(width = borderStrokePx * 1.1f)
                )
            }
        }

        // Floating Key Popup Preview above pressed key
        val popupLabel = pressedKeyLabel
        val popupAnchor = pressedKeyRect
        if (popupLabel != null && popupAnchor != null && !isClipboardMode) {
            val popupW = with(density) { 48.dp.toPx() }
            val popupH = with(density) { 54.dp.toPx() }
            val containerW = keyboardCoords?.size?.width?.toFloat() ?: 1000f
            val targetX = (popupAnchor.center.x - popupW / 2f).coerceIn(4f, (containerW - popupW - 4f).coerceAtLeast(4f))
            val targetY = (popupAnchor.top - popupH - with(density) { 4.dp.toPx() }).coerceAtLeast(2f)

            Box(
                modifier = Modifier
                    .zIndex(10f)
                    .offset { IntOffset(targetX.roundToInt(), targetY.roundToInt()) }
                    .size(48.dp, 54.dp)
                    .background(Color(0xFF282A36), RoundedCornerShape(10.dp))
                    .border(1.dp, Color(0xFF45485A), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = popupLabel,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun KeyboardKeyCap(
    keyId: String,
    label: String,
    hint: String?,
    modifier: Modifier = Modifier,
    fontSizeSp: Int = 18,
    bgColor: Color = Color(0xFF1A1B22),
    textColor: Color = Color.White,
    keyboardCoordsProvider: () -> LayoutCoordinates?,
    onBoundsChanged: (String, Rect) -> Unit,
    onPressDown: (Rect) -> Unit,
    onPressRelease: (Boolean) -> Unit
) {
    var localRect by remember { mutableStateOf(Rect.Zero) }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .onGloballyPositioned { coords ->
                val rootCoords = keyboardCoordsProvider()
                val rect = if (rootCoords != null && rootCoords.isAttached && coords.isAttached) {
                    val topLeft = rootCoords.localPositionOf(coords, Offset.Zero)
                    Rect(
                        offset = topLeft,
                        size = Size(coords.size.width.toFloat(), coords.size.height.toFloat())
                    )
                } else {
                    val pos = coords.positionInParent()
                    Rect(
                        offset = pos,
                        size = Size(coords.size.width.toFloat(), coords.size.height.toFloat())
                    )
                }
                localRect = rect
                onBoundsChanged(keyId, rect)
            }
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(1.dp, Color(0xFF282A36), RoundedCornerShape(8.dp))
            .pointerInput(keyId, label) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onPressDown(localRect)
                    val up = waitForUpOrCancellation()
                    onPressRelease(up != null)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = fontSizeSp.sp,
            fontWeight = FontWeight.Normal,
            color = textColor,
            textAlign = TextAlign.Center
        )
        if (hint != null) {
            Text(
                text = hint,
                fontSize = 9.sp,
                color = Color(0xFF8A8D9A),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 4.dp, top = 1.dp)
            )
        }
    }
}
