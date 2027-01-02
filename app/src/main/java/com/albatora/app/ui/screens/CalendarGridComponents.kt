package com.albatora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.albatora.app.R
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
import dev.irisui.effects.LocalColorOSHaptics
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private val MEDIUM_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

@Composable
internal fun CalendarMonthGridCard(
    visibleMonth: YearMonth,
    today: LocalDate,
    selectedDate: LocalDate,
    multiSelectedDates: Set<LocalDate> = emptySet(),
    multiSelectMode: Boolean = false,
    pagerState: PagerState,
    baseMonth: YearMonth,
    basePageIndex: Int,
    monthTotalNet: Long,
    activeShiftCount: Int,
    monthDayItemsCacheKey: Any,
    monthDayItemsProvider: (YearMonth) -> Map<LocalDate, List<CalendarDayScheduleItem>>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenMonthJump: () -> Unit,
    onJumpToToday: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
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

            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(332.dp)
            ) { page ->
                val pageMonth = baseMonth.plusMonths((page - basePageIndex).toLong())
                val pageGridDates = remember(pageMonth) { buildMonthGridDates(pageMonth) }
                val pageDayItems = remember(pageMonth, monthDayItemsCacheKey) {
                    monthDayItemsProvider(pageMonth)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    pageGridDates.chunked(7).forEach { week ->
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
                                        isSelected = if (multiSelectMode) cellDate in multiSelectedDates else cellDate == selectedDate,
                                        isToday = cellDate == today,
                                        items = pageDayItems[cellDate].orEmpty().filter { it.status != ShiftStatus.ABSENT },
                                        onClick = { onSelectDate(cellDate) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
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
    val haptics = LocalColorOSHaptics.current
    val dayNet = items.sumOf { it.estimatedNetPay }
    val hasUnpaid = items.any { it.paymentStatus == PaymentStatus.UNPAID && !it.isVirtualFuture }
    val virtualCount = items.count { it.isVirtualSchedule }
    val recordedCount = items.size - virtualCount
    val labelToday = stringResource(R.string.calendar_day_today)
    val labelSelected = stringResource(R.string.calendar_day_selected)
    val labelNoShifts = stringResource(R.string.calendar_day_no_shifts)
    val labelRecorded = if (recordedCount > 0) stringResource(R.string.calendar_day_shift_count, recordedCount) else null
    val labelVirtual = if (virtualCount > 0) stringResource(R.string.calendar_day_virtual_count, virtualCount) else null
    val labelUnpaid = if (hasUnpaid) stringResource(R.string.calendar_day_unpaid_flag) else null
    val formattedDate = remember(cellDate) { cellDate.format(MEDIUM_DATE_FMT) }
    val cellContentDescription = remember(formattedDate, labelRecorded, labelVirtual, labelNoShifts, dayNet, labelUnpaid) {
        buildList {
            add(formattedDate)
            if (labelRecorded != null) add(labelRecorded)
            if (labelVirtual != null) add(labelVirtual)
            if (labelRecorded == null && labelVirtual == null) {
                add(labelNoShifts)
            } else {
                add(PayrollCalculator.formatWon(dayNet))
            }
            if (labelUnpaid != null) add(labelUnpaid)
        }.joinToString(", ")
    }
    val cellStateDescription = when {
        isToday && isSelected -> "$labelToday, $labelSelected"
        isSelected -> labelSelected
        isToday -> labelToday
        else -> null
    }
    val dowColor = when (dayOfWeekColumn) {
        0 -> semantic.danger
        6 -> colors.accentText
        else -> colors.content
    }
    // Lightweight clickable cell (avoids allocating touchMotion drag controllers on all 42 cells per page).
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(AlbaIris.shapes.xs)
            .background(
                when {
                    isSelected -> colors.accent
                    isToday -> colors.surfaceVariant
                    else -> Color.Transparent
                }
            )
            .semantics(mergeDescendants = true) {
                contentDescription = cellContentDescription
                if (cellStateDescription != null) {
                    stateDescription = cellStateDescription
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = {
                    haptics.perform(IrisHaptic.Tick)
                    onClick()
                }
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
                color = if (isSelected) colors.onAccent else dowColor
            )
            if (items.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    items.take(3).forEach { item ->
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(AlbaIris.shapes.pill)
                                .background(if (isSelected) colors.onAccent else Color(item.colorHex))
                        )
                    }
                }
                IrisText(
                    text = compactManWon(dayNet, hasUnpaid),
                    style = IrisTheme.typography.tabLabel.tnum(),
                    color = when {
                        isSelected -> colors.onAccent
                        hasUnpaid -> semantic.warning
                        else -> colors.contentSecondary
                    },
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
