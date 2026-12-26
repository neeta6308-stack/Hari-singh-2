package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PrismColorScheme = darkColorScheme(
    primary = SolarAmber,
    onPrimary = VoidIndigo,
    primaryContainer = GlassElevated,
    onPrimaryContainer = IvoryInk,
    secondary = SeafoamMint,
    onSecondary = VoidIndigo,
    secondaryContainer = ArenaGlass,
    onSecondaryContainer = SeafoamMint,
    tertiary = CoralSunset,
    onTertiary = VoidIndigo,
    background = VoidIndigo,
    onBackground = IvoryInk,
    surface = DeepSpace,
    onSurface = IvoryInk,
    surfaceVariant = ArenaGlass,
    onSurfaceVariant = MutedMist,
    outline = GlassBorder,
    error = DangerCrimson,
    onError = IvoryInk
)

private val PrismShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun PrismBreakTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PrismColorScheme,
        typography = PrismTypography,
        shapes = PrismShapes,
        content = content
    )
}
