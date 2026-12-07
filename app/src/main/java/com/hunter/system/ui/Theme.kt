package com.hunter.system.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object HunterColors {
    val Bg = Color(0xFF05070D)
    val Panel = Color(0xFF0B1220)
    val PanelHi = Color(0xFF14213D)
    val Neon = Color(0xFF00D4FF)
    val Violet = Color(0xFF8B5CFF)
    val Danger = Color(0xFFFF3B5C)
    val Gold = Color(0xFFFFC857)
    val Green = Color(0xFF30E3A2)
    val Ember = Color(0xFFFF8A3D)
    val Dim = Color(0xFF8FA3BF)
    val Text = Color(0xFFE6F1FF)
}

/** Each hunter rank has its own colour, like the gate colours. */
fun rankColor(rank: String): Color = when {
    rank.startsWith("E") -> Color(0xFF9DB4D6)
    rank.startsWith("D") -> HunterColors.Green
    rank.startsWith("C") -> HunterColors.Neon
    rank.startsWith("B") -> HunterColors.Violet
    rank.startsWith("A") -> HunterColors.Ember
    rank.startsWith("S") -> HunterColors.Danger
    else -> HunterColors.Gold
}

private val scheme = darkColorScheme(
    primary = HunterColors.Neon,
    secondary = HunterColors.Violet,
    background = HunterColors.Bg,
    surface = HunterColors.Panel,
    onPrimary = HunterColors.Bg,
    onBackground = HunterColors.Text,
    onSurface = HunterColors.Text,
    error = HunterColors.Danger
)

private val mono = FontFamily.Monospace
private val sans = FontFamily.SansSerif

private val typography = Typography(
    headlineMedium = TextStyle(fontFamily = sans, fontWeight = FontWeight.Black, fontSize = 30.sp, letterSpacing = 3.sp),
    titleLarge = TextStyle(fontFamily = sans, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, letterSpacing = 1.sp),
    titleMedium = TextStyle(fontFamily = sans, fontWeight = FontWeight.Bold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontFamily = sans, fontSize = 15.sp),
    bodyMedium = TextStyle(fontFamily = sans, fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 1.5.sp),
    labelSmall = TextStyle(fontFamily = mono, fontSize = 11.sp, letterSpacing = 1.sp)
)

@Composable
fun HunterTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}
