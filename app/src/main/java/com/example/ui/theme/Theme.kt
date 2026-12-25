package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PitchDarkColorScheme = darkColorScheme(
    primary = BrassGold,
    onPrimary = OnBrassGold,
    primaryContainer = BrassGoldDark,
    onPrimaryContainer = IvoryChalk,
    secondary = PitchEmerald,
    onSecondary = IvoryChalk,
    secondaryContainer = PitchEmeraldDark,
    onSecondaryContainer = IvoryChalk,
    tertiary = HomeCrimson,
    onTertiary = IvoryChalk,
    tertiaryContainer = HomeCrimsonDark,
    onTertiaryContainer = IvoryChalk,
    background = ObsidianSlate,
    onBackground = IvoryChalk,
    surface = CharcoalPanel,
    onSurface = IvoryChalk,
    surfaceVariant = CharcoalSurface,
    onSurfaceVariant = MutedSage,
    surfaceContainerLowest = ObsidianSlate,
    surfaceContainerLow = CharcoalPanel,
    surfaceContainer = CharcoalSurface,
    surfaceContainerHigh = CharcoalSurfaceHigh,
    surfaceContainerHighest = DeepForest,
    outline = HairlineBorder,
    outlineVariant = DeepForest,
    error = DangerCoral,
    onError = ObsidianSlate
)

val PitchShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun Pitch3DTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PitchDarkColorScheme,
        typography = PitchTypography,
        shapes = PitchShapes,
        content = content
    )
}
