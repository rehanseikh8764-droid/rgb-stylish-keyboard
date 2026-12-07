package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.DeleteOutline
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun MoreToolsPanel(
    typingMode: TypingMode,
    keyboardSize: KeyboardSize,
    oneHandedMode: OneHandedMode,
    accentColor: Color,
    onOpenModes: () -> Unit,
    onOpenFonts: () -> Unit,
    onOpenAllSymbols: () -> Unit,
    onOpenTextEdit: () -> Unit,
    onOpenNumpad: () -> Unit,
    onCycleKeyboardSize: () -> Unit,
    onCycleOneHanded: () -> Unit,
    onOpenRgbSettings: () -> Unit
) {
    val tools = listOf(
        Triple("A⇄अ", "Modes\n${typingMode.shortBadge}", onOpenModes),
        Triple("𝐀", "Stylish\nFonts", onOpenFonts),
        Triple("@#₹", "All\nSymbols", onOpenAllSymbols),
        Triple("✥", "Text\nEditing", onOpenTextEdit),
        Triple("1234", "Num\nPad", onOpenNumpad),
        Triple("↕", "Size\n${keyboardSize.label}", onCycleKeyboardSize),
        Triple("◧", "One-Hand\n${oneHandedMode.label}", onCycleOneHanded),
        Triple("🎨", "RGB\nThemes", onOpenRgbSettings)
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
                            .background(Color(0xFF161822))
                            .border(0.75.dp, Color(0xFF282B3B), RoundedCornerShape(12.dp))
                            .clickable { action() }
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF212433))
                                .border(0.8.dp, accentColor.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = icon, fontSize = 15.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = title,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            color = Color(0xFFD0D4E2),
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
    accentColor: Color,
    onSelectTypingMode: (TypingMode) -> Unit,
    onOpenFonts: () -> Unit
) {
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
                accentColor = accentColor,
                modifier = Modifier.weight(1f)
            ) { onSelectTypingMode(TypingMode.HINGLISH_TO_HINDI) }

            ModeTileCard(
                title = "Hinglish → English",
                line1 = "kya haal hai",
                line2 = "→ How are you?",
                selected = typingMode == TypingMode.HINGLISH_TO_ENGLISH,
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
                accentColor = accentColor,
                modifier = Modifier.weight(1f)
            ) { onSelectTypingMode(TypingMode.ENGLISH) }

            ModeTileCard(
                title = "𝐀 Fonts (${currentFontStyle.displayName})",
                line1 = "𝐁𝐨𝐥𝐝  𝐼𝑡𝑎𝑙𝑖𝑐",
                line2 = "𝔊𝔬𝔱𝔥𝔦𝔠  🅑🅤🅑🅑🅛🅔",
                selected = currentFontStyle != FontStyle.NORMAL,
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
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0xFF1D2332) else Color(0xFF161822))
            .border(
                if (selected) 1.3.dp else 0.75.dp,
                if (selected) accentColor else Color(0xFF2B2E3D),
                RoundedCornerShape(10.dp)
            )
            .clickable { onClick() }
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(text = line1, fontSize = 11.sp, color = Color(0xFFD0D4E2), maxLines = 1)
        Text(text = line2, fontSize = 10.5.sp, color = accentColor, maxLines = 1)
    }
}

