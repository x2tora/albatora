package dev.irisui.effects

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.CompositingStrategy as LayerCompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.irisui.core.IrisTheme
import kotlin.math.ceil

/**
 * The content that glass surfaces blur. Mark the page content with [backdropSource] and put the
 * glass surfaces next to it (as siblings that are drawn later), never inside it.
 */
@Stable
class Backdrop internal constructor(
    internal val layer: GraphicsLayer,
    internal val isModal: Boolean = false,
) {
    internal var sourcePosition: Offset by mutableStateOf(Offset.Zero)

    /** Bumped whenever the source was drawn, so glass nodes that live in their own layer redraw. */
    internal var version: Int by mutableIntStateOf(0)
    internal var readerCount: Int by mutableIntStateOf(0)
    internal var scale: Float = 1f
    private var counter = 0

    internal fun addReader() {
        readerCount += 1
    }

    internal fun removeReader() {
        readerCount = (readerCount - 1).coerceAtLeast(0)
    }

    internal fun markDirty() {
        counter += 1
        version = counter
    }
}

private var backdropRecordingDepth = 0

/**
 * Creates and remembers a [Backdrop]: mark the content to blur with [backdropSource] and draw glass surfaces above it with [glass].
 * `IrisApp` and the scaffolds do this for you.
 */
@Composable
fun rememberBackdrop(isModal: Boolean = false): Backdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer, isModal) { Backdrop(layer, isModal) }
}

/** Backdrop that glass surfaces use when none is passed explicitly. Scaffolds provide it. */
val LocalBackdrop = compositionLocalOf<Backdrop?> { null }

/** Records this content into [backdrop] (and still draws it normally). */
fun Modifier.backdropSource(
    backdrop: Backdrop,
    enabled: () -> Boolean = { true },
    captureKey: (() -> Any?)? = null,
): Modifier = this.then(BackdropSourceElement(backdrop, enabled, captureKey))

private data class BackdropSourceElement(
    val backdrop: Backdrop,
    val enabled: () -> Boolean,
    val captureKey: (() -> Any?)?,
) : ModifierNodeElement<BackdropSourceNode>() {
    override fun create() = BackdropSourceNode(backdrop, enabled, captureKey)
    override fun update(node: BackdropSourceNode) {
        node.backdrop = backdrop
        node.enabled = enabled
        node.captureKey = captureKey
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "backdropSource"
    }
}

private class BackdropSourceNode(
    var backdrop: Backdrop,
    var enabled: () -> Boolean,
    var captureKey: (() -> Any?)?,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

    private var lastCaptureKey: Any? = null
    private var lastCaptureW = 0
    private var lastCaptureH = 0
    private var hadReaders = false
    private var hasRecordedOnce = false
    private var sourceLayer: GraphicsLayer? = null

    override fun onDetach() {
        sourceLayer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        sourceLayer = null
        hadReaders = false
        hasRecordedOnce = false
        lastCaptureKey = null
        lastCaptureW = 0
        lastCaptureH = 0
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val p = coordinates.positionInRoot()
        if (backdrop.sourcePosition != p) {
            backdrop.sourcePosition = p
        }
    }

    override fun ContentDrawScope.draw() {
        // Always read captureKey before early returns so Compose keeps observing snapshot changes.
        val key = captureKey?.invoke()
        val readers = backdrop.readerCount
        if (readers <= 0) {
            hadReaders = false
            drawContent()
            return
        }
        if (Build.VERSION.SDK_INT < 31 || backdropRecordingDepth > 0) {
            drawContent()
            return
        }
        val w = size.width.toInt()
        val h = size.height.toInt()
        if (w <= 0 || h <= 0) {
            drawContent()
            return
        }
        val shouldRecord = if (captureKey != null) {
            if (key == null) {
                lastCaptureKey = null
                false
            } else {
                !hadReaders || !hasRecordedOnce || key !== lastCaptureKey || w != lastCaptureW || h != lastCaptureH
            }
        } else if (backdrop.isModal) {
            !hadReaders || !hasRecordedOnce || w != lastCaptureW || h != lastCaptureH
        } else {
            enabled()
        }
        if (!shouldRecord) {
            drawContent()
            return
        }
        val srcLayer = sourceLayer ?: requireGraphicsContext().createGraphicsLayer().also {
            it.compositingStrategy = LayerCompositingStrategy.Auto
            sourceLayer = it
        }
        val captureScale = 0.5f
        val bw = ceil(size.width * captureScale).toInt().coerceAtLeast(1)
        val bh = ceil(size.height * captureScale).toInt().coerceAtLeast(1)
        backdrop.layer.compositingStrategy = LayerCompositingStrategy.Offscreen
        backdrop.scale = captureScale
        backdropRecordingDepth++
        try {
            // Single-pass capture: execute drawContent() ONCE into sourceLayer, then reuse it for
            // both the screen output and the downscaled backdrop layer.
            srcLayer.record(IntSize(ceil(size.width).toInt().coerceAtLeast(1), ceil(size.height).toInt().coerceAtLeast(1))) {
                this@draw.drawContent()
            }
            drawLayer(srcLayer)
            backdrop.layer.record(IntSize(bw, bh)) {
                withTransform({ scale(scaleX = captureScale, scaleY = captureScale, pivot = Offset.Zero) }) {
                    drawLayer(srcLayer)
                }
            }
        } finally {
            backdropRecordingDepth--
        }
        lastCaptureKey = key
        lastCaptureW = w
        lastCaptureH = h
        hadReaders = true
        hasRecordedOnce = true
        backdrop.markDirty()
    }
}

