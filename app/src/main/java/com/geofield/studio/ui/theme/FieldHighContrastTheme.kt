package com.geofield.studio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val StandardLightColors = lightColorScheme(
    primary = Color(0xFF1B5E20),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8E6C9),
    onPrimaryContainer = Color(0xFF0A2E0D),
    secondary = Color(0xFFBF360C),
    onSecondary = Color.White,
    error = Color(0xFFD32F2F)
)

/**
 * Güneş ışığı altında maksimum okunabilirlik sağlayan Yüksek Kontrastlı Arazi Teması.
 */
private val SunlightHighContrastColors = lightColorScheme(
    primary = Color(0xFF000000),
    onPrimary = Color(0xFFFFEB3B),
    primaryContainer = Color(0xFFFFEB3B),
    onPrimaryContainer = Color(0xFF000000),
    secondary = Color(0xFFD50000),
    onSecondary = Color.White,
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFEEEEEE),
    onSurfaceVariant = Color(0xFF000000),
    error = Color(0xFFD50000)
)

private val DarkFieldColors = darkColorScheme(
    primary = Color(0xFF81C784),
    secondary = Color(0xFFFF8A65),
    error = Color(0xFFEF5350)
)

@Composable
fun GeoFieldTheme(
    sunlightHighContrast: Boolean = false,
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = when {
        sunlightHighContrast -> SunlightHighContrastColors
        darkTheme -> DarkFieldColors
        else -> StandardLightColors
    }
    MaterialTheme(
        colorScheme = colors,
        content = content
    )
}
