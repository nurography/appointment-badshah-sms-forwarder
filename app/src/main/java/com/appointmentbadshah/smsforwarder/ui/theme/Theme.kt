package com.appointmentbadshah.smsforwarder.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object ObsidianPalette {
    val Background = Color(0xFF0A0E17)
    val Surface = Color(0xFF121826)
    val SurfaceElevated = Color(0xFF1A2336)
    val Border = Color(0xFF24324A)

    val SkyNeon = Color(0xFF38BDF8)
    val CyanNeon = Color(0xFF06B6D4)
    val EmeraldNeon = Color(0xFF10B981)
    val AmberNeon = Color(0xFFF59E0B)
    val RoseNeon = Color(0xFFF43F5E)

    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

private val ObsidianDarkColorScheme = darkColorScheme(
    primary = ObsidianPalette.SkyNeon,
    onPrimary = Color(0xFF04131E),
    primaryContainer = Color(0xFF0E2A3F),
    onPrimaryContainer = ObsidianPalette.SkyNeon,
    secondary = ObsidianPalette.CyanNeon,
    onSecondary = Color(0xFF03171C),
    secondaryContainer = Color(0xFF0B2C35),
    onSecondaryContainer = ObsidianPalette.CyanNeon,
    tertiary = ObsidianPalette.EmeraldNeon,
    onTertiary = Color(0xFF031D15),
    background = ObsidianPalette.Background,
    onBackground = ObsidianPalette.TextPrimary,
    surface = ObsidianPalette.Surface,
    onSurface = ObsidianPalette.TextPrimary,
    surfaceVariant = ObsidianPalette.SurfaceElevated,
    onSurfaceVariant = ObsidianPalette.TextSecondary,
    outline = ObsidianPalette.Border,
    error = ObsidianPalette.RoseNeon,
    onError = Color(0xFF29060E)
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun AppointmentBadshahTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ObsidianDarkColorScheme,
        typography = AppTypography,
        content = content
    )
}
