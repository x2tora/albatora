package com.albatora.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.albatora.app.R
import com.albatora.app.model.ThemeOption
import com.albatora.app.ui.theme.iris.AlbaIrisMotion
import com.albatora.app.ui.theme.iris.AlbaIrisShapes
import com.albatora.app.ui.theme.iris.AlbaIrisSpacing
import com.albatora.app.ui.theme.iris.AlbaIrisTypography
import com.albatora.app.ui.theme.iris.AmoledAlbaIrisColors
import com.albatora.app.ui.theme.iris.DarkAlbaIrisColors
import com.albatora.app.ui.theme.iris.LightAlbaIrisColors
import com.albatora.app.ui.theme.iris.LocalAlbaIrisColors
import com.albatora.app.ui.theme.iris.LocalAlbaIrisMotion
import com.albatora.app.ui.theme.iris.LocalAlbaIrisShapes
import com.albatora.app.ui.theme.iris.LocalAlbaIrisSpacing
import com.albatora.app.ui.theme.iris.LocalAlbaIrisTypography
import dev.irisui.core.IrisTheme
import dev.irisui.core.IrisTypography
import dev.irisui.core.irisDarkColors
import dev.irisui.core.irisLightColors
import dev.irisui.ui.IrisApp

val WantedSansFamily = FontFamily(
    Font(
        resId = R.font.wanted_sans_variable,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        resId = R.font.wanted_sans_variable,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    ),
    Font(
        resId = R.font.wanted_sans_variable,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    ),
    Font(
        resId = R.font.wanted_sans_variable,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))
    )
)

fun albaIrisTypography(): IrisTypography {
    val base = IrisTypography()
    return IrisTypography(
        largeTitle = base.largeTitle.copy(fontFamily = WantedSansFamily),
        largeTitleXL = base.largeTitleXL.copy(fontFamily = WantedSansFamily),
        numeric = base.numeric.copy(fontFamily = WantedSansFamily),
        subtitleSmall = base.subtitleSmall.copy(fontFamily = WantedSansFamily),
        title = base.title.copy(fontFamily = WantedSansFamily),
        dialogTitle = base.dialogTitle.copy(fontFamily = WantedSansFamily),
        topBarTitle = base.topBarTitle.copy(fontFamily = WantedSansFamily),
        headline = base.headline.copy(fontFamily = WantedSansFamily),
        body = base.body.copy(fontFamily = WantedSansFamily),
        bodySmall = base.bodySmall.copy(fontFamily = WantedSansFamily),
        subtitle = base.subtitle.copy(fontFamily = WantedSansFamily),
        label = base.label.copy(fontFamily = WantedSansFamily),
        button = base.button.copy(fontFamily = WantedSansFamily),
        tabLabel = base.tabLabel.copy(fontFamily = WantedSansFamily),
        chip = base.chip.copy(fontFamily = WantedSansFamily),
        menuItem = base.menuItem.copy(fontFamily = WantedSansFamily),
        sectionHeader = base.sectionHeader.copy(fontFamily = WantedSansFamily),
        caption = base.caption.copy(fontFamily = WantedSansFamily)
    )
}

fun TextStyle.tnum(): TextStyle = copy(fontFeatureSettings = "tnum")

@Immutable
data class AlbaSemanticColors(
    val success: Color,
    val successButton: Color,
    val successSoft: Color,
    val onSuccessSoft: Color,
    val warning: Color,
    val warningButton: Color,
    val warningSoft: Color,
    val onWarningSoft: Color,
    val info: Color,
    val infoSoft: Color,
    val onInfoSoft: Color,
    val danger: Color,
    val dangerButton: Color,
    val dangerSoft: Color,
    val onDangerSoft: Color
)

private val LightSemanticColors = AlbaSemanticColors(
    success = Color(0xFF127337),
    successButton = Color(0xFF127A3B),
    successSoft = Color(0x1F127337),
    onSuccessSoft = Color(0xFF116B34),
    warning = Color(0xFF9A4400),
    warningButton = Color(0xFFB04E00),
    warningSoft = Color(0x1F9A4400),
    onWarningSoft = Color(0xFF9A4400),
    info = Color(0xFF6038FF),
    infoSoft = Color(0x1A6038FF),
    onInfoSoft = Color(0xFF522CE8),
    danger = Color(0xFFC2271D),
    dangerButton = Color(0xFFC8231C),
    dangerSoft = Color(0x1AC8231C),
    onDangerSoft = Color(0xFFB91C1C)
)

