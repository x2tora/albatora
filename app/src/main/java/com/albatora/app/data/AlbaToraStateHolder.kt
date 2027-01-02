package com.albatora.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.model.*
import com.albatora.app.service.AutoDndController
import com.albatora.app.service.LiveTrackerForegroundService
import com.albatora.app.service.ShiftReminderScheduler
import com.albatora.app.widget.AlbaToraWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max

class AlbaToraStateHolder private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val repository = AlbaToraRepository(appContext)
    private val loadLock = Any()

    private val _state = MutableStateFlow(AlbaToraDataState.initialEmptyState())
    val state: StateFlow<AlbaToraDataState> = _state.asStateFlow()

    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    private val _loadError = MutableStateFlow<String?>(null)
    val loadError: StateFlow<String?> = _loadError.asStateFlow()

    private val bootPrefs = appContext.getSharedPreferences(BOOT_PREFS_NAME, Context.MODE_PRIVATE)
    private var lastAutoSnapshotMs: Long = 0L

    @OptIn(ExperimentalCoroutinesApi::class)
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val autoBackupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val persistSeq = AtomicLong(0L)
    private var autoBackupDebounceJob: kotlinx.coroutines.Job? = null

    private val liveShiftController = LiveShiftController(
        repository = repository,
        getState = { _state.value },
        ensureLoadedSync = ::loadStateSync,
        mutateAndEnqueue = { transform, dbAction -> mutateAndEnqueue(transform, dbAction) }
    )

    private val backupCoordinator = AlbaBackupCoordinator(
        appContext = appContext,
        repository = repository,
        getState = { _state.value },
        replaceState = { next -> _state.value = next },
        persistWithPreSnapshot = ::persistWithPreSnapshot,
        updateWithPreSnapshot = ::updateWithPreSnapshot,
        updateLastAutoBackupMillis = { millis ->
            updateSettings(triggerAutoBackup = false) { it.copy(lastAutoBackupMillis = millis) }
        }
    )

    init {
        persistScope.launch {
            val loaded = loadStateSync()
            val backupEnabled = !loaded.settings.autoBackupTreeUri.isNullOrBlank()
            val wasScheduled = bootPrefs.getBoolean(KEY_AUTO_BACKUP_SCHEDULED, false)
            // Avoid waking WorkManager + Room on cold start when auto-backup was never enabled.
            if (backupEnabled || wasScheduled) {
                AutoBackupWorker.syncSchedule(appContext, backupEnabled)
                bootPrefs.edit().putBoolean(KEY_AUTO_BACKUP_SCHEDULED, backupEnabled).apply()
            }
        }
    }

    /**
     * Synchronous load fallback for BroadcastReceiver / AppWidgetProvider / ForegroundService
     * entry points. Runs repository.load() at most once and prunes scheduledRuntimes > 7 days old.
     */
    fun loadStateSync(): AlbaToraDataState {
        if (_isLoaded.value) return _state.value
        return synchronized(loadLock) {
            if (_isLoaded.value) return@synchronized _state.value
            try {
                val rawLoaded = repository.load()
                val expiredKeys = LiveShiftController.findExpiredScheduledRuntimeKeys(
                    runtimes = rawLoaded.scheduledRuntimes,
                    nowEpochMillis = System.currentTimeMillis()
                )
                val pruned = if (expiredKeys.isNotEmpty()) {
                    val expiredSet = expiredKeys.toSet()
                    rawLoaded.copy(
                        scheduledRuntimes = rawLoaded.scheduledRuntimes.filterNot { it.key in expiredSet }
                    )
                } else {
                    rawLoaded
                }
                _state.value = pruned
                _loadError.value = null
                _isLoaded.value = true
                if (expiredKeys.isNotEmpty()) {
                    persistScope.launch {
                        repository.deleteScheduledRuntimeRows(expiredKeys)
                    }
                }
                pruned
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to load state from SQLite; refusing to overwrite with empty state", t)
                _loadError.value = t.message ?: "데이터베이스를 불러오지 못했습니다."
                _state.value
            }
        }
    }

    private fun enqueueDbWrite(
        nextStateForSync: AlbaToraDataState,
        syncService: Boolean = true,
        syncReminders: Boolean = true,
        syncWidgets: Boolean = true,
        dbAction: () -> Unit
    ) {
        val seq = persistSeq.incrementAndGet()
        persistScope.launch {
            dbAction()
            if (seq == persistSeq.get()) {
                if (syncService) syncForegroundService(nextStateForSync)
                if (syncReminders) ShiftReminderScheduler.sync(appContext, nextStateForSync)
                if (syncWidgets) AlbaToraWidgetUpdater.updateAll(appContext)
            }
        }
    }

    private fun remindersSettingsChanged(a: AppSettings, b: AppSettings): Boolean =
        a.preShiftReminderEnabled != b.preShiftReminderEnabled ||
            a.preShiftReminderMinutes != b.preShiftReminderMinutes ||
            a.postShiftReminderEnabled != b.postShiftReminderEnabled ||
            a.paydayReminderEnabled != b.paydayReminderEnabled

    private fun serviceSettingsChanged(a: AppSettings, b: AppSettings): Boolean =
        a.ongoingNotificationEnabled != b.ongoingNotificationEnabled ||
            a.autoDndEnabled != b.autoDndEnabled

    private fun widgetSliceChanged(before: AlbaToraDataState, next: AlbaToraDataState): Boolean =
        before.jobs != next.jobs ||
            before.records != next.records ||
            before.activeStopwatches != next.activeStopwatches ||
            before.scheduledRuntimes != next.scheduledRuntimes ||
            before.tangibleItems != next.tangibleItems ||
            before.settings.widgetConfig != next.settings.widgetConfig ||
            before.settings.selectedTangibleItemId != next.settings.selectedTangibleItemId

    private fun mutateAndEnqueue(
        transform: (AlbaToraDataState) -> AlbaToraDataState,
        dbAction: (before: AlbaToraDataState, next: AlbaToraDataState) -> Unit,
        triggerAutoBackup: Boolean = true
    ) {
        var beforeState: AlbaToraDataState? = null
        var nextState: AlbaToraDataState? = null
        _state.update { current ->
            beforeState = current
            transform(current).also { next ->
                nextState = next
            }
        }
        val before = beforeState ?: return
        val next = nextState ?: return
        if (before != next) {
            if (before.settings.autoBackupTreeUri != next.settings.autoBackupTreeUri) {
                val enabled = !next.settings.autoBackupTreeUri.isNullOrBlank()
                autoBackupScope.launch {
                    AutoBackupWorker.syncSchedule(appContext, enabled)
                    bootPrefs.edit().putBoolean(KEY_AUTO_BACKUP_SCHEDULED, enabled).apply()
                }
            }
            val liveSliceChanged = before.jobs != next.jobs ||
                before.records != next.records ||
                before.activeStopwatches != next.activeStopwatches ||
                before.scheduledRuntimes != next.scheduledRuntimes
            enqueueDbWrite(
                nextStateForSync = next,
                syncService = liveSliceChanged || serviceSettingsChanged(before.settings, next.settings),
                syncReminders = before.jobs != next.jobs ||
                    before.records != next.records ||
                    remindersSettingsChanged(before.settings, next.settings),
                syncWidgets = widgetSliceChanged(before, next)
            ) { dbAction(before, next) }
            if (triggerAutoBackup) {
                scheduleDebouncedAutoBackup(next)
            }
        }
    }

    private fun scheduleDebouncedAutoBackup(nextState: AlbaToraDataState) {
        if (nextState.settings.autoBackupTreeUri.isNullOrBlank()) {
            autoBackupDebounceJob?.cancel()
            autoBackupDebounceJob = null
            return
        }
        autoBackupDebounceJob?.cancel()
        autoBackupDebounceJob = autoBackupScope.launch {
            delay(AUTO_BACKUP_DEBOUNCE_MS)
            backupCoordinator.runAutoBackupNow()
        }
    }

    private fun persistWithPreSnapshot(
        before: AlbaToraDataState,
        next: AlbaToraDataState,
        preSnapshotReason: String
    ) {
        lastAutoSnapshotMs = System.currentTimeMillis()
        enqueueDbWrite(next) {
            repository.createLocalSnapshot(before, preSnapshotReason)
            repository.save(next)
        }
        scheduleDebouncedAutoBackup(next)
    }

    private fun updateWithPreSnapshot(
        preSnapshotReason: String,
        transform: (AlbaToraDataState) -> AlbaToraDataState
    ) {
        var beforeState: AlbaToraDataState? = null
        var nextState: AlbaToraDataState? = null
        _state.update { current ->
            beforeState = current
            transform(current).also { next ->
                nextState = next
            }
        }
        val before = beforeState ?: return
        val next = nextState ?: return
        if (before != next) {
            persistWithPreSnapshot(before, next, preSnapshotReason)
        }
    }

    private fun maybeSnapshotReason(defaultReason: String): String? {
        val now = System.currentTimeMillis()
        return if (now - lastAutoSnapshotMs >= 60_000L) {
            lastAutoSnapshotMs = now
            defaultReason
        } else null
    }

    fun syncForegroundService(currentState: AlbaToraDataState = _state.value) {
        if (!_isLoaded.value) return
        val live = PayrollCalculator.evaluateLiveDashboard(currentState, System.currentTimeMillis())
        AutoDndController.sync(appContext, currentState.settings, live)
        if (!currentState.settings.ongoingNotificationEnabled) {
            LiveTrackerForegroundService.stop(appContext)
            return
        }
        if (live.activeShifts.isNotEmpty()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = appContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    LiveTrackerForegroundService.stop(appContext)
                    return
                }
            }
            LiveTrackerForegroundService.startOrUpdate(appContext)
        } else {
            LiveTrackerForegroundService.stop(appContext)
        }
    }

    // Jobs
    fun upsertJob(job: Job) {
        mutateAndEnqueue(
            transform = { st ->
                val exists = st.jobs.any { it.id == job.id }
                val nextJobs = if (exists) {
                    st.jobs.map { if (it.id == job.id) job else it }
                } else {
                    st.jobs + job
                }
                st.copy(jobs = nextJobs)
            },
            dbAction = { _, next ->
                val idx = next.jobs.indexOfFirst { it.id == job.id }.coerceAtLeast(0)
                repository.upsertJob(job, idx)
            }
        )
    }

    fun deleteJob(jobId: String, deleteRecords: Boolean = false) {
        var swIds = emptyList<String>()
        var rtKeys = emptyList<String>()
        mutateAndEnqueue(
            transform = { st ->
                swIds = st.activeStopwatches.filter { it.jobId == jobId }.map { it.id }
                rtKeys = st.scheduledRuntimes.filter { it.jobId == jobId }.map { it.key }
                st.copy(
                    jobs = st.jobs.filterNot { it.id == jobId },
                    records = if (deleteRecords) st.records.filterNot { it.jobId == jobId } else st.records,
                    activeStopwatches = st.activeStopwatches.filterNot { it.jobId == jobId },
                    scheduledRuntimes = st.scheduledRuntimes.filterNot { it.jobId == jobId }
                )
            },
            dbAction = { before, _ ->
                lastAutoSnapshotMs = System.currentTimeMillis()
                repository.deleteJobRow(
                    jobId = jobId,
                    deleteRecords = deleteRecords,
                    stopwatchIdsToDelete = swIds,
                    runtimeKeysToDelete = rtKeys,
                    preSnapshotState = before,
                    preSnapshotReason = "근무지 삭제 직전 자동 백업"
                )
            }
        )
    }

    // Work records
    fun upsertRecord(record: WorkRecord) {
        mutateAndEnqueue(
            transform = { st ->
                val exists = st.records.any { it.id == record.id }
                val next = if (exists) {
                    st.records.map { if (it.id == record.id) record else it }
                } else {
                    st.records + record
                }
                st.copy(records = next)
            },
            dbAction = { _, _ -> repository.upsertRecord(record) }
        )
    }

    fun deleteRecord(recordId: String) {
        val reason = maybeSnapshotReason("근무 기록 삭제")
        mutateAndEnqueue(
            transform = { st -> st.copy(records = st.records.filterNot { it.id == recordId }) },
            dbAction = { _, next ->
                repository.deleteRecordRow(
                    recordId = recordId,
                    snapshotState = if (reason != null) next else null,
                    snapshotReason = reason
                )
            }
        )
    }

    fun toggleRecordPinned(recordId: String) {
        mutateAndEnqueue(
            transform = { st ->
                st.copy(
                    records = st.records.map { rec ->
                        if (rec.id == recordId) rec.copy(isPinned = !rec.isPinned) else rec
                    }
                )
            },
            dbAction = { _, next ->
                next.records.find { it.id == recordId }?.let(repository::upsertRecord)
            }
        )
    }

    fun batchSetRecordsPinned(recordIds: Set<String>, pinned: Boolean) {
        if (recordIds.isEmpty()) return
        mutateAndEnqueue(
            transform = { st ->
                st.copy(
                    records = st.records.map { rec ->
                        if (rec.id in recordIds) rec.copy(isPinned = pinned) else rec
                    }
                )
            },
            dbAction = { _, next ->
                repository.upsertRecords(next.records.filter { it.id in recordIds })
            }
        )
    }

    fun updateRecordTags(recordId: String, tags: List<String>) {
        val normalized = tags.map { it.trim().removePrefix("#") }.filter { it.isNotEmpty() }.distinct()
        mutateAndEnqueue(
            transform = { st ->
                st.copy(
                    records = st.records.map { rec ->
                        if (rec.id == recordId) rec.copy(tags = normalized) else rec
                    }
                )
            },
            dbAction = { _, next ->
                next.records.find { it.id == recordId }?.let(repository::upsertRecord)
            }
        )
    }

    fun refreshAll() {
        val current = _state.value
        persistScope.launch {
            syncForegroundService(current)
            ShiftReminderScheduler.sync(appContext, current)
            AlbaToraWidgetUpdater.updateAll(appContext)
        }
    }

    fun markRecordsPaymentStatusBatch(recordIds: Set<String>, status: PaymentStatus) {
        if (recordIds.isEmpty()) return
        val paidDate = if (status == PaymentStatus.PAID) PayrollCalculator.formatDate(LocalDate.now()) else null
        mutateAndEnqueue(
            transform = { st ->
                st.copy(
                    records = st.records.map { rec ->
                        if (rec.id in recordIds) {
                            rec.copy(paymentStatus = status, paidAtDate = paidDate)
                        } else {
                            rec
                        }
                    }
                )
            },
            dbAction = { _, next ->
                repository.upsertRecords(next.records.filter { it.id in recordIds })
            }
        )
    }

    fun deleteRecordsBatch(recordIds: Set<String>) {
        if (recordIds.isEmpty()) return
        mutateAndEnqueue(
            transform = { st -> st.copy(records = st.records.filterNot { it.id in recordIds }) },
            dbAction = { before, _ ->
                lastAutoSnapshotMs = System.currentTimeMillis()
                repository.deleteRecordRows(
                    recordIds = recordIds,
                    preSnapshotState = before,
                    preSnapshotReason = "일괄 삭제 직전 자동 백업"
                )
            }
        )
    }

    fun confirmVirtualScheduleAsRecord(jobId: String, dateIso: String, slot: ScheduleSlot) {
        var created: WorkRecord? = null
        mutateAndEnqueue(
            transform = { st ->
                val job = st.jobs.find { it.id == jobId } ?: return@mutateAndEnqueue st
                val daySlotsCount = job.schedules.count {
                    it.dayOfWeek == PayrollCalculator.parseDate(dateIso).dayOfWeek.value
                }
                val explicitForDay = st.records.filter { it.jobId == jobId && it.date == dateIso }
                if (PayrollCalculator.isSlotOverriddenByExplicit(slot.startMinute, daySlotsCount, explicitForDay)) {
                    return@mutateAndEnqueue st
                }
                val shiftDate = PayrollCalculator.parseDate(dateIso)
                val wage = PayrollCalculator.effectiveJobWage(job, shiftDate)
                val rawDur = PayrollCalculator.rawDurationMinutes(slot.startMinute, slot.endMinute)
                val breakMins = if (slot.autoRecommendBreak) {
                    PayrollCalculator.recommendedBreakMinutes(rawDur)
                } else {
                    slot.breakMinutes
                }
                val nonTaxable = (job.employerNonTaxableMealPerShift + job.employerNonTaxableTransportPerShift).coerceAtLeast(0L)
                val newRec = WorkRecord(
                    id = "rec_confirmed_${UUID.randomUUID()}",
                    jobId = job.id,
                    title = job.name,
                    emoji = job.emoji,
                    kind = job.kind,
                    colorHex = job.colorHex,
                    date = dateIso,
                    startMinute = slot.startMinute,
                    endMinute = slot.endMinute,
                    status = ShiftStatus.NORMAL,
                    payType = job.payType,
                    unitAmount = wage,
                    breakMinutes = breakMins,
                    breakPayType = slot.breakPayType,
                    fixedBreakStartMinute = slot.fixedBreakStartMinute,
                    fixedBreakEndMinute = slot.fixedBreakEndMinute,
                    employerNonTaxableAllowance = nonTaxable,
                    taxMode = job.taxMode,
                    customTaxRatePercent = job.customTaxRatePercent,
                    dailyWorkerIncludeLocalTax = job.dailyWorkerIncludeLocalTax,
                    insuranceComponents = job.insuranceComponents,
                    allowance = job.allowance,
                    paymentStatus = PaymentStatus.UNPAID,
                    isScheduledOverride = true,
                    slotStartMinute = slot.startMinute
                )
                created = newRec
                st.copy(records = st.records + newRec)
            },
            dbAction = { _, _ -> created?.let(repository::upsertRecord) }
        )
    }

    fun markJobPaydayRecordsPaid(jobId: String, paydayDateIso: String) {
        val todayIso = PayrollCalculator.formatDate(LocalDate.now())
        val refDate = PayrollCalculator.parseDate(paydayDateIso)
        var changedIds = emptySet<String>()
        mutateAndEnqueue(
            transform = { st ->
                val job = st.jobs.find { it.id == jobId } ?: return@mutateAndEnqueue st
                val ids = mutableSetOf<String>()
                val updated = st.records.map { rec ->
                    if (rec.jobId == jobId &&
                        rec.paymentStatus == PaymentStatus.UNPAID &&
                        rec.status != ShiftStatus.ABSENT
                    ) {
                        val shiftDate = PayrollCalculator.parseDate(rec.date)
                        val expectedPayday = PayrollCalculator.expectedPaydayForRecord(job, shiftDate)
                        if (!expectedPayday.isAfter(refDate)) {
                            ids += rec.id
                            rec.copy(paymentStatus = PaymentStatus.PAID, paidAtDate = todayIso)
                        } else {
                            rec
                        }
                    } else {
                        rec
                    }
                }
                changedIds = ids
                st.copy(records = updated)
            },
            dbAction = { _, next ->
                if (changedIds.isNotEmpty()) {
                    repository.upsertRecords(next.records.filter { it.id in changedIds })
                }
            }
        )
    }

    fun toggleRecordPaymentStatus(recordId: String) {
        val todayIso = PayrollCalculator.formatDate(LocalDate.now())
        mutateAndEnqueue(
            transform = { st ->
                val next = st.records.map { r ->
                    if (r.id == recordId) {
                        val nextStatus = if (r.paymentStatus == PaymentStatus.UNPAID) PaymentStatus.PAID else PaymentStatus.UNPAID
                        r.copy(
                            paymentStatus = nextStatus,
                            paidAtDate = if (nextStatus == PaymentStatus.PAID) todayIso else null
                        )
                    } else r
                }
                st.copy(records = next)
            },
            dbAction = { _, next ->
                next.records.find { it.id == recordId }?.let(repository::upsertRecord)
            }
        )
    }

    // Calendar & Detail quick actions (partial overtime / late tracking without wrapping endMinute or tainting whole shift)
    fun applyExtendOneHour(baseRecord: WorkRecord) {
        applyQuickShiftAdjustment(baseRecord = baseRecord, addOvertimeMinutes = 60, addLateMinutes = 0)
    }

    fun applyQuickShiftAdjustment(
        baseRecord: WorkRecord,
        addOvertimeMinutes: Int = 0,
        addLateMinutes: Int = 0
    ) {
        val nextId = resolveActionRecordId(baseRecord.id)
        val nextOvertime = (baseRecord.overtimeMinutes + addOvertimeMinutes).coerceAtLeast(0)
        val maxLate = (PayrollCalculator.rawDurationMinutes(baseRecord.startMinute, baseRecord.endMinute) - 15).coerceAtLeast(0)
        val nextLate = (baseRecord.lateMinutes + addLateMinutes).coerceIn(0, maxLate)
        val preservedStatus = if (baseRecord.status == ShiftStatus.OVERTIME && nextOvertime > 0) {
            ShiftStatus.NORMAL
        } else {
            baseRecord.status
        }
        upsertRecord(
            baseRecord.copy(
                id = nextId,
                overtimeMinutes = nextOvertime,
                lateMinutes = nextLate,
                status = preservedStatus,
                slotStartMinute = baseRecord.slotStartMinute ?: if (baseRecord.jobId != null) baseRecord.startMinute else null,
                isScheduledOverride = true
            )
        )
    }

    fun applyEarlyLeave(baseRecord: WorkRecord, earlyMinutes: Int = 60) {
        val dur = PayrollCalculator.rawDurationMinutes(baseRecord.startMinute, baseRecord.endMinute)
        val reducedDur = max(30, dur - earlyMinutes)
        val newEndMinute = ((baseRecord.startMinute + reducedDur) % 1440 + 1440) % 1440
        val clampedBreak = if (baseRecord.breakMinutes >= reducedDur) {
            (reducedDur - 15).coerceAtLeast(0)
        } else {
            baseRecord.breakMinutes
        }
        val nextId = resolveActionRecordId(baseRecord.id)
        upsertRecord(
            baseRecord.copy(
                id = nextId,
                endMinute = newEndMinute,
                breakMinutes = clampedBreak,
                status = ShiftStatus.EARLY_LEAVE,
                slotStartMinute = baseRecord.slotStartMinute ?: if (baseRecord.jobId != null) baseRecord.startMinute else null,
                isScheduledOverride = true
            )
        )
    }

    fun applyAbsent(baseRecord: WorkRecord) {
        val nextId = resolveActionRecordId(baseRecord.id)
        upsertRecord(
            baseRecord.copy(
                id = nextId,
                status = ShiftStatus.ABSENT,
                slotStartMinute = baseRecord.slotStartMinute ?: if (baseRecord.jobId != null) baseRecord.startMinute else null,
                isScheduledOverride = true
            )
        )
    }

    private fun resolveActionRecordId(existingId: String): String =
        if (
            existingId.startsWith("cal_") ||
            existingId.startsWith("virtual_") ||
            existingId.startsWith("virt_")
        ) {
            UUID.randomUUID().toString()
        } else {
            existingId
        }

    fun addSubstituteFromJob(
        job: Job,
        date: LocalDate,
        startMinute: Int,
        endMinute: Int,
        breakMinutes: Int,
        breakPayType: BreakPayType
    ) {
        val wage = PayrollCalculator.effectiveJobWage(job, date)
        val rec = WorkRecord(
            id = UUID.randomUUID().toString(),
            jobId = job.id,
            title = "${job.name} (대타)",
            emoji = job.emoji,
            kind = job.kind,
            colorHex = job.colorHex,
            date = PayrollCalculator.formatDate(date),
            startMinute = startMinute,
            endMinute = endMinute,
            status = ShiftStatus.SUBSTITUTE,
            payType = job.payType,
            unitAmount = wage,
            breakMinutes = breakMinutes,
            breakPayType = breakPayType,
            taxMode = job.taxMode,
            customTaxRatePercent = job.customTaxRatePercent,
            dailyWorkerIncludeLocalTax = job.dailyWorkerIncludeLocalTax,
            allowance = job.allowance,
            paymentStatus = if (job.kind == JobKind.SHORT_TERM) PaymentStatus.UNPAID else PaymentStatus.PAID
        )
        upsertRecord(rec)
    }

    // Short-term templates
    fun upsertTemplate(template: ShortTermTemplate) {
        mutateAndEnqueue(
            transform = { st ->
                val exists = st.templates.any { it.id == template.id }
                val next = if (exists) {
                    st.templates.map { if (it.id == template.id) template else it }
                } else {
                    st.templates + template
                }
                st.copy(templates = next)
            },
            dbAction = { _, next ->
                val idx = next.templates.indexOfFirst { it.id == template.id }.coerceAtLeast(0)
                repository.upsertTemplate(template, idx)
            }
        )
    }

    fun deleteTemplate(templateId: String) {
        mutateAndEnqueue(
            transform = { st -> st.copy(templates = st.templates.filterNot { it.id == templateId }) },
            dbAction = { _, _ -> repository.deleteTemplateRow(templateId) }
        )
    }

    fun stampTemplateOnDate(template: ShortTermTemplate, date: LocalDate): String {
        val newId = UUID.randomUUID().toString()
        upsertRecord(stampTemplateRecord(template, date, newId))
        return newId
    }

    fun stampTemplateOnDates(template: ShortTermTemplate, dates: Collection<LocalDate>): List<String> {
        if (dates.isEmpty()) return emptyList()
        val created = dates.sorted().map { d -> stampTemplateRecord(template, d, UUID.randomUUID().toString()) }
        mutateAndEnqueue(
            transform = { st -> st.copy(records = st.records + created) },
            dbAction = { _, _ -> repository.upsertRecords(created) }
        )
        return created.map { it.id }
    }

    // Actual settlement discrepancy records
    fun upsertActualSettlement(record: ActualSettlementRecord) {
        mutateAndEnqueue(
            transform = { st ->
                val exists = st.actualSettlements.any { it.id == record.id }
                val next = if (exists) {
                    st.actualSettlements.map { if (it.id == record.id) record else it }
                } else {
                    listOf(record) + st.actualSettlements
                }
                st.copy(actualSettlements = next)
            },
            dbAction = { _, _ -> repository.upsertActualSettlement(record) }
        )
    }

    fun deleteActualSettlement(id: String) {
        mutateAndEnqueue(
            transform = { st -> st.copy(actualSettlements = st.actualSettlements.filterNot { it.id == id }) },
            dbAction = { _, _ -> repository.deleteActualSettlementRow(id) }
        )
    }

    // Live tracker delegates
    fun startManualStopwatch(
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
        dailyWorkerIncludeLocalTax: Boolean = true,
        insuranceComponents: FourMajorInsuranceSelection = FourMajorInsuranceSelection(),
        employerNonTaxableAllowance: Long = 0L,
        slotStartMinute: Int? = null
    ) = liveShiftController.startManualStopwatch(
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
        dailyWorkerIncludeLocalTax = dailyWorkerIncludeLocalTax,
        insuranceComponents = insuranceComponents,
        employerNonTaxableAllowance = employerNonTaxableAllowance,
        slotStartMinute = slotStartMinute
    )

    fun toggleBreakForShift(runtimeKey: String) = liveShiftController.toggleBreakForShift(runtimeKey)

    fun restoreScheduledShift(runtimeKey: String) = liveShiftController.restoreScheduledShift(runtimeKey)

    fun clockOutShift(runtimeKey: String) = liveShiftController.clockOutShift(runtimeKey)

    fun handleNotificationAction(action: String) = liveShiftController.handleNotificationAction(action)

    // Tangible items
    fun upsertTangibleItem(item: TangibleItem) {
        mutateAndEnqueue(
            transform = { st ->
                val exists = st.tangibleItems.any { it.id == item.id }
                val next = if (exists) {
                    st.tangibleItems.map { if (it.id == item.id) item else it }
                } else {
                    st.tangibleItems + item
                }
                val selectedId = if (next.any { it.id == st.settings.selectedTangibleItemId }) {
                    st.settings.selectedTangibleItemId
                } else {
                    item.id
                }
                st.copy(
                    tangibleItems = next,
                    settings = st.settings.copy(selectedTangibleItemId = selectedId)
                )
            },
            dbAction = { before, next ->
                val idx = next.tangibleItems.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                val settingsChanged = if (before.settings != next.settings) next.settings else null
                repository.upsertTangibleItem(item, idx, settingsChanged)
            }
        )
    }

    fun deleteTangibleItem(itemId: String) {
        mutateAndEnqueue(
            transform = { st ->
                val filtered = st.tangibleItems.filterNot { it.id == itemId }
                val selectedId = if (st.settings.selectedTangibleItemId == itemId) {
                    filtered.firstOrNull()?.id.orEmpty()
                } else {
                    st.settings.selectedTangibleItemId
                }
                st.copy(
                    tangibleItems = filtered,
                    settings = st.settings.copy(selectedTangibleItemId = selectedId)
                )
            },
            dbAction = { before, next ->
                val settingsChanged = if (before.settings != next.settings) next.settings else null
                repository.deleteTangibleItemRow(itemId, settingsChanged)
            }
        )
    }

    fun selectTangibleItem(itemId: String) {
        updateSettings { it.copy(selectedTangibleItemId = itemId) }
    }

    // Wishlist goals
    fun upsertWishlistGoal(goal: WishlistGoal) {
        mutateAndEnqueue(
            transform = { st ->
                val exists = st.wishlistGoals.any { it.id == goal.id }
                val next = if (exists) {
                    st.wishlistGoals.map { if (it.id == goal.id) goal else it }
                } else {
                    st.wishlistGoals + goal
                }
                st.copy(wishlistGoals = next)
            },
            dbAction = { _, next ->
                val idx = next.wishlistGoals.indexOfFirst { it.id == goal.id }.coerceAtLeast(0)
                repository.upsertWishlistGoal(goal, idx)
            }
        )
    }

    fun deleteWishlistGoal(goalId: String) {
        mutateAndEnqueue(
            transform = { st -> st.copy(wishlistGoals = st.wishlistGoals.filterNot { it.id == goalId }) },
            dbAction = { _, _ -> repository.deleteWishlistGoalRow(goalId) }
        )
    }

    fun archiveWishlistGoal(goalId: String, achievedAmount: Long) {
        mutateAndEnqueue(
            transform = { st ->
                val goal = st.wishlistGoals.find { it.id == goalId } ?: return@mutateAndEnqueue st
                val totalMinutes = st.records.sumOf {
                    PayrollCalculator.calculateShiftFinancials(it).paidWorkMinutes
                }
                val totalNet = st.records.sumOf {
                    PayrollCalculator.calculateShiftFinancials(it).netPay
                }
                val effectiveHourly = if (totalMinutes > 0 && totalNet > 0L) {
                    (totalNet.toDouble() / (totalMinutes / 60.0)).coerceAtLeast(1.0)
                } else {
                    st.settings.defaultMinWage.toDouble().coerceAtLeast(1.0)
                }
                val estimatedHours = (goal.targetAmount.toDouble() / effectiveHourly).coerceAtLeast(0.1)
                val archived = ArchivedGoalAchievement(
                    id = UUID.randomUUID().toString(),
                    title = goal.title,
                    emoji = goal.emoji,
                    targetAmount = goal.targetAmount,
                    achievedAmount = achievedAmount.coerceAtLeast(goal.targetAmount),
                    estimatedWorkHours = estimatedHours,
                    achievedAtMillis = System.currentTimeMillis()
                )
                st.copy(
                    wishlistGoals = st.wishlistGoals.filterNot { it.id == goalId },
                    archivedGoals = listOf(archived) + st.archivedGoals
                )
            },
            dbAction = { _, next ->
                repository.archiveWishlistGoalRows(goalId, next.archivedGoals)
            }
        )
    }

    fun deleteArchivedGoal(archiveId: String) {
        mutateAndEnqueue(
            transform = { st -> st.copy(archivedGoals = st.archivedGoals.filterNot { it.id == archiveId }) },
            dbAction = { _, _ -> repository.deleteArchivedGoalRow(archiveId) }
        )
    }

    // Settings
    fun updateSettings(
        triggerAutoBackup: Boolean = true,
        transform: (AppSettings) -> AppSettings
    ) {
        mutateAndEnqueue(
            transform = { st -> st.copy(settings = transform(st.settings)) },
            dbAction = { _, next -> repository.saveSettingsRow(next.settings) },
            triggerAutoBackup = triggerAutoBackup
        )
    }

    fun completeOnboarding(
        persona: UserPersona,
        defaultMinWage: Long,
        loadSampleData: Boolean
    ) {
        val safeWage = defaultMinWage.coerceAtLeast(1L)
        var seededSamples = false
        mutateAndEnqueue(
            transform = { st ->
                val baseSettings = st.settings.copy(
                    onboardingCompleted = true,
                    userPersona = persona,
                    defaultMinWage = safeWage
                )
                if (!loadSampleData || st.jobs.isNotEmpty() || st.records.isNotEmpty() || st.templates.isNotEmpty()) {
                    seededSamples = false
                    st.copy(settings = baseSettings)
                } else {
                    seededSamples = true
                    buildStarterState(st.copy(settings = baseSettings), persona, safeWage)
                }
            },
            dbAction = { _, next ->
                if (seededSamples) {
                    repository.save(next)
                } else {
                    repository.saveSettingsRow(next.settings)
                }
            }
        )
    }

    private fun buildStarterState(
        base: AlbaToraDataState,
        persona: UserPersona,
        wage: Long
    ): AlbaToraDataState {
        val today = LocalDate.now()
        val todayIso = PayrollCalculator.formatDate(today)
        val yesterdayIso = PayrollCalculator.formatDate(today.minusDays(1))
        val regularJob = Job(
            id = "sample_job_cafe",
            name = "동네 카페 (예시)",
            emoji = "coffee",
            kind = JobKind.REGULAR,
            colorHex = 0xFF3482FF,
            payType = PayType.HOURLY,
            baseAmount = wage,
            scheduleStartDate = PayrollCalculator.formatDate(today.minusDays(14)),
            schedules = listOf(
                ScheduleSlot(dayOfWeek = 1, startMinute = 9 * 60, endMinute = 15 * 60, breakMinutes = 30),
                ScheduleSlot(dayOfWeek = 3, startMinute = 9 * 60, endMinute = 15 * 60, breakMinutes = 30),
                ScheduleSlot(dayOfWeek = 5, startMinute = 9 * 60, endMinute = 15 * 60, breakMinutes = 30)
            ),
            taxMode = TaxMode.FREELANCE_3_3,
            paydayDay = 10
        )
        val shortTermTemplate = ShortTermTemplate(
            id = "sample_tpl_event",
            name = "주말 행사 스태프 (예시)",
            emoji = "store",
            colorHex = 0xFF10B981,
            startMinute = 10 * 60,
            endMinute = 19 * 60,
            payType = PayType.DAILY,
            unitAmount = 130000L,
            breakMinutes = 60,
            transportExpense = 5000L,
            taxMode = TaxMode.DAILY_WORKER
        )
        val sampleRecord = WorkRecord(
            id = "sample_rec_1",
            jobId = if (persona == UserPersona.SHORT_TERM_FREELANCE) null else regularJob.id,
            title = if (persona == UserPersona.SHORT_TERM_FREELANCE) "물류/행사 단기 (예시)" else regularJob.name,
            emoji = if (persona == UserPersona.SHORT_TERM_FREELANCE) "store" else "coffee",
            kind = if (persona == UserPersona.SHORT_TERM_FREELANCE) JobKind.SHORT_TERM else JobKind.REGULAR,
            colorHex = if (persona == UserPersona.SHORT_TERM_FREELANCE) 0xFF10B981 else 0xFF3482FF,
            date = yesterdayIso,
            startMinute = 9 * 60,
            endMinute = if (persona == UserPersona.SHORT_TERM_FREELANCE) 18 * 60 else 15 * 60,
            payType = if (persona == UserPersona.SHORT_TERM_FREELANCE) PayType.DAILY else PayType.HOURLY,
            unitAmount = if (persona == UserPersona.SHORT_TERM_FREELANCE) 130000L else wage,
            breakMinutes = if (persona == UserPersona.SHORT_TERM_FREELANCE) 60 else 30,
            transportExpense = if (persona == UserPersona.SHORT_TERM_FREELANCE) 4000L else 0L,
            taxMode = if (persona == UserPersona.SHORT_TERM_FREELANCE) TaxMode.DAILY_WORKER else TaxMode.FREELANCE_3_3,
            paymentStatus = PaymentStatus.UNPAID,
            memo = "예시 데이터 (수정 또는 삭제 가능)"
        )
        val sampleGoal = WishlistGoal(
            id = "sample_goal_1",
            title = "에어팟 / 작은 목표 (예시)",
            emoji = "favorites",
            targetAmount = 250000L
        )
        return when (persona) {
            UserPersona.REGULAR_FOCUSED -> base.copy(
                jobs = listOf(regularJob),
                records = listOf(sampleRecord),
                wishlistGoals = listOf(sampleGoal)
            )
            UserPersona.SHORT_TERM_FREELANCE -> base.copy(
                templates = listOf(shortTermTemplate),
                records = listOf(sampleRecord),
                wishlistGoals = listOf(sampleGoal)
            )
            UserPersona.MULTI_JOB -> base.copy(
                jobs = listOf(regularJob),
                templates = listOf(shortTermTemplate),
                records = listOf(
                    sampleRecord,
                    sampleRecord.copy(
                        id = "sample_rec_2",
                        jobId = null,
                        title = "주말 행사 스태프 (예시)",
                        emoji = "store",
                        kind = JobKind.SHORT_TERM,
                        colorHex = 0xFF10B981,
                        date = todayIso,
                        payType = PayType.DAILY,
                        unitAmount = 130000L,
                        taxMode = TaxMode.DAILY_WORKER
                    )
                ),
                wishlistGoals = listOf(sampleGoal)
            )
        }
    }

    // Backup & snapshot delegates
    fun exportBackupJson(): String = backupCoordinator.exportBackupJson()

    fun previewBackupJson(rawJson: String): Result<AlbaToraDataState> =
        backupCoordinator.previewBackupJson(rawJson)

    fun computeBackupDiff(imported: AlbaToraDataState): BackupDiffSummary =
        backupCoordinator.computeBackupDiff(imported)

    fun readLatestAutoBackup(): Result<String> = backupCoordinator.readLatestAutoBackup()

    fun importBackupJson(rawJson: String): Result<Unit> =
        backupCoordinator.importBackupJson(rawJson)

    fun mergeBackupJson(rawJson: String): Result<Unit> =
        backupCoordinator.mergeBackupJson(rawJson)

    fun listLocalSnapshots(): List<LocalSnapshotMeta> = backupCoordinator.listLocalSnapshots()

    fun createLocalSnapshot(reason: String = "수동 스냅샷") =
        backupCoordinator.createLocalSnapshot(reason)

    fun restoreLocalSnapshot(snapshotId: Long): Result<Unit> =
        backupCoordinator.restoreLocalSnapshot(snapshotId)

    fun runAutoBackupNow(): Result<String> = backupCoordinator.runAutoBackupNow()

    fun resetAllData() = backupCoordinator.resetAllData()

    companion object {
        private const val TAG = "AlbaToraStateHolder"
        private const val BOOT_PREFS_NAME = "albatora_boot_prefs"
        private const val KEY_AUTO_BACKUP_SCHEDULED = "auto_backup_scheduled"
        private const val AUTO_BACKUP_DEBOUNCE_MS = 10_000L
        const val ACTION_TOGGLE_BREAK = "com.albatora.app.ACTION_TOGGLE_BREAK"
        const val ACTION_CLOCK_OUT = "com.albatora.app.ACTION_CLOCK_OUT"
        const val ACTION_QUICK_CLOCK_IN = "com.albatora.app.ACTION_QUICK_CLOCK_IN"
        const val EARLY_LEAVE_GRACE_MINUTES = 15L

        internal fun resolveJobStopwatchDefaults(
            job: Job,
            date: LocalDate = LocalDate.now()
        ): LiveShiftController.JobStopwatchDefaults =
            LiveShiftController.resolveJobStopwatchDefaults(job, date)

        internal fun buildStopwatchClockOutRecord(
            stopwatch: ActiveStopwatchSession,
            nowEpochMillis: Long,
            zone: ZoneId = ZoneId.systemDefault(),
            recordId: String = UUID.randomUUID().toString()
        ): WorkRecord = LiveShiftController.buildStopwatchClockOutRecord(
            stopwatch = stopwatch,
            nowEpochMillis = nowEpochMillis,
            zone = zone,
            recordId = recordId
        )

        internal fun buildScheduledClockOutRecord(
            job: Job,
            startEpochMillis: Long,
            existingRt: ScheduledShiftRuntime?,
            nowEpochMillis: Long,
            zone: ZoneId = ZoneId.systemDefault(),
            recordId: String = UUID.randomUUID().toString()
        ): WorkRecord = LiveShiftController.buildScheduledClockOutRecord(
            job = job,
            startEpochMillis = startEpochMillis,
            existingRt = existingRt,
            nowEpochMillis = nowEpochMillis,
            zone = zone,
            recordId = recordId
        )

        internal fun stampTemplateRecord(
            template: ShortTermTemplate,
            date: LocalDate,
            recordId: String = UUID.randomUUID().toString()
        ): WorkRecord = WorkRecord(
            id = recordId,
            jobId = null,
            title = template.name,
            emoji = template.emoji,
            kind = JobKind.SHORT_TERM,
            colorHex = template.colorHex,
            date = PayrollCalculator.formatDate(date),
            startMinute = template.startMinute,
            endMinute = template.endMinute,
            status = ShiftStatus.NORMAL,
            payType = template.payType,
            unitAmount = template.unitAmount,
            breakMinutes = template.breakMinutes,
            breakPayType = template.breakPayType,
            transportExpense = template.transportExpense,
            mealExpense = template.mealExpense,
            employerNonTaxableAllowance = template.employerNonTaxableAllowance,
            siteBonus = template.siteBonus,
            extraDeduction = template.extraDeduction,
            agencyFeeValue = template.agencyFeeValue,
            agencyFeeType = template.agencyFeeType,
            taxMode = template.taxMode,
            customTaxRatePercent = template.customTaxRatePercent,
            dailyWorkerIncludeLocalTax = template.dailyWorkerIncludeLocalTax,
            insuranceComponents = template.insuranceComponents,
            allowance = template.allowance,
            paymentStatus = PaymentStatus.UNPAID,
            memo = template.memo
        )

        @Volatile
        private var INSTANCE: AlbaToraStateHolder? = null

        fun getInstance(context: Context): AlbaToraStateHolder =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: AlbaToraStateHolder(context).also { INSTANCE = it }
            }
    }
}
