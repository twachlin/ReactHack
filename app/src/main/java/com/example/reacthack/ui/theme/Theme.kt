package com.example.reacthack.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val scheme =
    darkColorScheme(
        primary = Color(0xFFB1A2FF),
        onPrimary = Color(0xFF201744),
        secondary = Color(0xFF65E1C6),
        background = Color(0xFF0E1017),
        surface = Color(0xFF191C27),
        surfaceVariant = Color(0xFF262A39),
        onSurfaceVariant = Color(0xFFAEB4CA),
        onSurface = Color(0xFFF5F4FF),
        onBackground = Color(0xFFF5F4FF),
    )

@Composable
fun ReactHackTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = Typography, content = content)
}
