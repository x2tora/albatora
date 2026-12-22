package com.albatora.app.ui.ds

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

data class ToraMenuItem(
    val label: String,
    val icon: ToraIconSpec? = null,
    val isDestructive: Boolean = false,
    val isSelected: Boolean = false,
    val onClick: () -> Unit
)

/**
 * Anchored popup menu with full-screen 0.28f dim scrim, viewport boundary clamping,
 * and spring scale/fade transition.
 */
@Composable
fun ToraAnchoredMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    items: List<ToraMenuItem>,
    anchorBoundsInWindow: IntRect? = null
) {
    if (!expanded) return
    val colors = ToraTheme.colors
    val density = LocalDensity.current
    val config = LocalConfiguration.current
    val screenW = with(density) { config.screenWidthDp.dp.roundToPx() }
    val screenH = with(density) { config.screenHeightDp.dp.roundToPx() }
    val marginPx = with(density) { 12.dp.roundToPx() }
    val menuWidthPx = with(density) { 216.dp.roundToPx() }
    val gapPx = with(density) { 6.dp.roundToPx() }

    val scrimAlpha by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(160),
        label = "menu_scrim"
    )
    val scale by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 420f),
        label = "menu_scale"
    )

    Popup(
        popupPositionProvider = object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset = IntOffset.Zero
        },
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true, clippingEnabled = false)
    ) {
        var menuSize by remember { mutableIntStateOf(with(density) { (items.size * 46 + 12).dp.roundToPx() }) }
        val anchor = anchorBoundsInWindow ?: IntRect(screenW - menuWidthPx - marginPx, 240, screenW - marginPx, 288)
        val clampedX = (anchor.right - menuWidthPx).coerceIn(marginPx, (screenW - menuWidthPx - marginPx).coerceAtLeast(marginPx))
        val preferBelowY = anchor.bottom + gapPx
        val finalY = if (preferBelowY + menuSize + marginPx <= screenH) {
            preferBelowY
        } else {
            (anchor.top - menuSize - gapPx).coerceIn(marginPx, (screenH - menuSize - marginPx).coerceAtLeast(marginPx))
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.scrimMenu.copy(alpha = colors.scrimMenu.alpha * scrimAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        ) {
            Column(
                modifier = Modifier
                    .offset { IntOffset(clampedX, finalY) }
                    .width(216.dp)
                    .onSizeChanged { menuSize = it.height }
                    .graphicsLayer {
                        scaleX = 0.92f + 0.08f * scale
                        scaleY = 0.92f + 0.08f * scale
                        alpha = scrimAlpha
                        transformOrigin = TransformOrigin(0.9f, if (finalY >= anchor.bottom) 0f else 1f)
                    }
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items.forEach { item ->
                    val fg = when {
                        item.isDestructive -> colors.danger
                        item.isSelected -> colors.brand
                        else -> colors.textPrimary
                    }
                    val bg = if (item.isSelected) colors.brandSoft else Color.Transparent
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(bg)
                            .clickable {
                                onDismiss()
                                item.onClick()
                            }
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (item.icon != null) {
                            ToraDuotoneIcon(item.icon, fg, size = 18.dp)
                        }
                        BasicText(
                            text = item.label,
                            style = ToraTheme.typography.bodyMedium.copy(color = fg),
                            modifier = Modifier.weight(1f)
                        )
                        if (item.isSelected) {
                            ToraDuotoneIcon(ToraIcons.CheckCircle, colors.brand, size = 16.dp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Centered modal dialog with 0.36f dim scrim and spring scale/fade.
 */
@Composable
fun ToraDialog(
    show: Boolean,
    title: String,
    onDismiss: () -> Unit,
    summary: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    if (!show) return
    val colors = ToraTheme.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.scrimModal)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = true,
                enter = scaleIn(spring(dampingRatio = 0.78f, stiffness = 400f), initialScale = 0.93f) + fadeIn(tween(150)),
                exit = scaleOut(tween(120), targetScale = 0.95f) + fadeOut(tween(120))
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(22.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {}
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BasicText(
                        text = title,
                        style = ToraTheme.typography.title3.copy(color = colors.textPrimary)
                    )
                    if (!summary.isNullOrBlank()) {
                        BasicText(
                            text = summary,
                            style = ToraTheme.typography.bodySmall.copy(color = colors.textSecondary)
                        )
                    }
                    content()
                }
            }
        }
    }
}

@Composable
fun ToraConfirmDialog(
    show: Boolean,
    title: String,
    summary: String,
    confirmText: String,
    isDestructive: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    ToraDialog(show = show, title = title, summary = summary, onDismiss = onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ToraButton(
                text = "취소",
                style = ToraButtonStyle.SECONDARY,
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            ToraButton(
                text = confirmText,
                style = if (isDestructive) ToraButtonStyle.DESTRUCTIVE else ToraButtonStyle.PRIMARY,
                onClick = onConfirm,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * Thin wrapper around Material3 ModalBottomSheet strictly for drag-to-dismiss gesture physics.
 * Visual styling is 100% ToraDS 2.0.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToraBottomSheet(
    show: Boolean,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    if (!show) return
    val colors = ToraTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
        scrimColor = colors.scrimModal,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(colors.textTertiary.copy(alpha = 0.35f))
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            content = content
        )
    }
}

/**
 * Thin wrapper around Material3 SnackbarHost strictly for swipe/timer queueing.
 * Visual styling is 100% ToraDS 2.0.
 */
@Composable
fun ToraSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val colors = ToraTheme.colors
    SnackbarHost(
        hostState = hostState,
        modifier = modifier
    ) { data ->
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (colors.isDark) Color(0xFF232836) else Color(0xFF111827))
                .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToraDuotoneIcon(
                icon = ToraIcons.CheckCircle,
                tint = Color(0xFF60A5FA),
                size = 18.dp
            )
            BasicText(
                text = data.visuals.message,
                style = ToraTheme.typography.bodySmall.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Medium
                ),
                modifier = Modifier.weight(1f)
            )
            val actionLabel = data.visuals.actionLabel
            if (actionLabel != null) {
                BasicText(
                    text = actionLabel,
                    style = ToraTheme.typography.caption.copy(
                        color = Color(0xFF93C5FD),
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { data.performAction() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun ToraTimePickerDialog(
    show: Boolean,
    title: String,
    initialMinuteOfDay: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    if (!show) return
    val colors = ToraTheme.colors
    var selectedHour by remember(initialMinuteOfDay) { mutableIntStateOf((initialMinuteOfDay / 60).coerceIn(0, 23)) }
    var selectedMin by remember(initialMinuteOfDay) { mutableIntStateOf(((initialMinuteOfDay % 60) / 5 * 5).coerceIn(0, 55)) }
    val hours = remember { (0..23).toList() }
    val minutes = remember { (0..55 step 5).toList() }

    ToraDialog(show = true, title = title, onDismiss = onDismiss) {
        BasicText(
            text = String.format(Locale.US, "%02d:%02d", selectedHour, selectedMin),
            style = ToraTheme.typography.display.copy(color = colors.brand).tnum(),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LazyColumn(
                state = rememberLazyListState((selectedHour - 1).coerceAtLeast(0)),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceSecondary),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(hours) { h ->
                    val sel = h == selectedHour
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .background(if (sel) colors.brandSoft else Color.Transparent)
                            .clickable { selectedHour = h },
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(
                            text = String.format(Locale.US, "%02d시", h),
                            style = ToraTheme.typography.bodyMedium.copy(
                                color = if (sel) colors.onBrandSoft else colors.textPrimary,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                            ).tnum()
                        )
                    }
                }
            }
            LazyColumn(
                state = rememberLazyListState((selectedMin / 5 - 1).coerceAtLeast(0)),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceSecondary),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(minutes) { m ->
                    val sel = m == selectedMin
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .background(if (sel) colors.brandSoft else Color.Transparent)
                            .clickable { selectedMin = m },
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(
                            text = String.format(Locale.US, "%02d분", m),
                            style = ToraTheme.typography.bodyMedium.copy(
                                color = if (sel) colors.onBrandSoft else colors.textPrimary,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                            ).tnum()
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ToraButton("취소", onDismiss, style = ToraButtonStyle.SECONDARY, modifier = Modifier.weight(1f))
            ToraButton("확인", { onConfirm(selectedHour * 60 + selectedMin) }, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun ToraDatePickerDialog(
    show: Boolean,
    title: String,
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    if (!show) return
    val colors = ToraTheme.colors
    var viewMonth by remember(initialDate) { mutableStateOf(YearMonth.from(initialDate)) }
    var selectedDate by remember(initialDate) { mutableStateOf(initialDate) }

    ToraDialog(show = true, title = title, onDismiss = onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToraIconButton(ToraIcons.ChevronLeft, "이전 달", { viewMonth = viewMonth.minusMonths(1) }, size = 36.dp)
            BasicText(
                text = "${viewMonth.year}년 ${viewMonth.monthValue}월",
                style = ToraTheme.typography.headline.copy(color = colors.textPrimary).tnum()
            )
            ToraIconButton(ToraIcons.ChevronRight, "다음 달", { viewMonth = viewMonth.plusMonths(1) }, size = 36.dp)
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("일", "월", "화", "수", "목", "금", "토").forEachIndexed { idx, dow ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    BasicText(
                        text = dow,
                        style = ToraTheme.typography.label.copy(
                            color = when (idx) {
                                0 -> colors.danger
                                6 -> colors.brand
                                else -> colors.textTertiary
                            }
                        )
                    )
                }
            }
        }
        val firstDay = viewMonth.atDay(1)
        val leadingEmpty = firstDay.dayOfWeek.value % 7
        val totalDays = viewMonth.lengthOfMonth()
        val cells = List(leadingEmpty) { null } + (1..totalDays).map { viewMonth.atDay(it) }
        val rows = cells.chunked(7)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            rows.forEach { row ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (i in 0 until 7) {
                        val date = row.getOrNull(i)
                        val isSel = date == selectedDate
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSel) colors.brand else Color.Transparent)
                                .clickable(enabled = date != null) { if (date != null) selectedDate = date },
                            contentAlignment = Alignment.Center
                        ) {
                            if (date != null) {
                                BasicText(
                                    text = date.dayOfMonth.toString(),
                                    style = ToraTheme.typography.bodySmall.copy(
                                        color = if (isSel) Color.White else colors.textPrimary,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                    ).tnum()
                                )
                            }
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ToraButton("취소", onDismiss, style = ToraButtonStyle.SECONDARY, modifier = Modifier.weight(1f))
            ToraButton("선택", { onConfirm(selectedDate) }, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun ToraColorPickerDialog(
    show: Boolean,
    title: String,
    initialColorHex: Long,
    onDismiss: () -> Unit,
    onSelect: (Long) -> Unit
) {
    if (!show) return
    val colors = ToraTheme.colors
    ToraDialog(show = true, title = title, onDismiss = onDismiss) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(JobAccentPalette) { (name, hex) ->
                val selected = hex == initialColorHex
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.clickable {
                        onSelect(hex)
                        onDismiss()
                    }
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) colors.textPrimary else colors.border,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            ToraDuotoneIcon(ToraIcons.CheckCircle, Color.White, size = 18.dp)
                        }
                    }
                    BasicText(
                        text = name,
                        style = ToraTheme.typography.label.copy(color = colors.textSecondary)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        ToraButton("닫기", onDismiss, style = ToraButtonStyle.SECONDARY, modifier = Modifier.fillMaxWidth())
    }
}
