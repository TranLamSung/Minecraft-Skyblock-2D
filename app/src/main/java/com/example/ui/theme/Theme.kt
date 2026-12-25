package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val SkyblockColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = SlateNight,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = TextLight,
    secondary = AmberAccent,
    onSecondary = SlateNight,
    tertiary = SkyBlue,
    onTertiary = SlateNight,
    background = SlateNight,
    onBackground = TextLight,
    surface = SlateSurface,
    onSurface = TextLight,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextMuted,
    outline = SlateBorder,
    error = HeartRed,
    onError = TextLight,
)

private val SkyblockShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(16.dp),
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = SkyblockColorScheme,
        typography = Typography,
        shapes = SkyblockShapes,
        content = content,
    )
}
