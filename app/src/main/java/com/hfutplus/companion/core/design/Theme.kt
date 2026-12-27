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

val Orange = Color(0xFFFF9F0A)
val OrangeSoft = Color(0xFFFFF2DC)
val Green = Color(0xFF34C759)
val GreenSoft = Color(0xFFE5F8EA)
val Blue = Color(0xFF345DD5)
val BlueSoft = Color(0xFFE6EEFF)
val Pink = Color(0xFFE36A98)
val PinkSoft = Color(0xFFFCE4EF)
val Purple = Color(0xFF7A5AF8)
val PurpleSoft = Color(0xFFEEE8FF)
val Cream = Color(0xFFF4F6FB)
val Ink = Color(0xFF172443)
val MutedInk = Color(0xFF536580)

private val LightColors = lightColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    primaryContainer = BlueSoft,
    onPrimaryContainer = Color(0xFF10205A),
    secondary = Green,
    onSecondary = Color.White,
    secondaryContainer = GreenSoft,
    onSecondaryContainer = Color(0xFF0B3D18),
    tertiary = Orange,
    onTertiary = Color.White,
    tertiaryContainer = OrangeSoft,
    onTertiaryContainer = Color(0xFF4A2414),
    background = Cream,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEDF1F8),
    onSurfaceVariant = MutedInk,
    outline = Color(0xFFE7ECF4),
    outlineVariant = Color(0xFFE7ECF4),
    error = Color(0xFFFF3B30),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF91B4FF),
    onPrimary = Color(0xFF0B1D4A),
    primaryContainer = Color(0xFF24355C),
    onPrimaryContainer = Color(0xFFDDE7FF),
    secondary = Color(0xFF30D158),
    onSecondary = Color(0xFF063D16),
    tertiary = Color(0xFFFFB340),
    onTertiary = Color(0xFF4A2414),
    background = Color(0xFF101521),
    onBackground = Color(0xFFF3F6FF),
    surface = Color(0xFF1B2232),
    onSurface = Color(0xFFF3F6FF),
    surfaceVariant = Color(0xFF252E41),
    onSurfaceVariant = Color(0xFFA3AFC7),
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
            listOf(Color(0xFF1A2233), MaterialTheme.colorScheme.background)
        } else {
            listOf(OrangeSoft, Cream)
        },
    )
}
