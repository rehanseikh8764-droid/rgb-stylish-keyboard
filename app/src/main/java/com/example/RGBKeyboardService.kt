package com.example

import android.inputmethodservice.InputMethodService
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class RGBKeyboardService : InputMethodService() {

    private var currentTheme by mutableStateOf(KeyboardTheme.RAINBOW)
    private var currentFontStyle by mutableStateOf(FontStyle.NORMAL)
    private var isUppercase by mutableStateOf(false)
    private var isSymbolsMode by mutableStateOf(false)
    private var isEmojiPickerOpen by mutableStateOf(false)
    private var previewKeyText by mutableStateOf<String?>(null)

    override fun onCreateInputView(): View {
        return ComposeView(this).apply {
            setContent {
                MaterialTheme {
                    KeyboardMainUI(
                        theme = currentTheme,
                        fontStyle = currentFontStyle,
                        isUppercase = isUppercase,
                        isSymbolsMode = isSymbolsMode,
                        isEmojiPickerOpen = isEmojiPickerOpen,
                        previewKey = previewKeyText,
                        onThemeSelected = { currentTheme = it },
                        onFontStyleSelected = { currentFontStyle = it },
                        onKeyPress = { char -> handleCharInput(char) },
                        onDelete = { handleBackspace() },
                        onSpace = { handleCharInput(" ") },
                        onEnter = { handleEnter() },
                        onShiftToggle = { isUppercase = !isUppercase },
                        onSymbolsToggle = { isSymbolsMode = !isSymbolsMode },
                        onEmojiToggle = { isEmojiPickerOpen = !isEmojiPickerOpen },
                        onPreviewKey = { previewKeyText = it }
                    )
                }
            }
        }
    }

    private fun handleCharInput(char: String) {
        val inputConnection = currentInputConnection ?: return
        val textToCommit = if (!isSymbolsMode && char.length == 1 && char[0] in 'a'..'z') {
            val c = if (isUppercase) char[0].uppercaseChar() else char[0]
            UnicodeFontUtil.convert(c.toString(), currentFontStyle)
        } else {
            UnicodeFontUtil.convert(char, currentFontStyle)
        }
        inputConnection.commitText(textToCommit, 1)
    }

    private fun handleBackspace() {
        val inputConnection = currentInputConnection ?: return
        val selectedText = inputConnection.getSelectedText(0)
        if (!selectedText.isNullOrEmpty()) {
            inputConnection.commitText("", 1)
        } else {
            inputConnection.deleteSurroundingText(1, 0)
        }
    }

    private fun handleEnter() {
        val inputConnection = currentInputConnection ?: return
        val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        when (action) {
            EditorInfo.IME_ACTION_SEARCH -> inputConnection.performEditorAction(EditorInfo.IME_ACTION_SEARCH)
            EditorInfo.IME_ACTION_SEND -> inputConnection.performEditorAction(EditorInfo.IME_ACTION_SEND)
            EditorInfo.IME_ACTION_NEXT -> inputConnection.performEditorAction(EditorInfo.IME_ACTION_NEXT)
            EditorInfo.IME_ACTION_DONE -> inputConnection.performEditorAction(EditorInfo.IME_ACTION_DONE)
            else -> handleCharInput("\n")
        }
    }
}

