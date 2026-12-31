package com.albatora.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.albatora.app.R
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
    onRestoreScheduledShift: (String) -> Unit = {},
    onUnarchiveJob: (Job) -> Unit = {},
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
    var showArchivedJobs by remember { mutableStateOf(false) }
    var selectedLiveKey by remember { mutableStateOf<String?>(null) }
    var resumeTick by remember { mutableStateOf(0) }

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
                resumeTick++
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

    val activeJobs = remember(state.jobs) { state.jobs.filter { !it.isArchived } }
    val archivedJobs = remember(state.jobs) { state.jobs.filter { it.isArchived } }
    val activeShiftCount by remember(liveDashboardFlow) {
        liveDashboardFlow.map { it.activeShifts.size }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = liveDashboardFlow.value.activeShifts.size)
    val recoverableShifts = remember(state, activeShiftCount, resumeTick) {
        PayrollCalculator.findRecoverableClockedOutShifts(state, System.currentTimeMillis())
    }

    val completelyEmpty = state.jobs.isEmpty() &&
        state.records.isEmpty() &&
        activeShiftCount == 0

    val msgClockOutFmt = stringResource(R.string.home_toast_clock_out)
    val msgRecoverableRestoredFmt = stringResource(R.string.home_recoverable_toast)
    val msgJobRestoredFmt = stringResource(R.string.home_archived_job_restored_toast)
    val msgShiftStartedFmt = stringResource(R.string.toast_shift_started)
    val msgWishlistArchivedFmt = stringResource(R.string.home_wishlist_archived_toast)
    val msgStopwatchStartedFmt = stringResource(R.string.home_toast_stopwatch_started)
    val msgGoalSavedFmt = stringResource(R.string.home_toast_goal_saved)
    val msgGoalDeleted = stringResource(R.string.home_toast_goal_deleted)
    val msgArchiveDeleted = stringResource(R.string.home_toast_archive_deleted)

    val focusCard: @Composable (Modifier) -> Unit = { mod ->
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
        Box(modifier = mod) {
            AlbaAnimatedState(targetState = focusMode, label = "home_focus_mode") { mode ->
                when (mode) {
                    "active" -> {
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
                                        onNotify(String.format(msgClockOutFmt, activeShift.title))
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
                            jobs = activeJobs,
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
                                onNotify(String.format(msgShiftStartedFmt, job.name))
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
                                onNotify(String.format(msgShiftStartedFmt, tpl.name))
                            },
                            onOpenStopwatch = { showStopwatchSheet = true }
                        )
                    }
                }
            }
        }
    }

    val weeklyHolidayCard: @Composable (Modifier) -> Unit = { mod ->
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
            modifier = mod,
            onClickPayday = { paydays.firstOrNull()?.let { onEditRegularJob(it.jobId) } },
            onClickUnpaid = onOpenUnpaidRecords
        )
    }

    val overviewCard: @Composable (Modifier) -> Unit = { mod ->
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
            modifier = mod
        )
    }

    val wishlistCard: @Composable (Boolean) -> Unit = { horizontalPad ->
        Column {
            IrisSectionHeader(
                text = stringResource(R.string.home_sec_wishlist),
                topPadding = if (horizontalPad) AlbaIris.spacing.sm else 0.dp,
                horizontalPadding = if (horizontalPad) 16.dp else 0.dp,
                trailing = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.archivedGoals.isNotEmpty()) {
                            IrisText(
                                text = stringResource(R.string.home_wishlist_archive, state.archivedGoals.size),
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
                            text = stringResource(R.string.home_wishlist_add),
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
            Box(modifier = if (horizontalPad) Modifier.padding(horizontal = AlbaIris.spacing.md) else Modifier) {
                if (state.wishlistGoals.isEmpty()) {
                    AlbaGroupedSurface(dividerStart = 68.dp) {
                        item {
                            IrisListItem(
                                headline = stringResource(R.string.home_wishlist_empty_title),
                                supporting = stringResource(R.string.home_wishlist_empty_desc),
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
                                                    text = stringResource(R.string.home_wishlist_achieve),
                                                    backgroundColor = semantic.successSoft,
                                                    contentColor = semantic.onSuccessSoft,
                                                    modifier = Modifier.graphicsLayer {
                                                        scaleX = badgeScale
                                                        scaleY = badgeScale
                                                    },
                                                    onClick = {
                                                        haptics.perform(IrisHaptic.Confirm)
                                                        onArchiveWishlistGoal(goal.id, liveCumulative.toLong())
                                                        onNotify(String.format(msgWishlistArchivedFmt, goal.title))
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

    val paydaysCard: @Composable (Boolean) -> Unit = { horizontalPad ->
        Column {
            IrisSectionHeader(
                text = stringResource(R.string.home_sec_paydays),
                topPadding = if (horizontalPad) AlbaIris.spacing.sm else 0.dp,
                horizontalPadding = if (horizontalPad) 16.dp else 0.dp
            )
            Box(modifier = if (horizontalPad) Modifier.padding(horizontal = AlbaIris.spacing.md) else Modifier) {
                AlbaGroupedSurface(dividerStart = 68.dp) {
                    paydays.drop(1).forEach { info ->
                        item {
                            IrisListItem(
                                headline = info.jobName,
                                supporting = stringResource(
                                    R.string.home_payday_date_format,
                                    info.adjustedPayday.monthValue,
                                    info.adjustedPayday.dayOfMonth
                                ),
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

    val jobsCard: @Composable (Boolean) -> Unit = { horizontalPad ->
        Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)) {
            IrisSectionHeader(
                text = stringResource(R.string.home_sec_regular_jobs, activeJobs.size),
                topPadding = if (horizontalPad) AlbaIris.spacing.sm else 0.dp,
                horizontalPadding = if (horizontalPad) 16.dp else 0.dp,
                trailing = {
                    IrisText(
                        text = stringResource(R.string.action_add_short),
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
            if (activeJobs.isNotEmpty()) {
                Box(modifier = if (horizontalPad) Modifier.padding(horizontal = AlbaIris.spacing.md) else Modifier) {
                    AlbaGroupedSurface(dividerStart = 68.dp) {
                        activeJobs.forEach { job ->
                            val todayWage = PayrollCalculator.effectiveJobWage(job, today)
                            item {
                                IrisListItem(
                                    headline = job.name,
                                    supporting = "${job.payType.label} ${PayrollCalculator.formatWon(todayWage)} · ${job.taxMode.shortLabel} · ${stringResource(R.string.home_job_monthly_day, job.paydayDay)}",
                                    leading = { AlbaIconTile(job.emoji, Color(job.colorHex), size = 38.dp) },
                                    showChevron = true,
                                    onClick = { onEditRegularJob(job.id) }
                                )
                            }
                        }
                    }
                }
            }
            if (archivedJobs.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (horizontalPad) AlbaIris.spacing.md else 0.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IrisText(
                        text = stringResource(R.string.home_archived_jobs_title, archivedJobs.size),
                        style = IrisTheme.typography.caption.tnum(),
                        color = colors.contentTertiary
                    )
                    AlbaStatusPill(
                        text = stringResource(
                            if (showArchivedJobs) R.string.home_archived_jobs_collapse else R.string.home_archived_jobs_expand
                        ),
                        backgroundColor = colors.surfaceVariant,
                        contentColor = colors.contentSecondary,
                        onClick = { showArchivedJobs = !showArchivedJobs }
                    )
                }
                if (showArchivedJobs) {
                    Box(modifier = if (horizontalPad) Modifier.padding(horizontal = AlbaIris.spacing.md) else Modifier) {
                        AlbaGroupedSurface(dividerStart = 68.dp) {
                            archivedJobs.forEach { job ->
                                val todayWage = PayrollCalculator.effectiveJobWage(job, today)
                                item {
                                    IrisListItem(
                                        headline = job.name,
                                        supporting = "${job.payType.label} ${PayrollCalculator.formatWon(todayWage)} · ${job.taxMode.shortLabel}",
                                        leading = { AlbaIconTile(job.emoji, AlbaIris.colors.categorySlate, size = 38.dp) },
                                        trailing = {
                                            AlbaStatusPill(
                                                text = stringResource(R.string.home_archived_job_restore),
                                                backgroundColor = semantic.infoSoft,
                                                contentColor = colors.accentText,
                                                onClick = {
                                                    onUnarchiveJob(job)
                                                    onNotify(String.format(msgJobRestoredFmt, job.name))
                                                }
                                            )
                                        },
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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideDual = maxWidth >= 600.dp && state.settings.wideDualLayoutEnabled

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            flingBehavior = rememberIrisFlingBehavior(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            header?.invoke(this)

            if (recoverableShifts.isNotEmpty()) {
                item(key = "home_recoverable_shifts") {
                    RecoverableShiftBannerCard(
                        candidates = recoverableShifts,
                        onRestore = { candidate ->
                            haptics.perform(IrisHaptic.Confirm)
                            onRestoreScheduledShift(candidate.runtimeKey)
                            onNotify(String.format(msgRecoverableRestoredFmt, candidate.title))
                        },
                        modifier = Modifier.padding(horizontal = AlbaIris.spacing.md)
                    )
                }
            }

            if (isWideDual && !completelyEmpty) {
                item(key = "home_dual_row_1") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AlbaIris.spacing.md),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        focusCard(Modifier.weight(1f))
                        overviewCard(Modifier.weight(1f))
                    }
                }
                item(key = "home_dual_row_2") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AlbaIris.spacing.md),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        weeklyHolidayCard(Modifier.weight(1f))
                        Box(modifier = Modifier.weight(1f)) { wishlistCard(false) }
                    }
                }
                if (paydays.size > 1 && state.jobs.isNotEmpty()) {
                    item(key = "home_dual_row_3") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AlbaIris.spacing.md),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(modifier = Modifier.weight(1f)) { paydaysCard(false) }
                            Box(modifier = Modifier.weight(1f)) { jobsCard(false) }
                        }
                    }
                } else {
                    if (paydays.size > 1) {
                        item(key = "paydays_group") { paydaysCard(true) }
                    }
                    if (state.jobs.isNotEmpty()) {
                        item(key = "regular_jobs_group") { jobsCard(true) }
                    }
                }
            } else {
                item(key = "home_focus_hero") {
                    focusCard(Modifier.padding(horizontal = AlbaIris.spacing.md))
                }
                when (state.settings.userPersona) {
                    UserPersona.REGULAR_FOCUSED -> {
                        if (!completelyEmpty) {
                            item(key = "weekly_holiday_payday") { weeklyHolidayCard(Modifier.padding(horizontal = 16.dp)) }
                            item(key = "monthly_overview") { overviewCard(Modifier.padding(horizontal = AlbaIris.spacing.md)) }
                        }
                        item(key = "wishlist_block") { wishlistCard(true) }
                    }
                    UserPersona.MULTI_JOB -> {
                        if (!completelyEmpty) {
                            item(key = "monthly_overview") { overviewCard(Modifier.padding(horizontal = AlbaIris.spacing.md)) }
                            item(key = "weekly_holiday_payday") { weeklyHolidayCard(Modifier.padding(horizontal = 16.dp)) }
                        }
                        item(key = "wishlist_block") { wishlistCard(true) }
                    }
                    UserPersona.SHORT_TERM_FREELANCE -> {
                        if (!completelyEmpty) {
                            item(key = "monthly_overview") { overviewCard(Modifier.padding(horizontal = AlbaIris.spacing.md)) }
                        }
                        item(key = "wishlist_block") { wishlistCard(true) }
                        if (!completelyEmpty) {
                            item(key = "weekly_holiday_payday") { weeklyHolidayCard(Modifier.padding(horizontal = 16.dp)) }
                        }
                    }
                }
                if (paydays.size > 1) {
                    item(key = "paydays_group") { paydaysCard(true) }
                }
                if (state.jobs.isNotEmpty()) {
                    item(key = "regular_jobs_group") { jobsCard(true) }
                }
            }
        }
    }

    ManualStopwatchBottomSheet(
        visible = showStopwatchSheet,
        jobs = activeJobs,
        defaultMinWage = state.settings.defaultMinWage,
        onDismiss = { showStopwatchSheet = false },
        onStart = { title, iconKey, kind, payType, unit, jobId, colorHex, breakMin, breakType ->
            onStartStopwatch(title, iconKey, kind, payType, unit, jobId, colorHex, null, breakMin, breakType)
            showStopwatchSheet = false
            onNotify(String.format(msgStopwatchStartedFmt, title))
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
            onNotify(String.format(msgGoalSavedFmt, goal.title))
        },
        onDelete = { id ->
            onDeleteWishlistGoal(id)
            showGoalSheet = false
            onNotify(msgGoalDeleted)
        }
    )

    GoalArchiveBottomSheet(
        visible = showGoalArchiveSheet,
        archives = state.archivedGoals,
        onDismiss = { showGoalArchiveSheet = false },
        onDelete = { id ->
            onDeleteArchivedGoal(id)
            onNotify(msgArchiveDeleted)
        }
    )
}
