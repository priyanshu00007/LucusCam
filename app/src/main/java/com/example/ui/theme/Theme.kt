package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LumenDarkColorScheme = darkColorScheme(
    primary = ShutterGold,
    onPrimary = ObsidianBlack,
    primaryContainer = ShutterGoldDim,
    onPrimaryContainer = IvoryWhite,
    secondary = CyanFocus,
    onSecondary = ObsidianBlack,
    secondaryContainer = SlateContainer,
    onSecondaryContainer = IvoryWhite,
    tertiary = LevelEmerald,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = IvoryWhite,
    surface = CharcoalSurface,
    onSurface = IvoryWhite,
    surfaceVariant = GraphiteElevated,
    onSurfaceVariant = SilverLabel,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = GraphiteElevated,
    surfaceContainerHigh = SlateContainer,
    surfaceContainerHighest = HairlineBorder,
    outline = HairlineBorder,
    outlineVariant = GlassStroke,
    error = RecordRed,
    onError = IvoryWhite,
    errorContainer = RecordRedDim,
    onErrorContainer = IvoryWhite
)

private val LumenShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun LumenCamTheme(
    content: @Composable () -> Unit
) {
    // Camera darkroom UI intentionally uses our high-contrast OLED obsidian theme
    // so colors & exposure perception remain optically accurate under all ambient lighting.
    MaterialTheme(
        colorScheme = LumenDarkColorScheme,
        typography = LumenTypography,
        shapes = LumenShapes,
        content = content
    )
}
