package com.example

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.hypot

class RGBKeyboardService : InputMethodService() {

    private var currentThemeIndex = 0
    private val themes = arrayOf(
        KeyboardThemeInfo(
            name = "Rainbow Wave",
            bgColor = AndroidColor.parseColor("#0B0B0F"),
            keyColor = AndroidColor.parseColor("#1A1B22"),
            specialKeyColor = AndroidColor.parseColor("#14151B"),
            textColor = AndroidColor.WHITE,
            accentColor = AndroidColor.parseColor("#00FFFF"),
            waveColors = intArrayOf(
                AndroidColor.parseColor("#FF0055"),
                AndroidColor.parseColor("#FF6600"),
                AndroidColor.parseColor("#FFD700"),
                AndroidColor.parseColor("#00FF66"),
                AndroidColor.parseColor("#00FFFF"),
                AndroidColor.parseColor("#3366FF"),
                AndroidColor.parseColor("#AA00FF")
            )
        ),
        KeyboardThemeInfo(
            name = "Neon Pink",
            bgColor = AndroidColor.parseColor("#0B0B0F"),
            keyColor = AndroidColor.parseColor("#1A1B22"),
            specialKeyColor = AndroidColor.parseColor("#14151B"),
            textColor = AndroidColor.parseColor("#FFE6FA"),
            accentColor = AndroidColor.parseColor("#FF0055"),
            waveColors = intArrayOf(
                AndroidColor.parseColor("#FF0055"),
                AndroidColor.parseColor("#FF3399"),
                AndroidColor.parseColor("#FF66CC"),
                AndroidColor.parseColor("#FFFFFF"),
                AndroidColor.parseColor("#CC00FF"),
                AndroidColor.parseColor("#AA00FF")
            )
        ),
        KeyboardThemeInfo(
            name = "Cyber Blue",
            bgColor = AndroidColor.parseColor("#0B0B0F"),
            keyColor = AndroidColor.parseColor("#1A1B22"),
            specialKeyColor = AndroidColor.parseColor("#14151B"),
            textColor = AndroidColor.parseColor("#E0F7FF"),
            accentColor = AndroidColor.parseColor("#00FFFF"),
            waveColors = intArrayOf(
                AndroidColor.parseColor("#00FFFF"),
                AndroidColor.parseColor("#00CCFF"),
                AndroidColor.parseColor("#0088FF"),
                AndroidColor.parseColor("#FFFFFF"),
                AndroidColor.parseColor("#00FFCC"),
                AndroidColor.parseColor("#3344FF")
            )
        ),
        KeyboardThemeInfo(
            name = "Gold",
            bgColor = AndroidColor.parseColor("#0B0B0F"),
            keyColor = AndroidColor.parseColor("#1A1B22"),
            specialKeyColor = AndroidColor.parseColor("#14151B"),
            textColor = AndroidColor.parseColor("#FFF6DB"),
            accentColor = AndroidColor.parseColor("#FFD700"),
            waveColors = intArrayOf(
                AndroidColor.parseColor("#FFD700"),
                AndroidColor.parseColor("#FFA500"),
                AndroidColor.parseColor("#FFEE55"),
                AndroidColor.parseColor("#FFFFFF"),
                AndroidColor.parseColor("#FF8800"),
                AndroidColor.parseColor("#FFD700")
            )
        ),
        KeyboardThemeInfo(
            name = "Matrix Green",
            bgColor = AndroidColor.parseColor("#0B0B0F"),
            keyColor = AndroidColor.parseColor("#1A1B22"),
            specialKeyColor = AndroidColor.parseColor("#14151B"),
            textColor = AndroidColor.parseColor("#E0FFE6"),
            accentColor = AndroidColor.parseColor("#00FF66"),
            waveColors = intArrayOf(
                AndroidColor.parseColor("#00FF66"),
                AndroidColor.parseColor("#33FF99"),
                AndroidColor.parseColor("#00CC44"),
                AndroidColor.parseColor("#FFFFFF"),
                AndroidColor.parseColor("#99FF00"),
                AndroidColor.parseColor("#00FF66")
            )
        )
    )

    private var currentFontStyle = FontStyle.NORMAL
    private var isUppercase = false
    private var isSymbolsMode = false
    private var isEmojiMode = false

