package dev.irisui.effects

import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val GlowStops = floatArrayOf(0f, 0.25f, 0.5f, 0.7f, 1f)
private val GlowColors = intArrayOf(
    0xFFFFFFFF.toInt(),
    0xD0FFFFFF.toInt(),
    0x73FFFFFF.toInt(),
    0x36FFFFFF.toInt(),
    0x00FFFFFF,
)

/**
 * Soft light that follows the finger inside the element while it is touched and fades out
 * after release. Apply `clip(shape)` before this modifier so the light stays inside the shape.
 * It only observes touches; it never consumes them.
 *
 * Uses a single cached unit-centered [RadialGradient] shader translated to the touch position
 * so touch/fade frames perform zero shader or array allocations.
 */
@Composable
fun Modifier.touchGlow(
    strength: Float = 0.135f,
    radius: Dp = 140.dp,
    enabled: Boolean = true,
): Modifier {
    if (!enabled) return this
    val alpha = remember { Animatable(0f) }
    var position by remember { mutableStateOf(Offset.Unspecified) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        if (alpha.value > 0f && position == Offset.Unspecified) {
            alpha.snapTo(0f)
        }
    }
    return this
        .pointerInput(Unit) {
            var isPressed = false
            var animJob: Job? = null
            try {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val active = event.changes.firstOrNull { it.pressed }
                        if (active != null) {
                            position = active.position
                            if (!isPressed) {
                                isPressed = true
                                animJob?.cancel()
                                animJob = scope.launch { alpha.animateTo(1f, tween(110)) }
                            }
                        } else if (isPressed || alpha.value > 0f || alpha.targetValue > 0f) {
                            isPressed = false
                            animJob?.cancel()
                            animJob = scope.launch {
                                alpha.animateTo(0f, tween(320))
                                if (!isPressed && alpha.value <= 0f) {
                                    position = Offset.Unspecified
                                }
                            }
                        }
                    }
                }
            } finally {
                isPressed = false
                animJob?.cancel()
                scope.launch {
                    alpha.snapTo(0f)
                    position = Offset.Unspecified
                }
            }
        }
        .drawWithCache {
            val r = radius.toPx().coerceAtLeast(1f)
            val shader = RadialGradient(0f, 0f, r, GlowColors, GlowStops, Shader.TileMode.CLAMP)
            val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = shader
                if (Build.VERSION.SDK_INT >= 29) {
                    blendMode = android.graphics.BlendMode.OVERLAY
                }
            }
            val srcOverPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = shader
            }
            onDrawWithContent {
                drawContent()
                val a = alpha.value
                val pos = position
                if (a > 0f && pos != Offset.Unspecified) {
                    drawIntoCanvas { canvas ->
                        val native = canvas.nativeCanvas
                        native.save()
                        native.translate(pos.x, pos.y)
                        if (Build.VERSION.SDK_INT >= 29) {
                            val overlayA = (strength * 2.4f * a).coerceIn(0f, 1f)
                            overlayPaint.alpha = (overlayA * 255f + 0.5f).toInt().coerceIn(0, 255)
                            if (overlayPaint.alpha > 0) native.drawCircle(0f, 0f, r, overlayPaint)
                            val veilA = (strength * 0.5f * a).coerceIn(0f, 1f)
                            srcOverPaint.alpha = (veilA * 255f + 0.5f).toInt().coerceIn(0, 255)
                            if (srcOverPaint.alpha > 0) native.drawCircle(0f, 0f, r, srcOverPaint)
                        } else {
                            val veilA = (strength * a).coerceIn(0f, 1f)
                            srcOverPaint.alpha = (veilA * 255f + 0.5f).toInt().coerceIn(0, 255)
                            if (srcOverPaint.alpha > 0) native.drawCircle(0f, 0f, r, srcOverPaint)
                        }
                        native.restore()
                    }
                }
            }
        }
}
