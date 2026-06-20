package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Bento Grid Design Theme Palette
private val BentoPrimary = Color(0xFFD0BCFF)      // Lavender brand accent
private val BentoSecondary = Color(0xFFB3EFB2)    // Connection status green
private val BentoTertiary = Color(0xFF381E72)     // Dark indigo/purple accent
private val BentoOutline = Color(0xFF49454F)      // Grid outline borders
private val BentoBackground = Color(0xFF000000)   // Ultra pitch-black
private val BentoSurface = Color(0xFF1C1B1F)      // Deep charcoal card surface
private val BentoSurfaceVariant = Color(0xFF2B2930) // Highlight/active row
private val BentoOnBackground = Color(0xFFE6E1E5)   // Soft off-white text
private val BentoOnSurface = Color(0xFFE6E1E5)      // Standard body text
private val BentoOnSurfaceVariant = Color(0xFF938F99) // Secondary labels

// Light Scheme fallback modeled after pristine light aesthetics
private val LightPrimary = Color(0xFF6750A4)
private val LightSecondary = Color(0xFF381E72)
private val LightTertiary = Color(0xFF7D5260)
private val LightBackground = Color(0xFFF8F9FA)
private val LightSurface = Color(0xFFFFFFFF)
private val LightOutline = Color(0xFF79747E)
private val LightOnBackground = Color(0xFF1C1B1F)
private val LightOnSurface = Color(0xFF1C1B1F)
private val LightOnSurfaceVariant = Color(0xFF49454F)

private val SleepyDarkColorScheme = darkColorScheme(
    primary = BentoPrimary,
    secondary = BentoSecondary,
    tertiary = BentoTertiary,
    outline = BentoOutline,
    background = BentoBackground,
    surface = BentoSurface,
    surfaceVariant = BentoSurfaceVariant,
    onBackground = BentoOnBackground,
    onSurface = BentoOnSurface,
    onSurfaceVariant = BentoOnSurfaceVariant
)

private val SleepyAmoledColorScheme = darkColorScheme(
    primary = BentoPrimary,
    secondary = BentoSecondary,
    tertiary = BentoTertiary,
    outline = BentoOutline,
    background = BentoBackground,
    surface = BentoSurface,
    surfaceVariant = BentoSurfaceVariant,
    onBackground = BentoOnBackground,
    onSurface = BentoOnSurface,
    onSurfaceVariant = BentoOnSurfaceVariant
)

private val SleepyLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    secondary = LightSecondary,
    tertiary = LightTertiary,
    outline = LightOutline,
    background = LightBackground,
    surface = LightSurface,
    onBackground = LightOnBackground,
    onSurface = LightOnSurface,
    onSurfaceVariant = LightOnSurfaceVariant
)

@Composable
fun MyApplicationTheme(
    themeMode: String = "dark", // "light", "dark", "amoled"
    content: @Composable () -> Unit,
) {
    val colorScheme = when (themeMode.lowercase()) {
        "light" -> SleepyLightColorScheme
        "amoled" -> SleepyAmoledColorScheme
        "dark" -> SleepyDarkColorScheme
        else -> SleepyDarkColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
