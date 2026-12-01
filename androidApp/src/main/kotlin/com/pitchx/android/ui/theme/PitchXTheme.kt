package com.pitchx.android.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.pitchx.shared.domain.model.settings.ThemeMode

@Immutable
data class PitchXColorPalette(
    val isDark: Boolean,
    val oledBlack: Color,
    val cardSurface: Color,
    val cardElevated: Color,
    val hairlineBorder: Color,
    val voltGreen: Color,
    val meshEmerald: Color,
    val meshTeal: Color,
    val meshEnd: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentRed: Color,
    val warningAmber: Color,
    val navBarSurface: Color,
    val navBarBorder: Color,
    val sparkInactive: Color
)

val PitchXOledDarkPalette = PitchXColorPalette(
    isDark = true,
    oledBlack = Color(0xFF000000),
    cardSurface = Color(0xFF0B0C0F),
    cardElevated = Color(0xFF13151B),
    hairlineBorder = Color(0xFF1E212A),
    voltGreen = Color(0xFF00E676),
    meshEmerald = Color(0xFF063B27),
    meshTeal = Color(0xFF072A36),
    meshEnd = Color(0xFF090B0E),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF8A909E),
    accentRed = Color(0xFFFF453A),
    warningAmber = Color(0xFFFFA000),
    navBarSurface = Color(0xFF0D0E12),
    navBarBorder = Color(0xFF1F232E),
    sparkInactive = Color(0xFF283040)
)

val PitchXLightPalette = PitchXColorPalette(
    isDark = false,
    oledBlack = Color(0xFFF6F7F9),
    cardSurface = Color(0xFFFFFFFF),
    cardElevated = Color(0xFFECEFF5),
    hairlineBorder = Color(0xFFE2E6EE),
    voltGreen = Color(0xFF00B85C),
    meshEmerald = Color(0xFF063B27),
    meshTeal = Color(0xFF072A36),
    meshEnd = Color(0xFF090B0E),
    textPrimary = Color(0xFF0B0D12),
    textSecondary = Color(0xFF5A6270),
    accentRed = Color(0xFFD92D20),
    warningAmber = Color(0xFFD97706),
    navBarSurface = Color(0xFFFFFFFF),
    navBarBorder = Color(0xFFE2E6EE),
    sparkInactive = Color(0xFFD5DCE6)
)

val LocalPitchXPalette = staticCompositionLocalOf { PitchXOledDarkPalette }
val LocalPitchXHapticsEnabled = staticCompositionLocalOf { true }

object PitchXColors {
    val PitchXIsDark: Boolean @Composable @ReadOnlyComposable get() = LocalPitchXPalette.current.isDark
    val PitchXOledBlack: Color @Composable @ReadOnlyComposable get() = LocalPitchXPalette.current.oledBlack
    val PitchXCardSurface: Color @Composable @ReadOnlyComposable get() = LocalPitchXPalette.current.cardSurface
    val PitchXCardElevated: Color @Composable @ReadOnlyComposable get() = LocalPitchXPalette.current.cardElevated
    val PitchXHairlineBorder: Color @Composable @ReadOnlyComposable get() = LocalPitchXPalette.current.hairlineBorder
    val PitchXVoltGreen: Color @Composable @ReadOnlyComposable get() = LocalPitchXPalette.current.voltGreen
    val PitchXMeshEmerald: Color @Composable @ReadOnlyComposable get() = LocalPitchXPalette.current.meshEmerald
    val PitchXMeshTeal: Color @Composable @ReadOnlyComposable get() = LocalPitchXPalette.current.meshTeal
    val PitchXMeshEnd: Color @Composable @ReadOnlyComposable get() = LocalPitchXPalette.current.meshEnd
    val PitchXTextPrimary: Color @Composable @ReadOnlyComposable get() = LocalPitchXPalette.current.textPrimary
    val PitchXTextSecondary: Color @Composable @ReadOnlyComposable get() = LocalPitchXPalette.current.textSecondary
    val PitchXAccentRed: Color @Composable @ReadOnlyComposable get() = LocalPitchXPalette.current.accentRed
    val PitchXWarningAmber: Color @Composable @ReadOnlyComposable get() = LocalPitchXPalette.current.warningAmber
    val PitchXNavBarSurface: Color @Composable @ReadOnlyComposable get() = LocalPitchXPalette.current.navBarSurface
    val PitchXNavBarBorder: Color @Composable @ReadOnlyComposable get() = LocalPitchXPalette.current.navBarBorder
    val PitchXSparkInactive: Color @Composable @ReadOnlyComposable get() = LocalPitchXPalette.current.sparkInactive

    // Compatibility aliases mapped to active theme palette
    val PitchXDarkBg: Color @Composable @ReadOnlyComposable get() = PitchXOledBlack
    val PitchXCardBg: Color @Composable @ReadOnlyComposable get() = PitchXCardSurface
    val PitchXNeonGreen: Color @Composable @ReadOnlyComposable get() = PitchXVoltGreen
    val PitchXKeypadBg: Color @Composable @ReadOnlyComposable get() = PitchXCardElevated
    val PitchXDivider: Color @Composable @ReadOnlyComposable get() = PitchXHairlineBorder
}

@Composable
fun PitchXTheme(
    themeMode: ThemeMode = ThemeMode.OLED_DARK,
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.OLED_DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = if (useDark) PitchXOledDarkPalette else PitchXLightPalette
    val colorScheme = if (useDark) buildDarkScheme(palette) else buildLightScheme(palette)
    CompositionLocalProvider(
        LocalPitchXPalette provides palette,
        LocalPitchXHapticsEnabled provides hapticsEnabled
    ) {
        MaterialTheme(colorScheme = colorScheme, content = content)
    }
}

private fun buildDarkScheme(p: PitchXColorPalette) = darkColorScheme(
    primary = p.voltGreen,
    onPrimary = Color.Black,
    secondary = p.cardElevated,
    onSecondary = p.textPrimary,
    background = p.oledBlack,
    onBackground = p.textPrimary,
    surface = p.cardSurface,
    onSurface = p.textPrimary,
    error = p.accentRed,
    onError = Color.White
)

private fun buildLightScheme(p: PitchXColorPalette) = lightColorScheme(
    primary = p.voltGreen,
    onPrimary = Color.Black,
    secondary = p.cardElevated,
    onSecondary = p.textPrimary,
    background = p.oledBlack,
    onBackground = p.textPrimary,
    surface = p.cardSurface,
    onSurface = p.textPrimary,
    error = p.accentRed,
    onError = Color.White
)
