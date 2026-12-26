package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = PrimaryNavy,
    onPrimary = Color.White,
    primaryContainer = PrimaryNavyContainer,
    onPrimaryContainer = PrimaryNavy,
    secondary = AccentTeal,
    onSecondary = Color.White,
    secondaryContainer = AccentTealContainer,
    onSecondaryContainer = AccentTeal,
    tertiary = SecondaryBlue,
    onTertiary = Color.White,
    tertiaryContainer = SecondaryBlueContainer,
    onTertiaryContainer = SecondaryBlue,
    background = BackgroundLight,
    onBackground = TextCharcoal,
    surface = CardWhite,
    onSurface = TextCharcoal,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    outlineVariant = BorderSubtle,
    error = RiskHighCoral,
    onError = Color.White,
    errorContainer = RiskHighContainer,
    onErrorContainer = RiskHighCoral
)

private val DarkColors = darkColorScheme(
    primary = AccentTealLight,
    onPrimary = Color(0xFF071B1A),
    primaryContainer = Color(0xFF103F3C),
    onPrimaryContainer = Color(0xFFCFF2EE),
    secondary = SecondaryBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF1B3052),
    onSecondaryContainer = Color(0xFFD7E4FA),
    tertiary = AccentTeal,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF103F3C),
    onTertiaryContainer = Color(0xFFCFF2EE),
    background = BackgroundDark,
    onBackground = TextPrimaryDark,
    surface = CardDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceMutedDark,
    onSurfaceVariant = TextSecondaryDark,
    outline = BorderDark,
    outlineVariant = BorderDark,
    error = RiskHighCoral,
    onError = Color.White,
    errorContainer = Color(0xFF4A1D1D),
    onErrorContainer = Color(0xFFFCD5D5)
)

val LoanWiseShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun LoanWiseTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = LoanWiseTypography,
        shapes = LoanWiseShapes,
        content = content
    )
}
