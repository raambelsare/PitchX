package com.pitchx.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object PitchXColors {
    val PitchXDarkBg = Color(0xFF0F1115)
    val PitchXCardBg = Color(0xFF1A1D24)
    val PitchXNeonGreen = Color(0xFF00E676)
    val PitchXAccentRed = Color(0xFFFF5252)
    val PitchXKeypadBg = Color(0xFF242933)
    val PitchXTextPrimary = Color(0xFFFFFFFF)
    val PitchXTextSecondary = Color(0xFFB0B8C4)
    val PitchXDivider = Color(0xFF2C3240)
    val PitchXWarningAmber = Color(0xFFFFA000)
}

private val PitchXDarkColorScheme = darkColorScheme(
    primary = PitchXColors.PitchXNeonGreen,
    onPrimary = Color.Black,
    secondary = PitchXColors.PitchXKeypadBg,
    onSecondary = PitchXColors.PitchXTextPrimary,
    background = PitchXColors.PitchXDarkBg,
    onBackground = PitchXColors.PitchXTextPrimary,
    surface = PitchXColors.PitchXCardBg,
    onSurface = PitchXColors.PitchXTextPrimary,
    error = PitchXColors.PitchXAccentRed,
    onError = Color.White
)

@Composable
fun PitchXTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PitchXDarkColorScheme,
        content = content
    )
}
