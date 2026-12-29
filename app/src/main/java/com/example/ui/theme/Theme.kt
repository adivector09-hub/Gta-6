package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ViceDarkColorScheme = darkColorScheme(
    primary = ViceMagenta,
    onPrimary = TextPrimary,
    primaryContainer = ViceSurfaceHigh,
    onPrimaryContainer = ViceSunsetGold,
    secondary = ViceCyan,
    onSecondary = ViceVoid,
    secondaryContainer = ViceSurface,
    onSecondaryContainer = ViceCyan,
    tertiary = ViceSunsetGold,
    onTertiary = ViceVoid,
    background = ViceVoid,
    onBackground = TextPrimary,
    surface = ViceMidnight,
    onSurface = TextPrimary,
    surfaceVariant = ViceSurface,
    onSurfaceVariant = TextSecondary,
    error = ViceRedAlert,
    onError = TextPrimary,
    outline = OutlineSubtle
)

val ViceShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ViceHorizonTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ViceDarkColorScheme,
        typography = ViceTypography,
        shapes = ViceShapes,
        content = content
    )
}
