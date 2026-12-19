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

// Midnight Purple Premium. Mode gelap = AMOLED #0B0912 dengan aksen neon ungu.
private val LightColors = lightColorScheme(
    primary = Color(0xFF7C3AED),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEBDFFF),
    onPrimaryContainer = Color(0xFF2E1065),
    secondary = Color(0xFF6B5B8A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE9DDFB),
    onSecondaryContainer = Color(0xFF2E1065),
    background = Color(0xFFFAF8FF),
    onBackground = Color(0xFF1C1530),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1530),
    surfaceVariant = Color(0xFFF0EBFA),
    onSurfaceVariant = Color(0xFF665E78),
    surfaceContainer = Color(0xFFF3EEFC),
    surfaceContainerHigh = Color(0xFFEBE4F8),
    outline = Color(0xFFCBC0E0),
    outlineVariant = Color(0xFFE4DCF2),
    error = Color(0xFFB3413E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB57AFF),
    onPrimary = Color(0xFF1B0B33),
    primaryContainer = Color(0xFF9333EA),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFC5A6FF),
    onSecondary = Color(0xFF1B0B33),
    secondaryContainer = Color(0xFF3A2368),
    onSecondaryContainer = Color(0xFFF0E6FF),
    background = Color(0xFF0B0912),
    onBackground = Color(0xFFF8F5FF),
    surface = Color(0xFF151121),
    onSurface = Color(0xFFF8F5FF),
    surfaceVariant = Color(0xFF201932),
    onSurfaceVariant = Color(0xFFA9A2B8),
    surfaceContainer = Color(0xFF201932),
    surfaceContainerHigh = Color(0xFF2A2040),
    outline = Color(0xFF332747),
    outlineVariant = Color(0xFF2A2040),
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
