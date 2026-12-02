package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TermuxDarkColorScheme = darkColorScheme(
    primary = MatrixEmerald,
    onPrimary = OnMatrixEmerald,
    primaryContainer = MatrixEmeraldContainer,
    onPrimaryContainer = OnMatrixEmeraldContainer,
    secondary = CyberCyan,
    onSecondary = ObsidianVoid,
    secondaryContainer = CyberCyanContainer,
    onSecondaryContainer = OnCyberCyanContainer,
    tertiary = AmberTip,
    onTertiary = ObsidianVoid,
    tertiaryContainer = AmberTipContainer,
    onTertiaryContainer = OnAmberTipContainer,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = TerminalSurface,
    onSurface = TextPrimary,
    surfaceVariant = TerminalSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = TerminalSurface,
    surfaceContainer = TerminalSurfaceHigh,
    surfaceContainerHigh = TerminalSurfaceVariant,
    outline = TerminalBorder,
    outlineVariant = TerminalBorder.copy(alpha = 0.6f),
    error = ErrorCoral,
    onError = ObsidianVoid,
    errorContainer = ErrorCoralContainer,
    onErrorContainer = OnErrorCoralContainer
)

val TermuxShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun TermuxAidTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TermuxDarkColorScheme,
        typography = AppTypography,
        shapes = TermuxShapes,
        content = content
    )
}
