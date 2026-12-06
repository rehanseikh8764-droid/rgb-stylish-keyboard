package com.example

import android.content.res.ColorStateList
import android.graphics.Color as AndroidColor
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.*

class RGBKeyboardService : InputMethodService() {

    private var currentThemeIndex = 0
    private val themes = arrayOf(
        KeyboardThemeInfo("Rainbow RGB", AndroidColor.parseColor("#0D0D11"), AndroidColor.parseColor("#1A1A24"), AndroidColor.parseColor("#FFFFFF"), AndroidColor.parseColor("#FF007F")),
        KeyboardThemeInfo("Neon Pink", AndroidColor.parseColor("#140A14"), AndroidColor.parseColor("#2A152A"), AndroidColor.parseColor("#FFD1F9"), AndroidColor.parseColor("#FF007F")),
        KeyboardThemeInfo("Cyber Blue", AndroidColor.parseColor("#0A101C"), AndroidColor.parseColor("#14233C"), AndroidColor.parseColor("#D1F0FF"), AndroidColor.parseColor("#00E5FF")),
        KeyboardThemeInfo("Gold", AndroidColor.parseColor("#14120A"), AndroidColor.parseColor("#2C2714"), AndroidColor.parseColor("#FFF2D1"), AndroidColor.parseColor("#FFD700")),
        KeyboardThemeInfo("Matrix Green", AndroidColor.parseColor("#0A140A"), AndroidColor.parseColor("#142C14"), AndroidColor.parseColor("#D1FFD1"), AndroidColor.parseColor("#00FF66"))
    )

    private var currentFontStyle = FontStyle.NORMAL
    private var isUppercase = false
    private var isSymbolsMode = false
    private var isEmojiMode = false

    private lateinit var rootLayout: LinearLayout
    private lateinit var keysContainer: LinearLayout
    private lateinit var fontScroll: LinearLayout
    private lateinit var themeScroll: LinearLayout

    data class KeyboardThemeInfo(
        val name: String,
        val bgColor: Int,
        val keyColor: Int,
        val textColor: Int,
        val accentColor: Int
    )

