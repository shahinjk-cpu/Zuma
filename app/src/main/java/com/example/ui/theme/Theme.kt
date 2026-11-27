package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TempleDarkColorScheme = darkColorScheme(
    primary = TempleGold,
    onPrimary = JungleNight,
    primaryContainer = TempleGoldDark,
    onPrimaryContainer = IvoryText,
    secondary = VividEmerald,
    onSecondary = JungleNight,
    secondaryContainer = EmeraldDeep,
    onSecondaryContainer = IvoryText,
    tertiary = BrightTurquoise,
    onTertiary = JungleNight,
    background = JungleDeep,
    onBackground = IvoryText,
    surface = TempleStone,
    onSurface = IvoryText,
    surfaceVariant = TempleStoneElevated,
    onSurfaceVariant = ParchmentMuted,
    outline = TempleMossBorder,
    error = RadiantRuby,
    onError = IvoryText
)

val TempleShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ZumaTempleTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TempleDarkColorScheme,
        typography = Typography,
        shapes = TempleShapes,
        content = content
    )
}
