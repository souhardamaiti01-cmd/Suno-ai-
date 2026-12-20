package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorMixHighest = androidx.compose.ui.graphics.Color(0xFF2C2C3C)

private val SonoraDarkColorScheme = darkColorScheme(
    primary = SunsetCoral,
    onPrimary = ObsidianBackground,
    primaryContainer = SunsetAmber.copy(alpha = 0.2f),
    onPrimaryContainer = SunsetAmber,
    secondary = ElectricRose,
    onSecondary = TextPrimary,
    secondaryContainer = ElectricRose.copy(alpha = 0.18f),
    onSecondaryContainer = ElectricRose,
    tertiary = NeonTeal,
    onTertiary = ObsidianBackground,
    tertiaryContainer = NeonTeal.copy(alpha = 0.16f),
    onTertiaryContainer = NeonTeal,
    background = ObsidianBackground,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceVariant,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ColorMixHighest,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder.copy(alpha = 0.5f),
    error = ErrorCoral,
    onError = ObsidianBackground,
)

private val SonoraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SonoraTheme(
    content: @Composable () -> Unit,
) {
    // Sonora uses an intentional flagship dark music-studio aesthetic across all devices
    MaterialTheme(
        colorScheme = SonoraDarkColorScheme,
        typography = AppTypography,
        shapes = SonoraShapes,
        content = content,
    )
}
