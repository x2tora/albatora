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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.background
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.albatora.app.domain.LiveDashboardSnapshot
import com.albatora.app.domain.LiveShiftSnapshot
import com.albatora.app.domain.PaydayCountdownInfo
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.domain.WeeklyHolidaySummary
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.ArchivedGoalAchievement
import com.albatora.app.model.BreakPayType
import com.albatora.app.model.Job
import com.albatora.app.model.JobKind
import com.albatora.app.model.PayType
import com.albatora.app.model.ShiftStatus
import com.albatora.app.model.ShortTermTemplate
import com.albatora.app.model.TangibleItem
import com.albatora.app.model.UserPersona
import com.albatora.app.model.WishlistGoal
import com.albatora.app.ui.theme.AlbaIconTile
import com.albatora.app.ui.theme.AlbaIcons
import com.albatora.app.ui.theme.AlbaStatusPill
import com.albatora.app.ui.theme.AlbaTheme
import com.albatora.app.ui.theme.OdometerText
import com.albatora.app.ui.theme.iris.AlbaAnimatedState
import com.albatora.app.ui.theme.iris.AlbaGroupedSurface
import com.albatora.app.ui.theme.iris.AlbaHeroCard
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.iris.AlbaMetricTile
import com.albatora.app.ui.theme.iris.AlbaSurfaceCard
import com.albatora.app.ui.theme.iris.albaPressable
import com.albatora.app.ui.theme.tnum
import dev.irisui.buttons.IconButtonStyle
import dev.irisui.buttons.IrisIconButton
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.buttons.IrisTextButton
import dev.irisui.content.IrisListItem
import dev.irisui.content.IrisSectionHeader
import dev.irisui.core.IrisIcon
import dev.irisui.core.IrisIcons
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.IrisHaptic
import dev.irisui.effects.LocalColorOSHaptics
import dev.irisui.effects.rememberIrisFlingBehavior
import dev.irisui.inputs.IrisProgressBar
import dev.irisui.inputs.IrisTextField
import dev.irisui.navigation.IrisChip
import dev.irisui.navigation.IrisChipRow
import dev.irisui.navigation.IrisSegmentedTabs
import dev.irisui.popups.IrisBottomSheet
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.UUID

