package com.pitchx.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object PitchXColors {
    val PitchXOledBlack = Color(0xFF000000)
    val PitchXCardSurface = Color(0xFF0B0C0F)
    val PitchXCardElevated = Color(0xFF13151B)
    val PitchXHairlineBorder = Color(0xFF1E212A)
    val PitchXVoltGreen = Color(0xFF00E676)
    val PitchXMeshEmerald = Color(0xFF063B27)
    val PitchXMeshTeal = Color(0xFF072A36)
    val PitchXMeshEnd = Color(0xFF090B0E)
    val PitchXTextPrimary = Color(0xFFFFFFFF)
    val PitchXTextSecondary = Color(0xFF8A909E)
    val PitchXAccentRed = Color(0xFFFF453A)
    val PitchXWarningAmber = Color(0xFFFFA000)

    // Compatibility aliases mapped to Deep OLED Bento tokens
    val PitchXDarkBg = PitchXOledBlack
    val PitchXCardBg = PitchXCardSurface
    val PitchXNeonGreen = PitchXVoltGreen
    val PitchXKeypadBg = PitchXCardElevated
    val PitchXDivider = PitchXHairlineBorder
}

private val PitchXDarkColorScheme = darkColorScheme(
    primary = PitchXColors.PitchXVoltGreen,
    onPrimary = Color.Black,
    secondary = PitchXColors.PitchXCardElevated,
    onSecondary = PitchXColors.PitchXTextPrimary,
    background = PitchXColors.PitchXOledBlack,
    onBackground = PitchXColors.PitchXTextPrimary,
    surface = PitchXColors.PitchXCardSurface,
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
