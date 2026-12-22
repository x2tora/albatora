package com.albatora.app.ui.ds

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

enum class ToraButtonStyle {
    PRIMARY,
    SECONDARY,
    GHOST,
    DESTRUCTIVE
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ToraCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = ToraTheme.colors.surface,
    borderColor: Color = ToraTheme.colors.border,
    cornerRadius: Dp = 16.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val scaleModifier = if (onClick != null || onLongClick != null) {
        Modifier.pressScale(interactionSource, targetScale = 0.97f)
    } else {
        Modifier
    }
    val clickModifier = when {
        onClick != null || onLongClick != null -> Modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = { onClick?.invoke() },
            onLongClick = onLongClick
        )
        else -> Modifier
    }
    Column(
        modifier = modifier
            .then(scaleModifier)
            .clip(shape)
            .background(backgroundColor)
            .border(1.dp, borderColor, shape)
            .then(clickModifier)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun ToraButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ToraButtonStyle = ToraButtonStyle.PRIMARY,
    leadingIcon: ToraIconSpec? = null,
    enabled: Boolean = true,
    height: Dp = 46.dp
) {
    val colors = ToraTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val bg = when (style) {
        ToraButtonStyle.PRIMARY -> colors.brand
        ToraButtonStyle.SECONDARY -> colors.surfaceSecondary
        ToraButtonStyle.GHOST -> Color.Transparent
        ToraButtonStyle.DESTRUCTIVE -> colors.danger
    }
    val fg = when (style) {
        ToraButtonStyle.PRIMARY -> colors.onBrand
        ToraButtonStyle.SECONDARY -> colors.textPrimary
        ToraButtonStyle.GHOST -> colors.brand
        ToraButtonStyle.DESTRUCTIVE -> Color.White
    }
    val alpha = if (enabled) 1f else 0.45f
    val borderMod = if (style == ToraButtonStyle.SECONDARY) {
        Modifier.border(1.dp, colors.border, RoundedCornerShape(12.dp))
    } else Modifier
    Box(
        modifier = modifier
            .then(if (enabled) Modifier.pressScale(interactionSource, 0.97f) else Modifier)
            .height(height)
            .clip(RoundedCornerShape(12.dp))
            .background(bg.copy(alpha = if (style == ToraButtonStyle.GHOST) 0f else alpha))
            .then(borderMod)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                ToraDuotoneIcon(leadingIcon, fg.copy(alpha = alpha), size = 18.dp)
            }
            BasicText(
                text = text,
                style = ToraTheme.typography.headline.copy(color = fg.copy(alpha = alpha)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ToraIconButton(
    icon: ToraIconSpec,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = ToraTheme.colors.textPrimary,
    containerColor: Color = Color.Transparent,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .pressScale(interactionSource, 0.94f)
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        ToraDuotoneIcon(
            icon = icon,
            tint = tint,
            size = iconSize,
            contentDescription = contentDescription
        )
    }
}

@Composable
fun ToraBadge(
    text: String,
    backgroundColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val clickMod = if (onClick != null) {
        Modifier
            .pressScale(interactionSource, 0.95f)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
    } else Modifier
    Box(
        modifier = modifier
            .then(clickMod)
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        BasicText(
            text = text,
            style = ToraTheme.typography.label.copy(color = contentColor).tnum(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ToraChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ToraIconSpec? = null,
    selectedBg: Color = ToraTheme.colors.brandSoft,
    selectedFg: Color = ToraTheme.colors.onBrandSoft
) {
    val colors = ToraTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(if (selected) selectedBg else colors.surface, tween(150), label = "chip_bg")
    val fg by animateColorAsState(if (selected) selectedFg else colors.textSecondary, tween(150), label = "chip_fg")
    val border by animateColorAsState(if (selected) selectedFg.copy(alpha = 0.28f) else colors.border, tween(150), label = "chip_bd")

    Row(
        modifier = modifier
            .pressScale(interactionSource, 0.96f)
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            ToraDuotoneIcon(leadingIcon, fg, size = 15.dp)
        }
        BasicText(
            text = label,
            style = ToraTheme.typography.caption.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = fg
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ToraTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    leadingIcon: ToraIconSpec? = null,
    useTnum: Boolean = false
) {
    val colors = ToraTheme.colors
    val baseStyle = ToraTheme.typography.body.copy(color = colors.textPrimary)
    val style = if (useTnum) baseStyle.tnum() else baseStyle

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label != null) {
            BasicText(
                text = label,
                style = ToraTheme.typography.caption.copy(color = colors.textSecondary)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceSecondary)
                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = if (singleLine) 11.dp else 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top
        ) {
            if (leadingIcon != null) {
                ToraDuotoneIcon(leadingIcon, colors.textTertiary, size = 18.dp)
            }
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    BasicText(
                        text = placeholder,
                        style = ToraTheme.typography.body.copy(color = colors.textTertiary),
                        maxLines = maxLines
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = style,
                    singleLine = singleLine,
                    maxLines = maxLines,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    cursorBrush = SolidColor(colors.brand),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (value.isNotEmpty() && singleLine) {
                ToraDuotoneIcon(
                    icon = ToraIcons.Close,
                    tint = colors.textTertiary,
                    size = 18.dp,
                    modifier = Modifier.clickable { onValueChange("") }
                )
            }
        }
    }
}

@Composable
fun ToraDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(ToraTheme.colors.divider)
    )
}

@Composable
fun ToraSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(
            text = title,
            style = ToraTheme.typography.caption.copy(
                color = ToraTheme.colors.textSecondary,
                fontWeight = FontWeight.SemiBold
            )
        )
        trailing?.invoke()
    }
}

@Composable
fun ToraEmptyState(
    icon: ToraIconSpec,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    accentColor: Color = ToraTheme.colors.brand
) {
    ToraCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(accentColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                ToraDuotoneIcon(icon, accentColor, size = 26.dp)
            }
            BasicText(
                text = title,
                style = ToraTheme.typography.headline.copy(color = ToraTheme.colors.textPrimary)
            )
            BasicText(
                text = subtitle,
                style = ToraTheme.typography.bodySmall.copy(color = ToraTheme.colors.textSecondary)
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                ToraButton(
                    text = actionLabel,
                    onClick = onAction,
                    height = 40.dp
                )
            }
        }
    }
}