@Composable
fun HomeScreen(
    state: AlbaToraDataState,
    liveDashboardFlow: StateFlow<LiveDashboardSnapshot>,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(bottom = 16.dp),
    header: (LazyListScope.() -> Unit)? = null,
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
    val monthSummary = remember(state, currentMonth) {
        PayrollCalculator.calculateSettlementSummary(
            state = state,
            fromDate = currentMonth.atDay(1),
            toDate = currentMonth.atEndOfMonth()
        )
    }
    val paydays = remember(state, today) { PayrollCalculator.calculateNextPaydays(state, today) }
    val unpaidPair = remember(state, today) { PayrollCalculator.calculateGlobalUnpaidSummary(state, today) }
    val scheduledUnpaidPair = remember(state, today) { PayrollCalculator.calculateScheduledPendingUnpaidSummary(state, today) }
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
                val livePlusMonth = monthSummary.totalNetPay + liveEarnedWon
                AlbaHeroCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlbaIris.spacing.md),
                    accentColor = colors.accent,
                    onClick = onOpenAnalytics,
                    contentPadding = PaddingValues(AlbaIris.spacing.lg)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IrisText(
                                text = "${currentMonth.monthValue}월 누적 실수령 (실시간 포함)",
                                style = IrisTheme.typography.caption,
                                color = colors.contentSecondary
                            )
                            AlbaStatusPill(
                                text = "통계 보기 ›",
                                backgroundColor = semantic.infoSoft,
                                contentColor = colors.accentText
                            )
                        }
                        OdometerText(
                            text = PayrollCalculator.formatWon(livePlusMonth),
                            style = IrisTheme.typography.largeTitle,
                            color = colors.content
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.md),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IrisText(
                                text = "근무 ${monthSummary.shiftCount}회",
                                style = IrisTheme.typography.caption.tnum(),
                                color = colors.contentSecondary
                            )
                            IrisText(
                                text = "총 ${PayrollCalculator.formatDurationKorean(monthSummary.totalWorkMinutes)}",
                                style = IrisTheme.typography.caption.tnum(),
                                color = colors.contentSecondary
                            )
                        }
                        if (selectedTangible != null && selectedTangible.unitPrice > 0L && livePlusMonth > 0L) {
                            val count = livePlusMonth.toDouble() / selectedTangible.unitPrice.toDouble()
                            Row(
                                modifier = Modifier
                                    .albaPressable(
                                        shape = AlbaIris.shapes.pill,
                                        pressedScale = 0.96f,
                                        onClick = { showTangibleManager = true }
                                    )
                                    .background(AlbaIris.colors.surfaceElevated)
                                    .padding(horizontal = AlbaIris.spacing.sm, vertical = AlbaIris.spacing.xxs),
                                horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IrisIcon(
                                    imageVector = AlbaIcons.resolveWorkplace(selectedTangible.emoji),
                                    contentDescription = null,
                                    tint = colors.accentText,
                                    size = 14.dp
                                )
                                IrisText(
                                    text = "이번 달 ${selectedTangible.name} 약 ${String.format(Locale.US, "%.1f", count)}개 상당",
                                    style = IrisTheme.typography.caption.tnum(),
                                    color = colors.contentSecondary
                                )
                            }
                        } else if (selectedTangible == null) {
                            AlbaStatusPill(
                                text = "+ 체감 항목 추가",
                                backgroundColor = colors.surfaceVariant,
                                contentColor = colors.contentSecondary,
                                onClick = { showTangibleManager = true }
                            )
                        }
                    }
                }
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

    // Manual Stopwatch Sheet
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

    // Tangible Items Manager Sheet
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

    // Wishlist Goal Sheet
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

    // Goal Archive Sheet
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
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    val accent = Color(selectedShift.colorHex)

    AlbaHeroCard(
        modifier = Modifier.fillMaxWidth(),
        accentColor = accent,
        contentPadding = PaddingValues(AlbaIris.spacing.lg)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
            if (allShifts.size > 1) {
                IrisChipRow(contentPadding = PaddingValues(0.dp)) {
                    items(allShifts, key = { it.runtimeKey }) { s ->
                        IrisChip(
                            text = s.title,
                            selected = s.runtimeKey == selectedShift.runtimeKey,
                            onClick = { onSelectShift(s.runtimeKey) }
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlbaIconTile(iconKey = selectedShift.emoji, accentColor = accent, size = 40.dp)
                Column(modifier = Modifier.weight(1f)) {
                    IrisText(
                        text = selectedShift.title,
                        style = IrisTheme.typography.headline,
                        color = colors.content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IrisText(
                        text = if (selectedShift.isPaused) {
                            "휴게 중 · ${selectedShift.pauseReason ?: "일시정지"}"
                        } else {
                            "실시간 근무 중 · ${PayrollCalculator.formatWon(selectedShift.unitAmount)}"
                        },
                        style = IrisTheme.typography.caption.tnum(),
                        color = if (selectedShift.isPaused) semantic.warning else colors.contentSecondary
                    )
                }
                if (selectedShift.isBoostActive) {
                    AlbaStatusPill(
                        text = String.format(Locale.US, "%.1fx", selectedShift.boostMultiplier),
                        backgroundColor = semantic.warningSoft,
                        contentColor = semantic.onWarningSoft
                    )
                }
            }

            OdometerText(
                text = PayrollCalculator.formatWon(selectedShift.liveEarnedWon.toLong()),
                style = IrisTheme.typography.largeTitle.copy(fontSize = 36.sp, lineHeight = 42.sp),
                color = if (selectedShift.isPaused) colors.contentSecondary else colors.accentText
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IrisText(
                    text = "경과 ${PayrollCalculator.formatDurationKorean((selectedShift.elapsedWorkMillis / 60_000L).toInt())}",
                    style = IrisTheme.typography.caption.tnum(),
                    color = colors.contentSecondary
                )
                IrisText(
                    text = "분당 +${String.format(Locale.US, "%,.0f", selectedShift.perMinuteRateWon)}원",
                    style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold).tnum(),
                    color = colors.accentText
                )
            }

            selectedShift.progressFraction?.let { frac ->
                IrisProgressBar(
                    progress = frac.coerceIn(0f, 1f),
                    color = accent,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (selectedTangible != null && selectedTangible.unitPrice > 0L) {
                val qty = selectedShift.liveEarnedWon / selectedTangible.unitPrice.toDouble()
                Row(
                    modifier = Modifier
                        .albaPressable(
                            shape = AlbaIris.shapes.pill,
                            pressedScale = 0.96f,
                            onClick = onOpenTangibleManager
                        )
                        .background(AlbaIris.colors.surfaceElevated)
                        .padding(horizontal = AlbaIris.spacing.sm, vertical = AlbaIris.spacing.xxs),
                    horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IrisIcon(AlbaIcons.resolveWorkplace(selectedTangible.emoji), null, tint = colors.accentText, size = 14.dp)
                    IrisText(
                        text = "${selectedTangible.name} 약 ${String.format(Locale.US, "%.2f", qty)}개",
                        style = IrisTheme.typography.caption.tnum(),
                        color = colors.contentSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IrisSecondaryButton(
                    text = if (selectedShift.isPaused) "근무 재개" else "휴게",
                    leadingIcon = if (selectedShift.isPaused) AlbaIcons.Play else AlbaIcons.Pause,
                    containerColor = if (selectedShift.isPaused) semantic.successSoft else colors.surfaceVariant,
                    contentColor = if (selectedShift.isPaused) semantic.onSuccessSoft else colors.content,
                    onClick = onToggleBreak,
                    modifier = Modifier.weight(1f)
                )
                IrisPrimaryButton(
                    text = "퇴근",
                    leadingIcon = AlbaIcons.Stop,
                    color = colors.destructive,
                    onClick = onClockOut,
                    modifier = Modifier.weight(1f)
                )
                IrisIconButton(
                    icon = IrisIcons.Plus,
                    onClick = onOpenStopwatch,
                    contentDescription = "추가 스톱워치",
                    style = IconButtonStyle.Glass,
                    size = 44.dp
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
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    AlbaHeroCard(
        modifier = Modifier.fillMaxWidth(),
        accentColor = colors.accent,
        contentPadding = PaddingValues(AlbaIris.spacing.lg)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
            AlbaStatusPill(
                text = userPersona.label,
                backgroundColor = semantic.infoSoft,
                contentColor = colors.accentText
            )
            IrisText(
                text = "첫 근무지를 등록하고\n실시간 급여 계산을 시작하세요",
                style = IrisTheme.typography.title,
                color = colors.content
            )
            IrisText(
                text = "기본 최저시급 ${PayrollCalculator.formatWon(defaultMinWage)} 기준 · 주휴수당·세금 자동 계산",
                style = IrisTheme.typography.caption.tnum(),
                color = colors.contentSecondary
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IrisPrimaryButton(
                    text = "고정 근무 등록",
                    onClick = onAddRegularJob,
                    modifier = Modifier.weight(1f)
                )
                IrisSecondaryButton(
                    text = "단기 근무 등록",
                    containerColor = semantic.successSoft,
                    contentColor = semantic.onSuccessSoft,
                    onClick = onQuickAddShortTerm,
                    modifier = Modifier.weight(1f)
                )
            }
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                IrisTextButton(
                    text = "스톱워치 바로 시작",
                    onClick = onOpenStopwatch,
                    color = colors.accentText
                )
            }
        }
    }
}

@Composable
private fun StandbyFocusCard(
    jobs: List<Job>,
    templates: List<ShortTermTemplate>,
    onStartJob: (Job) -> Unit,
    onStartTemplate: (ShortTermTemplate) -> Unit,
    onOpenStopwatch: () -> Unit
) {
    val colors = IrisTheme.colors
    AlbaHeroCard(
        modifier = Modifier.fillMaxWidth(),
        accentColor = colors.accent,
        contentPadding = PaddingValues(AlbaIris.spacing.lg)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                    IrisText(
                        text = "진행 중인 근무가 없어요",
                        style = IrisTheme.typography.title,
                        color = colors.content
                    )
                    IrisText(
                        text = "근무지를 눌러 실시간 시급 카운트를 시작하세요",
                        style = IrisTheme.typography.bodySmall,
                        color = colors.contentSecondary
                    )
                }
                IrisIcon(AlbaIcons.Clock, null, tint = colors.accentText, size = 26.dp)
            }
            if (jobs.isNotEmpty() || templates.isNotEmpty()) {
                IrisChipRow(contentPadding = PaddingValues(0.dp)) {
                    items(jobs, key = { "qs_job_${it.id}" }) { job ->
                        IrisChip(
                            text = job.name,
                            selected = false,
                            onClick = { onStartJob(job) }
                        )
                    }
                    items(templates, key = { "qs_tpl_${it.id}" }) { tpl ->
                        IrisChip(
                            text = tpl.name,
                            selected = false,
                            onClick = { onStartTemplate(tpl) }
                        )
                    }
                }
            }
            IrisPrimaryButton(
                text = "직접 입력해 출근 시작",
                leadingIcon = AlbaIcons.Play,
                color = AlbaTheme.semantic.successButton,
                onClick = onOpenStopwatch,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun WeeklyHolidayAndPaydayCard(
    weekWorkedMinutes: Int,
    weeklyHolidayExcluded: Boolean = false,
    weeklyHolidayJobName: String? = null,
    nearestPayday: PaydayCountdownInfo?,
    unpaidAmount: Long,
    unpaidCount: Int,
    scheduledPendingAmount: Long,
    scheduledPendingCount: Int,
    onClickPayday: () -> Unit,
    onClickUnpaid: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    val targetMinutes = 15 * 60
    val progress = (weekWorkedMinutes.toFloat() / targetMinutes.toFloat()).coerceIn(0f, 1f)
    val eligible = !weeklyHolidayExcluded && weekWorkedMinutes >= targetMinutes

    AlbaSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(AlbaIris.spacing.md)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IrisText(
                    text = if (weeklyHolidayJobName != null) "이번 주 주휴수당 조건 · $weeklyHolidayJobName" else "이번 주 주휴수당 조건",
                    style = IrisTheme.typography.sectionHeader,
                    color = colors.contentSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                AlbaStatusPill(
                    text = when {
                        weeklyHolidayExcluded -> "결근/조퇴로 제외"
                        eligible -> "달성 완료"
                        else -> "${PayrollCalculator.formatDurationKorean((targetMinutes - weekWorkedMinutes).coerceAtLeast(0))} 남음"
                    },
                    backgroundColor = when {
                        weeklyHolidayExcluded -> semantic.warningSoft
                        eligible -> semantic.successSoft
                        else -> semantic.infoSoft
                    },
                    contentColor = when {
                        weeklyHolidayExcluded -> semantic.onWarningSoft
                        eligible -> semantic.onSuccessSoft
                        else -> colors.accentText
                    }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IrisText(
                    text = "${String.format(Locale.US, "%.1f", weekWorkedMinutes / 60.0)}시간 / 15.0시간",
                    style = IrisTheme.typography.headline.tnum(),
                    color = colors.content
                )
                IrisText(
                    text = "${(progress * 100).toInt()}%",
                    style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.Bold).tnum(),
                    color = if (eligible) semantic.success else colors.accentText
                )
            }
            IrisProgressBar(
                progress = progress,
                color = if (eligible) semantic.success else colors.accent,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)
            ) {
                AlbaMetricTile(
                    modifier = Modifier.weight(1f),
                    onClick = if (nearestPayday != null) onClickPayday else null
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xxs)) {
                        IrisText("가장 가까운 월급날", style = IrisTheme.typography.caption, color = colors.contentTertiary)
                        if (nearestPayday != null) {
                            IrisText(
                                text = "${nearestPayday.jobName} · ${if (nearestPayday.dDay <= 0) "D-Day" else "D-${nearestPayday.dDay}"}",
                                style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold).tnum(),
                                color = colors.content,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            IrisText("등록된 고정 근무 없음", style = IrisTheme.typography.caption, color = colors.contentTertiary)
                        }
                    }
                }
                AlbaMetricTile(
                    modifier = Modifier.weight(1f),
                    containerColor = if (unpaidCount > 0) semantic.warningSoft else AlbaIris.colors.surfaceElevated,
                    borderColor = if (unpaidCount > 0) semantic.warning.copy(alpha = 0.24f) else AlbaIris.colors.borderSubtle,
                    onClick = onClickUnpaid
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xxs)) {
                        IrisText(
                            text = if (unpaidCount > 0) "미수금 ${unpaidCount}건" else "입금 예정 ${scheduledPendingCount}건",
                            style = IrisTheme.typography.caption.tnum(),
                            color = if (unpaidCount > 0) semantic.onWarningSoft else colors.contentTertiary
                        )
                        IrisText(
                            text = PayrollCalculator.formatWon(if (unpaidCount > 0) unpaidAmount else scheduledPendingAmount),
                            style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.Bold).tnum(),
                            color = if (unpaidCount > 0) semantic.onWarningSoft else colors.content,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualStopwatchBottomSheet(
    visible: Boolean,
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
    val colors = IrisTheme.colors
    var title by remember(visible) { mutableStateOf("") }
    var amountText by remember(visible) { mutableStateOf(defaultMinWage.toString()) }
    var payTypeIdx by remember(visible) { mutableIntStateOf(0) }
    var selectedJobId by remember(visible) { mutableStateOf<String?>(null) }

    IrisBottomSheet(visible = visible, onDismissRequest = onDismiss, showHandle = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IrisText("실시간 근무 시작", style = IrisTheme.typography.title, color = colors.content)
            if (jobs.isNotEmpty()) {
                IrisChipRow(contentPadding = PaddingValues(0.dp)) {
                    items(jobs, key = { it.id }) { job ->
                        IrisChip(
                            text = job.name,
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
            IrisTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = "예: 카페 대타, 물류 야간",
                label = "근무명"
            )
            IrisSegmentedTabs(
                options = listOf("시급", "일당", "건당"),
                selectedIndex = payTypeIdx,
                onSelectedChange = { payTypeIdx = it }
            )
            IrisTextField(
                value = amountText,
                onValueChange = { amountText = it.filter(Char::isDigit).take(8) },
                placeholder = defaultMinWage.toString(),
                label = "금액 (원)",
                textStyle = IrisTheme.typography.body.tnum(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            IrisPrimaryButton(
                text = "지금 바로 출근",
                leadingIcon = AlbaIcons.Play,
                color = AlbaTheme.semantic.successButton,
                modifier = Modifier.fillMaxWidth(),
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
                        job?.colorHex ?: 0xFF6038FF,
                        0,
                        BreakPayType.PAID
                    )
                }
            )
        }
    }
}

@Composable
private fun TangibleItemsManagerSheet(
    visible: Boolean,
    items: List<TangibleItem>,
    selectedId: String?,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    onUpsert: (TangibleItem) -> Unit,
    onDelete: (String) -> Unit
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    var name by remember(visible) { mutableStateOf("") }
    var priceText by remember(visible) { mutableStateOf("") }

    IrisBottomSheet(visible = visible, onDismissRequest = onDismiss, showHandle = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IrisText("체감 환산 항목", style = IrisTheme.typography.title, color = colors.content)
            items.forEach { item ->
                val isSel = item.id == selectedId
                AlbaMetricTile(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = if (isSel) semantic.infoSoft else AlbaIris.colors.surfaceElevated,
                    borderColor = if (isSel) colors.accent.copy(alpha = 0.36f) else AlbaIris.colors.borderSubtle,
                    contentPadding = PaddingValues(horizontal = AlbaIris.spacing.sm, vertical = AlbaIris.spacing.xs),
                    onClick = { onSelect(item.id) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IrisIcon(
                                AlbaIcons.resolveWorkplace(item.emoji),
                                null,
                                tint = if (isSel) colors.accentText else colors.contentSecondary,
                                size = 18.dp
                            )
                            Column {
                                IrisText(
                                    text = item.name,
                                    style = IrisTheme.typography.headline,
                                    color = if (isSel) colors.accentText else colors.content
                                )
                                IrisText(
                                    text = PayrollCalculator.formatWon(item.unitPrice),
                                    style = IrisTheme.typography.caption.tnum(),
                                    color = colors.contentSecondary
                                )
                            }
                        }
                        IrisIconButton(
                            icon = IrisIcons.Trash,
                            onClick = { onDelete(item.id) },
                            contentDescription = "삭제",
                            style = IconButtonStyle.Plain,
                            tint = colors.destructive,
                            size = 34.dp
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = AlbaIris.spacing.xxs),
                horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)
            ) {
                IrisTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "아메리카노",
                    label = "항목명",
                    modifier = Modifier.weight(1f)
                )
                IrisTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter(Char::isDigit).take(8) },
                    placeholder = "4500",
                    label = "가격 (원)",
                    textStyle = IrisTheme.typography.body.tnum(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
            IrisPrimaryButton(
                text = "항목 추가",
                enabled = name.isNotBlank() && (priceText.toLongOrNull() ?: 0L) > 0L,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val price = priceText.toLongOrNull() ?: return@IrisPrimaryButton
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
                }
            )
        }
    }
}

@Composable
private fun WishlistGoalEditSheet(
    visible: Boolean,
    existingGoal: WishlistGoal?,
    onDismiss: () -> Unit,
    onSave: (WishlistGoal) -> Unit,
    onDelete: (String) -> Unit
) {
    val colors = IrisTheme.colors
    var title by remember(visible, existingGoal) { mutableStateOf(existingGoal?.title ?: "") }
    var targetText by remember(visible, existingGoal) { mutableStateOf(existingGoal?.targetAmount?.toString() ?: "") }

    IrisBottomSheet(visible = visible, onDismissRequest = onDismiss, showHandle = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IrisText(
                text = if (existingGoal == null) "위시리스트 목표 추가" else "위시리스트 목표 수정",
                style = IrisTheme.typography.title,
                color = colors.content
            )
            IrisTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = "예: 일본 여행 항공권",
                label = "목표명"
            )
            IrisTextField(
                value = targetText,
                onValueChange = { targetText = it.filter(Char::isDigit).take(9) },
                placeholder = "500000",
                label = "목표 금액 (원)",
                textStyle = IrisTheme.typography.body.tnum(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (existingGoal != null) {
                    IrisSecondaryButton(
                        text = "삭제",
                        contentColor = colors.destructive,
                        onClick = { onDelete(existingGoal.id) },
                        modifier = Modifier.weight(0.7f)
                    )
                }
                IrisPrimaryButton(
                    text = "저장",
                    enabled = title.isNotBlank() && (targetText.toLongOrNull() ?: 0L) > 0L,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val amount = targetText.toLongOrNull() ?: return@IrisPrimaryButton
                        onSave(
                            WishlistGoal(
                                id = existingGoal?.id ?: "goal_${UUID.randomUUID()}",
                                title = title.trim(),
                                emoji = existingGoal?.emoji?.ifBlank { "star" } ?: "star",
                                targetAmount = amount
                            )
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun GoalArchiveBottomSheet(
    visible: Boolean,
    archives: List<ArchivedGoalAchievement>,
    onDismiss: () -> Unit,
    onDelete: (String) -> Unit
) {
    val colors = IrisTheme.colors
    IrisBottomSheet(visible = visible, onDismissRequest = onDismiss, showHandle = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IrisText("달성 목표 보관함", style = IrisTheme.typography.title, color = colors.content)
            if (archives.isEmpty()) {
                IrisText("아직 보관된 목표가 없습니다", style = IrisTheme.typography.bodySmall, color = colors.contentTertiary)
            } else {
                archives.forEach { arch ->
                    AlbaMetricTile(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = AlbaIris.spacing.sm, vertical = AlbaIris.spacing.xs)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                IrisText(arch.title, style = IrisTheme.typography.headline, color = colors.content)
                                val date = Instant.ofEpochMilli(arch.achievedAtMillis).atZone(ZoneId.systemDefault()).toLocalDate()
                                IrisText(
                                    text = "${PayrollCalculator.formatWon(arch.targetAmount)} · $date 달성",
                                    style = IrisTheme.typography.caption.tnum(),
                                    color = colors.contentSecondary
                                )
                            }
                            IrisIconButton(
                                icon = IrisIcons.Trash,
                                onClick = { onDelete(arch.id) },
                                contentDescription = "삭제",
                                style = IconButtonStyle.Plain,
                                tint = colors.destructive,
                                size = 34.dp
                            )
                        }
                    }
                }
            }
        }
    }
}
