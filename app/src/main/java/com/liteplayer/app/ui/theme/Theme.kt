package com.liteplayer.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.liteplayer.app.data.ThemeMode

private val LightColors = lightColorScheme(
    primary = Color(0xFF4A7BD0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6F8),
    onPrimaryContainer = Color(0xFF1B3A73),
    secondary = Color(0xFF5F6B7D),
    onSecondary = Color.White,
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF1A1C20),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1C20),
    surfaceVariant = Color(0xFFECEEF2),
    onSurfaceVariant = Color(0xFF5B6270),
    surfaceContainer = Color(0xFFF0F2F6),
    surfaceContainerHigh = Color(0xFFE9ECF1),
    outline = Color(0xFFC6CAD3),
    outlineVariant = Color(0xFFE1E4EA),
    error = Color(0xFFB3413E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8FB2F2),
    onPrimary = Color(0xFF0E2A5C),
    primaryContainer = Color(0xFF29406B),
    onPrimaryContainer = Color(0xFFDCE6F8),
    secondary = Color(0xFFAAB4C4),
    onSecondary = Color(0xFF1B2230),
    background = Color(0xFF101216),
    onBackground = Color(0xFFE5E7EC),
    surface = Color(0xFF181B20),
    onSurface = Color(0xFFE5E7EC),
    surfaceVariant = Color(0xFF23272E),
    onSurfaceVariant = Color(0xFF9AA2B0),
    surfaceContainer = Color(0xFF1C1F25),
    surfaceContainerHigh = Color(0xFF252932),
    outline = Color(0xFF3A404A),
    outlineVariant = Color(0xFF2A2E36),
    error = Color(0xFFE58B88),
)

private val LiteShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun isDarkFor(mode: String): Boolean = when (mode) {
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
    else -> isSystemInDarkTheme()
}

@Composable
fun LitePlayerTheme(mode: String, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isDarkFor(mode)) DarkColors else LightColors,
        shapes = LiteShapes,
    ) {
        val colors = MaterialTheme.colorScheme
        // Surface menetapkan warna teks default; tanpa ini judul layar berwarna hitam di mode gelap.
        androidx.compose.material3.Surface(color = colors.background, contentColor = colors.onBackground) {
            content()
        }
    }
}
