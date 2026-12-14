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
data class PpsuStatusColors(
    val success: Color,
    val successBg: Color,
    val successOnBg: Color,
    val info: Color,
    val infoBg: Color,
    val infoOnBg: Color,
    val warning: Color,
    val warningBg: Color,
    val warningOnBg: Color,
    val danger: Color,
    val dangerBg: Color,
    val dangerOnBg: Color,
    val purple: Color,
    val purpleBg: Color,
    val cardBorder: Color
)

private val LightStatusColors = PpsuStatusColors(
    success = StatusEmerald,
    successBg = StatusEmeraldBg,
    successOnBg = StatusEmeraldDark,
    info = StatusSky,
    infoBg = StatusSkyBg,
    infoOnBg = StatusSkyDark,
    warning = StatusAmber,
    warningBg = StatusAmberBg,
    warningOnBg = StatusAmberDark,
    danger = StatusRose,
    dangerBg = StatusRoseBg,
    dangerOnBg = StatusRoseDark,
    purple = StatusPurple,
    purpleBg = StatusPurpleBg,
    cardBorder = PpsuOrange200
)

private val DarkStatusColors = PpsuStatusColors(
    success = Color(0xFF34D399),
    successBg = Color(0xFF064E3B),
    successOnBg = Color(0xFFD1FAE5),
    info = Color(0xFF38BDF8),
    infoBg = Color(0xFF0C4A6E),
    infoOnBg = Color(0xFFE0F2FE),
    warning = Color(0xFFFBBF24),
    warningBg = Color(0xFF78350F),
    warningOnBg = Color(0xFFFEF3C7),
    danger = Color(0xFFFB7185),
    dangerBg = Color(0xFF881337),
    dangerOnBg = Color(0xFFFFE4E6),
    purple = Color(0xFFA78BFA),
    purpleBg = Color(0xFF4C1D95),
    cardBorder = DarkOutline
)

val LocalPpsuStatusColors = staticCompositionLocalOf { LightStatusColors }

private val LightColorScheme = lightColorScheme(
    primary = PpsuOrange600,
    onPrimary = Color.White,
    primaryContainer = PpsuOrange100,
    onPrimaryContainer = PpsuOrange900,
    secondary = CivicNavy700,
    onSecondary = Color.White,
    secondaryContainer = CivicNavy100,
    onSecondaryContainer = CivicNavy900,
    tertiary = StatusEmerald,
    onTertiary = Color.White,
    tertiaryContainer = StatusEmeraldBg,
    onTertiaryContainer = StatusEmeraldDark,
    background = WarmBackground,
    onBackground = InkPrimary,
    surface = WarmSurface,
    onSurface = InkPrimary,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant,
    error = StatusRose,
    onError = Color.White,
    errorContainer = StatusRoseBg,
    onErrorContainer = StatusRoseDark
)

private val DarkColorScheme = darkColorScheme(
    primary = PpsuOrange500,
    onPrimary = Color.White,
    primaryContainer = PpsuOrange900,
    onPrimaryContainer = PpsuOrange100,
    secondary = Color(0xFF93C5FD),
    onSecondary = CivicNavy900,
    secondaryContainer = CivicNavy700,
    onSecondaryContainer = CivicNavy100,
    tertiary = Color(0xFF34D399),
    onTertiary = StatusEmeraldDark,
    tertiaryContainer = Color(0xFF064E3B),
    onTertiaryContainer = StatusEmeraldBg,
    background = DarkBackground,
    onBackground = DarkInkPrimary,
    surface = DarkSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkSecondary,
    outline = DarkOutline,
    outlineVariant = Color(0xFF382C24),
    error = Color(0xFFFB7185),
    onError = Color(0xFF4C0519),
    errorContainer = Color(0xFF881337),
    onErrorContainer = StatusRoseBg
)

val PpsuShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PpsuPetamburanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // Light-first Pasukan Oranye aesthetic requested by user, with clean dark mode fallback
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val statusColors = if (darkTheme) DarkStatusColors else LightStatusColors

    CompositionLocalProvider(LocalPpsuStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = PpsuShapes,
            content = content
        )
    }
}
