package com.albatora.app.ui.screens

import android.app.Activity
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.domain.ResolvedRecordItem
import com.albatora.app.model.BreakPayType
import com.albatora.app.model.PaymentStatus
import com.albatora.app.model.WorkRecord
import com.albatora.app.ui.components.AppUpdateDialog
import com.albatora.app.ui.ds.CollapsingTopBar
import com.albatora.app.ui.ds.ToraAnchoredMenu
import com.albatora.app.ui.ds.ToraBottomBar
import com.albatora.app.ui.ds.ToraConfirmDialog
import com.albatora.app.ui.ds.ToraIconButton
import com.albatora.app.ui.ds.ToraIcons
import com.albatora.app.ui.ds.ToraMenuItem
import com.albatora.app.ui.ds.ToraMotion
import com.albatora.app.ui.ds.ToraSelectionFloatingBar
import com.albatora.app.ui.ds.ToraSnackbarHost
import com.albatora.app.ui.ds.ToraTheme
import com.albatora.app.viewmodel.AlbaToraViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import kotlin.math.roundToInt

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
    val colors = ToraTheme.colors
    val scope = rememberCoroutineScope()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val liveDashboard by viewModel.liveDashboard.collectAsStateWithLifecycle()
    val updateUiState by viewModel.updateUiState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val notify: (String) -> Unit = { message ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        }
    }

    val backStack = remember { mutableStateListOf<ToraRoute>(ToraRoute.Main) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0=홈, 1=달력, 2=기록, 3=계산기
    var showHomeAddMenu by remember { mutableStateOf(false) }
    var homeAddAnchor by remember { mutableStateOf<IntRect?>(null) }
    var showQuickRegisterSheet by remember { mutableStateOf(false) }
    var stopwatchTrigger by remember { mutableIntStateOf(0) }
    var unpaidFilterNonce by remember { mutableIntStateOf(0) }
    var calendarSelectedDate by remember { mutableStateOf(LocalDate.now()) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }
    var qrDialogState by remember { mutableStateOf<Pair<String, String>?>(null) }
    var lastBackPressedAtMs by remember { mutableLongStateOf(0L) }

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

    val activeCollapse by remember(selectedTab) {
        derivedStateOf {
            if (activeListState.firstVisibleItemIndex > 0) 1f
            else (activeListState.firstVisibleItemScrollOffset / 180f).coerceIn(0f, 1f)
        }
    }

    LaunchedEffect(launchActionNonce) {
        if (launchActionNonce > 0) {
            backStack.clear()
            backStack.add(ToraRoute.Main)
            selectedTab = launchTargetTab.coerceIn(0, 3)
            if (launchOpenStopwatch) {
                selectedTab = 0
                stopwatchTrigger++
            }
        }
    }

    val currentRoute = backStack.lastOrNull() ?: ToraRoute.Main
    fun popRoute() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    BackHandler {
        when {
            qrDialogState != null -> qrDialogState = null
            showHomeAddMenu -> showHomeAddMenu = false
            showQuickRegisterSheet -> showQuickRegisterSheet = false
            selectionMode -> {
                selectionMode = false
                selectedIds = emptySet()
            }
            backStack.size > 1 -> popRoute()
            selectedTab != 0 -> selectedTab = 0
            else -> {
                val now = SystemClock.elapsedRealtime()
                if (now - lastBackPressedAtMs <= 2_000L) {
                    (context as? Activity)?.finish()
                } else {
                    lastBackPressedAtMs = now
                    notify("한 번 더 누르면 종료됩니다")
                }
            }
        }
    }

    fun resolveRecordItem(recordId: String, dateIso: String): ResolvedRecordItem? {
        val month = YearMonth.from(PayrollCalculator.parseDate(dateIso))
        val summary = PayrollCalculator.calculateSettlementSummary(
            state = state,
            fromDate = month.atDay(1),
            toDate = month.atEndOfMonth()
        )
        return summary.items.find { it.record.id == recordId }
            ?: state.records.find { it.id == recordId }?.let { rec ->
                ResolvedRecordItem(
                    record = rec,
                    job = state.jobs.find { it.id == rec.jobId },
                    isVirtualSchedule = false,
                    breakdown = PayrollCalculator.calculateShiftFinancials(rec)
                )
            }
    }

    fun confirmVirtual(rec: WorkRecord) {
        val realized = rec.copy(
            id = "rec_${UUID.randomUUID()}",
            isScheduledOverride = true
        )
        viewModel.upsertRecord(realized)
        notify("${rec.title} 근무가 확정되었습니다")
    }

    val tabTitles = listOf("알바토라", "달력", "기록 · 정산", "급여 계산기")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        AnimatedContent(
            targetState = state.settings.onboardingCompleted,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
            label = "onboarding_gate"
        ) { completed ->
            if (!completed) {
                OnboardingScreen(
                    initialPersona = state.settings.userPersona,
                    initialDefaultMinWage = state.settings.defaultMinWage,
                    onComplete = { persona, minWage, loadSamples ->
                        viewModel.completeOnboarding(persona, minWage, loadSamples)
                        notify("${persona.label} 스타일로 시작합니다")
                    }
                )
            } else {
                AnimatedContent(
                    targetState = currentRoute,
                    transitionSpec = {
                        val isForward = targetState != ToraRoute.Main
                        (slideInHorizontally(ToraMotion.OffsetSpring) { if (isForward) it / 4 else -it / 4 } + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(ToraMotion.OffsetSpring) { if (isForward) -it / 4 else it / 4 } + fadeOut(tween(130)))
                    },
                    label = "route_host"
                ) { route ->
                    when (route) {
                        is ToraRoute.Main -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                CollapsingTopBar(
                                    title = tabTitles.getOrElse(selectedTab) { "알바토라" },
                                    collapseFraction = activeCollapse,
                                    actions = {
                                        when (selectedTab) {
                                            0 -> {
                                                ToraIconButton(
                                                    icon = ToraIcons.Plus,
                                                    contentDescription = "추가",
                                                    size = 40.dp,
                                                    onClick = { showHomeAddMenu = true },
                                                    modifier = Modifier.onGloballyPositioned { coords ->
                                                        val b = coords.boundsInWindow()
                                                        homeAddAnchor = IntRect(
                                                            left = b.left.roundToInt(),
                                                            top = b.top.roundToInt(),
                                                            right = b.right.roundToInt(),
                                                            bottom = b.bottom.roundToInt()
                                                        )
                                                    }
                                                )
                                            }
                                            1 -> {
                                                ToraIconButton(
                                                    icon = ToraIcons.Plus,
                                                    contentDescription = "근무 추가",
                                                    size = 40.dp,
                                                    onClick = {
                                                        backStack.add(
                                                            ToraRoute.QuickAddShortTerm(
                                                                null,
                                                                PayrollCalculator.formatDate(calendarSelectedDate)
                                                            )
                                                        )
                                                    }
                                                )
                                            }
                                            2 -> {
                                                ToraIconButton(
                                                    icon = ToraIcons.Report,
                                                    contentDescription = "통계",
                                                    size = 40.dp,
                                                    onClick = { backStack.add(ToraRoute.Analytics) }
                                                )
                                            }
                                        }
                                        ToraIconButton(
                                            icon = ToraIcons.Settings,
                                            contentDescription = "설정",
                                            size = 40.dp,
                                            onClick = { backStack.add(ToraRoute.Settings) }
                                        )
                                    }
                                )

                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    when (selectedTab) {
                                        0 -> HomeScreen(
                                            state = state,
                                            liveDashboard = liveDashboard,
                                            listState = homeListState,
                                            bottomPadding = 16.dp,
                                            openStopwatchTrigger = stopwatchTrigger,
                                            onConsumeStopwatchTrigger = { stopwatchTrigger = 0 },
                                            onAddRegularJob = { backStack.add(ToraRoute.AddEditRegularJob(null, null)) },
                                            onEditRegularJob = { id -> backStack.add(ToraRoute.AddEditRegularJob(id, null)) },
                                            onQuickAddShortTerm = { backStack.add(ToraRoute.QuickAddShortTerm(null, null)) },
                                            onOpenUnpaidRecords = {
                                                selectedTab = 2
                                                unpaidFilterNonce++
                                            },
                                            onOpenAnalytics = { backStack.add(ToraRoute.Analytics) },
                                            onToggleBreak = viewModel::toggleBreak,
                                            onClockOut = viewModel::clockOut,
                                            onStartStopwatch = { title, iconKey, kind, payType, unit, jobId, color, planned, breakMin, breakType ->
                                                viewModel.startStopwatch(
                                                    title = title,
                                                    emoji = iconKey,
                                                    kind = kind,
                                                    payType = payType,
                                                    unitAmount = unit,
                                                    jobId = jobId,
                                                    colorHex = color,
                                                    plannedDurationMinutes = planned,
                                                    unpaidBreakMinutes = breakMin,
                                                    breakPayType = breakType
                                                )
                                            },
                                            onSelectTangibleItem = viewModel::selectTangibleItem,
                                            onUpsertTangibleItem = viewModel::upsertTangibleItem,
                                            onDeleteTangibleItem = viewModel::deleteTangibleItem,
                                            onUpsertWishlistGoal = viewModel::upsertWishlistGoal,
                                            onDeleteWishlistGoal = viewModel::deleteWishlistGoal,
                                            onArchiveWishlistGoal = viewModel::archiveWishlistGoal,
                                            onDeleteArchivedGoal = viewModel::deleteArchivedGoal,
                                            onRefresh = { viewModel.refreshAll() },
                                            onNotify = notify
                                        )
                                        1 -> CalendarScreen(
                                            state = state,
                                            listState = calendarListState,
                                            bottomPadding = 16.dp,
                                            onSelectedDateChanged = { calendarSelectedDate = it },
                                            onOpenDetail = { id, dateIso -> backStack.add(ToraRoute.WorkDetail(id, dateIso)) },
                                            onAddShortTermOnDate = { dateIso -> backStack.add(ToraRoute.QuickAddShortTerm(null, dateIso)) },
                                            onConfirmVirtual = ::confirmVirtual,
                                            onTogglePaymentStatus = viewModel::togglePaymentStatus,
                                            onExtendOneHour = viewModel::extendOneHour,
                                            onMarkEarlyLeave = { viewModel.markEarlyLeave(it, 60) },
                                            onMarkAbsent = viewModel::markAbsent,
                                            onAddSubstituteFromJob = viewModel::addSubstituteFromJob,
                                            onStampTemplateOnDate = viewModel::stampTemplateOnDate,
                                            onUndoStampRecord = viewModel::deleteRecord,
                                            onNotify = notify
                                        )
                                        2 -> RecordsScreen(
                                            state = state,
                                            listState = recordsListState,
                                            bottomPadding = 16.dp,
                                            externalUnpaidFilterNonce = unpaidFilterNonce,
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
                                            onOpenAnalytics = { backStack.add(ToraRoute.Analytics) },
                                            onOpenDetail = { item -> backStack.add(ToraRoute.WorkDetail(item.record.id, item.record.date)) },
                                            onConfirmVirtual = ::confirmVirtual,
                                            onTogglePaymentStatus = viewModel::togglePaymentStatus,
                                            onNotify = notify
                                        )
                                        else -> CalculatorScreen(
                                            defaultMinWage = state.settings.defaultMinWage,
                                            listState = calculatorListState,
                                            bottomPadding = 16.dp,
                                            onCreateJobWithWage = { wage ->
                                                backStack.add(ToraRoute.AddEditRegularJob(null, wage))
                                            }
                                        )
                                    }
                                }

                                // Fixed 4-tab bottom bar swaps cleanly with spring selection floating bar
                                if (selectionMode && selectedTab == 2) {
                                    ToraSelectionFloatingBar(
                                        visible = true,
                                        selectedCount = selectedIds.size,
                                        onMarkPaid = {
                                            viewModel.markRecordsPaymentStatusBatch(selectedIds, PaymentStatus.PAID)
                                            notify("${selectedIds.size}건 입금 완료 처리됨")
                                            selectionMode = false
                                            selectedIds = emptySet()
                                        },
                                        onTogglePin = {
                                            viewModel.batchSetRecordsPinned(selectedIds, true)
                                            notify("${selectedIds.size}건 상단 고정됨")
                                            selectionMode = false
                                            selectedIds = emptySet()
                                        },
                                        onDelete = {
                                            showBatchDeleteConfirm = true
                                        },
                                        onClose = {
                                            selectionMode = false
                                            selectedIds = emptySet()
                                        }
                                    )
                                } else {
                                    ToraBottomBar(
                                        selectedTab = selectedTab,
                                        onSelectTab = {
                                            if (selectionMode && it != 2) {
                                                selectionMode = false
                                                selectedIds = emptySet()
                                            }
                                            selectedTab = it
                                        },
                                        onRetapTab = { tab ->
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
                        }

                        is ToraRoute.WorkDetail -> {
                            val resolved = resolveRecordItem(route.recordId, route.dateIso)
                            if (resolved == null) {
                                LaunchedEffect(Unit) { popRoute() }
                            } else {
                                WorkDetailScreen(
                                    item = resolved,
                                    onBack = ::popRoute,
                                    onEdit = {
                                        if (resolved.isVirtualSchedule) {
                                            val realized = resolved.record.copy(
                                                id = "rec_${UUID.randomUUID()}",
                                                isScheduledOverride = true
                                            )
                                            viewModel.upsertRecord(realized)
                                            popRoute()
                                            backStack.add(ToraRoute.QuickAddShortTerm(realized.id, realized.date))
                                        } else {
                                            backStack.add(ToraRoute.QuickAddShortTerm(resolved.record.id, resolved.record.date))
                                        }
                                    },
                                    onTogglePaid = {
                                        viewModel.togglePaymentStatus(resolved.record.id)
                                        notify("입금 상태를 변경했습니다")
                                    },
                                    onConfirmVirtual = {
                                        confirmVirtual(resolved.record)
                                        popRoute()
                                    },
                                    onShowQrDialog = { t, p -> qrDialogState = t to p },
                                    onNotify = notify
                                )
                            }
                        }

                        is ToraRoute.Analytics -> {
                            AnalyticsScreen(
                                state = state,
                                onBack = ::popRoute,
                                onUpdateMonthlyGoal = viewModel::updateMonthlyIncomeGoal,
                                onUpdateAnnualThreshold = viewModel::updateAnnualIncomeThreshold,
                                onNotify = notify
                            )
                        }

                        is ToraRoute.Settings -> {
                            MoreSettingsScreen(
                                state = state,
                                updateUiState = updateUiState,
                                onBack = ::popRoute,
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
                                    backStack.clear()
                                    backStack.add(ToraRoute.Main)
                                },
                                onOpenWidgetStudio = { backStack.add(ToraRoute.WidgetStudio) },
                                onListLocalSnapshots = viewModel::listLocalSnapshots,
                                onCreateLocalSnapshot = {
                                    viewModel.createLocalSnapshot("수동 스냅샷")
                                    notify("현재 상태를 로컬 스냅샷으로 저장했습니다")
                                },
                                onRestoreLocalSnapshot = { snapId ->
                                    viewModel.restoreLocalSnapshot(snapId)
                                        .onSuccess { notify("선택한 시점으로 복원했습니다") }
                                        .onFailure { notify("스냅샷 복원 실패") }
                                },
                                onExportJson = viewModel::exportBackupJson,
                                onPreviewBackupJson = viewModel::previewBackupJson,
                                onImportJson = viewModel::importBackupJson,
                                onMergeJson = viewModel::mergeBackupJson,
                                onUpdateAutoBackupTreeUri = viewModel::updateAutoBackupTreeUri,
                                onRunAutoBackupNow = viewModel::runAutoBackupNow,
                                onResetAllData = viewModel::resetAllData,
                                onCheckForUpdate = { viewModel.checkForUpdate(manual = true, onFeedback = notify) },
                                onNotify = notify
                            )
                        }

                        is ToraRoute.WidgetStudio -> {
                            WidgetStudioScreen(
                                state = state,
                                onUpdateWidgetConfig = viewModel::updateWidgetConfig,
                                onBack = ::popRoute,
                                onNotify = notify
                            )
                        }

                        is ToraRoute.AddEditRegularJob -> {
                            val existing = route.jobId?.let { id -> state.jobs.find { it.id == id } }
                            AddEditRegularJobScreen(
                                existingJob = existing,
                                defaultMinWage = state.settings.defaultMinWage,
                                prefillHourlyWage = route.prefillHourlyWage,
                                onBack = ::popRoute,
                                onSave = { job ->
                                    viewModel.upsertJob(job)
                                    notify("${job.name} 저장됨")
                                    popRoute()
                                },
                                onDelete = { id ->
                                    viewModel.deleteJob(id, deleteRecords = false)
                                    notify("근무지가 삭제되었습니다")
                                    popRoute()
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
                                onBack = ::popRoute,
                                onSave = { rec, optionalTemplate ->
                                    viewModel.upsertRecord(rec)
                                    if (optionalTemplate != null) viewModel.upsertTemplate(optionalTemplate)
                                    notify("${rec.title} 저장됨")
                                    popRoute()
                                },
                                onDelete = { id ->
                                    viewModel.deleteRecord(id)
                                    notify("기록이 삭제되었습니다")
                                    popRoute()
                                },
                                onNotify = notify
                            )
                        }
                    }
                }
            }
        }

        // Home '+' Anchored Quick Action Menu
        ToraAnchoredMenu(
            expanded = showHomeAddMenu,
            onDismiss = { showHomeAddMenu = false },
            anchorBoundsInWindow = homeAddAnchor,
            items = listOf(
                ToraMenuItem(
                    label = "고정 근무(매장) 추가",
                    icon = ToraIcons.Store,
                    onClick = { backStack.add(ToraRoute.AddEditRegularJob(null, null)) }
                ),
                ToraMenuItem(
                    label = "단기 알바 · 일당 추가",
                    icon = ToraIcons.Calendar,
                    onClick = { backStack.add(ToraRoute.QuickAddShortTerm(null, null)) }
                ),
                ToraMenuItem(
                    label = "즉석 스톱워치 출근",
                    icon = ToraIcons.Play,
                    onClick = { stopwatchTrigger++ }
                ),
                ToraMenuItem(
                    label = "빠른 문자 등록",
                    icon = ToraIcons.Paste,
                    onClick = { showQuickRegisterSheet = true }
                )
            )
        )

        // One-stop Quick Register bottom sheet (reachable via Home '+' menu)
        QuickRegisterBottomSheet(
            show = showQuickRegisterSheet,
            state = state,
            onDismiss = { showQuickRegisterSheet = false },
            onSaveRecord = { rec -> viewModel.upsertRecord(rec) },
            onStartLiveStopwatch = { title, iconKey, kind, payType, unit, jobId, color ->
                viewModel.startStopwatch(
                    title = title,
                    emoji = iconKey,
                    kind = kind,
                    payType = payType,
                    unitAmount = unit,
                    jobId = jobId,
                    colorHex = color,
                    plannedDurationMinutes = null,
                    unpaidBreakMinutes = 0,
                    breakPayType = BreakPayType.PAID
                )
                selectedTab = 0
                notify("$title 출근을 시작했습니다")
            },
            onOpenAddRegularJob = { backStack.add(ToraRoute.AddEditRegularJob(null, null)) },
            onOpenFullShortTerm = { dateIso -> backStack.add(ToraRoute.QuickAddShortTerm(null, dateIso)) },
            onNotify = notify
        )

        // QR Share Dialog
        val qrPair = qrDialogState
        if (qrPair != null) {
            ToraQrShareDialog(
                show = true,
                title = qrPair.first,
                payload = qrPair.second,
                onDismiss = { qrDialogState = null },
                onNotify = notify
            )
        }

        // Batch Delete Confirmation
        ToraConfirmDialog(
            show = showBatchDeleteConfirm,
            title = "선택 기록 삭제",
            summary = "선택한 ${selectedIds.size}건의 근무 기록을 삭제할까요?",
            confirmText = "삭제",
            isDestructive = true,
            onDismiss = { showBatchDeleteConfirm = false },
            onConfirm = {
                viewModel.deleteRecordsBatch(selectedIds)
                notify("${selectedIds.size}건 삭제되었습니다")
                selectedIds = emptySet()
                selectionMode = false
                showBatchDeleteConfirm = false
            }
        )

        // OTA Update Dialog
        AppUpdateDialog(
            uiState = updateUiState,
            onDismiss = viewModel::dismissUpdateDialog,
            onStartDownload = viewModel::startUpdateDownloadAndInstall,
            onInstallReadyApk = viewModel::retryApkInstall
        )

        // Snackbar Host
        ToraSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 78.dp)
        )
    }
}