@Composable
fun KeyboardMainUI(
    theme: KeyboardTheme,
    fontStyle: FontStyle,
    isUppercase: Boolean,
    isSymbolsMode: Boolean,
    isEmojiPickerOpen: Boolean,
    previewKey: String?,
    onThemeSelected: (KeyboardTheme) -> Unit,
    onFontStyleSelected: (FontStyle) -> Unit,
    onKeyPress: (String) -> Unit,
    onDelete: () -> Unit,
    onSpace: () -> Unit,
    onEnter: () -> Unit,
    onShiftToggle: () -> Unit,
    onSymbolsToggle: () -> Unit,
    onEmojiToggle: () -> Unit,
    onPreviewKey: (String?) -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "rgb")
    val color1 = infiniteTransition.animateColor(
        initialValue = Color(0xFFFF0000),
        targetValue = Color(0xFF00FF00),
        animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing), RepeatMode.Reverse),
        label = "c1"
    )
    val color2 = infiniteTransition.animateColor(
        initialValue = Color(0xFF0000FF),
        targetValue = Color(0xFFFF00FF),
        animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing), RepeatMode.Reverse),
        label = "c2"
    )

    val borderBrush = if (theme.isAnimatedRainbow) {
        Brush.linearGradient(listOf(color1.value, color2.value, theme.accentColor))
    } else {
        Brush.linearGradient(listOf(theme.accentColor, theme.accentColor))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(290.dp)
            .background(theme.background)
            .border(BorderStroke(2.dp, borderBrush))
            .padding(4.dp)
    ) {
        // Key Preview Popup
        if (previewKey != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-45).dp)
                    .shadow(8.dp, RoundedCornerShape(12.dp))
                    .background(theme.accentColor, RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = previewKey,
                    color = Color.Black,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Toolbar: Font Styles & Themes
            Column(modifier = Modifier.fillMaxWidth()) {
                // Font Style Bar
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(FontStyle.values()) { style ->
                        val isSelected = fontStyle == style
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) theme.accentColor else theme.keyBackground,
                            modifier = Modifier
                                .height(32.dp)
                                .clickable { onFontStyleSelected(style) }
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = style.displayName,
                                    color = if (isSelected) Color.Black else theme.textColor,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                // Theme Selector Bar
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(KeyboardTheme.values()) { th ->
                        val isSelected = theme == th
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) th.accentColor else th.keyBackground,
                            modifier = Modifier
                                .height(26.dp)
                                .clickable { onThemeSelected(th) }
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = th.themeName,
                                    color = if (isSelected) Color.Black else th.textColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // Main Keyboard Area or Emoji Picker
            if (isEmojiPickerOpen) {
                EmojiPickerView(theme = theme, onEmojiSelected = { emoji ->
                    onKeyPress(emoji)
                })
            } else {
                KeyboardKeysGrid(
                    theme = theme,
                    isUppercase = isUppercase,
                    isSymbolsMode = isSymbolsMode,
                    onKeyPress = onKeyPress,
                    onDelete = onDelete,
                    onSpace = onSpace,
                    onEnter = onEnter,
                    onShiftToggle = onShiftToggle,
                    onSymbolsToggle = onSymbolsToggle,
                    onEmojiToggle = onEmojiToggle,
                    onPreviewKey = onPreviewKey
                )
            }
        }
    }
}

