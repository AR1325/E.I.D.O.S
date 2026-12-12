package com.ar1325.eidos.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val EidosColors = darkColorScheme(
    primary = Color(0xFF76B7AA),
    onPrimary = Color(0xFF101719),
    secondary = Color(0xFFA6B6B0),
    background = Color(0xFF101719),
    onBackground = Color(0xFFE8EEE9),
    surface = Color(0xFF192326),
    onSurface = Color(0xFFE8EEE9),
    surfaceVariant = Color(0xFF233237),
    onSurfaceVariant = Color(0xFFA6B6B0),
    outline = Color(0xFF40504F)
)

@Composable
fun EidosTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EidosColors,
        content = content
    )
}
