package com.albatora.app.ui.theme.iris

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.irisui.content.GroupedListScope
import dev.irisui.content.IrisGroupedList
import dev.irisui.core.IrisTheme
import dev.irisui.effects.IrisHaptic
import dev.irisui.effects.LocalColorOSHaptics
import dev.irisui.effects.TouchDragAxes
import dev.irisui.effects.TouchMotionDefaults
import dev.irisui.effects.irisClickable
import dev.irisui.effects.softShadow
import dev.irisui.effects.touchMotion
import kotlinx.coroutines.delay

/**
 * Tier 1 — Primary / Hero surface:
 * Multi-layer Aquamorphic gradient fill, specular top hairline border, ambient shadow glow,
 * and spring press elasticity without attaching live RenderEffect blur inside scroll lists.
 */
@Composable
fun AlbaHeroCard(
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    shape: Shape = AlbaIris.shapes.xl,
    contentPadding: PaddingValues = PaddingValues(AlbaIris.spacing.lg),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val surface = AlbaIris.colors
    val overlay = IrisTheme.colors.pressOverlay
    val shadowColor = accentColor?.copy(alpha = if (surface.isDark) 0.16f else 0.10f) ?: surface.ambientShadow
    val topBorder = accentColor?.copy(alpha = if (surface.isDark) 0.44f else 0.26f) ?: surface.borderHighlight
    val bottomBorder = accentColor?.copy(alpha = if (surface.isDark) 0.14f else 0.08f) ?: surface.borderSubtle
    val heroTop = surface.heroGradientTop
    val heroBottom = surface.heroGradientBottom
    val midBorder = surface.borderSubtle
    val isDark = surface.isDark

    val surfaceDrawMod = Modifier
        .softShadow(shape = shape, blur = 20.dp, offsetY = 8.dp, color = shadowColor, cutOut = false)
        .clip(shape)
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val baseBrush = Brush.verticalGradient(colors = listOf(heroTop, heroBottom))
            val accentWash = accentColor?.let {
                Brush.verticalGradient(
                    0f to it.copy(alpha = if (isDark) 0.14f else 0.08f),
                    0.55f to it.copy(alpha = if (isDark) 0.04f else 0.02f),
                    1f to Color.Transparent
                )
            }
            val rimBrush = Brush.verticalGradient(
                0f to topBorder,
                0.45f to midBorder,
                1f to bottomBorder
            )
            val borderStroke = Stroke(width = 0.75.dp.toPx() * 2f)
            onDrawWithContent {
                drawOutline(outline, brush = baseBrush)
                if (accentWash != null) {
                    drawOutline(outline, brush = accentWash)
                }
                drawContent()
                drawOutline(outline, brush = rimBrush, style = borderStroke)
            }
        }

    val pressMod = if (onClick != null) {
        Modifier
            .touchMotion(
                shape = shape,
                pressedScale = 0.985f,
                dragAxes = TouchDragAxes.None,
                claimAxes = TouchDragAxes.None,
                highlight = overlay.copy(alpha = 1f),
                highlightAlpha = overlay.alpha,
                highlightIn = TouchMotionDefaults.RowHighlightIn,
                highlightOut = TouchMotionDefaults.RowHighlightOut
            )
            .then(surfaceDrawMod)
            .irisClickable(onClick = onClick, haptic = IrisHaptic.Tap, role = Role.Button)
    } else {
        surfaceDrawMod
    }

    Column(
        modifier = modifier
            .then(pressMod)
            .padding(contentPadding),
        content = content
    )
}

/**
 * Tier 2 — Secondary / Container surface:
 * Clean Squircle continuity, low-glare base fill, crisp 0.75dp hairline boundary, no live blur.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlbaSurfaceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    containerColor: Color = AlbaIris.colors.surfaceBase,
    borderColor: Color = AlbaIris.colors.borderSubtle,
    borderWidth: Dp = 0.75.dp,
    shape: Shape = AlbaIris.shapes.lg,
    contentPadding: PaddingValues = PaddingValues(AlbaIris.spacing.md),
    content: @Composable ColumnScope.() -> Unit
) {
    val overlay = IrisTheme.colors.pressOverlay
    val haptics = LocalColorOSHaptics.current
    val interactive = onClick != null || onLongClick != null

    val surfaceDrawMod = Modifier
        .clip(shape)
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val borderStroke = if (borderWidth > 0.dp) Stroke(width = borderWidth.toPx() * 2f) else null
            onDrawWithContent {
                drawOutline(outline, color = containerColor)
                drawContent()
                if (borderStroke != null) {
                    drawOutline(outline, color = borderColor, style = borderStroke)
                }
            }
        }

    val cardMod = if (interactive) {
        val clickMod = if (onLongClick != null) {
            Modifier.combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (onClick != null) {
                        haptics.perform(IrisHaptic.Tap)
                        onClick()
                    }
                },
                onLongClick = {
                    haptics.perform(IrisHaptic.LongPress)
                    onLongClick()
                }
            )
        } else {
            Modifier.irisClickable(onClick = onClick!!, haptic = IrisHaptic.Tap, role = null)
        }
        modifier
            .touchMotion(
                shape = shape,
                pressedScale = 0.985f,
                dragAxes = TouchDragAxes.None,
                claimAxes = TouchDragAxes.None,
                highlight = overlay.copy(alpha = 1f),
                highlightAlpha = overlay.alpha,
                highlightIn = TouchMotionDefaults.RowHighlightIn,
                highlightOut = TouchMotionDefaults.RowHighlightOut
            )
            .then(surfaceDrawMod)
            .then(clickMod)
    } else {
        modifier.then(surfaceDrawMod)
    }

    Column(
        modifier = cardMod.padding(contentPadding),
        content = content
    )
}

/**
 * Tier 2 — Grouped surface for settings and structured rows with subtle outer hairline and inset separators.
 */
