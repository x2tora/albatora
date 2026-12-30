package com.albatora.app.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.*
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max
import kotlin.math.roundToInt

class AlbaToraStateHolder private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val repository = AlbaToraRepository(appContext)

    private val _state = MutableStateFlow(repository.load())
    val state: StateFlow<AlbaToraDataState> = _state.asStateFlow()

    private var lastAutoSnapshotMs: Long = 0L

    @OptIn(ExperimentalCoroutinesApi::class)
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val persistSeq = AtomicLong(0L)

    private fun persistAsync(next: AlbaToraDataState, snapshotReason: String? = null) {
        val seq = persistSeq.incrementAndGet()
        persistScope.launch {
            if (seq != persistSeq.get() && snapshotReason == null) return@launch
            repository.save(next, snapshotReason = snapshotReason)
            if (seq == persistSeq.get()) {
                syncForegroundService(next)
                ShiftReminderScheduler.sync(appContext, next)
                AlbaToraWidgetUpdater.updateAll(appContext)
            }
        }
    }

    private fun persistWithPreSnapshot(
        before: AlbaToraDataState,
        next: AlbaToraDataState,
        preSnapshotReason: String
    ) {
        val seq = persistSeq.incrementAndGet()
        persistScope.launch {
            repository.createLocalSnapshot(before, preSnapshotReason)
            repository.save(next)
            if (seq == persistSeq.get()) {
                syncForegroundService(next)
                ShiftReminderScheduler.sync(appContext, next)
                AlbaToraWidgetUpdater.updateAll(appContext)
            }
        }
    }

    private fun updateAndPersist(
        snapshotReason: String? = null,
        transform: (AlbaToraDataState) -> AlbaToraDataState
    ) {
        var latestState: AlbaToraDataState? = null
        _state.update { current ->
            transform(current).also { next ->
                latestState = next
            }
        }
        latestState?.let { next ->
            val now = System.currentTimeMillis()
            val effectiveReason = when {
                snapshotReason != null -> {
                    lastAutoSnapshotMs = now
                    snapshotReason
                }
                else -> null
            }
            persistAsync(next, snapshotReason = effectiveReason)
        }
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
            lastAutoSnapshotMs = System.currentTimeMillis()
            persistWithPreSnapshot(before, next, preSnapshotReason)
        }
    }

    private fun maybeSnapshotReason(defaultReason: String): String? {
        val now = System.currentTimeMillis()
        return if (now - lastAutoSnapshotMs >= 60_000L) defaultReason else null
    }

    fun syncForegroundService(currentState: AlbaToraDataState = _state.value) {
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
        updateAndPersist { st ->
            val exists = st.jobs.any { it.id == job.id }
            val nextJobs = if (exists) {
                st.jobs.map { if (it.id == job.id) job else it }
            } else {
                st.jobs + job
            }
            st.copy(jobs = nextJobs)
        }
    }

    fun deleteJob(jobId: String, deleteRecords: Boolean = false) {
        updateWithPreSnapshot("근무지 삭제 직전 자동 백업") { st ->
            st.copy(
                jobs = st.jobs.filterNot { it.id == jobId },
                records = if (deleteRecords) st.records.filterNot { it.jobId == jobId } else st.records,
                activeStopwatches = st.activeStopwatches.filterNot { it.jobId == jobId },
                scheduledRuntimes = st.scheduledRuntimes.filterNot { it.jobId == jobId }
            )
        }
    }

    // Work records
    fun upsertRecord(record: WorkRecord) {
        updateAndPersist { st ->
            val exists = st.records.any { it.id == record.id }
            val next = if (exists) {
                st.records.map { if (it.id == record.id) record else it }
            } else {
                st.records + record
            }
            st.copy(records = next)
        }
    }

    fun deleteRecord(recordId: String) {
        updateAndPersist(snapshotReason = maybeSnapshotReason("근무 기록 삭제")) { st ->
            st.copy(records = st.records.filterNot { it.id == recordId })
        }
    }

    fun toggleRecordPinned(recordId: String) {
        updateAndPersist { st ->
            st.copy(
                records = st.records.map { rec ->
                    if (rec.id == recordId) rec.copy(isPinned = !rec.isPinned) else rec
                }
            )
        }
    }

    fun batchSetRecordsPinned(recordIds: Set<String>, pinned: Boolean) {
        if (recordIds.isEmpty()) return
        updateAndPersist { st ->
            st.copy(
                records = st.records.map { rec ->
                    if (rec.id in recordIds) rec.copy(isPinned = pinned) else rec
                }
            )
        }
    }

    fun updateRecordTags(recordId: String, tags: List<String>) {
        val normalized = tags.map { it.trim().removePrefix("#") }.filter { it.isNotEmpty() }.distinct()
        updateAndPersist { st ->
            st.copy(
                records = st.records.map { rec ->
                    if (rec.id == recordId) rec.copy(tags = normalized) else rec
                }
            )
        }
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
        updateAndPersist { st ->
            st.copy(
                records = st.records.map { rec ->
                    if (rec.id in recordIds) {
                        rec.copy(paymentStatus = status, paidAtDate = paidDate)
                    } else {
                        rec
                    }
                }
            )
        }
    }

    fun deleteRecordsBatch(recordIds: Set<String>) {
        if (recordIds.isEmpty()) return
        updateWithPreSnapshot("일괄 삭제 직전 자동 백업") { st ->
            st.copy(records = st.records.filterNot { it.id in recordIds })
        }
    }

    fun confirmVirtualScheduleAsRecord(jobId: String, dateIso: String, slot: ScheduleSlot) {
        updateAndPersist { st ->
            val job = st.jobs.find { it.id == jobId } ?: return@updateAndPersist st
            val alreadyExists = st.records.any { it.jobId == jobId && it.date == dateIso }
            if (alreadyExists) return@updateAndPersist st
            val shiftDate = PayrollCalculator.parseDate(dateIso)
            val wage = PayrollCalculator.effectiveJobWage(job, shiftDate)
            val rawDur = PayrollCalculator.rawDurationMinutes(slot.startMinute, slot.endMinute)
            val breakMins = if (slot.autoRecommendBreak) {
                PayrollCalculator.recommendedBreakMinutes(rawDur)
            } else {
                slot.breakMinutes
            }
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
                taxMode = job.taxMode,
                customTaxRatePercent = job.customTaxRatePercent,
                dailyWorkerIncludeLocalTax = job.dailyWorkerIncludeLocalTax,
                allowance = job.allowance,
                paymentStatus = PaymentStatus.UNPAID,
                isScheduledOverride = true
            )
            st.copy(records = st.records + newRec)
        }
    }

    fun markJobPaydayRecordsPaid(jobId: String, paydayDateIso: String) {
        val todayIso = PayrollCalculator.formatDate(LocalDate.now())
        val refDate = PayrollCalculator.parseDate(paydayDateIso)
        updateAndPersist { st ->
            val job = st.jobs.find { it.id == jobId } ?: return@updateAndPersist st
            val updated = st.records.map { rec ->
                if (rec.jobId == jobId &&
                    rec.paymentStatus == PaymentStatus.UNPAID &&
                    rec.status != ShiftStatus.ABSENT
                ) {
                    val shiftDate = PayrollCalculator.parseDate(rec.date)
                    val expectedPayday = PayrollCalculator.expectedPaydayForRecord(job, shiftDate)
                    if (!expectedPayday.isAfter(refDate)) {
                        rec.copy(paymentStatus = PaymentStatus.PAID, paidAtDate = todayIso)
                    } else {
                        rec
                    }
                } else {
                    rec
                }
            }
            st.copy(records = updated)
        }
    }

    fun toggleRecordPaymentStatus(recordId: String) {
        val todayIso = PayrollCalculator.formatDate(LocalDate.now())
        updateAndPersist { st ->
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
        }
    }

    // Calendar quick actions
    fun applyExtendOneHour(baseRecord: WorkRecord) {
        val dur = PayrollCalculator.rawDurationMinutes(baseRecord.startMinute, baseRecord.endMinute)
        val newDur = dur + 60
        val newEndMinute = (baseRecord.startMinute + newDur) % 1440
        val nextId = if (
            baseRecord.id.startsWith("cal_") ||
            baseRecord.id.startsWith("virtual_") ||
            baseRecord.id.startsWith("virt_")
        ) {
            UUID.randomUUID().toString()
        } else {
            baseRecord.id
        }
        val updated = baseRecord.copy(
            id = nextId,
            endMinute = newEndMinute,
            status = ShiftStatus.OVERTIME,
            isScheduledOverride = true
        )
        upsertRecord(updated)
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
        val nextId = if (
            baseRecord.id.startsWith("cal_") ||
            baseRecord.id.startsWith("virtual_") ||
            baseRecord.id.startsWith("virt_")
        ) {
            UUID.randomUUID().toString()
        } else {
            baseRecord.id
        }
        val updated = baseRecord.copy(
            id = nextId,
            endMinute = newEndMinute,
            breakMinutes = clampedBreak,
            status = ShiftStatus.EARLY_LEAVE,
            isScheduledOverride = true
        )
        upsertRecord(updated)
    }

    fun applyAbsent(baseRecord: WorkRecord) {
        val nextId = if (
            baseRecord.id.startsWith("cal_") ||
            baseRecord.id.startsWith("virtual_") ||
            baseRecord.id.startsWith("virt_")
        ) {
            UUID.randomUUID().toString()
        } else {
            baseRecord.id
        }
        val updated = baseRecord.copy(
            id = nextId,
            status = ShiftStatus.ABSENT,
            isScheduledOverride = true
        )
        upsertRecord(updated)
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
        updateAndPersist { st ->
            val exists = st.templates.any { it.id == template.id }
            val next = if (exists) {
                st.templates.map { if (it.id == template.id) template else it }
            } else {
                st.templates + template
            }
            st.copy(templates = next)
        }
    }

    fun deleteTemplate(templateId: String) {
        updateAndPersist { st ->
            st.copy(templates = st.templates.filterNot { it.id == templateId })
        }
    }

    fun stampTemplateOnDate(template: ShortTermTemplate, date: LocalDate): String {
        val newId = UUID.randomUUID().toString()
        upsertRecord(stampTemplateRecord(template, date, newId))
        return newId
    }

    // Live tracker actions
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
        dailyWorkerIncludeLocalTax: Boolean = true
    ) {
        val now = System.currentTimeMillis()
        val plannedEnd = plannedDurationMinutes?.takeIf { it > 0 }?.let { now + it * 60_000L }
        val session = ActiveStopwatchSession(
            id = UUID.randomUUID().toString(),
            jobId = jobId,
            title = title,
            emoji = emoji,
            kind = kind,
            colorHex = colorHex,
            payType = payType,
            unitAmount = unitAmount,
            startEpochMillis = now,
            plannedEndEpochMillis = plannedEnd,
            unpaidBreakMinutes = unpaidBreakMinutes,
            breakPayType = breakPayType,
            fixedBreakStartMinute = fixedBreakStartMinute,
            fixedBreakEndMinute = fixedBreakEndMinute,
            allowance = allowance,
            taxMode = taxMode,
            customTaxRatePercent = customTaxRatePercent,
            dailyWorkerIncludeLocalTax = dailyWorkerIncludeLocalTax
        )
        updateAndPersist { st ->
            st.copy(activeStopwatches = st.activeStopwatches + session)
        }
    }

    fun toggleBreakForShift(runtimeKey: String) {
        val now = System.currentTimeMillis()
        updateAndPersist { st ->
            val stopwatch = st.activeStopwatches.find { it.id == runtimeKey }
            if (stopwatch != null) {
                val updatedList = st.activeStopwatches.map { s ->
                    if (s.id != runtimeKey) s
                    else if (!s.isPaused) {
                        s.copy(isPaused = true, pausedAtEpochMillis = now)
                    } else {
                        val pauseStart = s.pausedAtEpochMillis ?: now
                        val pauseDuration = (now - pauseStart).coerceAtLeast(0L)
                        val nextIntervals = if (pauseDuration > 0L) {
                            s.pauseIntervals + PauseInterval(pauseStart, now)
                        } else {
                            s.pauseIntervals
                        }
                        s.copy(
                            isPaused = false,
                            pausedAtEpochMillis = null,
                            accumulatedManualPauseMillis = s.accumulatedManualPauseMillis + pauseDuration,
                            pauseIntervals = nextIntervals
                        )
                    }
                }
                st.copy(activeStopwatches = updatedList)
            } else {
                // Auto-scheduled runtime key = "${jobId}_${startEpochMillis}"
                val jobId = runtimeKey.substringBeforeLast("_")
                val existing = st.scheduledRuntimes.find { it.key == runtimeKey }
                val nextRuntime = if (existing == null) {
                    ScheduledShiftRuntime(
                        key = runtimeKey,
                        jobId = jobId,
                        isManualPaused = true,
                        manualPausedAtEpochMillis = now
                    )
                } else if (!existing.isManualPaused) {
                    existing.copy(isManualPaused = true, manualPausedAtEpochMillis = now)
                } else {
                    val pauseStart = existing.manualPausedAtEpochMillis ?: now
                    val pauseDuration = (now - pauseStart).coerceAtLeast(0L)
                    val nextIntervals = if (pauseDuration > 0L) {
                        existing.pauseIntervals + PauseInterval(pauseStart, now)
                    } else {
                        existing.pauseIntervals
                    }
                    existing.copy(
                        isManualPaused = false,
                        manualPausedAtEpochMillis = null,
                        accumulatedManualPauseMillis = existing.accumulatedManualPauseMillis + pauseDuration,
                        pauseIntervals = nextIntervals
                    )
                }
                val filtered = st.scheduledRuntimes.filterNot { it.key == runtimeKey }
                st.copy(scheduledRuntimes = filtered + nextRuntime)
            }
        }
    }

    fun restoreScheduledShift(runtimeKey: String) {
        updateAndPersist { st ->
            val nextRuntimes = st.scheduledRuntimes.map { rt ->
                if (rt.key == runtimeKey) {
                    rt.copy(
                        clockedOutAtEpochMillis = null,
                        isManualPaused = false,
                        manualPausedAtEpochMillis = null
                    )
                } else {
                    rt
                }
            }
            st.copy(scheduledRuntimes = nextRuntimes)
        }
    }

    fun clockOutShift(runtimeKey: String) {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        updateAndPersist { st ->
            val stopwatch = st.activeStopwatches.find { it.id == runtimeKey }
            if (stopwatch != null) {
                val rec = buildStopwatchClockOutRecord(stopwatch, now, zone)
                st.copy(
                    activeStopwatches = st.activeStopwatches.filterNot { it.id == runtimeKey },
                    records = st.records + rec
                )
            } else {
                // Early clock-out of auto-scheduled regular shift
                val jobId = runtimeKey.substringBeforeLast("_")
                val startMs = runtimeKey.substringAfterLast("_").toLongOrNull() ?: now
                val job = st.jobs.find { it.id == jobId }
                val existingRt = st.scheduledRuntimes.find { it.key == runtimeKey }
                val nextRt = (existingRt ?: ScheduledShiftRuntime(runtimeKey, jobId)).copy(
                    isManualPaused = false,
                    manualPausedAtEpochMillis = null,
                    clockedOutAtEpochMillis = now
                )
                val nextRecords = if (job != null) {
                    st.records + buildScheduledClockOutRecord(job, startMs, existingRt, now, zone)
                } else st.records

                st.copy(
                    scheduledRuntimes = st.scheduledRuntimes.filterNot { it.key == runtimeKey } + nextRt,
                    records = nextRecords
                )
            }
        }
    }

    fun handleNotificationAction(action: String) {
        if (action == ACTION_QUICK_CLOCK_IN) {
            val st = _state.value
            val jobId = st.settings.widgetConfig.defaultQuickJobId
            val targetJob = st.jobs.find { it.id == jobId } ?: st.jobs.firstOrNull()
            if (targetJob != null) {
                val wage = PayrollCalculator.effectiveJobWage(targetJob, LocalDate.now())
                startManualStopwatch(
                    title = targetJob.name,
                    emoji = targetJob.emoji,
                    kind = targetJob.kind,
                    payType = targetJob.payType,
                    unitAmount = wage,
                    jobId = targetJob.id,
                    colorHex = targetJob.colorHex,
                    allowance = targetJob.allowance,
                    taxMode = targetJob.taxMode,
                    customTaxRatePercent = targetJob.customTaxRatePercent,
                    dailyWorkerIncludeLocalTax = targetJob.dailyWorkerIncludeLocalTax
                )
            }
            return
        }
        val live = PayrollCalculator.evaluateLiveDashboard(_state.value, System.currentTimeMillis())
        val target = live.activeShifts.firstOrNull() ?: return
        when (action) {
            ACTION_TOGGLE_BREAK -> toggleBreakForShift(target.runtimeKey)
            ACTION_CLOCK_OUT -> clockOutShift(target.runtimeKey)
        }
    }

    // Tangible items
    fun upsertTangibleItem(item: TangibleItem) {
        updateAndPersist { st ->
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
        }
    }

    fun deleteTangibleItem(itemId: String) {
        updateAndPersist { st ->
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
        }
    }

    fun selectTangibleItem(itemId: String) {
        updateAndPersist { st ->
            st.copy(settings = st.settings.copy(selectedTangibleItemId = itemId))
        }
    }

    // Wishlist goals
    fun upsertWishlistGoal(goal: WishlistGoal) {
        updateAndPersist { st ->
            val exists = st.wishlistGoals.any { it.id == goal.id }
            val next = if (exists) {
                st.wishlistGoals.map { if (it.id == goal.id) goal else it }
            } else {
                st.wishlistGoals + goal
            }
            st.copy(wishlistGoals = next)
        }
    }

    fun deleteWishlistGoal(goalId: String) {
        updateAndPersist { st ->
            st.copy(wishlistGoals = st.wishlistGoals.filterNot { it.id == goalId })
        }
    }

    fun archiveWishlistGoal(goalId: String, achievedAmount: Long) {
        updateAndPersist { st ->
            val goal = st.wishlistGoals.find { it.id == goalId } ?: return@updateAndPersist st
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
        }
    }

    fun deleteArchivedGoal(archiveId: String) {
        updateAndPersist { st ->
            st.copy(archivedGoals = st.archivedGoals.filterNot { it.id == archiveId })
        }
    }

    // Settings and backup
    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        updateAndPersist { st ->
            st.copy(settings = transform(st.settings))
        }
    }

    fun completeOnboarding(
        persona: UserPersona,
        defaultMinWage: Long,
        loadSampleData: Boolean
    ) {
        val safeWage = defaultMinWage.coerceAtLeast(1L)
        updateAndPersist { st ->
            val baseSettings = st.settings.copy(
                onboardingCompleted = true,
                userPersona = persona,
                defaultMinWage = safeWage
            )
            if (!loadSampleData || st.jobs.isNotEmpty() || st.records.isNotEmpty() || st.templates.isNotEmpty()) {
                st.copy(settings = baseSettings)
            } else {
                buildStarterState(st.copy(settings = baseSettings), persona, safeWage)
            }
        }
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

    fun exportBackupJson(): String = repository.exportToJson(_state.value)

    fun previewBackupJson(rawJson: String): Result<AlbaToraDataState> = repository.importFromJson(rawJson)

    fun importBackupJson(rawJson: String): Result<Unit> {
        val result = repository.importFromJson(rawJson)
        return result.map { imported ->
            val beforeImport = _state.value
            _state.value = imported
            persistWithPreSnapshot(beforeImport, imported, "JSON 덮어쓰기 직전 자동 백업")
        }
    }

    fun mergeBackupJson(rawJson: String): Result<Unit> {
        val result = repository.importFromJson(rawJson)
        return result.map { imported ->
            updateWithPreSnapshot("JSON 병합 직전 자동 백업") { current ->
                AlbaToraRepository.mergeStates(current, imported)
            }
        }
    }

    fun listLocalSnapshots(): List<LocalSnapshotMeta> = repository.listLocalSnapshots()

    fun createLocalSnapshot(reason: String = "수동 스냅샷") {
        repository.createLocalSnapshot(_state.value, reason)
    }

    fun restoreLocalSnapshot(snapshotId: Long): Result<Unit> = runCatching {
        val restored = repository.loadLocalSnapshot(snapshotId)
            ?: error("스냅샷을 찾을 수 없습니다.")
        val beforeRestore = _state.value
        _state.value = restored
        persistWithPreSnapshot(beforeRestore, restored, "스냅샷 복원 직전 자동 백업")
    }

    fun runAutoBackupNow(): Result<String> {
        val treeUri = _state.value.settings.autoBackupTreeUri
            ?: return Result.failure(IllegalStateException("자동 백업 폴더가 설정되지 않았습니다."))
        val rawJson = exportBackupJson()
        return AutoBackupManager.writeBackupToTree(appContext, treeUri, rawJson).onSuccess {
            updateSettings { it.copy(lastAutoBackupMillis = System.currentTimeMillis()) }
        }
    }

    fun resetAllData() {
        val beforeReset = _state.value
        val fresh = AlbaToraDataState.initialEmptyState().copy(
            settings = beforeReset.settings,
            schemaVersion = 2
        )
        _state.value = fresh
        val seq = persistSeq.incrementAndGet()
        persistScope.launch {
            repository.createLocalSnapshot(beforeReset, "초기화 직전 자동 백업")
            repository.save(fresh)
            if (seq == persistSeq.get()) {
                syncForegroundService(fresh)
                ShiftReminderScheduler.sync(appContext, fresh)
                AlbaToraWidgetUpdater.updateAll(appContext)
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_BREAK = "com.albatora.app.ACTION_TOGGLE_BREAK"
        const val ACTION_CLOCK_OUT = "com.albatora.app.ACTION_CLOCK_OUT"
        const val ACTION_QUICK_CLOCK_IN = "com.albatora.app.ACTION_QUICK_CLOCK_IN"
        const val EARLY_LEAVE_GRACE_MINUTES = 15L

        internal fun buildStopwatchClockOutRecord(
            stopwatch: ActiveStopwatchSession,
            nowEpochMillis: Long,
            zone: ZoneId = ZoneId.systemDefault(),
            recordId: String = UUID.randomUUID().toString()
        ): WorkRecord {
            // Clamp end to pause timestamp when paused; do NOT also add (now - pausedAt) to breakMinutes.
            val effectiveEndMs = if (stopwatch.isPaused && stopwatch.pausedAtEpochMillis != null) {
                stopwatch.pausedAtEpochMillis
            } else {
                nowEpochMillis
            }
            val startDt = LocalDateTime.ofInstant(Instant.ofEpochMilli(stopwatch.startEpochMillis), zone)
            val endDt = LocalDateTime.ofInstant(Instant.ofEpochMilli(max(stopwatch.startEpochMillis + 60_000L, effectiveEndMs)), zone)
            val startMin = startDt.hour * 60 + startDt.minute
            var endMin = endDt.hour * 60 + endDt.minute
            if (endMin == startMin) endMin = (startMin + 1) % 1440
            val manualPauseMins = (stopwatch.accumulatedManualPauseMillis / 60_000.0).roundToInt()
            val totalBreakMins = (stopwatch.unpaidBreakMinutes + manualPauseMins).coerceAtLeast(0)
            return WorkRecord(
                id = recordId,
                jobId = stopwatch.jobId,
                title = stopwatch.title,
                emoji = stopwatch.emoji,
                kind = stopwatch.kind,
                colorHex = stopwatch.colorHex,
                date = PayrollCalculator.formatDate(startDt.toLocalDate()),
                startMinute = startMin,
                endMinute = endMin,
                status = ShiftStatus.NORMAL,
                payType = stopwatch.payType,
                unitAmount = stopwatch.unitAmount,
                breakMinutes = totalBreakMins,
                breakPayType = if (totalBreakMins > 0 && stopwatch.breakPayType == BreakPayType.PAID && manualPauseMins > 0) BreakPayType.UNPAID else stopwatch.breakPayType,
                fixedBreakStartMinute = stopwatch.fixedBreakStartMinute,
                fixedBreakEndMinute = stopwatch.fixedBreakEndMinute,
                transportExpense = stopwatch.transportExpense,
                mealExpense = stopwatch.mealExpense,
                siteBonus = stopwatch.siteBonus,
                extraDeduction = stopwatch.extraDeduction,
                agencyFeeValue = stopwatch.agencyFeeValue,
                agencyFeeType = stopwatch.agencyFeeType,
                taxMode = stopwatch.taxMode,
                customTaxRatePercent = stopwatch.customTaxRatePercent,
                dailyWorkerIncludeLocalTax = stopwatch.dailyWorkerIncludeLocalTax,
                allowance = stopwatch.allowance,
                paymentStatus = if (stopwatch.kind == JobKind.SHORT_TERM) PaymentStatus.UNPAID else PaymentStatus.PAID
            )
        }

        internal fun buildScheduledClockOutRecord(
            job: Job,
            startEpochMillis: Long,
            existingRt: ScheduledShiftRuntime?,
            nowEpochMillis: Long,
            zone: ZoneId = ZoneId.systemDefault(),
            recordId: String = UUID.randomUUID().toString()
        ): WorkRecord {
            // Respect manual pause clamp so post-pause time isn't counted as worked or double-deducted.
            val effectiveEndMs = if (existingRt?.isManualPaused == true && existingRt.manualPausedAtEpochMillis != null) {
                existingRt.manualPausedAtEpochMillis
            } else {
                nowEpochMillis
            }
            val startDt = LocalDateTime.ofInstant(Instant.ofEpochMilli(startEpochMillis), zone)
            val endDt = LocalDateTime.ofInstant(Instant.ofEpochMilli(max(startEpochMillis + 60_000L, effectiveEndMs)), zone)
            val startMin = startDt.hour * 60 + startDt.minute
            var endMin = endDt.hour * 60 + endDt.minute
            if (endMin == startMin) endMin = (startMin + 1) % 1440

            val slot = job.schedules.find {
                it.dayOfWeek == startDt.dayOfWeek.value && it.startMinute == startMin
            }
            val plannedDurMins = slot?.let { PayrollCalculator.rawDurationMinutes(it.startMinute, it.endMinute) }
            val actualDurMins = PayrollCalculator.rawDurationMinutes(startMin, endMin)
            val slotBreakMins = if (slot != null) {
                if (slot.autoRecommendBreak) {
                    PayrollCalculator.recommendedBreakMinutes(actualDurMins)
                } else {
                    slot.breakMinutes.coerceAtMost(actualDurMins)
                }
            } else 0
            val manualPauseMins = ((existingRt?.accumulatedManualPauseMillis ?: 0L) / 60_000.0).roundToInt()
            val totalBreakMins = (slotBreakMins + manualPauseMins).coerceAtLeast(0)
            val resolvedBreakPayType = if (slot != null) {
                if (manualPauseMins > 0 && slot.breakPayType == BreakPayType.PAID) BreakPayType.UNPAID else slot.breakPayType
            } else {
                BreakPayType.UNPAID
            }
            val plannedEndMs = plannedDurMins?.let { startEpochMillis + it * 60_000L }
            val isEarlyLeave = plannedEndMs != null && (plannedEndMs - effectiveEndMs) >= EARLY_LEAVE_GRACE_MINUTES * 60_000L

            return WorkRecord(
                id = recordId,
                jobId = job.id,
                title = job.name,
                emoji = job.emoji,
                kind = JobKind.REGULAR,
                colorHex = job.colorHex,
                date = PayrollCalculator.formatDate(startDt.toLocalDate()),
                startMinute = startMin,
                endMinute = endMin,
                status = if (isEarlyLeave) ShiftStatus.EARLY_LEAVE else ShiftStatus.NORMAL,
                payType = job.payType,
                unitAmount = PayrollCalculator.effectiveJobWage(job, startDt.toLocalDate()),
                breakMinutes = totalBreakMins,
                breakPayType = resolvedBreakPayType,
                fixedBreakStartMinute = slot?.fixedBreakStartMinute,
                fixedBreakEndMinute = slot?.fixedBreakEndMinute,
                taxMode = job.taxMode,
                customTaxRatePercent = job.customTaxRatePercent,
                dailyWorkerIncludeLocalTax = job.dailyWorkerIncludeLocalTax,
                allowance = job.allowance,
                isScheduledOverride = true,
                paymentStatus = PaymentStatus.PAID
            )
        }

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
            siteBonus = template.siteBonus,
            extraDeduction = template.extraDeduction,
            agencyFeeValue = template.agencyFeeValue,
            agencyFeeType = template.agencyFeeType,
            taxMode = template.taxMode,
            customTaxRatePercent = template.customTaxRatePercent,
            dailyWorkerIncludeLocalTax = template.dailyWorkerIncludeLocalTax,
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