/** Direction in which a surface fades out (progressive blur for top and bottom bars). */
enum class GlassFade { TowardsBottom, TowardsTop }

/**
 * Everything that makes up a glass surface: the [material] (blur plus colour layers, see [GlassMaterial]) and the edge
 * decoration (rim light and the soft light along the inner bottom edge). Without a [material] the older recipe applies:
 * a plain Gaussian [blur] covered by a flat [tint].
 */
@Immutable
data class GlassStyle(
    val blur: Dp = 24.dp,
    /** Flat colour drawn over the blurred backdrop, only used when there is no [material]. */
    val tint: Color = Color.Transparent,
    val rimHighlight: Color = Color.Transparent,
    val rimShade: Color = Color.Transparent,
    val rimWidth: Dp = 1.dp,
    /** How far the rim runs down from the top and up from the bottom; unspecified: 30 % of the height each. */
    val rimReach: Dp = Dp.Unspecified,
    /**
     * Soft light that spills inwards from the edge of the glass (white with a small alpha). It is strongest at the
     * bottom edge ([edgeGlowBottom]) and weaker at the top ([edgeGlowTop]); the two colours are blended in between and
     * the light fades out with a Gaussian of [edgeGlowRadius].
     */
    val edgeGlowTop: Color = Color.Transparent,
    val edgeGlowBottom: Color = Color.Transparent,
    val edgeGlowRadius: Dp = 8.dp,
    /** Extra light along the bottom edge that reaches further inwards than the rest ([bottomGlowRadius]). */
    val bottomGlow: Color = Color.Transparent,
    val bottomGlowRadius: Dp = 12.dp,
    /**
     * Light that spills out below the glass (the pill and the round toolbar buttons have it): the outline of the shape,
     * moved down by [outerGlowOffset] and blurred with [outerGlowRadius], drawn behind the glass.
     */
    val outerGlow: Color = Color.Transparent,
    val outerGlowOffset: Dp = 2.dp,
    val outerGlowRadius: Dp = 1.2.dp,
    val material: GlassMaterial? = null,
    /** What the page behind the glass looks like where no real backdrop can be blurred (no backdrop, API < 31). */
    val fallbackBackdrop: Color = Color.Black,
)

/**
 * Ready-made [GlassStyle]s for the glass surfaces of ColorOS 17 (bottom pill, toolbar buttons, popup menu, dialog, bottom sheet, search bar)
 * and builders for your own.
 */
object GlassDefaults {
    private val baseBorderless = GlassStyle(
        rimHighlight = Color.Transparent,
        rimShade = Color.Transparent,
        rimWidth = 0.dp,
        edgeGlowTop = Color.Transparent,
        edgeGlowBottom = Color.Transparent,
        edgeGlowRadius = 0.dp,
        bottomGlow = Color.Transparent,
        bottomGlowRadius = 0.dp,
        outerGlow = Color.Transparent,
        outerGlowOffset = 0.dp,
        outerGlowRadius = 0.dp,
    )

    /** Floating surfaces with a flat tint: round glass buttons in custom layouts, demo panels. */
    @Composable
    fun surface(blur: Dp = 22.dp, tintAlpha: Float = 0.78f): GlassStyle {
        val c = IrisTheme.colors
        return remember(c.glass, blur, tintAlpha) {
            baseBorderless.copy(blur = blur, tint = c.glass.copy(alpha = tintAlpha))
        }
    }

