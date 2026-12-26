package dev.irisui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import dev.irisui.core.IrisIcon
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.Backdrop
import dev.irisui.effects.GlassDefaults
import dev.irisui.effects.IrisHaptic
import dev.irisui.effects.LocalBackdrop
import dev.irisui.effects.LocalColorOSHaptics
import dev.irisui.effects.glass
import dev.irisui.effects.touchGlow
import dev.irisui.effects.touchMotion
import kotlinx.coroutines.launch

/** One tab of [IrisBottomNavPill]. */
@Immutable
class NavItem(
    val label: String,
    val icon: ImageVector,
    /** Icon shown while selected (ColorOS fills the icon of the active tab). */
    val selectedIcon: ImageVector = icon,
)

/**
 * The floating glass pill at the bottom of ColorOS apps. Tap or slide a finger across it to
 * switch tabs: the pill shrinks while touched (and follows the finger with rubber-band
 * resistance) and a soft light follows the finger. There is no capsule behind the selected tab: it just
 * switches to its filled icon and full-strength tint, like the Clock and Files pills.
 */
@Composable
fun IrisBottomNavPill(
    items: List<NavItem>,
    selectedIndex: Int,
    onSelectedChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = LocalBackdrop.current,
    onReselected: ((Int) -> Unit)? = null,
) {
    val colors = IrisTheme.colors
    val motion = IrisTheme.motion
    val haptics = LocalColorOSHaptics.current
    val shape = IrisTheme.shapes.pill
    val currentSelected by rememberUpdatedState(selectedIndex)
    val currentOnChange by rememberUpdatedState(onSelectedChange)
    val currentOnReselected by rememberUpdatedState(onReselected)
    val left = remember { Animatable(selectedIndex.toFloat()) }
    val right = remember { Animatable(selectedIndex + 1f) }
    val leadingSpring = remember { spring<Float>(dampingRatio = 0.84f, stiffness = 420f) }
    val trailingSpring = remember { spring<Float>(dampingRatio = 0.84f, stiffness = 320f) }
    LaunchedEffect(selectedIndex) {
        val towardsEnd = selectedIndex + 1f > right.targetValue
        launch { left.animateTo(selectedIndex.toFloat(), if (towardsEnd) trailingSpring else leadingSpring) }
        launch { right.animateTo(selectedIndex + 1f, if (towardsEnd) leadingSpring else trailingSpring) }
    }
    val capsuleFill = if (colors.isDark) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.065f)
    val capsuleBorder = if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.70f)
    Box(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            // The whole pill shrinks while held and follows the finger; sliding across it still switches tabs.
            // Its light is the wide touch glow below, not a uniform brightening.
            .touchMotion(shape = shape, yieldToConsumers = false, highlightAlpha = 0f)
            .glass(shape, GlassDefaults.bottomBar(), backdrop)
            .clip(shape)
            .drawBehind {
                val insetH = 6.dp.toPx()
                val insetV = 5.dp.toPx()
                val segment = (size.width - 2f * insetH) / items.size.coerceAtLeast(1)
                val x0 = insetH + left.value * segment
                val x1 = insetH + right.value * segment
                val capsuleH = (size.height - 2f * insetV).coerceAtLeast(0f)
                val radius = CornerRadius(capsuleH / 2f)
                drawRoundRect(
                    color = capsuleFill,
                    topLeft = Offset(x0, insetV),
                    size = Size((x1 - x0).coerceAtLeast(0f), capsuleH),
                    cornerRadius = radius,
                )
                drawRoundRect(
                    color = capsuleBorder,
                    topLeft = Offset(x0, insetV),
                    size = Size((x1 - x0).coerceAtLeast(0f), capsuleH),
                    cornerRadius = radius,
                    style = Stroke(width = 0.75.dp.toPx()),
                )
            }
            .touchGlow(strength = 0.135f, radius = 140.dp)
            .pointerInput(items.size) {
                awaitEachGesture {
                    val inset = 6.dp.toPx()
                    fun indexAt(x: Float) =
                        ((x - inset) / ((size.width - 2f * inset) / items.size)).toInt().coerceIn(0, items.lastIndex)

                    fun commit(index: Int) {
                        if (index != currentSelected) {
                            haptics.perform(IrisHaptic.Selection)
                            currentOnChange(index)
                        }
                    }

                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downIndex = indexAt(down.position.x)
                    var switched = false
                    if (downIndex != currentSelected) {
                        switched = true
                        commit(downIndex)
                    }
                    drag(down.id) { change ->
                        val nextIndex = indexAt(change.position.x)
                        if (nextIndex != currentSelected) {
                            switched = true
                            commit(nextIndex)
                        }
                        change.consume()
                    }
                    if (!switched && downIndex == currentSelected) {
                        haptics.perform(IrisHaptic.Tick)
                        currentOnReselected?.invoke(downIndex)
                    }
                }
            },
    ) {
        Row(Modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = 6.dp)) {
            items.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                val tint by animateColorAsState(
                    if (selected) colors.content else colors.contentVariant,
                    label = "navTint",
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.06f else 1f,
                    animationSpec = spring(dampingRatio = 0.75f, stiffness = 600f),
                    label = "navIconScale",
                )
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    IrisIcon(
                        if (selected) item.selectedIcon else item.icon,
                        item.label,
                        modifier = Modifier.graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        },
                        tint = tint,
                        size = 24.dp,
                    )
                    IrisText(item.label, style = IrisTheme.typography.tabLabel, color = tint, maxLines = 1)
                }
            }
        }
    }
}
