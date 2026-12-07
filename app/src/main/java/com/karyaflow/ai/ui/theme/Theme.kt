package com.karyaflow.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Dark Studio Pro Palette
val ObsidianBg = Color(0xFF0B0F19)
val SlateNavy = Color(0xFF131A2B)
val CardBorder = Color(0xFF232D45)
val ElevatedIndigo = Color(0xFF1B2540)
val ElectricIndigo = Color(0xFF6366F1)
val CyanGlow = Color(0xFF06B6D4)
val CrispWhite = Color(0xFFF8FAFC)
val CoolGray = Color(0xFF94A3B8)
val StudioEmerald = Color(0xFF10B981)
val StudioAmber = Color(0xFFF59E0B)
val StudioRed = Color(0xFFEF4444)
val StudioInputBg = Color(0xFF0E1422)
val StudioMutedSurface = Color(0xFF1A233A)

// Semantic aliases aligned to Dark Studio Pro
val SoftLightGray = ObsidianBg
val PureWhite = SlateNavy
val DarkText = CrispWhite
val MutedText = CoolGray
val GrayBadge = StudioMutedSurface
val NavyPrimary = ElectricIndigo
val AmberGold = StudioAmber
val SubtleBorder = CardBorder
val EmeraldSuccess = StudioEmerald
val RedAlert = StudioRed

private val KaryaFlowDarkColorScheme = darkColorScheme(
    primary = ElectricIndigo,
    onPrimary = CrispWhite,
    primaryContainer = ElevatedIndigo,
    onPrimaryContainer = CrispWhite,
    secondary = CyanGlow,
    onSecondary = ObsidianBg,
    secondaryContainer = StudioMutedSurface,
    onSecondaryContainer = CrispWhite,
    tertiary = StudioAmber,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = CrispWhite,
    surface = SlateNavy,
    onSurface = CrispWhite,
    surfaceVariant = ElevatedIndigo,
    onSurfaceVariant = CoolGray,
    outline = CardBorder,
    outlineVariant = CardBorder,
    error = StudioRed,
    onError = CrispWhite
)

private val KaryaFlowTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.4).sp,
        color = CrispWhite
    ),
    titleLarge = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
        color = CrispWhite
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.15).sp,
        color = CrispWhite
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal,
        color = CrispWhite
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal,
        color = CoolGray
    ),
    labelMedium = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.4.sp,
        color = CoolGray
    ),
    labelSmall = TextStyle(
        fontSize = 10.sp,
        lineHeight = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.5.sp,
        color = CoolGray
    )
)

@Composable
fun studioTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = CrispWhite,
    unfocusedTextColor = CrispWhite,
    focusedContainerColor = StudioInputBg,
    unfocusedContainerColor = StudioInputBg,
    focusedBorderColor = ElectricIndigo,
    unfocusedBorderColor = CardBorder,
    focusedLabelColor = CyanGlow,
    unfocusedLabelColor = CoolGray,
    focusedPlaceholderColor = CoolGray.copy(alpha = 0.65f),
    unfocusedPlaceholderColor = CoolGray.copy(alpha = 0.65f),
    cursorColor = CyanGlow
)

@Composable
fun KaryaFlowTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KaryaFlowDarkColorScheme,
        typography = KaryaFlowTypography,
        content = content
    )
}
