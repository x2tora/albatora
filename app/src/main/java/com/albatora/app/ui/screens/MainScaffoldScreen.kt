package com.albatora.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.albatora.app.R
import com.albatora.app.data.AlbaToraStateHolder
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.domain.ResolvedRecordItem
import com.albatora.app.model.BreakPayType
import com.albatora.app.model.PaymentStatus
import com.albatora.app.model.WorkRecord
import com.albatora.app.ui.components.AppUpdateDialog
import com.albatora.app.ui.theme.AlbaGlassToastHost
import com.albatora.app.ui.theme.AlbaIcons
import com.albatora.app.ui.theme.AlbaQrShareDialog
import com.albatora.app.ui.theme.AlbaTheme
import com.albatora.app.ui.theme.iris.AlbaAnimatedState
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.iris.AlbaSquircleShimmer
import com.albatora.app.ui.theme.rememberAlbaToastState
import com.albatora.app.viewmodel.AlbaToraViewModel
import dev.irisui.buttons.IrisIconButton
import dev.irisui.core.IrisIcons
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.navigation.IrisBottomNavPill
import dev.irisui.navigation.IrisLargeTitleScaffold
import dev.irisui.navigation.IrisPageHost
import dev.irisui.navigation.NavCenterAction
import dev.irisui.navigation.NavItem
import dev.irisui.navigation.rememberPageStack
import dev.irisui.navigation.titleScrollOffset
import dev.irisui.popups.IrisDialog
import dev.irisui.popups.IrisFloatingToolbar
import dev.irisui.popups.ToolbarAction
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

@Serializable
sealed interface ToraRoute {
    @Serializable
    data object Main : ToraRoute

    @Serializable
    data class WorkDetail(val recordId: String, val dateIso: String) : ToraRoute

    @Serializable
    data object Analytics : ToraRoute

    @Serializable
    data object Settings : ToraRoute

    @Serializable
    data object WidgetStudio : ToraRoute

    @Serializable
    data class AddEditRegularJob(val jobId: String? = null, val prefillHourlyWage: Long? = null) : ToraRoute

    @Serializable
    data class QuickAddShortTerm(val recordId: String? = null, val initialDateIso: String? = null) : ToraRoute
}