    private var rootLayout: FixedHeightFrameLayout? = null
    private var contentLayout: LinearLayout? = null
    private var keysContainer: LinearLayout? = null
    private var fontScroll: LinearLayout? = null
    private var rgbBorderOverlay: RgbBorderOverlayView? = null
    private var popupTextView: TextView? = null

    private val registeredKeyViews = mutableListOf<View>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var backspaceRunnable: Runnable? = null

    data class KeyboardThemeInfo(
        val name: String,
        val bgColor: Int,
        val keyColor: Int,
        val specialKeyColor: Int,
        val textColor: Int,
        val accentColor: Int,
        val waveColors: IntArray
    )

    /**
     * Forces the root IME view to remain strictly compact (275dp) so it never stretches
     * to fullscreen height even on API 35/36 edge-to-edge IME windows.
     */
    class FixedHeightFrameLayout(
        context: Context,
        private val targetHeightPx: Int
    ) : FrameLayout(context) {
        init {
            clipChildren = true
            clipToPadding = true
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val fixedHeightSpec = MeasureSpec.makeMeasureSpec(targetHeightPx, MeasureSpec.EXACTLY)
            super.onMeasure(widthMeasureSpec, fixedHeightSpec)
        }
    }

    /**
     * Draws Desh-Keyboard-style radial RGB shockwaves strictly along the rounded borders
     * and corners of every key, spreading smoothly from the tapped key across the entire keyboard.
     */
    class RgbBorderOverlayView(
        context: Context,
        private val keyViewsProvider: () -> List<View>
    ) : View(context) {

        private data class Wave(
            val cx: Float,
            val cy: Float,
            val startTimeMs: Long,
            val colors: IntArray
        )

        private val activeWaves = mutableListOf<Wave>()
        private val density = context.resources.displayMetrics.density
        private val cornerRadiusPx = 8f * density
        private val bandWidthPx = 185f * density
        private val waveDurationMs = 720f

        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.8f * density
        }
        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4.2f * density
        }
        private val pressedBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.2f * density
        }

        private var pressedKeyRect: RectF? = null
        private var pressedKeyColor: Int = AndroidColor.CYAN
        private val tempRect = RectF()

        init {
            isClickable = false
            isFocusable = false
        }

        fun setPressedKey(view: View?, accentColor: Int) {
            if (view == null) {
                pressedKeyRect = null
            } else {
                val rect = RectF()
                if (computeRectRelativeToOverlay(view, rect)) {
                    pressedKeyRect = rect
                    pressedKeyColor = accentColor
                }
            }
            invalidate()
        }

        fun addWave(cx: Float, cy: Float, colors: IntArray) {
            activeWaves.add(Wave(cx, cy, SystemClock.uptimeMillis(), colors))
            if (activeWaves.size > 8) {
                activeWaves.removeAt(0)
            }
            postInvalidateOnAnimation()
        }

        private fun computeRectRelativeToOverlay(view: View, outRect: RectF): Boolean {
            if (view.width <= 0 || view.height <= 0) return false
            var left = 0f
            var top = 0f
            var current: View? = view
            val overlayParent = this.parent as? View ?: return false

            while (current != null && current !== overlayParent) {
                left += current.left - current.scrollX
                top += current.top - current.scrollY
                val p = current.parent
                current = if (p is View) p else null
            }
            if (current !== overlayParent) return false

            val adjLeft = left - this.left
            val adjTop = top - this.top
            outRect.set(adjLeft, adjTop, adjLeft + view.width, adjTop + view.height)
            return true
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val keyViews = keyViewsProvider()
            if (keyViews.isEmpty()) return

            val keyRects = ArrayList<RectF>(keyViews.size)
            for (v in keyViews) {
                if (v.visibility != VISIBLE) continue
                val r = RectF()
                if (computeRectRelativeToOverlay(v, r)) {
                    keyRects.add(r)
                }
            }
            if (keyRects.isEmpty()) return

            val now = SystemClock.uptimeMillis()
            val maxDist = hypot(width.toFloat().coerceAtLeast(1f), height.toFloat().coerceAtLeast(1f)) * 1.05f

            val iterator = activeWaves.iterator()
            while (iterator.hasNext()) {
                val wave = iterator.next()
                val elapsed = (now - wave.startTimeMs).toFloat()
                if (elapsed >= waveDurationMs) {
                    iterator.remove()
                    continue
                }

                val progress = (elapsed / waveDurationMs).coerceIn(0f, 1f)
                // Ease-out expansion so wave bursts quickly from the pressed key and glides across corners
                val eased = 1f - (1f - progress) * (1f - progress)
                val frontRadius = eased * maxDist
                val outerRadius = (frontRadius + bandWidthPx * 0.45f).coerceAtLeast(2f)
                val innerRadius = (frontRadius - bandWidthPx * 0.65f).coerceAtLeast(0f)

                val alphaFactor = when {
                    progress < 0.15f -> 1f
                    else -> (1f - ((progress - 0.15f) / 0.85f)).coerceIn(0f, 1f)
                }

                val n = wave.colors.size
                val shaderColors = IntArray(n + 2)
                val shaderStops = FloatArray(n + 2)

                val startStop = (innerRadius / outerRadius).coerceIn(0f, 0.92f)
                val span = (1f - startStop).coerceAtLeast(0.08f)

                shaderColors[0] = AndroidColor.TRANSPARENT
                shaderStops[0] = startStop

                for (i in 0 until n) {
                    shaderColors[i + 1] = wave.colors[i]
                    val t = (i + 0.5f) / n.toFloat()
                    shaderStops[i + 1] = (startStop + t * span * 0.9f).coerceIn(shaderStops[i], 0.99f)
                }

                shaderColors[n + 1] = AndroidColor.TRANSPARENT
                shaderStops[n + 1] = 1f

                val shader = RadialGradient(
                    wave.cx,
                    wave.cy,
                    outerRadius,
                    shaderColors,
                    shaderStops,
                    Shader.TileMode.CLAMP
                )

                glowPaint.shader = shader
                glowPaint.alpha = (alphaFactor * 105f).toInt().coerceIn(0, 255)

                borderPaint.shader = shader
                borderPaint.alpha = (alphaFactor * 255f).toInt().coerceIn(0, 255)

                for (rect in keyRects) {
                    tempRect.set(rect)
                    canvas.drawRoundRect(tempRect, cornerRadiusPx, cornerRadiusPx, glowPaint)
                    canvas.drawRoundRect(tempRect, cornerRadiusPx, cornerRadiusPx, borderPaint)
                }
            }

            // Highlight currently pressed key border crisply
            pressedKeyRect?.let { r ->
                pressedBorderPaint.color = pressedKeyColor
                pressedBorderPaint.alpha = 230
                canvas.drawRoundRect(r, cornerRadiusPx, cornerRadiusPx, pressedBorderPaint)
            }

            if (activeWaves.isNotEmpty()) {
                postInvalidateOnAnimation()
            }
        }
    }

    override fun onEvaluateFullscreenMode(): Boolean {
        return false
    }

    override fun onConfigureWindow(win: Window, isFullscreen: Boolean, isKeyboardVisible: Boolean) {
        super.onConfigureWindow(win, isFullscreen, isKeyboardVisible)
        if (!isFullscreen) {
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            win.setGravity(Gravity.BOTTOM)
        }
    }

    override fun onCreateInputView(): View {
        try {
            val density = resources.displayMetrics.density
            val heightPx = (312 * density).toInt()
            val hPad = (4 * density).toInt()
            val vPad = (5 * density).toInt()

            val root = FixedHeightFrameLayout(this, heightPx).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx)
                setBackgroundColor(AndroidColor.parseColor("#0B0B0F"))
            }
            rootLayout = root

            val content = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    heightPx,
                    Gravity.BOTTOM
                )
                setPadding(hPad, vPad, hPad, vPad)
            }
            contentLayout = content
            root.addView(content)

            buildToolbars()

            val container = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                gravity = Gravity.CENTER_HORIZONTAL
            }
            keysContainer = container
            content.addView(container)

            val overlay = RgbBorderOverlayView(this) { registeredKeyViews }.apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            rgbBorderOverlay = overlay
            root.addView(overlay)

            val popup = TextView(this).apply {
                textSize = 26f
                setTextColor(AndroidColor.WHITE)
                gravity = Gravity.CENTER
                visibility = View.GONE
                elevation = 24f * density
            }
            popupTextView = popup
            root.addView(
                popup,
                FrameLayout.LayoutParams(
                    (52 * density).toInt(),
                    (56 * density).toInt()
                )
            )

            refreshKeyboardLayout()
            return root
        } catch (e: Exception) {
            e.printStackTrace()
            return createFallbackView()
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        try {
            super.onStartInputView(info, restarting)
            rootLayout?.post {
                val r = rootLayout ?: return@post
                if (r.width > 0 && r.height > 0) {
                    rgbBorderOverlay?.addWave(r.width / 2f, r.height * 0.65f, themes[currentThemeIndex].waveColors)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun createFallbackView(): View {
        val density = resources.displayMetrics.density
        val heightPx = (312 * density).toInt()
        return FixedHeightFrameLayout(this, heightPx).apply {
            setBackgroundColor(AndroidColor.parseColor("#0B0B0F"))
            val title = TextView(this@RGBKeyboardService).apply {
                text = "RGB Keyboard"
                textSize = 14f
                setTextColor(AndroidColor.parseColor("#00FFFF"))
                gravity = Gravity.CENTER
            }
            addView(title, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }
    }

    private fun showKeyPopup(anchorView: View, text: String) {
        val root = rootLayout ?: return
        val popup = popupTextView ?: return
        if (text.length > 2 || text == "space" || text == "⌫" || text == "⏎" || text == "⇧" || text == "⬆" || text == "😀") {
            popup.visibility = View.GONE
            return
        }

        val density = resources.displayMetrics.density
        val popupW = (50 * density).toInt()
        val popupH = (56 * density).toInt()
        val theme = themes[currentThemeIndex]

        popup.text = text
        popup.background = GradientDrawable().apply {
            setColor(AndroidColor.parseColor("#242630"))
            cornerRadius = 10f * density
            setStroke((1.8f * density).toInt().coerceAtLeast(1), theme.accentColor)
        }

        val anchorLoc = intArrayOf(0, 0)
        val rootLoc = intArrayOf(0, 0)
        anchorView.getLocationInWindow(anchorLoc)
        root.getLocationInWindow(rootLoc)

        val relLeft = anchorLoc[0] - rootLoc[0]
        val relTop = anchorLoc[1] - rootLoc[1]

        val targetX = (relLeft + anchorView.width / 2f - popupW / 2f)
            .coerceIn(4f * density, (root.width - popupW - 4f * density).coerceAtLeast(4f * density))
        val targetY = (relTop - popupH - 4f * density).coerceAtLeast(2f * density)

        popup.layoutParams = FrameLayout.LayoutParams(popupW, popupH)
        popup.x = targetX
        popup.y = targetY
        popup.visibility = View.VISIBLE
    }

    private fun hideKeyPopup() {
        popupTextView?.visibility = View.GONE
    }

    private fun triggerRgbWaveFromView(view: View) {
        try {
            val overlay = rgbBorderOverlay ?: return
            val theme = themes[currentThemeIndex]
            val vLoc = intArrayOf(0, 0)
            val oLoc = intArrayOf(0, 0)
            view.getLocationInWindow(vLoc)
            overlay.getLocationInWindow(oLoc)
            val cx = (vLoc[0] - oLoc[0]) + view.width / 2f
            val cy = (vLoc[1] - oLoc[1]) + view.height / 2f
            overlay.addWave(cx, cy, theme.waveColors)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun buildToolbars() {
        val content = contentLayout ?: return
        val theme = themes[currentThemeIndex]
        val density = resources.displayMetrics.density

        // 1. Font & Theme Selector Bar (38dp)
        val fontBarHeight = (38 * density).toInt()
        val fontThemeBar = HorizontalScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, fontBarHeight).apply {
                bottomMargin = (3 * density).toInt()
            }
            isHorizontalScrollBarEnabled = false
        }
        val scrollContent = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((2 * density).toInt(), 0, (2 * density).toInt(), 0)
        }
        fontScroll = scrollContent

        for (style in FontStyle.values()) {
            val isSelected = style == currentFontStyle
            val chip = createToolbarChip(
                label = style.displayName,
                isSelected = isSelected,
                accentColor = theme.accentColor,
                textColor = theme.textColor,
                density = density
            ) {
                currentFontStyle = style
                updateFontButtonsSelection()
                triggerRgbWaveFromView(it)
            }
            scrollContent.addView(chip)
        }

        val sep = View(this).apply {
            layoutParams = LinearLayout.LayoutParams((1 * density).toInt(), (20 * density).toInt()).apply {
                marginStart = (4 * density).toInt()
                marginEnd = (6 * density).toInt()
            }
            setBackgroundColor(AndroidColor.parseColor("#2E303D"))
        }
        scrollContent.addView(sep)

        for (i in themes.indices) {
            val th = themes[i]
            val isSelected = i == currentThemeIndex
            val chip = createToolbarChip(
                label = th.name,
                isSelected = isSelected,
                accentColor = th.accentColor,
                textColor = th.textColor,
                density = density
            ) {
                currentThemeIndex = i
                rebuildToolbarsAndKeyboard()
                rgbBorderOverlay?.post {
                    val o = rgbBorderOverlay ?: return@post
                    o.addWave(o.width / 2f, o.height / 2f, th.waveColors)
                }
            }
            scrollContent.addView(chip)
        }

        fontThemeBar.addView(scrollContent)
        content.addView(fontThemeBar)

        // 2. Quick Emoji Strip (34dp - clean Desh Keyboard style)
        val emojiBarHeight = (34 * density).toInt()
        val emojiScroll = HorizontalScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, emojiBarHeight).apply {
                bottomMargin = (3 * density).toInt()
            }
            isHorizontalScrollBarEnabled = false
        }
        val emojiContent = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((2 * density).toInt(), 0, (2 * density).toInt(), 0)
        }
        val quickEmojis = listOf("😀", "😂", "❤️", "🙏", "😍", "🥰", "🤣", "👍", "😭", "😁", "🔥", "✨", "🙌", "😎", "🥳")
        for (em in quickEmojis) {
            val eb = TextView(this).apply {
                text = em
                textSize = 19f
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    triggerRgbWaveFromView(it)
                    commitChar(em)
                }
            }
            val lp = LinearLayout.LayoutParams((38 * density).toInt(), (32 * density).toInt()).apply {
                marginEnd = (2 * density).toInt()
            }
            emojiContent.addView(eb, lp)
        }
        emojiScroll.addView(emojiContent)
        content.addView(emojiScroll)
    }

    private fun createToolbarChip(
        label: String,
        isSelected: Boolean,
        accentColor: Int,
        textColor: Int,
        density: Float,
        onClick: (View) -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            textSize = 11.5f
            gravity = Gravity.CENTER
            setPadding((10 * density).toInt(), 0, (10 * density).toInt(), 0)
            background = GradientDrawable().apply {
                setColor(if (isSelected) accentColor else AndroidColor.parseColor("#1A1B22"))
                cornerRadius = 6f * density
                setStroke(
                    (1f * density).toInt().coerceAtLeast(1),
                    if (isSelected) accentColor else AndroidColor.parseColor("#2B2D3A")
                )
            }
            setTextColor(if (isSelected) AndroidColor.BLACK else textColor)
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick(it) }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                (30 * density).toInt()
            ).apply {
                marginEnd = (4 * density).toInt()
            }
        }
    }

    private fun updateFontButtonsSelection() {
        val fScroll = fontScroll ?: return
        val theme = themes[currentThemeIndex]
        val density = resources.displayMetrics.density
        val styles = FontStyle.values()
        for (i in styles.indices) {
            val child = fScroll.getChildAt(i) as? TextView ?: continue
            val isSelected = styles[i] == currentFontStyle
            child.background = GradientDrawable().apply {
                setColor(if (isSelected) theme.accentColor else AndroidColor.parseColor("#1A1B22"))
                cornerRadius = 6f * density
                setStroke(
                    (1f * density).toInt().coerceAtLeast(1),
                    if (isSelected) theme.accentColor else AndroidColor.parseColor("#2B2D3A")
                )
            }
            child.setTextColor(if (isSelected) AndroidColor.BLACK else theme.textColor)
        }
    }

    private fun rebuildToolbarsAndKeyboard() {
        val content = contentLayout ?: return
        content.removeAllViews()
        buildToolbars()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            gravity = Gravity.CENTER_HORIZONTAL
        }
        keysContainer = container
        content.addView(container)
        refreshKeyboardLayout()
    }

    private fun refreshKeyboardLayout() {
        val container = keysContainer ?: return
        container.removeAllViews()
        registeredKeyViews.clear()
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

        val density = resources.displayMetrics.density
        val rowHeight = (52 * density).toInt()
        val vGap = (2 * density).toInt() // 2dp top + 2dp bottom = 4dp vertical gap
        val hGap = (2 * density).toInt() // 2dp left + 2dp right = 4dp horizontal gap

        // Row 1 (q-p with subtle 1-0 hints)
        container.addView(createKeyRow(row1, theme, !isSymbolsMode, rowHeight, vGap, hGap))

        // Row 2 (a-l with slight side padding on letter mode like Gboard/Desh)
        val row2View = createKeyRow(row2, theme, false, rowHeight, vGap, hGap)
        if (!isSymbolsMode) {
            val sidePad = (16 * density).toInt()
            row2View.setPadding(sidePad, 0, sidePad, 0)
        }
        container.addView(row2View)

        // Row 3 (Shift + z-m + Backspace)
        val row3Layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, rowHeight).apply {
                setMargins(0, vGap, 0, vGap)
            }
            gravity = Gravity.CENTER
        }

        val shiftBtn = createSpecialKey(if (isUppercase) "⇧" else "⬆", 1.35f, theme, hGap, rowHeight) {
            isUppercase = !isUppercase
            refreshKeyboardLayout()
        }
        row3Layout.addView(shiftBtn)

        for (k in row3Letters) {
            row3Layout.addView(createLetterKey(k, 1.0f, theme, hGap, rowHeight, null))
        }

        val deleteBtn = createBackspaceKey(1.35f, theme, hGap, rowHeight)
        row3Layout.addView(deleteBtn)
        container.addView(row3Layout)

        // Row 4 (?123, Emoji, Space, Period, Enter)
        val row4Layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, rowHeight).apply {
                setMargins(0, vGap, 0, vGap)
            }
            gravity = Gravity.CENTER
        }

        row4Layout.addView(createSpecialKey(if (isSymbolsMode) "ABC" else "?123", 1.3f, theme, hGap, rowHeight) {
            isSymbolsMode = !isSymbolsMode
            refreshKeyboardLayout()
        })

        row4Layout.addView(createSpecialKey("😀", 1.0f, theme, hGap, rowHeight) {
            isEmojiMode = true
            refreshKeyboardLayout()
        })

        row4Layout.addView(createSpecialKey("RGB Keyboard", 4.2f, theme, hGap, rowHeight, labelSizeSp = 12f, isSpace = true) {
            commitChar(" ")
        })

        row4Layout.addView(createSpecialKey(".", 1.0f, theme, hGap, rowHeight, labelSizeSp = 18f) {
            commitChar(".")
        })

        row4Layout.addView(createSpecialKey("⏎", 1.5f, theme, hGap, rowHeight, isAccent = true) {
            handleEnter()
        })

        container.addView(row4Layout)
    }

    private fun createKeyRow(
        keys: List<String>,
        theme: KeyboardThemeInfo,
        hasNumberHints: Boolean,
        rowHeight: Int,
        vGap: Int,
        hGap: Int
    ): LinearLayout {
        val numberHints = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, rowHeight).apply {
                setMargins(0, vGap, 0, vGap)
            }
            gravity = Gravity.CENTER

            for (i in keys.indices) {
                val hint = if (hasNumberHints && i < numberHints.size) numberHints[i] else null
                addView(createLetterKey(keys[i], 1.0f, theme, hGap, rowHeight, hint))
            }
        }
    }

    private fun createLetterKey(
        k: String,
        weight: Float,
        theme: KeyboardThemeInfo,
        hGap: Int,
        rowHeight: Int,
        numberHint: String?
    ): View {
        val keyLayout = FrameLayout(this).apply {
            background = createIdleKeyBackground(theme.keyColor, 8f)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(0, rowHeight, weight).apply {
                setMargins(hGap, 0, hGap, 0)
            }
        }
        registeredKeyViews.add(keyLayout)

        val textTv = TextView(this).apply {
            text = k
            textSize = 18f
            setTextColor(theme.textColor)
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        keyLayout.addView(textTv)

        if (numberHint != null) {
            val density = resources.displayMetrics.density
            val hintTv = TextView(this).apply {
                text = numberHint
                textSize = 9f
                setTextColor(AndroidColor.parseColor("#8A8D9A"))
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                ).apply {
                    marginEnd = (4 * density).toInt()
                    topMargin = (1 * density).toInt()
                }
            }
            keyLayout.addView(hintTv)
        }

        keyLayout.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    showKeyPopup(v, k)
                    rgbBorderOverlay?.setPressedKey(v, theme.accentColor)
                    triggerRgbWaveFromView(v)
                    v.animate().scaleX(1.04f).scaleY(1.04f).setDuration(40).start()
                }
                MotionEvent.ACTION_UP -> {
                    hideKeyPopup()
                    rgbBorderOverlay?.setPressedKey(null, theme.accentColor)
                    v.animate().scaleX(1f).scaleY(1f).setDuration(60).start()
                    commitChar(k)
                }
                MotionEvent.ACTION_CANCEL -> {
                    hideKeyPopup()
                    rgbBorderOverlay?.setPressedKey(null, theme.accentColor)
                    v.animate().scaleX(1f).scaleY(1f).setDuration(60).start()
                }
            }
            true
        }

        return keyLayout
    }

    private fun createSpecialKey(
        label: String,
        weight: Float,
        theme: KeyboardThemeInfo,
        hGap: Int,
        rowHeight: Int,
        labelSizeSp: Float = 14f,
        isAccent: Boolean = false,
        isSpace: Boolean = false,
        onClick: () -> Unit
    ): View {
        val bgColor = when {
            isAccent -> theme.accentColor
            isSpace -> theme.keyColor
            else -> theme.specialKeyColor
        }
        val keyLayout = FrameLayout(this).apply {
            background = createIdleKeyBackground(bgColor, 8f)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(0, rowHeight, weight).apply {
                setMargins(hGap, 0, hGap, 0)
            }
        }
        registeredKeyViews.add(keyLayout)

        val textTv = TextView(this).apply {
            text = label
            textSize = labelSizeSp
            setTextColor(
                when {
                    isAccent -> AndroidColor.BLACK
                    isSpace -> AndroidColor.parseColor("#9A9DAA")
                    else -> theme.textColor
                }
            )
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        keyLayout.addView(textTv)

        keyLayout.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    rgbBorderOverlay?.setPressedKey(v, theme.accentColor)
                    triggerRgbWaveFromView(v)
                    v.animate().scaleX(1.03f).scaleY(1.03f).setDuration(40).start()
                }
                MotionEvent.ACTION_UP -> {
                    rgbBorderOverlay?.setPressedKey(null, theme.accentColor)
                    v.animate().scaleX(1f).scaleY(1f).setDuration(60).start()
                    onClick()
                }
                MotionEvent.ACTION_CANCEL -> {
                    rgbBorderOverlay?.setPressedKey(null, theme.accentColor)
                    v.animate().scaleX(1f).scaleY(1f).setDuration(60).start()
                }
            }
            true
        }

        return keyLayout
    }

    private fun createBackspaceKey(
        weight: Float,
        theme: KeyboardThemeInfo,
        hGap: Int,
        rowHeight: Int
    ): View {
        val keyLayout = FrameLayout(this).apply {
            background = createIdleKeyBackground(theme.specialKeyColor, 8f)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(0, rowHeight, weight).apply {
                setMargins(hGap, 0, hGap, 0)
            }
        }
        registeredKeyViews.add(keyLayout)

        val textTv = TextView(this).apply {
            text = "⌫"
            textSize = 15f
            setTextColor(theme.textColor)
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        keyLayout.addView(textTv)

        keyLayout.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    rgbBorderOverlay?.setPressedKey(v, theme.accentColor)
                    triggerRgbWaveFromView(v)
                    handleBackspace()
                    backspaceRunnable?.let { mainHandler.removeCallbacks(it) }
                    val repeat = object : Runnable {
                        override fun run() {
                            handleBackspace()
                            triggerRgbWaveFromView(v)
                            mainHandler.postDelayed(this, 75)
                        }
                    }
                    backspaceRunnable = repeat
                    mainHandler.postDelayed(repeat, 380)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    rgbBorderOverlay?.setPressedKey(null, theme.accentColor)
                    backspaceRunnable?.let { mainHandler.removeCallbacks(it) }
                    backspaceRunnable = null
                }
            }
            true
        }
        return keyLayout
    }

    private fun buildEmojiGrid(theme: KeyboardThemeInfo) {
        val container = keysContainer ?: return
        val density = resources.displayMetrics.density
        val emojis = listOf(
            "😀", "😂", "😍", "🥳", "😎", "🔥", "❤️", "👍", "🙏", "✨",
            "🚀", "💪", "🎉", "💯", "⭐", "👏", "🙌", "💥", "👑", "🌹",
            "😊", "😉", "😘", "🤩", "😜", "😱", "🤔", "😴", "😇", "🍕",
            "☕", "🍺", "🎧", "🎮", "⚽", "🏀", "🚗", "💡", "💎", "💻"
        )

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (176 * density).toInt())
        }
        val gridLayout = GridLayout(this).apply {
            columnCount = 8
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setPadding(4, 2, 4, 2)
        }

        for (emoji in emojis) {
            val btn = TextView(this).apply {
                text = emoji
                textSize = 19f
                gravity = Gravity.CENTER
                background = createIdleKeyBackground(theme.keyColor, 8f)
                setOnClickListener {
                    triggerRgbWaveFromView(it)
                    commitChar(emoji)
                }
            }
            registeredKeyViews.add(btn)
            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = (42 * density).toInt()
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins((2 * density).toInt(), (2 * density).toInt(), (2 * density).toInt(), (2 * density).toInt())
            }
            gridLayout.addView(btn, params)
        }
        scroll.addView(gridLayout)
        container.addView(scroll)

        val backRowHeight = (44 * density).toInt()
        val backLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, backRowHeight).apply {
                topMargin = (4 * density).toInt()
            }
            gravity = Gravity.CENTER
        }
        backLayout.addView(createSpecialKey("ABC Keyboard", 1.0f, theme, (2 * density).toInt(), backRowHeight, isAccent = true) {
            isEmojiMode = false
            refreshKeyboardLayout()
        })
        container.addView(backLayout)
    }

    private fun createIdleKeyBackground(color: Int, radiusDp: Float): GradientDrawable {
        val density = resources.displayMetrics.density
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = radiusDp * density
            setStroke((1 * density).toInt().coerceAtLeast(1), AndroidColor.parseColor("#282A36"))
        }
    }

    private fun commitChar(char: String) {
        try {
            val inputConnection = currentInputConnection ?: return
            val textToCommit = if (!isSymbolsMode && char.length == 1 && char[0] in 'a'..'z') {
                val c = if (isUppercase) char[0].uppercaseChar() else char[0]
                UnicodeFontUtil.convert(c.toString(), currentFontStyle)
            } else {
                UnicodeFontUtil.convert(char, currentFontStyle)
            }
            inputConnection.commitText(textToCommit, 1)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun handleBackspace() {
        try {
            val inputConnection = currentInputConnection ?: return
            val selectedText = inputConnection.getSelectedText(0)
            if (!selectedText.isNullOrEmpty()) {
                inputConnection.commitText("", 1)
            } else {
                inputConnection.deleteSurroundingText(1, 0)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun handleEnter() {
        try {
            val inputConnection = currentInputConnection ?: return
            val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
            when (action) {
                EditorInfo.IME_ACTION_SEARCH -> inputConnection.performEditorAction(EditorInfo.IME_ACTION_SEARCH)
                EditorInfo.IME_ACTION_SEND -> inputConnection.performEditorAction(EditorInfo.IME_ACTION_SEND)
                EditorInfo.IME_ACTION_NEXT -> inputConnection.performEditorAction(EditorInfo.IME_ACTION_NEXT)
                EditorInfo.IME_ACTION_DONE -> inputConnection.performEditorAction(EditorInfo.IME_ACTION_DONE)
                else -> commitChar("\n")
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