private val DarkSemanticColors = AlbaSemanticColors(
    success = Color(0xFF34C759),
    successButton = Color(0xFF127A3B),
    successSoft = Color(0x2E34C759),
    onSuccessSoft = Color(0xFF5CE182),
    warning = Color(0xFFFF9500),
    warningButton = Color(0xFFB04E00),
    warningSoft = Color(0x2EFF9500),
    onWarningSoft = Color(0xFFFFBE66),
    info = Color(0xFF6B4AEF),
    infoSoft = Color(0x2E6B4AEF),
    onInfoSoft = Color(0xFFAE99FF),
    danger = Color(0xFFFF6C61),
    dangerButton = Color(0xFFCC2B22),
    dangerSoft = Color(0x2EFF6C61),
    onDangerSoft = Color(0xFFFF948C)
)

val LocalAlbaSemanticColors = staticCompositionLocalOf { LightSemanticColors }
val LocalWideDualLayoutEnabled = compositionLocalOf { false }

object AlbaTheme {
    val semantic: AlbaSemanticColors
        @Composable @ReadOnlyComposable get() = LocalAlbaSemanticColors.current

    val isDark: Boolean
        @Composable @ReadOnlyComposable get() = IrisTheme.colors.isDark
}

val JobAccentPalette: List<Pair<String, Long>> = listOf(
    "바이올렛" to 0xFF6038FF,
    "블루" to 0xFF1A8CFF,
    "그린" to 0xFF34C759,
    "오렌지" to 0xFFFF9500,
    "레드" to 0xFFFF375F,
    "퍼플" to 0xFFAF52DE,
    "시안" to 0xFF30B0C7,
    "인디고" to 0xFF5E5CE6,
    "슬레이트" to 0xFF64748B
)

@Composable
fun AlbaIrisApp(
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
    val albaIrisColors = remember(effectiveDark, amoledBlack) {
        when {
            !effectiveDark -> LightAlbaIrisColors
            amoledBlack -> AmoledAlbaIrisColors
            else -> DarkAlbaIrisColors
        }
    }
    val colors = remember(albaIrisColors, amoledBlack) {
        val base = if (albaIrisColors.isDark) irisDarkColors() else irisLightColors()
        val accent = when {
            !albaIrisColors.isDark -> Color(0xFF6038FF)
            amoledBlack -> Color(0xFF6F4EF5)
            else -> Color(0xFF6B4AEF)
        }
        val accentText = when {
            !albaIrisColors.isDark -> Color(0xFF522CE8)
            amoledBlack -> Color(0xFFB39FFF)
            else -> Color(0xFFAE99FF)
        }
        base.copy(
            accent = accent,
            accentText = accentText,
            destructive = if (albaIrisColors.isDark) base.destructive else Color(0xFFC8231C),
            destructiveContainer = if (albaIrisColors.isDark) Color(0xFFCC2B22) else Color(0xFFC8231C),
            background = albaIrisColors.canvas,
            surface = albaIrisColors.surfaceBase,
            surfaceElevated = albaIrisColors.surfaceElevated,
            surfaceVariant = albaIrisColors.surfaceVariant,
            field = albaIrisColors.surfaceField,
            glass = albaIrisColors.surfaceGlass,
            sheet = albaIrisColors.surfaceOverlay,
            dialog = albaIrisColors.surfaceOverlay,
            divider = albaIrisColors.dividerSubtle,
            rimHighlight = albaIrisColors.borderHighlight,
            rimShade = albaIrisColors.borderSubtle,
            trackEmpty = if (albaIrisColors.isDark) Color(0x29FFFFFF) else Color(0x26000000)
        )
    }
    val typography = remember { albaIrisTypography() }
    val albaIrisShapes = remember { AlbaIrisShapes() }
    val albaIrisSpacing = remember { AlbaIrisSpacing() }
    val albaIrisTypography = remember { AlbaIrisTypography.fromWantedSans() }
    val albaIrisMotion = remember { AlbaIrisMotion() }
    val semantic = remember(effectiveDark, amoledBlack, colors.accent, colors.accentText) {
        if (!effectiveDark) {
            LightSemanticColors
        } else if (amoledBlack) {
            DarkSemanticColors.copy(
                info = colors.accent,
                infoSoft = colors.accent.copy(alpha = 0.18f),
                onInfoSoft = colors.accentText
            )
        } else {
            DarkSemanticColors
        }
    }

    IrisApp(
        darkTheme = effectiveDark,
        colors = colors,
        typography = typography
    ) {
        CompositionLocalProvider(
            LocalAlbaSemanticColors provides semantic,
            LocalWideDualLayoutEnabled provides wideDualLayoutEnabled,
            LocalAlbaIrisColors provides albaIrisColors,
            LocalAlbaIrisShapes provides albaIrisShapes,
            LocalAlbaIrisSpacing provides albaIrisSpacing,
            LocalAlbaIrisTypography provides albaIrisTypography,
            LocalAlbaIrisMotion provides albaIrisMotion
        ) {
            content()
        }
    }
}
