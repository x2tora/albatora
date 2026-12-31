package com.albatora.app.ui.theme.iris

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.albatora.app.ui.theme.albaIrisTypography
import dev.irisui.core.SmoothPillShape
import dev.irisui.core.SmoothRoundedCornerShape

@Immutable
data class AlbaIrisSurfaceColors(
    val isDark: Boolean,
    /** Lowest page background layer. */
    val canvas: Color,
    /** Standard container cards resting on canvas. */
    val surfaceBase: Color,
    /** Nested tiles / elevated cards resting on surfaceBase or sheets. */
    val surfaceElevated: Color,
    /** Tinted surface used inside input fields and search bars. */
    val surfaceField: Color,
    /** Glass tint backing for floating overlays and headers. */
    val surfaceGlass: Color,
    /** Highest overlay surface (dialogs, sheets, popups). */
    val surfaceOverlay: Color,
    /** Subtle muted control / pill fill. */
    val surfaceVariant: Color,
    /** Outer hairline border for glass & card containers. */
    val borderSubtle: Color,
    /** Specular top-edge highlight border for Hero cards and glass overlays. */
    val borderHighlight: Color,
    /** Ultra-faint inset separator used solely inside grouped lists. */
    val dividerSubtle: Color,
    /** Hero card vertical gradient top stop. */
    val heroGradientTop: Color,
    /** Hero card vertical gradient bottom stop. */
    val heroGradientBottom: Color,
    /** Ambient drop shadow color for Hero cards and floating overlays. */
    val ambientShadow: Color,
    /** Pure white surface reserved strictly for scannable QR code rendering. */
    val qrCanvas: Color,
    /** Shimmer loading base fill. */
    val shimmerBase: Color,
    /** Shimmer loading highlight sweep stop. */
    val shimmerHighlight: Color,
    /** Category icon palette tokens (replaces all inline Color(0x...) literals). */
    val categoryBlue: Color,
    val categoryGreen: Color,
    val categoryAmber: Color,
    val categoryRed: Color,
    val categoryPurple: Color,
    val categoryCyan: Color,
    val categoryIndigo: Color,
    val categorySlate: Color
)

val DarkAlbaIrisColors = AlbaIrisSurfaceColors(
    isDark = true,
    canvas = Color(0xFF0B0A14),
    surfaceBase = Color(0xFF161425),
    surfaceElevated = Color(0xFF201D34),
    surfaceField = Color(0xFF191628),
    surfaceGlass = Color(0xFF161425),
    surfaceOverlay = Color(0xFF221E36),
    surfaceVariant = Color(0xFF25213B),
    borderSubtle = Color(0x14FFFFFF),     // White @ 8%
    borderHighlight = Color(0x24FFFFFF),  // White @ 14%
    dividerSubtle = Color(0x12FFFFFF),    // White @ 7%
    heroGradientTop = Color(0xFF1F1B33),
    heroGradientBottom = Color(0xFF131120),
    ambientShadow = Color(0x4D000000),
    qrCanvas = Color(0xFFFFFFFF),
    shimmerBase = Color(0xFF1B182C),
    shimmerHighlight = Color(0xFF2A2542),
    categoryBlue = Color(0xFF7A5AF8),
    categoryGreen = Color(0xFF34C759),
    categoryAmber = Color(0xFFFF9500),
    categoryRed = Color(0xFFFF6C61),
    categoryPurple = Color(0xFFAF52DE),
    categoryCyan = Color(0xFF30B0C7),
    categoryIndigo = Color(0xFF5E5CE6),
    categorySlate = Color(0xFF585370)
)

val AmoledAlbaIrisColors = AlbaIrisSurfaceColors(
    isDark = true,
    canvas = Color(0xFF000000),
    surfaceBase = Color(0xFF13111E),
    surfaceElevated = Color(0xFF1D1A2E),
    surfaceField = Color(0xFF171423),
    surfaceGlass = Color(0xFF12101E),
    surfaceOverlay = Color(0xFF1D1A2E),
    surfaceVariant = Color(0xFF201D34),
    borderSubtle = Color(0x1AFFFFFF),     // White @ 10%
    borderHighlight = Color(0x29FFFFFF),  // White @ 16%
    dividerSubtle = Color(0x14FFFFFF),    // White @ 8%
    heroGradientTop = Color(0xFF1B172C),
    heroGradientBottom = Color(0xFF0C0A14),
    ambientShadow = Color(0x5C000000),
    qrCanvas = Color(0xFFFFFFFF),
    shimmerBase = Color(0xFF161324),
    shimmerHighlight = Color(0xFF24203B),
    categoryBlue = Color(0xFF7F61FF),
    categoryGreen = Color(0xFF34C759),
    categoryAmber = Color(0xFFFF9500),
    categoryRed = Color(0xFFFF6C61),
    categoryPurple = Color(0xFFAF52DE),
    categoryCyan = Color(0xFF30B0C7),
    categoryIndigo = Color(0xFF5E5CE6),
    categorySlate = Color(0xFF4F4A66)
)

