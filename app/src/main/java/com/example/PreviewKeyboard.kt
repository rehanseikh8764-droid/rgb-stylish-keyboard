package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt

enum class PreviewPanelMode {
    KEYBOARD,
    DASHBOARD,
    FONTS,
    EMOJI,
    CLIPBOARD,
    NUMPAD,
    SETTINGS
}

private data class ActiveRgbWave(
    val id: Long,
    val center: Offset,
    val startTimeNanos: Long,
    val colors: List<Color>,
    val accentColor: Color
)

private data class GlideTrailSample(
    val point: Offset,
    val timeNanos: Long
)

@Composable
fun InteractiveRgbKeyboardPreview(
    typingMode: TypingMode,
    onSelectTypingMode: (TypingMode) -> Unit,
    currentThemeIndex: Int,
    onSelectTheme: (Int) -> Unit,
    currentFontStyle: FontStyle,
    onSelectFontStyle: (FontStyle) -> Unit,
    glideTypingEnabled: Boolean,
    onToggleGlideTyping: (Boolean) -> Unit,
    autoSuggestionsEnabled: Boolean,
    onToggleAutoSuggestions: (Boolean) -> Unit,
    autoConvertOnSpace: Boolean,
    onToggleAutoConvert: (Boolean) -> Unit,
    keyPopupEnabled: Boolean,
    onToggleKeyPopup: (Boolean) -> Unit,
    reflectWaveEnabled: Boolean,
    onToggleReflectWave: (Boolean) -> Unit,
    borderGlowMode: BorderGlowMode,
    onSelectBorderGlowMode: (BorderGlowMode) -> Unit,
    keySoundEnabled: Boolean,
    onToggleKeySound: (Boolean) -> Unit,
    keyVibrationEnabled: Boolean,
    onToggleKeyVibration: (Boolean) -> Unit,
    voiceLanguage: String,
    onToggleVoiceLanguage: () -> Unit,
    isListeningVoice: Boolean,
    voiceStatusText: String?,
    onMicClick: () -> Unit,
    suggestions: List<String>,
    onPickSuggestion: (String) -> Unit,
    onCharPressed: (String, Boolean) -> Unit,
    onGlideWordCommitted: (List<String>) -> Unit,
    onSpacePressed: () -> Unit,
    onMoveCursor: (Int, Int) -> Unit,
    onPunctuationPressed: (String) -> Unit,
    onBackspace: () -> Unit,
    onEnter: () -> Unit,
    onDirectTextInsert: (String) -> Unit,
    currentText: String
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val activeTheme = KeyboardThemes.all.getOrElse(currentThemeIndex) { KeyboardThemes.all[0] }

    var panelMode by remember { mutableStateOf(PreviewPanelMode.KEYBOARD) }
    var isUppercase by remember { mutableStateOf(false) }
    var isSymbolsMode by remember { mutableStateOf(false) }

    val keyRects = remember { mutableStateMapOf<String, Rect>() }
    val letterRects = remember { mutableStateMapOf<String, Pair<String, Rect>>() }
    var keyboardCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val waves = remember { mutableStateListOf<ActiveRgbWave>() }
    val glideTrail = remember { mutableStateListOf<GlideTrailSample>() }
    var glideAccent by remember { mutableStateOf(activeTheme.accentColor) }
    var isGlideDragging by remember { mutableStateOf(false) }

    var frameTimeNanos by remember { mutableStateOf(0L) }
    var nextWaveId by remember { mutableStateOf(0L) }
    var tapColorCounter by remember { mutableStateOf(0) }
    var lastTapTimeMs by remember { mutableStateOf(0L) }

    var pressedKeyLabel by remember { mutableStateOf<String?>(null) }
    var pressedKeyRect by remember { mutableStateOf<Rect?>(null) }
    var pressedAccentColor by remember { mutableStateOf(activeTheme.accentColor) }

    var copyLabel by remember { mutableStateOf("✂ Copy") }
    val clipHistory = remember { mutableStateListOf<String>() }

    // Slower wave reflection, crisp thin borders, ZERO white additive blowout
    val waveDurationNanos = 2_850_000_000L
    val ambientCycleNanos = 12_000_000_000L
    val trailLifetimeNanos = 520_000_000L
    val bandWidthPx = with(density) { 225.dp.toPx() }
    val cornerRadiusPx = with(density) { 8.dp.toPx() }
    val borderStrokePx = with(density) { 0.85.dp.toPx() }
    val ambientBorderStrokePx = with(density) { 0.80.dp.toPx() }
    val glowStrokePx = with(density) { 1.55.dp.toPx() }
    val swipeSlopPx = with(density) { 28.dp.toPx() }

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

    LaunchedEffect(Unit) { syncClipboardHistory() }

    LaunchedEffect(copyLabel) {
        if (copyLabel != "✂ Copy") {
            kotlinx.coroutines.delay(1000)
            copyLabel = "✂ Copy"
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { now ->
                frameTimeNanos = now
                if (waves.isNotEmpty()) {
                    waves.removeAll { now - it.startTimeNanos >= waveDurationNanos }
                }
                if (glideTrail.isNotEmpty()) {
                    glideTrail.removeAll { now - it.timeNanos >= trailLifetimeNanos }
                }
            }
        }
    }

    fun spawnSequentialWave(center: Offset): Color {
        if (!isGlideDragging) {
            KeyFeedbackHelper.trigger(context, view, keySoundEnabled, keyVibrationEnabled)
        }
        val nowMs = SystemClock.uptimeMillis()
        val isRapidMultiTap = (nowMs - lastTapTimeMs) < 380L
        lastTapTimeMs = nowMs

        val idx = tapColorCounter++
        val colors = KeyboardThemes.nextTapWaveColorsInt(currentThemeIndex, idx, isRapidMultiTap).map { Color(it) }
        val accent = Color(KeyboardThemes.nextTapAccentInt(currentThemeIndex, idx))
        if (reflectWaveEnabled) {
            val now = System.nanoTime()
            frameTimeNanos = now
            waves.add(ActiveRgbWave(nextWaveId++, center, now, colors, accent))
            if (waves.size > 16) {
                waves.removeAt(0)
            }
        }
        return accent
    }

    fun findLetterAt(pos: Offset): Pair<String, Rect>? {
        for ((_, pair) in letterRects) {
            if (pair.second.contains(pos)) return pair
        }
        return null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(312.dp)
            .background(Color(0xFF0B0B0F))
            .onGloballyPositioned { keyboardCoords = it }
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            // 1. Top Bar (38dp)
            if (panelMode == PreviewPanelMode.KEYBOARD) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp, 34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF161820))
                            .border(0.75.dp, Color(0xFF262834), RoundedCornerShape(8.dp))
                            .clickable {
                                panelMode = PreviewPanelMode.DASHBOARD
                            }
                            .testTag("kb_grid_menu_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = "⊞", fontSize = 19.sp, color = Color(0xFFE6E8F0))
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!voiceStatusText.isNullOrEmpty() && !isListeningVoice) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable { onMicClick() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = voiceStatusText,
                                    fontSize = 11.5.sp,
                                    color = activeTheme.accentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else if (suggestions.isNotEmpty()) {
                            for (idx in 0 until 3) {
                                val cand = suggestions.getOrNull(idx)
                                if (idx > 0) {
                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .height(18.dp)
                                            .background(Color(0xFF2E3140))
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .then(
                                            if (cand != null) Modifier.clickable { onPickSuggestion(cand) }
                                            else Modifier
                                        )
                                        .padding(horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = cand ?: "",
                                        fontSize = 13.5.sp,
                                        fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Normal,
                                        color = if (idx == 0) activeTheme.accentColor else Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF161820))
                                    .border(0.75.dp, Color(0xFF262834), RoundedCornerShape(8.dp))
                                    .clickable {
                                        val all = TypingMode.entries
                                        onSelectTypingMode(all[(all.indexOf(typingMode) + 1) % all.size])
                                    }
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                val badge = when (typingMode) {
                                    TypingMode.HINGLISH_TO_HINDI -> "abc → हिंदी"
                                    TypingMode.HINGLISH_TO_ENGLISH -> "Hinglish → Eng"
                                    TypingMode.ENGLISH -> if (currentFontStyle == FontStyle.NORMAL) "English" else currentFontStyle.displayName
                                }
                                Text(
                                    text = badge,
                                    fontSize = 11.5.sp,
                                    color = activeTheme.accentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(34.dp, 30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF161820))
                                    .border(0.75.dp, Color(0xFF262834), RoundedCornerShape(8.dp))
                                    .clickable {
                                        syncClipboardHistory()
                                        panelMode = PreviewPanelMode.CLIPBOARD
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = "📋", fontSize = 14.sp)
                            }
                            Spacer(Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF161820))
                                    .border(0.75.dp, Color(0xFF262834), RoundedCornerShape(8.dp))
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
                        }
                    }

                    // Non-Emoji Vector Microphone Button (NO RGB Glow, NO Tap Wave)
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (isListeningVoice) Color(0xFFE50014) else Color(0xFF222530))
                            .border(
                                1.2.dp,
                                if (isListeningVoice) Color(0xFFFF2A40) else Color(0xFF35394A),
                                CircleShape
                            )
                            .clickable { onMicClick() }
                            .testTag("kb_mic_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = if (isListeningVoice) "Stop Voice Input" else "Start Voice Input",
                            tint = if (isListeningVoice) Color.White else Color(0xFFE6E8F0),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // 2. Quick Emoji Strip (30dp — NO RGB Waves)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val quickEmojis = listOf("😀", "😂", "❤️", "🙏", "😍", "🥰", "🤣", "👍", "😭", "😁", "🔥", "✨", "🙌", "😎")
                        for (em in quickEmojis) {
                            Box(
                                modifier = Modifier
                                    .width(34.dp)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        onDirectTextInsert(em)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = em, fontSize = 17.sp)
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(32.dp)
                            .fillMaxHeight()
                            .clickable {
                                panelMode = PreviewPanelMode.EMOJI
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = "•••", fontSize = 11.sp, color = Color(0xFFA5A9B8))
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DashboardNavIcon("←", false, activeTheme.accentColor) { panelMode = PreviewPanelMode.KEYBOARD }
                    DashboardNavIcon("😀", panelMode == PreviewPanelMode.EMOJI, activeTheme.accentColor) { panelMode = PreviewPanelMode.EMOJI }
                    DashboardNavIcon("📋", panelMode == PreviewPanelMode.CLIPBOARD, activeTheme.accentColor) {
                        syncClipboardHistory(); panelMode = PreviewPanelMode.CLIPBOARD
                    }
                    DashboardNavIcon("𝐀", panelMode == PreviewPanelMode.FONTS, activeTheme.accentColor, isSerif = true) {
                        panelMode = PreviewPanelMode.FONTS
                    }
                    DashboardNavIcon("A⇄अ", panelMode == PreviewPanelMode.DASHBOARD, activeTheme.accentColor) {
                        panelMode = PreviewPanelMode.DASHBOARD
                    }
                    DashboardNavIcon("⚙", panelMode == PreviewPanelMode.SETTINGS, activeTheme.accentColor) {
                        panelMode = PreviewPanelMode.SETTINGS
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isListeningVoice) Color(0xFFE50014) else Color.Transparent)
                            .clickable {
                                panelMode = PreviewPanelMode.KEYBOARD
                                onMicClick()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = "Voice Mic",
                            tint = if (isListeningVoice) Color.White else Color(0xFFE6E8F0),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // 3. Body Content by Active Panel
            when (panelMode) {
                PreviewPanelMode.DASHBOARD -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            QuickDashTool("𝐀", "Stylish Text") { panelMode = PreviewPanelMode.FONTS }
                            QuickDashTool("😀", "Emoji") { panelMode = PreviewPanelMode.EMOJI }
                            QuickDashTool("📋", "Clipboard") { syncClipboardHistory(); panelMode = PreviewPanelMode.CLIPBOARD }
                            QuickDashTool("1234", "Num Pad") { panelMode = PreviewPanelMode.NUMPAD }
                            QuickDashTool("⚙", "Settings") { panelMode = PreviewPanelMode.SETTINGS }
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DashboardModeCard(
                                title = "abc → हिंदी",
                                line1 = "dog → डॉग",
                                line2 = "cat → कैट",
                                selected = typingMode == TypingMode.HINGLISH_TO_HINDI,
                                accentColor = activeTheme.accentColor,
                                modifier = Modifier.weight(1f)
                            ) {
                                onSelectTypingMode(TypingMode.HINGLISH_TO_HINDI)
                                panelMode = PreviewPanelMode.KEYBOARD
                            }
                            DashboardModeCard(
                                title = "Hinglish → English",
                                line1 = "kya haal hai",
                                line2 = "→ How are you?",
                                selected = typingMode == TypingMode.HINGLISH_TO_ENGLISH,
                                accentColor = activeTheme.accentColor,
                                modifier = Modifier.weight(1f)
                            ) {
                                onSelectTypingMode(TypingMode.HINGLISH_TO_ENGLISH)
                                panelMode = PreviewPanelMode.KEYBOARD
                            }
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DashboardModeCard(
                                title = "English",
                                line1 = "q w e r t y",
                                line2 = "Glide & Suggest",
                                selected = typingMode == TypingMode.ENGLISH,
                                accentColor = activeTheme.accentColor,
                                modifier = Modifier.weight(1f)
                            ) {
                                onSelectTypingMode(TypingMode.ENGLISH)
                                panelMode = PreviewPanelMode.KEYBOARD
                            }
                            DashboardModeCard(
                                title = "𝐀 Fonts (${currentFontStyle.displayName})",
                                line1 = "𝐁𝐨𝐥𝐝  𝐼𝑡𝑎𝑙𝑖𝑐",
                                line2 = "𝔊𝔬𝔱𝔥𝔦𝔠  🅑🅤🅑🅑🅛🅔",
                                selected = currentFontStyle != FontStyle.NORMAL,
                                accentColor = activeTheme.accentColor,
                                modifier = Modifier.weight(1f)
                            ) {
                                panelMode = PreviewPanelMode.FONTS
                            }
                        }
                    }
                }

                PreviewPanelMode.FONTS -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "𝐀 Select Stylish Font",
                            fontSize = 11.5.sp,
                            color = activeTheme.accentColor,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                        val rows = FontStyle.entries.chunked(2)
                        for (pair in rows) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                for (style in pair) {
                                    val selected = style == currentFontStyle
                                    val sample = if (style == FontStyle.NORMAL) "Normal abc" else UnicodeFontUtil.convert("Abc 123", style)
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (selected) Color(0xFF1D2430) else Color(0xFF181A22))
                                            .border(
                                                if (selected) 1.2.dp else 0.7.dp,
                                                if (selected) activeTheme.accentColor else Color(0xFF2B2E3D),
                                                RoundedCornerShape(8.dp)
                                            )
                                            .clickable {
                                                onSelectFontStyle(style)
                                                if (style != FontStyle.NORMAL && typingMode != TypingMode.ENGLISH) {
                                                    onSelectTypingMode(TypingMode.ENGLISH)
                                                }
                                                panelMode = PreviewPanelMode.KEYBOARD
                                            },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(style.displayName, fontSize = 12.5.sp, color = if (selected) activeTheme.accentColor else Color.White)
                                        Text(sample, fontSize = 10.5.sp, color = Color(0xFF9DA2B3))
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                PreviewPanelMode.SETTINGS -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PreviewSettingRow(
                            title = "Tap Reflect Wave",
                            subtitle = "Deep Red → Blue → Green → Yellow wave across key borders",
                            checked = reflectWaveEnabled,
                            accentColor = activeTheme.accentColor
                        ) { onToggleReflectWave(!reflectWaveEnabled) }

                        Text("Key Border Always-On Color", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFB8BCC8))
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
                                        .height(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) chipColor else Color(0xFF181A22))
                                        .border(0.8.dp, if (selected) chipColor else Color(0xFF2B2D3A), RoundedCornerShape(8.dp))
                                        .clickable { onSelectBorderGlowMode(mode) }
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        mode.label,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selected && mode == BorderGlowMode.DEEP_YELLOW) Color.Black else Color.White
                                    )
                                }
                            }
                        }

                        PreviewSettingRow(
                            title = "Glide Typing (Swipe)",
                            subtitle = "Slide finger across keys to type words",
                            checked = glideTypingEnabled,
                            accentColor = activeTheme.accentColor
                        ) { onToggleGlideTyping(!glideTypingEnabled) }

                        PreviewSettingRow(
                            title = "Auto-Suggestions Bar",
                            subtitle = "3-slot suggestions from 1st letter (p → please | people | problem)",
                            checked = autoSuggestionsEnabled,
                            accentColor = activeTheme.accentColor
                        ) { onToggleAutoSuggestions(!autoSuggestionsEnabled) }

                        PreviewSettingRow(
                            title = "Auto-Convert Hinglish on Space",
                            subtitle = "Convert word/clause automatically on Space",
                            checked = autoConvertOnSpace,
                            accentColor = activeTheme.accentColor
                        ) { onToggleAutoConvert(!autoConvertOnSpace) }

                        PreviewSettingRow(
                            title = "Key Press Popup Preview",
                            subtitle = "Show floating letter bubble when tapping",
                            checked = keyPopupEnabled,
                            accentColor = activeTheme.accentColor
                        ) { onToggleKeyPopup(!keyPopupEnabled) }

                        PreviewSettingRow(
                            title = "Key Tap Sound",
                            subtitle = "Play click sound on keyboard & dialer taps",
                            checked = keySoundEnabled,
                            accentColor = activeTheme.accentColor
                        ) { onToggleKeySound(!keySoundEnabled) }

                        PreviewSettingRow(
                            title = "Key Tap Vibration",
                            subtitle = "Haptic feedback on keyboard & dialer taps",
                            checked = keyVibrationEnabled,
                            accentColor = activeTheme.accentColor
                        ) { onToggleKeyVibration(!keyVibrationEnabled) }

                        PreviewSettingRow(
                            title = "Voice Mic Language",
                            subtitle = if (voiceLanguage == "hi-IN") "Hindi (hi-IN)" else "English / Hinglish (en-IN)",
                            checked = voiceLanguage == "hi-IN",
                            accentColor = activeTheme.accentColor
                        ) { onToggleVoiceLanguage() }

                        Text("Tap Wave Palette", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFB8BCC8))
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
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) th.accentColor else Color(0xFF181A22))
                                        .border(0.8.dp, if (selected) th.accentColor else Color(0xFF2B2D3A), RoundedCornerShape(8.dp))
                                        .clickable { onSelectTheme(i) }
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        th.name,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selected && th.accentColor == Color(0xFFFFD000)) Color.Black else Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                PreviewPanelMode.CLIPBOARD -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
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
                                    .border(0.8.dp, Color(0xFF282A36), RoundedCornerShape(8.dp))
                                    .clickable {
                                        syncClipboardHistory()
                                        clipHistory.firstOrNull()?.let { onDirectTextInsert(it) }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("📋 Paste Latest", fontSize = 12.sp, color = activeTheme.accentColor)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF14151B))
                                    .border(0.8.dp, Color(0xFF282A36), RoundedCornerShape(8.dp))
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
                                    text = "Clipboard is empty. Copy text using '✂ Copy' first.",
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
                                            .border(0.7.dp, Color(0xFF282A36), RoundedCornerShape(8.dp))
                                            .clickable { onDirectTextInsert(item) }
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Text(text = item, fontSize = 13.sp, color = Color.White, maxLines = 2)
                                    }
                                }
                            }
                        }
                    }
                }

                PreviewPanelMode.EMOJI -> {
                    val emojis = listOf(
                        "😀", "😂", "😍", "🥳", "😎", "🔥", "❤️", "👍", "🙏", "✨",
                        "🚀", "💪", "🎉", "💯", "⭐", "👏", "🙌", "💥", "👑", "🌹",
                        "😊", "😉", "😘", "🤩", "😜", "😱", "🤔", "😴", "😇", "🍕"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (chunk in emojis.chunked(6)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                for (em in chunk) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFF1A1B22))
                                            .border(0.7.dp, Color(0xFF282A36), RoundedCornerShape(8.dp))
                                            .clickable {
                                                // Emojis intentionally do NOT spawn RGB waves
                                                onDirectTextInsert(em)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(em, fontSize = 19.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                PreviewPanelMode.NUMPAD -> {
                    val numRows = listOf(
                        listOf("1", "2", "3", "+"),
                        listOf("4", "5", "6", "-"),
                        listOf("7", "8", "9", "*"),
                        listOf(".", "0", "⌫", "⏎")
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for ((ri, row) in numRows.withIndex()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                for ((ci, k) in row.withIndex()) {
                                    KeyboardKeyCap(
                                        keyId = "num_${ri}_$ci",
                                        label = k,
                                        hint = null,
                                        bgColor = if (k == "⌫" || k == "⏎") Color(0xFF14151B) else Color(0xFF1A1B22),
                                        textColor = if (k == "⏎") activeTheme.accentColor else Color.White,
                                        modifier = Modifier.weight(1f),
                                        keyboardCoordsProvider = { keyboardCoords },
                                        onBoundsChanged = { id, rect -> keyRects[id] = rect },
                                        onPressDown = { rect ->
                                            pressedKeyRect = rect
                                            pressedAccentColor = spawnSequentialWave(rect.center)
                                        },
                                        onPressRelease = { committed ->
                                            pressedKeyRect = null
                                            if (committed) {
                                                when (k) {
                                                    "⌫" -> onBackspace()
                                                    "⏎" -> onEnter()
                                                    else -> onDirectTextInsert(k)
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                PreviewPanelMode.KEYBOARD -> {
                    // Letter Rows wrapped with Glide Swipe detection
                    var rowsCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { rowsCoords = it }
                            .pointerInput(glideTypingEnabled, isSymbolsMode, typingMode) {
                                if (!glideTypingEnabled || isSymbolsMode) return@pointerInput
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    val kCoords = keyboardCoords
                                    val rCoords = rowsCoords
                                    if (kCoords == null || rCoords == null || !kCoords.isAttached || !rCoords.isAttached) {
                                        return@awaitEachGesture
                                    }
                                    val startInRoot = kCoords.localPositionOf(rCoords, down.position)
                                    val startHit = findLetterAt(startInRoot) ?: return@awaitEachGesture
                                    val startLetter = startHit.first.lowercase()

                                    var dragging = false
                                    val pathLetters = StringBuilder(startLetter)
                                    glideAccent = Color(KeyboardThemes.nextTapAccentInt(currentThemeIndex, tapColorCounter))

                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            if (dragging) {
                                                isGlideDragging = false
                                                pressedKeyLabel = null
                                                pressedKeyRect = null
                                                val candidates = HinglishTranslator.decodeGlidePath(pathLetters.toString(), typingMode)
                                                if (candidates.isNotEmpty()) {
                                                    onGlideWordCommitted(candidates)
                                                }
                                            }
                                            break
                                        }
                                        val posInRoot = kCoords.localPositionOf(rCoords, change.position)
                                        if (!dragging && hypot(posInRoot.x - startInRoot.x, posInRoot.y - startInRoot.y) > swipeSlopPx) {
                                            val curHit = findLetterAt(posInRoot)
                                            if (curHit != null && curHit.first.lowercase() != startLetter) {
                                                dragging = true
                                                isGlideDragging = true
                                                pressedKeyLabel = null
                                                pressedKeyRect = null
                                                glideTrail.add(GlideTrailSample(startInRoot, System.nanoTime()))
                                            }
                                        }
                                        if (dragging) {
                                            change.consume()
                                            glideTrail.add(GlideTrailSample(posInRoot, System.nanoTime()))
                                            val hit = findLetterAt(posInRoot)
                                            if (hit != null) {
                                                val ch = hit.first.lowercase()
                                                if (pathLetters.isEmpty() || pathLetters.last().toString() != ch) {
                                                    pathLetters.append(ch)
                                                    glideAccent = spawnSequentialWave(hit.second.center)
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val row1 = if (isSymbolsMode) listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
                        else if (isUppercase) listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P")
                        else listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
                        val hints = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.5.dp)
                        ) {
                            for (i in row1.indices) {
                                val k = row1[i]
                                KeyboardKeyCap(
                                    keyId = "r1_$i",
                                    label = k,
                                    hint = if (!isSymbolsMode) hints[i] else null,
                                    modifier = Modifier.weight(1f),
                                    keyboardCoordsProvider = { keyboardCoords },
                                    onBoundsChanged = { id, rect ->
                                        keyRects[id] = rect
                                        if (!isSymbolsMode) letterRects[id] = k to rect else letterRects.remove(id)
                                    },
                                    onPressDown = { rect ->
                                        if (!isGlideDragging) {
                                            pressedKeyLabel = k
                                            pressedKeyRect = rect
                                            pressedAccentColor = spawnSequentialWave(rect.center)
                                        }
                                    },
                                    onPressRelease = { committed ->
                                        pressedKeyLabel = null
                                        pressedKeyRect = null
                                        if (committed && !isGlideDragging) onCharPressed(k, !isSymbolsMode)
                                    }
                                )
                            }
                        }

                        val row2 = if (isSymbolsMode) listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/")
                        else if (isUppercase) listOf("A", "S", "D", "F", "G", "H", "J", "K", "L")
                        else listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .padding(horizontal = if (isSymbolsMode) 0.dp else 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.5.dp)
                        ) {
                            for (i in row2.indices) {
                                val k = row2[i]
                                KeyboardKeyCap(
                                    keyId = "r2_$i",
                                    label = k,
                                    hint = null,
                                    modifier = Modifier.weight(1f),
                                    keyboardCoordsProvider = { keyboardCoords },
                                    onBoundsChanged = { id, rect ->
                                        keyRects[id] = rect
                                        if (!isSymbolsMode) letterRects[id] = k to rect else letterRects.remove(id)
                                    },
                                    onPressDown = { rect ->
                                        if (!isGlideDragging) {
                                            pressedKeyLabel = k
                                            pressedKeyRect = rect
                                            pressedAccentColor = spawnSequentialWave(rect.center)
                                        }
                                    },
                                    onPressRelease = { committed ->
                                        pressedKeyLabel = null
                                        pressedKeyRect = null
                                        if (committed && !isGlideDragging) onCharPressed(k, !isSymbolsMode)
                                    }
                                )
                            }
                        }

                        val row3Letters = if (isSymbolsMode) listOf("*", "\"", "'", ":", ";", "!", "?", ",")
                        else if (isUppercase) listOf("Z", "X", "C", "V", "B", "N", "M")
                        else listOf("z", "x", "c", "v", "b", "n", "m")

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.5.dp)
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
                                    pressedAccentColor = spawnSequentialWave(rect.center)
                                },
                                onPressRelease = { committed ->
                                    pressedKeyRect = null
                                    if (committed && !isGlideDragging) isUppercase = !isUppercase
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
                                    onBoundsChanged = { id, rect ->
                                        keyRects[id] = rect
                                        if (!isSymbolsMode) letterRects[id] = k to rect else letterRects.remove(id)
                                    },
                                    onPressDown = { rect ->
                                        if (!isGlideDragging) {
                                            pressedKeyLabel = k
                                            pressedKeyRect = rect
                                            pressedAccentColor = spawnSequentialWave(rect.center)
                                        }
                                    },
                                    onPressRelease = { committed ->
                                        pressedKeyLabel = null
                                        pressedKeyRect = null
                                        if (committed && !isGlideDragging) onCharPressed(k, !isSymbolsMode)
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
                                    pressedAccentColor = spawnSequentialWave(rect.center)
                                },
                                onPressRelease = { committed ->
                                    pressedKeyRect = null
                                    if (committed && !isGlideDragging) onBackspace()
                                }
                            )
                        }
                    }

                    // Row 4: ?123 | 😀 | Mode Key | Space | . | ⏎
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.5.dp)
                    ) {
                        KeyboardKeyCap(
                            keyId = "r4_sym",
                            label = if (isSymbolsMode) "ABC" else "?123",
                            hint = null,
                            fontSizeSp = 13,
                            bgColor = Color(0xFF14151B),
                            modifier = Modifier.weight(1.25f),
                            keyboardCoordsProvider = { keyboardCoords },
                            onBoundsChanged = { id, rect -> keyRects[id] = rect },
                            onPressDown = { rect ->
                                pressedKeyRect = rect
                                pressedAccentColor = spawnSequentialWave(rect.center)
                            },
                            onPressRelease = { committed ->
                                pressedKeyRect = null
                                if (committed) isSymbolsMode = !isSymbolsMode
                            }
                        )
                        KeyboardKeyCap(
                            keyId = "r4_emoji",
                            label = "😀",
                            hint = null,
                            fontSizeSp = 15,
                            bgColor = Color(0xFF14151B),
                            modifier = Modifier.weight(0.95f),
                            registerBounds = false,
                            keyboardCoordsProvider = { keyboardCoords },
                            onBoundsChanged = { _, _ -> },
                            onPressDown = {
                                KeyFeedbackHelper.trigger(context, view, keySoundEnabled, keyVibrationEnabled)
                            },
                            onPressRelease = { committed ->
                                if (committed) panelMode = PreviewPanelMode.EMOJI
                            }
                        )
                        KeyboardKeyCap(
                            keyId = "r4_mode",
                            label = typingMode.shortBadge,
                            hint = null,
                            fontSizeSp = 14,
                            bgColor = Color(0xFF14151B),
                            textColor = activeTheme.accentColor,
                            modifier = Modifier.weight(0.95f),
                            keyboardCoordsProvider = { keyboardCoords },
                            onBoundsChanged = { id, rect -> keyRects[id] = rect },
                            onPressDown = { rect ->
                                pressedKeyRect = rect
                                pressedAccentColor = spawnSequentialWave(rect.center)
                            },
                            onPressRelease = { committed ->
                                pressedKeyRect = null
                                if (committed) {
                                    val all = TypingMode.entries
                                    onSelectTypingMode(all[(all.indexOf(typingMode) + 1) % all.size])
                                }
                            }
                        )
                        val spaceLabel = when (typingMode) {
                            TypingMode.HINGLISH_TO_HINDI -> "abc → हिंदी"
                            TypingMode.HINGLISH_TO_ENGLISH -> "Hinglish → English"
                            TypingMode.ENGLISH -> "RGB Keyboard"
                        }
                        KeyboardKeyCap(
                            keyId = "r4_space",
                            label = spaceLabel,
                            hint = null,
                            fontSizeSp = 12,
                            textColor = Color(0xFF9A9DAA),
                            modifier = Modifier.weight(3.6f),
                            keyboardCoordsProvider = { keyboardCoords },
                            onBoundsChanged = { id, rect -> keyRects[id] = rect },
                            onPressDown = { rect ->
                                pressedKeyRect = rect
                                pressedAccentColor = spawnSequentialWave(rect.center)
                            },
                            onDragCursorSteps = onMoveCursor,
                            onPressRelease = { committed ->
                                pressedKeyRect = null
                                if (committed) onSpacePressed()
                            }
                        )
                        KeyboardKeyCap(
                            keyId = "r4_dot",
                            label = ".",
                            hint = null,
                            fontSizeSp = 18,
                            bgColor = Color(0xFF14151B),
                            modifier = Modifier.weight(0.95f),
                            keyboardCoordsProvider = { keyboardCoords },
                            onBoundsChanged = { id, rect -> keyRects[id] = rect },
                            onPressDown = { rect ->
                                pressedKeyRect = rect
                                pressedAccentColor = spawnSequentialWave(rect.center)
                            },
                            onPressRelease = { committed ->
                                pressedKeyRect = null
                                if (committed) onPunctuationPressed(".")
                            }
                        )
                        KeyboardKeyCap(
                            keyId = "r4_enter",
                            label = "⏎",
                            hint = null,
                            fontSizeSp = 18,
                            bgColor = Color(0xFF14151B),
                            textColor = activeTheme.accentColor,
                            modifier = Modifier.weight(1.4f),
                            keyboardCoordsProvider = { keyboardCoords },
                            onBoundsChanged = { id, rect -> keyRects[id] = rect },
                            onPressDown = { rect ->
                                pressedKeyRect = rect
                                pressedAccentColor = spawnSequentialWave(rect.center)
                            },
                            onPressRelease = { committed ->
                                pressedKeyRect = null
                                if (committed) onEnter()
                            }
                        )
                    }
                }
            }
        }

        // Deep Saturated Thin RGB Border Waves (BlendMode.SrcOver, ZERO white blowout) + Glide Trail
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(5f)
        ) {
            val now = frameTimeNanos
            val maxDist = hypot(size.width, size.height) * 1.15f
            val activeKeys = if (panelMode == PreviewPanelMode.NUMPAD) {
                keyRects.filterKeys { it.startsWith("num_") }.values.toList()
            } else {
                keyRects.filterKeys { !it.startsWith("num_") }.values.toList()
            }

            if (activeKeys.isNotEmpty() && size.width > 0f && (panelMode == PreviewPanelMode.KEYBOARD || panelMode == PreviewPanelMode.NUMPAD)) {
                // 1. Always-On Keycap Box/Corner Glow (Off / Rainbow / Deep Red / Deep Blue / Deep Green / Deep Yellow)
                if (borderGlowMode != BorderGlowMode.OFF) {
                    val glowColors = KeyboardThemes.borderColorsForMode(borderGlowMode).map { Color(it) }
                    if (borderGlowMode == BorderGlowMode.RAINBOW && glowColors.isNotEmpty()) {
                        val spanW = size.width * 1.35f
                        val phase = (now % ambientCycleNanos).toFloat() / ambientCycleNanos.toFloat()
                        val shiftX = phase * spanW
                        val loopColors = glowColors + glowColors.first()
                        val ambientBrush = Brush.linearGradient(
                            colors = loopColors,
                            start = Offset(shiftX, 0f),
                            end = Offset(shiftX + spanW, size.height * 0.35f),
                            tileMode = TileMode.Repeated
                        )
                        for (r in activeKeys) {
                            drawRoundRect(
                                brush = ambientBrush,
                                topLeft = r.topLeft,
                                size = Size(r.width, r.height),
                                cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                                alpha = 0.72f,
                                style = Stroke(width = ambientBorderStrokePx)
                            )
                        }
                    } else if (glowColors.isNotEmpty()) {
                        val solidColor = glowColors.first()
                        for (r in activeKeys) {
                            drawRoundRect(
                                color = solidColor,
                                topLeft = r.topLeft,
                                size = Size(r.width, r.height),
                                cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                                alpha = 0.78f,
                                style = Stroke(width = ambientBorderStrokePx)
                            )
                        }
                    }
                }

                // 2. Deep Saturated Tap Reflection Waves
                if (reflectWaveEnabled) {
                    for (wave in waves) {
                        val elapsed = (now - wave.startTimeNanos).coerceAtLeast(0L).toFloat()
                        if (elapsed >= waveDurationNanos) continue
                        val progress = (elapsed / waveDurationNanos.toFloat()).coerceIn(0f, 1f)
                        val eased = 1f - (1f - progress).pow(1.35f)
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

                        for (r in activeKeys) {
                            drawRoundRect(
                                brush = borderBrush,
                                topLeft = r.topLeft,
                                size = Size(r.width, r.height),
                                cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                                alpha = alphaFactor * 0.28f,
                                style = Stroke(width = glowStrokePx),
                                blendMode = BlendMode.SrcOver
                            )
                            drawRoundRect(
                                brush = borderBrush,
                                topLeft = r.topLeft,
                                size = Size(r.width, r.height),
                                cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                                alpha = alphaFactor * 0.92f,
                                style = Stroke(width = borderStrokePx),
                                blendMode = BlendMode.SrcOver
                            )
                        }
                    }
                }

                pressedKeyRect?.let { r ->
                    drawRoundRect(
                        color = pressedAccentColor,
                        topLeft = r.topLeft,
                        size = Size(r.width, r.height),
                        cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                        alpha = 0.85f,
                        style = Stroke(width = borderStrokePx * 1.25f)
                    )
                }

                // Draw Glide Swipe Trail (Pure deep accent color, ZERO white)
                if (glideTrail.size >= 2) {
                    val path = Path().apply {
                        moveTo(glideTrail[0].point.x, glideTrail[0].point.y)
                        for (i in 1 until glideTrail.size) {
                            lineTo(glideTrail[i].point.x, glideTrail[i].point.y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = glideAccent,
                        alpha = 0.45f,
                        style = Stroke(
                            width = with(density) { 6.0.dp.toPx() },
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                    drawPath(
                        path = path,
                        color = glideAccent,
                        alpha = 0.92f,
                        style = Stroke(
                            width = with(density) { 2.4.dp.toPx() },
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }
        }

        // Floating Key Popup Preview
        val popupLabel = pressedKeyLabel
        val popupAnchor = pressedKeyRect
        if (keyPopupEnabled && !isGlideDragging && popupLabel != null && popupAnchor != null && panelMode == PreviewPanelMode.KEYBOARD) {
            val popupW = with(density) { 46.dp.toPx() }
            val popupH = with(density) { 52.dp.toPx() }
            val containerW = keyboardCoords?.size?.width?.toFloat() ?: 1000f
            val targetX = (popupAnchor.center.x - popupW / 2f).coerceIn(4f, (containerW - popupW - 4f).coerceAtLeast(4f))
            val targetY = (popupAnchor.top - popupH - with(density) { 4.dp.toPx() }).coerceAtLeast(2f)

            Box(
                modifier = Modifier
                    .zIndex(10f)
                    .offset { IntOffset(targetX.roundToInt(), targetY.roundToInt()) }
                    .size(46.dp, 52.dp)
                    .background(Color(0xFF282A36), RoundedCornerShape(10.dp))
                    .border(0.9.dp, pressedAccentColor, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(text = popupLabel, fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

@Composable
private fun PreviewSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF161820))
            .border(0.75.dp, Color(0xFF252836), RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            Text(subtitle, fontSize = 10.sp, color = Color(0xFF8E93A6))
        }
        Box(
            modifier = Modifier
                .width(46.dp)
                .height(24.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (checked) accentColor else Color(0xFF252836)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (checked) "ON" else "OFF",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (checked) Color.Black else Color(0xFFB0B5C4)
            )
        }
    }
}

@Composable
private fun RowScope.DashboardNavIcon(
    label: String,
    active: Boolean,
    accentColor: Color,
    isSerif: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .weight(1f)
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) Color(0xFF1E222E) else Color.Transparent)
            .then(if (active) Modifier.border(0.9.dp, accentColor, RoundedCornerShape(8.dp)) else Modifier)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = if (isSerif) 17.sp else 15.sp,
            fontFamily = if (isSerif) FontFamily.Serif else FontFamily.Default,
            color = if (active) accentColor else Color(0xFFE6E8F0)
        )
    }
}

@Composable
private fun QuickDashTool(icon: String, label: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = icon, fontSize = 16.sp, color = Color.White)
        Text(text = label, fontSize = 10.sp, color = Color(0xFF9EA3B2), maxLines = 1)
    }
}

@Composable
private fun DashboardModeCard(
    title: String,
    line1: String,
    line2: String,
    selected: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF181A22))
                .border(if (selected) 1.4.dp else 0.75.dp, if (selected) accentColor else Color(0xFF2B2E3D), RoundedCornerShape(10.dp))
                .padding(6.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(text = line1, fontSize = 11.5.sp, color = Color(0xFFD8DBE6), maxLines = 1)
                Text(text = line2, fontSize = 11.sp, color = accentColor, maxLines = 1)
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .align(Alignment.TopEnd)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✓", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                }
            }
        }
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) Color.White else Color(0xFFB8BCC8),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp)
        )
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
    registerBounds: Boolean = true,
    keyboardCoordsProvider: () -> LayoutCoordinates?,
    onBoundsChanged: (String, Rect) -> Unit,
    onPressDown: (Rect) -> Unit,
    onDragCursorSteps: ((Int, Int) -> Unit)? = null,
    onPressRelease: (Boolean) -> Unit
) {
    var localRect by remember { mutableStateOf(Rect.Zero) }
    val density = LocalDensity.current

    Box(
        modifier = modifier
            .fillMaxHeight()
            .onGloballyPositioned { coords ->
                if (!registerBounds) return@onGloballyPositioned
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
            .border(0.6.dp, Color(0xFF20222C), RoundedCornerShape(8.dp))
            .pointerInput(keyId, label, onDragCursorSteps != null) {
                val dragStartXPx = with(density) { 12.dp.toPx() }
                val dragStartYPx = with(density) { 20.dp.toPx() }
                val stepXPx = with(density) { 11.dp.toPx() }
                val stepYPx = with(density) { 20.dp.toPx() }

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    onPressDown(localRect)
                    var stepAnchorX = down.position.x
                    var stepAnchorY = down.position.y
                    var cursorDragging = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            onPressRelease(!cursorDragging)
                            break
                        }
                        if (onDragCursorSteps != null) {
                            val dxTotal = change.position.x - down.position.x
                            val dyTotal = change.position.y - down.position.y
                            if (!cursorDragging && (abs(dxTotal) >= dragStartXPx || abs(dyTotal) >= dragStartYPx)) {
                                cursorDragging = true
                                stepAnchorX = change.position.x
                                stepAnchorY = change.position.y
                            }
                            if (cursorDragging) {
                                change.consume()
                                var dxSteps = 0
                                var dySteps = 0
                                while (change.position.x - stepAnchorX >= stepXPx) {
                                    dxSteps++
                                    stepAnchorX += stepXPx
                                }
                                while (stepAnchorX - change.position.x >= stepXPx) {
                                    dxSteps--
                                    stepAnchorX -= stepXPx
                                }
                                while (change.position.y - stepAnchorY >= stepYPx) {
                                    dySteps++
                                    stepAnchorY += stepYPx
                                }
                                while (stepAnchorY - change.position.y >= stepYPx) {
                                    dySteps--
                                    stepAnchorY -= stepYPx
                                }
                                if (dxSteps != 0 || dySteps != 0) {
                                    onDragCursorSteps(dxSteps, dySteps)
                                }
                            }
                        }
                    }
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
