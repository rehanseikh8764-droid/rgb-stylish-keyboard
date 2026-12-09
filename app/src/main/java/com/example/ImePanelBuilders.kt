package com.example

import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

internal class ImePanelCallbacks(
    val activeTheme: () -> RgbThemeSpec,
    val getTypingMode: () -> TypingMode,
    val getFontStyle: () -> FontStyle,
    val getKeyboardSize: () -> KeyboardSize,
    val getOneHandedMode: () -> OneHandedMode,
    val getRgbEnabled: () -> Boolean,
    val onToggleRgbEnabled: () -> Unit,
    val getAppearance: () -> KeyboardAppearance,
    val onToggleAppearance: () -> Unit,
    val getClipEntries: () -> List<ClipEntry>,
    val isClipboardSelectionMode: () -> Boolean,
    val getSelectedClipIds: () -> Set<String>,
    val onToggleClipboardSelectionMode: () -> Unit,
    val onToggleClipSelection: (String) -> Unit,
    val onSelectAllClips: () -> Unit,
    val onTogglePinClip: (String) -> Unit,
    val onPinSelectedClips: () -> Unit,
    val onDeleteClipEntry: (String) -> Unit,
    val onDeleteSelectedClips: () -> Unit,
    val onClearUnpinnedClips: () -> Unit,
    val hasAutoScreenshotAccess: () -> Boolean,
    val onRequestAutoScreenshotAccess: () -> Unit,
    val getRecentScreenshotUri: () -> String?,
    val getRecentEmojis: () -> List<String>,
    val getSettingsCategory: () -> SettingsCategory,
    val setSettingsCategory: (SettingsCategory) -> Unit,
    val getFontsSubTab: () -> Int,
    val setFontsSubTab: (Int) -> Unit,
    val getSelectedEmojiCat: () -> Int,
    val setSelectedEmojiCat: (Int) -> Unit,
    val getSelectedSymbolCat: () -> Int,
    val setSelectedSymbolCat: (Int) -> Unit,
    val onOpenPanel: (ImePanelMode) -> Unit,
    val onSelectTypingMode: (TypingMode) -> Unit,
    val onSelectFontStyle: (FontStyle) -> Unit,
    val onInsertText: (String) -> Unit,
    val onInsertEmoji: (String) -> Unit,
    val onCopyCurrent: () -> Unit,
    val onUploadScreenshot: (String) -> Unit,
    val onDismissScreenshot: () -> Unit,
    val onSendDpad: (Int) -> Unit,
    val onSelectAll: () -> Unit,
    val onBackspace: () -> Unit,
    val onCycleKeyboardSize: () -> Unit,
    val onCycleOneHanded: () -> Unit,
    val onRefreshUi: () -> Unit,
    val onTriggerWave: (View) -> Unit,
    val onOpenFullApp: () -> Unit
)

internal enum class ImePanelMode {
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

internal object ImePanelBuilders {

    private data class ImePalette(
        val cardBg: Int,
        val selectedBg: Int,
        val tileBg: Int,
        val border: Int,
        val textPrimary: Int,
        val textSecondary: Int
    )

    private fun palette(cb: ImePanelCallbacks): ImePalette {
        val white = cb.getAppearance() == KeyboardAppearance.WHITE
        return if (white) {
            ImePalette(
                cardBg = AndroidColor.WHITE,
                selectedBg = AndroidColor.parseColor("#E7EEFA"),
                tileBg = AndroidColor.parseColor("#F1F4FA"),
                border = AndroidColor.parseColor("#CFD4DF"),
                textPrimary = AndroidColor.parseColor("#14161F"),
                textSecondary = AndroidColor.parseColor("#5C6375")
            )
        } else {
            ImePalette(
                cardBg = AndroidColor.parseColor("#161822"),
                selectedBg = AndroidColor.parseColor("#1D2332"),
                tileBg = AndroidColor.parseColor("#212433"),
                border = AndroidColor.parseColor("#282B3B"),
                textPrimary = AndroidColor.WHITE,
                textSecondary = AndroidColor.parseColor("#9DA2B3")
            )
        }
    }

    private fun selectedFg(accentInt: Int): Int =
        if (KeyboardThemes.isLightAccent(accentInt)) AndroidColor.parseColor("#081420") else AndroidColor.WHITE

    fun pillBg(fillColor: Int, strokeColor: Int, radiusDp: Float, density: Float): GradientDrawable {
        return GradientDrawable().apply {
            setColor(fillColor)
            cornerRadius = radiusDp * density
            setStroke(1, strokeColor)
        }
    }