@Composable
internal fun FontsAndDesignsPanel(
    currentFontStyle: FontStyle,
    accentColor: Color,
    onSelectFontStyle: (FontStyle) -> Unit,
    onInsertTextDesign: (String) -> Unit
) {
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
                        .background(if (selected) accentColor else Color(0xFF171923))
                        .border(0.75.dp, if (selected) accentColor else Color(0xFF2B2E3D), RoundedCornerShape(8.dp))
                        .clickable { subTab = idx },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.Black else Color.White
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
                                    .background(if (selected) Color(0xFF1D2430) else Color(0xFF171923))
                                    .border(
                                        if (selected) 1.2.dp else 0.7.dp,
                                        if (selected) accentColor else Color(0xFF2B2E3D),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { onSelectFontStyle(style) }
                                    .padding(horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(style.displayName, fontSize = 12.sp, color = if (selected) accentColor else Color.White, maxLines = 1)
                                Text(sample, fontSize = 10.sp, color = Color(0xFF9DA2B3), maxLines = 1)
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
                                    .background(Color(0xFF171923))
                                    .border(0.7.dp, Color(0xFF2B2E3D), RoundedCornerShape(8.dp))
                                    .clickable { onInsertTextDesign(preset.insertText) }
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(preset.label, fontSize = 11.5.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    accentColor: Color,
    onInsertSymbol: (String) -> Unit
) {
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
                        .background(if (selected) accentColor else Color(0xFF171923))
                        .border(0.75.dp, if (selected) accentColor else Color(0xFF2B2E3D), RoundedCornerShape(8.dp))
                        .clickable { selectedCatIdx = idx }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = cat.title,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) Color.Black else Color.White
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
                                .background(Color(0xFF1A1C26))
                                .border(0.7.dp, Color(0xFF292C3A), RoundedCornerShape(7.dp))
                                .clickable { onInsertSymbol(sym) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = sym, fontSize = 17.sp, color = Color.White)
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
    accentColor: Color,
    onInsertEmoji: (String) -> Unit
) {
    var selectedCatIdx by remember { mutableStateOf(if (recentEmojis.isNotEmpty()) 0 else 1) }
    val categories = KeyboardDataBank.emojiCategories
    val activeCategory = categories.getOrElse(selectedCatIdx) { categories[1] }
    val emojisToShow = if (activeCategory.id == "recent") {
        recentEmojis.ifEmpty { categories[1].emojis.take(16) }
    } else {
        activeCategory.emojis
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Category Tabs (matching Samsung Emoji Categories)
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
                        .background(if (selected) Color(0xFF222636) else Color.Transparent)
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
            color = Color(0xFF9DA2B3),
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
                                .background(Color(0xFF181A22))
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

@Composable
internal fun CleanClipboardPanel(
    clipHistory: List<String>,
    recentScreenshotUri: String?,
    recentScreenshotBitmap: Bitmap?,
    accentColor: Color,
    onPasteText: (String) -> Unit,
    onCopyCurrent: () -> Unit,
    onDeleteItem: (String) -> Unit,
    onClearAll: () -> Unit,
    onUploadScreenshot: (String) -> Unit,
    onDeleteScreenshot: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF161822))
                    .border(0.8.dp, Color(0xFF282A36), RoundedCornerShape(8.dp))
                    .clickable { onCopyCurrent() },
                contentAlignment = Alignment.Center
            ) {
                Text("✂ Copy Text", fontSize = 11.5.sp, color = Color.White)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF161822))
                    .border(0.8.dp, Color(0xFF282A36), RoundedCornerShape(8.dp))
                    .clickable { clipHistory.firstOrNull()?.let { onPasteText(it) } },
                contentAlignment = Alignment.Center
            ) {
                Text("📋 Paste Latest", fontSize = 11.5.sp, color = accentColor)
            }
            Box(
                modifier = Modifier
                    .weight(0.8f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF161822))
                    .border(0.8.dp, Color(0xFF282A36), RoundedCornerShape(8.dp))
                    .clickable { onClearAll() },
                contentAlignment = Alignment.Center
            ) {
                Text("Clear All", fontSize = 11.5.sp, color = Color(0xFFFF6B6B))
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (recentScreenshotUri != null && recentScreenshotBitmap != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color(0xFF171A26))
                        .border(0.9.dp, accentColor.copy(alpha = 0.7f), RoundedCornerShape(9.dp))
                        .clickable { onUploadScreenshot(recentScreenshotUri) }
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        bitmap = recentScreenshotBitmap.asImageBitmap(),
                        contentDescription = "Recent Screenshot",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(6.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Recent Screenshot", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Tap to upload/insert", fontSize = 10.sp, color = accentColor)
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF242838))
                            .clickable { onDeleteScreenshot() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Screenshot", tint = Color(0xFFFF6B6B), modifier = Modifier.size(16.dp))
                    }
                }
            }

            if (clipHistory.isEmpty() && recentScreenshotUri == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Clipboard is empty.\nCopy any text to view, paste, or delete it here.",
                        fontSize = 12.sp,
                        color = Color(0xFF8A8D9A),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            } else {
                for (item in clipHistory) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF181A24))
                            .border(0.7.dp, Color(0xFF282A36), RoundedCornerShape(8.dp))
                            .clickable { onPasteText(item) }
                            .padding(start = 10.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item,
                            fontSize = 12.5.sp,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF232635))
                                .clickable { onDeleteItem(item) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Delete clip",
                                tint = Color(0xFFFF7A7A),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TextEditingPanel(
    accentColor: Color,
    onMoveCursor: (Int, Int) -> Unit,
    onSelectAll: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onBackspace: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Left: Cursor D-Pad
        Column(
            modifier = Modifier
                .weight(1.2f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Spacer(Modifier.weight(1f))
                EditPadButton(Modifier.weight(1f), accentColor, { Icon(Icons.Default.KeyboardArrowUp, "Up", tint = Color.White) }) { onMoveCursor(0, -1) }
                Spacer(Modifier.weight(1f))
            }
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EditPadButton(Modifier.weight(1f), accentColor, { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Left", tint = Color.White) }) { onMoveCursor(-1, 0) }
                EditPadButton(Modifier.weight(1f), accentColor, { Icon(Icons.Default.KeyboardArrowDown, "Down", tint = Color.White) }) { onMoveCursor(0, 1) }
                EditPadButton(Modifier.weight(1f), accentColor, { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Right", tint = Color.White) }) { onMoveCursor(1, 0) }
            }
        }

        // Right: Selection & Clipboard Actions
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EditActionTile(Modifier.weight(1f), "Select All", Icons.Default.SelectAll, accentColor, onSelectAll)
                EditActionTile(Modifier.weight(1f), "Copy", Icons.Default.ContentCopy, accentColor, onCopy)
            }
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EditActionTile(Modifier.weight(1f), "Paste", Icons.Default.ContentPaste, accentColor, onPaste)
                EditActionTile(Modifier.weight(1f), "Delete", Icons.Default.ContentCut, accentColor, onBackspace)
            }
        }
    }
}