    /** Any glass surface built from a [GlassMaterial], with the rim of the floating surfaces. */
    @Composable
    fun surface(material: GlassMaterial): GlassStyle {
        val bg = IrisTheme.colors.background
        return remember(material, bg) {
            baseBorderless.copy(material = material, fallbackBackdrop = bg)
        }
    }

    /** The floating bottom navigation pill. */
    @Composable
    fun bottomBar(): GlassStyle = surface(GlassMaterials.bottomBar(IrisTheme.colors.isDark))

    /** Round glass buttons in toolbars. Their rim is fainter than the pill's. */
    @Composable
    fun toolbarButton(): GlassStyle = surface(GlassMaterials.topBar(IrisTheme.colors.isDark))

    /** Popup menus: clean borderless frosted glass panel. */
    @Composable
    fun popup(): GlassStyle = surface(GlassMaterials.popup(IrisTheme.colors.isDark))

    /** Dialog panel (strong blur, translucent colour layers). */
    @Composable
    fun dialog(): GlassStyle = surface(GlassMaterials.dialog(IrisTheme.colors.isDark))

    /** Bottom sheet panel: the strongest blur of the system, borderless. */
    @Composable
    fun bottomSheet(): GlassStyle = surface(GlassMaterials.bottomSheet(IrisTheme.colors.isDark))

    /** Search field: the top bar colours without any blur. */
    @Composable
    fun searchBar(): GlassStyle = surface(GlassMaterials.searchBar(IrisTheme.colors.isDark))
}

/**
 * Turns this element into a glass surface: it draws a blurred copy of [backdrop] clipped to
 * [shape], runs it through the colour layers of the material and adds a light rim. Without a backdrop (or below
 * API 31) the material is drawn as the flat colour it has over [GlassStyle.fallbackBackdrop].
 */
@Composable
fun Modifier.glass(
    shape: Shape,
    style: GlassStyle = GlassDefaults.bottomBar(),
    backdrop: Backdrop? = LocalBackdrop.current,
    enabled: () -> Boolean = { true },
): Modifier = this.then(GlassElement(backdrop, shape, style, enabled))

