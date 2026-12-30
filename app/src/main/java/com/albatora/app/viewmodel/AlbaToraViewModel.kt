package com.albatora.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.albatora.app.BuildConfig
import com.albatora.app.data.AlbaToraStateHolder
import com.albatora.app.domain.AnalyticsCalculator
import com.albatora.app.domain.AnalyticsDashboardSnapshot
import com.albatora.app.domain.GoalAndThresholdInsight
import com.albatora.app.domain.LiveDashboardSnapshot
import com.albatora.app.domain.PayBreakdownSummary
import com.albatora.app.domain.PaydayCountdownInfo
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.domain.ResolvedRecordItem
import com.albatora.app.domain.SettlementSummary
import com.albatora.app.model.*
import com.albatora.app.ui.components.AppUpdatePhase
import com.albatora.app.ui.components.AppUpdateUiState
import com.albatora.app.update.AppUpdater
import com.albatora.app.update.InstallLaunchOutcome
import com.albatora.app.update.UpdateCheckOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

class AlbaToraViewModel(application: Application) : AndroidViewModel(application) {

    val stateHolder = AlbaToraStateHolder.getInstance(application)
    val state: StateFlow<AlbaToraDataState> = stateHolder.state
    val isLoaded: StateFlow<Boolean> = stateHolder.isLoaded
    val loadError: StateFlow<String?> = stateHolder.loadError

    private val _today = MutableStateFlow(LocalDate.now())
    val today: StateFlow<LocalDate> = _today.asStateFlow()

    private val _isForeground = MutableStateFlow(true)

    private val _nowEpochMillis = MutableStateFlow(System.currentTimeMillis())
    val nowEpochMillis: StateFlow<Long> = _nowEpochMillis.asStateFlow()

    val liveDashboard: StateFlow<LiveDashboardSnapshot> = combine(
        state,
        nowEpochMillis
    ) { st, nowMs ->
        PayrollCalculator.evaluateLiveDashboard(st, nowMs)
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = LiveDashboardSnapshot()
        )

