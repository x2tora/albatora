package dev.irisui.inputs

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.irisui.core.IrisTheme

private val ProgressSpring = spring<Float>(dampingRatio = 0.86f, stiffness = 340f)

/**
 * Horizontal progress bar: 8 dp high, rounded track, accent fill.
 * Caches the clip [Path] in [drawWithCache] so progress frames allocate zero objects.
 */
@Composable
fun IrisProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = IrisTheme.colors.accent,
    trackColor: Color = IrisTheme.colors.trackEmpty,
) {
    val shown by animateFloatAsState(progress.coerceIn(0f, 1f), ProgressSpring, label = "progress")
    Spacer(
        modifier
            .fillMaxWidth()
            .height(8.dp)
            .drawWithCache {
                val corner = CornerRadius(size.height / 2f)
                val track = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, corner)) }
                onDrawBehind {
                    drawRoundRect(trackColor, size = size, cornerRadius = corner)
                    clipPath(track) { drawRect(color, size = Size(size.width * shown, size.height)) }
                }
            },
    )
}

/** Progress bar that does not know how far it is: a segment sweeps back and forth. */
@Composable
fun IrisProgressBar(
    modifier: Modifier = Modifier,
    color: Color = IrisTheme.colors.accent,
    trackColor: Color = IrisTheme.colors.trackEmpty,
) {
    val transition = rememberInfiniteTransition(label = "indeterminate")
    val position by transition.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "sweep",
    )
    Spacer(
        modifier
            .fillMaxWidth()
            .height(8.dp)
            .drawWithCache {
                val corner = CornerRadius(size.height / 2f)
                val track = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, corner)) }
                val segment = size.width * 0.3f
                val segSize = Size(segment, size.height)
                onDrawBehind {
                    drawRoundRect(trackColor, size = size, cornerRadius = corner)
                    val x = -segment + (size.width + segment) * position
                    clipPath(track) { drawRect(color, topLeft = Offset(x, 0f), size = segSize) }
                }
            },
    )
}

/** Round loading indicator: an accent arc of 270 degrees rotated via GPU layer transform. */
@Composable
fun IrisLoadingSpinner(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    color: Color = IrisTheme.colors.accent,
    strokeWidth: Dp = 2.5.dp,
) {
    val transition = rememberInfiniteTransition(label = "spinner")
    val angle by transition.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart),
        label = "turn",
    )
    Spacer(
        modifier
            .size(size)
            .graphicsLayer { rotationZ = angle }
            .drawWithCache {
                val stroke = strokeWidth.toPx()
                val arcStroke = Stroke(stroke, cap = StrokeCap.Round)
                val topLeft = Offset(stroke / 2f, stroke / 2f)
                val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
                onDrawBehind {
                    drawArc(
                        color = color,
                        startAngle = -90f,
                        sweepAngle = 270f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = arcStroke,
                    )
                }
            },
    )
}

/** Ring that fills like a progress bar. */
@Composable
fun IrisCircularProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    color: Color = IrisTheme.colors.accent,
    trackColor: Color = IrisTheme.colors.trackEmpty,
    strokeWidth: Dp = 4.dp,
) {
    val shown by animateFloatAsState(progress.coerceIn(0f, 1f), ProgressSpring, label = "ringProgress")
    Spacer(
        modifier
            .size(size)
            .drawWithCache {
                val stroke = strokeWidth.toPx()
                val trackStroke = Stroke(stroke)
                val fillStroke = Stroke(stroke, cap = StrokeCap.Round)
                val topLeft = Offset(stroke / 2f, stroke / 2f)
                val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
                onDrawBehind {
                    drawArc(trackColor, 0f, 360f, false, topLeft, arcSize, style = trackStroke)
                    drawArc(color, -90f, 360f * shown, false, topLeft, arcSize, style = fillStroke)
                }
            },
    )
}
