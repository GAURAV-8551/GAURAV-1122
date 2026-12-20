package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val GmLightColorScheme = lightColorScheme(
    primary = RoyalBlue900,
    onPrimary = PureWhite,
    primaryContainer = RoyalBlue100,
    onPrimaryContainer = RoyalBlue950,
    secondary = Gold600,
    onSecondary = PureWhite,
    secondaryContainer = Gold100,
    onSecondaryContainer = Gold700,
    tertiary = RoyalBlue700,
    onTertiary = PureWhite,
    tertiaryContainer = RoyalBlue50,
    onTertiaryContainer = RoyalBlue900,
    background = OffWhite,
    onBackground = Slate900,
    surface = PureWhite,
    onSurface = Slate900,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate700,
    outline = Slate300,
    outlineVariant = Slate200,
    error = DangerRed,
    onError = PureWhite,
    errorContainer = DangerRedBg,
    onErrorContainer = DangerRed
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun GMEnterprisesTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = GmLightColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
