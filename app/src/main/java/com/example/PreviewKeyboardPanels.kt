package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun selectedFgColor(bg: Color): Color =
    if (KeyboardThemes.isLightAccent(bg.toArgb())) Color(0xFF081420) else Color.White

private data class PanelPalette(
    val cardBg: Color,
    val selectedBg: Color,
    val tileBg: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

private fun panelPalette(isWhiteMode: Boolean): PanelPalette {
    return if (isWhiteMode) {
        PanelPalette(
            cardBg = Color(0xFFFFFFFF),
            selectedBg = Color(0xFFE7EEFA),
            tileBg = Color(0xFFF3F5F9),
            border = Color(0xFFD0D5E0),
            textPrimary = Color(0xFF14161F),
            textSecondary = Color(0xFF5D6375)
        )
    } else {
        PanelPalette(
            cardBg = Color(0xFF161822),
            selectedBg = Color(0xFF1D2332),
            tileBg = Color(0xFF212433),
            border = Color(0xFF282B3B),
            textPrimary = Color.White,
            textSecondary = Color(0xFF9DA2B3)
        )
    }
}

@Composable
internal fun MoreToolsPanel(
    typingMode: TypingMode,
    rgbEnabled: Boolean,
    appearance: KeyboardAppearance,
    keyboardSize: KeyboardSize,
    accentColor: Color,
    onOpenModes: () -> Unit,
    onOpenFonts: () -> Unit,
    onOpenAllSymbols: () -> Unit,
    onOpenTextEdit: () -> Unit,
    onOpenNumpad: () -> Unit,
    onToggleRgb: () -> Unit,
    onToggleAppearance: () -> Unit,
    onOpenLayoutSettings: () -> Unit
) {
    val pal = panelPalette(appearance == KeyboardAppearance.WHITE)
    val tools = listOf(
        Triple("A⇄अ", "Modes\n${typingMode.shortBadge}", onOpenModes),
        Triple("𝐀", "Stylish\nFonts", onOpenFonts),
        Triple("@#₹", "All\nSymbols", onOpenAllSymbols),
        Triple("✥", "Text\nEditing", onOpenTextEdit),
        Triple("1234", "Num\nPad", onOpenNumpad),
        Triple("RGB", if (rgbEnabled) "RGB\nON" else "RGB\nOFF", onToggleRgb),
        Triple(if (appearance == KeyboardAppearance.WHITE) "☀" else "☾", "${appearance.label}\nMode", onToggleAppearance),
        Triple("↕", "Size\n${keyboardSize.label}", onOpenLayoutSettings)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (row in tools.chunked(4)) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for ((icon, title, action) in row) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(12.dp))
                            .background(pal.cardBg)
                            .border(0.75.dp, pal.border, RoundedCornerShape(12.dp))
                            .clickable { action() }
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(pal.tileBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = icon, fontSize = if (icon == "RGB") 11.5.sp else 15.sp, color = pal.textPrimary, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = title,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            color = pal.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ModesPanel(
    typingMode: TypingMode,
    currentFontStyle: FontStyle,
    isWhiteMode: Boolean,
    accentColor: Color,
    onSelectTypingMode: (TypingMode) -> Unit,
    onOpenFonts: () -> Unit
) {
    val pal = panelPalette(isWhiteMode)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ModeTileCard(
                title = "abc → हिंदी",
                line1 = "dog → डॉग",
                line2 = "cat → कैट",
                selected = typingMode == TypingMode.HINGLISH_TO_HINDI,
                pal = pal,
                accentColor = accentColor,
                modifier = Modifier.weight(1f)
            ) { onSelectTypingMode(TypingMode.HINGLISH_TO_HINDI) }

            ModeTileCard(
                title = "Hinglish → English",
                line1 = "kya haal hai",
                line2 = "→ How are you?",
                selected = typingMode == TypingMode.HINGLISH_TO_ENGLISH,
                pal = pal,
                accentColor = accentColor,
                modifier = Modifier.weight(1f)
            ) { onSelectTypingMode(TypingMode.HINGLISH_TO_ENGLISH) }
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ModeTileCard(
                title = "English",
                line1 = "q w e r t y",
                line2 = "Glide & Suggest",
                selected = typingMode == TypingMode.ENGLISH,
                pal = pal,
                accentColor = accentColor,
                modifier = Modifier.weight(1f)
            ) { onSelectTypingMode(TypingMode.ENGLISH) }

            ModeTileCard(
                title = "𝐀 Fonts (${currentFontStyle.displayName})",
                line1 = "𝐁𝐨𝐥𝐝  𝐼𝑡𝑎𝑙𝑖𝑐",
                line2 = "𝔊𝔬𝔱𝔥𝔦𝔠  🅑🅤🅑🅑🅛🅔",
                selected = currentFontStyle != FontStyle.NORMAL,
                pal = pal,
                accentColor = accentColor,
                modifier = Modifier.weight(1f)
            ) { onOpenFonts() }
        }
    }
}

@Composable
private fun ModeTileCard(
    title: String,
    line1: String,
    line2: String,
    selected: Boolean,
    pal: PanelPalette,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) pal.selectedBg else pal.cardBg)
            .border(
                if (selected) 1.3.dp else 0.75.dp,
                if (selected) accentColor else pal.border,
                RoundedCornerShape(10.dp)
            )
            .clickable { onClick() }
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.textPrimary, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(text = line1, fontSize = 11.sp, color = pal.textSecondary, maxLines = 1)
        Text(text = line2, fontSize = 10.5.sp, color = accentColor, maxLines = 1)
    }
}

