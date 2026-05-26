package com.kiril.voiceconcierge.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    secondary = BrandSky,
    onSecondary = BrandNavy,
    tertiary = BrandMint,
    background = BrandNavy,
    onBackground = Color.White,
    surface = SurfaceSoft,
    onSurface = Color.White,
    surfaceVariant = SurfaceRaised,
    onSurfaceVariant = BrandSky,
    outline = OutlineSoft,
    error = DangerSoft,
    onError = Color.White
)

@Composable
fun VoiceConciergeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography = AppTypography,
        content = content
    )
}
