package com.cnc.calculator.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun CalculatorCNCTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    AppThemeState.isDark = darkTheme
    val primary = AccentGreen
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = primary,
            onPrimary = PureWhite,
            secondary = Color(0xFF242B37),
            onSecondary = Color(0xFFF3F6FA),
            background = Color(0xFF0F1218),
            onBackground = Color(0xFFF3F6FA),
            surface = Color(0xFF1A1F28),
            onSurface = Color(0xFFF3F6FA),
            error = AccentRed,
            onError = PureWhite
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = PureWhite,
            secondary = Color(0xFFE7E9EE),
            onSecondary = Color(0xFF22252A),
            background = Color(0xFFF7F8FA),
            onBackground = Color(0xFF22252A),
            surface = PureWhite,
            onSurface = Color(0xFF22252A),
            error = AccentRed,
            onError = PureWhite
        )
    }
    MaterialTheme(
        colorScheme = scheme,
        content = content
    )
}
