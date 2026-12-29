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
    primary = NavyPrimary,
    onPrimary = Color.White,
    primaryContainer = NavyContainer,
    onPrimaryContainer = OnNavyContainer,
    secondary = GoldAccent,
    onSecondary = Color.White,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = OnGoldContainer,
    tertiary = SlateTertiary,
    onTertiary = Color.White,
    tertiaryContainer = SlateContainer,
    onTertiaryContainer = OnSlateContainer,
    background = SurfaceAlabaster,
    onBackground = InkPrimary,
    surface = SurfacePure,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = InkSecondary,
    outline = OutlineStrong,
    outlineVariant = OutlineSubtle,
    error = StatusCrimson,
    onError = Color.White,
    errorContainer = StatusCrimsonBg,
    onErrorContainer = StatusCrimson
)

private val DarkColorScheme = darkColorScheme(
    primary = GoldAccentLight,
    onPrimary = NavyPrimary,
    primaryContainer = NavyPrimaryLight,
    onPrimaryContainer = Color.White,
    secondary = GoldAccentLight,
    onSecondary = NavyPrimary,
    secondaryContainer = Color(0xFF3A2E0A),
    onSecondaryContainer = Color(0xFFFFE599),
    tertiary = Color(0xFF7CB8C8),
    onTertiary = DarkBackground,
    tertiaryContainer = Color(0xFF173D47),
    onTertiaryContainer = Color(0xFFD5F1F8),
    background = DarkBackground,
    onBackground = DarkInkPrimary,
    surface = DarkSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkSecondary,
    outline = DarkOutline,
    outlineVariant = Color(0xFF1E3454),
    error = Color(0xFFF87171),
    onError = DarkBackground,
    errorContainer = Color(0xFF451212),
    onErrorContainer = Color(0xFFFECACA)
)

val SeagullShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SeagullFinanceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = SeagullShapes,
        content = content
    )
}
