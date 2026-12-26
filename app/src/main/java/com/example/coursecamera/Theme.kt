package com.example.coursecamera

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val RecordRed = Color(0xFFE53935)

val CameraAccent = Color(0xFF90CAF9)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1565C0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4F5),
    onPrimaryContainer = Color(0xFF0D2A40),
    secondaryContainer = Color(0xFFD6E4F5),
    background = Color(0xFFF5F5F5),
    onBackground = Color(0xFF1A1A1A),
    surface = Color(0xFFF5F5F5),
    onSurface = Color(0xFF1A1A1A),
    surfaceVariant = Color(0xFFE3E3E3),
    onSurfaceVariant = Color(0xFF4A4A4A),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF0F0F0),
    surfaceContainer = Color(0xFFEBEBEB),
    surfaceContainerHigh = Color(0xFFF9F9F9),
    surfaceContainerHighest = Color(0xFFE0E0E0),
    error = Color(0xFFC62828)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF90CAF9),
    onPrimary = Color(0xFF0D2A40),
    primaryContainer = Color(0xFF1F4F75),
    onPrimaryContainer = Color.White,
    secondaryContainer = Color(0xFF1F4F75),
    background = Color(0xFF121212),
    onBackground = Color.White,
    surface = Color(0xFF121212),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF2E2E2E),
    onSurfaceVariant = Color(0xFFC4C4C4),
    surfaceContainerLowest = Color(0xFF0E0E0E),
    surfaceContainerLow = Color(0xFF1A1A1A),
    surfaceContainer = Color(0xFF1E1E1E),
    surfaceContainerHigh = Color(0xFF262626),
    surfaceContainerHighest = Color(0xFF303030),
    error = Color(0xFFEF9A9A)
)

@Composable
fun CourseCameraTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}

@Composable
fun SystemBarIcons(darkBackground: Boolean = isSystemInDarkTheme()) {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    SideEffect {
        val bars = WindowCompat.getInsetsController(window, view)
        bars.isAppearanceLightStatusBars = !darkBackground
        bars.isAppearanceLightNavigationBars = !darkBackground
    }
}
