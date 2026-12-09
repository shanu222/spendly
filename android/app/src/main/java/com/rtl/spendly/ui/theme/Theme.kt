package com.rtl.spendly.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rtl.spendly.R

object Brand {
    val B50 = Color(0xFFECFDF6)
    val B100 = Color(0xFFD1FAE9)
    val B200 = Color(0xFFA6F2D3)
    val B400 = Color(0xFF34C796)
    val B500 = Color(0xFF12A67A)
    val B600 = Color(0xFF0B8A66)
    val B700 = Color(0xFF0A6E53)
    val B800 = Color(0xFF0B5844)
    val B900 = Color(0xFF0A4838)
    val Ink = Color(0xFF0F1E2E)
    val Ink2 = Color(0xFF33475B)
    val Ink3 = Color(0xFF6B7C8F)
    val Paper = Color(0xFFF6F7F3)
    val Line = Color(0xFFE4E7E1)
    val Sun = Color(0xFFF5A524)
    val Sun100 = Color(0xFFFEF3C7)
    val Sun700 = Color(0xFFB4730C)
    val Rose = Color(0xFFE5484D)
    val Rose50 = Color(0xFFFFF1F3)
    val Rose700 = Color(0xFFB4232A)
}

/** Colours Material's scheme doesn't name. */
@Immutable
data class Extra(
    val ink2: Color,
    val ink3: Color,
    val line: Color,
    val hero: Color,
    val heroDeco: Color,
    val good: Color,
    val goodSoft: Color,
    val warn: Color,
    val warnSoft: Color,
    val bad: Color,
    val badSoft: Color,
    val track: Color,
)

private val LightExtra = Extra(
    ink2 = Brand.Ink2, ink3 = Brand.Ink3, line = Brand.Line, hero = Brand.B900, heroDeco = Brand.B800,
    good = Brand.B600, goodSoft = Brand.B50, warn = Brand.Sun700, warnSoft = Brand.Sun100, bad = Brand.Rose700, badSoft = Brand.Rose50,
    track = Color(0xFFEEF0EB),
)
private val DarkExtra = Extra(
    ink2 = Color(0xFFC3CDD6), ink3 = Color(0xFF8C9AA8), line = Color(0xFF243530), hero = Color(0xFF0E3D31), heroDeco = Color(0xFF12503F),
    good = Brand.B400, goodSoft = Color(0xFF12302A), warn = Color(0xFFF7BE5C), warnSoft = Color(0xFF3A2E14), bad = Color(0xFFFF8A8E), badSoft = Color(0xFF3B1D20),
    track = Color(0xFF22302C),
)

val LocalExtra = staticCompositionLocalOf { LightExtra }

private val Light = lightColorScheme(
    primary = Brand.B600, onPrimary = Color.White, primaryContainer = Brand.B100, onPrimaryContainer = Brand.B900,
    secondary = Brand.B800, onSecondary = Color.White, secondaryContainer = Brand.B50, onSecondaryContainer = Brand.B900,
    tertiary = Brand.Sun, onTertiary = Color.White, tertiaryContainer = Brand.Sun100, onTertiaryContainer = Brand.Sun700,
    background = Brand.Paper, onBackground = Brand.Ink, surface = Brand.Paper, onSurface = Brand.Ink,
    surfaceVariant = Color(0xFFEEF0EB), onSurfaceVariant = Brand.Ink3,
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF1F3EE), surfaceContainerHighest = Color(0xFFEAECE6),
    outline = Color(0xFFCDD3CB), outlineVariant = Brand.Line, error = Brand.Rose, onError = Color.White,
    errorContainer = Brand.Rose50, onErrorContainer = Brand.Rose700,
)

private val Dark = darkColorScheme(
    primary = Brand.B400, onPrimary = Color(0xFF00382A), primaryContainer = Color(0xFF0E4A3A), onPrimaryContainer = Brand.B100,
    secondary = Brand.B200, onSecondary = Color(0xFF00382A), secondaryContainer = Color(0xFF16302A), onSecondaryContainer = Brand.B100,
    tertiary = Color(0xFFF7BE5C), onTertiary = Color(0xFF3A2600), tertiaryContainer = Color(0xFF3A2E14), onTertiaryContainer = Color(0xFFFDE3B0),
    background = Color(0xFF0B1512), onBackground = Color(0xFFE6ECE9), surface = Color(0xFF0B1512), onSurface = Color(0xFFE6ECE9),
    surfaceVariant = Color(0xFF1B2723), onSurfaceVariant = Color(0xFF9AA8A3),
    surfaceContainerLowest = Color(0xFF0E1916), surfaceContainerLow = Color(0xFF131F1B), surfaceContainer = Color(0xFF15221E),
    surfaceContainerHigh = Color(0xFF1C2A25), surfaceContainerHighest = Color(0xFF23322D),
    outline = Color(0xFF3A4A44), outlineVariant = Color(0xFF243530), error = Color(0xFFFF8A8E), onError = Color(0xFF4A0A0D),
    errorContainer = Color(0xFF3B1D20), onErrorContainer = Color(0xFFFFD9DA),
)

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)
val Jakarta = FontFamily(
    Font(R.font.jakarta_semibold, FontWeight.SemiBold),
    Font(R.font.jakarta_bold, FontWeight.Bold),
    Font(R.font.jakarta_extrabold, FontWeight.ExtraBold),
)

private val Type = Typography(
    displayLarge = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.ExtraBold, fontSize = 48.sp, lineHeight = 52.sp, letterSpacing = (-1).sp),
    displayMedium = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.ExtraBold, fontSize = 40.sp, lineHeight = 44.sp, letterSpacing = (-0.8).sp),
    displaySmall = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.5).sp),
    headlineLarge = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SpendlyTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalExtra provides if (dark) DarkExtra else LightExtra) {
        MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Type, shapes = AppShapes, content = content)
    }
}

val extra: Extra @Composable get() = LocalExtra.current

