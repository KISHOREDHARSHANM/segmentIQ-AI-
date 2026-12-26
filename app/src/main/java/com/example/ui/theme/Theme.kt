package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = PrimaryNavy,
    onPrimary = Color.White,
    primaryContainer = PrimaryNavyContainer,
    onPrimaryContainer = PrimaryNavy,
    secondary = PrimaryTeal,
    onSecondary = Color.White,
    secondaryContainer = PrimaryTealContainer,
    onSecondaryContainer = PrimaryTeal,
    tertiary = AccentPurple,
    onTertiary = Color.White,
    tertiaryContainer = AccentPurpleContainer,
    onTertiaryContainer = AccentPurple,
    background = BackgroundLight,
    onBackground = TextPrimary,
    surface = CardWhite,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    outlineVariant = BorderSubtle,
    error = StatusDanger,
    onError = Color.White,
    errorContainer = StatusDangerContainer,
    onErrorContainer = StatusDanger
)

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryTealLight,
    onPrimary = Color(0xFF0A1D1C),
    primaryContainer = Color(0xFF134845),
    onPrimaryContainer = Color(0xFFCFF2EF),
    secondary = SecondaryBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF1D325A),
    onSecondaryContainer = Color(0xFFD9E4FA),
    tertiary = AccentPurple,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF332A59),
    onTertiaryContainer = Color(0xFFE9E4FC),
    background = BackgroundDark,
    onBackground = TextPrimaryDark,
    surface = CardDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceMutedDark,
    onSurfaceVariant = TextSecondaryDark,
    outline = BorderDark,
    outlineVariant = BorderDark,
    error = StatusDanger,
    onError = Color.White,
    errorContainer = Color(0xFF4B1E1E),
    onErrorContainer = Color(0xFFFBD5D5)
)

val SegmentIQShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun SegmentIQTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = SegmentIQTypography,
        shapes = SegmentIQShapes,
        content = content
    )
}
