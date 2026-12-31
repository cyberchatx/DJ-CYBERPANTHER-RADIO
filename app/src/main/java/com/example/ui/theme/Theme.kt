package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CyberDarkColorScheme = darkColorScheme(
    primary = CyberCyan,
    onPrimary = CyberBg,
    primaryContainer = CyberCyanContainer,
    onPrimaryContainer = CyberCyanSoft,
    secondary = CyberMagenta,
    onSecondary = CyberBg,
    secondaryContainer = CyberMagentaContainer,
    onSecondaryContainer = CyberMagentaSoft,
    tertiary = CyberAmber,
    onTertiary = CyberBg,
    tertiaryContainer = CyberAmberContainer,
    onTertiaryContainer = CyberAmber,
    background = CyberBg,
    onBackground = CyberTextPrimary,
    surface = CyberSurface,
    onSurface = CyberTextPrimary,
    surfaceVariant = CyberSurfaceVariant,
    onSurfaceVariant = CyberTextSecondary,
    surfaceContainerLowest = CyberBg,
    surfaceContainerLow = CyberSurface,
    surfaceContainer = CyberSurfaceVariant,
    surfaceContainerHigh = CyberSurfaceElevated,
    surfaceContainerHighest = CyberOutlineSubtle,
    outline = CyberOutline,
    outlineVariant = CyberOutlineSubtle,
    error = CyberRed,
    onError = CyberTextPrimary,
    errorContainer = CyberRedContainer,
    onErrorContainer = CyberRed,
)

private val CyberShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CyberpantherRadioTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = CyberDarkColorScheme,
        typography = Typography,
        shapes = CyberShapes,
        content = content,
    )
}
