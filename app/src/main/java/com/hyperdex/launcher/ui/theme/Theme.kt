package com.hyperdex.launcher.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.hyperdex.launcher.data.ThemeMode

val DexDarkTaskbarSurface = Color(0xE6101622)
val DexLightTaskbarSurface = Color(0xE6F1F5F9)
val DexDarkPanelSurface = Color(0xF2141C2B)
val DexLightPanelSurface = Color(0xF5FFFFFF)
val DexAccent = Color(0xFF38BDF8)
val DexAccentDark = Color(0xFF0284C7)

private val DarkColors = darkColorScheme(
    primary = DexAccent,
    onPrimary = Color(0xFF042130),
    secondary = Color(0xFF818CF8),
    background = Color(0xFF0D1117),
    surface = Color(0xFF161E2E),
    surfaceVariant = Color(0xFF1E293B),
    onBackground = Color(0xFFF1F5F9),
    onSurface = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF334155)
)

private val LightColors = lightColorScheme(
    primary = DexAccentDark,
    onPrimary = Color.White,
    secondary = Color(0xFF4F46E5),
    background = Color(0xFFF8FAFC),
    surface = Color.White,
    surfaceVariant = Color(0xFFE2E8F0),
    onBackground = Color(0xFF0F172A),
    onSurface = Color(0xFF0F172A),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1)
)

@Composable
fun HyperDexTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (isDark) DarkColors else LightColors,
        content = content
    )
}
