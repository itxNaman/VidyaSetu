package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = IndigoPrimaryContainer,
    onPrimaryContainer = IndigoOnPrimaryContainer,
    secondary = SaffronSecondary,
    onSecondary = Color.White,
    secondaryContainer = SaffronSecondaryContainer,
    onSecondaryContainer = SaffronOnSecondaryContainer,
    tertiary = HostelTeal,
    onTertiary = Color.White,
    tertiaryContainer = HostelTealContainer,
    onTertiaryContainer = HostelOnTealContainer,
    background = IvoryBackground,
    onBackground = CharcoalInk,
    surface = WarmSurface,
    onSurface = CharcoalInk,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = MutedSlate,
    outline = WarmOutline,
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerRedBg,
    onErrorContainer = DangerRed
)

private val DarkColorScheme = darkColorScheme(
    primary = IndigoDarkPrimary,
    onPrimary = Color(0xFF091B33),
    primaryContainer = IndigoDarkPrimaryContainer,
    onPrimaryContainer = Color(0xFFD6E4F7),
    secondary = SaffronDarkSecondary,
    onSecondary = Color(0xFF3A2200),
    secondaryContainer = SaffronDarkContainer,
    onSecondaryContainer = Color(0xFFFEF3C7),
    tertiary = Color(0xFF5EEAD4),
    onTertiary = Color(0xFF042F2E),
    tertiaryContainer = Color(0xFF115E59),
    onTertiaryContainer = Color(0xFFCCFBF1),
    background = SlateDarkBackground,
    onBackground = DarkInk,
    surface = SlateDarkSurface,
    onSurface = DarkInk,
    surfaceVariant = SlateDarkSurfaceVariant,
    onSurfaceVariant = DarkMuted,
    outline = SlateDarkOutline,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun VidyaSetuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isHindi: Boolean = false,
    largeText: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val typography = buildAppTypography(isHindi = isHindi, largeText = largeText)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = AppShapes,
        content = content
    )
}