@Composable
fun AlbaGroupedSurface(
    modifier: Modifier = Modifier,
    dividerStart: Dp = 16.dp,
    color: Color = AlbaIris.colors.surfaceBase,
    borderColor: Color = AlbaIris.colors.borderSubtle,
    shape: Shape = AlbaIris.shapes.lg,
    content: GroupedListScope.() -> Unit
) {
    IrisGroupedList(
        modifier = modifier.border(0.75.dp, borderColor, shape),
        dividerStart = dividerStart,
        color = color,
        content = content
    )
}

/**
 * Tier 3 — Nested elevated tile used for surface-splitting inside cards instead of hard dividers.
 */
@Composable
fun AlbaMetricTile(
    modifier: Modifier = Modifier,
    containerColor: Color = AlbaIris.colors.surfaceElevated,
    borderColor: Color = AlbaIris.colors.borderSubtle,
    shape: Shape = AlbaIris.shapes.sm,
    contentPadding: PaddingValues = PaddingValues(AlbaIris.spacing.sm),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val overlay = IrisTheme.colors.pressOverlay
    val tileDrawMod = Modifier
        .clip(shape)
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val borderStroke = Stroke(width = 0.5.dp.toPx() * 2f)
            onDrawWithContent {
                drawOutline(outline, color = containerColor)
                drawContent()
                drawOutline(outline, color = borderColor, style = borderStroke)
            }
        }
    val tileMod = if (onClick != null) {
        modifier
            .touchMotion(
                shape = shape,
                pressedScale = 0.97f,
                dragAxes = TouchDragAxes.None,
                claimAxes = TouchDragAxes.None,
                highlight = overlay.copy(alpha = 1f),
                highlightAlpha = overlay.alpha,
                highlightIn = TouchMotionDefaults.RowHighlightIn,
                highlightOut = TouchMotionDefaults.RowHighlightOut
            )
            .then(tileDrawMod)
            .irisClickable(onClick = onClick, haptic = IrisHaptic.Tap, role = Role.Button)
    } else {
        modifier.then(tileDrawMod)
    }
    Column(
        modifier = tileMod.padding(contentPadding),
        content = content
    )
}

/**
 * Tier 3 — Micro interactive pressable modifier (0.96f ~ 0.98f shrink + subtle brightness overlay + haptic).
 */
@Composable
fun Modifier.albaPressable(
    enabled: Boolean = true,
    shape: Shape = AlbaIris.shapes.sm,
    pressedScale: Float = 0.97f,
    haptic: IrisHaptic? = IrisHaptic.Tap,
    highlightAlpha: Float = IrisTheme.colors.pressOverlay.alpha,
    role: Role? = Role.Button,
    onClick: () -> Unit
): Modifier {
    val overlay = IrisTheme.colors.pressOverlay
    return this
        .touchMotion(
            enabled = enabled,
            shape = shape,
            pressedScale = pressedScale,
            dragAxes = TouchDragAxes.None,
            claimAxes = TouchDragAxes.None,
            highlight = overlay.copy(alpha = 1f),
            highlightAlpha = highlightAlpha,
            highlightIn = TouchMotionDefaults.RowHighlightIn,
            highlightOut = TouchMotionDefaults.RowHighlightOut
        )
        .clip(shape)
        .irisClickable(onClick = onClick, enabled = enabled, haptic = haptic, role = role)
}

/**
 * Smooth spring-based state transition wrapper (fade + subtle 0.985f scale).
 */
@Composable
fun <T> AlbaAnimatedState(
    targetState: T,
    modifier: Modifier = Modifier,
    label: String = "alba_state",
    content: @Composable (T) -> Unit
) {
    val motion = AlbaIris.motion
    AnimatedContent(
        targetState = targetState,
        modifier = modifier,
        transitionSpec = {
            (fadeIn(motion.smoothSpring) + scaleIn(motion.smoothSpring, initialScale = 0.985f)) togetherWith
                (fadeOut(motion.snappySpring) + scaleOut(motion.snappySpring, targetScale = 0.985f))
        },
        label = label,
        content = { state -> content(state) }
    )
}

/**
 * Squircle shimmer placeholder driven by frame-locked clock (zero tween allocations).
 */
@Composable
fun AlbaSquircleShimmer(
    modifier: Modifier = Modifier,
    shape: Shape = AlbaIris.shapes.md
) {
    val base = AlbaIris.colors.shimmerBase
    val highlight = AlbaIris.colors.shimmerHighlight
    var phase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            phase = ((now - start) / 1_300_000_000f) % 1f
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .drawBehind {
                val travel = size.width * 2.2f
                val startX = -size.width * 0.6f + travel * phase
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(base, highlight, base),
                        start = Offset(startX, 0f),
                        end = Offset(startX + size.width * 0.7f, size.height)
                    )
                )
            }
    )
}

/**
 * Subtle one-shot staggered fade + vertical slide entrance for list cards (capped at 8 items).
 */
@Composable
fun Modifier.albaStaggeredEnter(index: Int): Modifier {
    val progress = remember { Animatable(0f) }
    val motion = AlbaIris.motion
    val offsetPx = with(LocalDensity.current) { 10.dp.toPx() }
    LaunchedEffect(Unit) {
        val waitMs = index.coerceIn(0, 8) * 24L
        if (waitMs > 0L) delay(waitMs)
        progress.animateTo(1f, motion.smoothSpring)
    }
    return this.graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        translationY = (1f - progress.value) * offsetPx
    }
}
