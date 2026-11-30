package com.qlic.mobile.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val QlicLightColorScheme = lightColorScheme(
    primary = QlicPrimary,
    onPrimary = QlicOnPrimary,
    background = QlicBackground,
    onBackground = QlicTextPrimary,
    surface = QlicSurface,
    onSurface = QlicTextPrimary,
    surfaceVariant = QlicSurfaceVariant,
    onSurfaceVariant = QlicTextSecondary,
    outline = QlicOutline,
    outlineVariant = QlicDivider,
    primaryContainer = QlicPrimarySoft,
    onPrimaryContainer = QlicPrimaryDark,
    secondaryContainer = QlicPrimarySoft,
    onSecondaryContainer = QlicPrimaryDark,
    surfaceContainerHigh = QlicSurface,
    surfaceContainerHighest = QlicSurface,
    error = QlicError,
)

private val QlicShapes = Shapes(
    small = RoundedCornerShape(9.dp),
    medium = RoundedCornerShape(QlicCardRadius),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun QlicTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = QlicLightColorScheme,
        typography = QlicTypography,
        shapes = QlicShapes,
        content = content,
    )
}
