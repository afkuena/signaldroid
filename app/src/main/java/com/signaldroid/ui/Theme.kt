package com.signaldroid.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Dark = darkColorScheme(
    primary = Color(0xFFF5C542),
    secondary = Color(0xFF4ADE80),
    tertiary = Color(0xFFF87171),
    background = Color(0xFF0B1020),
    surface = Color(0xFF141B2E),
    onPrimary = Color(0xFF000000),
    onSecondary = Color(0xFF000000),
    onBackground = Color(0xFFE5E7EB),
    onSurface = Color(0xFFE5E7EB),
)

private val Light = lightColorScheme(
    primary = Color(0xFFB8860B),
    background = Color(0xFFF4F6FB),
    surface = Color(0xFFFFFFFF),
)

@Composable
fun SignalDroidTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        content = content
    )
}
