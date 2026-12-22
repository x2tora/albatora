package com.albatora.app.ui.ds

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Scroll-reactive collapsing large top bar (zero blur, pure ToraDS 2.0 neutral canvas).
 * collapseFraction: 0f = expanded large title, 1f = compact 56dp bar with hairline bottom divider.
 */
@Composable
fun CollapsingTopBar(
    title: String,
    collapseFraction: Float,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val colors = ToraTheme.colors
    val f = collapseFraction.coerceIn(0f, 1f)
    val bg = if (f > 0.05f) colors.surface else colors.canvas

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(bg)
            .statusBarsPadding()
    ) {
        // Compact 56dp action bar row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = if (navigationIcon != null) 8.dp else 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (navigationIcon != null) {
                navigationIcon()
                Spacer(modifier = Modifier.width(4.dp))
            }
            BasicText(
                text = title,
                style = ToraTheme.typography.title3.copy(color = colors.textPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        alpha = if (navigationIcon != null) 1f else f
                        translationY = if (navigationIcon != null) 0f else (1f - f) * 8f
                    }
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }

        // Expanding large title block (only for top-level tabs without back icon)
        if (navigationIcon == null && f < 0.99f) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = (1f - f * 1.45f).coerceIn(0f, 1f)
                    }
                    .height(((1f - f) * if (subtitle != null) 58f else 42f).dp)
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.Center
            ) {
                BasicText(
                    text = title,
                    style = ToraTheme.typography.display.copy(
                        fontSize = 27.sp,
                        lineHeight = 32.sp,
                        color = colors.textPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null && f < 0.5f) {
                    BasicText(
                        text = subtitle,
                        style = ToraTheme.typography.caption.copy(color = colors.textTertiary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (f > 0.6f) {
            ToraDivider()
        }
    }
}

/**
 * Fixed 3-slot bottom bar: [근무] / [+ Quick Register] / [리포트].
 * Zero liquid glass, zero floating blur pill.
 */
@Composable
fun ToraBottomBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onRetapTab: (Int) -> Unit,
    onClickQuickAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ToraTheme.colors
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        ToraDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomTabItem(
                label = "근무",
                icon = ToraIcons.Home,
                selected = selectedTab == 0,
                onClick = {
                    if (selectedTab == 0) {
                        onRetapTab(0)
                    } else {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(0)
                    }
                },
                modifier = Modifier.weight(1f)
            )

            // Center thumb-zone Quick Register (+) button
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val interactionSource = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .pressScale(interactionSource, 0.93f)
                        .size(width = 58.dp, height = 40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.brand)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onClickQuickAdd()
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    ToraDuotoneIcon(
                        icon = ToraIcons.Plus,
                        tint = Color.White,
                        size = 24.dp,
                        secondaryAlpha = 0.0f,
                        contentDescription = "빠른 등록"
                    )
                }
            }

            BottomTabItem(
                label = "리포트",
                icon = ToraIcons.Report,
                selected = selectedTab == 1,
                onClick = {
                    if (selectedTab == 1) {
                        onRetapTab(1)
                    } else {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(1)
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BottomTabItem(
    label: String,
    icon: ToraIconSpec,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ToraTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val tint by animateColorAsState(
        targetValue = if (selected) colors.brand else colors.textTertiary,
        animationSpec = tween(160),
        label = "tab_tint_$label"
    )
    Column(
        modifier = modifier
            .pressScale(interactionSource, 0.94f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        ToraDuotoneIcon(
            icon = icon,
            tint = tint,
            size = 22.dp,
            secondaryAlpha = if (selected) 0.44f else 0.25f
        )
        BasicText(
            text = label,
            style = ToraTheme.typography.label.copy(
                color = tint,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            maxLines = 1
        )
    }
}

/**
 * Spring floating action bar replacing bottom bar during multi-select mode.
 */
@Composable
fun ToraSelectionFloatingBar(
    visible: Boolean,
    selectedCount: Int,
    onMarkPaid: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ToraTheme.colors
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(spring(dampingRatio = 0.78f, stiffness = 360f)) { it } + fadeIn(tween(150)),
        exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(120)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (colors.isDark) Color(0xFF1F2430) else Color(0xFF111827))
                    .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(18.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(colors.brand),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(
                        text = selectedCount.toString(),
                        style = ToraTheme.typography.caption.copy(color = Color.White, fontWeight = FontWeight.Bold).tnum()
                    )
                }
                BasicText(
                    text = "선택",
                    style = ToraTheme.typography.bodySmall.copy(color = Color.White, fontWeight = FontWeight.Medium),
                    modifier = Modifier.padding(start = 4.dp).weight(1f)
                )
                FloatingBarAction("완료", ToraIcons.CheckCircle, Color(0xFF34D399), onMarkPaid)
                FloatingBarAction("고정", ToraIcons.Pin, Color(0xFF93C5FD), onTogglePin)
                FloatingBarAction("삭제", ToraIcons.Trash, Color(0xFFFCA5A5), onDelete)
                FloatingBarAction("닫기", ToraIcons.Close, Color(0xFFCBD5E1), onClose)
            }
        }
    }
}

@Composable
private fun FloatingBarAction(
    label: String,
    icon: ToraIconSpec,
    tint: Color,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .pressScale(interactionSource, 0.92f)
            .clip(RoundedCornerShape(10.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        ToraDuotoneIcon(icon, tint, size = 18.dp)
        BasicText(text = label, style = ToraTheme.typography.label.copy(color = tint))
    }
}