/**
 * Interactive Switch with horizontal drag-to-toggle and elastic thumb stretch (24dp -> 28dp).
 */
@Composable
fun ToraSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = ToraTheme.colors
    val haptic = LocalHapticFeedback.current
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(if (checked) 1f else 0f) }

    LaunchedEffect(checked, isDragging) {
        if (!isDragging) {
            dragFraction = if (checked) 1f else 0f
        }
    }

    val trackColor by animateColorAsState(
        targetValue = if ((if (isDragging) dragFraction >= 0.5f else checked)) colors.brand else colors.surfacePressed,
        animationSpec = tween(160),
        label = "switch_track"
    )
    val thumbWidth by animateDpAsState(
        targetValue = if (isDragging) 28.dp else 24.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "switch_thumb_w"
    )
    val trackWidth = 50.dp
    val trackPad = 3.dp
    val maxTravel = trackWidth - trackPad * 2 - thumbWidth
    val thumbOffset by animateDpAsState(
        targetValue = maxTravel * (if (isDragging) dragFraction else if (checked) 1f else 0f),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 450f),
        label = "switch_thumb_x"
    )
    val density = LocalDensity.current
    val maxTravelPx = with(density) { (trackWidth - trackPad * 2 - 24.dp).toPx() }.coerceAtLeast(1f)

    Box(
        modifier = modifier
            .size(width = trackWidth, height = 30.dp)
            .clip(CircleShape)
            .background(trackColor.copy(alpha = if (enabled) 1f else 0.45f))
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
            .pointerInput(enabled, checked) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        dragFraction = if (checked) 1f else 0f
                    },
                    onDragEnd = {
                        val next = dragFraction >= 0.5f
                        isDragging = false
                        if (next != checked) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCheckedChange(next)
                        }
                    },
                    onDragCancel = {
                        isDragging = false
                        dragFraction = if (checked) 1f else 0f
                    },
                    onHorizontalDrag = { _, delta ->
                        dragFraction = (dragFraction + delta / maxTravelPx).coerceIn(0f, 1f)
                    }
                )
            }
            .padding(trackPad),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(width = thumbWidth, height = 24.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

/**
 * Segmented control with spring sliding pill indicator.
 */
@Composable
fun ToraSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ToraTheme.colors
    val haptic = LocalHapticFeedback.current
    val count = options.size.coerceAtLeast(1)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceSecondary)
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .padding(3.dp)
    ) {
        val segWidth = maxWidth / count.toFloat()
        val indicatorOffset by animateDpAsState(
            targetValue = segWidth * selectedIndex.coerceIn(0, count - 1),
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
            label = "seg_offset"
        )
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(9.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(9.dp))
        )
        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { idx, label ->
                val selected = idx == selectedIndex
                val fg by animateColorAsState(
                    targetValue = if (selected) colors.textPrimary else colors.textSecondary,
                    animationSpec = tween(150),
                    label = "seg_fg_$idx"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (!selected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(idx)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(
                        text = label,
                        style = ToraTheme.typography.bodySmall.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = fg
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private enum class RefreshPhase { IDLE, PULLING, READY, REFRESHING, DONE }

/**
 * Custom Canvas Pull-to-Refresh with rotating ring, status label, completion checkmark,
 * 320ms minimum settle guard, and 20s timeout guard so spinner never gets stuck.
 */
@Composable
fun ToraPullToRefresh(
    onRefresh: suspend () -> Unit,
    modifier: Modifier = Modifier,
    topPadding: Dp = 0.dp,
    content: @Composable () -> Unit
) {
    val colors = ToraTheme.colors
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val thresholdPx = with(density) { 68.dp.toPx() }
    val maxPullPx = with(density) { 108.dp.toPx() }

    val pullOffset = remember { Animatable(0f) }
    var phase by remember { mutableStateOf(RefreshPhase.IDLE) }
    var crossedReady by remember { mutableStateOf(false) }

    fun triggerRefresh() {
        if (phase == RefreshPhase.REFRESHING) return
        phase = RefreshPhase.REFRESHING
        scope.launch {
            pullOffset.animateTo(thresholdPx * 0.85f, spring(dampingRatio = 0.78f, stiffness = 360f))
            val startMs = System.currentTimeMillis()
            withTimeoutOrNull(20_000L) {
                onRefresh()
            }
            val elapsed = System.currentTimeMillis() - startMs
            if (elapsed < 320L) delay(320L - elapsed)
            phase = RefreshPhase.DONE
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            delay(360L)
            pullOffset.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 360f))
            phase = RefreshPhase.IDLE
            crossedReady = false
        }
    }

    val nestedConnection = remember(thresholdPx, maxPullPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (phase == RefreshPhase.REFRESHING || phase == RefreshPhase.DONE) return Offset.Zero
                if (source == NestedScrollSource.UserInput && available.y < 0f && pullOffset.value > 0f) {
                    val next = (pullOffset.value + available.y * 0.65f).coerceAtLeast(0f)
                    scope.launch { pullOffset.snapTo(next) }
                    phase = when {
                        next >= thresholdPx -> RefreshPhase.READY
                        next > 6f -> RefreshPhase.PULLING
                        else -> RefreshPhase.IDLE
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (phase == RefreshPhase.REFRESHING || phase == RefreshPhase.DONE) return Offset.Zero
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    val next = (pullOffset.value + available.y * 0.45f).coerceIn(0f, maxPullPx)
                    scope.launch { pullOffset.snapTo(next) }
                    if (next >= thresholdPx) {
                        if (!crossedReady) {
                            crossedReady = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        phase = RefreshPhase.READY
                    } else if (next > 6f) {
                        crossedReady = false
                        phase = RefreshPhase.PULLING
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (phase == RefreshPhase.READY) {
                    triggerRefresh()
                    return available
                }
                if (pullOffset.value > 0f && phase != RefreshPhase.REFRESHING && phase != RefreshPhase.DONE) {
                    pullOffset.animateTo(0f, spring(dampingRatio = 0.80f, stiffness = 360f))
                    phase = RefreshPhase.IDLE
                    crossedReady = false
                }
                return Velocity.Zero
            }
        }
    }

    val spinTransition = rememberInfiniteTransition(label = "ptr_spin")
    val spinAngle by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Restart),
        label = "ptr_angle"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(nestedConnection)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = pullOffset.value }
        ) {
            content()
        }

        if (pullOffset.value > 4f || phase == RefreshPhase.REFRESHING || phase == RefreshPhase.DONE) {
            val progress = (pullOffset.value / thresholdPx).coerceIn(0f, 1f)
            val statusText = when (phase) {
                RefreshPhase.PULLING -> "당겨서 새로고침"
                RefreshPhase.READY -> "놓아서 새로고침"
                RefreshPhase.REFRESHING -> "동기화 중..."
                RefreshPhase.DONE -> "완료"
                RefreshPhase.IDLE -> ""
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = topPadding + 10.dp)
                    .graphicsLayer {
                        alpha = progress.coerceAtLeast(if (phase == RefreshPhase.DONE) 1f else 0f)
                        translationY = (pullOffset.value * 0.25f) - 8f
                    }
                    .clip(CircleShape)
                    .background(colors.surface)
                    .border(1.dp, colors.border, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Canvas(modifier = Modifier.size(16.dp)) {
                    val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    when (phase) {
                        RefreshPhase.DONE -> {
                            val p = Path().apply {
                                moveTo(size.width * 0.22f, size.height * 0.52f)
                                lineTo(size.width * 0.42f, size.height * 0.72f)
                                lineTo(size.width * 0.78f, size.height * 0.30f)
                            }
                            drawPath(p, colors.success, style = stroke)
                        }
                        RefreshPhase.REFRESHING -> {
                            drawCircle(colors.border, style = stroke)
                            drawArc(
                                color = colors.brand,
                                startAngle = spinAngle,
                                sweepAngle = 240f,
                                useCenter = false,
                                style = stroke
                            )
                        }
                        else -> {
                            drawCircle(colors.border, style = stroke)
                            drawArc(
                                color = colors.brand,
                                startAngle = -90f,
                                sweepAngle = 360f * progress,
                                useCenter = false,
                                style = stroke
                            )
                        }
                    }
                }
                BasicText(
                    text = statusText,
                    style = ToraTheme.typography.caption.copy(color = colors.textPrimary)
                )
            }
        }
    }
}

