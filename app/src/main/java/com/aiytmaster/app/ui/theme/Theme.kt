package com.aiytmaster.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkStudioColors = darkColorScheme(
    primary = BrandRed,
    onPrimary = TextPrimary,
    secondary = BrandGold,
    onSecondary = StudioBg,
    tertiary = BrandSky,
    background = StudioBg,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    outline = StudioBorder,
    error = BrandRed
)

@Composable
fun AiYtMasterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkStudioColors,
        typography = StudioTypography,
        content = content
    )
}
