package com.hfutplus.companion.core.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hfutplus.companion.core.model.ThemeAccent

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

/**
 * 一套主题色的完整色阶：主色、深色模式前景、封面渐变起止色与浅色纸张背景。
 * 这些值来自 HFUTBox 参考配色方案；HFUTPlus 只复用配色事实，用 Compose
 * 的 ColorScheme 重新组织，不共享任何 CSS/JS 实现。
 */
data class ThemePalette(
    val solid: Color,
    val night: Color,
    val start: Color,
    val end: Color,
    val paper: Color,
)

val ThemeAccent.palette: ThemePalette
    get() = when (this) {
        ThemeAccent.SKY -> ThemePalette(
            solid = Color(0xFF225BCC),
            night = Color(0xFF97BAFF),
            start = Color(0xFF2246B3),
            end = Color(0xFF398BF5),
            paper = Color(0xFFF2F6FC),
        )
        ThemeAccent.JADE -> ThemePalette(
            solid = Color(0xFF08735F),
            night = Color(0xFF65DCCA),
            start = Color(0xFF075950),
            end = Color(0xFF159885),
            paper = Color(0xFFEFF7F5),
        )
        ThemeAccent.OCEAN -> ThemePalette(
            solid = Color(0xFF02678D),
            night = Color(0xFF78D9FF),
            start = Color(0xFF0C496D),
            end = Color(0xFF0C9CB1),
            paper = Color(0xFFEFF6FA),
        )
        ThemeAccent.IRIS -> ThemePalette(
            solid = Color(0xFF6944C4),
            night = Color(0xFFC6AAFF),
            start = Color(0xFF4E319F),
            end = Color(0xFF9371ED),
            paper = Color(0xFFF6F3FC),
        )
        ThemeAccent.ROSE -> ThemePalette(
            solid = Color(0xFFB03465),
            night = Color(0xFFFF9DC1),
            start = Color(0xFF8F255E),
            end = Color(0xFFE56789),
            paper = Color(0xFFFCF3F6),
        )
        ThemeAccent.SUNSET -> ThemePalette(
            solid = Color(0xFFAB4415),
            night = Color(0xFFFFB486),
            start = Color(0xFF99351E),
            end = Color(0xFFED8742),
            paper = Color(0xFFFCF5EF),
        )
    }

val LocalThemePalette = staticCompositionLocalOf { ThemeAccent.SKY.palette }

/** 解析倒数日等本地保存的 #RRGGBB；格式异常时回退到默认主色。 */
fun parseHexColor(hex: String, fallback: Color = Blue): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(fallback)

private fun lightColors(accent: ThemeAccent): ColorScheme {
    val palette = accent.palette
    return lightColorScheme(
        primary = palette.solid,
        onPrimary = Color.White,
        primaryContainer = lerp(Color.White, palette.solid, 0.11f),
        onPrimaryContainer = palette.start,
        secondary = Green,
        onSecondary = Color.White,
        secondaryContainer = GreenSoft,
        onSecondaryContainer = Color(0xFF0B3D18),
        tertiary = Orange,
        onTertiary = Color.White,
        tertiaryContainer = OrangeSoft,
        onTertiaryContainer = Color(0xFF4A2414),
        background = palette.paper,
        onBackground = Ink,
        surface = Color.White,
        onSurface = Ink,
        surfaceVariant = lerp(Color.White, palette.solid, 0.08f),
        onSurfaceVariant = MutedInk,
        outline = Color(0xFFE7ECF4),
        outlineVariant = Color(0xFFE7ECF4),
        error = Color(0xFFFF3B30),
    )
}

private fun darkColors(accent: ThemeAccent): ColorScheme {
    val palette = accent.palette
    val background = Color(0xFF101622)
    val surface = lerp(Color(0xFF1B2431), palette.start, 0.06f)
    return darkColorScheme(
        primary = palette.night,
        onPrimary = lerp(palette.start, Color.Black, 0.55f),
        primaryContainer = lerp(surface, palette.night, 0.18f),
        onPrimaryContainer = palette.night,
        secondary = Color(0xFF30D158),
        onSecondary = Color(0xFF063D16),
        tertiary = Color(0xFFFFB340),
        onTertiary = Color(0xFF4A2414),
        background = background,
        onBackground = Color(0xFFF3F6FF),
        surface = surface,
        onSurface = Color(0xFFF3F6FF),
        surfaceVariant = lerp(surface, palette.night, 0.10f),
        onSurfaceVariant = Color(0xFFA3AFC7),
        outline = Color(0xFF313B50),
        outlineVariant = Color(0xFF313B50),
    )
}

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
    accent: ThemeAccent = ThemeAccent.SKY,
    content: @Composable () -> Unit,
) {
    val palette = accent.palette
    val colorScheme = remember(darkTheme, accent) {
        if (darkTheme) darkColors(accent) else lightColors(accent)
    }
    CompositionLocalProvider(LocalThemePalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

/**
 * 顶部渐变的“纸张感”背景。浅色使用主题色与纸张背景的柔和混合，深色用
 * 同色系夜间主色压暗；页面布局不变，只让顶栏跟随主题色。
 */
@Composable
fun headerBrush(): Brush {
    val background = MaterialTheme.colorScheme.background
    val isDark = background.luminance() < 0.5f
    val top = lerp(background, MaterialTheme.colorScheme.primary, if (isDark) 0.09f else 0.10f)
    return Brush.verticalGradient(listOf(top, background))
}

/** “我的”页机构封面的渐变，使用每套配色自己的起止色。 */
@Composable
fun accentBannerBrush(): Brush {
    val palette = LocalThemePalette.current
    return Brush.linearGradient(listOf(palette.start, palette.end))
}
