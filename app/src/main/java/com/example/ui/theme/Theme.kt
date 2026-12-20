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
    primary = BrandRoyalBlue,
    onPrimary = Color.White,
    primaryContainer = BrandRoyalBlueContainer,
    onPrimaryContainer = OnBrandRoyalBlueContainer,
    secondary = BrandOrange,
    onSecondary = Color.White,
    secondaryContainer = BrandOrangeContainer,
    onSecondaryContainer = OnBrandOrangeContainer,
    tertiary = BrandDeepNavy,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE5ECFA),
    onTertiaryContainer = BrandDeepNavy,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = StatusError,
    onError = Color.White,
    errorContainer = StatusErrorContainer,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF8AAEFF),
    onPrimary = Color(0xFF031552),
    primaryContainer = BrandRoyalBlue,
    onPrimaryContainer = BrandRoyalBlueContainer,
    secondary = Color(0xFFFF9652),
    onSecondary = Color(0xFF471800),
    secondaryContainer = BrandOrangeDark,
    onSecondaryContainer = BrandOrangeContainer,
    tertiary = BrandOrangeWarm,
    onTertiary = Color(0xFF3E1800),
    tertiaryContainer = Color(0xFF1A2D6E),
    onTertiaryContainer = BrandRoyalBlueContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = StatusErrorContainer
)

val JYShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun JYWholesaleTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = JYTypography,
        shapes = JYShapes,
        content = content
    )
}
