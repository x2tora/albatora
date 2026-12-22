package com.albatora.app.ui.ds

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs

object ToraMotion {
    val SpatialSpring = spring<Float>(
        dampingRatio = 0.78f,
        stiffness = 320f
    )
    val SnappySpring = spring<Float>(
        dampingRatio = 0.82f,
        stiffness = 460f
    )
    val BounceSpring = spring<Float>(
        dampingRatio = 0.62f,
        stiffness = 360f
    )
    val OffsetSpring = spring<IntOffset>(
        dampingRatio = 0.80f,
        stiffness = 340f
    )
    val FastTween = tween<Float>(durationMillis = 160, easing = FastOutSlowInEasing)
}

fun Modifier.pressScale(
    interactionSource: InteractionSource,
    targetScale: Float = 0.97f
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) targetScale else 1f,
        animationSpec = if (pressed) ToraMotion.SnappySpring else ToraMotion.BounceSpring,
        label = "press_scale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Pure Compose Foundation vertical rubber-band elastic overscroll.
 */
fun Modifier.elasticOverscroll(maxOffsetPx: Float = 140f): Modifier = composed {
    val offsetY = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    val connection = remember(maxOffsetPx) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput && abs(available.y) > 0f) {
                    val damped = available.y * 0.28f
                    val next = (offsetY.value + damped).coerceIn(-maxOffsetPx, maxOffsetPx)
                    scope.launch { offsetY.snapTo(next) }
                    return Offset(0f, available.y * 0.5f)
                }
                return Offset.Zero
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && offsetY.value != 0f) {
                    val pullingBack = (offsetY.value > 0f && available.y < 0f) ||
                        (offsetY.value < 0f && available.y > 0f)
                    if (pullingBack) {
                        val next = (offsetY.value + available.y * 0.65f)
                        val clamped = if (offsetY.value > 0f) next.coerceAtLeast(0f) else next.coerceAtMost(0f)
                        scope.launch { offsetY.snapTo(clamped) }
                        return Offset(0f, available.y)
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (offsetY.value != 0f) {
                    offsetY.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f)
                    )
                }
                return super.onPostFling(consumed, available)
            }
        }
    }

    this
        .nestedScroll(connection)
        .graphicsLayer { translationY = offsetY.value }
}

/**
 * Rolling odometer counter with tabular numerals (tnum).
 */
@Composable
fun OdometerText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    val tnumStyle = style.tnum().copy(color = color)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        text.forEachIndexed { index, ch ->
            if (ch.isDigit()) {
                AnimatedContent(
                    targetState = ch,
                    modifier = Modifier.clipToBounds(),
                    transitionSpec = {
                        val up = targetState >= initialState
                        (slideInVertically(tween(170, easing = FastOutSlowInEasing)) { h ->
                            if (up) h / 2 else -h / 2
                        } + fadeIn(tween(120))) togetherWith
                            (slideOutVertically(tween(140, easing = FastOutSlowInEasing)) { h ->
                                if (up) -h / 2 else h / 2
                            } + fadeOut(tween(100)))
                    },
                    label = "odo_${index}"
                ) { digit ->
                    BasicText(text = digit.toString(), style = tnumStyle)
                }
            } else {
                BasicText(text = ch.toString(), style = tnumStyle)
            }
        }
    }
}

/**
 * Neutral skeleton shimmer placeholder matching ToraDS 2.0 light/dark/AMOLED surfaces.
 */
@Composable
fun ToraSkeletonShimmer(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 10.dp
) {
    val colors = ToraTheme.colors
    val transition = rememberInfiniteTransition(label = "skeleton_shimmer")
    val shift by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_shift"
    )
    val brush = Brush.linearGradient(
        colors = listOf(colors.skeletonBase, colors.skeletonHighlight, colors.skeletonBase),
        start = Offset(shift - 220f, 0f),
        end = Offset(shift + 220f, 0f)
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(brush)
    )
}
