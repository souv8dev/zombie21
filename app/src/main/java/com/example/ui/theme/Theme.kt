package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val GhostsColorScheme = darkColorScheme(
    primary = ToxicEmerald,
    onPrimary = ObsidianBg,
    primaryContainer = ToxicEmeraldDim,
    onPrimaryContainer = GhostWhite,
    secondary = BrassAmber,
    onSecondary = ObsidianBg,
    secondaryContainer = TacticalSurfaceVariant,
    onSecondaryContainer = BrassAmber,
    tertiary = BloodCrimson,
    onTertiary = GhostWhite,
    tertiaryContainer = BloodCrimsonDark,
    onTertiaryContainer = GhostWhite,
    background = ObsidianBg,
    onBackground = SteelText,
    surface = TacticalSurface,
    onSurface = SteelText,
    surfaceVariant = TacticalSurfaceVariant,
    onSurfaceVariant = MutedSteel,
    outline = TacticalBorder,
    error = BloodCrimson,
    onError = GhostWhite
)

private val GhostsShapes = Shapes(
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp)
)

@Composable
fun GhostsZombiesTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = GhostsColorScheme,
        typography = GhostsTypography,
        shapes = GhostsShapes,
        content = content
    )
}
