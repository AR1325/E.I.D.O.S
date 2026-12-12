package com.ar1325.eidos.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val EidosColors = darkColorScheme(
    primary = Color(0xFFB8C9C0),
    onPrimary = Color(0xFF17201C),
    secondary = Color(0xFF9AAFA4),
    background = Color(0xFF0B100E),
    onBackground = Color(0xFFE5ECE8),
    surface = Color(0xFF121A16),
    onSurface = Color(0xFFE5ECE8),
    surfaceVariant = Color(0xFF1B2520),
    onSurfaceVariant = Color(0xFFB5C1BA),
    outline = Color(0xFF35423B)
)

@Composable
fun EidosTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EidosColors,
        content = content
    )
}