@Composable
private fun EditPadButton(
    modifier: Modifier,
    accentColor: Color,
    content: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF181A24))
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
    accentColor: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF181A24))
            .border(0.8.dp, Color(0xFF2B2E3D), RoundedCornerShape(10.dp))
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = accentColor, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 10.5.sp, color = Color.White)
    }
}

@Composable
internal fun CategorizedPreviewSettingsPanel(
    initialCategory: SettingsCategory,
    typingMode: TypingMode,
    onSelectTypingMode: (TypingMode) -> Unit,
    currentThemeIndex: Int,
    onSelectTheme: (Int) -> Unit,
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
    var category by remember(initialCategory) { mutableStateOf(initialCategory) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Clean Categorized Tabs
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
                        .background(if (selected) accentColor else Color(0xFF171923))
                        .border(0.75.dp, if (selected) accentColor else Color(0xFF2B2E3D), RoundedCornerShape(8.dp))
                        .clickable { category = cat },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = cat.shortLabel,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.Black else Color.White,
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
                    Text("Typing Language Mode", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFB8BCC8))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (mode in TypingMode.entries) {
                            val selected = mode == typingMode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) Color(0xFF1F2738) else Color(0xFF171923))
                                    .border(if (selected) 1.1.dp else 0.7.dp, if (selected) accentColor else Color(0xFF2B2E3D), RoundedCornerShape(8.dp))
                                    .clickable { onSelectTypingMode(mode) }
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(mode.label, fontSize = 10.5.sp, color = if (selected) accentColor else Color.White, maxLines = 1)
                            }
                        }
                    }
                    CompactToggleCard("Key Tap Sound", "Play crisp click sound on taps", keySoundEnabled, accentColor) {
                        onToggleKeySound(!keySoundEnabled)
                    }
                    CompactToggleCard("Key Tap Vibration", "Haptic vibration feedback", keyVibrationEnabled, accentColor) {
                        onToggleKeyVibration(!keyVibrationEnabled)
                    }
                    CompactToggleCard(
                        "Voice Mic Language",
                        if (voiceLanguage == "hi-IN") "Hindi (hi-IN)" else "English / Hinglish (en-IN)",
                        voiceLanguage == "hi-IN",
                        accentColor
                    ) { onToggleVoiceLanguage() }
                }

                SettingsCategory.TYPING -> {
                    CompactToggleCard("Glide Typing (Swipe)", "Accurate start-to-end swipe decoding", glideTypingEnabled, accentColor) {
                        onToggleGlideTyping(!glideTypingEnabled)
                    }
                    CompactToggleCard("Auto-Suggestions Bar", "3 smart word suggestions while typing", autoSuggestionsEnabled, accentColor) {
                        onToggleAutoSuggestions(!autoSuggestionsEnabled)
                    }
                    CompactToggleCard("Auto-Convert on Space", "Convert Hinglish word on Space", autoConvertOnSpace, accentColor) {
                        onToggleAutoConvert(!autoConvertOnSpace)
                    }
                    CompactToggleCard("Key Press Popup", "Floating key badge on tap", keyPopupEnabled, accentColor) {
                        onToggleKeyPopup(!keyPopupEnabled)
                    }
                }

                SettingsCategory.RGB_GLOW -> {
                    CompactToggleCard("Tap Reflect Wave", "Deep Red → Blue → Green → Yellow border waves", reflectWaveEnabled, accentColor) {
                        onToggleReflectWave(!reflectWaveEnabled)
                    }
                    Text("Always-On Key Border Glow", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFB8BCC8))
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
                                    .background(if (selected) chipColor else Color(0xFF181A22))
                                    .border(0.8.dp, if (selected) chipColor else Color(0xFF2B2D3A), RoundedCornerShape(8.dp))
                                    .clickable { onSelectBorderGlowMode(mode) }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    mode.label,
                                    fontSize = 11.sp,
                                    color = if (selected && mode == BorderGlowMode.DEEP_YELLOW) Color.Black else Color.White
                                )
                            }
                        }
                    }
                    Text("Tap Wave Palette", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFB8BCC8))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        KeyboardThemes.all.forEachIndexed { idx, th ->
                            val selected = idx == currentThemeIndex
                            Box(
                                modifier = Modifier
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) th.accentColor else Color(0xFF181A22))
                                    .border(0.8.dp, if (selected) th.accentColor else Color(0xFF2B2D3A), RoundedCornerShape(8.dp))
                                    .clickable { onSelectTheme(idx) }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    th.name,
                                    fontSize = 11.sp,
                                    color = if (selected && th.accentColor == Color(0xFFFFD000)) Color.Black else Color.White
                                )
                            }
                        }
                    }
                }

                SettingsCategory.LAYOUT -> {
                    CompactToggleCard("Dedicated Number Row", "Show 1–0 row above QWERTY keys", numberRowEnabled, accentColor) {
                        onToggleNumberRow(!numberRowEnabled)
                    }
                    Text("Keyboard Height & Key Size", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFB8BCC8))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (sz in KeyboardSize.entries) {
                            val selected = sz == keyboardSize
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) accentColor else Color(0xFF171923))
                                    .border(0.8.dp, if (selected) accentColor else Color(0xFF2B2E3D), RoundedCornerShape(8.dp))
                                    .clickable { onSelectKeyboardSize(sz) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(sz.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (selected) Color.Black else Color.White)
                            }
                        }
                    }
                    Text("One-Handed Mode", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFB8BCC8))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (oh in OneHandedMode.entries) {
                            val selected = oh == oneHandedMode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) accentColor else Color(0xFF171923))
                                    .border(0.8.dp, if (selected) accentColor else Color(0xFF2B2E3D), RoundedCornerShape(8.dp))
                                    .clickable { onSelectOneHandedMode(oh) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(oh.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (selected) Color.Black else Color.White)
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
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF161822))
            .border(0.75.dp, Color(0xFF252836), RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            Text(subtitle, fontSize = 10.sp, color = Color(0xFF8E93A6))
        }
        Box(
            modifier = Modifier
                .width(44.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(if (checked) accentColor else Color(0xFF252836)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (checked) "ON" else "OFF",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (checked) Color.Black else Color(0xFFB0B5C4)
            )
        }
    }
}
