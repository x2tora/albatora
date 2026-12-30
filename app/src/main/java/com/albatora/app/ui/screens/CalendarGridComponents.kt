package com.albatora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.albatora.app.domain.CalendarDayScheduleItem
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.model.PaymentStatus
import com.albatora.app.model.ShiftStatus
import com.albatora.app.ui.theme.AlbaIcons
import com.albatora.app.ui.theme.AlbaStatusPill
import com.albatora.app.ui.theme.AlbaTheme
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.iris.AlbaSurfaceCard
import com.albatora.app.ui.theme.iris.albaPressable
import com.albatora.app.ui.theme.tnum
import dev.irisui.buttons.IconButtonStyle
import dev.irisui.buttons.IrisIconButton
import dev.irisui.core.IrisIcons
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.IrisHaptic
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

@Composable
internal fun CalendarMonthGridCard(
    visibleMonth: YearMonth,
    today: LocalDate,
    selectedDate: LocalDate,
    gridDates: List<LocalDate?>,
    monthDayItems: Map<LocalDate, List<CalendarDayScheduleItem>>,
    monthTotalNet: Long,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenMonthJump: () -> Unit,
    onJumpToToday: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeShiftCount = monthDayItems.values.sumOf { dayItems ->
        dayItems.count { it.status != ShiftStatus.ABSENT }
    }
    AlbaSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(AlbaIris.spacing.md)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
            CalendarMonthHeader(
                visibleMonth = visibleMonth,
                today = today,
                selectedDate = selectedDate,
                monthTotalNet = monthTotalNet,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                onOpenMonthJump = onOpenMonthJump,
                onJumpToToday = onJumpToToday
            )

            CalendarWeekdayRow()

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                gridDates.chunked(7).forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        for (i in 0 until 7) {
                            val cellDate = week.getOrNull(i)
                            if (cellDate == null) {
                                Box(modifier = Modifier.weight(1f).height(52.dp))
                            } else {
                                CalendarDayCell(
                                    cellDate = cellDate,
                                    dayOfWeekColumn = i,
                                    isSelected = cellDate == selectedDate,
                                    isToday = cellDate == today,
                                    items = monthDayItems[cellDate].orEmpty().filter { it.status != ShiftStatus.ABSENT },
                                    onClick = { onSelectDate(cellDate) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            CalendarSummaryLegendBar(shiftCount = activeShiftCount)
        }
    }
}

@Composable
private fun CalendarMonthHeader(
    visibleMonth: YearMonth,
    today: LocalDate,
    selectedDate: LocalDate,
    monthTotalNet: Long,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenMonthJump: () -> Unit,
    onJumpToToday: () -> Unit
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IrisIconButton(
            icon = AlbaIcons.ChevronLeft,
            onClick = onPreviousMonth,
            contentDescription = "이전 달",
            style = IconButtonStyle.Plain,
            size = 38.dp
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .albaPressable(
                    shape = AlbaIris.shapes.sm,
                    pressedScale = 0.96f,
                    onClick = onOpenMonthJump
                )
                .padding(horizontal = AlbaIris.spacing.sm, vertical = AlbaIris.spacing.xxs)
        ) {
            IrisText(
                text = "${visibleMonth.year}년 ${visibleMonth.monthValue}월",
                style = IrisTheme.typography.headline.tnum(),
                color = colors.content
            )
            IrisText(
                text = "합계 ${PayrollCalculator.formatWon(monthTotalNet)}",
                style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold).tnum(),
                color = colors.accentText
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (visibleMonth != YearMonth.from(today) || selectedDate != today) {
                AlbaStatusPill(
                    text = "오늘",
                    backgroundColor = semantic.infoSoft,
                    contentColor = colors.accentText,
                    onClick = onJumpToToday
                )
            }
            IrisIconButton(
                icon = IrisIcons.ChevronRight,
                onClick = onNextMonth,
                contentDescription = "다음 달",
                style = IconButtonStyle.Plain,
                size = 38.dp
            )
        }
    }
}

@Composable
private fun CalendarWeekdayRow() {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    Row(modifier = Modifier.fillMaxWidth()) {
        listOf("일", "월", "화", "수", "목", "금", "토").forEachIndexed { idx, dow ->
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                IrisText(
                    text = dow,
                    style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.Medium),
                    color = when (idx) {
                        0 -> semantic.danger
                        6 -> colors.accentText
                        else -> colors.contentTertiary
                    }
                )
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    cellDate: LocalDate,
    dayOfWeekColumn: Int,
    isSelected: Boolean,
    isToday: Boolean,
    items: List<CalendarDayScheduleItem>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    val dayNet = items.sumOf { it.estimatedNetPay }
    val hasUnpaid = items.any { it.paymentStatus == PaymentStatus.UNPAID && !it.isVirtualFuture }
    val dowColor = when (dayOfWeekColumn) {
        0 -> semantic.danger
        6 -> colors.accentText
        else -> colors.content
    }
    Box(
        modifier = modifier
            .height(52.dp)
            .albaPressable(
                shape = AlbaIris.shapes.xs,
                pressedScale = 0.96f,
                haptic = IrisHaptic.Tick,
                highlightAlpha = 0f,
                onClick = onClick
            )
            .background(
                when {
                    isSelected -> semantic.infoSoft
                    isToday -> colors.surfaceVariant
                    else -> Color.Transparent
                }
            )
            .then(
                if (isSelected) Modifier.border(1.5.dp, colors.accent, AlbaIris.shapes.xs)
                else Modifier
            )
            .padding(vertical = AlbaIris.spacing.xxs, horizontal = 2.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            IrisText(
                text = cellDate.dayOfMonth.toString(),
                style = IrisTheme.typography.caption.copy(
                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium
                ).tnum(),
                color = if (isSelected) colors.accentText else dowColor
            )
            if (items.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    items.take(3).forEach { item ->
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(AlbaIris.shapes.pill)
                                .background(Color(item.colorHex))
                        )
                    }
                }
                IrisText(
                    text = compactManWon(dayNet, hasUnpaid),
                    style = IrisTheme.typography.tabLabel.tnum(),
                    color = if (hasUnpaid) semantic.warning else colors.contentSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

@Composable
private fun CalendarSummaryLegendBar(shiftCount: Int) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = AlbaIris.spacing.xxs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(AlbaIris.shapes.pill)
                        .background(colors.accent)
                )
                IrisText(
                    text = "근무 표시",
                    style = IrisTheme.typography.caption,
                    color = colors.contentTertiary
                )
            }
            IrisText(
                text = "* 입금 대기",
                style = IrisTheme.typography.caption,
                color = semantic.warning
            )
        }
        IrisText(
            text = "이달 근무 ${shiftCount}건",
            style = IrisTheme.typography.caption.tnum(),
            color = colors.contentTertiary
        )
    }
}

internal fun buildMonthGridDates(month: YearMonth): List<LocalDate?> {
    val firstDay = month.atDay(1)
    val leadingEmpty = firstDay.dayOfWeek.value % 7
    val days = (1..month.lengthOfMonth()).map { month.atDay(it) }
    val cells = List<LocalDate?>(leadingEmpty) { null } + days
    val remainder = cells.size % 7
    return if (remainder == 0) cells else cells + List(7 - remainder) { null }
}

internal fun compactManWon(won: Long, unpaid: Boolean): String {
    if (won <= 0L) return "0"
    val suffix = if (unpaid) "*" else ""
    return when {
        won >= 10_000L -> String.format(Locale.US, "%.1f만%s", won / 10_000.0, suffix).replace(".0만", "만")
        won >= 1_000L -> "${won / 1_000L}천$suffix"
        else -> "$won$suffix"
    }
}
