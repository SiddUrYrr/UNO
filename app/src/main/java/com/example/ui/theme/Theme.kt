package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val UnoDarkColorScheme = darkColorScheme(
    primary = UnoBlue,
    onPrimary = TextPrimary,
    primaryContainer = NavySurfaceElevated,
    onPrimaryContainer = TextPrimary,
    secondary = UnoYellow,
    onSecondary = NavyVoid,
    secondaryContainer = ColorTokens.YellowContainer,
    onSecondaryContainer = UnoYellow,
    tertiary = UnoGreen,
    onTertiary = NavyVoid,
    background = NavyBackground,
    onBackground = TextPrimary,
    surface = NavySurface,
    onSurface = TextPrimary,
    surfaceVariant = NavySurfaceHigh,
    onSurfaceVariant = TextSecondary,
    outline = NavyStroke,
    outlineVariant = NavyStrokeSoft,
    error = UnoRed,
    onError = TextPrimary,
)

private object ColorTokens {
    val YellowContainer = androidx.compose.ui.graphics.Color(0xFF3A2F0D)
}

val UnoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun UnoMobileTheme(
    content: @Composable () -> Unit,
) {
    // Intentionally locked to the signature dark navy gaming aesthetic with vivid UNO accents
    MaterialTheme(
        colorScheme = UnoDarkColorScheme,
        typography = UnoTypography,
        shapes = UnoShapes,
        content = content,
    )
}
