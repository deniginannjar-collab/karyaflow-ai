package com.karyaflow.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val SoftLightGray = Color(0xFFF3F4F6)
val PureWhite = Color(0xFFFFFFFF)
val DarkText = Color(0xFF111827)
val MutedText = Color(0xFF6B7280)
val GrayBadge = Color(0xFFE5E7EB)
val NavyPrimary = Color(0xFF0A2558)
val AmberGold = Color(0xFFF59E0B)
val SubtleBorder = Color(0xFFE5E7EB)
val EmeraldSuccess = Color(0xFF059669)
val RedAlert = Color(0xFFDC2626)

private val KaryaFlowColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = PureWhite,
    secondary = AmberGold,
    onSecondary = DarkText,
    background = SoftLightGray,
    onBackground = DarkText,
    surface = PureWhite,
    onSurface = DarkText,
    surfaceVariant = GrayBadge,
    onSurfaceVariant = MutedText,
    outline = SubtleBorder
)

@Composable
fun KaryaFlowTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KaryaFlowColorScheme,
        content = content
    )
}
