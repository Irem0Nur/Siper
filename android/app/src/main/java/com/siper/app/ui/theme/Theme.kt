package com.siper.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.siper.app.R
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val RiskHigh = Color(0xFF8A2E2A)
val RiskMedium = Color(0xFFA56A11)
val RiskLow = OrganicEditorialColors.ForestGreen
val RiskUnknown = Color(0xFF6B5F75)

internal data class SiperPalette(
    val dark: Boolean,
    val background: Color,
    val surface: Color,
    val metal: Color,
    val glass: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val hero: Int,
    val studio: Int,
    val outer: Int,
    val inner: Int,
) {
    val navigationAccent = if (dark) accent else Color(0xFF894B0B)
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = accent, onPrimary = background,
        primaryContainer = glass, onPrimaryContainer = if (dark) background else text,
        secondary = muted, onSecondary = background,
        secondaryContainer = surface, onSecondaryContainer = text,
        tertiary = accent, onTertiary = background,
        tertiaryContainer = surface, onTertiaryContainer = text,
        background = background, onBackground = text,
        surface = background, onSurface = text,
        surfaceVariant = surface, onSurfaceVariant = muted,
        surfaceTint = accent, outline = muted, outlineVariant = metal,
        surfaceContainerLowest = background, surfaceContainerLow = background,
        surfaceContainer = surface, surfaceContainerHigh = surface, surfaceContainerHighest = surface,
        surfaceDim = surface, surfaceBright = if (dark) metal else Color.White,
        inverseSurface = text, inverseOnSurface = background, inversePrimary = surface,
        error = if (dark) Color(0xFFFFB4AB) else RiskHigh,
        onError = if (dark) Color(0xFF6D2925) else background,
        errorContainer = Color(0xFFF2D9D6), onErrorContainer = Color(0xFF6D2925),
    )
}

private val Siper = SiperPalette(
    dark = false, background = Color(0xFFF4F0E8), surface = Color(0xFFD8D0C5),
    metal = Color(0xFFBCC3C7), glass = Color(0xFFD1E2E7),
    text = Color(0xFF292D32), muted = Color(0xFF464F55), accent = Color(0xFF293E4B),
    hero = R.drawable.home_siper, studio = R.drawable.launch_siper,
    outer = R.drawable.siper_outer, inner = R.drawable.siper_inner,
)

private val Zirh = SiperPalette(
    dark = true, background = Color(0xFF141517), surface = Color(0xFF292B2E),
    metal = Color(0xFF51565C), glass = Color(0xFFA9ADB2),
    text = Color(0xFFF6F2EC), muted = Color(0xFFBFC4CA), accent = Color(0xFFBC945D),
    hero = R.drawable.home_zirh, studio = R.drawable.launch_zirh,
    outer = R.drawable.zirh_outer, inner = R.drawable.zirh_inner,
)

private val LocalPalette = staticCompositionLocalOf { Zirh }
internal val siperColors: SiperPalette
    @Composable get() = LocalPalette.current

private val typography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 56.sp,
        lineHeight = 62.sp,
        letterSpacing = (-0.6).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 48.sp,
        lineHeight = 54.sp,
        letterSpacing = (-0.4).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.2).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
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
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
    ),
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(OrganicEditorialRadii.xs),
    small = RoundedCornerShape(OrganicEditorialRadii.sm),
    medium = RoundedCornerShape(OrganicEditorialRadii.md),
    large = RoundedCornerShape(OrganicEditorialRadii.lg),
    extraLarge = RoundedCornerShape(OrganicEditorialRadii.xl),
)

data class RiskPalette(
    val accent: Color,
    val container: Color,
    val onContainer: Color,
)

fun riskPalette(level: String): RiskPalette = when (level.uppercase()) {
    "HIGH" -> RiskPalette(
        accent = RiskHigh,
        container = Color(0xFFF2D9D6),
        onContainer = Color(0xFF6D2925),
    )
    "MEDIUM" -> RiskPalette(
        accent = RiskMedium,
        container = Color(0xFFF7E7C4),
        onContainer = Color(0xFF63430B),
    )
    "LOW" -> RiskPalette(
        accent = RiskLow,
        container = Color(0xFFDCE8D3),
        onContainer = OrganicEditorialColors.ForestGreen,
    )
    else -> RiskPalette(
        accent = RiskUnknown,
        container = OrganicEditorialColors.Lilac,
        onContainer = OrganicEditorialColors.ForestGreen,
    )
}

fun riskColor(level: String): Color = riskPalette(level).accent

fun riskLabel(level: String): String = when (level) {
    "HIGH" -> "Yüksek risk"
    "MEDIUM" -> "Orta risk"
    "LOW" -> "Güvenli görünüyor"
    else -> "Kontrol edilemedi"
}

@Composable
fun SiperTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    val palette = if (dark) Zirh else Siper
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(
            colorScheme = palette.scheme,
            typography = typography,
            shapes = shapes,
            content = content,
        )
    }
}
