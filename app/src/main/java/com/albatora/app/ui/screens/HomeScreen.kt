package com.albatora.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.albatora.app.domain.LiveDashboardSnapshot
import com.albatora.app.domain.LiveShiftSnapshot
import com.albatora.app.domain.PaydayCountdownInfo
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.BreakPayType
import com.albatora.app.model.Job
import com.albatora.app.model.JobKind
import com.albatora.app.model.PayType
import com.albatora.app.model.ShiftStatus
import com.albatora.app.model.TangibleItem
import com.albatora.app.model.UserPersona
import com.albatora.app.model.WishlistGoal
import com.albatora.app.ui.ds.OdometerText
import com.albatora.app.ui.ds.ToraAvatarBadge
import com.albatora.app.ui.ds.ToraBadge
import com.albatora.app.ui.ds.ToraBottomSheet
import com.albatora.app.ui.ds.ToraButton
import com.albatora.app.ui.ds.ToraButtonStyle
import com.albatora.app.ui.ds.ToraCard
import com.albatora.app.ui.ds.ToraChip
import com.albatora.app.ui.ds.ToraDivider
import com.albatora.app.ui.ds.ToraDuotoneIcon
import com.albatora.app.ui.ds.ToraIconButton
import com.albatora.app.ui.ds.ToraIcons
import com.albatora.app.ui.ds.ToraPullToRefresh
import com.albatora.app.ui.ds.ToraSectionHeader
import com.albatora.app.ui.ds.ToraSegmentedControl
import com.albatora.app.ui.ds.ToraTextField
import com.albatora.app.ui.ds.ToraTheme
import com.albatora.app.ui.ds.elasticOverscroll
import com.albatora.app.ui.ds.tnum
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.UUID

/**
 * Restored v2.1.1 Home layout built strictly with ToraDS 2.0:
 * - Live Focus Timer / Standby Focus hero card
 * - Weekly Holiday & Payday summary card
 * - Monthly Overview card
 * - Wishlist Goals & Goal Archive section
 * - Upcoming Paydays D-Day section
 * - Registered Regular Jobs list
 * Respects UserPersona ordering.
 */