    val currentMonthSummary: StateFlow<SettlementSummary> = combine(
        state,
        today
    ) { st, d ->
        val ym = YearMonth.from(d)
        PayrollCalculator.calculateSettlementSummary(
            state = st,
            fromDate = ym.atDay(1),
            toDate = ym.atEndOfMonth()
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptySettlementSummary(_today.value)
        )

    val globalUnpaidSummary: StateFlow<Pair<Long, List<ResolvedRecordItem>>> = combine(
        state,
        today
    ) { st, d ->
        PayrollCalculator.calculateGlobalUnpaidSummary(st, d)
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = 0L to emptyList()
        )

    val nextPaydays: StateFlow<List<PaydayCountdownInfo>> = combine(
        state,
        today
    ) { st, d ->
        PayrollCalculator.calculateNextPaydays(st, d)
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val analyticsSummary: StateFlow<AnalyticsDashboardSnapshot> = combine(
        state,
        today
    ) { st, d ->
        AnalyticsCalculator.evaluate(st, YearMonth.from(d), monthCount = 6)
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyAnalyticsSnapshot()
        )

    private val _updateUiState = MutableStateFlow(
        AppUpdateUiState(currentVersionName = BuildConfig.VERSION_NAME)
    )
    val updateUiState: StateFlow<AppUpdateUiState> = _updateUiState.asStateFlow()
    private var pendingDownloadedApk: File? = null

    init {
        AppUpdater.cleanupCache(application)
        checkForUpdate(manual = false)
        viewModelScope.launch(Dispatchers.Default) {
            isLoaded.first { it }
            stateHolder.syncForegroundService()
        }
        viewModelScope.launch {
            combine(
                _isForeground,
                state.map { it.activeStopwatches.size to it.scheduledRuntimes.size }.distinctUntilChanged()
            ) { fg, counts -> fg to counts }
                .distinctUntilChanged()
                .collectLatest { (fg, _) ->
                    if (!fg) return@collectLatest
                    while (isActive) {
                        _nowEpochMillis.value = System.currentTimeMillis()
                        val hasActive = state.value.activeStopwatches.isNotEmpty() ||
                            liveDashboard.value.activeShifts.isNotEmpty()
                        delay(if (hasActive) 1_000L else 5_000L)
                    }
                }
        }
    }

    fun setForeground(foreground: Boolean) {
        if (foreground) {
            refreshTodayIfChanged()
            _nowEpochMillis.value = System.currentTimeMillis()
        }
        _isForeground.value = foreground
    }

    fun refreshTodayIfChanged() {
        val freshToday = LocalDate.now()
        if (freshToday != _today.value) {
            _today.value = freshToday
        }
    }

    fun checkForUpdate(manual: Boolean = false, onFeedback: ((String) -> Unit)? = null) {
        if (_updateUiState.value.isChecking) return
        viewModelScope.launch {
            _updateUiState.update {
                it.copy(
                    isChecking = true,
                    lastStatusNote = if (manual) "최신 버전을 확인하는 중..." else it.lastStatusNote
                )
            }
            when (val outcome = AppUpdater.checkLatestRelease(BuildConfig.VERSION_NAME)) {
                is UpdateCheckOutcome.UpdateAvailable -> {
                    _updateUiState.update {
                        it.copy(
                            isChecking = false,
                            showDialog = true,
                            phase = AppUpdatePhase.Available(outcome.release),
                            lastStatusNote = "새 버전 v${outcome.release.versionName} 사용 가능"
                        )
                    }
                }
                is UpdateCheckOutcome.UpToDate -> {
                    val msg = "현재 최신 버전(v${BuildConfig.VERSION_NAME})을 사용 중입니다."
                    _updateUiState.update {
                        it.copy(
                            isChecking = false,
                            lastStatusNote = msg
                        )
                    }
                    if (manual) onFeedback?.invoke(msg)
                }
                is UpdateCheckOutcome.Failed -> {
                    val msg = if (manual) "업데이트 확인 실패: ${outcome.message}" else null
                    _updateUiState.update {
                        it.copy(
                            isChecking = false,
                            lastStatusNote = msg ?: it.lastStatusNote
                        )
                    }
                    if (manual && msg != null) onFeedback?.invoke(msg)
                }
            }
        }
    }

    fun startUpdateDownloadAndInstall() {
        val release = when (val p = _updateUiState.value.phase) {
            is AppUpdatePhase.Available -> p.release
            is AppUpdatePhase.Error -> p.release
            else -> null
        } ?: return

        viewModelScope.launch {
            _updateUiState.update {
                it.copy(
                    showDialog = true,
                    phase = AppUpdatePhase.Downloading(
                        release = release,
                        progress = 0f,
                        downloadedBytes = 0L,
                        totalBytes = release.selectedAsset.sizeBytes
                    )
                )
            }
            val result = AppUpdater.downloadApk(
                context = getApplication(),
                asset = release.selectedAsset
            ) { progress, downloaded, total ->
                _updateUiState.update { st ->
                    if (st.phase is AppUpdatePhase.Downloading) {
                        st.copy(
                            phase = AppUpdatePhase.Downloading(
                                release = release,
                                progress = progress,
                                downloadedBytes = downloaded,
                                totalBytes = total
                            )
                        )
                    } else st
                }
            }

            result.fold(
                onSuccess = { apkFile ->
                    pendingDownloadedApk = apkFile
                    when (AppUpdater.launchApkInstaller(getApplication(), apkFile)) {
                        InstallLaunchOutcome.LAUNCHED_INSTALLER -> {
                            _updateUiState.update {
                                it.copy(
                                    showDialog = true,
                                    phase = AppUpdatePhase.ReadyToInstall(release, needsPermission = false)
                                )
                            }
                        }
                        InstallLaunchOutcome.NEEDS_UNKNOWN_SOURCE_PERMISSION -> {
                            _updateUiState.update {
                                it.copy(
                                    showDialog = true,
                                    phase = AppUpdatePhase.ReadyToInstall(release, needsPermission = true)
                                )
                            }
                        }
                        InstallLaunchOutcome.FAILED -> {
                            _updateUiState.update {
                                it.copy(
                                    showDialog = true,
                                    phase = AppUpdatePhase.Error(release, "설치 화면을 실행하지 못했습니다.")
                                )
                            }
                        }
                    }
                },
                onFailure = { err ->
                    _updateUiState.update {
                        it.copy(
                            showDialog = true,
                            phase = AppUpdatePhase.Error(
                                release = release,
                                message = err.localizedMessage ?: "다운로드 중 오류가 발생했습니다."
                            )
                        )
                    }
                }
            )
        }
    }

    fun openInstallUnknownSourcesSettings() {
        AppUpdater.openInstallPermissionSettings(getApplication())
    }

    fun retryApkInstall() {
        val file = pendingDownloadedApk ?: return
        val release = when (val p = _updateUiState.value.phase) {
            is AppUpdatePhase.ReadyToInstall -> p.release
            is AppUpdatePhase.Available -> p.release
            else -> null
        } ?: return

        when (AppUpdater.launchApkInstaller(getApplication(), file)) {
            InstallLaunchOutcome.LAUNCHED_INSTALLER -> {
                _updateUiState.update {
                    it.copy(phase = AppUpdatePhase.ReadyToInstall(release, needsPermission = false))
                }
            }
            InstallLaunchOutcome.NEEDS_UNKNOWN_SOURCE_PERMISSION -> {
                _updateUiState.update {
                    it.copy(phase = AppUpdatePhase.ReadyToInstall(release, needsPermission = true))
                }
            }
            InstallLaunchOutcome.FAILED -> {
                _updateUiState.update {
                    it.copy(phase = AppUpdatePhase.Error(release, "설치 화면을 실행하지 못했습니다."))
                }
            }
        }
    }

    fun dismissUpdateDialog() {
        _updateUiState.update { it.copy(showDialog = false) }
    }

    fun upsertJob(job: Job) = stateHolder.upsertJob(job)
    fun deleteJob(jobId: String, deleteRecords: Boolean = false) = stateHolder.deleteJob(jobId, deleteRecords)

    fun upsertRecord(record: WorkRecord) = stateHolder.upsertRecord(record)
    fun deleteRecord(recordId: String) = stateHolder.deleteRecord(recordId)
    fun togglePaymentStatus(recordId: String) = stateHolder.toggleRecordPaymentStatus(recordId)

    fun extendOneHour(baseRecord: WorkRecord) = stateHolder.applyExtendOneHour(baseRecord)
    fun markEarlyLeave(baseRecord: WorkRecord, earlyMinutes: Int = 60) = stateHolder.applyEarlyLeave(baseRecord, earlyMinutes)
    fun markAbsent(baseRecord: WorkRecord) = stateHolder.applyAbsent(baseRecord)
    fun addSubstituteFromJob(
        job: Job,
        date: LocalDate,
        startMinute: Int,
        endMinute: Int,
        breakMinutes: Int,
        breakPayType: BreakPayType
    ) = stateHolder.addSubstituteFromJob(job, date, startMinute, endMinute, breakMinutes, breakPayType)

    fun upsertTemplate(template: ShortTermTemplate) = stateHolder.upsertTemplate(template)
    fun deleteTemplate(templateId: String) = stateHolder.deleteTemplate(templateId)
    fun stampTemplateOnDate(template: ShortTermTemplate, date: LocalDate): String = stateHolder.stampTemplateOnDate(template, date)

    fun startStopwatch(
        title: String,
        emoji: String = "",
        kind: JobKind,
        payType: PayType,
        unitAmount: Long,
        jobId: String? = null,
        colorHex: Long = 0xFF3482FF,
        plannedDurationMinutes: Int? = null,
        unpaidBreakMinutes: Int = 0,
        breakPayType: BreakPayType = BreakPayType.UNPAID,
        fixedBreakStartMinute: Int? = null,
        fixedBreakEndMinute: Int? = null,
        allowance: AllowanceSettings = AllowanceSettings(),
        taxMode: TaxMode = TaxMode.NONE,
        customTaxRatePercent: Double = 0.0,
        dailyWorkerIncludeLocalTax: Boolean = true
    ) = stateHolder.startManualStopwatch(
        title = title,
        emoji = emoji,
        kind = kind,
        payType = payType,
        unitAmount = unitAmount,
        jobId = jobId,
        colorHex = colorHex,
        plannedDurationMinutes = plannedDurationMinutes,
        unpaidBreakMinutes = unpaidBreakMinutes,
        breakPayType = breakPayType,
        fixedBreakStartMinute = fixedBreakStartMinute,
        fixedBreakEndMinute = fixedBreakEndMinute,
        allowance = allowance,
        taxMode = taxMode,
        customTaxRatePercent = customTaxRatePercent,
        dailyWorkerIncludeLocalTax = dailyWorkerIncludeLocalTax
    )

    fun toggleBreak(runtimeKey: String) = stateHolder.toggleBreakForShift(runtimeKey)
    fun clockOut(runtimeKey: String) = stateHolder.clockOutShift(runtimeKey)
    fun restoreScheduledShift(runtimeKey: String) = stateHolder.restoreScheduledShift(runtimeKey)

    fun upsertTangibleItem(item: TangibleItem) = stateHolder.upsertTangibleItem(item)
    fun deleteTangibleItem(itemId: String) = stateHolder.deleteTangibleItem(itemId)
    fun selectTangibleItem(itemId: String) = stateHolder.selectTangibleItem(itemId)

    fun upsertWishlistGoal(goal: WishlistGoal) = stateHolder.upsertWishlistGoal(goal)
    fun deleteWishlistGoal(goalId: String) = stateHolder.deleteWishlistGoal(goalId)
    fun archiveWishlistGoal(goalId: String, achievedAmount: Long) = stateHolder.archiveWishlistGoal(goalId, achievedAmount)
    fun deleteArchivedGoal(archiveId: String) = stateHolder.deleteArchivedGoal(archiveId)

    fun updateTheme(option: ThemeOption) = stateHolder.updateSettings { it.copy(themeOption = option) }
    fun updateAppLanguage(languageTag: String) = stateHolder.updateSettings { it.copy(appLanguage = languageTag) }
    fun updateAmoledBlack(enabled: Boolean) = stateHolder.updateSettings { it.copy(amoledBlackEnabled = enabled) }
    fun updateWideDualLayout(enabled: Boolean) = stateHolder.updateSettings { it.copy(wideDualLayoutEnabled = enabled) }
    fun toggleRecordPinned(recordId: String) = stateHolder.toggleRecordPinned(recordId)
    fun batchSetRecordsPinned(recordIds: Set<String>, pinned: Boolean) =
        stateHolder.batchSetRecordsPinned(recordIds, pinned)
    fun updateRecordTags(recordId: String, tags: List<String>) =
        stateHolder.updateRecordTags(recordId, tags)
    fun refreshAll() = stateHolder.refreshAll()
    fun listLocalSnapshots(): List<LocalSnapshotMeta> = stateHolder.listLocalSnapshots()
    fun createLocalSnapshot(reason: String = "수동 스냅샷") = stateHolder.createLocalSnapshot(reason)
    fun restoreLocalSnapshot(snapshotId: Long): Result<Unit> = stateHolder.restoreLocalSnapshot(snapshotId)
    fun updateOngoingNotification(enabled: Boolean) = stateHolder.updateSettings { it.copy(ongoingNotificationEnabled = enabled) }
    fun updateAutoDnd(enabled: Boolean) = stateHolder.updateSettings { it.copy(autoDndEnabled = enabled) }
    fun updatePreShiftReminder(enabled: Boolean) = stateHolder.updateSettings { it.copy(preShiftReminderEnabled = enabled) }
    fun updatePreShiftReminderMinutes(minutes: Int) = stateHolder.updateSettings { it.copy(preShiftReminderMinutes = minutes.coerceIn(5, 120)) }
    fun updatePostShiftReminder(enabled: Boolean) = stateHolder.updateSettings { it.copy(postShiftReminderEnabled = enabled) }
    fun updatePaydayReminder(enabled: Boolean) = stateHolder.updateSettings { it.copy(paydayReminderEnabled = enabled) }
    fun markRecordsPaymentStatusBatch(recordIds: Set<String>, status: PaymentStatus) =
        stateHolder.markRecordsPaymentStatusBatch(recordIds, status)
    fun deleteRecordsBatch(recordIds: Set<String>) = stateHolder.deleteRecordsBatch(recordIds)
    fun confirmVirtualScheduleAsRecord(jobId: String, dateIso: String, slot: ScheduleSlot) =
        stateHolder.confirmVirtualScheduleAsRecord(jobId, dateIso, slot)
    fun markBatteryPromptShown() = stateHolder.updateSettings { it.copy(hasShownBatteryPrompt = true) }
    fun updateDefaultMinWage(wage: Long) = stateHolder.updateSettings { it.copy(defaultMinWage = wage.coerceAtLeast(1L)) }
    fun updateMonthlyIncomeGoal(goalWon: Long) = stateHolder.updateSettings { it.copy(monthlyIncomeGoalWon = goalWon.coerceAtLeast(0L)) }
    fun updateAnnualIncomeThreshold(thresholdWon: Long) = stateHolder.updateSettings { it.copy(annualIncomeThresholdWon = thresholdWon.coerceAtLeast(0L)) }
    fun updateUserPersona(persona: UserPersona) = stateHolder.updateSettings { it.copy(userPersona = persona) }
    fun reopenOnboarding() = stateHolder.updateSettings { it.copy(onboardingCompleted = false) }
    fun completeOnboarding(
        persona: UserPersona,
        defaultMinWage: Long,
        loadSampleData: Boolean
    ) = stateHolder.completeOnboarding(persona, defaultMinWage, loadSampleData)
    fun updateWidgetConfig(transform: (WidgetConfig) -> WidgetConfig) = stateHolder.updateSettings {
        it.copy(widgetConfig = transform(it.widgetConfig))
    }

    fun exportBackupJson(): String = stateHolder.exportBackupJson()
    fun previewBackupJson(raw: String): Result<AlbaToraDataState> = stateHolder.previewBackupJson(raw)
    fun computeBackupDiff(imported: AlbaToraDataState): BackupDiffSummary = stateHolder.computeBackupDiff(imported)
    fun importBackupJson(raw: String): Result<Unit> = stateHolder.importBackupJson(raw)
    fun mergeBackupJson(raw: String): Result<Unit> = stateHolder.mergeBackupJson(raw)
    fun updateAutoBackupTreeUri(uriString: String?) = stateHolder.updateSettings(triggerAutoBackup = false) {
        it.copy(autoBackupTreeUri = uriString)
    }
    fun runAutoBackupNow(): Result<String> = stateHolder.runAutoBackupNow()
    fun readLatestAutoBackup(): Result<String> = stateHolder.readLatestAutoBackup()
    fun resetAllData() = stateHolder.resetAllData()

    companion object {
        private fun emptySettlementSummary(today: LocalDate): SettlementSummary {
            val ym = YearMonth.from(today)
            return SettlementSummary(
                periodStart = ym.atDay(1),
                periodEnd = ym.atEndOfMonth(),
                totalWorkMinutes = 0,
                shiftCount = 0,
                totalBasePay = 0L,
                totalAllowancePay = 0L,
                totalWeeklyHolidayPay = 0L,
                totalSiteBonus = 0L,
                totalGrossPay = 0L,
                totalAgencyFee = 0L,
                totalTaxAmount = 0L,
                totalExpenses = 0L,
                totalNetPay = 0L,
                unpaidAmount = 0L,
                unpaidCount = 0,
                items = emptyList(),
                weeklyHolidayBreakdown = emptyList(),
                totalExtraDeduction = 0L
            )
        }

        private fun emptyAnalyticsSnapshot(): AnalyticsDashboardSnapshot = AnalyticsDashboardSnapshot(
            months = emptyList(),
            workplaceShares = emptyList(),
            payBreakdown = PayBreakdownSummary(
                basePay = 0L,
                weeklyHolidayPay = 0L,
                allowancePay = 0L,
                siteBonus = 0L,
                taxAndFeeDeductions = 0L,
                expenses = 0L,
                netPay = 0L,
                extraDeductions = 0L
            ),
            goalInsight = GoalAndThresholdInsight(
                monthTargetWon = 0L,
                monthCurrentWon = 0L,
                monthProgressFraction = 0f,
                estimatedRemainingHours = null,
                annualNetWon = 0L,
                annualFreelanceGrossWon = 0L,
                annualThresholdWon = 0L,
                annualThresholdFraction = 0f
            ),
            totalNetWon = 0L,
            totalWorkMinutes = 0,
            averageEffectiveHourlyWon = 0L
        )
    }
}
