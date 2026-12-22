package com.rgassistant.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object RGColors {
    val Background = Color(0xFF0A0E14)
    val Surface = Color(0xFF121821)
    val SurfaceElevated = Color(0xFF17202D)
    val Border = Color(0xFF232E3E)
    val TextPrimary = Color(0xFFE6EDF3)
    val TextSecondary = Color(0xFF93A1B5)
    val AccentBlue = Color(0xFF3B82F6)
    val StatusGreen = Color(0xFF16A34A)
    val StatusAmber = Color(0xFFD97706)
    val StatusRed = Color(0xFFDC2626)
}

private val RGDarkColorScheme = darkColorScheme(
    primary = RGColors.AccentBlue,
    onPrimary = Color.White,
    background = RGColors.Background,
    onBackground = RGColors.TextPrimary,
    surface = RGColors.Surface,
    onSurface = RGColors.TextPrimary,
    surfaceVariant = RGColors.SurfaceElevated,
    onSurfaceVariant = RGColors.TextSecondary,
    outline = RGColors.Border,
    error = RGColors.StatusRed,
    onError = Color.White
)

private val RGTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        color = RGColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = RGColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = RGColors.TextPrimary
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 18.sp,
        color = RGColors.TextSecondary
    )
)

@Composable
fun RGAssistantTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RGDarkColorScheme,
        typography = RGTypography,
        content = content
    )
}