/**
 * Horizontal swipe-to-action row with staged icon scale and threshold haptic feedback.
 */
@Composable
fun ToraSwipeableRow(
    enabled: Boolean = true,
    onSwipeRight: (() -> Unit)? = null,
    onSwipeLeft: (() -> Unit)? = null,
    rightIcon: ToraIconSpec = ToraIcons.CheckCircle,
    rightColor: Color = ToraTheme.colors.success,
    leftIcon: ToraIconSpec = ToraIcons.Trash,
    leftColor: Color = ToraTheme.colors.danger,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    content: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val thresholdPx = with(density) { 80.dp.toPx() }
    val maxSwipePx = with(density) { 108.dp.toPx() }
    val offsetX = remember { Animatable(0f) }
    var crossed by remember { mutableStateOf(false) }

    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
    ) {
        val currentX = offsetX.value
        if (abs(currentX) > 2f) {
            val isRight = currentX > 0f
            val bg = if (isRight) rightColor else leftColor
            val icon = if (isRight) rightIcon else leftIcon
            val fraction = (abs(currentX) / thresholdPx).coerceIn(0f, 1.2f)
            val iconScale = (0.72f + fraction * 0.38f).coerceIn(0.72f, 1.18f)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(bg.copy(alpha = (0.12f + fraction * 0.85f).coerceIn(0.12f, 0.95f)))
                    .padding(horizontal = 22.dp),
                contentAlignment = if (isRight) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                ToraDuotoneIcon(
                    icon = icon,
                    tint = if (fraction >= 0.7f) Color.White else bg,
                    size = 24.dp,
                    modifier = Modifier.graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .then(
                    if (enabled && (onSwipeRight != null || onSwipeLeft != null)) {
                        Modifier.draggable(
                            orientation = Orientation.Horizontal,
                            state = rememberDraggableState { delta ->
                                val minX = if (onSwipeLeft != null) -maxSwipePx else 0f
                                val maxX = if (onSwipeRight != null) maxSwipePx else 0f
                                val next = (offsetX.value + delta).coerceIn(minX, maxX)
                                scope.launch { offsetX.snapTo(next) }
                                val nowCrossed = abs(next) >= thresholdPx
                                if (nowCrossed && !crossed) {
                                    crossed = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                } else if (!nowCrossed && crossed) {
                                    crossed = false
                                }
                            },
                            onDragStopped = {
                                val finalX = offsetX.value
                                crossed = false
                                if (finalX >= thresholdPx && onSwipeRight != null) {
                                    onSwipeRight()
                                } else if (finalX <= -thresholdPx && onSwipeLeft != null) {
                                    onSwipeLeft()
                                }
                                scope.launch {
                                    offsetX.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 380f))
                                }
                            }
                        )
                    } else Modifier
                )
        ) {
            content()
        }
    }
}