@Composable
fun KeyboardKeysGrid(
    theme: KeyboardTheme,
    isUppercase: Boolean,
    isSymbolsMode: Boolean,
    onKeyPress: (String) -> Unit,
    onDelete: () -> Unit,
    onSpace: () -> Unit,
    onEnter: () -> Unit,
    onShiftToggle: () -> Unit,
    onSymbolsToggle: () -> Unit,
    onEmojiToggle: () -> Unit,
    onPreviewKey: (String?) -> Unit
) {
    val row1 = if (isSymbolsMode) listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
    else if (isUppercase) listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P")
    else listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")

    val row2 = if (isSymbolsMode) listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/")
    else if (isUppercase) listOf("A", "S", "D", "F", "G", "H", "J", "K", "L")
    else listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")

    val row3Symbols = listOf("*", "\"", "'", ":", ";", "!", "?", ",")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Row 1
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally)
        ) {
            row1.forEach { key ->
                KeyButton(text = key, theme = theme, modifier = Modifier.weight(1f)) {
                    onKeyPress(key)
                    onPreviewKey(key)
                }
            }
        }

        // Row 2
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally)
        ) {
            row2.forEach { key ->
                KeyButton(text = key, theme = theme, modifier = Modifier.weight(1f)) {
                    onKeyPress(key)
                    onPreviewKey(key)
                }
            }
        }

        // Row 3 (Shift / Z..M / Backspace)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally)
        ) {
            IconButtonKey(
                theme = theme,
                modifier = Modifier.weight(1.2f),
                onClick = onShiftToggle
            ) {
                Icon(
                    imageVector = if (isUppercase) Icons.Default.KeyboardCapslock else Icons.Default.ArrowUpward,
                    contentDescription = "Shift",
                    tint = theme.textColor,
                    modifier = Modifier.size(18.dp)
                )
            }

            val row3Letters = if (isSymbolsMode) row3Symbols else if (isUppercase) listOf("Z", "X", "C", "V", "B", "N", "M") else listOf("z", "x", "c", "v", "b", "n", "m")
            row3Letters.forEach { key ->
                KeyButton(text = key, theme = theme, modifier = Modifier.weight(1f)) {
                    onKeyPress(key)
                    onPreviewKey(key)
                }
            }

            IconButtonKey(
                theme = theme,
                modifier = Modifier.weight(1.4f),
                onClick = onDelete
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = "Backspace",
                    tint = theme.textColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Row 4 (Numbers toggle, Emoji, Space, Period, Enter)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally)
        ) {
            KeyButton(
                text = if (isSymbolsMode) "ABC" else "?123",
                theme = theme,
                modifier = Modifier.weight(1.2f),
                fontSize = 13.sp
            ) {
                onSymbolsToggle()
            }

            IconButtonKey(
                theme = theme,
                modifier = Modifier.weight(1f),
                onClick = onEmojiToggle
            ) {
                Text(text = "😀", fontSize = 16.sp)
            }

            KeyButton(
                text = "space",
                theme = theme,
                modifier = Modifier.weight(4f)
            ) {
                onSpace()
            }

            KeyButton(
                text = ".",
                theme = theme,
                modifier = Modifier.weight(1f)
            ) {
                onKeyPress(".")
            }

            IconButtonKey(
                theme = theme,
                modifier = Modifier.weight(1.5f),
                onClick = onEnter
            ) {
                Icon(
                    imageVector = Icons.Default.Send,
                    contentDescription = "Send",
                    tint = theme.accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun KeyButton(
    text: String,
    theme: KeyboardTheme,
    modifier: Modifier = Modifier,
    fontSize: androidx.compose.ui.unit.TextUnit = 16.sp,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = theme.keyBackground,
        shadowElevation = 2.dp,
        modifier = modifier
            .height(44.dp)
            .clickable { onClick() }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Text(
                text = text,
                color = theme.textColor,
                fontSize = fontSize,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun IconButtonKey(
    theme: KeyboardTheme,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = theme.keyBackground,
        shadowElevation = 2.dp,
        modifier = modifier
            .height(44.dp)
            .clickable { onClick() }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            content()
        }
    }
}

@Composable
fun EmojiPickerView(
    theme: KeyboardTheme,
    onEmojiSelected: (String) -> Unit
) {
    val emojis = listOf(
        "😀", "😂", "😍", "🥳", "😎", "🔥", "❤️", "👍", "🙏", "✨",
        "🚀", "💪", "🎉", "💯", "⭐", "👏", "🙌", "💥", "👑", "🌹",
        "😊", "😉", "😘", "🤩", "😜", "😱", "🤔", "😴", "😇", "🥳",
        "🍕", "☕", "🍺", "🎧", "🎮", "⚽", "🏀", "🚗", "💡", "💎"
    )

    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(emojis.chunked(8)) { rowEmojis ->
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowEmojis.forEach { emoji ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = theme.keyBackground,
                        modifier = Modifier
                            .size(42.dp)
                            .clickable { onEmojiSelected(emoji) }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Text(text = emoji, fontSize = 22.sp)
                        }
                    }
                }
            }
        }
    }
}