@Composable
fun HomeScreen(
    state: AlbaToraDataState,
    liveDashboard: LiveDashboardSnapshot,
    listState: LazyListState = rememberLazyListState(),
    bottomPadding: Dp = 16.dp,
    openStopwatchTrigger: Int = 0,
    onConsumeStopwatchTrigger: () -> Unit = {},
    onAddRegularJob: () -> Unit,
    onEditRegularJob: (String) -> Unit,
    onQuickAddShortTerm: () -> Unit,
    onOpenUnpaidRecords: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onToggleBreak: (String) -> Unit,
    onClockOut: (String) -> Unit,
    onStartStopwatch: (
        title: String,
        iconKey: String,
        kind: JobKind,
        payType: PayType,
        unitAmount: Long,
        jobId: String?,
        colorHex: Long,
        plannedDurationMinutes: Int?,
        unpaidBreakMinutes: Int,
        breakPayType: BreakPayType
    ) -> Unit,
    onSelectTangibleItem: (String) -> Unit,
    onUpsertTangibleItem: (TangibleItem) -> Unit,
    onDeleteTangibleItem: (String) -> Unit,
    onUpsertWishlistGoal: (WishlistGoal) -> Unit,
    onDeleteWishlistGoal: (String) -> Unit,
    onArchiveWishlistGoal: (String, Long) -> Unit,
    onDeleteArchivedGoal: (String) -> Unit,
    onRefresh: () -> Unit = {},
    onNotify: (String) -> Unit = {}
) {
    val colors = ToraTheme.colors
    val haptic = LocalHapticFeedback.current

    var showStopwatchSheet by remember { mutableStateOf(false) }
    var showTangibleManager by remember { mutableStateOf(false) }
    var showGoalSheet by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<WishlistGoal?>(null) }
    var showGoalArchiveSheet by remember { mutableStateOf(false) }
    var selectedLiveKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(openStopwatchTrigger) {
        if (openStopwatchTrigger > 0) {
            showStopwatchSheet = true
            onConsumeStopwatchTrigger()
        }
    }

    val currentMonth = remember { YearMonth.now() }
    val monthSummary = remember(state, currentMonth) {
        PayrollCalculator.calculateSettlementSummary(
            state = state,
            fromDate = currentMonth.atDay(1),
            toDate = currentMonth.atEndOfMonth()
        )
    }
    val paydays = remember(state) { PayrollCalculator.calculateNextPaydays(state) }
    val unpaidPair = remember(state) { PayrollCalculator.calculateGlobalUnpaidSummary(state) }
    val scheduledUnpaidPair = remember(state) { PayrollCalculator.calculateScheduledPendingUnpaidSummary(state) }
    val cumulativeEarned = remember(state) {
        PayrollCalculator.calculateSettlementSummary(
            state = state,
            fromDate = LocalDate.of(2020, 1, 1),
            toDate = LocalDate.now().plusDays(1)
        ).totalNetPay
    }

    val currentWeekWorkMinutes = remember(state) {
        val today = LocalDate.now()
        val nowDt = LocalDateTime.now()
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        (0..6).sumOf { offset ->
            PayrollCalculator.resolveCalendarDayItems(state, weekStart.plusDays(offset.toLong()), nowDt)
                .filter { it.status != ShiftStatus.ABSENT }
                .sumOf { item ->
                    val rec = item.record
                    if (rec != null) {
                        val raw = PayrollCalculator.rawDurationMinutes(rec.startMinute, rec.endMinute)
                        if (rec.breakPayType == BreakPayType.UNPAID) (raw - rec.breakMinutes).coerceAtLeast(0) else raw
                    } else {
                        val slot = item.scheduleSlot
                        val raw = PayrollCalculator.rawDurationMinutes(item.startMinute, item.endMinute)
                        if (slot != null && slot.breakPayType == BreakPayType.UNPAID) (raw - slot.breakMinutes).coerceAtLeast(0) else raw
                    }
                }
        }
    }

    val selectedTangible = state.tangibleItems.find { it.id == state.settings.selectedTangibleItemId }
        ?: state.tangibleItems.firstOrNull()

    val completelyEmpty = state.jobs.isEmpty() &&
        state.records.isEmpty() &&
        liveDashboard.activeShifts.isEmpty()

    val liveCumulative = cumulativeEarned + liveDashboard.totalEarnedWon

    val focusSection: LazyListScope.() -> Unit = {
        item(key = "home_focus_hero") {
            when {
                liveDashboard.activeShifts.isNotEmpty() -> {
                    val activeShift = liveDashboard.activeShifts.find { it.runtimeKey == selectedLiveKey }
                        ?: liveDashboard.activeShifts.first()
                    ActiveFocusTimerCard(
                        allShifts = liveDashboard.activeShifts,
                        selectedShift = activeShift,
                        selectedTangible = selectedTangible,
                        onSelectShift = { selectedLiveKey = it },
                        onOpenTangibleManager = { showTangibleManager = true },
                        onToggleBreak = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleBreak(activeShift.runtimeKey)
                        },
                        onClockOut = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onClockOut(activeShift.runtimeKey)
                            onNotify("${activeShift.title} 퇴근 처리했습니다")
                        },
                        onOpenStopwatch = { showStopwatchSheet = true }
                    )
                }
                completelyEmpty -> {
                    EmptyOnboardingFocusCard(
                        defaultMinWage = state.settings.defaultMinWage,
                        userPersona = state.settings.userPersona,
                        onAddRegularJob = onAddRegularJob,
                        onQuickAddShortTerm = onQuickAddShortTerm,
                        onOpenStopwatch = { showStopwatchSheet = true }
                    )
                }
                else -> {
                    StandbyFocusCard(
                        jobs = state.jobs,
                        templates = state.templates,
                        onStartJob = { job ->
                            val wage = PayrollCalculator.effectiveJobWage(job, LocalDate.now())
                            onStartStopwatch(
                                job.name,
                                job.emoji,
                                job.kind,
                                job.payType,
                                wage,
                                job.id,
                                job.colorHex,
                                null,
                                0,
                                BreakPayType.PAID
                            )
                            onNotify("${job.name} 출근을 시작했습니다")
                        },
                        onStartTemplate = { tpl ->
                            onStartStopwatch(
                                tpl.name,
                                tpl.emoji,
                                JobKind.SHORT_TERM,
                                tpl.payType,
                                tpl.unitAmount,
                                null,
                                tpl.colorHex,
                                null,
                                tpl.breakMinutes,
                                tpl.breakPayType
                            )
                            onNotify("${tpl.name} 출근을 시작했습니다")
                        },
                        onOpenStopwatch = { showStopwatchSheet = true }
                    )
                }
            }
        }
    }

    val weeklyHolidaySection: LazyListScope.() -> Unit = {
        if (!completelyEmpty) {
            item(key = "weekly_holiday_payday") {
                WeeklyHolidayAndPaydayCard(
                    weekWorkedMinutes = currentWeekWorkMinutes,
                    nearestPayday = paydays.firstOrNull(),
                    unpaidAmount = unpaidPair.first,
                    unpaidCount = unpaidPair.second.size,
                    scheduledPendingAmount = scheduledUnpaidPair.first,
                    scheduledPendingCount = scheduledUnpaidPair.second.size,
                    onClickPayday = { paydays.firstOrNull()?.let { onEditRegularJob(it.jobId) } },
                    onClickUnpaid = onOpenUnpaidRecords
                )
            }
        }
    }

    val overviewSection: LazyListScope.() -> Unit = {
        if (!completelyEmpty) {
            item(key = "monthly_overview") {
                val livePlusMonth = monthSummary.totalNetPay + liveDashboard.totalEarnedWon.toLong()
                ToraCard(
                    onClick = onOpenAnalytics,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicText(
                                text = "${currentMonth.monthValue}월 누적 실수령 (실시간 포함)",
                                style = ToraTheme.typography.caption.copy(color = colors.textSecondary)
                            )
                            ToraBadge(
                                text = "통계 보기 ›",
                                backgroundColor = colors.brandSoft,
                                contentColor = colors.onBrandSoft
                            )
                        }
                        OdometerText(
                            text = PayrollCalculator.formatWon(livePlusMonth),
                            style = ToraTheme.typography.display,
                            color = colors.textPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicText(
                                text = "근무 ${monthSummary.shiftCount}회",
                                style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum()
                            )
                            BasicText(
                                text = "총 ${PayrollCalculator.formatDurationKorean(monthSummary.totalWorkMinutes)}",
                                style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum()
                            )
                        }
                        if (selectedTangible != null && selectedTangible.unitPrice > 0L && livePlusMonth > 0L) {
                            val count = livePlusMonth.toDouble() / selectedTangible.unitPrice.toDouble()
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surfaceSecondary)
                                    .clickable { showTangibleManager = true }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ToraDuotoneIcon(
                                    icon = ToraIcons.resolveWorkplace(selectedTangible.emoji),
                                    tint = colors.brand,
                                    size = 14.dp
                                )
                                BasicText(
                                    text = "이번 달 ${selectedTangible.name} 약 ${String.format(Locale.US, "%.1f", count)}개 상당",
                                    style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum()
                                )
                            }
                        } else if (selectedTangible == null) {
                            ToraBadge(
                                text = "+ 체감 항목 추가",
                                backgroundColor = colors.surfaceSecondary,
                                contentColor = colors.textSecondary,
                                onClick = { showTangibleManager = true }
                            )
                        }
                    }
                }
            }
        }
    }

    val wishlistSection: LazyListScope.() -> Unit = {
        item(key = "wishlist_header") {
            ToraSectionHeader(
                title = "위시리스트 목표",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (state.archivedGoals.isNotEmpty()) {
                            BasicText(
                                text = "보관함 (${state.archivedGoals.size})",
                                style = ToraTheme.typography.caption.copy(color = colors.textSecondary),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showGoalArchiveSheet = true }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                        BasicText(
                            text = "+ 목표 추가",
                            style = ToraTheme.typography.caption.copy(color = colors.brand, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    editingGoal = null
                                    showGoalSheet = true
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
            )
        }
        if (state.wishlistGoals.isEmpty()) {
            item(key = "wishlist_empty") {
                ToraCard(
                    onClick = {
                        editingGoal = null
                        showGoalSheet = true
                    },
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ToraAvatarBadge(iconKey = "star", accentColor = colors.warning, size = 36.dp)
                            Column {
                                BasicText(
                                    text = "모으고 싶은 목표가 있나요?",
                                    style = ToraTheme.typography.bodyMedium.copy(color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                )
                                BasicText(
                                    text = "누적 수익과 연동해 달성률을 계산합니다",
                                    style = ToraTheme.typography.caption.copy(color = colors.textTertiary)
                                )
                            }
                        }
                        ToraDuotoneIcon(ToraIcons.ChevronRight, colors.textTertiary, size = 18.dp)
                    }
                }
            }
        } else {
            items(state.wishlistGoals, key = { "goal_${it.id}" }) { goal ->
                val progress = if (goal.targetAmount > 0L) {
                    (liveCumulative / goal.targetAmount.toDouble()).toFloat().coerceIn(0f, 1f)
                } else 0f
                val achieved = progress >= 1f
                ToraCard(
                    onClick = {
                        editingGoal = goal
                        showGoalSheet = true
                    },
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ToraAvatarBadge(
                                iconKey = goal.emoji.ifBlank { "star" },
                                accentColor = if (achieved) colors.success else colors.brand,
                                size = 38.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                BasicText(
                                    text = goal.title,
                                    style = ToraTheme.typography.headline.copy(color = colors.textPrimary),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                BasicText(
                                    text = "${PayrollCalculator.formatWon(liveCumulative.toLong().coerceAtMost(goal.targetAmount))} / ${PayrollCalculator.formatWon(goal.targetAmount)}",
                                    style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum()
                                )
                            }
                            if (achieved) {
                                ToraBadge(
                                    text = "달성 보관",
                                    backgroundColor = colors.successSoft,
                                    contentColor = colors.onSuccessSoft,
                                    onClick = {
                                        onArchiveWishlistGoal(goal.id, liveCumulative.toLong())
                                        onNotify("${goal.title} 목표를 달성 보관했습니다")
                                    }
                                )
                            } else {
                                BasicText(
                                    text = "${(progress * 100).toInt()}%",
                                    style = ToraTheme.typography.headline.copy(color = colors.brand).tnum()
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceSecondary)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(if (achieved) colors.success else colors.brand)
                            )
                        }
                    }
                }
            }
        }
    }

    val paydaysAndJobsSection: LazyListScope.() -> Unit = {
        if (paydays.size > 1) {
            item(key = "paydays_header") {
                ToraSectionHeader(title = "예정된 월급날")
            }
            items(paydays.drop(1), key = { "payday_${it.jobId}" }) { info ->
                ToraCard(
                    onClick = { onEditRegularJob(info.jobId) },
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(Color(info.colorHex))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            BasicText(
                                text = info.jobName,
                                style = ToraTheme.typography.headline.copy(color = colors.textPrimary)
                            )
                            BasicText(
                                text = "${info.adjustedPayday.monthValue}월 ${info.adjustedPayday.dayOfMonth}일 입금 예정",
                                style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum()
                            )
                        }
                        ToraBadge(
                            text = if (info.dDay <= 0L) "D-Day" else "D-${info.dDay}",
                            backgroundColor = if (info.dDay <= 3L) colors.warningSoft else colors.brandSoft,
                            contentColor = if (info.dDay <= 3L) colors.onWarningSoft else colors.onBrandSoft
                        )
                    }
                }
            }
        }

        if (state.jobs.isNotEmpty()) {
            item(key = "regular_jobs_header") {
                ToraSectionHeader(
                    title = "등록된 고정 근무지 (${state.jobs.size})",
                    trailing = {
                        BasicText(
                            text = "+ 추가",
                            style = ToraTheme.typography.caption.copy(color = colors.brand, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onAddRegularJob)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                )
            }
            items(state.jobs, key = { "job_${it.id}" }) { job ->
                val accent = Color(job.colorHex)
                val todayWage = PayrollCalculator.effectiveJobWage(job, LocalDate.now())
                ToraCard(
                    onClick = { onEditRegularJob(job.id) },
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ToraAvatarBadge(iconKey = job.emoji, accentColor = accent, size = 42.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            BasicText(
                                text = job.name,
                                style = ToraTheme.typography.headline.copy(color = colors.textPrimary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            BasicText(
                                text = "${job.payType.label} ${PayrollCalculator.formatWon(todayWage)} · ${job.taxMode.shortLabel} · 매월 ${job.paydayDay}일",
                                style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        ToraDuotoneIcon(ToraIcons.ChevronRight, colors.textTertiary, size = 18.dp)
                    }
                }
            }
        }
    }

    ToraPullToRefresh(
        onRefresh = {
            onRefresh()
            delay(280L)
        }
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(colors.canvas)
                .elasticOverscroll(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            focusSection()
            when (state.settings.userPersona) {
                UserPersona.REGULAR_FOCUSED -> {
                    weeklyHolidaySection()
                    overviewSection()
                    wishlistSection()
                    paydaysAndJobsSection()
                }
                UserPersona.MULTI_JOB -> {
                    overviewSection()
                    weeklyHolidaySection()
                    wishlistSection()
                    paydaysAndJobsSection()
                }
                UserPersona.SHORT_TERM_FREELANCE -> {
                    overviewSection()
                    wishlistSection()
                    weeklyHolidaySection()
                    paydaysAndJobsSection()
                }
            }
        }
    }

    // Manual Stopwatch Sheet
    ManualStopwatchBottomSheet(
        show = showStopwatchSheet,
        jobs = state.jobs,
        defaultMinWage = state.settings.defaultMinWage,
        onDismiss = { showStopwatchSheet = false },
        onStart = { title, iconKey, kind, payType, unit, jobId, colorHex, breakMin, breakType ->
            onStartStopwatch(title, iconKey, kind, payType, unit, jobId, colorHex, null, breakMin, breakType)
            showStopwatchSheet = false
            onNotify("$title 스톱워치를 시작했습니다")
        }
    )

    // Tangible Items Manager Sheet
    TangibleItemsManagerSheet(
        show = showTangibleManager,
        items = state.tangibleItems,
        selectedId = state.settings.selectedTangibleItemId,
        onDismiss = { showTangibleManager = false },
        onSelect = {
            onSelectTangibleItem(it)
            showTangibleManager = false
        },
        onUpsert = onUpsertTangibleItem,
        onDelete = onDeleteTangibleItem
    )

    // Wishlist Goal Sheet
    WishlistGoalEditSheet(
        show = showGoalSheet,
        existingGoal = editingGoal,
        onDismiss = { showGoalSheet = false },
        onSave = { goal ->
            onUpsertWishlistGoal(goal)
            showGoalSheet = false
            onNotify("${goal.title} 목표가 저장되었습니다")
        },
        onDelete = { id ->
            onDeleteWishlistGoal(id)
            showGoalSheet = false
            onNotify("목표가 삭제되었습니다")
        }
    )

    // Goal Archive Sheet
    GoalArchiveBottomSheet(
        show = showGoalArchiveSheet,
        archives = state.archivedGoals,
        onDismiss = { showGoalArchiveSheet = false },
        onDelete = { id ->
            onDeleteArchivedGoal(id)
            onNotify("보관 항목이 삭제되었습니다")
        }
    )
}

@Composable
private fun ActiveFocusTimerCard(
    allShifts: List<LiveShiftSnapshot>,
    selectedShift: LiveShiftSnapshot,
    selectedTangible: TangibleItem?,
    onSelectShift: (String) -> Unit,
    onOpenTangibleManager: () -> Unit,
    onToggleBreak: () -> Unit,
    onClockOut: () -> Unit,
    onOpenStopwatch: () -> Unit
) {
    val colors = ToraTheme.colors
    val accent = Color(selectedShift.colorHex)
    ToraCard(
        backgroundColor = colors.surface,
        borderColor = accent.copy(alpha = 0.4f),
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (allShifts.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(allShifts, key = { it.runtimeKey }) { s ->
                        ToraChip(
                            label = s.title,
                            selected = s.runtimeKey == selectedShift.runtimeKey,
                            onClick = { onSelectShift(s.runtimeKey) }
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToraAvatarBadge(iconKey = selectedShift.emoji, accentColor = accent, size = 40.dp)
                Column(modifier = Modifier.weight(1f)) {
                    BasicText(
                        text = selectedShift.title,
                        style = ToraTheme.typography.headline.copy(color = colors.textPrimary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    BasicText(
                        text = if (selectedShift.isPaused) "휴게 중 · ${selectedShift.pauseReason ?: "일시정지"}" else "실시간 근무 중 · ${PayrollCalculator.formatWon(selectedShift.unitAmount)}",
                        style = ToraTheme.typography.caption.copy(color = if (selectedShift.isPaused) colors.warning else colors.textSecondary).tnum()
                    )
                }
                if (selectedShift.isBoostActive) {
                    ToraBadge(
                        text = String.format(Locale.US, "%.1fx", selectedShift.boostMultiplier),
                        backgroundColor = colors.warningSoft,
                        contentColor = colors.onWarningSoft
                    )
                }
            }

            OdometerText(
                text = PayrollCalculator.formatWon(selectedShift.liveEarnedWon.toLong()),
                style = ToraTheme.typography.display.copy(fontSize = 34.sp, lineHeight = 40.sp),
                color = if (selectedShift.isPaused) colors.textSecondary else colors.brand
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText(
                    text = "경과 ${PayrollCalculator.formatDurationKorean((selectedShift.elapsedWorkMillis / 60_000L).toInt())}",
                    style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum()
                )
                BasicText(
                    text = "분당 +${String.format(Locale.US, "%,.0f", selectedShift.perMinuteRateWon)}원",
                    style = ToraTheme.typography.caption.copy(color = colors.brand, fontWeight = FontWeight.SemiBold).tnum()
                )
            }

            selectedShift.progressFraction?.let { frac ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceSecondary)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(frac.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(accent)
                    )
                }
            }

            if (selectedTangible != null && selectedTangible.unitPrice > 0L) {
                val qty = selectedShift.liveEarnedWon / selectedTangible.unitPrice.toDouble()
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceSecondary)
                        .clickable(onClick = onOpenTangibleManager)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ToraDuotoneIcon(ToraIcons.resolveWorkplace(selectedTangible.emoji), colors.brand, size = 14.dp)
                    BasicText(
                        text = "${selectedTangible.name} 약 ${String.format(Locale.US, "%.2f", qty)}개",
                        style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum()
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToraButton(
                    text = if (selectedShift.isPaused) "재개" else "휴게",
                    style = ToraButtonStyle.SECONDARY,
                    leadingIcon = if (selectedShift.isPaused) ToraIcons.Play else ToraIcons.Pause,
                    onClick = onToggleBreak,
                    modifier = Modifier.weight(1f)
                )
                ToraButton(
                    text = "퇴근",
                    style = ToraButtonStyle.DESTRUCTIVE,
                    leadingIcon = ToraIcons.Stop,
                    onClick = onClockOut,
                    modifier = Modifier.weight(1f)
                )
                ToraIconButton(
                    icon = ToraIcons.Plus,
                    contentDescription = "추가 스톱워치",
                    containerColor = colors.surfaceSecondary,
                    size = 46.dp,
                    onClick = onOpenStopwatch
                )
            }
        }
    }
}

@Composable
private fun EmptyOnboardingFocusCard(
    defaultMinWage: Long,
    userPersona: UserPersona,
    onAddRegularJob: () -> Unit,
    onQuickAddShortTerm: () -> Unit,
    onOpenStopwatch: () -> Unit
) {
    val colors = ToraTheme.colors
    ToraCard(contentPadding = PaddingValues(20.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ToraBadge(
                text = userPersona.label,
                backgroundColor = colors.brandSoft,
                contentColor = colors.onBrandSoft
            )
            BasicText(
                text = "첫 근무지를 등록하고\n실시간 급여 계산을 시작하세요",
                style = ToraTheme.typography.title2.copy(color = colors.textPrimary)
            )
            BasicText(
                text = "기본 최저시급 ${PayrollCalculator.formatWon(defaultMinWage)} 기준 · 주휴수당·세금 자동 계산",
                style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToraButton(
                    text = "고정 근무 등록",
                    onClick = onAddRegularJob,
                    modifier = Modifier.weight(1f)
                )
                ToraButton(
                    text = "단기 알바 등록",
                    style = ToraButtonStyle.SECONDARY,
                    onClick = onQuickAddShortTerm,
                    modifier = Modifier.weight(1f)
                )
            }
            ToraButton(
                text = "스톱워치 바로 시작",
                style = ToraButtonStyle.GHOST,
                leadingIcon = ToraIcons.Play,
                onClick = onOpenStopwatch,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun StandbyFocusCard(
    jobs: List<Job>,
    templates: List<com.albatora.app.model.ShortTermTemplate>,
    onStartJob: (Job) -> Unit,
    onStartTemplate: (com.albatora.app.model.ShortTermTemplate) -> Unit,
    onOpenStopwatch: () -> Unit
) {
    val colors = ToraTheme.colors
    ToraCard(contentPadding = PaddingValues(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BasicText(
                        text = "진행 중인 근무가 없어요",
                        style = ToraTheme.typography.title3.copy(color = colors.textPrimary)
                    )
                    BasicText(
                        text = "근무지를 눌러 실시간 시급 카운트를 시작하세요",
                        style = ToraTheme.typography.caption.copy(color = colors.textSecondary)
                    )
                }
                ToraDuotoneIcon(ToraIcons.Clock, colors.brand, size = 24.dp)
            }
            if (jobs.isNotEmpty() || templates.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(jobs, key = { "qs_job_${it.id}" }) { job ->
                        ToraChip(
                            label = job.name,
                            selected = false,
                            leadingIcon = ToraIcons.Play,
                            onClick = { onStartJob(job) }
                        )
                    }
                    items(templates, key = { "qs_tpl_${it.id}" }) { tpl ->
                        ToraChip(
                            label = tpl.name,
                            selected = false,
                            leadingIcon = ToraIcons.Play,
                            onClick = { onStartTemplate(tpl) }
                        )
                    }
                }
            }
            ToraButton(
                text = "새 근무 직접 스톱워치 시작",
                leadingIcon = ToraIcons.Play,
                onClick = onOpenStopwatch,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun WeeklyHolidayAndPaydayCard(
    weekWorkedMinutes: Int,
    nearestPayday: PaydayCountdownInfo?,
    unpaidAmount: Long,
    unpaidCount: Int,
    scheduledPendingAmount: Long,
    scheduledPendingCount: Int,
    onClickPayday: () -> Unit,
    onClickUnpaid: () -> Unit
) {
    val colors = ToraTheme.colors
    val targetMinutes = 15 * 60
    val progress = (weekWorkedMinutes.toFloat() / targetMinutes.toFloat()).coerceIn(0f, 1f)
    val eligible = weekWorkedMinutes >= targetMinutes

    ToraCard(contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText(
                    text = "이번 주 주휴수당 조건",
                    style = ToraTheme.typography.caption.copy(color = colors.textSecondary, fontWeight = FontWeight.SemiBold)
                )
                ToraBadge(
                    text = if (eligible) "달성 완료" else "${PayrollCalculator.formatDurationKorean(targetMinutes - weekWorkedMinutes)} 남음",
                    backgroundColor = if (eligible) colors.successSoft else colors.brandSoft,
                    contentColor = if (eligible) colors.onSuccessSoft else colors.onBrandSoft
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText(
                    text = "${String.format(Locale.US, "%.1f", weekWorkedMinutes / 60.0)}시간 / 15.0시간",
                    style = ToraTheme.typography.headline.copy(color = colors.textPrimary).tnum()
                )
                BasicText(
                    text = "${(progress * 100).toInt()}%",
                    style = ToraTheme.typography.caption.copy(color = if (eligible) colors.success else colors.brand, fontWeight = FontWeight.Bold).tnum()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceSecondary)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(if (eligible) colors.success else colors.brand)
                )
            }
            ToraDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceSecondary)
                        .clickable(enabled = nearestPayday != null, onClick = onClickPayday)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    BasicText(
                        text = "가장 가까운 월급날",
                        style = ToraTheme.typography.label.copy(color = colors.textTertiary)
                    )
                    if (nearestPayday != null) {
                        BasicText(
                            text = "${nearestPayday.jobName} · ${if (nearestPayday.dDay <= 0) "D-Day" else "D-${nearestPayday.dDay}"}",
                            style = ToraTheme.typography.caption.copy(color = colors.textPrimary, fontWeight = FontWeight.SemiBold).tnum(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        BasicText(
                            text = "등록된 고정 근무 없음",
                            style = ToraTheme.typography.caption.copy(color = colors.textTertiary)
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (unpaidCount > 0) colors.warningSoft else colors.surfaceSecondary)
                        .clickable(onClick = onClickUnpaid)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    BasicText(
                        text = if (unpaidCount > 0) "미수금 ${unpaidCount}건" else "입금 예정 ${scheduledPendingCount}건",
                        style = ToraTheme.typography.label.copy(color = if (unpaidCount > 0) colors.onWarningSoft else colors.textTertiary)
                    )
                    BasicText(
                        text = PayrollCalculator.formatWon(if (unpaidCount > 0) unpaidAmount else scheduledPendingAmount),
                        style = ToraTheme.typography.caption.copy(
                            color = if (unpaidCount > 0) colors.onWarningSoft else colors.textPrimary,
                            fontWeight = FontWeight.Bold
                        ).tnum(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ManualStopwatchBottomSheet(
    show: Boolean,
    jobs: List<Job>,
    defaultMinWage: Long,
    onDismiss: () -> Unit,
    onStart: (
        title: String,
        iconKey: String,
        kind: JobKind,
        payType: PayType,
        unitAmount: Long,
        jobId: String?,
        colorHex: Long,
        breakMinutes: Int,
        breakPayType: BreakPayType
    ) -> Unit
) {
    val colors = ToraTheme.colors
    var title by remember(show) { mutableStateOf("") }
    var amountText by remember(show) { mutableStateOf(defaultMinWage.toString()) }
    var payTypeIdx by remember(show) { mutableIntStateOf(0) } // 0=시급, 1=일당, 2=건당
    var selectedJobId by remember(show) { mutableStateOf<String?>(null) }

    ToraBottomSheet(show = show, onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BasicText("즉석 스톱워치 시작", style = ToraTheme.typography.title3.copy(color = colors.textPrimary))
            if (jobs.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(jobs, key = { it.id }) { job ->
                        ToraChip(
                            label = job.name,
                            selected = selectedJobId == job.id,
                            onClick = {
                                selectedJobId = job.id
                                title = job.name
                                amountText = PayrollCalculator.effectiveJobWage(job, LocalDate.now()).toString()
                                payTypeIdx = when (job.payType) {
                                    PayType.HOURLY -> 0
                                    PayType.DAILY -> 1
                                    PayType.PER_TASK -> 2
                                }
                            }
                        )
                    }
                }
            }
            ToraTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = "예: 카페 대타, 물류 야간",
                label = "근무명"
            )
            ToraSegmentedControl(
                options = listOf("시급", "일당", "건당"),
                selectedIndex = payTypeIdx,
                onSelect = { payTypeIdx = it }
            )
            ToraTextField(
                value = amountText,
                onValueChange = { amountText = it.filter(Char::isDigit).take(8) },
                placeholder = defaultMinWage.toString(),
                label = "금액 (원)",
                useTnum = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            ToraButton(
                text = "지금 바로 출근",
                leadingIcon = ToraIcons.Play,
                onClick = {
                    val unit = amountText.toLongOrNull()?.coerceAtLeast(1L) ?: defaultMinWage
                    val job = jobs.find { it.id == selectedJobId }
                    val payType = when (payTypeIdx) {
                        1 -> PayType.DAILY
                        2 -> PayType.PER_TASK
                        else -> PayType.HOURLY
                    }
                    onStart(
                        title.trim().ifBlank { job?.name ?: "즉석 근무" },
                        job?.emoji ?: "store",
                        job?.kind ?: JobKind.SHORT_TERM,
                        payType,
                        unit,
                        job?.id,
                        job?.colorHex ?: 0xFF2563EB,
                        0,
                        BreakPayType.PAID
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun TangibleItemsManagerSheet(
    show: Boolean,
    items: List<TangibleItem>,
    selectedId: String?,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    onUpsert: (TangibleItem) -> Unit,
    onDelete: (String) -> Unit
) {
    val colors = ToraTheme.colors
    var name by remember(show) { mutableStateOf("") }
    var priceText by remember(show) { mutableStateOf("") }

    ToraBottomSheet(show = show, onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BasicText("체감 환산 항목", style = ToraTheme.typography.title3.copy(color = colors.textPrimary))
            items.forEach { item ->
                val isSel = item.id == selectedId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSel) colors.brandSoft else colors.surfaceSecondary)
                        .clickable { onSelect(item.id) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        ToraDuotoneIcon(
                            ToraIcons.resolveWorkplace(item.emoji),
                            if (isSel) colors.onBrandSoft else colors.textSecondary,
                            size = 18.dp
                        )
                        Column {
                            BasicText(
                                item.name,
                                style = ToraTheme.typography.bodyMedium.copy(
                                    color = if (isSel) colors.onBrandSoft else colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                            BasicText(
                                PayrollCalculator.formatWon(item.unitPrice),
                                style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum()
                            )
                        }
                    }
                    ToraIconButton(ToraIcons.Trash, "삭제", { onDelete(item.id) }, tint = colors.danger, size = 34.dp, iconSize = 16.dp)
                }
            }
            ToraDivider()
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToraTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "아메리카노",
                    label = "항목명",
                    modifier = Modifier.weight(1f)
                )
                ToraTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter(Char::isDigit).take(8) },
                    placeholder = "4500",
                    label = "가격 (원)",
                    useTnum = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
            ToraButton(
                text = "항목 추가",
                enabled = name.isNotBlank() && (priceText.toLongOrNull() ?: 0L) > 0L,
                onClick = {
                    val price = priceText.toLongOrNull() ?: return@ToraButton
                    onUpsert(
                        TangibleItem(
                            id = "tan_${UUID.randomUUID()}",
                            name = name.trim(),
                            emoji = "coffee",
                            unitPrice = price
                        )
                    )
                    name = ""
                    priceText = ""
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun WishlistGoalEditSheet(
    show: Boolean,
    existingGoal: WishlistGoal?,
    onDismiss: () -> Unit,
    onSave: (WishlistGoal) -> Unit,
    onDelete: (String) -> Unit
) {
    val colors = ToraTheme.colors
    var title by remember(show, existingGoal) { mutableStateOf(existingGoal?.title ?: "") }
    var targetText by remember(show, existingGoal) { mutableStateOf(existingGoal?.targetAmount?.toString() ?: "") }

    ToraBottomSheet(show = show, onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BasicText(
                if (existingGoal == null) "위시리스트 목표 추가" else "위시리스트 목표 수정",
                style = ToraTheme.typography.title3.copy(color = colors.textPrimary)
            )
            ToraTextField(value = title, onValueChange = { title = it }, placeholder = "예: 일본 여행 항공권", label = "목표명")
            ToraTextField(
                value = targetText,
                onValueChange = { targetText = it.filter(Char::isDigit).take(9) },
                placeholder = "500000",
                label = "목표 금액 (원)",
                useTnum = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (existingGoal != null) {
                    ToraButton(
                        text = "삭제",
                        style = ToraButtonStyle.DESTRUCTIVE,
                        onClick = { onDelete(existingGoal.id) },
                        modifier = Modifier.weight(0.7f)
                    )
                }
                ToraButton(
                    text = "저장",
                    enabled = title.isNotBlank() && (targetText.toLongOrNull() ?: 0L) > 0L,
                    onClick = {
                        val amount = targetText.toLongOrNull() ?: return@ToraButton
                        onSave(
                            WishlistGoal(
                                id = existingGoal?.id ?: "goal_${UUID.randomUUID()}",
                                title = title.trim(),
                                emoji = existingGoal?.emoji?.ifBlank { "star" } ?: "star",
                                targetAmount = amount
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun GoalArchiveBottomSheet(
    show: Boolean,
    archives: List<com.albatora.app.model.ArchivedGoalAchievement>,
    onDismiss: () -> Unit,
    onDelete: (String) -> Unit
) {
    val colors = ToraTheme.colors
    ToraBottomSheet(show = show, onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BasicText("달성 목표 보관함", style = ToraTheme.typography.title3.copy(color = colors.textPrimary))
            if (archives.isEmpty()) {
                BasicText("아직 보관된 목표가 없습니다", style = ToraTheme.typography.bodySmall.copy(color = colors.textTertiary))
            } else {
                archives.forEach { arch ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceSecondary)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            BasicText(arch.title, style = ToraTheme.typography.headline.copy(color = colors.textPrimary))
                            val date = Instant.ofEpochMilli(arch.achievedAtMillis).atZone(ZoneId.systemDefault()).toLocalDate()
                            BasicText(
                                "${PayrollCalculator.formatWon(arch.targetAmount)} · $date 달성",
                                style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum()
                            )
                        }
                        ToraIconButton(ToraIcons.Trash, "삭제", { onDelete(arch.id) }, tint = colors.danger, size = 34.dp, iconSize = 16.dp)
                    }
                }
            }
        }
    }
}
