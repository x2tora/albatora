package dev.irisui.effects

import android.graphics.BlurMaskFilter
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/**
 * A soft drop shadow rendered once into a cached offscreen [GraphicsLayer] with a Gaussian [BlurMaskFilter].
 * Subsequent scroll and animation frames replay the cached layer as a single GPU texture blit.
 *
 * The shadow sits behind the element. With [cutOut] (the default) the area under the element is cleared once inside the
 * cached layer, so that the shadow does not darken a translucent surface such as glass; turn it off for opaque elements
 * to save the clear pass. Give the parent some room and do not clip it, the shadow is drawn outside the bounds.
 */
fun Modifier.softShadow(
    shape: Shape,
    blur: Dp = 20.dp,
    color: Color = Color.Black.copy(alpha = 0.22f),
    offsetY: Dp = 6.dp,
    offsetX: Dp = 0.dp,
    spread: Dp = 0.dp,
    cutOut: Boolean = true,
): Modifier = this.drawWithCache {
    if (size.width <= 0f || size.height <= 0f || color.alpha <= 0f) {
        return@drawWithCache onDrawBehind {}
    }
    val outline = shape.createOutline(size, layoutDirection, this)
    val blurPx = blur.toPx().coerceAtLeast(1f)
    val blurRadius = (blurPx * 0.65f).coerceAtLeast(1f)
    val spreadPx = spread.toPx()
    val offset = Offset(offsetX.toPx(), offsetY.toPx())

    val pad = ceil(blurRadius * 2.5f + spreadPx.coerceAtLeast(0f)).toInt() + 4
    val leftPad = pad + ceil((-offset.x).coerceAtLeast(0f)).toInt()
    val topPad = pad + ceil((-offset.y).coerceAtLeast(0f)).toInt()
    val rightPad = pad + ceil(offset.x.coerceAtLeast(0f)).toInt()
    val bottomPad = pad + ceil(offset.y.coerceAtLeast(0f)).toInt()
    val layerW = ceil(size.width).toInt() + leftPad + rightPad
    val layerH = ceil(size.height).toInt() + topPad + bottomPad

    val cutPath = if (cutOut) Path().apply { addOutline(outline) } else null
    val shadowPath = when (outline) {
        is Outline.Generic -> outline.path
        is Outline.Rounded -> {
            val r = outline.roundRect
            Path().apply {
                addRoundRect(
                    RoundRect(
                        r.left - spreadPx,
                        r.top - spreadPx,
                        r.right + spreadPx,
                        r.bottom + spreadPx,
                        CornerRadius((r.topLeftCornerRadius.x + spreadPx).coerceAtLeast(0f), (r.topLeftCornerRadius.y + spreadPx).coerceAtLeast(0f)),
                        CornerRadius((r.topRightCornerRadius.x + spreadPx).coerceAtLeast(0f), (r.topRightCornerRadius.y + spreadPx).coerceAtLeast(0f)),
                        CornerRadius((r.bottomRightCornerRadius.x + spreadPx).coerceAtLeast(0f), (r.bottomRightCornerRadius.y + spreadPx).coerceAtLeast(0f)),
                        CornerRadius((r.bottomLeftCornerRadius.x + spreadPx).coerceAtLeast(0f), (r.bottomLeftCornerRadius.y + spreadPx).coerceAtLeast(0f)),
                    ),
                )
            }
        }
        is Outline.Rectangle -> {
            val r = outline.rect
            Path().apply {
                addRoundRect(
                    RoundRect(
                        r.left - spreadPx,
                        r.top - spreadPx,
                        r.right + spreadPx,
                        r.bottom + spreadPx,
                        CornerRadius(spreadPx.coerceAtLeast(0f)),
                    ),
                )
            }
        }
    }

    val paint = Paint().apply {
        isAntiAlias = true
        this.color = color
        asFrameworkPaint().maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
    }

    val cached = obtainGraphicsLayer()
    cached.compositingStrategy = CompositingStrategy.Offscreen
    val genericScaleX = if (outline is Outline.Generic && spreadPx != 0f && size.width > 0f) {
        ((size.width + 2f * spreadPx) / size.width).coerceAtLeast(0f)
    } else 1f
    val genericScaleY = if (outline is Outline.Generic && spreadPx != 0f && size.height > 0f) {
        ((size.height + 2f * spreadPx) / size.height).coerceAtLeast(0f)
    } else 1f

    val outerCenter = size.center
    cached.record(this, layoutDirection, IntSize(layerW, layerH)) {
        withTransform({
            translate(leftPad + offset.x, topPad + offset.y)
            if (genericScaleX != 1f || genericScaleY != 1f) {
                scale(genericScaleX, genericScaleY, outerCenter)
            }
        }) {
            drawContext.canvas.drawPath(shadowPath, paint)
        }
        if (cutPath != null) {
            translate(leftPad.toFloat(), topPad.toFloat()) {
                drawPath(cutPath, Color.Black, blendMode = BlendMode.Clear)
            }
        }
    }

    onDrawBehind {
        translate(-leftPad.toFloat(), -topPad.toFloat()) {
            drawLayer(cached)
        }
    }
}

/**
 * Opacity of every layer, index 0 being the core (the outline itself) and `layers` the outermost. The layers lie on top of each
 * other, so what is seen in the band of layer k is `1 - prod(1 - a_j)` for all j >= k: this is solved from the outside in so that
 * the total follows `peak * (1 - smoothstep(distance / blur))`.
 */
internal fun layerAlphas(peak: Float, layers: Int): FloatArray {
    val a = FloatArray(layers + 1)
    fun target(k: Int): Float {
        if (k > layers) return 0f
        if (k == 0) return peak
        val t = (k - 0.5f) / layers
        val s = t * t * (3f - 2f * t)
        return peak * (1f - s)
    }
    for (k in layers downTo 0) {
        val inner = 1f - target(k)
        val outer = 1f - target(k + 1)
        a[k] = if (outer <= 0f) 0f else (1f - inner / outer).coerceIn(0f, 1f)
    }
    return a
}
