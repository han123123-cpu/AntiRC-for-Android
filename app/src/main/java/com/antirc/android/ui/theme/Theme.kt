package com.antirc.android.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.antirc.android.model.ThemeMode

val AccentBlue = Color(0xFF3B82F6)
val AccentCyan = Color(0xFF06B6D4)

private val AntiRCDarkColors = darkColorScheme(
    primary = AccentBlue,
    secondary = Color(0xFF22D3EE),
    background = Color(0xFF0A0C10),
    surface = Color(0xFF141820),
    surfaceVariant = Color(0xFF1B212C),
    onPrimary = Color.White,
    onBackground = Color(0xFFF3F4F6),
    onSurface = Color(0xFFF3F4F6),
    onSurfaceVariant = Color(0xFF9CA3AF),
    outline = Color(0xFF2A3241)
)

private val AntiRCLightColors = lightColorScheme(
    primary = Color(0xFF2563EB),
    secondary = Color(0xFF0891B2),
    background = Color(0xFFF8FAFC),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF1F5F9),
    onPrimary = Color.White,
    onBackground = Color(0xFF0F172A),
    onSurface = Color(0xFF0F172A),
    onSurfaceVariant = Color(0xFF64748B),
    outline = Color(0xFFE2E8F0)
)

@Composable
fun isDarkThemeActive(themeMode: ThemeMode): Boolean {
    return when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
}

@Composable
fun AntiRCTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = isDarkThemeActive(themeMode)
    MaterialTheme(
        colorScheme = if (darkTheme) AntiRCDarkColors else AntiRCLightColors,
        content = content
    )
}