@Composable
fun MainScaffoldScreen(
    viewModel: AlbaToraViewModel,
    launchActionNonce: Int = 0,
    launchTargetTab: Int = 0,
    launchOpenStopwatch: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isLoaded by viewModel.isLoaded.collectAsStateWithLifecycle()
    val loadError by viewModel.loadError.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    val currentMonthSummary by viewModel.currentMonthSummary.collectAsStateWithLifecycle()
    val cumulativeEarned by viewModel.cumulativeEarned.collectAsStateWithLifecycle()
    val scheduledPendingUnpaid by viewModel.scheduledPendingUnpaidSummary.collectAsStateWithLifecycle()
    val allUnpaidSummary by viewModel.allUnpaidSummary.collectAsStateWithLifecycle()
    val weeklyHolidayHeroStatus by viewModel.weeklyHolidayHeroStatus.collectAsStateWithLifecycle()
    val globalUnpaidSummary by viewModel.globalUnpaidSummary.collectAsStateWithLifecycle()
    val nextPaydays by viewModel.nextPaydays.collectAsStateWithLifecycle()
    val analyticsSummary by viewModel.analyticsSummary.collectAsStateWithLifecycle()
    val activeShiftCount by remember(viewModel) {
        viewModel.liveDashboard.map { it.activeShifts.size }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = viewModel.liveDashboard.value.activeShifts.size)
    val updateUiState by viewModel.updateUiState.collectAsStateWithLifecycle()

    val toastState = rememberAlbaToastState()
    val notify: (String) -> Unit = { message ->
        toastState.show(message)
    }

    val stack = rememberPageStack<ToraRoute>(ToraRoute.Main)
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0=홈, 1=달력, 2=기록, 3=계산기
    var showQuickRegisterSheet by remember { mutableStateOf(false) }
    var detailDiscrepancyItem by remember { mutableStateOf<ResolvedRecordItem?>(null) }
    var stopwatchTrigger by remember { mutableIntStateOf(0) }
    var unpaidFilterNonce by remember { mutableIntStateOf(0) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }
    var qrDialogState by remember { mutableStateOf<Pair<String, String>?>(null) }
    var lastQrDialogState by remember { mutableStateOf<Pair<String, String>?>(null) }

    if (qrDialogState != null) {
        lastQrDialogState = qrDialogState
    }

    val homeListState = rememberLazyListState()
    val calendarListState = rememberLazyListState()
    val recordsListState = rememberLazyListState()
    val calculatorListState = rememberLazyListState()

    val activeListState = when (selectedTab) {
        0 -> homeListState
        1 -> calendarListState
        2 -> recordsListState
        else -> calculatorListState
    }

    val currentMonth = remember(today) { YearMonth.from(today) }
    val monthNet = currentMonthSummary.totalNetPay
    val unpaidCount = globalUnpaidSummary.second.size

    val navHome = stringResource(R.string.nav_home)
    val navCalendar = stringResource(R.string.nav_calendar)
    val navRecords = stringResource(R.string.nav_records)
    val navCalculator = stringResource(R.string.nav_calculator)
    val navItems = remember(navHome, navCalendar, navRecords, navCalculator) {
        listOf(
            NavItem(navHome, IrisIcons.Home, IrisIcons.HomeFilled),
            NavItem(navCalendar, AlbaIcons.CalendarLinear, AlbaIcons.Calendar),
            NavItem(navRecords, AlbaIcons.WalletLinear, AlbaIcons.Wallet),
            NavItem(navCalculator, AlbaIcons.CalculatorLinear, AlbaIcons.Calculator)
        )
    }

    LaunchedEffect(launchActionNonce) {
        if (launchActionNonce > 0) {
            while (stack.canPop) stack.pop()
            selectedTab = launchTargetTab.coerceIn(0, 3)
            if (launchOpenStopwatch) {
                selectedTab = 0
                stopwatchTrigger++
            }
        }
    }

    // Only intercept back when there is local UI state to unwind so Android 13-16 predictive back works at root Home.
    val hasInterceptableBackState = !stack.canPop && (
        showQuickRegisterSheet || qrDialogState != null || selectionMode || selectedTab != 0
    )
    BackHandler(enabled = hasInterceptableBackState) {
        when {
            showQuickRegisterSheet -> showQuickRegisterSheet = false
            qrDialogState != null -> qrDialogState = null
            selectionMode -> {
                selectionMode = false
                selectedIds = emptySet()
            }
            selectedTab != 0 -> selectedTab = 0
        }
    }

    fun resolveRecordItem(recordId: String, dateIso: String): ResolvedRecordItem? {
        state.records.find { it.id == recordId }?.let { rec ->
            return ResolvedRecordItem(
                record = rec,
                job = state.jobs.find { it.id == rec.jobId },
                isVirtualSchedule = false,
                breakdown = PayrollCalculator.calculateShiftFinancials(rec)
            )
        }
        val date = PayrollCalculator.parseDate(dateIso, today)
        PayrollCalculator.resolveCalendarDayItems(state, date)
            .find { it.record?.id == recordId }
            ?.let { calItem ->
                val rec = calItem.record ?: return@let
                return ResolvedRecordItem(
                    record = rec,
                    job = calItem.jobId?.let { id -> state.jobs.find { it.id == id } },
                    isVirtualSchedule = calItem.isVirtualSchedule,
                    breakdown = PayrollCalculator.calculateShiftFinancials(rec)
                )
            }
        val month = YearMonth.from(date)
        return PayrollCalculator.resolveEarnedRecords(
            state = state,
            fromDate = month.atDay(1),
            toDate = month.atEndOfMonth()
        ).find { it.record.id == recordId }
    }

    fun confirmVirtual(rec: WorkRecord) {
        val realized = rec.copy(
            id = "rec_${UUID.randomUUID()}",
            isScheduledOverride = true
        )
        viewModel.upsertRecord(realized)
        notify(context.getString(R.string.toast_shift_confirmed, rec.title))
    }

    val tabTitles = listOf(
        stringResource(R.string.app_name),
        stringResource(R.string.nav_calendar),
        stringResource(R.string.title_records),
        stringResource(R.string.title_calculator)
    )
    val tabSubtitle = when (selectedTab) {
        0 -> if (activeShiftCount > 0) {
            stringResource(R.string.subtitle_home_active, activeShiftCount)
        } else {
            stringResource(R.string.subtitle_home_month, currentMonth.monthValue, PayrollCalculator.formatWon(monthNet))
        }
        1 -> stringResource(R.string.subtitle_calendar_today, today.monthValue, today.dayOfMonth)
        2 -> if (unpaidCount > 0) {
            stringResource(R.string.subtitle_records_unpaid, unpaidCount)
        } else {
            stringResource(R.string.subtitle_records_settled)
        }
        else -> stringResource(R.string.subtitle_calculator)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            loadError != null && !isLoaded -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(AlbaIris.colors.canvas)
                        .padding(AlbaIris.spacing.xl),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)
                    ) {
                        IrisText(
                            text = stringResource(R.string.load_error_title),
                            style = IrisTheme.typography.title,
                            color = IrisTheme.colors.content
                        )
                        IrisText(
                            text = loadError.orEmpty(),
                            style = IrisTheme.typography.bodySmall,
                            color = IrisTheme.colors.contentSecondary
                        )
                    }
                }
            }
            !isLoaded -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(AlbaIris.colors.canvas)
                        .statusBarsPadding()
                        .padding(horizontal = AlbaIris.spacing.md, vertical = AlbaIris.spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)
                ) {
                    AlbaSquircleShimmer(
                        modifier = Modifier.fillMaxWidth(0.45f).height(34.dp),
                        shape = AlbaIris.shapes.sm
                    )
                    AlbaSquircleShimmer(
                        modifier = Modifier.fillMaxWidth().height(176.dp),
                        shape = AlbaIris.shapes.xl
                    )
                    AlbaSquircleShimmer(
                        modifier = Modifier.fillMaxWidth().height(124.dp),
                        shape = AlbaIris.shapes.lg
                    )
                    AlbaSquircleShimmer(
                        modifier = Modifier.fillMaxWidth().height(148.dp),
                        shape = AlbaIris.shapes.xl
                    )
                }
            }
            else -> AlbaAnimatedState(
                targetState = state.settings.onboardingCompleted,
                label = "onboarding_gate"
            ) { completed ->
            if (!completed) {
                OnboardingScreen(
                    initialPersona = state.settings.userPersona,
                    initialDefaultMinWage = state.settings.defaultMinWage,
                    onComplete = { persona, minWage, loadSamples ->
                        viewModel.completeOnboarding(persona, minWage, loadSamples)
                        notify(context.getString(R.string.toast_onboarding_started, persona.label))
                    }
                )
            } else {
                IrisPageHost(stack) { route ->
                    when (route) {
                        is ToraRoute.Main -> {
                            val showSelectionBar = selectionMode && selectedTab == 2
                            IrisLargeTitleScaffold(
                                title = tabTitles.getOrElse(selectedTab) { stringResource(R.string.app_name) },
                                subtitle = tabSubtitle,
                                scrollOffset = activeListState.titleScrollOffset(),
                                dockedBottomBar = !showSelectionBar,
                                actions = {
                                    if (selectedTab == 2) {
                                        IrisIconButton(
                                            icon = AlbaIcons.Report,
                                            onClick = { stack.push(ToraRoute.Analytics) },
                                            contentDescription = stringResource(R.string.action_analytics)
                                        )
                                    }
                                    IrisIconButton(
                                        icon = AlbaIcons.Settings,
                                        onClick = { stack.push(ToraRoute.Settings) },
                                        contentDescription = stringResource(R.string.action_settings)
                                    )
                                },
                                bottomBar = {
                                    if (showSelectionBar) {
                                        Box(
                                            modifier = Modifier.fillMaxWidth(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            IrisFloatingToolbar(
                                                actions = listOf(
                                                    ToolbarAction(
                                                        label = stringResource(R.string.action_mark_paid),
                                                        icon = AlbaIcons.CheckCircle,
                                                        tint = AlbaTheme.semantic.success,
                                                        onClick = {
                                                            viewModel.markRecordsPaymentStatusBatch(selectedIds, PaymentStatus.PAID)
                                                            notify(context.getString(R.string.toast_batch_paid, selectedIds.size))
                                                            selectionMode = false
                                                            selectedIds = emptySet()
                                                        }
                                                    ),
                                                    ToolbarAction(
                                                        label = stringResource(R.string.action_mark_unpaid),
                                                        icon = AlbaIcons.AlertTriangle,
                                                        tint = AlbaTheme.semantic.warning,
                                                        onClick = {
                                                            viewModel.markRecordsPaymentStatusBatch(selectedIds, PaymentStatus.UNPAID)
                                                            notify(context.getString(R.string.toast_batch_unpaid, selectedIds.size))
                                                            selectionMode = false
                                                            selectedIds = emptySet()
                                                        }
                                                    ),
                                                    ToolbarAction(
                                                        label = stringResource(R.string.action_pin),
                                                        icon = AlbaIcons.Pin,
                                                        onClick = {
                                                            viewModel.batchSetRecordsPinned(selectedIds, true)
                                                            notify(context.getString(R.string.toast_batch_pinned, selectedIds.size))
                                                            selectionMode = false
                                                            selectedIds = emptySet()
                                                        }
                                                    ),
                                                    ToolbarAction(
                                                        label = stringResource(R.string.action_unpin),
                                                        icon = AlbaIcons.Pin,
                                                        tint = IrisTheme.colors.contentSecondary,
                                                        onClick = {
                                                            viewModel.batchSetRecordsPinned(selectedIds, false)
                                                            notify(context.getString(R.string.toast_batch_unpinned, selectedIds.size))
                                                            selectionMode = false
                                                            selectedIds = emptySet()
                                                        }
                                                    ),
                                                    ToolbarAction(
                                                        label = stringResource(R.string.action_delete),
                                                        icon = IrisIcons.Trash,
                                                        destructive = true,
                                                        onClick = { showBatchDeleteConfirm = true }
                                                    ),
                                                    ToolbarAction(
                                                        label = stringResource(R.string.action_close),
                                                        icon = IrisIcons.Close,
                                                        onClick = {
                                                            selectionMode = false
                                                            selectedIds = emptySet()
                                                        }
                                                    )
                                                ),
                                                visible = true
                                            )
                                        }
                                    } else {
                                        IrisBottomNavPill(
                                            items = navItems,
                                            selectedIndex = selectedTab,
                                            centerAction = NavCenterAction(
                                                onClick = { showQuickRegisterSheet = true },
                                                contentDescription = stringResource(R.string.nav_quick_register)
                                            ),
                                            onSelectedChange = { next ->
                                                if (selectionMode && next != 2) {
                                                    selectionMode = false
                                                    selectedIds = emptySet()
                                                }
                                                selectedTab = next
                                            },
                                            onReselected = { tab ->
                                                scope.launch {
                                                    when (tab) {
                                                        0 -> homeListState.animateScrollToItem(0)
                                                        1 -> calendarListState.animateScrollToItem(0)
                                                        2 -> recordsListState.animateScrollToItem(0)
                                                        else -> calculatorListState.animateScrollToItem(0)
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            ) { padding ->
                                AlbaAnimatedState(
                                    targetState = selectedTab,
                                    label = "main_tab"
                                ) { tab ->
                                    when (tab) {
                                        0 -> HomeScreen(
                                            state = state,
                                            liveDashboardFlow = viewModel.liveDashboard,
                                            listState = homeListState,
                                            contentPadding = padding,
                                            header = { item(key = "home_large_title") { LargeTitle() } },
                                            openStopwatchTrigger = stopwatchTrigger,
                                            onConsumeStopwatchTrigger = { stopwatchTrigger = 0 },
                                            monthSummaryOverride = currentMonthSummary,
                                            paydaysOverride = nextPaydays,
                                            unpaidSummaryOverride = globalUnpaidSummary,
                                            scheduledUnpaidOverride = scheduledPendingUnpaid,
                                            cumulativeEarnedOverride = cumulativeEarned,
                                            weeklyHolidayOverride = weeklyHolidayHeroStatus,
                                            hasWeeklyHolidayOverride = true,
                                            today = today,
                                            onAddRegularJob = { stack.push(ToraRoute.AddEditRegularJob(null, null)) },
                                            onEditRegularJob = { id -> stack.push(ToraRoute.AddEditRegularJob(id, null)) },
                                            onQuickAddShortTerm = { stack.push(ToraRoute.QuickAddShortTerm(null, null)) },
                                            onOpenUnpaidRecords = {
                                                selectedTab = 2
                                                unpaidFilterNonce++
                                            },
                                            onOpenAnalytics = { stack.push(ToraRoute.Analytics) },
                                            onToggleBreak = viewModel::toggleBreak,
                                            onClockOut = viewModel::clockOut,
                                            onRestoreScheduledShift = viewModel::restoreScheduledShift,
                                            onUnarchiveJob = { job -> viewModel.upsertJob(job.copy(isArchived = false)) },
                                            onStartStopwatch = { title, iconKey, kind, payType, unit, jobId, color, planned, breakMin, breakType ->
                                                val job = jobId?.let { id -> state.jobs.find { it.id == id } }
                                                val jobDefaults = job?.let { AlbaToraStateHolder.resolveJobStopwatchDefaults(it, today) }
                                                viewModel.startStopwatch(
                                                    title = title,
                                                    emoji = iconKey,
                                                    kind = kind,
                                                    payType = payType,
                                                    unitAmount = unit,
                                                    jobId = jobId,
                                                    colorHex = color,
                                                    plannedDurationMinutes = planned ?: jobDefaults?.plannedDurationMinutes,
                                                    unpaidBreakMinutes = jobDefaults?.unpaidBreakMinutes ?: breakMin,
                                                    breakPayType = jobDefaults?.breakPayType ?: breakType,
                                                    fixedBreakStartMinute = jobDefaults?.fixedBreakStartMinute,
                                                    fixedBreakEndMinute = jobDefaults?.fixedBreakEndMinute,
                                                    allowance = job?.allowance ?: com.albatora.app.model.AllowanceSettings(),
                                                    taxMode = job?.taxMode ?: com.albatora.app.model.TaxMode.NONE,
                                                    customTaxRatePercent = job?.customTaxRatePercent ?: 0.0,
                                                    dailyWorkerIncludeLocalTax = job?.dailyWorkerIncludeLocalTax ?: true,
                                                    insuranceComponents = job?.insuranceComponents ?: com.albatora.app.model.FourMajorInsuranceSelection(),
                                                    employerNonTaxableAllowance = job?.let {
                                                        (it.employerNonTaxableMealPerShift + it.employerNonTaxableTransportPerShift).coerceAtLeast(0L)
                                                    } ?: 0L
                                                )
                                            },
                                            onSelectTangibleItem = viewModel::selectTangibleItem,
                                            onUpsertTangibleItem = viewModel::upsertTangibleItem,
                                            onDeleteTangibleItem = viewModel::deleteTangibleItem,
                                            onUpsertWishlistGoal = viewModel::upsertWishlistGoal,
                                            onDeleteWishlistGoal = viewModel::deleteWishlistGoal,
                                            onArchiveWishlistGoal = viewModel::archiveWishlistGoal,
                                            onDeleteArchivedGoal = viewModel::deleteArchivedGoal,
                                            onNotify = notify
                                        )
                                        1 -> CalendarScreen(
                                            state = state,
                                            listState = calendarListState,
                                            contentPadding = padding,
                                            header = { item(key = "calendar_large_title") { LargeTitle() } },
                                            today = today,
                                            onOpenDetail = { id, dateIso -> stack.push(ToraRoute.WorkDetail(id, dateIso)) },
                                            onAddShortTermOnDate = { dateIso -> stack.push(ToraRoute.QuickAddShortTerm(null, dateIso)) },
                                            onConfirmVirtual = ::confirmVirtual,
                                            onTogglePaymentStatus = viewModel::togglePaymentStatus,
                                            onExtendOneHour = viewModel::extendOneHour,
                                            onQuickAdjust = viewModel::applyQuickShiftAdjustment,
                                            onMarkEarlyLeave = { viewModel.markEarlyLeave(it, 60) },
                                            onMarkAbsent = viewModel::markAbsent,
                                            onAddSubstituteFromJob = viewModel::addSubstituteFromJob,
                                            onStampTemplateOnDate = viewModel::stampTemplateOnDate,
                                            onStampTemplateOnDates = viewModel::stampTemplateOnDates,
                                            onUndoStampRecord = viewModel::deleteRecord,
                                            onUndoStampRecords = viewModel::deleteRecordsBatch,
                                            onUpsertTemplate = viewModel::upsertTemplate,
                                            onDeleteTemplate = viewModel::deleteTemplate,
                                            onNotify = notify
                                        )
                                        2 -> RecordsScreen(
                                            state = state,
                                            listState = recordsListState,
                                            contentPadding = padding,
                                            header = { item(key = "records_large_title") { LargeTitle() } },
                                            today = today,
                                            externalUnpaidFilterNonce = unpaidFilterNonce,
                                            globalUnpaidSummaryOverride = globalUnpaidSummary,
                                            currentMonthSummaryOverride = currentMonthSummary,
                                            allUnpaidSummaryOverride = allUnpaidSummary,
                                            selectionMode = selectionMode,
                                            selectedIds = selectedIds,
                                            onEnterSelectionMode = { id ->
                                                selectionMode = true
                                                selectedIds = setOf(id)
                                            },
                                            onToggleSelect = { id ->
                                                selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                                                if (selectedIds.isEmpty()) selectionMode = false
                                            },
                                            onOpenAnalytics = { stack.push(ToraRoute.Analytics) },
                                            onOpenDetail = { item -> stack.push(ToraRoute.WorkDetail(item.record.id, item.record.date)) },
                                            onEditRecord = { resolved ->
                                                if (resolved.isVirtualSchedule) {
                                                    val realized = resolved.record.copy(
                                                        id = "rec_${UUID.randomUUID()}",
                                                        isScheduledOverride = true
                                                    )
                                                    viewModel.upsertRecord(realized)
                                                    stack.push(ToraRoute.QuickAddShortTerm(realized.id, realized.date))
                                                } else {
                                                    stack.push(ToraRoute.QuickAddShortTerm(resolved.record.id, resolved.record.date))
                                                }
                                            },
                                            onShowQrDialog = { t, p -> qrDialogState = t to p },
                                            onConfirmVirtual = ::confirmVirtual,
                                            onTogglePaymentStatus = viewModel::togglePaymentStatus,
                                            onQuickAdjustRecord = viewModel::applyQuickShiftAdjustment,
                                            onUpsertActualSettlement = viewModel::upsertActualSettlement,
                                            onDeleteActualSettlement = viewModel::deleteActualSettlement,
                                            onNotify = notify
                                        )
                                        else -> CalculatorScreen(
                                            defaultMinWage = state.settings.defaultMinWage,
                                            listState = calculatorListState,
                                            contentPadding = padding,
                                            header = { item(key = "calculator_large_title") { LargeTitle() } },
                                            onCreateJobWithWage = { wage ->
                                                stack.push(ToraRoute.AddEditRegularJob(null, wage))
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        is ToraRoute.WorkDetail -> {
                            val resolved = resolveRecordItem(route.recordId, route.dateIso)
                            if (resolved == null) {
                                LaunchedEffect(Unit) { stack.pop() }
                            } else {
                                WorkDetailScreen(
                                    item = resolved,
                                    onBack = { stack.pop() },
                                    onEdit = {
                                        if (resolved.isVirtualSchedule) {
                                            val realized = resolved.record.copy(
                                                id = "rec_${UUID.randomUUID()}",
                                                isScheduledOverride = true
                                            )
                                            viewModel.upsertRecord(realized)
                                            stack.pop()
                                            stack.push(ToraRoute.QuickAddShortTerm(realized.id, realized.date))
                                        } else {
                                            stack.push(ToraRoute.QuickAddShortTerm(resolved.record.id, resolved.record.date))
                                        }
                                    },
                                    onTogglePaid = {
                                        viewModel.togglePaymentStatus(resolved.record.id)
                                        notify(context.getString(R.string.toast_payment_toggled))
                                    },
                                    onConfirmVirtual = {
                                        confirmVirtual(resolved.record)
                                        stack.pop()
                                    },
                                    onShowQrDialog = { t, p -> qrDialogState = t to p },
                                    onQuickAdjust = { addOt, addLate ->
                                        if (resolved.isVirtualSchedule) {
                                            val realized = resolved.record.copy(
                                                id = "rec_${UUID.randomUUID()}",
                                                isScheduledOverride = true,
                                                slotStartMinute = resolved.record.slotStartMinute ?: resolved.record.startMinute
                                            )
                                            viewModel.applyQuickShiftAdjustment(realized, addOt, addLate)
                                            stack.pop()
                                            stack.push(ToraRoute.WorkDetail(realized.id, realized.date))
                                        } else {
                                            viewModel.applyQuickShiftAdjustment(resolved.record, addOt, addLate)
                                        }
                                    },
                                    onOpenDiscrepancy = { detailDiscrepancyItem = resolved },
                                    onNotify = notify
                                )
                            }
                        }

                        is ToraRoute.Analytics -> {
                            AnalyticsScreen(
                                state = state,
                                analyticsSummaryOverride = analyticsSummary,
                                onBack = { stack.pop() },
                                onUpdateMonthlyGoal = viewModel::updateMonthlyIncomeGoal,
                                onUpdateAnnualThreshold = viewModel::updateAnnualIncomeThreshold,
                                onUpsertActualSettlement = viewModel::upsertActualSettlement,
                                onDeleteActualSettlement = viewModel::deleteActualSettlement,
                                onNotify = notify
                            )
                        }

                        is ToraRoute.Settings -> {
                            MoreSettingsScreen(
                                state = state,
                                updateUiState = updateUiState,
                                onBack = { stack.pop() },
                                onUpdateTheme = viewModel::updateTheme,
                                onUpdateAmoledBlack = viewModel::updateAmoledBlack,
                                onUpdateWideDualLayout = viewModel::updateWideDualLayout,
                                onUpdateOngoingNotification = viewModel::updateOngoingNotification,
                                onUpdateAutoDnd = viewModel::updateAutoDnd,
                                onUpdatePreShiftReminder = viewModel::updatePreShiftReminder,
                                onUpdatePreShiftReminderMinutes = viewModel::updatePreShiftReminderMinutes,
                                onUpdatePostShiftReminder = viewModel::updatePostShiftReminder,
                                onUpdatePaydayReminder = viewModel::updatePaydayReminder,
                                onUpdateDefaultMinWage = viewModel::updateDefaultMinWage,
                                onUpdateUserPersona = viewModel::updateUserPersona,
                                onReopenOnboarding = {
                                    viewModel.reopenOnboarding()
                                    while (stack.canPop) stack.pop()
                                },
                                onOpenWidgetStudio = { stack.push(ToraRoute.WidgetStudio) },
                                onListLocalSnapshots = viewModel::listLocalSnapshots,
                                onCreateLocalSnapshot = {
                                    viewModel.createLocalSnapshot("수동 스냅샷")
                                    notify(context.getString(R.string.toast_snapshot_created))
                                },
                                onRestoreLocalSnapshot = { snapId ->
                                    viewModel.restoreLocalSnapshot(snapId)
                                        .onSuccess { notify(context.getString(R.string.toast_snapshot_restored)) }
                                        .onFailure { notify(context.getString(R.string.toast_snapshot_restore_failed)) }
                                },
                                onExportJson = viewModel::exportBackupJson,
                                onPreviewBackupJson = viewModel::previewBackupJson,
                                onComputeBackupDiff = viewModel::computeBackupDiff,
                                onImportJson = viewModel::importBackupJson,
                                onMergeJson = viewModel::mergeBackupJson,
                                onUpdateAutoBackupTreeUri = viewModel::updateAutoBackupTreeUri,
                                onDisconnectAutoBackupFolder = viewModel::disconnectAutoBackupFolder,
                                onRunAutoBackupNow = viewModel::runAutoBackupNow,
                                onReadLatestAutoBackup = viewModel::readLatestAutoBackup,
                                onResetAllData = viewModel::resetAllData,
                                onCheckForUpdate = { viewModel.checkForUpdate(manual = true, onFeedback = notify) },
                                onNotify = notify
                            )
                        }

                        is ToraRoute.WidgetStudio -> {
                            WidgetStudioScreen(
                                state = state,
                                onUpdateWidgetConfig = viewModel::updateWidgetConfig,
                                onBack = { stack.pop() },
                                onNotify = notify
                            )
                        }

                        is ToraRoute.AddEditRegularJob -> {
                            val existing = route.jobId?.let { id -> state.jobs.find { it.id == id } }
                            AddEditRegularJobScreen(
                                existingJob = existing,
                                defaultMinWage = state.settings.defaultMinWage,
                                prefillHourlyWage = route.prefillHourlyWage,
                                allState = state,
                                onBack = { stack.pop() },
                                onSave = { job ->
                                    viewModel.upsertJob(job)
                                    notify(context.getString(R.string.toast_item_saved, job.name))
                                    stack.pop()
                                },
                                onDelete = { id ->
                                    viewModel.deleteJob(id, deleteRecords = false)
                                    notify(context.getString(R.string.toast_job_deleted))
                                    stack.pop()
                                },
                                onNotify = notify
                            )
                        }

                        is ToraRoute.QuickAddShortTerm -> {
                            val existing = route.recordId?.let { id -> state.records.find { it.id == id } }
                            QuickAddShortTermScreen(
                                existingRecord = existing,
                                initialDateIso = route.initialDateIso,
                                templates = state.templates,
                                defaultMinWage = state.settings.defaultMinWage,
                                userPersona = state.settings.userPersona,
                                allState = state,
                                onBack = { stack.pop() },
                                onSave = { rec, optionalTemplate ->
                                    viewModel.upsertRecord(rec)
                                    if (optionalTemplate != null) viewModel.upsertTemplate(optionalTemplate)
                                    notify(context.getString(R.string.toast_item_saved, rec.title))
                                    stack.pop()
                                },
                                onDelete = { id ->
                                    viewModel.deleteRecord(id)
                                    notify(context.getString(R.string.toast_record_deleted))
                                    stack.pop()
                                },
                                onNotify = notify
                            )
                        }
                    }
                }
            }
        }
        }

        // One-stop Quick Register bottom sheet
        QuickRegisterBottomSheet(
            show = showQuickRegisterSheet,
            state = state,
            today = today,
            onDismiss = { showQuickRegisterSheet = false },
            onSaveRecord = { rec -> viewModel.upsertRecord(rec) },
            onStartLiveStopwatch = { title, iconKey, kind, payType, unit, jobId, color ->
                val job = jobId?.let { id -> state.jobs.find { it.id == id } }
                val jobDefaults = job?.let { AlbaToraStateHolder.resolveJobStopwatchDefaults(it, today) }
                viewModel.startStopwatch(
                    title = title,
                    emoji = iconKey,
                    kind = kind,
                    payType = payType,
                    unitAmount = unit,
                    jobId = jobId,
                    colorHex = color,
                    plannedDurationMinutes = jobDefaults?.plannedDurationMinutes,
                    unpaidBreakMinutes = jobDefaults?.unpaidBreakMinutes ?: 0,
                    breakPayType = jobDefaults?.breakPayType ?: BreakPayType.PAID,
                    fixedBreakStartMinute = jobDefaults?.fixedBreakStartMinute,
                    fixedBreakEndMinute = jobDefaults?.fixedBreakEndMinute,
                    allowance = job?.allowance ?: com.albatora.app.model.AllowanceSettings(),
                    taxMode = job?.taxMode ?: com.albatora.app.model.TaxMode.NONE,
                    customTaxRatePercent = job?.customTaxRatePercent ?: 0.0,
                    dailyWorkerIncludeLocalTax = job?.dailyWorkerIncludeLocalTax ?: true,
                    insuranceComponents = job?.insuranceComponents ?: com.albatora.app.model.FourMajorInsuranceSelection(),
                    employerNonTaxableAllowance = job?.let {
                        (it.employerNonTaxableMealPerShift + it.employerNonTaxableTransportPerShift).coerceAtLeast(0L)
                    } ?: 0L
                )
                selectedTab = 0
                notify(context.getString(R.string.toast_shift_started, title))
            },
            onOpenAddRegularJob = { stack.push(ToraRoute.AddEditRegularJob(null, null)) },
            onOpenFullShortTerm = { dateIso -> stack.push(ToraRoute.QuickAddShortTerm(null, dateIso)) },
            onNotify = notify
        )

        // QR Share Dialog (always mounted so exit animation plays)
        AlbaQrShareDialog(
            visible = qrDialogState != null,
            title = (qrDialogState ?: lastQrDialogState)?.first.orEmpty(),
            payload = (qrDialogState ?: lastQrDialogState)?.second.orEmpty(),
            onDismiss = { qrDialogState = null },
            onNotify = notify
        )

        // Batch Delete Confirmation
        IrisDialog(
            visible = showBatchDeleteConfirm,
            onDismissRequest = { showBatchDeleteConfirm = false },
            title = stringResource(R.string.dialog_batch_delete_title),
            message = stringResource(R.string.dialog_batch_delete_msg, selectedIds.size),
            confirmText = stringResource(R.string.action_delete),
            dismissText = stringResource(R.string.action_cancel),
            destructive = true,
            onConfirm = {
                viewModel.deleteRecordsBatch(selectedIds)
                notify(context.getString(R.string.toast_batch_deleted, selectedIds.size))
                selectedIds = emptySet()
                selectionMode = false
                showBatchDeleteConfirm = false
            }
        )

        // WorkDetail deposit discrepancy sheet
        val discItem = detailDiscrepancyItem
        if (discItem != null) {
            val dDate = PayrollCalculator.parseDate(discItem.record.date, today)
            val singleSummary = remember(discItem, dDate) {
                com.albatora.app.domain.SettlementSummary(
                    periodStart = dDate,
                    periodEnd = dDate,
                    totalWorkMinutes = discItem.breakdown.paidWorkMinutes,
                    shiftCount = if (discItem.record.status == com.albatora.app.model.ShiftStatus.ABSENT) 0 else 1,
                    totalBasePay = discItem.breakdown.basePay,
                    totalAllowancePay = discItem.breakdown.allowancePay,
                    totalWeeklyHolidayPay = 0L,
                    totalSiteBonus = discItem.breakdown.siteBonus,
                    totalGrossPay = discItem.breakdown.grossPay,
                    totalAgencyFee = discItem.breakdown.agencyFee,
                    totalTaxAmount = discItem.breakdown.taxAmount,
                    totalExpenses = discItem.breakdown.transportExpense + discItem.breakdown.mealExpense,
                    totalNetPay = discItem.breakdown.netPay,
                    unpaidAmount = if (discItem.record.paymentStatus == PaymentStatus.UNPAID) discItem.breakdown.netPay else 0L,
                    unpaidCount = if (discItem.record.paymentStatus == PaymentStatus.UNPAID) 1 else 0,
                    items = listOf(discItem),
                    weeklyHolidayBreakdown = emptyList(),
                    totalExtraDeduction = discItem.breakdown.extraDeduction,
                    totalNonTaxableAllowance = discItem.breakdown.nonTaxableAllowance
                )
            }
            DepositDiscrepancySheet(
                visible = true,
                title = discItem.record.title,
                jobIdKey = discItem.record.jobId ?: discItem.record.id,
                expectedSummary = singleSummary,
                job = discItem.job,
                savedRecords = state.actualSettlements,
                onDismiss = { detailDiscrepancyItem = null },
                onSave = viewModel::upsertActualSettlement,
                onDelete = viewModel::deleteActualSettlement,
                onNotify = notify
            )
        }

        // OTA Update Dialog
        AppUpdateDialog(
            uiState = updateUiState,
            onDismiss = viewModel::dismissUpdateDialog,
            onStartDownload = viewModel::startUpdateDownloadAndInstall,
            onCancelDownload = viewModel::cancelUpdateDownload,
            onInstallReadyApk = viewModel::retryApkInstall,
            onOpenPermissionSettings = viewModel::openInstallUnknownSourcesSettings
        )

        // Glass Floating Toast Host
        AlbaGlassToastHost(
            state = toastState,
            bottomInsetPadding = 112.dp
        )
    }
}