    override fun onCreateInputView(): View {
        val dp300 = (300 * resources.displayMetrics.density).toInt()
        
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp300)
            setPadding(6, 6, 6, 6)
            updateThemeBackground()
        }

        // Build Toolbars
        buildToolbars()

        // Build Keys Container
        keysContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            gravity = Gravity.CENTER_HORIZONTAL
        }
        rootLayout.addView(keysContainer)

        refreshKeyboardLayout()
        return rootLayout
    }

    private fun updateThemeBackground() {
        val theme = themes[currentThemeIndex]
        val gd = GradientDrawable().apply {
            setColor(theme.bgColor)
            setStroke(3, theme.accentColor)
            cornerRadius = 16f
        }
        rootLayout.background = gd
    }

    private fun buildToolbars() {
        val theme = themes[currentThemeIndex]

        // Font styles bar
        val fontHorizontal = HorizontalScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 4
            }
            isHorizontalScrollBarEnabled = false
        }
        fontScroll = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(2, 2, 2, 2)
        }
        fontHorizontal.addView(fontScroll)
        rootLayout.addView(fontHorizontal)

        // Populate Font Buttons
        for (style in FontStyle.values()) {
            val btn = Button(this).apply {
                text = style.displayName
                textSize = 11f
                isAllCaps = false
                setPadding(16, 4, 16, 4)
                minHeight = 0
                minimumHeight = 0
                background = createButtonBg(if (style == currentFontStyle) theme.accentColor else theme.keyColor, 12f)
                setTextColor(if (style == currentFontStyle) AndroidColor.BLACK else theme.textColor)
                setOnClickListener {
                    currentFontStyle = style
                    updateFontButtonsSelection()
                }
            }
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = 6
            }
            fontScroll.addView(btn, lp)
        }

        // Theme selector bar
        val themeHorizontal = HorizontalScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 6
            }
            isHorizontalScrollBarEnabled = false
        }
        themeScroll = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(2, 2, 2, 2)
        }
        themeHorizontal.addView(themeScroll)
        rootLayout.addView(themeHorizontal)

        // Populate Theme Buttons
        for (i in themes.indices) {
            val th = themes[i]
            val btn = Button(this).apply {
                text = th.name
                textSize = 11f
                isAllCaps = false
                setPadding(14, 4, 14, 4)
                minHeight = 0
                minimumHeight = 0
                background = createButtonBg(if (i == currentThemeIndex) th.accentColor else th.keyColor, 12f)
                setTextColor(if (i == currentThemeIndex) AndroidColor.BLACK else th.textColor)
                setOnClickListener {
                    currentThemeIndex = i
                    updateThemeBackground()
                    rebuildToolbarsAndKeyboard()
                }
            }
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = 6
            }
            themeScroll.addView(btn, lp)
        }
    }

    private fun updateFontButtonsSelection() {
        val theme = themes[currentThemeIndex]
        for (i in 0 until fontScroll.childCount) {
            val child = fontScroll.getChildAt(i) as? Button
            val style = FontStyle.values().getOrNull(i)
            if (child != null && style != null) {
                val isSelected = style == currentFontStyle
                child.background = createButtonBg(if (isSelected) theme.accentColor else theme.keyColor, 12f)
                child.setTextColor(if (isSelected) AndroidColor.BLACK else theme.textColor)
            }
        }
    }

    private fun rebuildToolbarsAndKeyboard() {
        rootLayout.removeAllViews()
        buildToolbars()
        keysContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            gravity = Gravity.CENTER_HORIZONTAL
        }
        rootLayout.addView(keysContainer)
        refreshKeyboardLayout()
    }

    private fun refreshKeyboardLayout() {
        keysContainer.removeAllViews()
        val theme = themes[currentThemeIndex]

        if (isEmojiMode) {
            buildEmojiGrid(theme)
            return
        }

        val row1 = if (isSymbolsMode) listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
        else if (isUppercase) listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P")
        else listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")

        val row2 = if (isSymbolsMode) listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/")
        else if (isUppercase) listOf("A", "S", "D", "F", "G", "H", "J", "K", "L")
        else listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")

        val row3Letters = if (isSymbolsMode) listOf("*", "\"", "'", ":", ";", "!", "?", ",")
        else if (isUppercase) listOf("Z", "X", "C", "V", "B", "N", "M")
        else listOf("z", "x", "c", "v", "b", "n", "m")

        // Add Row 1
        keysContainer.addView(createKeyRow(row1, theme, 1f))
        // Add Row 2
        keysContainer.addView(createKeyRow(row2, theme, 1f))

        // Add Row 3 with Shift & Backspace
        val row3Layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                setMargins(2, 2, 2, 2)
            }
            gravity = Gravity.CENTER
        }
        // Shift Button
        val shiftBtn = Button(this).apply {
            text = if (isUppercase) "⇧" else "⬆"
            textSize = 15f
            background = createButtonBg(theme.keyColor, 8f)
            setTextColor(theme.textColor)
            setOnClickListener {
                isUppercase = !isUppercase
                refreshKeyboardLayout()
            }
        }
        row3Layout.addView(shiftBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.2f).apply { setMargins(2, 2, 2, 2) })

        for (k in row3Letters) {
            val btn = Button(this).apply {
                text = k
                textSize = 16f
                isAllCaps = false
                background = createButtonBg(theme.keyColor, 8f)
                setTextColor(theme.textColor)
                setOnClickListener { commitChar(k) }
            }
            row3Layout.addView(btn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply { setMargins(2, 2, 2, 2) })
        }

        // Backspace Button
        val deleteBtn = Button(this).apply {
            text = "⌫"
            textSize = 16f
            background = createButtonBg(theme.keyColor, 8f)
            setTextColor(theme.textColor)
            setOnClickListener { handleBackspace() }
        }
        row3Layout.addView(deleteBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.4f).apply { setMargins(2, 2, 2, 2) })
        keysContainer.addView(row3Layout)

        // Add Row 4 (Symbols toggle, Emoji, Space, Period, Enter)
        val row4Layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                setMargins(2, 2, 2, 2)
            }
            gravity = Gravity.CENTER
        }

        val symToggle = Button(this).apply {
            text = if (isSymbolsMode) "ABC" else "?123"
            textSize = 13f
            background = createButtonBg(theme.keyColor, 8f)
            setTextColor(theme.textColor)
            setOnClickListener {
                isSymbolsMode = !isSymbolsMode
                refreshKeyboardLayout()
            }
        }
        row4Layout.addView(symToggle, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.2f).apply { setMargins(2, 2, 2, 2) })

        val emojiToggle = Button(this).apply {
            text = "😀"
            textSize = 15f
            background = createButtonBg(theme.keyColor, 8f)
            setTextColor(theme.textColor)
            setOnClickListener {
                isEmojiMode = true
                refreshKeyboardLayout()
            }
        }
        row4Layout.addView(emojiToggle, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply { setMargins(2, 2, 2, 2) })

        val spaceBtn = Button(this).apply {
            text = "space"
            textSize = 14f
            isAllCaps = false
            background = createButtonBg(theme.keyColor, 8f)
            setTextColor(theme.textColor)
            setOnClickListener { commitChar(" ") }
        }
        row4Layout.addView(spaceBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 4f).apply { setMargins(2, 2, 2, 2) })

        val periodBtn = Button(this).apply {
            text = "."
            textSize = 16f
            background = createButtonBg(theme.keyColor, 8f)
            setTextColor(theme.textColor)
            setOnClickListener { commitChar(".") }
        }
        row4Layout.addView(periodBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply { setMargins(2, 2, 2, 2) })

        val enterBtn = Button(this).apply {
            text = "⏎"
            textSize = 16f
            background = createButtonBg(theme.accentColor, 8f)
            setTextColor(AndroidColor.BLACK)
            setOnClickListener { handleEnter() }
        }
        row4Layout.addView(enterBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.5f).apply { setMargins(2, 2, 2, 2) })

        keysContainer.addView(row4Layout)
    }

    private fun createKeyRow(keys: List<String>, theme: KeyboardThemeInfo, weight: Float): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, weight).apply {
                setMargins(2, 2, 2, 2)
            }
            gravity = Gravity.CENTER
            for (k in keys) {
                val btn = Button(this@RGBKeyboardService).apply {
                    text = k
                    textSize = 16f
                    isAllCaps = false
                    background = createButtonBg(theme.keyColor, 8f)
                    setTextColor(theme.textColor)
                    setOnClickListener {
                        commitChar(k)
                    }
                }
                addView(btn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply { setMargins(2, 2, 2, 2) })
            }
        }
    }

    private fun buildEmojiGrid(theme: KeyboardThemeInfo) {
        val emojis = listOf(
            "😀", "😂", "😍", "🥳", "😎", "🔥", "❤️", "👍", "🙏", "✨",
            "🚀", "💪", "🎉", "💯", "⭐", "👏", "🙌", "💥", "👑", "🌹",
            "😊", "😉", "😘", "🤩", "😜", "😱", "🤔", "😴", "😇", "🍕",
            "☕", "🍺", "🎧", "🎮", "⚽", "🏀", "🚗", "💡", "💎", "💻"
        )

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val gridLayout = GridLayout(this).apply {
            columnCount = 8
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setPadding(8, 8, 8, 8)
        }

        for (emoji in emojis) {
            val btn = Button(this).apply {
                text = emoji
                textSize = 20f
                background = createButtonBg(theme.keyColor, 8f)
                setOnClickListener { commitChar(emoji) }
            }
            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = 110
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(4, 4, 4, 4)
            }
            gridLayout.addView(btn, params)
        }
        scroll.addView(gridLayout)
        keysContainer.addView(scroll)

        // Add Back button to return to keyboard
        val backRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(4, 4, 4, 4)
            }
        }
        val backBtn = Button(this).apply {
            text = "ABC Keyboard"
            textSize = 14f
            background = createButtonBg(theme.accentColor, 8f)
            setTextColor(AndroidColor.BLACK)
            setOnClickListener {
                isEmojiMode = false
                refreshKeyboardLayout()
            }
        }
        backRow.addView(backBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 100))
        keysContainer.addView(backRow)
    }

    private fun createButtonBg(color: Int, radiusDp: Float): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = radiusDp * resources.displayMetrics.density
        }
    }

    private fun commitChar(char: String) {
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
            else -> commitChar("\n")
        }
    }
}