    fun buildMoreToolsPanel(ctx: Context, container: LinearLayout, density: Float, cb: ImePanelCallbacks) {
        val theme = cb.activeTheme()
        val pal = palette(cb)
        val rgbOn = cb.getRgbEnabled()
        val ap = cb.getAppearance()
        val tools = listOf(
            Triple("A⇄अ", "Modes\n${cb.getTypingMode().shortBadge}") { cb.onOpenPanel(ImePanelMode.MODES) },
            Triple("𝐀", "Stylish\nFonts") { cb.onOpenPanel(ImePanelMode.FONTS) },
            Triple("@#₹", "All\nSymbols") { cb.onOpenPanel(ImePanelMode.ALL_SYMBOLS) },
            Triple("✥", "Text\nEditing") { cb.onOpenPanel(ImePanelMode.TEXT_EDIT) },
            Triple("1234", "Num\nPad") { cb.onOpenPanel(ImePanelMode.NUMPAD) },
            Triple("RGB", if (rgbOn) "RGB\nON" else "RGB\nOFF") { cb.onToggleRgbEnabled() },
            Triple(if (ap == KeyboardAppearance.WHITE) "☀" else "☾", "${ap.label}\nMode") { cb.onToggleAppearance() },
            Triple("↕", "Size\n${cb.getKeyboardSize().label}") {
                cb.setSettingsCategory(SettingsCategory.LAYOUT)
                cb.onOpenPanel(ImePanelMode.SETTINGS)
            }
        )

        val pad = (4 * density).toInt()
        for (chunk in tools.chunked(4)) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                    setMargins(pad, pad, pad, pad)
                }
            }
            for ((icon, label, action) in chunk) {
                val card = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    background = pillBg(pal.cardBg, pal.border, 12f, density)
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        cb.onTriggerWave(it)
                        action()
                    }
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                        setMargins(pad, 0, pad, 0)
                    }
                }
                val circle = TextView(ctx).apply {
                    text = icon
                    textSize = if (icon == "RGB") 11.5f else 14.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(pal.textPrimary)
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(pal.tileBg)
                    }
                    layoutParams = LinearLayout.LayoutParams((36 * density).toInt(), (36 * density).toInt()).apply {
                        bottomMargin = (4 * density).toInt()
                    }
                }
                card.addView(circle)
                card.addView(TextView(ctx).apply {
                    text = label
                    textSize = 10f
                    setTextColor(pal.textSecondary)
                    gravity = Gravity.CENTER
                    maxLines = 2
                })
                row.addView(card)
            }
            container.addView(row)
        }
    }

    fun buildModesPanel(ctx: Context, container: LinearLayout, density: Float, cb: ImePanelCallbacks) {
        val theme = cb.activeTheme()
        val pal = palette(cb)
        val mode = cb.getTypingMode()
        val font = cb.getFontStyle()

        fun addCard(row: LinearLayout, title: String, l1: String, l2: String, selected: Boolean, onClick: () -> Unit) {
            val card = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = pillBg(
                    if (selected) pal.selectedBg else pal.cardBg,
                    if (selected) theme.accentInt else pal.border,
                    10f,
                    density
                )
                setPadding((8 * density).toInt(), (6 * density).toInt(), (8 * density).toInt(), (6 * density).toInt())
                isClickable = true
                isFocusable = true
                setOnClickListener { onClick() }
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                    setMargins((4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt())
                }
            }
            card.addView(TextView(ctx).apply {
                text = title; textSize = 12f; typeface = Typeface.DEFAULT_BOLD
                setTextColor(pal.textPrimary); gravity = Gravity.CENTER; maxLines = 1
            })
            card.addView(TextView(ctx).apply {
                text = l1; textSize = 11f; setTextColor(pal.textSecondary); gravity = Gravity.CENTER; maxLines = 1
            })
            card.addView(TextView(ctx).apply {
                text = l2; textSize = 10.5f; setTextColor(theme.accentInt); gravity = Gravity.CENTER; maxLines = 1
            })
            row.addView(card)
        }

        val r1 = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        addCard(r1, "abc → हिंदी", "dog → डॉग", "cat → कैट", mode == TypingMode.HINGLISH_TO_HINDI) {
            cb.onSelectTypingMode(TypingMode.HINGLISH_TO_HINDI)
        }
        addCard(r1, "Hinglish → English", "kya haal hai", "→ How are you?", mode == TypingMode.HINGLISH_TO_ENGLISH) {
            cb.onSelectTypingMode(TypingMode.HINGLISH_TO_ENGLISH)
        }
        container.addView(r1)

        val r2 = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        addCard(r2, "English", "q w e r t y", "Glide & Suggest", mode == TypingMode.ENGLISH) {
            cb.onSelectTypingMode(TypingMode.ENGLISH)
        }
        addCard(r2, "𝐀 Fonts (${font.displayName})", "𝐁𝐨𝐥𝐝  𝐼𝑡𝑎𝑙𝑖𝑐", "𝔊𝔬𝔱𝔥𝔦𝔠  🅑🅤🅑🅑🅛🅔", font != FontStyle.NORMAL) {
            cb.onOpenPanel(ImePanelMode.FONTS)
        }
        container.addView(r2)
    }

    fun buildFontsPanel(ctx: Context, container: LinearLayout, density: Float, cb: ImePanelCallbacks) {
        val theme = cb.activeTheme()
        val pal = palette(cb)
        val subTab = cb.getFontsSubTab()

        val tabs = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (32 * density).toInt()).apply {
                bottomMargin = (4 * density).toInt()
            }
        }
        listOf("Unicode Fonts (${FontStyle.entries.size})", "Text Designs & Art").forEachIndexed { idx, label ->
            val selected = subTab == idx
            tabs.addView(TextView(ctx).apply {
                text = label
                textSize = 11f
                typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (selected) selectedFg(theme.accentInt) else pal.textPrimary)
                gravity = Gravity.CENTER
                background = pillBg(
                    if (selected) theme.accentInt else pal.cardBg,
                    if (selected) theme.accentInt else pal.border,
                    8f,
                    density
                )
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    cb.setFontsSubTab(idx)
                    cb.onRefreshUi()
                }
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                    setMargins((3 * density).toInt(), 0, (3 * density).toInt(), 0)
                }
            })
        }
        container.addView(tabs)

        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val grid = GridLayout(ctx).apply {
            columnCount = 2
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        if (subTab == 0) {
            val currentFont = cb.getFontStyle()
            for (style in FontStyle.entries) {
                val isSelected = style == currentFont
                val sample = if (style == FontStyle.NORMAL) "Normal abc" else UnicodeFontUtil.convert("Abc 123", style)
                val card = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    background = pillBg(
                        if (isSelected) pal.selectedBg else pal.cardBg,
                        if (isSelected) theme.accentInt else pal.border,
                        8f,
                        density
                    )
                    setPadding((6 * density).toInt(), (4 * density).toInt(), (6 * density).toInt(), (4 * density).toInt())
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { cb.onSelectFontStyle(style) }
                }
                card.addView(TextView(ctx).apply {
                    text = style.displayName; textSize = 12f
                    setTextColor(if (isSelected) theme.accentInt else pal.textPrimary); gravity = Gravity.CENTER; maxLines = 1
                })
                card.addView(TextView(ctx).apply {
                    text = sample; textSize = 10f
                    setTextColor(pal.textSecondary); gravity = Gravity.CENTER; maxLines = 1
                })
                grid.addView(card, GridLayout.LayoutParams().apply {
                    width = 0
                    height = (46 * density).toInt()
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins((3 * density).toInt(), (3 * density).toInt(), (3 * density).toInt(), (3 * density).toInt())
                })
            }
        } else {
            for (preset in KeyboardDataBank.textDesignPresets) {
                val card = TextView(ctx).apply {
                    text = preset.label
                    textSize = 11.5f
                    setTextColor(pal.textPrimary)
                    gravity = Gravity.CENTER
                    maxLines = 1
                    background = pillBg(pal.cardBg, pal.border, 8f, density)
                    setPadding((6 * density).toInt(), 0, (6 * density).toInt(), 0)
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        cb.onInsertText(preset.insertText)
                        cb.onOpenPanel(ImePanelMode.KEYBOARD)
                    }
                }
                grid.addView(card, GridLayout.LayoutParams().apply {
                    width = 0
                    height = (42 * density).toInt()
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins((3 * density).toInt(), (3 * density).toInt(), (3 * density).toInt(), (3 * density).toInt())
                })
            }
        }
        scroll.addView(grid)
        container.addView(scroll)
    }

    fun buildAllSymbolsPanel(ctx: Context, container: LinearLayout, density: Float, cb: ImePanelCallbacks) {
        val theme = cb.activeTheme()
        val pal = palette(cb)
        val categories = KeyboardDataBank.allSymbolCategories
        val selIdx = cb.getSelectedSymbolCat().coerceIn(0, categories.lastIndex)

        val tabScroll = HorizontalScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (32 * density).toInt()).apply {
                bottomMargin = (4 * density).toInt()
            }
            isHorizontalScrollBarEnabled = false
        }
        val tabRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        categories.forEachIndexed { idx, cat ->
            val selected = idx == selIdx
            tabRow.addView(TextView(ctx).apply {
                text = cat.title
                textSize = 11f
                typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (selected) selectedFg(theme.accentInt) else pal.textPrimary)
                gravity = Gravity.CENTER
                setPadding((10 * density).toInt(), 0, (10 * density).toInt(), 0)
                background = pillBg(
                    if (selected) theme.accentInt else pal.cardBg,
                    if (selected) theme.accentInt else pal.border,
                    8f,
                    density
                )
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    cb.setSelectedSymbolCat(idx)
                    cb.onRefreshUi()
                }
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (30 * density).toInt()).apply {
                    marginEnd = (5 * density).toInt()
                }
            })
        }
        tabScroll.addView(tabRow)
        container.addView(tabScroll)

        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val grid = GridLayout(ctx).apply {
            columnCount = 8
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        for (sym in categories[selIdx].symbols) {
            val btn = TextView(ctx).apply {
                text = sym
                textSize = 17f
                setTextColor(pal.textPrimary)
                gravity = Gravity.CENTER
                background = pillBg(pal.cardBg, pal.border, 7f, density)
                isClickable = true
                isFocusable = true
                setOnClickListener { cb.onInsertText(sym) }
            }
            grid.addView(btn, GridLayout.LayoutParams().apply {
                width = 0
                height = (40 * density).toInt()
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins((2 * density).toInt(), (2 * density).toInt(), (2 * density).toInt(), (2 * density).toInt())
            })
        }
        scroll.addView(grid)
        container.addView(scroll)
    }

    fun buildEmojiPanel(ctx: Context, container: LinearLayout, density: Float, cb: ImePanelCallbacks) {
        val theme = cb.activeTheme()
        val pal = palette(cb)
        val categories = KeyboardDataBank.emojiCategories
        val recent = cb.getRecentEmojis()
        val selIdx = cb.getSelectedEmojiCat().coerceIn(0, categories.lastIndex)
        val activeCat = categories[selIdx]
        val list = if (activeCat.id == "recent") recent.ifEmpty { categories[1].emojis.take(16) } else activeCat.emojis

        val tabScroll = HorizontalScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (34 * density).toInt())
            isHorizontalScrollBarEnabled = false
        }
        val tabRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        categories.forEachIndexed { idx, cat ->
            val selected = idx == selIdx
            tabRow.addView(TextView(ctx).apply {
                text = cat.icon
                textSize = 16f
                gravity = Gravity.CENTER
                background = if (selected) pillBg(pal.selectedBg, theme.accentInt, 8f, density) else null
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    cb.setSelectedEmojiCat(idx)
                    cb.onRefreshUi()
                }
                layoutParams = LinearLayout.LayoutParams((34 * density).toInt(), (30 * density).toInt()).apply {
                    marginEnd = (4 * density).toInt()
                }
            })
        }
        tabScroll.addView(tabRow)
        container.addView(tabScroll)

        container.addView(TextView(ctx).apply {
            text = activeCat.title
            textSize = 10.5f
            setTextColor(pal.textSecondary)
            setPadding((6 * density).toInt(), 0, 0, (3 * density).toInt())
        })

        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val grid = GridLayout(ctx).apply {
            columnCount = 8
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        for (em in list) {
            val btn = TextView(ctx).apply {
                text = em
                textSize = 20f
                gravity = Gravity.CENTER
                background = pillBg(pal.cardBg, pal.border, 8f, density)
                isClickable = true
                isFocusable = true
                setOnClickListener { cb.onInsertEmoji(em) }
            }
            grid.addView(btn, GridLayout.LayoutParams().apply {
                width = 0
                height = (40 * density).toInt()
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins((2 * density).toInt(), (2 * density).toInt(), (2 * density).toInt(), (2 * density).toInt())
            })
        }
        scroll.addView(grid)
        container.addView(scroll)
    }

    fun buildClipboardPanel(ctx: Context, container: LinearLayout, density: Float, cb: ImePanelCallbacks) {
        val theme = cb.activeTheme()
        val pal = palette(cb)
        val entries = cb.getClipEntries()
        val inSelectMode = cb.isClipboardSelectionMode()
        val selectedIds = cb.getSelectedClipIds()
        val hasAutoShot = cb.hasAutoScreenshotAccess()

        if (entries.isEmpty()) {
            val emptyBox = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            }
            emptyBox.addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_clipboard_clean)
                setColorFilter(pal.textSecondary)
                alpha = 0.28f
                layoutParams = LinearLayout.LayoutParams((30 * density).toInt(), (30 * density).toInt()).apply {
                    bottomMargin = (6 * density).toInt()
                }
            })
            emptyBox.addView(TextView(ctx).apply {
                text = "Copied text & screenshots appear here"
                textSize = 11f
                setTextColor(pal.textSecondary)
                alpha = 0.7f
                gravity = Gravity.CENTER
            })
            if (!hasAutoShot) {
                emptyBox.addView(TextView(ctx).apply {
                    text = "Enable Auto-Screenshot Capture"
                    textSize = 11f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(theme.accentInt)
                    gravity = Gravity.CENTER
                    setPadding((14 * density).toInt(), (7 * density).toInt(), (14 * density).toInt(), (7 * density).toInt())
                    background = pillBg(pal.cardBg, theme.accentInt, 10f, density)
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { cb.onRequestAutoScreenshotAccess() }
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = (10 * density).toInt()
                    }
                })
            }
            container.addView(emptyBox)
            return
        }

        // Slim header: clean count + Select pill when idle; compact multi-select bar when active
        val headerRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (30 * density).toInt()).apply {
                bottomMargin = (4 * density).toInt()
            }
        }
        fun addMiniPill(label: String, bg: Int, stroke: Int, textColor: Int, weight: Float = 0f, onClick: () -> Unit) {
            headerRow.addView(TextView(ctx).apply {
                text = label
                textSize = 10.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(textColor)
                gravity = Gravity.CENTER
                setPadding((9 * density).toInt(), 0, (9 * density).toInt(), 0)
                background = pillBg(bg, stroke, 7f, density)
                isClickable = true
                isFocusable = true
                setOnClickListener { onClick() }
                layoutParams = if (weight > 0f) {
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, weight).apply {
                        marginEnd = (4 * density).toInt()
                    }
                } else {
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT).apply {
                        marginStart = (4 * density).toInt()
                    }
                }
            })
        }

        if (!inSelectMode) {
            val pinnedCount = entries.count { it.pinned }
            val countLabel = if (pinnedCount > 0) {
                "Clipboard (${entries.size}) • $pinnedCount pinned"
            } else {
                "Clipboard (${entries.size})"
            }
            headerRow.addView(TextView(ctx).apply {
                text = countLabel
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(pal.textSecondary)
                setPadding((4 * density).toInt(), 0, 0, 0)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            if (!hasAutoShot) {
                addMiniPill("+ Auto Shot", pal.cardBg, theme.accentInt, theme.accentInt) {
                    cb.onRequestAutoScreenshotAccess()
                }
            }
            addMiniPill("Select", pal.cardBg, pal.border, pal.textPrimary) {
                cb.onToggleClipboardSelectionMode()
            }
        } else {
            val selCount = selectedIds.size
            val allSelected = selCount == entries.size && entries.isNotEmpty()
            val allSelectedPinned = selCount > 0 && entries.filter { it.id in selectedIds }.all { it.pinned }
            addMiniPill(
                if (allSelected) "None" else "All",
                pal.cardBg,
                pal.border,
                pal.textPrimary,
                weight = 1f
            ) { cb.onSelectAllClips() }
            addMiniPill(
                when {
                    selCount > 0 && allSelectedPinned -> "Unpin ($selCount)"
                    selCount > 0 -> "Pin ($selCount)"
                    else -> "Pin"
                },
                pal.cardBg,
                theme.accentInt,
                theme.accentInt,
                weight = 1.05f
            ) { cb.onPinSelectedClips() }
            addMiniPill(
                if (selCount > 0) "Delete ($selCount)" else "Delete",
                pal.cardBg,
                if (selCount > 0) AndroidColor.parseColor("#E53935") else pal.border,
                if (selCount > 0) AndroidColor.parseColor("#E53935") else pal.textSecondary,
                weight = 1.15f
            ) { cb.onDeleteSelectedClips() }
            addMiniPill(
                "Done",
                theme.accentInt,
                theme.accentInt,
                selectedFg(theme.accentInt),
                weight = 0.85f
            ) { cb.onToggleClipboardSelectionMode() }
        }
        container.addView(headerRow)

        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val grid = GridLayout(ctx).apply {
            columnCount = 2
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val boxHeightPx = (68 * density).toInt()
        val boxGapPx = (3 * density).toInt()

        for (entry in entries) {
            val isSelected = inSelectMode && (entry.id in selectedIds)
            val boxBg = when {
                isSelected -> pal.selectedBg
                entry.pinned -> pal.selectedBg
                else -> pal.cardBg
            }
            val boxBorder = when {
                isSelected || entry.pinned -> theme.accentInt
                else -> pal.border
            }

            val box = FrameLayout(ctx).apply {
                background = pillBg(boxBg, boxBorder, 9f, density)
                clipToOutline = true
                outlineProvider = object : android.view.ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: android.graphics.Outline) {
                        outline.setRoundRect(0, 0, view.width, view.height, 9f * density)
                    }
                }
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    if (inSelectMode) {
                        cb.onToggleClipSelection(entry.id)
                    } else if (entry.type == ClipEntryType.IMAGE) {
                        cb.onUploadScreenshot(entry.imageUri)
                    } else {
                        cb.onInsertText(entry.text)
                    }
                }
                setOnLongClickListener {
                    if (!inSelectMode) {
                        cb.onToggleClipboardSelectionMode()
                    }
                    cb.onToggleClipSelection(entry.id)
                    true
                }
            }

            if (entry.type == ClipEntryType.IMAGE) {
                val bmp = ScreenshotClipboardHelper.loadThumbnail(ctx, entry.imageUri, 160)
                if (bmp != null) {
                    box.addView(ImageView(ctx).apply {
                        setImageBitmap(bmp)
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT
                        )
                    })
                } else {
                    box.addView(ImageView(ctx).apply {
                        setImageResource(R.drawable.ic_clipboard_clean)
                        setColorFilter(theme.accentInt)
                        layoutParams = FrameLayout.LayoutParams(
                            (22 * density).toInt(),
                            (22 * density).toInt(),
                            Gravity.CENTER
                        )
                    })
                }
                box.addView(TextView(ctx).apply {
                    text = entry.label.ifBlank { "Screenshot" }
                    textSize = 9.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(AndroidColor.WHITE)
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    gravity = Gravity.CENTER_VERTICAL
                    setBackgroundColor(AndroidColor.parseColor("#990B0E17"))
                    setPadding((6 * density).toInt(), (2 * density).toInt(), (6 * density).toInt(), (2 * density).toInt())
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM
                    )
                })
            } else {
                val endPadDp = if (inSelectMode || entry.pinned) 22 else 7
                val cleaned = entry.text.replace(Regex("\\s+"), " ").trim()
                val initialSp = initialClipTextSizeSp(cleaned.length)
                val tv = TextView(ctx).apply {
                    text = cleaned
                    maxLines = 12
                    ellipsize = TextUtils.TruncateAt.END
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, initialSp)
                    setLineSpacing(0f, 0.90f)
                    includeFontPadding = false
                    breakStrategy = Layout.BREAK_STRATEGY_SIMPLE
                    setTextColor(pal.textPrimary)
                    gravity = Gravity.TOP or Gravity.START
                    setPadding((7 * density).toInt(), (6 * density).toInt(), (endPadDp * density).toInt(), (5 * density).toInt())
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }
                attachAdaptiveClipTextSizer(tv, cleaned)
                box.addView(tv)
            }

            // ONLY show pin icon when entry.pinned == true (NO pin icon on unpinned boxes)
            if (inSelectMode) {
                box.addView(TextView(ctx).apply {
                    text = if (isSelected) "✓" else ""
                    textSize = 10.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(selectedFg(theme.accentInt))
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(if (isSelected) theme.accentInt else AndroidColor.parseColor("#B01A1D28"))
                        setStroke(1, if (isSelected) theme.accentInt else pal.border)
                    }
                    layoutParams = FrameLayout.LayoutParams(
                        (18 * density).toInt(),
                        (18 * density).toInt(),
                        Gravity.TOP or Gravity.END
                    ).apply {
                        topMargin = (4 * density).toInt()
                        marginEnd = (4 * density).toInt()
                    }
                })
            } else if (entry.pinned) {
                val pinBadge = FrameLayout(ctx).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(AndroidColor.parseColor("#CC161822"))
                        setStroke(1, theme.accentInt)
                    }
                    layoutParams = FrameLayout.LayoutParams(
                        (18 * density).toInt(),
                        (18 * density).toInt(),
                        Gravity.TOP or Gravity.END
                    ).apply {
                        topMargin = (4 * density).toInt()
                        marginEnd = (4 * density).toInt()
                    }
                }
                pinBadge.addView(ImageView(ctx).apply {
                    setImageResource(R.drawable.ic_pin_clean)
                    setColorFilter(theme.accentInt)
                    layoutParams = FrameLayout.LayoutParams(
                        (11 * density).toInt(),
                        (11 * density).toInt(),
                        Gravity.CENTER
                    )
                })
                box.addView(pinBadge)
            }

            grid.addView(box, GridLayout.LayoutParams().apply {
                width = 0
                height = boxHeightPx
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(boxGapPx, boxGapPx, boxGapPx, boxGapPx)
            })
        }

        if (entries.size % 2 == 1) {
            grid.addView(View(ctx), GridLayout.LayoutParams().apply {
                width = 0
                height = boxHeightPx
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(boxGapPx, boxGapPx, boxGapPx, boxGapPx)
            })
        }

        scroll.addView(grid)
        container.addView(scroll)
    }

    private fun initialClipTextSizeSp(length: Int): Float = when {
        length <= 36 -> 11.5f
        length <= 75 -> 9.8f
        length <= 130 -> 8.2f
        length <= 220 -> 7.0f
        else -> 5.8f
    }

    private fun attachAdaptiveClipTextSizer(tv: TextView, cleaned: String) {
        if (cleaned.isEmpty()) return
        val candidateSizes = floatArrayOf(11.5f, 10.5f, 9.5f, 8.5f, 7.5f, 6.5f, 5.8f, 5.2f)
        var lastW = -1
        var lastH = -1
        tv.addOnLayoutChangeListener { _, left, top, right, bottom, _, _, _, _ ->
            val w = right - left
            val h = bottom - top
            if (w <= 0 || h <= 0 || (w == lastW && h == lastH)) return@addOnLayoutChangeListener
            lastW = w
            lastH = h
            val availW = (w - tv.paddingLeft - tv.paddingRight).coerceAtLeast(1)
            val availH = (h - tv.paddingTop - tv.paddingBottom).coerceAtLeast(1)
            val metrics = tv.resources.displayMetrics
            val measurePaint = TextPaint(tv.paint)

            var chosenSp = candidateSizes.last()
            var chosenMaxLines = 12
            var matchedExact = false
            for (sp in candidateSizes) {
                measurePaint.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, metrics)
                val sl = StaticLayout.Builder.obtain(cleaned, 0, cleaned.length, measurePaint, availW)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(0f, 0.90f)
                    .setIncludePad(false)
                    .setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE)
                    .build()
                if (sl.height <= availH) {
                    chosenSp = sp
                    chosenMaxLines = sl.lineCount.coerceAtLeast(1)
                    matchedExact = true
                    break
                }
            }
            if (!matchedExact) {
                measurePaint.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, chosenSp, metrics)
                val singleLineH = (measurePaint.fontSpacing * 0.90f).coerceAtLeast(1f)
                chosenMaxLines = (availH / singleLineH).toInt().coerceIn(1, 14)
            }

            val targetPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, chosenSp, metrics)
            if (kotlin.math.abs(tv.textSize - targetPx) > 0.4f || tv.maxLines != chosenMaxLines) {
                tv.post {
                    tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, chosenSp)
                    tv.maxLines = chosenMaxLines
                }
            }
        }
    }

    fun buildTextEditPanel(ctx: Context, container: LinearLayout, density: Float, cb: ImePanelCallbacks) {
        val theme = cb.activeTheme()
        val pal = palette(cb)
        val rootRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            setPadding((4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt())
        }

        val dpadCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.2f).apply {
                marginEnd = (6 * density).toInt()
            }
        }
        fun dpadBtn(label: String, onClick: () -> Unit): TextView {
            return TextView(ctx).apply {
                text = label
                textSize = 18f
                setTextColor(pal.textPrimary)
                gravity = Gravity.CENTER
                background = pillBg(pal.cardBg, theme.accentInt, 10f, density)
                isClickable = true
                isFocusable = true
                setOnClickListener { onClick() }
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                    setMargins((3 * density).toInt(), (3 * density).toInt(), (3 * density).toInt(), (3 * density).toInt())
                }
            }
        }
        val topDpad = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        topDpad.addView(View(ctx).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        topDpad.addView(dpadBtn("▲") { cb.onSendDpad(KeyEvent.KEYCODE_DPAD_UP) })
        topDpad.addView(View(ctx).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        dpadCol.addView(topDpad)

        val botDpad = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        botDpad.addView(dpadBtn("◀") { cb.onSendDpad(KeyEvent.KEYCODE_DPAD_LEFT) })
        botDpad.addView(dpadBtn("▼") { cb.onSendDpad(KeyEvent.KEYCODE_DPAD_DOWN) })
        botDpad.addView(dpadBtn("▶") { cb.onSendDpad(KeyEvent.KEYCODE_DPAD_RIGHT) })
        dpadCol.addView(botDpad)
        rootRow.addView(dpadCol)

        val actionsCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        }
        fun actionBtn(label: String, onClick: () -> Unit): TextView {
            return TextView(ctx).apply {
                text = label
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(pal.textPrimary)
                gravity = Gravity.CENTER
                background = pillBg(pal.cardBg, pal.border, 10f, density)
                isClickable = true
                isFocusable = true
                setOnClickListener { onClick() }
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                    setMargins((3 * density).toInt(), (3 * density).toInt(), (3 * density).toInt(), (3 * density).toInt())
                }
            }
        }
        val act1 = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        act1.addView(actionBtn("Select All") { cb.onSelectAll() })
        act1.addView(actionBtn("Copy") { cb.onCopyCurrent() })
        actionsCol.addView(act1)

        val act2 = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        act2.addView(actionBtn("Paste") {
            cb.getClipEntries().firstOrNull { it.type == ClipEntryType.TEXT && it.text.isNotBlank() }?.let {
                cb.onInsertText(it.text)
            }
        })
        act2.addView(actionBtn("⌫ Del") { cb.onBackspace() })
        actionsCol.addView(act2)
        rootRow.addView(actionsCol)

        container.addView(rootRow)
    }

    fun buildCategorizedSettingsPanel(
        ctx: Context,
        container: LinearLayout,
        density: Float,
        cb: ImePanelCallbacks,
        onTogglePrefChanged: (String) -> Unit
    ) {
        val theme = cb.activeTheme()
        val pal = palette(cb)
        val cat = cb.getSettingsCategory()

        val tabRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (32 * density).toInt()).apply {
                bottomMargin = (4 * density).toInt()
            }
        }
        for (c in SettingsCategory.entries) {
            val selected = c == cat
            tabRow.addView(TextView(ctx).apply {
                text = c.shortLabel
                textSize = 11f
                typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (selected) selectedFg(theme.accentInt) else pal.textPrimary)
                gravity = Gravity.CENTER
                background = pillBg(
                    if (selected) theme.accentInt else pal.cardBg,
                    if (selected) theme.accentInt else pal.border,
                    8f,
                    density
                )
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    cb.setSettingsCategory(c)
                    cb.onRefreshUi()
                }
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                    setMargins((2 * density).toInt(), 0, (2 * density).toInt(), 0)
                }
            })
        }
        container.addView(tabRow)

        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val list = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setPadding((3 * density).toInt(), (2 * density).toInt(), (3 * density).toInt(), (4 * density).toInt())
        }

        fun addToggle(title: String, sub: String, checked: Boolean, key: String) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = pillBg(pal.cardBg, pal.border, 10f, density)
                setPadding((10 * density).toInt(), (8 * density).toInt(), (10 * density).toInt(), (8 * density).toInt())
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = (5 * density).toInt()
                }
                isClickable = true
                isFocusable = true
                setOnClickListener { onTogglePrefChanged(key) }
            }
            val textCol = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = (8 * density).toInt()
                }
            }
            textCol.addView(TextView(ctx).apply {
                text = title; textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setTextColor(pal.textPrimary)
            })
            textCol.addView(TextView(ctx).apply {
                text = sub; textSize = 10f; setTextColor(pal.textSecondary)
            })
            row.addView(textCol)
            row.addView(TextView(ctx).apply {
                text = if (checked) "ON" else "OFF"
                textSize = 10f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (checked) selectedFg(theme.accentInt) else pal.textSecondary)
                gravity = Gravity.CENTER
                background = pillBg(
                    if (checked) theme.accentInt else pal.tileBg,
                    if (checked) theme.accentInt else pal.border,
                    12f,
                    density
                )
                layoutParams = LinearLayout.LayoutParams((44 * density).toInt(), (22 * density).toInt())
            })
            list.addView(row)
        }

        when (cat) {
            SettingsCategory.GENERAL -> {
                val currentMode = cb.getTypingMode()
                val modeRow = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (34 * density).toInt()).apply {
                        bottomMargin = (6 * density).toInt()
                    }
                }
                for (m in TypingMode.entries) {
                    val sel = m == currentMode
                    modeRow.addView(TextView(ctx).apply {
                        text = m.label
                        textSize = 10.5f
                        setTextColor(if (sel) theme.accentInt else pal.textPrimary)
                        gravity = Gravity.CENTER
                        background = pillBg(
                            if (sel) pal.selectedBg else pal.cardBg,
                            if (sel) theme.accentInt else pal.border,
                            8f,
                            density
                        )
                        isClickable = true
                        isFocusable = true
                        setOnClickListener {
                            KeyboardPrefs.setTypingMode(ctx, m)
                            cb.onRefreshUi()
                        }
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                            marginEnd = (4 * density).toInt()
                        }
                    })
                }
                list.addView(modeRow)
                addToggle("Key Tap Sound", "Play crisp click sound on taps", KeyboardPrefs.isKeySoundEnabled(ctx), "sound")
                addToggle("Key Tap Vibration", "Haptic feedback on key taps", KeyboardPrefs.isKeyVibrationEnabled(ctx), "vibration")
                val vLang = KeyboardPrefs.getVoiceLanguage(ctx)
                addToggle("Voice Mic Language", if (vLang == "hi-IN") "Hindi (hi-IN)" else "English / Hinglish (en-IN)", vLang == "hi-IN", "voice_lang")
                list.addView(TextView(ctx).apply {
                    text = "Open Full App Settings"
                    textSize = 12f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(theme.accentInt)
                    gravity = Gravity.CENTER
                    background = pillBg(pal.cardBg, theme.accentInt, 9f, density)
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { cb.onOpenFullApp() }
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (38 * density).toInt())
                })
            }

            SettingsCategory.TYPING -> {
                addToggle("Red Spell-Check Wave", "Underline misspelled words only", KeyboardPrefs.isSpellCheckWaveEnabled(ctx), "spell_wave")
                addToggle("Glide Typing (Swipe)", "Accurate start-to-end swipe decoding", KeyboardPrefs.isGlideTypingEnabled(ctx), "glide")
                addToggle("Auto-Suggestions Bar", "Scrollable smart & learned suggestions", KeyboardPrefs.isAutoSuggestionsEnabled(ctx), "suggestions")
                addToggle("Auto-Convert on Space", "Convert Hinglish word on Space", KeyboardPrefs.isAutoConvert(ctx), "autoconvert")
                addToggle("Key Press Popup", "Floating key badge on tap", KeyboardPrefs.isPopupEnabled(ctx), "popup")
            }

            SettingsCategory.RGB_GLOW -> {
                addToggle("RGB Lighting", "Turn typing ocean-wave lighting ON or OFF", KeyboardPrefs.isRgbEnabled(ctx), "rgb_master")
                list.addView(TextView(ctx).apply {
                    text = "Keyboard Background Mode"
                    textSize = 11.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(pal.textSecondary)
                    setPadding((4 * density).toInt(), (3 * density).toInt(), 0, (4 * density).toInt())
                })
                val curAp = cb.getAppearance()
                val apRow = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (34 * density).toInt()).apply {
                        bottomMargin = (6 * density).toInt()
                    }
                }
                for (ap in KeyboardAppearance.entries) {
                    val sel = ap == curAp
                    apRow.addView(TextView(ctx).apply {
                        text = "${ap.label} Mode"
                        textSize = 11f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(if (sel) selectedFg(theme.accentInt) else pal.textPrimary)
                        gravity = Gravity.CENTER
                        background = pillBg(
                            if (sel) theme.accentInt else pal.cardBg,
                            if (sel) theme.accentInt else pal.border,
                            8f,
                            density
                        )
                        isClickable = true
                        isFocusable = true
                        setOnClickListener {
                            KeyboardPrefs.setAppearance(ctx, ap)
                            cb.onRefreshUi()
                        }
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                            marginEnd = (4 * density).toInt()
                        }
                    })
                }
                list.addView(apRow)

                addToggle("Tap Reflect Wave", "Deep Red → Blue → Green → Yellow border waves", KeyboardPrefs.isReflectWaveEnabled(ctx), "reflect")
                list.addView(TextView(ctx).apply {
                    text = "Always-On Key Border Glow"
                    textSize = 11.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(pal.textSecondary)
                    setPadding((4 * density).toInt(), (3 * density).toInt(), 0, (4 * density).toInt())
                })
                val glowMode = KeyboardPrefs.getBorderGlowMode(ctx)
                val glowScroll = HorizontalScrollView(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (34 * density).toInt()).apply {
                        bottomMargin = (6 * density).toInt()
                    }
                    isHorizontalScrollBarEnabled = false
                }
                val glowInner = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
                for (gm in BorderGlowMode.entries) {
                    val sel = gm == glowMode
                    val cInt = gm.previewHex.toInt()
                    glowInner.addView(TextView(ctx).apply {
                        text = gm.label
                        textSize = 11f
                        setTextColor(if (sel) selectedFg(cInt) else pal.textPrimary)
                        gravity = Gravity.CENTER
                        setPadding((10 * density).toInt(), 0, (10 * density).toInt(), 0)
                        background = pillBg(if (sel) cInt else pal.cardBg, if (sel) cInt else pal.border, 8f, density)
                        isClickable = true
                        isFocusable = true
                        setOnClickListener {
                            KeyboardPrefs.setBorderGlowMode(ctx, gm)
                            cb.onRefreshUi()
                        }
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (30 * density).toInt()).apply {
                            marginEnd = (5 * density).toInt()
                        }
                    })
                }
                glowScroll.addView(glowInner)
                list.addView(glowScroll)

                list.addView(TextView(ctx).apply {
                    text = "Tap Wave Palette"
                    textSize = 11.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(pal.textSecondary)
                    setPadding((4 * density).toInt(), (2 * density).toInt(), 0, (4 * density).toInt())
                })
                val thIdx = KeyboardPrefs.getThemeIndex(ctx)
                val isWaveOff = !KeyboardPrefs.isReflectWaveEnabled(ctx) || !cb.getRgbEnabled()
                val thScroll = HorizontalScrollView(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (36 * density).toInt())
                    isHorizontalScrollBarEnabled = false
                }
                val thInner = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
                val offBgColor = if (isWaveOff) AndroidColor.parseColor("#2B2E3D") else pal.cardBg
                thInner.addView(TextView(ctx).apply {
                    text = "Off"
                    textSize = 11f
                    typeface = if (isWaveOff) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    setTextColor(if (isWaveOff) AndroidColor.WHITE else pal.textPrimary)
                    gravity = Gravity.CENTER
                    setPadding((12 * density).toInt(), 0, (12 * density).toInt(), 0)
                    background = pillBg(offBgColor, if (isWaveOff) theme.accentInt else pal.border, 8f, density)
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        KeyboardPrefs.setReflectWaveEnabled(ctx, false)
                        cb.onRefreshUi()
                    }
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (32 * density).toInt()).apply {
                        marginEnd = (5 * density).toInt()
                    }
                })
                KeyboardThemes.all.forEachIndexed { idx, th ->
                    val sel = !isWaveOff && idx == thIdx
                    thInner.addView(TextView(ctx).apply {
                        text = th.name
                        textSize = 11f
                        setTextColor(if (sel) selectedFg(th.accentInt) else pal.textPrimary)
                        gravity = Gravity.CENTER
                        setPadding((10 * density).toInt(), 0, (10 * density).toInt(), 0)
                        background = pillBg(if (sel) th.accentInt else pal.cardBg, if (sel) th.accentInt else pal.border, 8f, density)
                        isClickable = true
                        isFocusable = true
                        setOnClickListener {
                            KeyboardPrefs.setThemeIndex(ctx, idx)
                            KeyboardPrefs.setReflectWaveEnabled(ctx, true)
                            if (!cb.getRgbEnabled()) {
                                KeyboardPrefs.setRgbEnabled(ctx, true)
                            }
                            cb.onRefreshUi()
                        }
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (32 * density).toInt()).apply {
                            marginEnd = (5 * density).toInt()
                        }
                    })
                }
                thScroll.addView(thInner)
                list.addView(thScroll)
            }

            SettingsCategory.LAYOUT -> {
                addToggle("Dedicated Number Row", "Show 1–0 row above QWERTY keys", KeyboardPrefs.isNumberRowEnabled(ctx), "number_row")
                list.addView(TextView(ctx).apply {
                    text = "Keyboard Height & Key Size"
                    textSize = 11.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(pal.textSecondary)
                    setPadding((4 * density).toInt(), (3 * density).toInt(), 0, (4 * density).toInt())
                })
                val curSize = cb.getKeyboardSize()
                val szRow = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (34 * density).toInt()).apply {
                        bottomMargin = (6 * density).toInt()
                    }
                }
                for (sz in KeyboardSize.entries) {
                    val sel = sz == curSize
                    szRow.addView(TextView(ctx).apply {
                        text = sz.label
                        textSize = 11f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(if (sel) selectedFg(theme.accentInt) else pal.textPrimary)
                        gravity = Gravity.CENTER
                        background = pillBg(
                            if (sel) theme.accentInt else pal.cardBg,
                            if (sel) theme.accentInt else pal.border,
                            8f,
                            density
                        )
                        isClickable = true
                        isFocusable = true
                        setOnClickListener {
                            KeyboardPrefs.setKeyboardSize(ctx, sz)
                            cb.onRefreshUi()
                        }
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                            marginEnd = (4 * density).toInt()
                        }
                    })
                }
                list.addView(szRow)

                list.addView(TextView(ctx).apply {
                    text = "One-Handed Mode"
                    textSize = 11.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(pal.textSecondary)
                    setPadding((4 * density).toInt(), (2 * density).toInt(), 0, (4 * density).toInt())
                })
                val curOne = cb.getOneHandedMode()
                val ohRow = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (34 * density).toInt())
                }
                for (oh in OneHandedMode.entries) {
                    val sel = oh == curOne
                    ohRow.addView(TextView(ctx).apply {
                        text = oh.label
                        textSize = 11f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(if (sel) selectedFg(theme.accentInt) else pal.textPrimary)
                        gravity = Gravity.CENTER
                        background = pillBg(
                            if (sel) theme.accentInt else pal.cardBg,
                            if (sel) theme.accentInt else pal.border,
                            8f,
                            density
                        )
                        isClickable = true
                        isFocusable = true
                        setOnClickListener {
                            KeyboardPrefs.setOneHandedMode(ctx, oh)
                            cb.onRefreshUi()
                        }
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                            marginEnd = (4 * density).toInt()
                        }
                    })
                }
                list.addView(ohRow)
            }
        }
        scroll.addView(list)
        container.addView(scroll)
    }
}
