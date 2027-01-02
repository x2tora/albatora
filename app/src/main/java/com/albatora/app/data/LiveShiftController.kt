package com.albatora.app.data

import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.model.ActiveStopwatchSession
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.AllowanceSettings
import com.albatora.app.model.BreakPayType
import com.albatora.app.model.FourMajorInsuranceSelection
import com.albatora.app.model.Job
import com.albatora.app.model.JobKind
import com.albatora.app.model.PauseInterval
import com.albatora.app.model.PayType
import com.albatora.app.model.PaymentStatus
import com.albatora.app.model.ScheduledShiftRuntime
import com.albatora.app.model.ShiftStatus
import com.albatora.app.model.TaxMode
import com.albatora.app.model.WorkRecord
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

internal class LiveShiftController(
    private val repository: AlbaToraRepository,
    private val getState: () -> AlbaToraDataState,
    private val ensureLoadedSync: () -> AlbaToraDataState,
    private val mutateAndEnqueue: (
        transform: (AlbaToraDataState) -> AlbaToraDataState,
        dbAction: (before: AlbaToraDataState, next: AlbaToraDataState) -> Unit
    ) -> Unit
) {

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
            dailyWorkerIncludeLocalTax = dailyWorkerIncludeLocalTax,
            insuranceComponents = insuranceComponents,
            employerNonTaxableAllowance = employerNonTaxableAllowance,
            slotStartMinute = slotStartMinute
        )
        mutateAndEnqueue(
            { st -> st.copy(activeStopwatches = st.activeStopwatches + session) },
            { _, _ -> repository.upsertStopwatch(session) }
        )
    }

    fun toggleBreakForShift(runtimeKey: String) {
        val now = System.currentTimeMillis()
        mutateAndEnqueue(
            { st ->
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
            },
            { _, next ->
                val updatedStopwatch = next.activeStopwatches.find { it.id == runtimeKey }
                if (updatedStopwatch != null) {
                    repository.upsertStopwatch(updatedStopwatch)
                } else {
                    next.scheduledRuntimes.find { it.key == runtimeKey }?.let { rt ->
                        repository.upsertScheduledRuntime(rt)
                    }
                }
            }
        )
    }

    fun restoreScheduledShift(runtimeKey: String) {
        mutateAndEnqueue(
            { st ->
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
            },
            { _, next ->
                next.scheduledRuntimes.find { it.key == runtimeKey }?.let { rt ->
                    repository.upsertScheduledRuntime(rt)
                }
            }
        )
    }

    fun clockOutShift(runtimeKey: String) {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        var createdRecord: WorkRecord? = null
        var wasStopwatch = false
        var updatedRuntime: ScheduledShiftRuntime? = null
        var guardedNoOp = false
        mutateAndEnqueue(
            { st ->
                val stopwatch = st.activeStopwatches.find { it.id == runtimeKey }
                if (stopwatch != null) {
                    wasStopwatch = true
                    val rec = buildStopwatchClockOutRecord(stopwatch, now, zone)
                    createdRecord = rec
                    st.copy(
                        activeStopwatches = st.activeStopwatches.filterNot { it.id == runtimeKey },
                        records = st.records + rec
                    )
                } else {
                    wasStopwatch = false
                    val existingRt = st.scheduledRuntimes.find { it.key == runtimeKey }
                    // Guard against double clock-out creating duplicate WorkRecords.
                    if (existingRt?.clockedOutAtEpochMillis != null) {
                        guardedNoOp = true
                        return@mutateAndEnqueue st
                    }
                    val jobId = runtimeKey.substringBeforeLast("_")
                    val startMs = runtimeKey.substringAfterLast("_").toLongOrNull() ?: now
                    val job = st.jobs.find { it.id == jobId }
                    val nextRt = (existingRt ?: ScheduledShiftRuntime(runtimeKey, jobId)).copy(
                        isManualPaused = false,
                        manualPausedAtEpochMillis = null,
                        clockedOutAtEpochMillis = now
                    )
                    updatedRuntime = nextRt
                    val rec = job?.let { buildScheduledClockOutRecord(it, startMs, existingRt, now, zone) }
                    createdRecord = rec
                    val nextRecords = if (rec != null) st.records + rec else st.records
                    st.copy(
                        scheduledRuntimes = st.scheduledRuntimes.filterNot { it.key == runtimeKey } + nextRt,
                        records = nextRecords
                    )
                }
            },
            { _, _ ->
                if (guardedNoOp) return@mutateAndEnqueue
                if (wasStopwatch) {
                    val rec = createdRecord
                    if (rec != null) {
                        repository.clockOutStopwatchTx(runtimeKey, rec)
                    } else {
                        repository.deleteStopwatchRow(runtimeKey)
                    }
                } else {
                    updatedRuntime?.let { rt ->
                        repository.clockOutScheduledTx(rt, createdRecord)
                    }
                }
            }
        )
    }

    fun handleNotificationAction(action: String) {
        val st = ensureLoadedSync()
        if (action == AlbaToraStateHolder.ACTION_QUICK_CLOCK_IN) {
            val jobId = st.settings.widgetConfig.defaultQuickJobId
            val targetJob = st.jobs.find { it.id == jobId && !it.isArchived }
                ?: st.jobs.firstOrNull { !it.isArchived }
                ?: st.jobs.firstOrNull()
            if (targetJob != null) {
                val today = LocalDate.now()
                val wage = PayrollCalculator.effectiveJobWage(targetJob, today)
                val defaults = resolveJobStopwatchDefaults(targetJob, today)
                val nonTaxable = (targetJob.employerNonTaxableMealPerShift + targetJob.employerNonTaxableTransportPerShift).coerceAtLeast(0L)
                startManualStopwatch(
                    title = targetJob.name,
                    emoji = targetJob.emoji,
                    kind = targetJob.kind,
                    payType = targetJob.payType,
                    unitAmount = wage,
                    jobId = targetJob.id,
                    colorHex = targetJob.colorHex,
                    plannedDurationMinutes = defaults.plannedDurationMinutes,
                    unpaidBreakMinutes = defaults.unpaidBreakMinutes,
                    breakPayType = defaults.breakPayType,
                    fixedBreakStartMinute = defaults.fixedBreakStartMinute,
                    fixedBreakEndMinute = defaults.fixedBreakEndMinute,
                    allowance = targetJob.allowance,
                    taxMode = targetJob.taxMode,
                    customTaxRatePercent = targetJob.customTaxRatePercent,
                    dailyWorkerIncludeLocalTax = targetJob.dailyWorkerIncludeLocalTax,
                    insuranceComponents = targetJob.insuranceComponents,
                    employerNonTaxableAllowance = nonTaxable
                )
            }
            return
        }
        val live = PayrollCalculator.evaluateLiveDashboard(getState(), System.currentTimeMillis())
        val target = live.activeShifts.firstOrNull() ?: return
        when (action) {
            AlbaToraStateHolder.ACTION_TOGGLE_BREAK -> toggleBreakForShift(target.runtimeKey)
            AlbaToraStateHolder.ACTION_CLOCK_OUT -> clockOutShift(target.runtimeKey)
        }
    }

    data class JobStopwatchDefaults(
        val plannedDurationMinutes: Int?,
        val unpaidBreakMinutes: Int,
        val breakPayType: BreakPayType,
        val fixedBreakStartMinute: Int?,
        val fixedBreakEndMinute: Int?
    )

    companion object {
        const val SCHEDULED_RUNTIME_RETENTION_DAYS = 7L

        internal fun resolveJobStopwatchDefaults(
            job: Job,
            date: LocalDate = LocalDate.now()
        ): JobStopwatchDefaults {
            val slot = job.schedules.firstOrNull { it.dayOfWeek == date.dayOfWeek.value }
                ?: job.schedules.firstOrNull()
            if (slot == null) {
                return JobStopwatchDefaults(
                    plannedDurationMinutes = null,
                    unpaidBreakMinutes = 0,
                    breakPayType = BreakPayType.UNPAID,
                    fixedBreakStartMinute = null,
                    fixedBreakEndMinute = null
                )
            }
            val rawDur = PayrollCalculator.rawDurationMinutes(slot.startMinute, slot.endMinute)
            val hasFixedBreak = slot.fixedBreakStartMinute != null && slot.fixedBreakEndMinute != null &&
                slot.fixedBreakStartMinute != slot.fixedBreakEndMinute
            val breakMinutes = if (slot.autoRecommendBreak && !hasFixedBreak) {
                PayrollCalculator.recommendedBreakMinutes(rawDur)
            } else {
                slot.breakMinutes.coerceAtLeast(0)
            }
            val plannedDuration = if (breakMinutes > 0 && slot.breakPayType == BreakPayType.UNPAID && !hasFixedBreak) {
                rawDur.takeIf { it > 0 }
            } else {
                null
            }
            return JobStopwatchDefaults(
                plannedDurationMinutes = plannedDuration,
                unpaidBreakMinutes = breakMinutes,
                breakPayType = slot.breakPayType,
                fixedBreakStartMinute = slot.fixedBreakStartMinute,
                fixedBreakEndMinute = slot.fixedBreakEndMinute
            )
        }

        internal fun findExpiredScheduledRuntimeKeys(
            runtimes: List<ScheduledShiftRuntime>,
            nowEpochMillis: Long,
            maxAgeDays: Long = SCHEDULED_RUNTIME_RETENTION_DAYS
        ): List<String> {
            val cutoffMs = nowEpochMillis - maxAgeDays * 24L * 60L * 60L * 1000L
            return runtimes.mapNotNull { rt ->
                val ts = rt.clockedOutAtEpochMillis
                    ?: rt.key.substringAfterLast('_').toLongOrNull()
                    ?: rt.manualPausedAtEpochMillis
                if (ts != null && ts < cutoffMs) rt.key else null
            }
        }

        private fun resolveEndAndOverflow(
            startEpochMillis: Long,
            effectiveEndMs: Long,
            zone: ZoneId
        ): Triple<LocalDate, Pair<Int, Int>, Int> {
            val safeEndMs = max(startEpochMillis + 60_000L, effectiveEndMs)
            val startDt = LocalDateTime.ofInstant(Instant.ofEpochMilli(startEpochMillis), zone)
            val totalMinutes = ((safeEndMs - startEpochMillis) / 60_000L).toInt().coerceAtLeast(1)
            val startMin = startDt.hour * 60 + startDt.minute
            // Prevent >24h wraparound by capping base span at 23h59m and routing overflow to overtimeMinutes.
            return if (totalMinutes >= 1440) {
                val endMin = (startMin + 1439) % 1440
                val overflow = totalMinutes - 1439
                Triple(startDt.toLocalDate(), startMin to endMin, overflow)
            } else {
                val endDt = LocalDateTime.ofInstant(Instant.ofEpochMilli(safeEndMs), zone)
                var endMin = endDt.hour * 60 + endDt.minute
                if (endMin == startMin) endMin = (startMin + 1) % 1440
                Triple(startDt.toLocalDate(), startMin to endMin, 0)
            }
        }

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
            val (shiftDate, timePair, overflowMinutes) = resolveEndAndOverflow(stopwatch.startEpochMillis, effectiveEndMs, zone)
            val (startMin, endMin) = timePair
            val manualPauseMins = (stopwatch.accumulatedManualPauseMillis / 60_000.0).roundToInt()
            // Preserve BreakPayType.PAID intact by recording manual pause separately when break is employer-paid.
            val storedBreakMins: Int
            val storedManualPauseMins: Int
            if (stopwatch.breakPayType == BreakPayType.PAID) {
                storedBreakMins = stopwatch.unpaidBreakMinutes.coerceAtLeast(0)
                storedManualPauseMins = manualPauseMins.coerceAtLeast(0)
            } else {
                storedBreakMins = (stopwatch.unpaidBreakMinutes + manualPauseMins).coerceAtLeast(0)
                storedManualPauseMins = 0
            }
            return WorkRecord(
                id = recordId,
                jobId = stopwatch.jobId,
                title = stopwatch.title,
                emoji = stopwatch.emoji,
                kind = stopwatch.kind,
                colorHex = stopwatch.colorHex,
                date = PayrollCalculator.formatDate(shiftDate),
                startMinute = startMin,
                endMinute = endMin,
                overtimeMinutes = overflowMinutes,
                manualPauseMinutes = storedManualPauseMins,
                status = ShiftStatus.NORMAL,
                payType = stopwatch.payType,
                unitAmount = stopwatch.unitAmount,
                breakMinutes = storedBreakMins,
                breakPayType = stopwatch.breakPayType,
                fixedBreakStartMinute = stopwatch.fixedBreakStartMinute,
                fixedBreakEndMinute = stopwatch.fixedBreakEndMinute,
                transportExpense = stopwatch.transportExpense,
                mealExpense = stopwatch.mealExpense,
                employerNonTaxableAllowance = stopwatch.employerNonTaxableAllowance,
                siteBonus = stopwatch.siteBonus,
                extraDeduction = stopwatch.extraDeduction,
                agencyFeeValue = stopwatch.agencyFeeValue,
                agencyFeeType = stopwatch.agencyFeeType,
                taxMode = stopwatch.taxMode,
                customTaxRatePercent = stopwatch.customTaxRatePercent,
                dailyWorkerIncludeLocalTax = stopwatch.dailyWorkerIncludeLocalTax,
                insuranceComponents = stopwatch.insuranceComponents,
                allowance = stopwatch.allowance,
                slotStartMinute = stopwatch.slotStartMinute,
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
            val effectiveEndMs = if (existingRt?.isManualPaused == true && existingRt.manualPausedAtEpochMillis != null) {
                existingRt.manualPausedAtEpochMillis
            } else {
                nowEpochMillis
            }
            val (shiftDate, timePair, overflowMinutes) = resolveEndAndOverflow(startEpochMillis, effectiveEndMs, zone)
            val (startMin, endMin) = timePair

            val slot = job.schedules.find {
                it.dayOfWeek == shiftDate.dayOfWeek.value && it.startMinute == startMin
            }
            val plannedDurMins = slot?.let { PayrollCalculator.rawDurationMinutes(it.startMinute, it.endMinute) }
            val actualDurMins = PayrollCalculator.rawDurationMinutes(startMin, endMin) + overflowMinutes
            val slotBreakMins = if (slot != null) {
                if (slot.autoRecommendBreak) {
                    PayrollCalculator.recommendedBreakMinutes(actualDurMins)
                } else {
                    slot.breakMinutes.coerceAtMost(actualDurMins)
                }
            } else 0
            val manualPauseMins = ((existingRt?.accumulatedManualPauseMillis ?: 0L) / 60_000.0).roundToInt()
            val resolvedBreakPayType = slot?.breakPayType ?: BreakPayType.UNPAID
            val storedBreakMins: Int
            val storedManualPauseMins: Int
            if (resolvedBreakPayType == BreakPayType.PAID) {
                storedBreakMins = slotBreakMins.coerceAtLeast(0)
                storedManualPauseMins = manualPauseMins.coerceAtLeast(0)
            } else {
                storedBreakMins = (slotBreakMins + manualPauseMins).coerceAtLeast(0)
                storedManualPauseMins = 0
            }
            val plannedEndMs = plannedDurMins?.let { startEpochMillis + it * 60_000L }
            val isEarlyLeave = plannedEndMs != null && (plannedEndMs - effectiveEndMs) >= AlbaToraStateHolder.EARLY_LEAVE_GRACE_MINUTES * 60_000L
            val nonTaxable = (job.employerNonTaxableMealPerShift + job.employerNonTaxableTransportPerShift).coerceAtLeast(0L)

            return WorkRecord(
                id = recordId,
                jobId = job.id,
                title = job.name,
                emoji = job.emoji,
                kind = JobKind.REGULAR,
                colorHex = job.colorHex,
                date = PayrollCalculator.formatDate(shiftDate),
                startMinute = startMin,
                endMinute = endMin,
                overtimeMinutes = overflowMinutes,
                manualPauseMinutes = storedManualPauseMins,
                status = if (isEarlyLeave) ShiftStatus.EARLY_LEAVE else ShiftStatus.NORMAL,
                payType = job.payType,
                unitAmount = PayrollCalculator.effectiveJobWage(job, shiftDate),
                breakMinutes = storedBreakMins,
                breakPayType = resolvedBreakPayType,
                fixedBreakStartMinute = slot?.fixedBreakStartMinute,
                fixedBreakEndMinute = slot?.fixedBreakEndMinute,
                employerNonTaxableAllowance = nonTaxable,
                taxMode = job.taxMode,
                customTaxRatePercent = job.customTaxRatePercent,
                dailyWorkerIncludeLocalTax = job.dailyWorkerIncludeLocalTax,
                insuranceComponents = job.insuranceComponents,
                allowance = job.allowance,
                isScheduledOverride = true,
                slotStartMinute = slot?.startMinute ?: startMin,
                paymentStatus = PaymentStatus.PAID
            )
        }
    }
}
