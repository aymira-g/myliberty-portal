package com.myliberty.portal.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LibertyLightColorScheme = lightColorScheme(
    primary = LibertyNavy,
    onPrimary = Color.White,
    primaryContainer = LibertyNavyLight,
    onPrimaryContainer = LibertyNavyDark,
    secondary = LibertyGold,
    onSecondary = Color.White,
    secondaryContainer = LibertyGoldSoft,
    onSecondaryContainer = LibertyGoldDark,
    tertiary = LibertyGold,
    onTertiary = Color.White,
    tertiaryContainer = LibertyGoldSoft,
    onTertiaryContainer = LibertyGoldDark,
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
    secondary = LibertyGoldOnDark,
    onSecondary = LibertyGoldDark,
    secondaryContainer = Color(0xFF3E2B05),
    onSecondaryContainer = LibertyGoldSoft,
    tertiary = LibertyGoldOnDark,
    onTertiary = LibertyGoldDark,
    tertiaryContainer = Color(0xFF3E2B05),
    onTertiaryContainer = LibertyGoldSoft,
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
 * Official MyLiberty Portal Material 3 Theme (Liberty Navy Blue & Warm Gold).
 * Uses brand colors consistently across all phones & Front Office Kiosk tablets,
 * with clean Light Mode first and automatic Dark Mode support.
 */
@Composable
fun MyLibertyPortalTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) LibertyDarkColorScheme else LibertyLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
