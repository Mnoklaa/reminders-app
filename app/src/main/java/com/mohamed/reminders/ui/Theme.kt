package com.mohamed.reminders.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF0E7C66),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB8F0DF),
    onPrimaryContainer = Color(0xFF00201A),
    secondary = Color(0xFFB4690E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE0B8),
    onSecondaryContainer = Color(0xFF3A1F00),
    background = Color(0xFFF5FAF7),
    onBackground = Color(0xFF101C18),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF101C18),
    surfaceVariant = Color(0xFFE3EEE9),
    onSurfaceVariant = Color(0xFF4F605A),
    outline = Color(0xFF7E8F88)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6FD8BC),
    onPrimary = Color(0xFF00382C),
    primaryContainer = Color(0xFF005142),
    onPrimaryContainer = Color(0xFFB8F0DF),
    secondary = Color(0xFFFFC16B),
    onSecondary = Color(0xFF4A2800),
    secondaryContainer = Color(0xFF6B3E00),
    onSecondaryContainer = Color(0xFFFFE0B8),
    background = Color(0xFF0B1512),
    onBackground = Color(0xFFE2EFE9),
    surface = Color(0xFF141F1B),
    onSurface = Color(0xFFE2EFE9),
    surfaceVariant = Color(0xFF22302B),
    onSurfaceVariant = Color(0xFFB4C6BF),
    outline = Color(0xFF7E8F88)
)

@Composable
fun RemindersTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
