package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class VelaExtraColors(
    val border: Color = HairlineBorder,
    val borderSubtle: Color = HairlineSubtle,
    val coral: Color = CoralAmber,
    val coralContainer: Color = CoralContainer,
    val violet: Color = ElectricViolet,
    val violetContainer: Color = VioletContainer,
    val offline: Color = OfflineMint,
    val offlineContainer: Color = OfflineContainer,
    val surfaceElevated: Color = CarbonElevated,
    val textTertiary: Color = TextTertiary,
)

val LocalVelaColors = staticCompositionLocalOf { VelaExtraColors() }

private val VelaDarkColorScheme = darkColorScheme(
    primary = CyanPulse,
    onPrimary = OnAccentDark,
    primaryContainer = CyanContainer,
    onPrimaryContainer = CyanPulse,
    secondary = CoralAmber,
    onSecondary = OnAccentDark,
    secondaryContainer = CoralContainer,
    onSecondaryContainer = CoralAmber,
    tertiary = ElectricViolet,
    onTertiary = Color.White,
    tertiaryContainer = VioletContainer,
    onTertiaryContainer = ElectricViolet,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = MidnightSlate,
    onSurface = TextPrimary,
    surfaceVariant = CarbonSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = MidnightSlate,
    surfaceContainer = CarbonSurface,
    surfaceContainerHigh = CarbonElevated,
    surfaceContainerHighest = Color(0xFF232B3D),
    outline = HairlineBorder,
    outlineVariant = HairlineSubtle,
    error = ErrorRose,
    onError = Color(0xFF280509),
    errorContainer = ErrorContainerDark,
    onErrorContainer = ErrorRose
)

val VelaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VelaStudioTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalVelaColors provides VelaExtraColors()) {
        MaterialTheme(
            colorScheme = VelaDarkColorScheme,
            typography = Typography,
            shapes = VelaShapes,
            content = content
        )
    }
}
