package com.albatora.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.albatora.app.domain.LiveDashboardSnapshot
import com.albatora.app.domain.PaydayCountdownInfo
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.domain.ResolvedRecordItem
import com.albatora.app.domain.SettlementSummary
import com.albatora.app.domain.WeeklyHolidaySummary
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.BreakPayType
import com.albatora.app.model.Job
import com.albatora.app.model.JobKind
import com.albatora.app.model.PayType
import com.albatora.app.model.TangibleItem
import com.albatora.app.model.UserPersona
import com.albatora.app.model.WishlistGoal
import com.albatora.app.ui.theme.AlbaIconTile
import com.albatora.app.ui.theme.AlbaStatusPill
import com.albatora.app.ui.theme.AlbaTheme
import com.albatora.app.ui.theme.iris.AlbaAnimatedState
import com.albatora.app.ui.theme.iris.AlbaGroupedSurface
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.iris.albaPressable
import com.albatora.app.ui.theme.tnum
import dev.irisui.content.IrisListItem
import dev.irisui.content.IrisSectionHeader
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.IrisHaptic
import dev.irisui.effects.LocalColorOSHaptics
import dev.irisui.effects.rememberIrisFlingBehavior
import dev.irisui.inputs.IrisProgressBar
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

@Composable
fun HomeScreen(
    state: AlbaToraDataState,
    liveDashboardFlow: StateFlow<LiveDashboardSnapshot>,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(bottom = 16.dp),
    header: (LazyListScope.() -> Unit)? = null,
    openStopwatchTrigger: Int = 0,
    onConsumeStopwatchTrigger: () -> Unit = {},
    monthSummaryOverride: SettlementSummary? = null,
    paydaysOverride: List<PaydayCountdownInfo>? = null,
    unpaidSummaryOverride: Pair<Long, List<ResolvedRecordItem>>? = null,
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
    onNotify: (String) -> Unit = {}
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    val haptics = LocalColorOSHaptics.current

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

    val lifecycleOwner = LocalLifecycleOwner.current
    var today by remember { mutableStateOf(LocalDate.now()) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val freshToday = LocalDate.now()
                if (freshToday != today) {
                    today = freshToday
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val currentMonth = remember(today) { YearMonth.from(today) }
    val fallbackMonthSummary = remember(state, currentMonth, monthSummaryOverride) {
        monthSummaryOverride ?: PayrollCalculator.calculateSettlementSummary(
            state = state,
            fromDate = currentMonth.atDay(1),
            toDate = currentMonth.atEndOfMonth()
        )
    }
    val monthSummary = monthSummaryOverride ?: fallbackMonthSummary
    val fallbackPaydays = remember(state, today, paydaysOverride) {
        paydaysOverride ?: PayrollCalculator.calculateNextPaydays(state, today)
    }
    val paydays = paydaysOverride ?: fallbackPaydays
    val fallbackUnpaidPair = remember(state, today, unpaidSummaryOverride) {
        unpaidSummaryOverride ?: PayrollCalculator.calculateGlobalUnpaidSummary(state, today)
    }
    val unpaidPair = unpaidSummaryOverride ?: fallbackUnpaidPair
    val scheduledUnpaidPair = remember(state, today) {
        PayrollCalculator.calculateScheduledPendingUnpaidSummary(state, today)
    }
    val cumulativeEarned = remember(state, today) {
        PayrollCalculator.calculateSettlementSummary(
            state = state,
            fromDate = LocalDate.of(2020, 1, 1),
            toDate = today.plusDays(1)
        ).totalNetPay
    }

    val weeklyHolidayStatus = remember(state, today) {
        val nowDt = LocalDateTime.now()
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val recordsByJob = (0..6)
            .flatMap { offset -> PayrollCalculator.resolveCalendarDayItems(state, weekStart.plusDays(offset.toLong()), nowDt) }
            .mapNotNull { it.record }
            .filter { it.jobId != null }
            .groupBy { it.jobId!! }

        val enabledHourlyJobs = state.jobs.filter {
            !it.isArchived && it.kind == JobKind.REGULAR && it.payType == PayType.HOURLY && it.weeklyHoliday.enabled
        }
        enabledHourlyJobs.mapNotNull { job ->
            PayrollCalculator.calculateWeeklyHolidaySummaries(job, recordsByJob[job.id].orEmpty())
                .firstOrNull()
                ?.let { job to it }
        }.maxWithOrNull(
            compareBy<Pair<Job, WeeklyHolidaySummary>> { it.second.eligible }
                .thenBy { !it.second.excludedByAbsenceOrEarlyLeave }
                .thenBy { it.second.paidRegularMinutes }
        )
    }

    val selectedTangible = state.tangibleItems.find { it.id == state.settings.selectedTangibleItemId }
        ?: state.tangibleItems.firstOrNull()

    val activeShiftCount by remember(liveDashboardFlow) {
        liveDashboardFlow.map { it.activeShifts.size }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = liveDashboardFlow.value.activeShifts.size)

    val completelyEmpty = state.jobs.isEmpty() &&
        state.records.isEmpty() &&
        activeShiftCount == 0

    val focusSection: LazyListScope.() -> Unit = {
        item(key = "home_focus_hero") {
            val liveDashboard by liveDashboardFlow.collectAsStateWithLifecycle()
            val lastActiveShiftsRef = remember { arrayOf(liveDashboard.activeShifts) }
            if (liveDashboard.activeShifts.isNotEmpty()) {
                lastActiveShiftsRef[0] = liveDashboard.activeShifts
            }
            val focusMode = when {
                liveDashboard.activeShifts.isNotEmpty() -> "active"
                completelyEmpty -> "empty"
                else -> "standby"
            }
            Box(modifier = Modifier.padding(horizontal = AlbaIris.spacing.md)) {
                AlbaAnimatedState(targetState = focusMode, label = "home_focus_mode") { mode ->
                    when (mode) {
                        "active" -> {
                            // Keep the exiting card bound to its last snapshot during the AnimatedContent exit transition.
                            val displayShifts = liveDashboard.activeShifts.ifEmpty { lastActiveShiftsRef[0] }
                            val activeShift = displayShifts.find { it.runtimeKey == selectedLiveKey }
                                ?: displayShifts.firstOrNull()
                            if (activeShift != null) {
                                ActiveFocusTimerCard(
                                    allShifts = displayShifts,
                                    selectedShift = activeShift,
                                    selectedTangible = selectedTangible,
                                    onSelectShift = { selectedLiveKey = it },
                                    onOpenTangibleManager = { showTangibleManager = true },
                                    onToggleBreak = {
                                        if (liveDashboard.activeShifts.any { it.runtimeKey == activeShift.runtimeKey }) {
                                            haptics.perform(IrisHaptic.ToggleOn)
                                            onToggleBreak(activeShift.runtimeKey)
                                        }
                                    },
                                    onClockOut = {
                                        if (liveDashboard.activeShifts.any { it.runtimeKey == activeShift.runtimeKey }) {
                                            haptics.perform(IrisHaptic.Confirm)
                                            onClockOut(activeShift.runtimeKey)
                                            onNotify("${activeShift.title} 퇴근 처리했습니다")
                                        }
                                    },
                                    onOpenStopwatch = { showStopwatchSheet = true }
                                )
                            }
                        }
                        "empty" -> {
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
                                    val wage = PayrollCalculator.effectiveJobWage(job, today)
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
        }
    }

    val weeklyHolidaySection: LazyListScope.() -> Unit = {
        if (!completelyEmpty) {
            item(key = "weekly_holiday_payday") {
                val whSummary = weeklyHolidayStatus?.second
                WeeklyHolidayAndPaydayCard(
                    weekWorkedMinutes = whSummary?.paidRegularMinutes ?: 0,
                    weeklyHolidayExcluded = whSummary?.excludedByAbsenceOrEarlyLeave == true,
                    weeklyHolidayJobName = if (state.jobs.count { !it.isArchived && it.kind == JobKind.REGULAR && it.payType == PayType.HOURLY && it.weeklyHoliday.enabled } > 1) {
                        weeklyHolidayStatus?.first?.name
                    } else null,
                    nearestPayday = paydays.firstOrNull(),
                    unpaidAmount = unpaidPair.first,
                    unpaidCount = unpaidPair.second.size,
                    scheduledPendingAmount = scheduledUnpaidPair.first,
                    scheduledPendingCount = scheduledUnpaidPair.second.size,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    onClickPayday = { paydays.firstOrNull()?.let { onEditRegularJob(it.jobId) } },
                    onClickUnpaid = onOpenUnpaidRecords
                )
            }
        }
    }

    val overviewSection: LazyListScope.() -> Unit = {
        if (!completelyEmpty) {
            item(key = "monthly_overview") {
                val liveEarnedWon by remember(liveDashboardFlow) {
                    liveDashboardFlow.map { it.totalEarnedWon.toLong() }.distinctUntilChanged()
                }.collectAsStateWithLifecycle(initialValue = liveDashboardFlow.value.totalEarnedWon.toLong())
                MonthlyOverviewHeroCard(
                    currentMonth = currentMonth,
                    monthSummary = monthSummary,
                    livePlusMonth = monthSummary.totalNetPay + liveEarnedWon,
                    selectedTangible = selectedTangible,
                    onOpenAnalytics = onOpenAnalytics,
                    onOpenTangibleManager = { showTangibleManager = true },
                    modifier = Modifier.padding(horizontal = AlbaIris.spacing.md)
                )
            }
        }
    }

    val wishlistSection: LazyListScope.() -> Unit = {
        item(key = "wishlist_block") {
            Column {
                IrisSectionHeader(
                    text = "위시리스트 목표",
                    topPadding = AlbaIris.spacing.sm,
                    trailing = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state.archivedGoals.isNotEmpty()) {
                                IrisText(
                                    text = "보관함 (${state.archivedGoals.size})",
                                    style = IrisTheme.typography.caption.tnum(),
                                    color = colors.contentSecondary,
                                    modifier = Modifier
                                        .albaPressable(
                                            shape = AlbaIris.shapes.xs,
                                            pressedScale = 0.95f,
                                            onClick = { showGoalArchiveSheet = true }
                                        )
                                        .padding(horizontal = AlbaIris.spacing.xxs, vertical = AlbaIris.spacing.xxs)
                                )
                            }
                            IrisText(
                                text = "+ 목표 추가",
                                style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.accentText,
                                modifier = Modifier
                                    .albaPressable(
                                        shape = AlbaIris.shapes.xs,
                                        pressedScale = 0.95f,
                                        onClick = {
                                            editingGoal = null
                                            showGoalSheet = true
                                        }
                                    )
                                    .padding(horizontal = AlbaIris.spacing.xxs, vertical = AlbaIris.spacing.xxs)
                            )
                        }
                    }
                )
                Box(modifier = Modifier.padding(horizontal = AlbaIris.spacing.md)) {
                    if (state.wishlistGoals.isEmpty()) {
                        AlbaGroupedSurface(dividerStart = 68.dp) {
                            item {
                                IrisListItem(
                                    headline = "모으고 싶은 목표가 있나요?",
                                    supporting = "누적 수익과 연동해 달성률을 계산합니다",
                                    leading = { AlbaIconTile("star", semantic.warning, size = 36.dp) },
                                    showChevron = true,
                                    onClick = {
                                        editingGoal = null
                                        showGoalSheet = true
                                    }
                                )
                            }
                        }
                    } else {
                        val liveEarnedWon by remember(liveDashboardFlow) {
                            liveDashboardFlow.map { it.totalEarnedWon }.distinctUntilChanged()
                        }.collectAsStateWithLifecycle(initialValue = liveDashboardFlow.value.totalEarnedWon)
                        val liveCumulative = cumulativeEarned + liveEarnedWon
                        AlbaGroupedSurface(dividerStart = 68.dp) {
                            state.wishlistGoals.forEach { goal ->
                                val progress = if (goal.targetAmount > 0L) {
                                    (liveCumulative / goal.targetAmount.toDouble()).toFloat().coerceIn(0f, 1f)
                                } else 0f
                                val achieved = progress >= 1f
                                item {
                                    val badgeScale by animateFloatAsState(
                                        targetValue = if (achieved) 1.04f else 1f,
                                        animationSpec = AlbaIris.motion.bouncySpring,
                                        label = "goal_achieved_scale"
                                    )
                                    Column {
                                        IrisListItem(
                                            headline = goal.title,
                                            supporting = "${PayrollCalculator.formatWon(liveCumulative.toLong().coerceAtMost(goal.targetAmount))} / ${PayrollCalculator.formatWon(goal.targetAmount)}",
                                            leading = {
                                                AlbaIconTile(
                                                    iconKey = goal.emoji.ifBlank { "star" },
                                                    accentColor = if (achieved) semantic.success else colors.accent,
                                                    size = 38.dp
                                                )
                                            },
                                            trailing = {
                                                if (achieved) {
                                                    AlbaStatusPill(
                                                        text = "달성 보관",
                                                        backgroundColor = semantic.successSoft,
                                                        contentColor = semantic.onSuccessSoft,
                                                        modifier = Modifier.graphicsLayer {
                                                            scaleX = badgeScale
                                                            scaleY = badgeScale
                                                        },
                                                        onClick = {
                                                            haptics.perform(IrisHaptic.Confirm)
                                                            onArchiveWishlistGoal(goal.id, liveCumulative.toLong())
                                                            onNotify("${goal.title} 목표를 달성 보관했습니다")
                                                        }
                                                    )
                                                } else {
                                                    IrisText(
                                                        text = "${(progress * 100).toInt()}%",
                                                        style = IrisTheme.typography.headline.tnum(),
                                                        color = colors.accentText
                                                    )
                                                }
                                            },
                                            onClick = {
                                                editingGoal = goal
                                                showGoalSheet = true
                                            }
                                        )
                                        IrisProgressBar(
                                            progress = progress,
                                            color = if (achieved) semantic.success else colors.accent,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 70.dp, end = AlbaIris.spacing.md, bottom = AlbaIris.spacing.sm)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val paydaysAndJobsSection: LazyListScope.() -> Unit = {
        if (paydays.size > 1) {
            item(key = "paydays_group") {
                Column {
                    IrisSectionHeader("예정된 월급날", topPadding = AlbaIris.spacing.sm)
                    Box(modifier = Modifier.padding(horizontal = AlbaIris.spacing.md)) {
                        AlbaGroupedSurface(dividerStart = 68.dp) {
                            paydays.drop(1).forEach { info ->
                                item {
                                    IrisListItem(
                                        headline = info.jobName,
                                        supporting = "${info.adjustedPayday.monthValue}월 ${info.adjustedPayday.dayOfMonth}일 입금 예정",
                                        leading = { AlbaIconTile("wallet", Color(info.colorHex), size = 36.dp) },
                                        trailing = {
                                            AlbaStatusPill(
                                                text = if (info.dDay <= 0L) "D-Day" else "D-${info.dDay}",
                                                backgroundColor = if (info.dDay <= 3L) semantic.warningSoft else semantic.infoSoft,
                                                contentColor = if (info.dDay <= 3L) semantic.onWarningSoft else colors.accentText
                                            )
                                        },
                                        onClick = { onEditRegularJob(info.jobId) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (state.jobs.isNotEmpty()) {
            item(key = "regular_jobs_group") {
                Column {
                    IrisSectionHeader(
                        text = "등록된 고정 근무지 (${state.jobs.size})",
                        topPadding = AlbaIris.spacing.sm,
                        trailing = {
                            IrisText(
                                text = "+ 추가",
                                style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.accentText,
                                modifier = Modifier
                                    .albaPressable(
                                        shape = AlbaIris.shapes.xs,
                                        pressedScale = 0.95f,
                                        onClick = onAddRegularJob
                                    )
                                    .padding(horizontal = AlbaIris.spacing.xxs, vertical = AlbaIris.spacing.xxs)
                            )
                        }
                    )
                    Box(modifier = Modifier.padding(horizontal = AlbaIris.spacing.md)) {
                        AlbaGroupedSurface(dividerStart = 68.dp) {
                            state.jobs.forEach { job ->
                                val todayWage = PayrollCalculator.effectiveJobWage(job, today)
                                item {
                                    IrisListItem(
                                        headline = job.name,
                                        supporting = "${job.payType.label} ${PayrollCalculator.formatWon(todayWage)} · ${job.taxMode.shortLabel} · 매월 ${job.paydayDay}일",
                                        leading = { AlbaIconTile(job.emoji, Color(job.colorHex), size = 38.dp) },
                                        showChevron = true,
                                        onClick = { onEditRegularJob(job.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        flingBehavior = rememberIrisFlingBehavior(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        header?.invoke(this)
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

    ManualStopwatchBottomSheet(
        visible = showStopwatchSheet,
        jobs = state.jobs,
        defaultMinWage = state.settings.defaultMinWage,
        onDismiss = { showStopwatchSheet = false },
        onStart = { title, iconKey, kind, payType, unit, jobId, colorHex, breakMin, breakType ->
            onStartStopwatch(title, iconKey, kind, payType, unit, jobId, colorHex, null, breakMin, breakType)
            showStopwatchSheet = false
            onNotify("$title 스톱워치를 시작했습니다")
        }
    )

    TangibleItemsManagerSheet(
        visible = showTangibleManager,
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

    WishlistGoalEditSheet(
        visible = showGoalSheet,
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

    GoalArchiveBottomSheet(
        visible = showGoalArchiveSheet,
        archives = state.archivedGoals,
        onDismiss = { showGoalArchiveSheet = false },
        onDelete = { id ->
            onDeleteArchivedGoal(id)
            onNotify("보관 항목이 삭제되었습니다")
        }
    )
}
