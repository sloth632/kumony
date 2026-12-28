package com.sloth632.kumony.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkBackground = Color(0xFF111016)
private val DarkSurface = Color(0xFF1C1A21)

@Composable
fun KumonyTheme(
    accent: Color,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color(0xFF241A35),
            secondary = accent.copy(alpha = 0.82f),
            tertiary = accent.copy(alpha = 0.64f),
            background = DarkBackground,
            surface = DarkSurface,
            surfaceVariant = Color(0xFF302D36)
        )
    } else {
        lightColorScheme(
            primary = accent,
            secondary = accent.copy(alpha = 0.82f),
            tertiary = accent.copy(alpha = 0.64f)
        )
    }

    MaterialTheme(colorScheme = colors, content = content)
}