private data class GlassElement(
    val backdrop: Backdrop?,
    val shape: Shape,
    val style: GlassStyle,
    val enabled: () -> Boolean,
) : ModifierNodeElement<GlassNode>() {
    override fun create() = GlassNode(backdrop, shape, style, enabled)
    override fun update(node: GlassNode) {
        val backdropChanged = node.backdrop !== backdrop
        val shapeChanged = node.shape != shape
        val styleChanged = node.style != style
        val enabledChanged = node.enabled !== enabled
        node.backdrop = backdrop
        node.shape = shape
        node.style = style
        node.enabled = enabled
        if (backdropChanged) {
            node.invalidateBackdropCache()
        }
        if (node.isAttached) {
            node.syncReaderRegistration(true)
        }
        if (backdropChanged || shapeChanged || styleChanged || enabledChanged) {
            node.invalidateDraw()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "glass"
    }
}

/**
 * Light that spills inwards from the edge of a glass shape: the area outside the shape is filled with a vertical
 * gradient, blurred with a Gaussian and clipped to the shape (a half plane blurred this way fades out like
 * `1 - Φ(d / sigma)`, which is the profile measured on the real popups). The layer is only recorded again when the
 * size, shape or colours change.
 */
private class EdgeLight {
    private var graphicsContext: GraphicsContext? = null
    private var layer: GraphicsLayer? = null
    private var lastSigma = -1f
    private var lastSize = IntSize.Zero
    private var lastColorTop = Color.Unspecified
    private var lastColorMid = Color.Unspecified
    private var lastColorBottom = Color.Unspecified
    private var lastPos0 = -1f
    private var lastPos1 = -1f
    private var lastPos2 = -1f
    private var lastShape: Shape? = null

    fun attach(context: GraphicsContext) {
        graphicsContext = context
    }

    fun detach(context: GraphicsContext) {
        layer?.let { context.releaseGraphicsLayer(it) }
        layer = null
        graphicsContext = null
        lastSigma = -1f
        lastColorTop = Color.Unspecified
        lastShape = null
    }

    /** Draws vertical gradient edge light across 3 stops without per-frame list/pair allocations. */
    fun draw(
        scope: ContentDrawScope,
        path: Path,
        shape: Shape,
        sigmaPx: Float,
        c0: Color,
        c1: Color,
        c2: Color,
        p0: Float,
        p1: Float,
        p2: Float,
    ) {
        with(scope) {
            val w = ceil(this.size.width).toInt()
            val h = ceil(this.size.height).toInt()
            if (w <= 0 || h <= 0 || sigmaPx <= 0f) return
            if (Build.VERSION.SDK_INT < 31) {
                clipPath(path) {
                    drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.6f to Color.Transparent, 1f to c2.copy(alpha = c2.alpha * 0.8f)))
                }
                return
            }
            val layer = this@EdgeLight.layer ?: graphicsContext?.createGraphicsLayer()?.also {
                it.compositingStrategy = LayerCompositingStrategy.Offscreen
                this@EdgeLight.layer = it
            } ?: return
            val scale = when {
                sigmaPx >= 20f -> 0.25f
                sigmaPx >= 10f -> 0.5f
                else -> 1f
            }
            val scaledSigmaPx = sigmaPx * scale
            val scaledW = ceil(w * scale).toInt().coerceAtLeast(1)
            val scaledH = ceil(h * scale).toInt().coerceAtLeast(1)
            val scaledPad = ceil(scaledSigmaPx * 3f).toInt() + 2
            val newSize = IntSize(w, h)
            if (sigmaPx != lastSigma || newSize != lastSize ||
                c0 != lastColorTop || c1 != lastColorMid || c2 != lastColorBottom ||
                p0 != lastPos0 || p1 != lastPos1 || p2 != lastPos2 || shape != lastShape
            ) {
                if (sigmaPx != lastSigma) {
                    layer.renderEffect = androidx.compose.ui.graphics.BlurEffect(scaledSigmaPx, scaledSigmaPx, androidx.compose.ui.graphics.TileMode.Decal)
                }
                layer.record(IntSize(scaledW + 2 * scaledPad, scaledH + 2 * scaledPad)) {
                    translate(scaledPad.toFloat(), scaledPad.toFloat()) {
                        scale(scale, scale, pivot = Offset.Zero) {
                            val padUnscaled = scaledPad / scale
                            val outside = Path().apply {
                                fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
                                addRect(androidx.compose.ui.geometry.Rect(-padUnscaled * 2f, -padUnscaled * 2f, w + padUnscaled * 2f, h + padUnscaled * 2f))
                                addPath(path)
                            }
                            drawPath(
                                outside,
                                Brush.verticalGradient(
                                    p0 to c0, p1 to c1, p2 to c2,
                                    startY = 0f,
                                    endY = h.toFloat(),
                                ),
                            )
                        }
                    }
                }
                lastSigma = sigmaPx
                lastSize = newSize
                lastColorTop = c0
                lastColorMid = c1
                lastColorBottom = c2
                lastPos0 = p0
                lastPos1 = p1
                lastPos2 = p2
                lastShape = shape
            }
            clipPath(path) {
                val inv = 1f / scale
                translate(-scaledPad * inv, -scaledPad * inv) {
                    scale(inv, inv, pivot = Offset.Zero) {
                        drawLayer(layer)
                    }
                }
            }
        }
    }
}

/**
 * Light below a glass shape: its outline moved down and blurred, drawn behind the glass (which covers the part that lies
 * under it). Only recorded again when something it depends on changes.
 */
private class OuterLight {
    private var graphicsContext: GraphicsContext? = null
    private var layer: GraphicsLayer? = null
    private var lastSize = IntSize.Zero
    private var lastColor = Color.Unspecified
    private var lastOffsetPx = Float.NaN
    private var lastShape: Shape? = null
    private var lastSigma = -1f

    fun attach(context: GraphicsContext) {
        graphicsContext = context
    }

    fun detach(context: GraphicsContext) {
        layer?.let { context.releaseGraphicsLayer(it) }
        layer = null
        graphicsContext = null
        lastSize = IntSize.Zero
        lastColor = Color.Unspecified
        lastOffsetPx = Float.NaN
        lastShape = null
        lastSigma = -1f
    }

