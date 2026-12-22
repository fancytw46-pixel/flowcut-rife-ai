package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FlowCutDarkScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = VoidBlack,
    primaryContainer = ElectricCyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = CobaltBlue,
    onSecondary = TextPrimary,
    secondaryContainer = CobaltContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = SignalEmerald,
    onTertiary = VoidBlack,
    tertiaryContainer = SignalEmeraldContainer,
    onTertiaryContainer = SignalEmerald,
    background = VoidBlack,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = VoidBlack,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = SurfaceElevated,
    surfaceContainerHigh = SurfaceCard,
    surfaceContainerHighest = SurfaceCardHigh,
    outline = HairlineStroke,
    outlineVariant = HairlineStroke,
    error = ErrorCoral,
    onError = VoidBlack,
    errorContainer = ErrorContainer,
    onErrorContainer = ErrorCoral
)

private val FlowCutShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FlowCutTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FlowCutDarkScheme,
        typography = FlowCutTypography,
        shapes = FlowCutShapes,
        content = content
    )
}
