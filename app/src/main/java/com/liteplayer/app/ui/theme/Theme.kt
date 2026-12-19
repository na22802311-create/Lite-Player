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

// Midnight Blue. Mode gelap = AMOLED #0A0F1C dengan aksen biru.
private val LightColors = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE8FF),
    onPrimaryContainer = Color(0xFF0B2A66),
    secondary = Color(0xFF5B6B88),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE6FA),
    onSecondaryContainer = Color(0xFF0B2A66),
    background = Color(0xFFF7F9FF),
    onBackground = Color(0xFF101828),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF101828),
    surfaceVariant = Color(0xFFEBF0FA),
    onSurfaceVariant = Color(0xFF5A657A),
    surfaceContainer = Color(0xFFEEF3FC),
    surfaceContainerHigh = Color(0xFFE4EBF8),
    outline = Color(0xFFC3CDE0),
    outlineVariant = Color(0xFFDEE5F2),
    error = Color(0xFFB3413E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7AB0FF),
    onPrimary = Color(0xFF0A1F44),
    primaryContainer = Color(0xFF2563EB),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF9DC1FF),
    onSecondary = Color(0xFF0A1F44),
    secondaryContainer = Color(0xFF1E3A6E),
    onSecondaryContainer = Color(0xFFE3EEFF),
    background = Color(0xFF0A0F1C),
    onBackground = Color(0xFFF3F7FF),
    surface = Color(0xFF111A2E),
    onSurface = Color(0xFFF3F7FF),
    surfaceVariant = Color(0xFF18233D),
    onSurfaceVariant = Color(0xFFA3AEC4),
    surfaceContainer = Color(0xFF18233D),
    surfaceContainerHigh = Color(0xFF202D4D),
    outline = Color(0xFF2A3A5C),
    outlineVariant = Color(0xFF202D4D),
    error = Color(0xFFFF8A9B),
)

private val LiteShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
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
