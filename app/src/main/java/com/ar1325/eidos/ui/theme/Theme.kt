package com.ar1325.eidos.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * EIDOS dark acrylic palette.
 *
 * Compose surfaces use translucent tints and fine borders to suggest layered
 * smoked glass. This is intentionally not a costly real-time blur effect.
 */
object EidosPalette {
    val Obsidian = Color(0xFF0B1214)
    val Background = Color(0xFF101719)
    val DeepSurface = Color(0xFF192326)
    val GlassTint = Color(0xCC243638)
    val GlassHighlight = Color(0x3376B7AA)
    val Mineral = Color(0xFF76B7AA)
    val Porcelain = Color(0xFFE8EEE9)
    val Mist = Color(0xFFA6B6B0)
    val Branch = Color(0xFF54756F)
    val GlassEdge = Color(0x6676B7AA)
}

private val EidosColors = darkColorScheme(
    primary = EidosPalette.Mineral,
    onPrimary = EidosPalette.Obsidian,
    secondary = EidosPalette.Mist,
    background = EidosPalette.Background,
    onBackground = EidosPalette.Porcelain,
    surface = EidosPalette.DeepSurface,
    onSurface = EidosPalette.Porcelain,
    surfaceVariant = Color(0xFF233237),
    onSurfaceVariant = EidosPalette.Mist,
    outline = Color(0xFF40504F)
)

@Composable
fun EidosTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EidosColors,
        content = content
    )
}
