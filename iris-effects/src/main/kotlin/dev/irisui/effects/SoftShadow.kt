package dev.irisui.effects

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.os.Build
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.irisui.core.LocalColorOSColors
import kotlin.math.ceil

/** Unified shadow elevation tiers for borderless Iris surfaces. */
enum class IrisCardElevation {
    Card,
    Hero,
    Overlay,
}

/**
 * Applies the unified neutral-black Iris drop shadow tuned per theme polarity.
 * Implemented as a [ModifierNodeElement] so parent recomposition never re-records the cached shadow texture.
 * Use [enabled] = false on nested cards inside another card, sheet, or dialog to prevent double shadows.
 */
@Stable
fun Modifier.irisCardShadow(
    shape: Shape,
    elevation: IrisCardElevation = IrisCardElevation.Card,
    enabled: Boolean = true,
    cutOut: Boolean = true,
): Modifier = if (!enabled) this else this.then(IrisCardShadowElement(shape, elevation, cutOut))

private data class IrisCardShadowElement(
    val shape: Shape,
    val elevation: IrisCardElevation,
    val cutOut: Boolean,
) : ModifierNodeElement<IrisCardShadowNode>() {
    override fun create() = IrisCardShadowNode(shape, elevation, cutOut)
    override fun update(node: IrisCardShadowNode) {
        if (node.shape != shape || node.elevation != elevation || node.cutOut != cutOut) {
            node.shape = shape
            node.elevation = elevation
            node.cutOut = cutOut
            node.invalidateDraw()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "irisCardShadow"
    }
}

private class IrisCardShadowNode(
    var shape: Shape,
    var elevation: IrisCardElevation,
    var cutOut: Boolean,
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    private val cache = ShadowLayerCache()

    override fun onDetach() {
        cache.release(requireGraphicsContext())
    }

    override fun ContentDrawScope.draw() {
        val isDark = currentValueOf(LocalColorOSColors).isDark
        val blur: Dp
        val offsetY: Dp
        val alpha: Float
        when (elevation) {
            IrisCardElevation.Card -> {
                blur = 14.dp
                offsetY = 4.dp
                alpha = if (isDark) 0.26f else 0.075f
            }
            IrisCardElevation.Hero -> {
                blur = 16.dp
                offsetY = 5.dp
                alpha = if (isDark) 0.30f else 0.09f
            }
            IrisCardElevation.Overlay -> {
                blur = 22.dp
                offsetY = 8.dp
                alpha = if (isDark) 0.42f else 0.16f
            }
        }
        cache.drawBehind(
            scope = this,
            context = requireGraphicsContext(),
            shape = shape,
            blur = blur,
            color = Color.Black.copy(alpha = alpha),
            offsetX = 0.dp,
            offsetY = offsetY,
            spread = 0.dp,
            cutOut = cutOut,
        )
        drawContent()
    }
}

/**
 * A soft drop shadow that looks the same on every Android version from 26 on.
 * Recorded ONCE into a cached [GraphicsLayer] inside a [Modifier.Node] so recompositions,
 * scrolling, and redraws blit a single GPU quad with zero per-frame path clips or allocations.
 */
@Stable
fun Modifier.softShadow(
    shape: Shape,
    blur: Dp = 20.dp,
    color: Color = Color.Black.copy(alpha = 0.22f),
    offsetY: Dp = 6.dp,
    offsetX: Dp = 0.dp,
    spread: Dp = 0.dp,
    cutOut: Boolean = true,
): Modifier = this.then(SoftShadowElement(shape, blur, color, offsetX, offsetY, spread, cutOut))

private data class SoftShadowElement(
    val shape: Shape,
    val blur: Dp,
    val color: Color,
    val offsetX: Dp,
    val offsetY: Dp,
    val spread: Dp,
    val cutOut: Boolean,
) : ModifierNodeElement<SoftShadowNode>() {
    override fun create() = SoftShadowNode(shape, blur, color, offsetX, offsetY, spread, cutOut)
    override fun update(node: SoftShadowNode) {
        if (node.shape != shape || node.blur != blur || node.color != color ||
            node.offsetX != offsetX || node.offsetY != offsetY || node.spread != spread || node.cutOut != cutOut
        ) {
            node.shape = shape
            node.blur = blur
            node.color = color
            node.offsetX = offsetX
            node.offsetY = offsetY
            node.spread = spread
            node.cutOut = cutOut
            node.invalidateDraw()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "softShadow"
    }
}

private class SoftShadowNode(
    var shape: Shape,
    var blur: Dp,
    var color: Color,
    var offsetX: Dp,
    var offsetY: Dp,
    var spread: Dp,
    var cutOut: Boolean,
) : Modifier.Node(), DrawModifierNode {
    private val cache = ShadowLayerCache()

    override fun onDetach() {
        cache.release(requireGraphicsContext())
    }

    override fun ContentDrawScope.draw() {
        cache.drawBehind(
            scope = this,
            context = requireGraphicsContext(),
            shape = shape,
            blur = blur,
            color = color,
            offsetX = offsetX,
            offsetY = offsetY,
            spread = spread,
            cutOut = cutOut,
        )
        drawContent()
    }
}

private class ShadowLayerCache {
    private var layer: GraphicsLayer? = null
    private var lastSize = Size.Unspecified
    private var lastLayoutDirection: LayoutDirection? = null
    private var lastDensity = Float.NaN
    private var lastShape: Shape? = null
    private var lastBlur = Dp.Unspecified
    private var lastColor = Color.Unspecified
    private var lastOffsetX = Dp.Unspecified
    private var lastOffsetY = Dp.Unspecified
    private var lastSpread = Dp.Unspecified
    private var lastCutOut = false
    private var padLeft = 0
    private var padTop = 0

    fun release(context: androidx.compose.ui.graphics.GraphicsContext) {
        layer?.let { context.releaseGraphicsLayer(it) }
        layer = null
        lastSize = Size.Unspecified
        lastShape = null
    }

    fun drawBehind(
        scope: DrawScope,
        context: androidx.compose.ui.graphics.GraphicsContext,
        shape: Shape,
        blur: Dp,
        color: Color,
        offsetX: Dp,
        offsetY: Dp,
        spread: Dp,
        cutOut: Boolean,
    ) {
        val sz = scope.size
        if (sz.width <= 0f || sz.height <= 0f || color.alpha <= 0f) return
        val dir = scope.layoutDirection
        val dens = scope.density
        var cached = layer
        if (cached == null || sz != lastSize || dir != lastLayoutDirection || dens != lastDensity ||
            shape != lastShape || blur != lastBlur || color != lastColor ||
            offsetX != lastOffsetX || offsetY != lastOffsetY || spread != lastSpread || cutOut != lastCutOut
        ) {
            if (cached == null) {
                cached = context.createGraphicsLayer()
                layer = cached
            }
            val outline = shape.createOutline(sz, dir, scope)
            val blurPx = with(scope) { blur.toPx() }.coerceAtLeast(1f)
            val spreadPx = with(scope) { spread.toPx() }
            val ox = with(scope) { offsetX.toPx() }
            val oy = with(scope) { offsetY.toPx() }
            val offset = Offset(ox, oy)
            val margin = ceil(blurPx * 1.75f + spreadPx.coerceAtLeast(0f)).toInt() + 2
            val pL = margin + ceil((-ox).coerceAtLeast(0f)).toInt()
            val pT = margin + ceil((-oy).coerceAtLeast(0f)).toInt()
            val pR = margin + ceil(ox.coerceAtLeast(0f)).toInt()
            val pB = margin + ceil(oy.coerceAtLeast(0f)).toInt()
            val layerW = ceil(sz.width).toInt() + pL + pR
            val layerH = ceil(sz.height).toInt() + pT + pB

            val basePath = Path().apply { addOutline(outline) }
            val cutPath = if (cutOut) basePath else null

            with(scope) {
                cached.record(size = IntSize(layerW, layerH)) {
                    translate(left = pL.toFloat(), top = pT.toFloat()) {
                    fun paintShadow() {
                        if (Build.VERSION.SDK_INT >= 28) {
                            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                this.color = color.toArgb()
                                maskFilter = BlurMaskFilter(
                                    (blurPx * 0.52f).coerceAtLeast(1f),
                                    BlurMaskFilter.Blur.NORMAL,
                                )
                                if (spreadPx > 0f) {
                                    style = Paint.Style.FILL_AND_STROKE
                                    strokeWidth = spreadPx * 2f
                                    strokeJoin = Paint.Join.ROUND
                                } else {
                                    style = Paint.Style.FILL
                                }
                            }
                            val androidPath = basePath.asAndroidPath()
                            drawIntoCanvas { canvas ->
                                val native = canvas.nativeCanvas
                                native.save()
                                native.translate(ox, oy)
                                if (spreadPx < 0f && sz.width > 0f && sz.height > 0f) {
                                    val sx = ((sz.width + 2f * spreadPx) / sz.width).coerceAtLeast(0f)
                                    val sy = ((sz.height + 2f * spreadPx) / sz.height).coerceAtLeast(0f)
                                    native.scale(sx, sy, sz.width / 2f, sz.height / 2f)
                                }
                                native.drawPath(androidPath, paint)
                                native.restore()
                            }
                        } else {
                            val layerPath = Path()
                            val inner = minOf(blurPx / 2f, sz.minDimension * 0.4f)
                            val range = inner + blurPx
                            val layers = ceil(range / with(this) { 1.dp.toPx() }).toInt().coerceIn(6, 56)
                            val alphas = layerAlphas(color.alpha, layers)
                            fun drawLayerStep(grow: Float, alpha: Float) {
                                if (alpha <= 0f) return
                                val c = color.copy(alpha = alpha)
                                when (outline) {
                                    is Outline.Generic -> {
                                        translateAndDraw(outline.path, offset, c, grow, sz)
                                    }
                                    is Outline.Rounded -> {
                                        val r = outline.roundRect
                                        val g = RoundRect(
                                            r.left - grow + offset.x, r.top - grow + offset.y, r.right + grow + offset.x, r.bottom + grow + offset.y,
                                            CornerRadius((r.topLeftCornerRadius.x + grow).coerceAtLeast(0f), (r.topLeftCornerRadius.y + grow).coerceAtLeast(0f)),
                                            CornerRadius((r.topRightCornerRadius.x + grow).coerceAtLeast(0f), (r.topRightCornerRadius.y + grow).coerceAtLeast(0f)),
                                            CornerRadius((r.bottomRightCornerRadius.x + grow).coerceAtLeast(0f), (r.bottomRightCornerRadius.y + grow).coerceAtLeast(0f)),
                                            CornerRadius((r.bottomLeftCornerRadius.x + grow).coerceAtLeast(0f), (r.bottomLeftCornerRadius.y + grow).coerceAtLeast(0f)),
                                        )
                                        layerPath.rewind()
                                        layerPath.addRoundRect(g)
                                        drawPath(layerPath, c)
                                    }
                                    is Outline.Rectangle -> {
                                        val r = outline.rect
                                        val g = RoundRect(
                                            r.left - grow + offset.x, r.top - grow + offset.y, r.right + grow + offset.x, r.bottom + grow + offset.y,
                                            CornerRadius(grow.coerceAtLeast(0f)),
                                        )
                                        layerPath.rewind()
                                        layerPath.addRoundRect(g)
                                        drawPath(layerPath, c)
                                    }
                                }
                            }
                            for (k in layers downTo 0) drawLayerStep(spreadPx - inner + range * k / layers, alphas[k])
                        }
                    }
                    if (cutPath != null) {
                        clipPath(cutPath, ClipOp.Difference) { paintShadow() }
                    } else {
                        paintShadow()
                    }
                }
            }
            }
            padLeft = pL
            padTop = pT
            lastSize = sz
            lastLayoutDirection = dir
            lastDensity = dens
            lastShape = shape
            lastBlur = blur
            lastColor = color
            lastOffsetX = offsetX
            lastOffsetY = offsetY
            lastSpread = spread
            lastCutOut = cutOut
        }
        scope.translate(left = -padLeft.toFloat(), top = -padTop.toFloat()) {
            drawLayer(cached)
        }
    }
}

/**
 * Opacity of every layer, index 0 being the core (the outline itself) and `layers` the outermost.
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

private fun DrawScope.translateAndDraw(path: Path, offset: Offset, color: Color, grow: Float, size: Size) {
    withTransform({ translate(offset.x, offset.y) }) {
        if (grow < 0f) {
            val sx = ((size.width + 2f * grow) / size.width).coerceAtLeast(0f)
            val sy = ((size.height + 2f * grow) / size.height).coerceAtLeast(0f)
            withTransform({ scale(sx, sy, size.center) }) { drawPath(path, color) }
        } else {
            drawPath(path, color)
            if (grow > 0f) clipPath(path, ClipOp.Difference) {
                drawPath(path, color, style = Stroke(width = grow * 2f, join = StrokeJoin.Round))
            }
        }
    }
}
