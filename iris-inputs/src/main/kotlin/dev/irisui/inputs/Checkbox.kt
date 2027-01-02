package dev.irisui.inputs

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.irisui.core.IrisTheme
import dev.irisui.effects.TouchDragAxes
import dev.irisui.effects.touchMotion
import kotlin.math.PI

private fun response(seconds: Float) = (2.0 * PI / seconds).let { (it * it).toFloat() }

private val CheckFillSpring = spring<Color>(1f, response(0.28f))
private val CheckProgressSpring = spring<Float>(1f, response(0.34f))
private val RadioProgressSpring = spring<Float>(1f, response(0.3f))

/**
 * Rounded-square checkbox, 18 dp inside a 48 dp touch area when interactive (30 dp when display-only inside a clickable
 * row): caches check [Path], [PathMeasure], and [Stroke] inside [drawWithCache].
 */
@Composable
fun IrisCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = IrisTheme.colors
    val fill by animateColorAsState(if (checked) colors.accent else colors.accent.copy(alpha = 0f), CheckFillSpring, label = "checkFill")
    val border by animateColorAsState(if (checked) colors.accent else colors.contentTertiary, CheckFillSpring, label = "checkBorder")
    val check by animateFloatAsState(if (checked) 1f else 0f, CheckProgressSpring, label = "checkProgress")

    Box(
        modifier
            .size(if (onCheckedChange != null) 48.dp else 30.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .touchMotion(enabled = enabled && onCheckedChange != null, dragAxes = TouchDragAxes.None, claimAxes = TouchDragAxes.None, highlightAlpha = 0f)
            .toggleable(
                value = checked,
                enabled = enabled && onCheckedChange != null,
                role = Role.Checkbox,
                interactionSource = null,
                indication = null,
                onValueChange = { onCheckedChange?.invoke(it) },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            Modifier.size(18.dp).drawWithCache {
                val strokeWidth = 1.67.dp.toPx()
                val radius = CornerRadius(5.dp.toPx())
                val borderTopLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                val borderSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val borderStroke = Stroke(strokeWidth)
                val w = size.width
                val fullPath = Path().apply {
                    moveTo(0.22f * w, 0.50f * w)
                    lineTo(0.44f * w, 0.70f * w)
                    lineTo(0.81f * w, 0.31f * w)
                }
                val measure = PathMeasure().apply { setPath(fullPath, false) }
                val totalLength = measure.length
                val partial = Path()
                val checkStroke = Stroke(1.33.dp.toPx(), cap = StrokeCap.Square, join = StrokeJoin.Miter)
                onDrawBehind {
                    drawRoundRect(fill, cornerRadius = radius)
                    if (check < 1f) {
                        drawRoundRect(
                            border,
                            topLeft = borderTopLeft,
                            size = borderSize,
                            cornerRadius = radius,
                            style = borderStroke,
                        )
                    }
                    if (check > 0f) {
                        partial.rewind()
                        measure.getSegment(0f, totalLength * check, partial, true)
                        drawPath(partial, colors.onAccent, style = checkStroke)
                    }
                }
            },
        )
    }
}

/**
 * Radio button: 20 dp. Selected it is an accent disc with a white 12 dp dot, unselected a 1.7 dp ring.
 */
@Composable
fun IrisRadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = IrisTheme.colors
    val progress by animateFloatAsState(if (selected) 1f else 0f, RadioProgressSpring, label = "radio")
    Box(
        modifier
            .size(if (onClick != null) 48.dp else 30.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .touchMotion(enabled = enabled && onClick != null, dragAxes = TouchDragAxes.None, claimAxes = TouchDragAxes.None, highlightAlpha = 0f)
            .toggleable(
                value = selected,
                enabled = enabled && onClick != null,
                role = Role.RadioButton,
                interactionSource = null,
                indication = null,
                onValueChange = { if (it) onClick?.invoke() },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            Modifier.size(20.dp).drawWithCache {
                val r = size.width / 2f
                val ring = 1.67.dp.toPx()
                val ringStroke = Stroke(ring)
                val dotR = 6.dp.toPx()
                onDrawBehind {
                    if (progress < 1f) {
                        drawCircle(colors.contentTertiary.copy(alpha = colors.contentTertiary.alpha * (1f - progress)), r - ring / 2f, style = ringStroke)
                    }
                    if (progress > 0f) {
                        drawCircle(colors.accent.copy(alpha = progress), r * (0.7f + 0.3f * progress))
                        drawCircle(Color.White.copy(alpha = progress), dotR * progress)
                    }
                }
            },
        )
    }
}
