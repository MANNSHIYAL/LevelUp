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
    val PanelHi = Color(0xFF0F1B33)
    val Neon = Color(0xFF00D4FF)
    val Violet = Color(0xFF7C4DFF)
    val Danger = Color(0xFFFF3B5C)
    val Gold = Color(0xFFFFC857)
    val Green = Color(0xFF30E3A2)
    val Dim = Color(0xFF8FA3BF)
    val Text = Color(0xFFE6F1FF)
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

private val typography = Typography(
    headlineMedium = TextStyle(fontFamily = mono, fontWeight = FontWeight.Black, fontSize = 28.sp, letterSpacing = 2.sp),
    titleLarge = TextStyle(fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 20.sp, letterSpacing = 1.sp),
    titleMedium = TextStyle(fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontFamily = mono, fontSize = 14.sp),
    bodyMedium = TextStyle(fontFamily = mono, fontSize = 13.sp),
    labelLarge = TextStyle(fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 1.5.sp),
    labelSmall = TextStyle(fontFamily = mono, fontSize = 11.sp, letterSpacing = 1.sp)
)

@Composable
fun HunterTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}
