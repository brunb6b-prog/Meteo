package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ColorSurfaceVariant = Color(0xFF151F30)

private val AtmosColorScheme = darkColorScheme(
    primary = AtmosIceAccent,
    onPrimary = AtmosObsidian,
    primaryContainer = AtmosDeepSlate,
    onPrimaryContainer = AtmosFrostWhite,
    secondary = AtmosSolarGold,
    onSecondary = AtmosObsidian,
    tertiary = AtmosSafeMint,
    onTertiary = AtmosObsidian,
    background = AtmosObsidian,
    onBackground = AtmosFrostWhite,
    surface = AtmosDeepSlate,
    onSurface = AtmosFrostWhite,
    surfaceVariant = ColorSurfaceVariant,
    onSurfaceVariant = AtmosFrostSecondary,
    error = AtmosAlertCoral,
    onError = AtmosObsidian,
    outline = AtmosGlassBorderBright,
    outlineVariant = AtmosGlassBorderSubtle
)

val AtmosShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun AtmosTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AtmosColorScheme,
        typography = AtmosTypography,
        shapes = AtmosShapes,
        content = content
    )
}
