package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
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
    MORE_TOOLS,
    MODES,
    FONTS,
    ALL_SYMBOLS,
    EMOJI,
    CLIPBOARD,
    TEXT_EDIT,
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
    rgbEnabled: Boolean,
    onToggleRgbEnabled: (Boolean) -> Unit,
    appearance: KeyboardAppearance,
    onSelectAppearance: (KeyboardAppearance) -> Unit,
    spellCheckWaveEnabled: Boolean,
    onToggleSpellCheckWave: (Boolean) -> Unit,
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
    numberRowEnabled: Boolean,
    onToggleNumberRow: (Boolean) -> Unit,
    keyboardSize: KeyboardSize,
    onSelectKeyboardSize: (KeyboardSize) -> Unit,
    oneHandedMode: OneHandedMode,
    onSelectOneHandedMode: (OneHandedMode) -> Unit,
    isListeningVoice: Boolean,
    voiceStatusText: String?,
    onMicClick: () -> Unit,
    suggestions: List<String>,
    onClearSuggestions: () -> Unit,
    onPickSuggestion: (String) -> Unit,
    onCharPressed: (String, Boolean) -> Unit,
    onGlideWordCommitted: (List<String>) -> Unit,
    onSpacePressed: () -> Unit,
    onMoveCursor: (Int, Int) -> Unit,
    onSelectAll: () -> Unit,
    onPunctuationPressed: (String) -> Unit,
    onBackspace: () -> Unit,
    onEnter: () -> Unit,
    onDirectTextInsert: (String) -> Unit,
    currentText: String,
    recentScreenshotUri: String?,
    onDismissScreenshot: () -> Unit,
    onUploadScreenshot: (String) -> Unit,
    hasAutoScreenshotAccess: Boolean = false,
    onRequestAutoScreenshotAccess: () -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val activeTheme = KeyboardThemes.all.getOrElse(currentThemeIndex) { KeyboardThemes.all[0] }
    val isWhiteMode = appearance == KeyboardAppearance.WHITE
    val rootBg = if (isWhiteMode) Color(0xFFECEEF2) else Color(0xFF0B0B0F)
    val keyBg = if (isWhiteMode) Color(0xFFFFFFFF) else Color(0xFF1A1B22)
    val specialBg = if (isWhiteMode) Color(0xFFD6DAE4) else Color(0xFF14151B)
    val keyBorderColor = if (isWhiteMode) Color(0xFFC8CEDB) else Color(0xFF20222C)
    val keyTextPrimary = if (isWhiteMode) Color(0xFF14161F) else Color.White
    val keyTextSecondary = if (isWhiteMode) Color(0xFF5D6375) else Color(0xFF8A8D9A)
    val toolbarIconTint = if (isWhiteMode) Color(0xFF2D3242) else Color(0xFFDADCE8)
    val toolbarBtnBg = if (isWhiteMode) Color(0xFFDCE0EA) else Color(0xFF161820)
    val popupBg = if (isWhiteMode) Color(0xFFFFFFFF) else Color(0xFF282A36)
    val popupTextColor = if (isWhiteMode) Color(0xFF14161F) else Color.White

    var panelMode by remember { mutableStateOf(PreviewPanelMode.KEYBOARD) }
    var settingsStartCategory by remember { mutableStateOf(SettingsCategory.GENERAL) }
    var isUppercase by remember { mutableStateOf(false) }
    var isSymbolsMode by remember { mutableStateOf(false) }
    var symbolPage by remember { mutableStateOf(0) } // 0, 1, 2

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

    val clipEntries = remember { mutableStateListOf<ClipEntry>() }
    var clipboardSelectionMode by remember { mutableStateOf(false) }
    val selectedClipIds = remember { mutableStateListOf<String>() }
    val recentEmojis = remember { mutableStateListOf<String>() }
    var screenshotBitmap by remember(recentScreenshotUri) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(recentScreenshotUri) {
        screenshotBitmap = ScreenshotClipboardHelper.loadThumbnail(context, recentScreenshotUri, 120)
    }

    fun syncClipboardHistory() {
        val updated = ScreenshotClipboardHelper.syncAllScreenshotSources(context)
        clipEntries.clear()
        clipEntries.addAll(updated)
        val validIds = updated.map { it.id }.toSet()
        selectedClipIds.removeAll { it !in validIds }
        if (clipEntries.isEmpty()) clipboardSelectionMode = false
    }

    fun syncRecentEmojis() {
        recentEmojis.clear()
        recentEmojis.addAll(KeyboardPrefs.getRecentEmojis(context))
    }

    LaunchedEffect(Unit) {
        syncClipboardHistory()
        syncRecentEmojis()
    }

    val waveDurationNanos = 2_850_000_000L
    val trailLifetimeNanos = 520_000_000L
    val bandWidthPx = with(density) { 225.dp.toPx() }
    val cornerRadiusPx = with(density) { 6.5.dp.toPx() }
    val borderStrokePx = with(density) { 1.05.dp.toPx() }
    val ambientBorderStrokePx = with(density) { 1.15.dp.toPx() }
    val ambientGlowStrokePx = with(density) { 2.15.dp.toPx() }
    val glowStrokePx = with(density) { 1.85.dp.toPx() }
    val swipeSlopPx = with(density) { 44.dp.toPx() }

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
        val accent = Color(KeyboardThemes.nextTapAccentInt(currentThemeIndex, idx))
        if (rgbEnabled && reflectWaveEnabled) {
            val colors = KeyboardThemes.nextTapWaveColorsInt(currentThemeIndex, idx, isRapidMultiTap).map { Color(it) }
            val now = System.nanoTime()
            frameTimeNanos = now
            waves.add(ActiveRgbWave(nextWaveId++, center, now, colors, accent))
            if (waves.size > 16) {
                waves.removeAt(0)
            }
        }
        return if (rgbEnabled) accent else activeTheme.accentColor
    }

    fun findLetterAt(pos: Offset): Pair<String, Rect>? {
        for ((_, pair) in letterRects) {
            if (pair.second.contains(pos)) return pair
        }
        return null
    }

    val effectiveTotalHeightDp = remember(keyboardSize, numberRowEnabled, isSymbolsMode) {
        val rowH = keyboardSize.keyRowHeightDp
        val numRowH = if (isSymbolsMode) rowH else (rowH * 0.90f).roundToInt()
        if (numberRowEnabled || isSymbolsMode) {
            (62 + numRowH + 4 * rowH).dp
        } else {
            (58 + 4 * rowH).dp
        }
    }

    val oneHandedWidthFraction = when (oneHandedMode) {
        OneHandedMode.OFF -> 1f
        OneHandedMode.LEFT, OneHandedMode.RIGHT -> 0.85f
    }
    val oneHandedAlignment = when (oneHandedMode) {
        OneHandedMode.OFF -> Alignment.Center
        OneHandedMode.LEFT -> Alignment.CenterStart
        OneHandedMode.RIGHT -> Alignment.CenterEnd
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(effectiveTotalHeightDp)
            .background(rootBg)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(oneHandedWidthFraction)
                .fillMaxHeight()
                .align(oneHandedAlignment)
                .onGloballyPositioned { keyboardCoords = it }
                .padding(horizontal = 2.dp, vertical = 3.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.5.dp)
            ) {
                // 1. Dynamic Samsung-Style Top Toolbar (NO quick emoji strip below!)
                if (panelMode == PreviewPanelMode.KEYBOARD) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (recentScreenshotUri != null) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(toolbarBtnBg)
                                    .border(0.9.dp, activeTheme.accentColor.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                                    .clickable { onUploadScreenshot(recentScreenshotUri) }
                                    .padding(horizontal = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val bmp = screenshotBitmap
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Screenshot Thumbnail",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                    )
                                } else {
                                    Icon(
                                        Icons.Default.ContentPaste,
                                        contentDescription = "Screenshot",
                                        tint = activeTheme.accentColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = "Tap to Upload",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = keyTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(specialBg)
                                        .clickable { onDismissScreenshot() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Dismiss Screenshot",
                                        tint = toolbarIconTint,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp, 32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(toolbarBtnBg)
                                    .border(0.8.dp, keyBorderColor, RoundedCornerShape(8.dp))
                                    .clickable {
                                        syncClipboardHistory()
                                        clipboardSelectionMode = false
                                        selectedClipIds.clear()
                                        panelMode = PreviewPanelMode.CLIPBOARD
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.ContentPaste, "Clipboard", tint = toolbarIconTint, modifier = Modifier.size(17.dp))
                            }
                        } else if (suggestions.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(toolbarBtnBg)
                                    .clickable { onClearSuggestions() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Toolbar",
                                    tint = toolbarIconTint,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp)
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                suggestions.forEachIndexed { idx, cand ->
                                    if (idx > 0) {
                                        Box(
                                            modifier = Modifier
                                                .width(1.dp)
                                                .height(18.dp)
                                                .background(keyBorderColor)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .widthIn(min = 72.dp)
                                            .fillMaxHeight()
                                            .clickable { onPickSuggestion(cand) }
                                            .padding(horizontal = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = cand,
                                            fontSize = 13.5.sp,
                                            fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Normal,
                                            color = if (idx == 0) activeTheme.accentColor else keyTextPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        } else {
                            // Samsung-style 4 clean toolbar vector icons (NO emojis)
                            ToolbarIconButton(
                                modifier = Modifier.weight(1f),
                                testTag = "kb_toolbar_emoji",
                                onClick = {
                                    syncRecentEmojis()
                                    panelMode = PreviewPanelMode.EMOJI
                                }
                            ) {
                                Icon(Icons.Default.EmojiEmotions, "Emojis", tint = toolbarIconTint, modifier = Modifier.size(20.dp))
                            }
                            ToolbarIconButton(
                                modifier = Modifier.weight(1f),
                                testTag = "kb_toolbar_translate",
                                onClick = { panelMode = PreviewPanelMode.MODES }
                            ) {
                                Icon(Icons.Default.Translate, "Typing Mode", tint = activeTheme.accentColor, modifier = Modifier.size(19.dp))
                            }
                            ToolbarIconButton(
                                modifier = Modifier.weight(1f),
                                testTag = "kb_toolbar_clipboard",
                                onClick = {
                                    syncClipboardHistory()
                                    panelMode = PreviewPanelMode.CLIPBOARD
                                }
                            ) {
                                Icon(Icons.Default.ContentPaste, "Clipboard", tint = toolbarIconTint, modifier = Modifier.size(19.dp))
                            }
                            ToolbarIconButton(
                                modifier = Modifier.weight(1f),
                                testTag = "kb_toolbar_settings",
                                onClick = {
                                    settingsStartCategory = SettingsCategory.GENERAL
                                    panelMode = PreviewPanelMode.SETTINGS
                                }
                            ) {
                                Icon(Icons.Default.Settings, "Settings", tint = toolbarIconTint, modifier = Modifier.size(19.dp))
                            }
                        }

                        // Sleek Non-Emoji Vector Microphone Button (NO RGB Glow, NO Tap Wave)
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (isListeningVoice) Color(0xFFE50014) else keyBg)
                                .border(
                                    1.dp,
                                    if (isListeningVoice) Color(0xFFFF2A40) else keyBorderColor,
                                    CircleShape
                                )
                                .clickable { onMicClick() }
                                .testTag("kb_mic_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = if (isListeningVoice) "Stop Voice Input" else "Start Voice Input",
                                tint = if (isListeningVoice) Color.White else toolbarIconTint,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        // Rightmost 3-Dots (•••) More Tools Menu Button
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(toolbarBtnBg)
                                .clickable { panelMode = PreviewPanelMode.MORE_TOOLS }
                                .testTag("kb_more_dots_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreHoriz,
                                contentDescription = "More Tools",
                                tint = toolbarIconTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                } else {
                    // Panel Header Bar (100% vector icons — NO emoji glyphs)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DashboardNavIcon(label = "←", active = false, accentColor = activeTheme.accentColor, isWhiteMode = isWhiteMode) {
                            clipboardSelectionMode = false; selectedClipIds.clear()
                            panelMode = PreviewPanelMode.KEYBOARD
                        }
                        DashboardNavVectorIcon(Icons.Default.EmojiEmotions, "Emojis", panelMode == PreviewPanelMode.EMOJI, activeTheme.accentColor, isWhiteMode) {
                            clipboardSelectionMode = false; selectedClipIds.clear()
                            syncRecentEmojis(); panelMode = PreviewPanelMode.EMOJI
                        }
                        DashboardNavVectorIcon(Icons.Default.ContentPaste, "Clipboard", panelMode == PreviewPanelMode.CLIPBOARD, activeTheme.accentColor, isWhiteMode) {
                            syncClipboardHistory(); panelMode = PreviewPanelMode.CLIPBOARD
                        }
                        DashboardNavIcon(label = "𝐀", active = panelMode == PreviewPanelMode.FONTS, accentColor = activeTheme.accentColor, isWhiteMode = isWhiteMode, isSerif = true) {
                            clipboardSelectionMode = false; selectedClipIds.clear()
                            panelMode = PreviewPanelMode.FONTS
                        }
                        DashboardNavIcon(label = "@#₹", active = panelMode == PreviewPanelMode.ALL_SYMBOLS, accentColor = activeTheme.accentColor, isWhiteMode = isWhiteMode) {
                            clipboardSelectionMode = false; selectedClipIds.clear()
                            panelMode = PreviewPanelMode.ALL_SYMBOLS
                        }
                        DashboardNavVectorIcon(Icons.Default.Settings, "Settings", panelMode == PreviewPanelMode.SETTINGS, activeTheme.accentColor, isWhiteMode) {
                            clipboardSelectionMode = false; selectedClipIds.clear()
                            panelMode = PreviewPanelMode.SETTINGS
                        }
                        DashboardNavVectorIcon(Icons.Default.MoreHoriz, "More Tools", panelMode == PreviewPanelMode.MORE_TOOLS, activeTheme.accentColor, isWhiteMode) {
                            clipboardSelectionMode = false; selectedClipIds.clear()
                            panelMode = PreviewPanelMode.MORE_TOOLS
                        }
                    }
                }

                // 2. Body Content by Active Panel
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (panelMode) {
                        PreviewPanelMode.MORE_TOOLS -> MoreToolsPanel(
                            typingMode = typingMode,
                            rgbEnabled = rgbEnabled,
                            appearance = appearance,
                            keyboardSize = keyboardSize,
                            accentColor = activeTheme.accentColor,
                            onOpenModes = { panelMode = PreviewPanelMode.MODES },
                            onOpenFonts = { panelMode = PreviewPanelMode.FONTS },
                            onOpenAllSymbols = { panelMode = PreviewPanelMode.ALL_SYMBOLS },
                            onOpenTextEdit = { panelMode = PreviewPanelMode.TEXT_EDIT },
                            onOpenNumpad = { panelMode = PreviewPanelMode.NUMPAD },
                            onToggleRgb = {
                                val next = !rgbEnabled
                                onToggleRgbEnabled(next)
                                if (next && !reflectWaveEnabled) {
                                    onToggleReflectWave(true)
                                }
                            },
                            onToggleAppearance = {
                                val next = if (appearance == KeyboardAppearance.DARK) KeyboardAppearance.WHITE else KeyboardAppearance.DARK
                                onSelectAppearance(next)
                            },
                            onOpenLayoutSettings = {
                                settingsStartCategory = SettingsCategory.LAYOUT
                                panelMode = PreviewPanelMode.SETTINGS
                            }
                        )

                        PreviewPanelMode.MODES -> ModesPanel(
                            typingMode = typingMode,
                            currentFontStyle = currentFontStyle,
                            isWhiteMode = isWhiteMode,
                            accentColor = activeTheme.accentColor,
                            onSelectTypingMode = {
                                onSelectTypingMode(it)
                                panelMode = PreviewPanelMode.KEYBOARD
                            },
                            onOpenFonts = { panelMode = PreviewPanelMode.FONTS }
                        )

                        PreviewPanelMode.FONTS -> FontsAndDesignsPanel(
                            currentFontStyle = currentFontStyle,
                            isWhiteMode = isWhiteMode,
                            accentColor = activeTheme.accentColor,
                            onSelectFontStyle = { style ->
                                onSelectFontStyle(style)
                                if (style != FontStyle.NORMAL && typingMode != TypingMode.ENGLISH) {
                                    onSelectTypingMode(TypingMode.ENGLISH)
                                }
                                panelMode = PreviewPanelMode.KEYBOARD
                            },
                            onInsertTextDesign = { txt ->
                                onDirectTextInsert(txt)
                                panelMode = PreviewPanelMode.KEYBOARD
                            }
                        )

                        PreviewPanelMode.ALL_SYMBOLS -> AllSymbolsPanel(
                            isWhiteMode = isWhiteMode,
                            accentColor = activeTheme.accentColor,
                            onInsertSymbol = { sym -> onDirectTextInsert(sym) }
                        )

                        PreviewPanelMode.EMOJI -> CategorizedEmojiPanel(
                            recentEmojis = recentEmojis,
                            isWhiteMode = isWhiteMode,
                            accentColor = activeTheme.accentColor,
                            onInsertEmoji = { em ->
                                KeyboardPrefs.recordRecentEmoji(context, em)
                                syncRecentEmojis()
                                onDirectTextInsert(em)
                            }
                        )

                        PreviewPanelMode.CLIPBOARD -> CleanClipboardPanel(
                            clipEntries = clipEntries,
                            isSelectionMode = clipboardSelectionMode,
                            selectedIds = selectedClipIds.toSet(),
                            isWhiteMode = isWhiteMode,
                            accentColor = activeTheme.accentColor,
                            hasAutoScreenshotAccess = hasAutoScreenshotAccess,
                            onRequestAutoScreenshotAccess = onRequestAutoScreenshotAccess,
                            onToggleSelectionMode = {
                                clipboardSelectionMode = !clipboardSelectionMode
                                if (!clipboardSelectionMode) selectedClipIds.clear()
                            },
                            onToggleSelectEntry = { id ->
                                if (id in selectedClipIds) selectedClipIds.remove(id) else selectedClipIds.add(id)
                            },
                            onSelectAllEntries = {
                                if (selectedClipIds.size == clipEntries.size && clipEntries.isNotEmpty()) {
                                    selectedClipIds.clear()
                                } else {
                                    selectedClipIds.clear()
                                    selectedClipIds.addAll(clipEntries.map { it.id })
                                }
                            },
                            onTogglePinEntry = { id ->
                                val updated = ScreenshotClipboardHelper.togglePinEntry(context, id)
                                clipEntries.clear()
                                clipEntries.addAll(updated)
                            },
                            onPinSelectedEntries = {
                                if (selectedClipIds.isNotEmpty()) {
                                    val idSet = selectedClipIds.toSet()
                                    val allPinned = clipEntries.filter { it.id in idSet }.all { it.pinned }
                                    val updated = ScreenshotClipboardHelper.pinEntries(context, idSet, !allPinned)
                                    clipEntries.clear()
                                    clipEntries.addAll(updated)
                                    clipboardSelectionMode = false
                                    selectedClipIds.clear()
                                }
                            },
                            onPasteText = { onDirectTextInsert(it) },
                            onUploadScreenshot = { uri ->
                                clipboardSelectionMode = false
                                selectedClipIds.clear()
                                onUploadScreenshot(uri)
                                panelMode = PreviewPanelMode.KEYBOARD
                            },
                            onDeleteEntry = { id ->
                                val updated = ScreenshotClipboardHelper.removeClipEntry(context, id)
                                clipEntries.clear()
                                clipEntries.addAll(updated)
                                selectedClipIds.remove(id)
                                if (clipEntries.isEmpty()) clipboardSelectionMode = false
                            },
                            onDeleteSelectedEntries = {
                                if (selectedClipIds.isNotEmpty()) {
                                    val updated = ScreenshotClipboardHelper.removeClipEntries(context, selectedClipIds.toSet())
                                    clipEntries.clear()
                                    clipEntries.addAll(updated)
                                    selectedClipIds.clear()
                                    clipboardSelectionMode = false
                                }
                            }
                        )

                        PreviewPanelMode.TEXT_EDIT -> TextEditingPanel(
                            isWhiteMode = isWhiteMode,
                            accentColor = activeTheme.accentColor,
                            onMoveCursor = onMoveCursor,
                            onSelectAll = onSelectAll,
                            onCopy = {
                                if (currentText.isNotEmpty()) {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("RGB Keyboard", currentText))
                                    val updated = ScreenshotClipboardHelper.addTextClip(context, currentText)
                                    clipEntries.clear()
                                    clipEntries.addAll(updated)
                                }
                            },
                            onPaste = {
                                syncClipboardHistory()
                                clipEntries.firstOrNull { it.type == ClipEntryType.TEXT && it.text.isNotBlank() }?.let {
                                    onDirectTextInsert(it.text)
                                }
                            },
                            onBackspace = onBackspace
                        )

                        PreviewPanelMode.SETTINGS -> CategorizedPreviewSettingsPanel(
                            initialCategory = settingsStartCategory,
                            typingMode = typingMode,
                            onSelectTypingMode = onSelectTypingMode,
                            currentThemeIndex = currentThemeIndex,
                            onSelectTheme = onSelectTheme,
                            rgbEnabled = rgbEnabled,
                            onToggleRgbEnabled = onToggleRgbEnabled,
                            appearance = appearance,
                            onSelectAppearance = onSelectAppearance,
                            spellCheckWaveEnabled = spellCheckWaveEnabled,
                            onToggleSpellCheckWave = onToggleSpellCheckWave,
                            glideTypingEnabled = glideTypingEnabled,
                            onToggleGlideTyping = onToggleGlideTyping,
                            autoSuggestionsEnabled = autoSuggestionsEnabled,
                            onToggleAutoSuggestions = onToggleAutoSuggestions,
                            autoConvertOnSpace = autoConvertOnSpace,
                            onToggleAutoConvert = onToggleAutoConvert,
                            keyPopupEnabled = keyPopupEnabled,
                            onToggleKeyPopup = onToggleKeyPopup,
                            reflectWaveEnabled = reflectWaveEnabled,
                            onToggleReflectWave = onToggleReflectWave,
                            borderGlowMode = borderGlowMode,
                            onSelectBorderGlowMode = onSelectBorderGlowMode,
                            keySoundEnabled = keySoundEnabled,
                            onToggleKeySound = onToggleKeySound,
                            keyVibrationEnabled = keyVibrationEnabled,
                            onToggleKeyVibration = onToggleKeyVibration,
                            voiceLanguage = voiceLanguage,
                            onToggleVoiceLanguage = onToggleVoiceLanguage,
                            numberRowEnabled = numberRowEnabled,
                            onToggleNumberRow = onToggleNumberRow,
                            keyboardSize = keyboardSize,
                            onSelectKeyboardSize = onSelectKeyboardSize,
                            oneHandedMode = oneHandedMode,
                            onSelectOneHandedMode = onSelectOneHandedMode,
                            accentColor = activeTheme.accentColor
                        )

                        PreviewPanelMode.NUMPAD -> {
                            val numRows = listOf(
                                listOf("1", "2", "3", "+"),
                                listOf("4", "5", "6", "-"),
                                listOf("7", "8", "9", "*"),
                                listOf(".", "0", "⌫", "⏎")
                            )
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                for ((ri, row) in numRows.withIndex()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        for ((ci, k) in row.withIndex()) {
                                            KeyboardKeyCap(
                                                keyId = "num_${ri}_$ci",
                                                label = k,
                                                hint = null,
                                                bgColor = if (k == "⌫" || k == "⏎") specialBg else keyBg,
                                                borderColor = keyBorderColor,
                                                textColor = if (k == "⏎") activeTheme.accentColor else keyTextPrimary,
                                                hintColor = keyTextSecondary,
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
                            val rowH = keyboardSize.keyRowHeightDp.dp
                            var rowsCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(2.5.dp)
                            ) {
                                // Letter / Symbol Rows wrapped with Glide Swipe detection (pivot + corner tracking)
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
                                                val startLetter = startHit.first.first().lowercaseChar()

                                                var dragging = false
                                                val samples = mutableListOf(
                                                    GlidePointSample(startLetter, startInRoot.x, startInRoot.y, SystemClock.uptimeMillis())
                                                )
                                                glideAccent = Color(KeyboardThemes.nextTapAccentInt(currentThemeIndex, tapColorCounter))

                                                while (true) {
                                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                                    if (event.changes.count { it.pressed } > 1) {
                                                        dragging = false
                                                        isGlideDragging = false
                                                        glideTrail.clear()
                                                        break
                                                    }
                                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                    if (!change.pressed) {
                                                        if (dragging) {
                                                            // Ensure final release point is locked to the finger's last key
                                                            val endPos = kCoords.localPositionOf(rCoords, change.position)
                                                            findLetterAt(endPos)?.let { endHit ->
                                                                val endCh = endHit.first.first().lowercaseChar()
                                                                samples.add(GlidePointSample(endCh, endPos.x, endPos.y, SystemClock.uptimeMillis()))
                                                            }
                                                            isGlideDragging = false
                                                            pressedKeyLabel = null
                                                            pressedKeyRect = null
                                                            val (rawPath, pivotPath) = KeyboardDataBank.extractGlidePivots(samples)
                                                            val candidates = HinglishTranslator.decodeGlidePath(rawPath, typingMode, pivotPath)
                                                            if (candidates.isNotEmpty()) {
                                                                onGlideWordCommitted(candidates)
                                                            }
                                                        }
                                                        break
                                                    }
                                                    val posInRoot = kCoords.localPositionOf(rCoords, change.position)
                                                    if (!dragging && hypot(posInRoot.x - startInRoot.x, posInRoot.y - startInRoot.y) > swipeSlopPx) {
                                                        val curHit = findLetterAt(posInRoot)
                                                        if (curHit != null && curHit.first.first().lowercaseChar() != startLetter) {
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
                                                            val ch = hit.first.first().lowercaseChar()
                                                            val nowMs = SystemClock.uptimeMillis()
                                                            val prevCh = samples.lastOrNull()?.letter
                                                            samples.add(GlidePointSample(ch, posInRoot.x, posInRoot.y, nowMs))
                                                            if (prevCh != ch) {
                                                                glideAccent = spawnSequentialWave(hit.second.center)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                    verticalArrangement = Arrangement.spacedBy(2.5.dp)
                                ) {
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
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(if (isSymbolsMode) rowH else (rowH * 0.90f)),
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            for (i in row0.indices) {
                                                val k = row0[i]
                                                KeyboardKeyCap(
                                                    keyId = "r0_$i",
                                                    label = k,
                                                    hint = null,
                                                    fontSizeSp = if (isSymbolsMode) 19 else 17,
                                                    bgColor = keyBg,
                                                    borderColor = keyBorderColor,
                                                    textColor = keyTextPrimary,
                                                    hintColor = keyTextSecondary,
                                                    modifier = Modifier.weight(1f),
                                                    keyboardCoordsProvider = { keyboardCoords },
                                                    onBoundsChanged = { id, rect ->
                                                        keyRects[id] = rect
                                                        letterRects.remove(id)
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
                                                        if (committed && !isGlideDragging) onCharPressed(k, false)
                                                    }
                                                )
                                            }
                                        }
                                    } else {
                                        keyRects.keys.filter { it.startsWith("r0_") }.forEach { keyRects.remove(it) }
                                    }

                                    // Row 1: QWERTY or Symbol Page Row 2
                                    val row1 = if (isSymbolsMode) {
                                        when (symbolPage) {
                                            0 -> KeyboardDataBank.symbolPage1Row2
                                            1 -> KeyboardDataBank.symbolPage2Row2
                                            else -> KeyboardDataBank.symbolPage3Row2
                                        }
                                    } else if (isUppercase) {
                                        listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P")
                                    } else {
                                        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
                                    }
                                    val hints = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(rowH),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        for (i in row1.indices) {
                                            val k = row1[i]
                                            KeyboardKeyCap(
                                                keyId = "r1_$i",
                                                label = k,
                                                hint = if (!isSymbolsMode && !numberRowEnabled) hints[i] else null,
                                                bgColor = keyBg,
                                                borderColor = keyBorderColor,
                                                textColor = keyTextPrimary,
                                                hintColor = keyTextSecondary,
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

                                    // Row 2: ASDFGHJKL (wider square-ish boxes) or Symbol Page Row 3
                                    val row2 = if (isSymbolsMode) {
                                        when (symbolPage) {
                                            0 -> KeyboardDataBank.symbolPage1Row3
                                            1 -> KeyboardDataBank.symbolPage2Row3
                                            else -> KeyboardDataBank.symbolPage3Row3
                                        }
                                    } else if (isUppercase) {
                                        listOf("A", "S", "D", "F", "G", "H", "J", "K", "L")
                                    } else {
                                        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(rowH)
                                            .padding(horizontal = if (isSymbolsMode) 0.dp else 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        if (isSymbolsMode) {
                                            // Page indicator/toggle key on left of row 3 in symbols mode
                                            KeyboardKeyCap(
                                                keyId = "r2_sympage",
                                                label = "${symbolPage + 1}/3",
                                                hint = null,
                                                fontSizeSp = 12,
                                                bgColor = specialBg,
                                                borderColor = keyBorderColor,
                                                textColor = activeTheme.accentColor,
                                                hintColor = keyTextSecondary,
                                                modifier = Modifier.weight(1.3f),
                                                keyboardCoordsProvider = { keyboardCoords },
                                                onBoundsChanged = { id, rect -> keyRects[id] = rect },
                                                onPressDown = { rect ->
                                                    pressedKeyRect = rect
                                                    pressedAccentColor = spawnSequentialWave(rect.center)
                                                },
                                                onPressRelease = { committed ->
                                                    pressedKeyRect = null
                                                    if (committed) symbolPage = (symbolPage + 1) % 3
                                                }
                                            )
                                        }
                                        for (i in row2.indices) {
                                            val k = row2[i]
                                            KeyboardKeyCap(
                                                keyId = "r2_$i",
                                                label = k,
                                                hint = null,
                                                bgColor = keyBg,
                                                borderColor = keyBorderColor,
                                                textColor = keyTextPrimary,
                                                hintColor = keyTextSecondary,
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
                                        if (isSymbolsMode) {
                                            KeyboardKeyCap(
                                                keyId = "r2_allsym",
                                                label = "All",
                                                hint = null,
                                                fontSizeSp = 12,
                                                bgColor = specialBg,
                                                borderColor = keyBorderColor,
                                                textColor = activeTheme.accentColor,
                                                hintColor = keyTextSecondary,
                                                modifier = Modifier.weight(1.3f),
                                                keyboardCoordsProvider = { keyboardCoords },
                                                onBoundsChanged = { id, rect -> keyRects[id] = rect },
                                                onPressDown = { rect ->
                                                    pressedKeyRect = rect
                                                    pressedAccentColor = spawnSequentialWave(rect.center)
                                                },
                                                onPressRelease = { committed ->
                                                    pressedKeyRect = null
                                                    if (committed) panelMode = PreviewPanelMode.ALL_SYMBOLS
                                                }
                                            )
                                        }
                                    }

                                    // Row 3: Shift + ZXCVBNM + Backspace (or Symbol Quick Row)
                                    val row3Letters = if (isSymbolsMode) {
                                        listOf("(", ")", "\"", "'", ":", ";", "/")
                                    } else if (isUppercase) {
                                        listOf("Z", "X", "C", "V", "B", "N", "M")
                                    } else {
                                        listOf("z", "x", "c", "v", "b", "n", "m")
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(rowH),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        KeyboardKeyCap(
                                            keyId = "r3_shift",
                                            label = if (isSymbolsMode) "${symbolPage + 1}/3" else if (isUppercase) "⇧" else "⬆",
                                            hint = null,
                                            fontSizeSp = if (isSymbolsMode) 13 else 18,
                                            bgColor = specialBg,
                                            borderColor = keyBorderColor,
                                            textColor = keyTextPrimary,
                                            hintColor = keyTextSecondary,
                                            modifier = Modifier.weight(1.25f),
                                            keyboardCoordsProvider = { keyboardCoords },
                                            onBoundsChanged = { id, rect -> keyRects[id] = rect },
                                            onPressDown = { rect ->
                                                pressedKeyRect = rect
                                                pressedAccentColor = spawnSequentialWave(rect.center)
                                            },
                                            onPressRelease = { committed ->
                                                pressedKeyRect = null
                                                if (committed && !isGlideDragging) {
                                                    if (isSymbolsMode) symbolPage = (symbolPage + 1) % 3
                                                    else isUppercase = !isUppercase
                                                }
                                            }
                                        )
                                        for (i in row3Letters.indices) {
                                            val k = row3Letters[i]
                                            KeyboardKeyCap(
                                                keyId = "r3_$i",
                                                label = k,
                                                hint = null,
                                                bgColor = keyBg,
                                                borderColor = keyBorderColor,
                                                textColor = keyTextPrimary,
                                                hintColor = keyTextSecondary,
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
                                            fontSizeSp = 18,
                                            bgColor = specialBg,
                                            borderColor = keyBorderColor,
                                            textColor = keyTextPrimary,
                                            hintColor = keyTextSecondary,
                                            modifier = Modifier.weight(1.25f),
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

                                // Row 4: !#1 | Mode | , | Space | . | ⏎ (Samsung bottom row)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(rowH),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    KeyboardKeyCap(
                                        keyId = "r4_sym",
                                        label = if (isSymbolsMode) "ABC" else "!#1",
                                        hint = null,
                                        fontSizeSp = 13,
                                        bgColor = specialBg,
                                        borderColor = keyBorderColor,
                                        textColor = keyTextPrimary,
                                        hintColor = keyTextSecondary,
                                        modifier = Modifier.weight(1.25f),
                                        keyboardCoordsProvider = { keyboardCoords },
                                        onBoundsChanged = { id, rect -> keyRects[id] = rect },
                                        onPressDown = { rect ->
                                            pressedKeyRect = rect
                                            pressedAccentColor = spawnSequentialWave(rect.center)
                                        },
                                        onPressRelease = { committed ->
                                            pressedKeyRect = null
                                            if (committed) {
                                                isSymbolsMode = !isSymbolsMode
                                                symbolPage = 0
                                            }
                                        }
                                    )
                                    KeyboardKeyCap(
                                        keyId = "r4_mode",
                                        label = typingMode.shortBadge,
                                        hint = null,
                                        fontSizeSp = 13,
                                        bgColor = specialBg,
                                        borderColor = keyBorderColor,
                                        textColor = activeTheme.accentColor,
                                        hintColor = keyTextSecondary,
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
                                    KeyboardKeyCap(
                                        keyId = "r4_comma",
                                        label = ",",
                                        hint = null,
                                        fontSizeSp = 18,
                                        bgColor = specialBg,
                                        borderColor = keyBorderColor,
                                        textColor = keyTextPrimary,
                                        hintColor = keyTextSecondary,
                                        modifier = Modifier.weight(0.85f),
                                        keyboardCoordsProvider = { keyboardCoords },
                                        onBoundsChanged = { id, rect -> keyRects[id] = rect },
                                        onPressDown = { rect ->
                                            pressedKeyRect = rect
                                            pressedAccentColor = spawnSequentialWave(rect.center)
                                        },
                                        onPressRelease = { committed ->
                                            pressedKeyRect = null
                                            if (committed) onPunctuationPressed(",")
                                        }
                                    )
                                    val spaceLabel = when (typingMode) {
                                        TypingMode.HINGLISH_TO_HINDI -> "abc → हिंदी"
                                        TypingMode.HINGLISH_TO_ENGLISH -> "Hinglish → English"
                                        TypingMode.ENGLISH -> "English (India)"
                                    }
                                    KeyboardKeyCap(
                                        keyId = "r4_space",
                                        label = spaceLabel,
                                        hint = null,
                                        fontSizeSp = 12,
                                        bgColor = keyBg,
                                        borderColor = keyBorderColor,
                                        textColor = keyTextSecondary,
                                        hintColor = keyTextSecondary,
                                        modifier = Modifier.weight(3.55f),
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
                                        bgColor = specialBg,
                                        borderColor = keyBorderColor,
                                        textColor = keyTextPrimary,
                                        hintColor = keyTextSecondary,
                                        modifier = Modifier.weight(0.85f),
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
                                        bgColor = specialBg,
                                        borderColor = keyBorderColor,
                                        textColor = activeTheme.accentColor,
                                        hintColor = keyTextSecondary,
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
                    if (borderGlowMode != BorderGlowMode.OFF) {
                        val glowColors = KeyboardThemes.borderColorsForMode(borderGlowMode).map { Color(it) }
                        if (borderGlowMode == BorderGlowMode.RAINBOW && glowColors.isNotEmpty()) {
                            val ambientBrush = Brush.linearGradient(
                                colors = glowColors,
                                start = Offset.Zero,
                                end = Offset(size.width, size.height),
                                tileMode = TileMode.Clamp
                            )
                            for (r in activeKeys) {
                                drawRoundRect(
                                    brush = ambientBrush,
                                    topLeft = r.topLeft,
                                    size = Size(r.width, r.height),
                                    cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                                    alpha = 0.24f,
                                    style = Stroke(width = ambientGlowStrokePx)
                                )
                                drawRoundRect(
                                    brush = ambientBrush,
                                    topLeft = r.topLeft,
                                    size = Size(r.width, r.height),
                                    cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                                    alpha = 0.95f,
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
                                    alpha = 0.26f,
                                    style = Stroke(width = ambientGlowStrokePx)
                                )
                                drawRoundRect(
                                    color = solidColor,
                                    topLeft = r.topLeft,
                                    size = Size(r.width, r.height),
                                    cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                                    alpha = 0.96f,
                                    style = Stroke(width = ambientBorderStrokePx)
                                )
                            }
                        }
                    }

                    if (rgbEnabled && reflectWaveEnabled) {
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

                    if (rgbEnabled && reflectWaveEnabled) {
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
                    }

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
                val popupW = with(density) { 44.dp.toPx() }
                val popupH = with(density) { 50.dp.toPx() }
                val containerW = keyboardCoords?.size?.width?.toFloat() ?: 1000f
                val targetX = (popupAnchor.center.x - popupW / 2f).coerceIn(4f, (containerW - popupW - 4f).coerceAtLeast(4f))
                val targetY = (popupAnchor.top - popupH - with(density) { 4.dp.toPx() }).coerceAtLeast(2f)

                Box(
                    modifier = Modifier
                        .zIndex(10f)
                        .offset { IntOffset(targetX.roundToInt(), targetY.roundToInt()) }
                        .size(44.dp, 50.dp)
                        .background(popupBg, RoundedCornerShape(9.dp))
                        .border(0.9.dp, if (rgbEnabled) pressedAccentColor else keyBorderColor, RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = popupLabel, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = popupTextColor)
                }
            }
        }
    }
}

@Composable
private fun ToolbarIconButton(
    modifier: Modifier = Modifier,
    testTag: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun RowScope.DashboardNavIcon(
    label: String,
    active: Boolean,
    accentColor: Color,
    isWhiteMode: Boolean,
    isSerif: Boolean = false,
    onClick: () -> Unit
) {
    val inactiveTint = if (isWhiteMode) Color(0xFF2B3040) else Color(0xFFE6E8F0)
    val activeBg = if (isWhiteMode) Color(0xFFFFFFFF) else Color(0xFF1E222E)
    Box(
        modifier = Modifier
            .weight(1f)
            .height(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) activeBg else Color.Transparent)
            .then(if (active) Modifier.border(0.9.dp, accentColor, RoundedCornerShape(8.dp)) else Modifier)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = if (isSerif) 16.sp else 13.5.sp,
            fontFamily = if (isSerif) FontFamily.Serif else FontFamily.Default,
            color = if (active) accentColor else inactiveTint,
            maxLines = 1
        )
    }
}

@Composable
private fun RowScope.DashboardNavVectorIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    accentColor: Color,
    isWhiteMode: Boolean,
    onClick: () -> Unit
) {
    val inactiveTint = if (isWhiteMode) Color(0xFF2B3040) else Color(0xFFE6E8F0)
    val activeBg = if (isWhiteMode) Color(0xFFFFFFFF) else Color(0xFF1E222E)
    Box(
        modifier = Modifier
            .weight(1f)
            .height(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) activeBg else Color.Transparent)
            .then(if (active) Modifier.border(0.9.dp, accentColor, RoundedCornerShape(8.dp)) else Modifier)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) accentColor else inactiveTint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun KeyboardKeyCap(
    keyId: String,
    label: String,
    hint: String?,
    modifier: Modifier = Modifier,
    fontSizeSp: Int = 22,
    bgColor: Color = Color(0xFF1A1B22),
    borderColor: Color = Color(0xFF20222C),
    textColor: Color = Color.White,
    hintColor: Color = Color(0xFF8A8D9A),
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
            .clip(RoundedCornerShape(7.dp))
            .background(bgColor)
            .border(0.75.dp, borderColor, RoundedCornerShape(7.dp))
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
            fontWeight = FontWeight.Medium,
            color = textColor,
            textAlign = TextAlign.Center
        )
        if (hint != null) {
            Text(
                text = hint,
                fontSize = 9.5.sp,
                color = hintColor,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 3.5.dp, top = 1.dp)
            )
        }
    }
}
