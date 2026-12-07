package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.core.content.ContextCompat
import com.example.ui.theme.MyApplicationTheme
import kotlin.math.hypot
import kotlin.math.pow

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme(darkTheme = true) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF0B0B0F)
                ) {
                    RgbPhoneDialerScreen()
                }
            }
        }
    }
}

private data class DialerKeySpec(
    val digit: String,
    val letters: String
)

private data class ActiveDialerWave(
    val id: Long,
    val center: Offset,
    val startTimeNanos: Long,
    val colors: List<Color>,
    val accentColor: Color
)

@Composable
fun RgbPhoneDialerScreen() {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current

    var currentThemeIndex by remember { mutableStateOf(KeyboardPrefs.getThemeIndex(context)) }
    var reflectWaveEnabled by remember { mutableStateOf(KeyboardPrefs.isReflectWaveEnabled(context)) }
    var borderGlowMode by remember { mutableStateOf(KeyboardPrefs.getBorderGlowMode(context)) }
    var keySoundEnabled by remember { mutableStateOf(KeyboardPrefs.isKeySoundEnabled(context)) }
    var keyVibrationEnabled by remember { mutableStateOf(KeyboardPrefs.isKeyVibrationEnabled(context)) }

    val activeTheme = KeyboardThemes.all.getOrElse(currentThemeIndex) { KeyboardThemes.all[0] }

    var dialNumber by remember { mutableStateOf("") }
    var callStatusMessage by remember { mutableStateOf<String?>(null) }

    val keyRects = remember { mutableStateMapOf<String, Rect>() }
    var padRootCoords by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    val waves = remember { mutableStateListOf<ActiveDialerWave>() }
    var frameTimeNanos by remember { mutableStateOf(0L) }
    var nextWaveId by remember { mutableStateOf(0L) }
    var tapColorCounter by remember { mutableStateOf(0) }
    var lastTapTimeMs by remember { mutableStateOf(0L) }
    var pressedKeyRect by remember { mutableStateOf<Rect?>(null) }
    var pressedAccentColor by remember { mutableStateOf(activeTheme.accentColor) }

    val waveDurationNanos = 2_850_000_000L
    val ambientCycleNanos = 12_000_000_000L
    val bandWidthPx = with(density) { 225.dp.toPx() }
    val cornerRadiusPx = with(density) { 12.dp.toPx() }
    val borderStrokePx = with(density) { 0.90.dp.toPx() }
    val ambientBorderStrokePx = with(density) { 0.85.dp.toPx() }
    val glowStrokePx = with(density) { 1.65.dp.toPx() }

    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { now ->
                frameTimeNanos = now
                if (waves.isNotEmpty()) {
                    waves.removeAll { now - it.startTimeNanos >= waveDurationNanos }
                }
            }
        }
    }

    LaunchedEffect(callStatusMessage) {
        if (callStatusMessage != null) {
            kotlinx.coroutines.delay(2500)
            callStatusMessage = null
        }
    }

    fun spawnDialerWave(center: Offset) {
        val nowMs = SystemClock.uptimeMillis()
        val isRapidMultiTap = (nowMs - lastTapTimeMs) < 380L
        lastTapTimeMs = nowMs

        val idx = tapColorCounter++
        val colors = KeyboardThemes.nextTapWaveColorsInt(currentThemeIndex, idx, isRapidMultiTap).map { Color(it) }
        val accent = Color(KeyboardThemes.nextTapAccentInt(currentThemeIndex, idx))
        pressedAccentColor = accent
        if (reflectWaveEnabled) {
            val now = System.nanoTime()
            frameTimeNanos = now
            waves.add(ActiveDialerWave(nextWaveId++, center, now, colors, accent))
            if (waves.size > 16) {
                waves.removeAt(0)
            }
        }
    }

    fun placeRealCall(number: String) {
        val trimmed = number.trim()
        if (trimmed.isEmpty()) {
            callStatusMessage = "Enter a phone number first"
            return
        }
        try {
            val callIntent = Intent(Intent.ACTION_CALL).apply {
                data = Uri.fromParts("tel", trimmed, null)
            }
            context.startActivity(callIntent)
        } catch (se: SecurityException) {
            callStatusMessage = "Call permission required"
        } catch (e: Exception) {
            callStatusMessage = "Cannot place call on this device"
        }
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            placeRealCall(dialNumber)
        } else {
            callStatusMessage = "CALL_PHONE permission denied"
        }
    }

    val dialRows = remember {
        listOf(
            listOf(DialerKeySpec("1", ""), DialerKeySpec("2", "ABC"), DialerKeySpec("3", "DEF")),
            listOf(DialerKeySpec("4", "GHI"), DialerKeySpec("5", "JKL"), DialerKeySpec("6", "MNO")),
            listOf(DialerKeySpec("7", "PQRS"), DialerKeySpec("8", "TUV"), DialerKeySpec("9", "WXYZ")),
            listOf(DialerKeySpec("*", ""), DialerKeySpec("0", "+"), DialerKeySpec("#", ""))
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .background(Color(0xFF0B0B0F))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top RGB Theme & Setting Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(activeTheme.accentColor)
                )
                Text(
                    text = "RGB Phone Dialer",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            // Quick wave toggle
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (reflectWaveEnabled) Color(0xFF152A1E) else Color(0xFF1A1B22))
                    .border(0.7.dp, if (reflectWaveEnabled) Color(0xFF00FF66) else Color(0xFF282A36), RoundedCornerShape(8.dp))
                    .clickable {
                        KeyFeedbackHelper.trigger(context, view, keySoundEnabled, keyVibrationEnabled)
                        reflectWaveEnabled = !reflectWaveEnabled
                        KeyboardPrefs.setReflectWaveEnabled(context, reflectWaveEnabled)
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (reflectWaveEnabled) "RGB Wave: ON" else "RGB Wave: OFF",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (reflectWaveEnabled) Color(0xFF00FF66) else Color(0xFF8A8E9E)
                )
            }
        }

        // RGB Theme Selector horizontal strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (i in KeyboardThemes.all.indices) {
                val th = KeyboardThemes.all[i]
                val selected = i == currentThemeIndex
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) th.accentColor else Color(0xFF15161D))
                        .border(
                            0.8.dp,
                            if (selected) th.accentColor else Color(0xFF242633),
                            RoundedCornerShape(8.dp)
                        )
                        .clickable {
                            KeyFeedbackHelper.trigger(context, view, keySoundEnabled, keyVibrationEnabled)
                            currentThemeIndex = i
                            KeyboardPrefs.setThemeIndex(context, i)
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = th.name,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected && th.accentColor == Color(0xFFFFD000)) Color.Black else Color.White,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(0.08f))

        // Digital Number Display + Backspace Button (Compact & Styled)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF12131A))
                .border(1.dp, activeTheme.accentColor.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (dialNumber.isEmpty()) {
                        Text(
                            text = "Enter phone number",
                            fontSize = 20.sp,
                            color = Color(0xFF6E7280),
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1
                        )
                    } else {
                        val numberFontSize = when {
                            dialNumber.length > 14 -> 21.sp
                            dialNumber.length > 10 -> 25.sp
                            else -> 32.sp
                        }
                        Text(
                            text = dialNumber,
                            fontSize = numberFontSize,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("dialer_number_display")
                        )
                    }
                }

                IconButton(
                    onClick = {
                        KeyFeedbackHelper.trigger(context, view, keySoundEnabled, keyVibrationEnabled)
                        if (dialNumber.isNotEmpty()) {
                            dialNumber = dialNumber.dropLast(1)
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dialer_backspace_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                        contentDescription = "Backspace",
                        tint = if (dialNumber.isNotEmpty()) activeTheme.accentColor else Color(0xFF5A5E6E),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        if (callStatusMessage != null) {
            Text(
                text = callStatusMessage ?: "",
                fontSize = 12.sp,
                color = activeTheme.accentColor,
                modifier = Modifier.padding(top = 8.dp)
            )
        } else {
            Spacer(modifier = Modifier.height(12.dp))
        }

        Spacer(modifier = Modifier.weight(0.1f))

        // Real Phone Dialer Sized Pad Grid (Compact, Fixed Row Height like real phone apps)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .wrapContentHeight()
                .onGloballyPositioned { padRootCoords = it }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                for (row in dialRows) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(66.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        for (spec in row) {
                            DialerRgbKeyCap(
                                spec = spec,
                                rootCoordsProvider = { padRootCoords },
                                onBoundsChanged = { id, rect -> keyRects[id] = rect },
                                onTapDown = { rect ->
                                    KeyFeedbackHelper.trigger(context, view, keySoundEnabled, keyVibrationEnabled)
                                    pressedKeyRect = rect
                                    spawnDialerWave(rect.center)
                                },
                                onTapRelease = { committed ->
                                    pressedKeyRect = null
                                    if (committed && dialNumber.length < 22) {
                                        dialNumber += spec.digit
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }
            }

            // Live RGB Border & Ripple Wave Canvas Overlay matching RGBKeyboard
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .zIndex(5f)
            ) {
                val now = frameTimeNanos
                val maxDist = hypot(size.width, size.height) * 1.15f
                val activeRects = keyRects.values.toList()

                if (activeRects.isNotEmpty() && size.width > 0f) {
                    val effectiveColors = when {
                        borderGlowMode == BorderGlowMode.RAINBOW -> activeTheme.waveColors
                        borderGlowMode != BorderGlowMode.OFF ->
                            KeyboardThemes.borderColorsForMode(borderGlowMode).map { Color(it) }
                        else -> activeTheme.waveColors
                    }

                    if (borderGlowMode != BorderGlowMode.OFF || activeTheme.isSequentialCycle) {
                        if ((borderGlowMode == BorderGlowMode.RAINBOW || activeTheme.isSequentialCycle) &&
                            borderGlowMode != BorderGlowMode.DEEP_RED &&
                            borderGlowMode != BorderGlowMode.DEEP_BLUE &&
                            borderGlowMode != BorderGlowMode.DEEP_GREEN &&
                            borderGlowMode != BorderGlowMode.DEEP_YELLOW &&
                            effectiveColors.size > 1
                        ) {
                            val spanW = size.width * 1.35f
                            val phase = (now % ambientCycleNanos).toFloat() / ambientCycleNanos.toFloat()
                            val shiftX = phase * spanW
                            val loopColors = effectiveColors + effectiveColors.first()
                            val ambientBrush = Brush.linearGradient(
                                colors = loopColors,
                                start = Offset(shiftX, 0f),
                                end = Offset(shiftX + spanW, size.height * 0.35f),
                                tileMode = TileMode.Repeated
                            )
                            for (r in activeRects) {
                                drawRoundRect(
                                    brush = ambientBrush,
                                    topLeft = r.topLeft,
                                    size = Size(r.width, r.height),
                                    cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                                    alpha = if (borderGlowMode == BorderGlowMode.OFF) 0.35f else 0.78f,
                                    style = Stroke(width = ambientBorderStrokePx)
                                )
                            }
                        } else if (effectiveColors.isNotEmpty()) {
                            val solidColor = effectiveColors.first()
                            for (r in activeRects) {
                                drawRoundRect(
                                    color = solidColor,
                                    topLeft = r.topLeft,
                                    size = Size(r.width, r.height),
                                    cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                                    alpha = 0.80f,
                                    style = Stroke(width = ambientBorderStrokePx)
                                )
                            }
                        }
                    }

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

                            for (r in activeRects) {
                                drawRoundRect(
                                    brush = borderBrush,
                                    topLeft = r.topLeft,
                                    size = Size(r.width, r.height),
                                    cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                                    alpha = alphaFactor * 0.30f,
                                    style = Stroke(width = glowStrokePx),
                                    blendMode = BlendMode.SrcOver
                                )
                                drawRoundRect(
                                    brush = borderBrush,
                                    topLeft = r.topLeft,
                                    size = Size(r.width, r.height),
                                    cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                                    alpha = alphaFactor * 0.95f,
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
                            alpha = 0.90f,
                            style = Stroke(width = borderStrokePx * 1.4f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(0.15f))

        // Glowing Green Call Button
        val greenGlowBrush = Brush.horizontalGradient(
            colors = listOf(Color(0xFF00B838), Color(0xFF00E64D), Color(0xFF00B838))
        )
        Box(
            modifier = Modifier
                .widthIn(min = 180.dp, max = 240.dp)
                .height(56.dp)
                .shadow(
                    elevation = 12.dp,
                    shape = CircleShape,
                    ambientColor = Color(0xFF00FF55),
                    spotColor = Color(0xFF00FF55)
                )
                .clip(CircleShape)
                .background(greenGlowBrush)
                .border(1.4.dp, Color(0xFF6BFF9B), CircleShape)
                .clickable {
                    KeyFeedbackHelper.trigger(context, view, keySoundEnabled, keyVibrationEnabled)
                    if (dialNumber.isBlank()) {
                        callStatusMessage = "Enter a phone number first"
                    } else {
                        val hasCallPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CALL_PHONE
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasCallPerm) {
                            placeRealCall(dialNumber)
                        } else {
                            callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
                        }
                    }
                }
                .testTag("dialer_call_button"),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Call,
                    contentDescription = "Place Phone Call",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = "Call",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.weight(0.05f))
    }
}

@Composable
private fun DialerRgbKeyCap(
    spec: DialerKeySpec,
    rootCoordsProvider: () -> androidx.compose.ui.layout.LayoutCoordinates?,
    onBoundsChanged: (String, Rect) -> Unit,
    onTapDown: (Rect) -> Unit,
    onTapRelease: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var localRect by remember { mutableStateOf(Rect.Zero) }

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                val rootCoords = rootCoordsProvider()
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
                onBoundsChanged(spec.digit, rect)
            }
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF15161D))
            .border(0.65.dp, Color(0xFF222430), RoundedCornerShape(12.dp))
            .pointerInput(spec.digit) {
                detectTapGestures(
                    onPress = { offset ->
                        onTapDown(localRect)
                        val released = try {
                            awaitRelease()
                            true
                        } catch (e: Exception) {
                            false
                        }
                        onTapRelease(released)
                    }
                )
            }
            .testTag("dialer_key_${spec.digit}"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = spec.digit,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            if (spec.letters.isNotEmpty()) {
                Text(
                    text = spec.letters,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF8A8E9E),
                    letterSpacing = 1.sp
                )
            }
        }
    }
}