    fun draw(scope: ContentDrawScope, path: Path, shape: Shape, color: Color, offsetPx: Float, sigmaPx: Float) {
        with(scope) {
            val w = ceil(this.size.width).toInt()
            val h = ceil(this.size.height).toInt()
            if (w <= 0 || h <= 0) return
            if (Build.VERSION.SDK_INT < 31) {
                translate(top = offsetPx) { drawPath(path, color.copy(alpha = color.alpha * 0.6f)) }
                return
            }
            val layer = this@OuterLight.layer ?: graphicsContext?.createGraphicsLayer()?.also {
                it.compositingStrategy = LayerCompositingStrategy.Offscreen
                this@OuterLight.layer = it
            } ?: return
            val scale = when {
                sigmaPx >= 20f -> 0.25f
                sigmaPx >= 10f -> 0.5f
                else -> 1f
            }
            val scaledSigmaPx = sigmaPx * scale
            val scaledW = ceil(w * scale).toInt().coerceAtLeast(1)
            val scaledH = ceil(h * scale).toInt().coerceAtLeast(1)
            val scaledExtra = ceil(offsetPx * scale).toInt()
            val scaledPad = ceil(scaledSigmaPx * 3f).toInt() + 2
            val newSize = IntSize(w, h)
            if (newSize != lastSize || color != lastColor || offsetPx != lastOffsetPx || shape != lastShape || sigmaPx != lastSigma) {
                if (sigmaPx != lastSigma) {
                    layer.renderEffect = if (scaledSigmaPx > 0f) {
                        androidx.compose.ui.graphics.BlurEffect(scaledSigmaPx, scaledSigmaPx, androidx.compose.ui.graphics.TileMode.Decal)
                    } else {
                        null
                    }
                }
                layer.record(IntSize(scaledW + 2 * scaledPad, scaledH + scaledExtra + 2 * scaledPad)) {
                    translate(scaledPad.toFloat(), scaledPad + offsetPx * scale) {
                        scale(scale, scale, pivot = Offset.Zero) {
                            drawPath(path, color)
                        }
                    }
                }
                lastSize = newSize
                lastColor = color
                lastOffsetPx = offsetPx
                lastShape = shape
                lastSigma = sigmaPx
            }
            val inv = 1f / scale
            translate(-scaledPad * inv, -scaledPad * inv) {
                scale(inv, inv, pivot = Offset.Zero) {
                    drawLayer(layer)
                }
            }
        }
    }
}

