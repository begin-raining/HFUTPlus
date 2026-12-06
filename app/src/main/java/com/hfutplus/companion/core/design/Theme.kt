package com.hfutplus.companion.core.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Orange = Color(0xFFE9824F)
val OrangeSoft = Color(0xFFFFE6D8)
val Green = Color(0xFF6FAE7B)
val GreenSoft = Color(0xFFDDEFDF)
val Blue = Color(0xFF5B9BD5)
val BlueSoft = Color(0xFFDDECF8)
val Pink = Color(0xFFDE8B93)
val PinkSoft = Color(0xFFF8E0E2)
val Purple = Color(0xFF9A86C4)
val PurpleSoft = Color(0xFFEBE4F6)
val Cream = Color(0xFFFBF9F4)
val Ink = Color(0xFF2C2A26)
val MutedInk = Color(0xFF7A756B)

private val LightColors = lightColorScheme(
    primary = Orange,
    onPrimary = Color.White,
    primaryContainer = OrangeSoft,
    onPrimaryContainer = Color(0xFF4A2414),
    secondary = Green,
    onSecondary = Color.White,
    secondaryContainer = GreenSoft,
    onSecondaryContainer = Color(0xFF18351F),
    tertiary = Blue,
    onTertiary = Color.White,
    tertiaryContainer = BlueSoft,
    onTertiaryContainer = Color(0xFF10324C),
    background = Cream,
    onBackground = Ink,
    surface = Color(0xFFFFFDF8),
    onSurface = Ink,
    surfaceVariant = Color(0xFFF1EEE6),
    onSurfaceVariant = MutedInk,
    outline = Color(0xFFD8D2C4),
    outlineVariant = Color(0xFFE9E4D9),
    error = Color(0xFFBA1A1A),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB68E),
    onPrimary = Color(0xFF4A2414),
    primaryContainer = Color(0xFF6B3A24),
    onPrimaryContainer = Color(0xFFFFDBCA),
    secondary = Color(0xFF9ED3A8),
    onSecondary = Color(0xFF11351B),
    tertiary = Color(0xFF9CCBF2),
    onTertiary = Color(0xFF0A304A),
    background = Color(0xFF171614),
    onBackground = Color(0xFFEDE8DE),
    surface = Color(0xFF1E1D1A),
    onSurface = Color(0xFFEDE8DE),
    surfaceVariant = Color(0xFF2A2824),
    onSurfaceVariant = Color(0xFFCFC8BB),
)

private val AppTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 38.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 21.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp,
    ),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun HFUTPlusTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}

/**
 * 顶部渐变的“纸张感”背景。浅色模式保留小程序的暖橙，深色模式使用
 * 深棕到背景色，避免出现“浅色渐变 + 浅色文字”的低对比度 bug。
 */
@Composable
fun headerBrush(): Brush {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return Brush.verticalGradient(
        if (isDark) {
            listOf(Color(0xFF2A1D16), MaterialTheme.colorScheme.background)
        } else {
            listOf(OrangeSoft, Cream)
        },
    )
}
