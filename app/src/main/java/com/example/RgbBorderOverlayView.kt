package com.example

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.CornerPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import kotlin.math.hypot
import kotlin.math.pow

class FixedHeightFrameLayout(
    context: Context,
    var targetHeightPx: Int
) : FrameLayout(context) {

    var glideInterceptHandler: ((MotionEvent) -> Boolean)? = null
    var glideTouchHandler: ((MotionEvent) -> Boolean)? = null
    var windowFocusChangedHandler: ((Boolean) -> Unit)? = null

    init {
        clipChildren = true
        clipToPadding = true
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val fixedHeightSpec = MeasureSpec.makeMeasureSpec(targetHeightPx, MeasureSpec.EXACTLY)
        super.onMeasure(widthMeasureSpec, fixedHeightSpec)
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        windowFocusChangedHandler?.invoke(hasWindowFocus)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (glideInterceptHandler?.invoke(ev) == true) {
            return true
        }
        return super.onInterceptTouchEvent(ev)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (glideTouchHandler?.invoke(event) == true) {
            return true
        }
        return super.onTouchEvent(event)
    }
}

/**
 * Draws deep saturated RGB waves (NO white additive blowout) strictly along the
 * rounded borders and corners of keyboard letter/number/control keys ONLY (never emojis or mic).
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

    private data class TrailPoint(
        val x: Float,
        val y: Float,
        val timeMs: Long
    )

    private val activeWaves = mutableListOf<Wave>()
    private val trailPoints = mutableListOf<TrailPoint>()
    private var trailAccentColor: Int = AndroidColor.parseColor("#FF0018")

    private val density = context.resources.displayMetrics.density
    private val cornerRadiusPx = 6.5f * density
    private val bandWidthPx = 225f * density
    private val waveDurationMs = 2850f
    private val trailLifetimeMs = 520L

    private var borderGlowMode: BorderGlowMode = BorderGlowMode.RAINBOW
    private var reflectWaveEnabled: Boolean = true
    private var ambientColors: IntArray = KeyboardThemes.deepRainbowInt
    private var ambientShader: LinearGradient? = null
    private var ambientShaderWidth: Float = 0f
    private var ambientShaderHeight: Float = 0f

    // Crisp, thin, zero-white paints using SRC_OVER so key box borders & corners glow cleanly without muddy spillover
    private val ambientGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.75f * density
    }
    private val ambientBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.0f * density
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.95f * density
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.55f * density
    }
    private val pressedBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
    }

    private val trailOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 6.0f * density
        pathEffect = CornerPathEffect(12f * density)
    }
    private val trailCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 2.4f * density
        pathEffect = CornerPathEffect(12f * density)
    }
    private val trailPath = Path()

    private var pressedKeyRect: RectF? = null
    private var pressedKeyColor: Int = AndroidColor.parseColor("#FF0018")
    private val tempRect = RectF()
    private val cachedKeyRects = ArrayList<RectF>(48)
    private var keyRectsDirty = true
    private var reusableShaderColors = IntArray(9)
    private var reusableShaderStops = FloatArray(9)

    init {
        isClickable = false
        isFocusable = false
    }

    fun invalidateKeyRects() {
        keyRectsDirty = true
        invalidate()
    }

    fun updateLightingConfig(glowMode: BorderGlowMode, reflectEnabled: Boolean) {
        borderGlowMode = glowMode
        reflectWaveEnabled = reflectEnabled
        val colors = KeyboardThemes.borderColorsForMode(glowMode)
        if (colors.isNotEmpty()) {
            ambientColors = if (colors.first() == colors.last()) {
                colors.copyOf()
            } else {
                IntArray(colors.size + 1) { idx ->
                    if (idx < colors.size) colors[idx] else colors[0]
                }
            }
            ambientShader = null
        }
        if (!reflectEnabled) {
            activeWaves.clear()
        }
        keyRectsDirty = true
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        keyRectsDirty = true
        ambientShader = null
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) {
            keyRectsDirty = true
            postInvalidateOnAnimation()
        }
    }

    fun setPressedKey(view: View?, accentColor: Int) {
        if (view == null) {
            pressedKeyRect = null
        } else {
            val rect = pressedKeyRect ?: RectF().also { pressedKeyRect = it }
            if (computeRectRelativeToOverlay(view, rect)) {
                pressedKeyColor = accentColor
            } else {
                pressedKeyRect = null
            }
        }
        invalidate()
    }

    fun addWave(cx: Float, cy: Float, colors: IntArray) {
        if (!reflectWaveEnabled) return
        activeWaves.add(Wave(cx, cy, SystemClock.uptimeMillis(), colors))
        if (activeWaves.size > 7) {
            activeWaves.removeAt(0)
        }
        postInvalidateOnAnimation()
    }

    fun addGlidePoint(x: Float, y: Float, accentColor: Int) {
        trailAccentColor = accentColor
        trailPoints.add(TrailPoint(x, y, SystemClock.uptimeMillis()))
        if (trailPoints.size > 48) {
            trailPoints.removeAt(0)
        }
        postInvalidateOnAnimation()
    }

    fun clearGlideTrail() {
        trailPoints.clear()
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

    private fun ensureKeyRects(): List<RectF> {
        val keyViews = keyViewsProvider()
        if (keyRectsDirty || cachedKeyRects.size != keyViews.size) {
            cachedKeyRects.clear()
            for (v in keyViews) {
                if (v.visibility != VISIBLE) continue
                val r = RectF()
                if (computeRectRelativeToOverlay(v, r)) {
                    cachedKeyRects.add(r)
                }
            }
            if (cachedKeyRects.isNotEmpty() || keyViews.isEmpty()) {
                keyRectsDirty = false
            }
        }
        return cachedKeyRects
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val now = SystemClock.uptimeMillis()
        val keyRects = ensureKeyRects()

        if (keyRects.isNotEmpty()) {
            val w = width.toFloat().coerceAtLeast(1f)
            val h = height.toFloat().coerceAtLeast(1f)

            // 1. Always-On Keycap Box/Corner Border (Crisp outline ONLY — no wave spillover)
            if (borderGlowMode != BorderGlowMode.OFF) {
                if (borderGlowMode == BorderGlowMode.RAINBOW) {
                    if (ambientShader == null || ambientShaderWidth != w || ambientShaderHeight != h) {
                        ambientShader = LinearGradient(
                            0f, 0f,
                            w, h,
                            ambientColors,
                            null,
                            Shader.TileMode.CLAMP
                        )
                        ambientShaderWidth = w
                        ambientShaderHeight = h
                    }
                    ambientGlowPaint.shader = ambientShader
                    ambientGlowPaint.alpha = 65
                    ambientBorderPaint.shader = ambientShader
                    ambientBorderPaint.alpha = 242
                } else {
                    val c = ambientColors.firstOrNull() ?: AndroidColor.RED
                    ambientGlowPaint.shader = null
                    ambientGlowPaint.color = c
                    ambientGlowPaint.alpha = 68
                    ambientBorderPaint.shader = null
                    ambientBorderPaint.color = c
                    ambientBorderPaint.alpha = 245
                }
                for (i in 0 until keyRects.size) {
                    tempRect.set(keyRects[i])
                    canvas.drawRoundRect(tempRect, cornerRadiusPx, cornerRadiusPx, ambientGlowPaint)
                    canvas.drawRoundRect(tempRect, cornerRadiusPx, cornerRadiusPx, ambientBorderPaint)
                }
            }

            // 2. Deep Saturated Tap Reflection Waves (NO white blowout)
            if (reflectWaveEnabled && activeWaves.isNotEmpty()) {
                val maxDist = hypot(w, h) * 1.15f
                val iterator = activeWaves.iterator()
                while (iterator.hasNext()) {
                    val wave = iterator.next()
                    val elapsed = (now - wave.startTimeMs).toFloat()
                    if (elapsed >= waveDurationMs) {
                        iterator.remove()
                        continue
                    }

                    val progress = (elapsed / waveDurationMs).coerceIn(0f, 1f)
                    val eased = 1f - (1f - progress).pow(1.35f)
                    val frontRadius = eased * maxDist
                    val outerRadius = (frontRadius + bandWidthPx * 0.5f).coerceAtLeast(2f)
                    val innerRadius = (frontRadius - bandWidthPx * 0.65f).coerceAtLeast(0f)

                    val alphaFactor = when {
                        progress < 0.25f -> 1f
                        else -> (1f - ((progress - 0.25f) / 0.75f)).coerceIn(0f, 1f)
                    }

                    val n = wave.colors.size
                    val needed = n + 2
                    if (reusableShaderColors.size != needed) {
                        reusableShaderColors = IntArray(needed)
                        reusableShaderStops = FloatArray(needed)
                    }

                    val startStop = (innerRadius / outerRadius).coerceIn(0f, 0.90f)
                    val span = (1f - startStop).coerceAtLeast(0.10f)

                    reusableShaderColors[0] = AndroidColor.TRANSPARENT
                    reusableShaderStops[0] = startStop

                    for (i in 0 until n) {
                        reusableShaderColors[i + 1] = wave.colors[i]
                        val t = (i + 0.5f) / n.toFloat()
                        reusableShaderStops[i + 1] = (startStop + t * span * 0.92f).coerceIn(startStop, 0.99f)
                    }

                    reusableShaderColors[n + 1] = AndroidColor.TRANSPARENT
                    reusableShaderStops[n + 1] = 1f

                    val shader = RadialGradient(
                        wave.cx,
                        wave.cy,
                        outerRadius,
                        reusableShaderColors,
                        reusableShaderStops,
                        Shader.TileMode.CLAMP
                    )

                    glowPaint.shader = shader
                    glowPaint.alpha = (alphaFactor * 75f).toInt().coerceIn(0, 255)

                    borderPaint.shader = shader
                    borderPaint.alpha = (alphaFactor * 235f).toInt().coerceIn(0, 255)

                    for (i in 0 until keyRects.size) {
                        tempRect.set(keyRects[i])
                        canvas.drawRoundRect(tempRect, cornerRadiusPx, cornerRadiusPx, glowPaint)
                        canvas.drawRoundRect(tempRect, cornerRadiusPx, cornerRadiusPx, borderPaint)
                    }
                }
            }
        }

        pressedKeyRect?.let { r ->
            pressedBorderPaint.color = pressedKeyColor
            pressedBorderPaint.alpha = 220
            canvas.drawRoundRect(r, cornerRadiusPx, cornerRadiusPx, pressedBorderPaint)
        }

        // 3. Glide Typing Neon Swipe Trail (Pure Accent Color, NO white)
        trailPoints.removeAll { now - it.timeMs > trailLifetimeMs }
        if (trailPoints.size >= 2) {
            trailPath.reset()
            trailPath.moveTo(trailPoints[0].x, trailPoints[0].y)
            for (i in 1 until trailPoints.size) {
                trailPath.lineTo(trailPoints[i].x, trailPoints[i].y)
            }
            trailOuterPaint.color = trailAccentColor
            trailOuterPaint.alpha = 110
            canvas.drawPath(trailPath, trailOuterPaint)

            trailCorePaint.color = trailAccentColor
            trailCorePaint.alpha = 235
            canvas.drawPath(trailPath, trailCorePaint)
        }

        val needsContinuousRedraw = isShown && (
            activeWaves.isNotEmpty() ||
                trailPoints.isNotEmpty()
            )
        if (needsContinuousRedraw) {
            postInvalidateOnAnimation()
        }
    }
}
