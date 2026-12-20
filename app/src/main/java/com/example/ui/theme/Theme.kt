package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DominoColorScheme = darkColorScheme(
    primary = BrassGold,
    onPrimary = OnBrass,
    primaryContainer = TeakMid,
    onPrimaryContainer = BrassGoldBright,
    secondary = EmeraldPositive,
    onSecondary = FeltDeep,
    secondaryContainer = FeltCardHigh,
    onSecondaryContainer = CreamText,
    tertiary = AmberWarn,
    onTertiary = OnBrass,
    background = FeltDeep,
    onBackground = CreamText,
    surface = FeltSurface,
    onSurface = CreamText,
    surfaceVariant = FeltCard,
    onSurfaceVariant = CreamMuted,
    outline = SeatOutlineIdle,
    outlineVariant = DividerSubtle,
    error = CoralAlert,
    onError = FeltDeep,
)

private val DominoShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun DominoGapleTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = DominoColorScheme,
        typography = Typography,
        shapes = DominoShapes,
        content = content,
    )
}
