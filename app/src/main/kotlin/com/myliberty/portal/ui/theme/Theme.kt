package com.myliberty.portal.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class AppThemeMode(val id: String, val label: String) {
    SYSTEM("system", "Auto"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    fun next(): AppThemeMode = when (this) {
        SYSTEM -> LIGHT
        LIGHT -> DARK
        DARK -> SYSTEM
    }

    companion object {
        fun fromId(id: String?): AppThemeMode =
            entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

private val LibertyLightColorScheme = lightColorScheme(
    primary = LibertyNavy,
    onPrimary = Color.White,
    primaryContainer = LibertyNavyLight,
    onPrimaryContainer = LibertyNavyDark,
    secondary = LibertySlateAccent,
    onSecondary = Color.White,
    secondaryContainer = LibertyDarkWhiteSoft,
    onSecondaryContainer = LibertyDarkWhiteText,
    tertiary = LibertyNavyMid,
    onTertiary = Color.White,
    tertiaryContainer = LibertyDarkWhite,
    onTertiaryContainer = LibertyNavyDark,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    error = StatusError,
    onError = Color.White,
    errorContainer = StatusErrorContainer,
    onErrorContainer = StatusError
)

private val LibertyDarkColorScheme = darkColorScheme(
    primary = LibertyNavyOnDark,
    onPrimary = LibertyNavyDark,
    primaryContainer = LibertyNavy,
    onPrimaryContainer = LibertyNavyLight,
    secondary = LibertyDarkWhiteOnDark,
    onSecondary = LibertyNavyDark,
    secondaryContainer = LibertyDarkWhiteContainerDark,
    onSecondaryContainer = LibertyDarkWhiteOnDark,
    tertiary = LibertyDarkWhite,
    onTertiary = LibertyNavyDark,
    tertiaryContainer = LibertyDarkWhiteContainerDark,
    onTertiaryContainer = LibertyDarkWhite,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF5C1515),
    onErrorContainer = Color(0xFFFEE2E2)
)

/**
 * Official MyLiberty Portal Material 3 Theme (Liberty Navy Blue & Dark White).
 * Supports System Auto, crisp Light Mode, and glare-free Dark Mode consistently
 * across all Android phones & Front Office Kiosk tablets.
 */
@Composable
fun MyLibertyPortalTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val colorScheme = if (useDarkTheme) LibertyDarkColorScheme else LibertyLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