@Composable
internal fun FontsAndDesignsPanel(
    currentFontStyle: FontStyle,
    isWhiteMode: Boolean,
    accentColor: Color,
    onSelectFontStyle: (FontStyle) -> Unit,
    onInsertTextDesign: (String) -> Unit
) {
    val pal = panelPalette(isWhiteMode)
    var subTab by remember { mutableStateOf(0) } // 0 = Fonts, 1 = Text Designs
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("Unicode Fonts (${FontStyle.entries.size})", "Text Designs & Art").forEachIndexed { idx, label ->
                val selected = subTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) accentColor else pal.cardBg)
                        .border(0.75.dp, if (selected) accentColor else pal.border, RoundedCornerShape(8.dp))
                        .clickable { subTab = idx },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) selectedFgColor(accentColor) else pal.textPrimary
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        if (subTab == 0) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                for (pair in FontStyle.entries.chunked(2)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        for (style in pair) {
                            val selected = style == currentFontStyle
                            val sample = if (style == FontStyle.NORMAL) "Normal abc" else UnicodeFontUtil.convert("Abc 123", style)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) pal.selectedBg else pal.cardBg)
                                    .border(
                                        if (selected) 1.2.dp else 0.7.dp,
                                        if (selected) accentColor else pal.border,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { onSelectFontStyle(style) }
                                    .padding(horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(style.displayName, fontSize = 12.sp, color = if (selected) accentColor else pal.textPrimary, maxLines = 1)
                                Text(sample, fontSize = 10.sp, color = pal.textSecondary, maxLines = 1)
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                for (pair in KeyboardDataBank.textDesignPresets.chunked(2)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        for (preset in pair) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(pal.cardBg)
                                    .border(0.7.dp, pal.border, RoundedCornerShape(8.dp))
                                    .clickable { onInsertTextDesign(preset.insertText) }
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(preset.label, fontSize = 11.5.sp, color = pal.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
internal fun AllSymbolsPanel(
    isWhiteMode: Boolean,
    accentColor: Color,
    onInsertSymbol: (String) -> Unit
) {
    val pal = panelPalette(isWhiteMode)
    var selectedCatIdx by remember { mutableStateOf(0) }
    val categories = KeyboardDataBank.allSymbolCategories
    val current = categories.getOrElse(selectedCatIdx) { categories[0] }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            categories.forEachIndexed { idx, cat ->
                val selected = idx == selectedCatIdx
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) accentColor else pal.cardBg)
                        .border(0.75.dp, if (selected) accentColor else pal.border, RoundedCornerShape(8.dp))
                        .clickable { selectedCatIdx = idx }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = cat.title,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) selectedFgColor(accentColor) else pal.textPrimary
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (chunk in current.symbols.chunked(8)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (sym in chunk) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(pal.cardBg)
                                .border(0.7.dp, pal.border, RoundedCornerShape(7.dp))
                                .clickable { onInsertSymbol(sym) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = sym, fontSize = 17.sp, color = pal.textPrimary)
                        }
                    }
                    repeat(8 - chunk.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
internal fun CategorizedEmojiPanel(
    recentEmojis: List<String>,
    isWhiteMode: Boolean,
    accentColor: Color,
    onInsertEmoji: (String) -> Unit
) {
    val pal = panelPalette(isWhiteMode)
    var selectedCatIdx by remember { mutableStateOf(if (recentEmojis.isNotEmpty()) 0 else 1) }
    val categories = KeyboardDataBank.emojiCategories
    val activeCategory = categories.getOrElse(selectedCatIdx) { categories[1] }
    val emojisToShow = if (activeCategory.id == "recent") {
        recentEmojis.ifEmpty { categories[1].emojis.take(16) }
    } else {
        activeCategory.emojis
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            categories.forEachIndexed { idx, cat ->
                val selected = idx == selectedCatIdx
                Box(
                    modifier = Modifier
                        .size(34.dp, 30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) pal.selectedBg else Color.Transparent)
                        .then(if (selected) Modifier.border(1.dp, accentColor, RoundedCornerShape(8.dp)) else Modifier)
                        .clickable { selectedCatIdx = idx },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = cat.icon, fontSize = 16.sp)
                }
            }
        }

        Text(
            text = activeCategory.title,
            fontSize = 10.5.sp,
            color = pal.textSecondary,
            modifier = Modifier.padding(start = 6.dp, bottom = 3.dp)
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (chunk in emojisToShow.chunked(8)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (em in chunk) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(pal.cardBg)
                                .clickable { onInsertEmoji(em) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(em, fontSize = 20.sp)
                        }
                    }
                    repeat(8 - chunk.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CleanClipboardPanel(
    clipEntries: List<ClipEntry>,
    isSelectionMode: Boolean,
    selectedIds: Set<String>,
    isWhiteMode: Boolean,
    accentColor: Color,
    hasAutoScreenshotAccess: Boolean = true,
    onRequestAutoScreenshotAccess: () -> Unit = {},
    onToggleSelectionMode: () -> Unit,
    onToggleSelectEntry: (String) -> Unit,
    onSelectAllEntries: () -> Unit,
    onTogglePinEntry: (String) -> Unit,
    onPinSelectedEntries: () -> Unit,
    onPasteText: (String) -> Unit,
    onUploadScreenshot: (String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onDeleteSelectedEntries: () -> Unit
) {
    val context = LocalContext.current
    val pal = panelPalette(isWhiteMode)

    if (clipEntries.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.ContentPaste,
                contentDescription = "Empty Clipboard",
                tint = pal.textSecondary.copy(alpha = 0.25f),
                modifier = Modifier.size(32.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Copied text & screenshots appear here",
                fontSize = 11.sp,
                color = pal.textSecondary.copy(alpha = 0.7f)
            )
            if (!hasAutoScreenshotAccess) {
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(pal.cardBg)
                        .border(0.9.dp, accentColor, RoundedCornerShape(10.dp))
                        .clickable { onRequestAutoScreenshotAccess() }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Enable Auto-Screenshot Capture",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Slim header: clean count + Select pill when idle; multi-select controls when active
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (!isSelectionMode) {
                val pinnedCount = clipEntries.count { it.pinned }
                val countLabel = if (pinnedCount > 0) {
                    "Clipboard (${clipEntries.size}) • $pinnedCount pinned"
                } else {
                    "Clipboard (${clipEntries.size})"
                }
                Text(
                    text = countLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = pal.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 4.dp)
                )
                if (!hasAutoScreenshotAccess) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(7.dp))
                            .background(pal.cardBg)
                            .border(0.8.dp, accentColor, RoundedCornerShape(7.dp))
                            .clickable { onRequestAutoScreenshotAccess() }
                            .padding(horizontal = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("+ Auto Shot", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = accentColor)
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(7.dp))
                        .background(pal.cardBg)
                        .border(0.8.dp, pal.border, RoundedCornerShape(7.dp))
                        .clickable { onToggleSelectionMode() }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Select", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = pal.textPrimary)
                }
            } else {
                val selCount = selectedIds.size
                val allSelected = selCount == clipEntries.size && clipEntries.isNotEmpty()
                val allSelectedPinned = selCount > 0 && clipEntries.filter { it.id in selectedIds }.all { it.pinned }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(7.dp))
                        .background(pal.cardBg)
                        .border(0.8.dp, pal.border, RoundedCornerShape(7.dp))
                        .clickable { onSelectAllEntries() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (allSelected) "None" else "All", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = pal.textPrimary)
                }
                Box(
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(7.dp))
                        .background(pal.cardBg)
                        .border(0.8.dp, accentColor, RoundedCornerShape(7.dp))
                        .clickable { onPinSelectedEntries() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        when {
                            selCount > 0 && allSelectedPinned -> "Unpin ($selCount)"
                            selCount > 0 -> "Pin ($selCount)"
                            else -> "Pin"
                        },
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1.15f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(7.dp))
                        .background(pal.cardBg)
                        .border(0.8.dp, if (selCount > 0) Color(0xFFE53935) else pal.border, RoundedCornerShape(7.dp))
                        .clickable { onDeleteSelectedEntries() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (selCount > 0) "Delete ($selCount)" else "Delete",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selCount > 0) Color(0xFFE53935) else pal.textSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(0.85f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(7.dp))
                        .background(accentColor)
                        .clickable { onToggleSelectionMode() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Done", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = selectedFgColor(accentColor))
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (pair in clipEntries.chunked(2)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (entry in pair) {
                        val isSelected = isSelectionMode && (entry.id in selectedIds)
                        val boxBg = when {
                            isSelected -> pal.selectedBg
                            entry.pinned -> pal.selectedBg
                            else -> pal.cardBg
                        }
                        val boxBorder = when {
                            isSelected || entry.pinned -> accentColor
                            else -> pal.border
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(boxBg)
                                .border(if (isSelected || entry.pinned) 1.dp else 0.75.dp, boxBorder, RoundedCornerShape(9.dp))
                                .combinedClickable(
                                    onClick = {
                                        if (isSelectionMode) {
                                            onToggleSelectEntry(entry.id)
                                        } else if (entry.type == ClipEntryType.IMAGE) {
                                            onUploadScreenshot(entry.imageUri)
                                        } else {
                                            onPasteText(entry.text)
                                        }
                                    },
                                    onLongClick = {
                                        if (!isSelectionMode) onToggleSelectionMode()
                                        onToggleSelectEntry(entry.id)
                                    }
                                )
                        ) {
                            if (entry.type == ClipEntryType.IMAGE) {
                                val bmp = remember(entry.imageUri) {
                                    ScreenshotClipboardHelper.loadThumbnail(context, entry.imageUri, 160)
                                }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = entry.label,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.ContentPaste,
                                        contentDescription = entry.label,
                                        tint = accentColor,
                                        modifier = Modifier.size(22.dp).align(Alignment.Center)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.BottomCenter)
                                        .background(Color(0x990B0E17))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = entry.label.ifBlank { "Screenshot" },
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                val cleanedText = remember(entry.text) {
                                    entry.text.replace(Regex("\\s+"), " ").trim()
                                }
                                var fittedSp by remember(entry.id, cleanedText) {
                                    mutableFloatStateOf(initialClipFontSizeSp(cleanedText.length))
                                }
                                val endPad = if (isSelectionMode || entry.pinned) 22.dp else 7.dp
                                Text(
                                    text = cleanedText,
                                    fontSize = fittedSp.sp,
                                    lineHeight = (fittedSp * 1.12f).sp,
                                    color = pal.textPrimary,
                                    overflow = TextOverflow.Ellipsis,
                                    onTextLayout = { result ->
                                        if (result.hasVisualOverflow && fittedSp > 5.2f) {
                                            fittedSp = (fittedSp - 0.6f).coerceAtLeast(5.2f)
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 7.dp, top = 6.dp, end = endPad, bottom = 5.dp)
                                )
                            }

                            // ONLY show pin icon when entry.pinned == true (NO pin icon on unpinned boxes)
                            if (isSelectionMode) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) accentColor else Color(0xB01A1D28))
                                        .border(1.dp, if (isSelected) accentColor else pal.border, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Text("✓", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = selectedFgColor(accentColor))
                                    }
                                }
                            } else if (entry.pinned) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xCC161822))
                                        .border(0.9.dp, accentColor, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_pin_clean),
                                        contentDescription = "Pinned",
                                        tint = accentColor,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private fun initialClipFontSizeSp(length: Int): Float = when {
    length <= 36 -> 11.5f
    length <= 75 -> 9.8f
    length <= 130 -> 8.2f
    length <= 220 -> 7.0f
    else -> 5.8f
}

@Composable
internal fun TextEditingPanel(
    isWhiteMode: Boolean,
    accentColor: Color,
    onMoveCursor: (Int, Int) -> Unit,
    onSelectAll: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onBackspace: () -> Unit
) {
    val pal = panelPalette(isWhiteMode)
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1.2f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Spacer(Modifier.weight(1f))
                EditPadButton(Modifier.weight(1f), pal, accentColor, { Icon(Icons.Default.KeyboardArrowUp, "Up", tint = pal.textPrimary) }) { onMoveCursor(0, -1) }
                Spacer(Modifier.weight(1f))
            }
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EditPadButton(Modifier.weight(1f), pal, accentColor, { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Left", tint = pal.textPrimary) }) { onMoveCursor(-1, 0) }
                EditPadButton(Modifier.weight(1f), pal, accentColor, { Icon(Icons.Default.KeyboardArrowDown, "Down", tint = pal.textPrimary) }) { onMoveCursor(0, 1) }
                EditPadButton(Modifier.weight(1f), pal, accentColor, { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Right", tint = pal.textPrimary) }) { onMoveCursor(1, 0) }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EditActionTile(Modifier.weight(1f), "Select All", Icons.Default.SelectAll, pal, accentColor, onSelectAll)
                EditActionTile(Modifier.weight(1f), "Copy", Icons.Default.ContentCopy, pal, accentColor, onCopy)
            }
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EditActionTile(Modifier.weight(1f), "Paste", Icons.Default.ContentPaste, pal, accentColor, onPaste)
                EditActionTile(Modifier.weight(1f), "Delete", Icons.Default.ContentCut, pal, accentColor, onBackspace)
            }
        }
    }
}

@Composable
private fun EditPadButton(
    modifier: Modifier,
    pal: PanelPalette,
    accentColor: Color,
    content: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(pal.cardBg)
            .border(0.8.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun EditActionTile(
    modifier: Modifier,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    pal: PanelPalette,
    accentColor: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(pal.cardBg)
            .border(0.8.dp, pal.border, RoundedCornerShape(10.dp))
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = accentColor, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 10.5.sp, color = pal.textPrimary)
    }
}

@Composable
internal fun CategorizedPreviewSettingsPanel(
    initialCategory: SettingsCategory,
    typingMode: TypingMode,
    onSelectTypingMode: (TypingMode) -> Unit,
    currentThemeIndex: Int,
    onSelectTheme: (Int) -> Unit,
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
    accentColor: Color
) {
    val pal = panelPalette(appearance == KeyboardAppearance.WHITE)
    var category by remember(initialCategory) { mutableStateOf(initialCategory) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (cat in SettingsCategory.entries) {
                val selected = cat == category
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) accentColor else pal.cardBg)
                        .border(0.75.dp, if (selected) accentColor else pal.border, RoundedCornerShape(8.dp))
                        .clickable { category = cat },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = cat.shortLabel,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) selectedFgColor(accentColor) else pal.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            when (category) {
                SettingsCategory.GENERAL -> {
                    Text("Typing Language Mode", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = pal.textSecondary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (mode in TypingMode.entries) {
                            val selected = mode == typingMode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) pal.selectedBg else pal.cardBg)
                                    .border(if (selected) 1.1.dp else 0.7.dp, if (selected) accentColor else pal.border, RoundedCornerShape(8.dp))
                                    .clickable { onSelectTypingMode(mode) }
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(mode.label, fontSize = 10.5.sp, color = if (selected) accentColor else pal.textPrimary, maxLines = 1)
                            }
                        }
                    }
                    CompactToggleCard("Key Tap Sound", "Play crisp click sound on taps", keySoundEnabled, pal, accentColor) {
                        onToggleKeySound(!keySoundEnabled)
                    }
                    CompactToggleCard("Key Tap Vibration", "Haptic vibration feedback", keyVibrationEnabled, pal, accentColor) {
                        onToggleKeyVibration(!keyVibrationEnabled)
                    }
                    CompactToggleCard(
                        "Voice Mic Language",
                        if (voiceLanguage == "hi-IN") "Hindi (hi-IN)" else "English / Hinglish (en-IN)",
                        voiceLanguage == "hi-IN",
                        pal,
                        accentColor
                    ) { onToggleVoiceLanguage() }
                }

                SettingsCategory.TYPING -> {
                    CompactToggleCard("Red Spell-Check Wave", "Underline misspelled words only", spellCheckWaveEnabled, pal, accentColor) {
                        onToggleSpellCheckWave(!spellCheckWaveEnabled)
                    }
                    CompactToggleCard("Glide Typing (Swipe)", "Accurate start-to-end swipe decoding", glideTypingEnabled, pal, accentColor) {
                        onToggleGlideTyping(!glideTypingEnabled)
                    }
                    CompactToggleCard("Auto-Suggestions Bar", "3 smart word suggestions while typing", autoSuggestionsEnabled, pal, accentColor) {
                        onToggleAutoSuggestions(!autoSuggestionsEnabled)
                    }
                    CompactToggleCard("Auto-Convert on Space", "Convert Hinglish word on Space", autoConvertOnSpace, pal, accentColor) {
                        onToggleAutoConvert(!autoConvertOnSpace)
                    }
                    CompactToggleCard("Key Press Popup", "Floating key badge on tap", keyPopupEnabled, pal, accentColor) {
                        onToggleKeyPopup(!keyPopupEnabled)
                    }
                }

                SettingsCategory.RGB_GLOW -> {
                    CompactToggleCard("RGB Lighting", "Turn typing ocean-wave lighting ON or OFF", rgbEnabled, pal, accentColor) {
                        val next = !rgbEnabled
                        onToggleRgbEnabled(next)
                        if (next && !reflectWaveEnabled) {
                            onToggleReflectWave(true)
                        }
                    }
                    Text("Keyboard Background Mode", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = pal.textSecondary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (ap in KeyboardAppearance.entries) {
                            val selected = ap == appearance
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) accentColor else pal.cardBg)
                                    .border(0.8.dp, if (selected) accentColor else pal.border, RoundedCornerShape(8.dp))
                                    .clickable { onSelectAppearance(ap) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("${ap.label} Mode", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = if (selected) selectedFgColor(accentColor) else pal.textPrimary)
                            }
                        }
                    }
                    CompactToggleCard("Tap Reflect Wave", "Deep Red → Blue → Green → Yellow border waves", rgbEnabled && reflectWaveEnabled, pal, accentColor) {
                        val next = !(rgbEnabled && reflectWaveEnabled)
                        if (next && !rgbEnabled) {
                            onToggleRgbEnabled(true)
                        }
                        onToggleReflectWave(next)
                    }
                    Text("Always-On Key Border Glow", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = pal.textSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        for (mode in BorderGlowMode.entries) {
                            val selected = mode == borderGlowMode
                            val chipColor = Color(mode.previewHex)
                            Box(
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) chipColor else pal.cardBg)
                                    .border(0.8.dp, if (selected) chipColor else pal.border, RoundedCornerShape(8.dp))
                                    .clickable {
                                        onSelectBorderGlowMode(mode)
                                    }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    mode.label,
                                    fontSize = 11.sp,
                                    color = if (selected) selectedFgColor(chipColor) else pal.textPrimary
                                )
                            }
                        }
                    }
                    Text("Tap Wave Palette", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = pal.textSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val isWaveOff = !reflectWaveEnabled || !rgbEnabled
                        Box(
                            modifier = Modifier
                                .height(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isWaveOff) Color(0xFF2B2E3D) else pal.cardBg)
                                .border(0.8.dp, if (isWaveOff) accentColor else pal.border, RoundedCornerShape(8.dp))
                                .clickable { onToggleReflectWave(false) }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Off",
                                fontSize = 11.sp,
                                fontWeight = if (isWaveOff) FontWeight.Bold else FontWeight.Normal,
                                color = if (isWaveOff) Color.White else pal.textPrimary
                            )
                        }
                        KeyboardThemes.all.forEachIndexed { idx, th ->
                            val selected = !isWaveOff && idx == currentThemeIndex
                            Box(
                                modifier = Modifier
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) th.accentColor else pal.cardBg)
                                    .border(0.8.dp, if (selected) th.accentColor else pal.border, RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (!rgbEnabled) onToggleRgbEnabled(true)
                                        if (!reflectWaveEnabled) onToggleReflectWave(true)
                                        onSelectTheme(idx)
                                    }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    th.name,
                                    fontSize = 11.sp,
                                    color = if (selected) selectedFgColor(th.accentColor) else pal.textPrimary
                                )
                            }
                        }
                    }
                }

                SettingsCategory.LAYOUT -> {
                    CompactToggleCard("Dedicated Number Row", "Show 1–0 row above QWERTY keys", numberRowEnabled, pal, accentColor) {
                        onToggleNumberRow(!numberRowEnabled)
                    }
                    Text("Keyboard Height & Key Size", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = pal.textSecondary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (sz in KeyboardSize.entries) {
                            val selected = sz == keyboardSize
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) accentColor else pal.cardBg)
                                    .border(0.8.dp, if (selected) accentColor else pal.border, RoundedCornerShape(8.dp))
                                    .clickable { onSelectKeyboardSize(sz) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(sz.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (selected) selectedFgColor(accentColor) else pal.textPrimary)
                            }
                        }
                    }
                    Text("One-Handed Mode", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = pal.textSecondary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (oh in OneHandedMode.entries) {
                            val selected = oh == oneHandedMode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) accentColor else pal.cardBg)
                                    .border(0.8.dp, if (selected) accentColor else pal.border, RoundedCornerShape(8.dp))
                                    .clickable { onSelectOneHandedMode(oh) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(oh.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (selected) selectedFgColor(accentColor) else pal.textPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    pal: PanelPalette,
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(pal.cardBg)
            .border(0.75.dp, pal.border, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = pal.textPrimary)
            Text(subtitle, fontSize = 10.sp, color = pal.textSecondary)
        }
        Box(
            modifier = Modifier
                .width(44.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(if (checked) accentColor else pal.tileBg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (checked) "ON" else "OFF",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (checked) selectedFgColor(accentColor) else pal.textSecondary
            )
        }
    }
}
