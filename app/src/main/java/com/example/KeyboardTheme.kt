package com.example

import androidx.compose.ui.graphics.Color

enum class KeyboardTheme(
    val themeName: String,
    val background: Color,
    val keyBackground: Color,
    val textColor: Color,
    val accentColor: Color,
    val isAnimatedRainbow: Boolean = false
) {
    RAINBOW("Rainbow RGB", Color(0xFF0D0D11), Color(0xFF1A1A24), Color(0xFFFFFFFF), Color(0xFFFF007F), true),
    NEON_PINK("Neon Pink", Color(0xFF140A14), Color(0xFF2A152A), Color(0xFFFFD1F9), Color(0xFFFF007F), false),
    CYBER_BLUE("Cyber Blue", Color(0xFF0A101C), Color(0xFF14233C), Color(0xFFD1F0FF), Color(0xFF00E5FF), false),
    SKY_BLUE("Sky Blue", Color(0xFF0A1520), Color(0xFF132638), Color(0xFFE0F7FF), Color(0xFF38BDF8), false),
    GOLD("Gold", Color(0xFF14120A), Color(0xFF2C2714), Color(0xFFFFF2D1), Color(0xFFFFD700), false),
    MATRIX_GREEN("Matrix Green", Color(0xFF0A140A), Color(0xFF142C14), Color(0xFFD1FFD1), Color(0xFF00FF66), false)
}
