package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class RechargeExtendedColors(
    val glassSurface: Color,
    val glassSurfaceElevated: Color,
    val glassBorder: Color,
    val cyanAccent: Color,
    val blueAccent: Color,
    val success: Color,
    val successBg: Color,
    val warning: Color,
    val warningBg: Color,
    val errorAccent: Color,
    val errorBg: Color,
    val reversed: Color,
    val reversedBg: Color,
    val isDark: Boolean,
)

private val DarkExtendedColors = RechargeExtendedColors(
    glassSurface = Color(0xCC0D1833),
    glassSurfaceElevated = Color(0xE615244A),
    glassBorder = GlassBorderDark,
    cyanAccent = ElectricCyan,
    blueAccent = AzureBlue,
    success = EmeraldSuccess,
    successBg = EmeraldSurface,
    warning = AmberPending,
    warningBg = AmberSurface,
    errorAccent = CoralError,
    errorBg = CoralSurface,
    reversed = VioletReversed,
    reversedBg = VioletSurface,
    isDark = true,
)

private val LightExtendedColors = RechargeExtendedColors(
    glassSurface = Color(0xF0FFFFFF),
    glassSurfaceElevated = Color(0xFFEAF2FD),
    glassBorder = GlassBorderLight,
    cyanAccent = LightSecondaryTeal,
    blueAccent = LightPrimaryCyanBlue,
    success = Color(0xFF008F4C),
    successBg = Color(0xFFE3F7EC),
    warning = Color(0xFFB87800),
    warningBg = Color(0xFFFFF4DC),
    errorAccent = Color(0xFFD32F2F),
    errorBg = Color(0xFFFFEBEE),
    reversed = Color(0xFF6A38C2),
    reversedBg = Color(0xFFF0E8FF),
    isDark = false,
)

val LocalRechargeColors = staticCompositionLocalOf { DarkExtendedColors }

private val DarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianBlack,
    primaryContainer = DeepAzure,
    onPrimaryContainer = TextWhite,
    secondary = AzureBlue,
    onSecondary = TextWhite,
    secondaryContainer = ElevatedNavy,
    onSecondaryContainer = CyanGlow,
    tertiary = EmeraldSuccess,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = TextWhite,
    surface = DeepNavy,
    onSurface = TextWhite,
    surfaceVariant = MidnightCard,
    onSurfaceVariant = TextMuted,
    outline = GlassBorderDark,
    error = CoralError,
    onError = TextWhite,
    errorContainer = CoralSurface,
    onErrorContainer = CoralError,
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimaryCyanBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E6FF),
    onPrimaryContainer = LightTextPrimary,
    secondary = LightSecondaryTeal,
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceVariant,
    onSecondaryContainer = LightTextPrimary,
    tertiary = Color(0xFF008F4C),
    onTertiary = Color.White,
    background = LightIceBg,
    onBackground = LightTextPrimary,
    surface = LightCardSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = GlassBorderLight,
    error = Color(0xFFD32F2F),
    onError = Color.White,
    errorContainer = Color(0xFFFFEBEE),
    onErrorContainer = Color(0xFFB71C1C),
)

val RechargeShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun RechargeHubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalRechargeColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RechargeTypography,
            shapes = RechargeShapes,
            content = content,
        )
    }
}