val LightAlbaIrisColors = AlbaIrisSurfaceColors(
    isDark = false,
    canvas = Color(0xFFF2F1F8),
    surfaceBase = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFEEECF7),
    surfaceField = Color(0xFFECEAF5),
    surfaceGlass = Color(0xFFFFFFFF),
    surfaceOverlay = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEAE7F5),
    borderSubtle = Color(0x0F000000),     // Black @ 6%
    borderHighlight = Color(0xCCFFFFFF),  // White @ 80%
    dividerSubtle = Color(0x0D000000),    // Black @ 5%
    heroGradientTop = Color(0xFFFFFFFF),
    heroGradientBottom = Color(0xFFF5F3FE),
    ambientShadow = Color(0x16000000),
    qrCanvas = Color(0xFFFFFFFF),
    shimmerBase = Color(0xFFEAE7F5),
    shimmerHighlight = Color(0xFFF7F5FE),
    categoryBlue = Color(0xFF6038FF),
    categoryGreen = Color(0xFF16A34A),
    categoryAmber = Color(0xFFD97706),
    categoryRed = Color(0xFFDB382C),
    categoryPurple = Color(0xFF9333EA),
    categoryCyan = Color(0xFF0891B2),
    categoryIndigo = Color(0xFF4F46E5),
    categorySlate = Color(0xFF55506B)
)

@Immutable
class AlbaIrisShapes(
    val xs: Shape = SmoothRoundedCornerShape(8.dp, smoothing = 0.55f),
    val sm: Shape = SmoothRoundedCornerShape(12.dp, smoothing = 0.55f),
    val md: Shape = SmoothRoundedCornerShape(16.dp, smoothing = 0.55f),
    val lg: Shape = SmoothRoundedCornerShape(20.dp, smoothing = 0.55f),
    val xl: Shape = SmoothRoundedCornerShape(24.dp, smoothing = 0.55f),
    val pill: Shape = SmoothPillShape()
) {
    /** Nested corner formula: Inner Radius = Outer Radius - Padding (floored at 8dp). */
    fun nested(outerRadius: Dp, innerPadding: Dp): Shape =
        SmoothRoundedCornerShape((outerRadius - innerPadding).coerceAtLeast(8.dp), smoothing = 0.55f)
}

@Immutable
class AlbaIrisSpacing(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 20.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp
)

@Immutable
class AlbaIrisTypography(
    val display: TextStyle,
    val titleLarge: TextStyle,
    val titleMedium: TextStyle,
    val body: TextStyle,
    val label: TextStyle,
    val caption: TextStyle
) {
    companion object {
        fun fromWantedSans(): AlbaIrisTypography {
            val base = albaIrisTypography()
            return AlbaIrisTypography(
                display = base.largeTitle,
                titleLarge = base.title,
                titleMedium = base.headline,
                body = base.body,
                label = base.label,
                caption = base.caption
            )
        }
    }
}

@Immutable
class AlbaIrisMotion(
    /** Instant tactile feedback: presses, toggles, chip selection, odometer ticks. */
    val snappySpring: FiniteAnimationSpec<Float> = spring(dampingRatio = 0.78f, stiffness = 700f),
    /** Graceful movement: tab transitions, expanding panels, sheets, progress bars. */
    val smoothSpring: FiniteAnimationSpec<Float> = spring(dampingRatio = 0.88f, stiffness = 360f),
    /** Expressive accent feedback: achieved goals, primary confirmations. */
    val bouncySpring: FiniteAnimationSpec<Float> = spring(dampingRatio = 0.60f, stiffness = 320f)
) {
    fun snappyOffset(): FiniteAnimationSpec<IntOffset> = spring(dampingRatio = 0.78f, stiffness = 700f)
    fun smoothOffset(): FiniteAnimationSpec<IntOffset> = spring(dampingRatio = 0.88f, stiffness = 360f)
    fun bouncyOffset(): FiniteAnimationSpec<IntOffset> = spring(dampingRatio = 0.60f, stiffness = 320f)
    fun snappyColor(): FiniteAnimationSpec<Color> = spring(dampingRatio = 0.85f, stiffness = 620f)
    fun smoothColor(): FiniteAnimationSpec<Color> = spring(dampingRatio = 0.90f, stiffness = 360f)
    fun snappyDp(): FiniteAnimationSpec<Dp> = spring(dampingRatio = 0.78f, stiffness = 680f)
    fun smoothIntSize(): FiniteAnimationSpec<IntSize> = spring(dampingRatio = 0.88f, stiffness = 360f)
}

val LocalAlbaIrisColors = staticCompositionLocalOf { DarkAlbaIrisColors }
val LocalAlbaIrisShapes = staticCompositionLocalOf { AlbaIrisShapes() }
val LocalAlbaIrisSpacing = staticCompositionLocalOf { AlbaIrisSpacing() }
val LocalAlbaIrisTypography = staticCompositionLocalOf { AlbaIrisTypography.fromWantedSans() }
val LocalAlbaIrisMotion = staticCompositionLocalOf { AlbaIrisMotion() }

object AlbaIris {
    val colors: AlbaIrisSurfaceColors
        @Composable @ReadOnlyComposable get() = LocalAlbaIrisColors.current

    val shapes: AlbaIrisShapes
        @Composable @ReadOnlyComposable get() = LocalAlbaIrisShapes.current

    val spacing: AlbaIrisSpacing
        @Composable @ReadOnlyComposable get() = LocalAlbaIrisSpacing.current

    val typography: AlbaIrisTypography
        @Composable @ReadOnlyComposable get() = LocalAlbaIrisTypography.current

    val motion: AlbaIrisMotion
        @Composable @ReadOnlyComposable get() = LocalAlbaIrisMotion.current
}
