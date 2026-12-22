package com.albatora.app.ui.ds

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.albatora.app.R
import com.albatora.app.model.ThemeOption

@Immutable
data class ToraColors(
    val isDark: Boolean,
    val isAmoled: Boolean,
    val canvas: Color,
    val surface: Color,
    val surfaceSecondary: Color,
    val surfacePressed: Color,
    val border: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val brand: Color,
    val brandSoft: Color,
    val onBrandSoft: Color,
    val onBrand: Color,
    // Semantic status colors (WCAG AA/AAA verified on both light and dark soft surfaces)
    val info: Color,
    val infoSoft: Color,
    val onInfoSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val onWarningSoft: Color,
    val success: Color,
    val successSoft: Color,
    val onSuccessSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val onDangerSoft: Color,
    val scrimMenu: Color,
    val scrimModal: Color,
    val skeletonBase: Color,
    val skeletonHighlight: Color
)

private val LightToraColors = ToraColors(
    isDark = false,
    isAmoled = false,
    canvas = Color(0xFFF2F4F6),
    surface = Color(0xFFFFFFFF),
    surfaceSecondary = Color(0xFFF0F2F5),
    surfacePressed = Color(0xFFE6E9EE),
    border = Color(0x140F172A),
    divider = Color(0x100F172A),
    textPrimary = Color(0xFF111827),
    textSecondary = Color(0xFF4B5563),
    textTertiary = Color(0xFF6B7280),
    brand = Color(0xFF2563EB),
    brandSoft = Color(0xFFEFF6FF),
    onBrandSoft = Color(0xFF1D4ED8),
    onBrand = Color(0xFFFFFFFF),
    info = Color(0xFF2563EB),
    infoSoft = Color(0xFFEFF6FF),
    onInfoSoft = Color(0xFF1D4ED8),
    warning = Color(0xFFD97706),
    warningSoft = Color(0xFFFEF3C7),
    onWarningSoft = Color(0xFF92400E),
    success = Color(0xFF059669),
    successSoft = Color(0xFFECFDF5),
    onSuccessSoft = Color(0xFF065F46),
    danger = Color(0xFFDC2626),
    dangerSoft = Color(0xFFFEF2F2),
    onDangerSoft = Color(0xFF991B1B),
    scrimMenu = Color(0x47000000),   // 0.28f
    scrimModal = Color(0x5C000000),  // 0.36f
    skeletonBase = Color(0xFFE5E7EB),
    skeletonHighlight = Color(0xFFF3F4F6)
)

private val DarkToraColors = ToraColors(
    isDark = true,
    isAmoled = false,
    canvas = Color(0xFF0B0D11),
    surface = Color(0xFF161922),
    surfaceSecondary = Color(0xFF202430),
    surfacePressed = Color(0xFF292E3D),
    border = Color(0x1CFFFFFF),
    divider = Color(0x14FFFFFF),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFB4BCCB),
    textTertiary = Color(0xFF8B95A7),
    brand = Color(0xFF3B82F6),
    brandSoft = Color(0xFF172554),
    onBrandSoft = Color(0xFF93C5FD),
    onBrand = Color(0xFFFFFFFF),
    info = Color(0xFF3B82F6),
    infoSoft = Color(0xFF172554),
    onInfoSoft = Color(0xFF93C5FD),
    warning = Color(0xFFF59E0B),
    warningSoft = Color(0xFF3B2406),
    onWarningSoft = Color(0xFFFCD34D),
    success = Color(0xFF10B981),
    successSoft = Color(0xFF063B2C),
    onSuccessSoft = Color(0xFF6EE7B7),
    danger = Color(0xFFEF4444),
    dangerSoft = Color(0xFF3F0F12),
    onDangerSoft = Color(0xFFFCA5A5),
    scrimMenu = Color(0x47000000),   // 0.28f
    scrimModal = Color(0x5C000000),  // 0.36f
    skeletonBase = Color(0xFF1F2430),
    skeletonHighlight = Color(0xFF2B3141)
)

private val AmoledDarkToraColors = DarkToraColors.copy(
    isAmoled = true,
    canvas = Color(0xFF000000),
    surface = Color(0xFF11131A),
    surfaceSecondary = Color(0xFF1A1E28),
    surfacePressed = Color(0xFF242936),
    skeletonBase = Color(0xFF161922),
    skeletonHighlight = Color(0xFF232836)
)

val WantedSansFamily = FontFamily(
    Font(R.font.wanted_sans_regular, FontWeight.Normal),
    Font(R.font.wanted_sans_medium, FontWeight.Medium),
    Font(R.font.wanted_sans_semibold, FontWeight.SemiBold),
    Font(R.font.wanted_sans_bold, FontWeight.Bold)
)

@Immutable
data class ToraTypography(
    val display: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp
    ),
    val title1: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp
    ),
    val title2: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.25).sp
    ),
    val title3: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 23.sp,
        letterSpacing = (-0.15).sp
    ),
    val headline: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    val body: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    val bodyMedium: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    val bodySmall: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    val caption: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    val label: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

fun TextStyle.tnum(): TextStyle = copy(fontFeatureSettings = "tnum")

val LocalToraColors = staticCompositionLocalOf { LightToraColors }
val LocalToraTypography = staticCompositionLocalOf { ToraTypography() }
val LocalIsDarkTheme = compositionLocalOf { false }
val LocalIsAmoledBlack = compositionLocalOf { false }
val LocalWideDualLayoutEnabled = compositionLocalOf { false }

object ToraTheme {
    val colors: ToraColors
        @Composable get() = LocalToraColors.current

    val typography: ToraTypography
        @Composable get() = LocalToraTypography.current
}

val JobAccentPalette: List<Pair<String, Long>> = listOf(
    "블루" to 0xFF2563EB,
    "에메랄드" to 0xFF059669,
    "앰버" to 0xFFD97706,
    "코랄" to 0xFFE11D48,
    "인디고" to 0xFF4F46E5,
    "시안" to 0xFF0891B2,
    "바이올렛" to 0xFF7C3AED,
    "슬레이트" to 0xFF475569
)

@Composable
fun ToraTheme(
    themeOption: ThemeOption = ThemeOption.SYSTEM,
    amoledBlack: Boolean = false,
    wideDualLayoutEnabled: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val effectiveDark = when (themeOption) {
        ThemeOption.SYSTEM -> systemDark
        ThemeOption.LIGHT -> false
        ThemeOption.DARK -> true
    }
    val colors = when {
        !effectiveDark -> LightToraColors
        amoledBlack -> AmoledDarkToraColors
        else -> DarkToraColors
    }
    CompositionLocalProvider(
        LocalToraColors provides colors,
        LocalToraTypography provides ToraTypography(),
        LocalIsDarkTheme provides effectiveDark,
        LocalIsAmoledBlack provides (effectiveDark && amoledBlack),
        LocalWideDualLayoutEnabled provides wideDualLayoutEnabled
    ) {
        content()
    }
}