private class GlassNode(
    var backdrop: Backdrop?,
    var shape: Shape,
    var style: GlassStyle,
    var enabled: () -> Boolean,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

    private var blurLayer: GraphicsLayer? = null
    private val edgeLight = EdgeLight()
    private val bottomLight = EdgeLight()
    private val outerLight = OuterLight()
    private var registeredBackdrop: Backdrop? = null
    private var appliedKey = Long.MIN_VALUE
    private var position = Offset.Zero

    private var cachedOutline: Outline? = null
    private var cachedPath: Path? = null
    private var lastOutlineSize = Size.Unspecified
    private var lastLayoutDirection: LayoutDirection? = null
    private var lastOutlineShape: Shape? = null

    private var cachedRimBrush: Brush? = null
    private var cachedRimStroke: Stroke? = null
    private var cachedRimWidthPx = -1f
    private var cachedFallbackMaterial: GlassMaterial? = null
    private var cachedFallbackBlur = Dp.Unspecified
    private var lastRimHeight = -1f
    private var lastRimHighlight = Color.Unspecified
    private var lastRimShade = Color.Unspecified
    private var lastRimReach = Dp.Unspecified

    private var lastRecordedVersion = -1
    private var lastRecordedOrigin = Offset.Unspecified
    private var lastRecordedLayerSize = IntSize.Zero
    private var lastRecordedFallback = Color.Unspecified
    private var lastRecordedKey = Long.MIN_VALUE
    private var lastRecordedBackdropScale = -1f

    internal fun invalidateBackdropCache() {
        lastRecordedVersion = -1
        lastRecordedBackdropScale = -1f
    }

    internal fun syncReaderRegistration(attached: Boolean) {
        val target = if (attached) backdrop else null
        if (registeredBackdrop === target) return
        registeredBackdrop?.removeReader()
        registeredBackdrop = target
        registeredBackdrop?.addReader()
    }

    override fun onAttach() {
        val context = requireGraphicsContext()
        edgeLight.attach(context)
        bottomLight.attach(context)
        outerLight.attach(context)
        syncReaderRegistration(true)
    }

    override fun onDetach() {
        syncReaderRegistration(false)
        val context = requireGraphicsContext()
        blurLayer?.let { context.releaseGraphicsLayer(it) }
        edgeLight.detach(context)
        bottomLight.detach(context)
        outerLight.detach(context)
        blurLayer = null
        appliedKey = Long.MIN_VALUE
        lastRecordedVersion = -1
        lastRecordedOrigin = Offset.Unspecified
        lastRecordedLayerSize = IntSize.Zero
        lastRecordedFallback = Color.Unspecified
        lastRecordedKey = Long.MIN_VALUE
        lastRecordedBackdropScale = -1f
        cachedOutline = null
        cachedPath = null
        lastOutlineSize = Size.Unspecified
        lastLayoutDirection = null
        lastOutlineShape = null
        cachedRimBrush = null
        cachedRimStroke = null
        cachedRimWidthPx = -1f
        cachedFallbackMaterial = null
        cachedFallbackBlur = Dp.Unspecified
        lastRimHeight = -1f
    }

    private fun ContentDrawScope.drawEdgeGlow(path: Path, st: GlassStyle) {
        val top = st.edgeGlowTop
        val bottom = st.edgeGlowBottom
        if (top.alpha > 0f || bottom.alpha > 0f) {
            val sides = androidx.compose.ui.graphics.lerp(top, bottom, 0.15f)
            edgeLight.draw(this, path, shape, st.edgeGlowRadius.toPx(), top, sides, bottom, 0f, 0.55f, 1f)
        }
        if (st.bottomGlow.alpha > 0f) {
            val clear = st.bottomGlow.copy(alpha = 0f)
            bottomLight.draw(this, path, shape, st.bottomGlowRadius.toPx(), clear, clear, st.bottomGlow, 0f, 0.6f, 1f)
        }
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val p = coordinates.positionInRoot()
        if (p != position) {
            position = p
            invalidateDraw()
        }
    }

    override fun ContentDrawScope.draw() {
        if (!enabled()) {
            drawContent()
            return
        }
        val currentShape = shape
        val outline: Outline
        val path: Path
        val prevOutline = cachedOutline
        val prevPath = cachedPath
        if (prevOutline != null && prevPath != null &&
            size == lastOutlineSize &&
            layoutDirection == lastLayoutDirection &&
            currentShape == lastOutlineShape
        ) {
            outline = prevOutline
            path = prevPath
        } else {
            outline = currentShape.createOutline(size, layoutDirection, this)
            path = outline.toPath()
            cachedOutline = outline
            cachedPath = path
            lastOutlineSize = size
            lastLayoutDirection = layoutDirection
            lastOutlineShape = currentShape
        }
        val st = style
        val material = st.material

        if (st.outerGlow.alpha > 0f) {
            outerLight.draw(this, path, currentShape, st.outerGlow, st.outerGlowOffset.toPx(), st.outerGlowRadius.toPx())
        }

        val b = backdrop
        val wantsBlur = material != null || st.blur > 0.dp
        if (b != null && Build.VERSION.SDK_INT >= 31 && wantsBlur) {
            val layer = blurLayer ?: requireGraphicsContext().createGraphicsLayer().also { blurLayer = it }
            // Reading the version registers a draw dependency on the source.
            val version = b.version
            val effective = material ?: cachedFallbackMaterial?.takeIf { cachedFallbackBlur == st.blur } ?: GlassMaterial(st.blur, emptyList()).also {
                cachedFallbackMaterial = it
                cachedFallbackBlur = st.blur
            }
            val blurPx = effective.blur.toPx()
            val targetScale = when {
                blurPx >= 48f -> 0.25f
                blurPx >= 24f -> 0.35f
                blurPx >= 6f -> 0.5f
                else -> 1f
            }
            layer.compositingStrategy = if (effective.sampleOutside) {
                LayerCompositingStrategy.Offscreen
            } else {
                LayerCompositingStrategy.Auto
            }
            val bScale = b.scale.coerceAtLeast(0.1f)
            val relScale = targetScale / bScale
            val key = effective.effectKey(requireDensity().density) * 31L + targetScale.toBits().toLong()
            if (key != appliedKey) {
                layer.renderEffect = effective.buildRenderEffect(blurPx * targetScale)
                appliedKey = key
            }
            val sourceOrigin = position - b.sourcePosition
            // View level glass blurs exactly the content behind the view and mirrors at its edges. Window level glass
            // (popup, dialog, sheet) is blurred by the compositor, which also sees the content around the panel, so
            // the layer holds a margin of three sigmas of it.
            val pad = if (effective.sampleOutside) ceil(blurPx * 3f).toInt() else 0
            val scaledPad = ceil(pad * targetScale).toInt()
            val scaledW = ceil(size.width * targetScale).toInt().coerceAtLeast(1)
            val scaledH = ceil(size.height * targetScale).toInt().coerceAtLeast(1)
            val layerSize = IntSize(scaledW + 2 * scaledPad, scaledH + 2 * scaledPad)
            if (version != lastRecordedVersion ||
                sourceOrigin != lastRecordedOrigin ||
                layerSize != lastRecordedLayerSize ||
                st.fallbackBackdrop != lastRecordedFallback ||
                key != lastRecordedKey ||
                bScale != lastRecordedBackdropScale
            ) {
                layer.record(layerSize) {
                    drawRect(st.fallbackBackdrop)
                    if (version > 0) {
                        val tx = scaledPad.toFloat() - sourceOrigin.x * targetScale
                        val ty = scaledPad.toFloat() - sourceOrigin.y * targetScale
                        if (relScale == 1f) {
                            translate(left = tx, top = ty) {
                                drawLayer(b.layer)
                            }
                        } else {
                            withTransform({
                                translate(left = tx, top = ty)
                                scale(scaleX = relScale, scaleY = relScale, pivot = Offset.Zero)
                            }) {
                                drawLayer(b.layer)
                            }
                        }
                    }
                }
                lastRecordedVersion = version
                lastRecordedOrigin = sourceOrigin
                lastRecordedLayerSize = layerSize
                lastRecordedFallback = st.fallbackBackdrop
                lastRecordedKey = key
                lastRecordedBackdropScale = bScale
            }
            clipPath(path) {
                if (targetScale == 1f) {
                    translate(left = -scaledPad.toFloat(), top = -scaledPad.toFloat()) {
                        drawLayer(layer)
                    }
                } else {
                    val invScale = 1f / targetScale
                    withTransform({
                        translate(left = -scaledPad * invScale, top = -scaledPad * invScale)
                        scale(scaleX = invScale, scaleY = invScale, pivot = Offset.Zero)
                    }) {
                        drawLayer(layer)
                    }
                }
            }
        } else if (material != null) {
            drawOutline(outline, color = material.over(st.fallbackBackdrop))
        }

        if (st.tint != Color.Transparent) {
            drawOutline(outline, color = st.tint)
        }
        if (st.edgeGlowTop.alpha > 0f || st.edgeGlowBottom.alpha > 0f || st.bottomGlow.alpha > 0f) {
            drawEdgeGlow(path, st)
        }

        val rimW = st.rimWidth.toPx()
        if (rimW > 0f && (st.rimHighlight.alpha > 0f || st.rimShade.alpha > 0f)) {
            val h = size.height
            val rimBrush = cachedRimBrush?.takeIf {
                h == lastRimHeight &&
                    st.rimHighlight == lastRimHighlight &&
                    st.rimShade == lastRimShade &&
                    st.rimReach == lastRimReach
            } ?: run {
                val reach = if (st.rimReach == Dp.Unspecified) 0.3f else (st.rimReach.toPx() / h).coerceAtMost(0.5f)
                Brush.verticalGradient(
                    0f to st.rimHighlight,
                    reach to st.rimHighlight.copy(alpha = 0f),
                    1f - reach to st.rimShade.copy(alpha = 0f),
                    1f to st.rimShade,
                ).also {
                    cachedRimBrush = it
                    lastRimHeight = h
                    lastRimHighlight = st.rimHighlight
                    lastRimShade = st.rimShade
                    lastRimReach = st.rimReach
                }
            }
            val rimStroke = cachedRimStroke?.takeIf { cachedRimWidthPx == rimW } ?: Stroke(rimW * 2f).also {
                cachedRimStroke = it
                cachedRimWidthPx = rimW
            }
            clipPath(path) {
                drawOutline(outline, brush = rimBrush, style = rimStroke)
            }
        }

        drawContent()
    }
}

private fun Outline.toPath(): Path = when (this) {
    is Outline.Generic -> path
    is Outline.Rectangle -> Path().apply { addRect(rect) }
    is Outline.Rounded -> Path().apply { addRoundRect(roundRect) }
}
