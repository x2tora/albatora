package com.albatora.app.domain

import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.AllowanceSettings
import com.albatora.app.model.BreakPayType
import com.albatora.app.model.JobKind
import com.albatora.app.model.PauseInterval
import com.albatora.app.model.PayType
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

object LiveShiftEvaluator {

    /**
     * Hybrid Live Earnings Engine evaluated at [nowEpochMillis] (ticks every 100ms in UI).
     * Combines active scheduled shifts (Regular jobs) + active manual stopwatch sessions.
     */
    fun evaluateLiveDashboard(
        state: AlbaToraDataState,
        nowEpochMillis: Long
    ): LiveDashboardSnapshot {
        val zone = PayrollCalculator.KOR_ZONE
        val nowInstant = Instant.ofEpochMilli(nowEpochMillis)
        val nowDt = LocalDateTime.ofInstant(nowInstant, zone)
        val today = nowDt.toLocalDate()
        val runtimeByKey = state.scheduledRuntimes.associateBy { it.key }
        val explicitByJobDate = state.records
            .filter { it.jobId != null }
            .groupBy { "${it.jobId}|${it.date}" }

        val activeList = mutableListOf<LiveShiftSnapshot>()

        // 1. Auto-scheduled shifts from REGULAR jobs (check yesterday for overnight shifts + today)
        val candidateDates = listOf(today.minusDays(1), today)
        state.jobs.filter { !it.isArchived && it.kind == JobKind.REGULAR }.forEach { job ->
            val startGate = PayrollCalculator.resolveScheduleStartGate(job, state.records, today)
            candidateDates.forEach { shiftDate ->
                if (shiftDate.isBefore(startGate)) return@forEach
                val dateIso = PayrollCalculator.formatDate(shiftDate)
                val matchingSlots = job.schedules.filter { it.dayOfWeek == shiftDate.dayOfWeek.value }
                val explicitForDay = explicitByJobDate["${job.id}|$dateIso"].orEmpty()

                matchingSlots.forEach { slot ->
                    if (PayrollCalculator.isSlotOverriddenByExplicit(slot.startMinute, matchingSlots.size, explicitForDay)) {
                        return@forEach
                    }
                    val shiftStartDt = LocalDateTime.of(
                        shiftDate,
                        LocalTime.of(slot.startMinute / 60, slot.startMinute % 60)
                    )
                    val durMins = PayrollCalculator.rawDurationMinutes(slot.startMinute, slot.endMinute)
                    val shiftEndDt = shiftStartDt.plusMinutes(durMins.toLong())
                    val startMs = shiftStartDt.atZone(zone).toInstant().toEpochMilli()
                    val endMs = shiftEndDt.atZone(zone).toInstant().toEpochMilli()
                    val key = "${job.id}_$startMs"
                    val runtime = runtimeByKey[key]
                    if (runtime?.clockedOutAtEpochMillis != null) return@forEach

                    if (nowEpochMillis in startMs until endMs) {
                        val breakMins = if (slot.autoRecommendBreak) {
                            PayrollCalculator.recommendedBreakMinutes(durMins)
                        } else {
                            slot.breakMinutes
                        }
                        val wage = PayrollCalculator.effectiveJobWage(job, shiftDate)
                        activeList += evaluateSingleLiveShift(
                            runtimeKey = key,
                            isManualStopwatch = false,
                            stopwatchId = null,
                            jobId = job.id,
                            title = job.name,
                            emoji = job.emoji,
                            kind = JobKind.REGULAR,
                            colorHex = job.colorHex,
                            payType = job.payType,
                            unitAmount = wage,
                            startEpochMillis = startMs,
                            plannedEndEpochMillis = endMs,
                            nowEpochMillis = nowEpochMillis,
                            isManualPaused = runtime?.isManualPaused == true,
                            manualPausedAtEpochMillis = runtime?.manualPausedAtEpochMillis,
                            accumulatedManualPauseMillis = runtime?.accumulatedManualPauseMillis ?: 0L,
                            pauseIntervals = runtime?.pauseIntervals.orEmpty(),
                            unpaidBreakMinutes = if (slot.breakPayType == BreakPayType.UNPAID) breakMins else 0,
                            breakPayType = slot.breakPayType,
                            fixedBreakStartMinute = slot.fixedBreakStartMinute,
                            fixedBreakEndMinute = slot.fixedBreakEndMinute,
                            allowance = job.allowance
                        )
                    }
                }
            }
        }

        // 2. Manual Stopwatch sessions ([즉시 출근(스톱워치)])
        state.activeStopwatches.forEach { session ->
            activeList += evaluateSingleLiveShift(
                runtimeKey = session.id,
                isManualStopwatch = true,
                stopwatchId = session.id,
                jobId = session.jobId,
                title = session.title,
                emoji = session.emoji,
                kind = session.kind,
                colorHex = session.colorHex,
                payType = session.payType,
                unitAmount = session.unitAmount,
                startEpochMillis = session.startEpochMillis,
                plannedEndEpochMillis = session.plannedEndEpochMillis,
                nowEpochMillis = nowEpochMillis,
                isManualPaused = session.isPaused,
                manualPausedAtEpochMillis = session.pausedAtEpochMillis,
                accumulatedManualPauseMillis = session.accumulatedManualPauseMillis,
                pauseIntervals = session.pauseIntervals,
                unpaidBreakMinutes = if (session.breakPayType == BreakPayType.UNPAID) session.unpaidBreakMinutes else 0,
                breakPayType = session.breakPayType,
                fixedBreakStartMinute = session.fixedBreakStartMinute,
                fixedBreakEndMinute = session.fixedBreakEndMinute,
                allowance = session.allowance
            )
        }

        val totalEarned = activeList.sumOf { it.liveEarnedWon }
        val totalRateSec = activeList.sumOf { it.perSecondRateWon }
        val totalRateMin = activeList.sumOf { it.perMinuteRateWon }
        val anyBoost = activeList.any { it.isBoostActive }
        val maxBoost = activeList.maxOfOrNull { it.boostMultiplier } ?: 1.0

        return LiveDashboardSnapshot(
            activeShifts = activeList,
            totalEarnedWon = totalEarned,
            totalPerSecondRateWon = totalRateSec,
            totalPerMinuteRateWon = totalRateMin,
            anyBoostActive = anyBoost,
            maxBoostMultiplier = maxBoost
        )
    }

    /**
     * Finds regular scheduled shifts whose shift window currently includes [nowEpochMillis],
     * were explicitly clocked out earlier, and no longer have any saved record for that job/date.
     */
    fun findRecoverableClockedOutShifts(
        state: AlbaToraDataState,
        nowEpochMillis: Long
    ): List<RecoverableShiftCandidate> {
        val zone = PayrollCalculator.KOR_ZONE
        val nowInstant = Instant.ofEpochMilli(nowEpochMillis)
        val nowDt = LocalDateTime.ofInstant(nowInstant, zone)
        val today = nowDt.toLocalDate()
        val runtimeByKey = state.scheduledRuntimes.associateBy { it.key }
        val explicitByJobDate = state.records
            .filter { it.jobId != null }
            .groupBy { "${it.jobId}|${it.date}" }

        val candidates = mutableListOf<RecoverableShiftCandidate>()
        val candidateDates = listOf(today.minusDays(1), today)
        state.jobs.filter { !it.isArchived && it.kind == JobKind.REGULAR }.forEach { job ->
            val startGate = PayrollCalculator.resolveScheduleStartGate(job, state.records, today)
            candidateDates.forEach { shiftDate ->
                if (shiftDate.isBefore(startGate)) return@forEach
                val dateIso = PayrollCalculator.formatDate(shiftDate)
                val matchingSlots = job.schedules.filter { it.dayOfWeek == shiftDate.dayOfWeek.value }
                val explicitForDay = explicitByJobDate["${job.id}|$dateIso"].orEmpty()

                matchingSlots.forEach { slot ->
                    if (PayrollCalculator.isSlotOverriddenByExplicit(slot.startMinute, matchingSlots.size, explicitForDay)) {
                        return@forEach
                    }
                    val shiftStartDt = LocalDateTime.of(
                        shiftDate,
                        LocalTime.of(slot.startMinute / 60, slot.startMinute % 60)
                    )
                    val durMins = PayrollCalculator.rawDurationMinutes(slot.startMinute, slot.endMinute)
                    val shiftEndDt = shiftStartDt.plusMinutes(durMins.toLong())
                    val startMs = shiftStartDt.atZone(zone).toInstant().toEpochMilli()
                    val endMs = shiftEndDt.atZone(zone).toInstant().toEpochMilli()
                    val key = "${job.id}_$startMs"
                    val runtime = runtimeByKey[key]
                    if (runtime?.clockedOutAtEpochMillis != null && nowEpochMillis in startMs until endMs) {
                        candidates += RecoverableShiftCandidate(
                            runtimeKey = key,
                            jobId = job.id,
                            title = job.name,
                            dateIso = dateIso,
                            startEpochMillis = startMs,
                            endEpochMillis = endMs
                        )
                    }
                }
            }
        }
        return candidates
    }

    internal fun evaluateSingleLiveShift(
        runtimeKey: String,
        isManualStopwatch: Boolean,
        stopwatchId: String?,
        jobId: String?,
        title: String,
        emoji: String,
        kind: JobKind,
        colorHex: Long,
        payType: PayType,
        unitAmount: Long,
        startEpochMillis: Long,
        plannedEndEpochMillis: Long?,
        nowEpochMillis: Long,
        isManualPaused: Boolean,
        manualPausedAtEpochMillis: Long?,
        accumulatedManualPauseMillis: Long,
        pauseIntervals: List<PauseInterval> = emptyList(),
        unpaidBreakMinutes: Int,
        breakPayType: BreakPayType,
        fixedBreakStartMinute: Int?,
        fixedBreakEndMinute: Int?,
        allowance: AllowanceSettings
    ): LiveShiftSnapshot {
        val zone = PayrollCalculator.KOR_ZONE
        val currentEffectiveNow = if (isManualPaused && manualPausedAtEpochMillis != null) {
            min(nowEpochMillis, manualPausedAtEpochMillis)
        } else {
            nowEpochMillis
        }

        val hasFixedBreak = breakPayType == BreakPayType.UNPAID &&
            fixedBreakStartMinute != null && fixedBreakEndMinute != null &&
            fixedBreakStartMinute != fixedBreakEndMinute

        // Build exact working wall-clock intervals by subtracting completed manual pauses from [start, effectiveNow].
        val workIntervals = buildWorkIntervals(startEpochMillis, currentEffectiveNow, pauseIntervals)
        val totalIntervalMs = workIntervals.sumOf { (s, e) -> (e - s).coerceAtLeast(0L) }
        val recordedPauseMs = (currentEffectiveNow - startEpochMillis).coerceAtLeast(0L) - totalIntervalMs
        val legacyUnrecordedPauseMs = (accumulatedManualPauseMillis - recordedPauseMs).coerceAtLeast(0L)
        val legacyPauseFactor = if (totalIntervalMs > 0L && legacyUnrecordedPauseMs > 0L) {
            (totalIntervalMs - legacyUnrecordedPauseMs).coerceAtLeast(0L).toDouble() / totalIntervalMs.toDouble()
        } else {
            1.0
        }

        val plannedTotalMs = if (plannedEndEpochMillis != null && plannedEndEpochMillis > startEpochMillis) {
            plannedEndEpochMillis - startEpochMillis
        } else null

        val proportionalUnpaidFactor = if (!hasFixedBreak && breakPayType == BreakPayType.UNPAID && unpaidBreakMinutes > 0 && plannedTotalMs != null) {
            val netPlannedMs = (plannedTotalMs - unpaidBreakMinutes * 60_000L).coerceAtLeast(0L)
            netPlannedMs.toDouble() / plannedTotalMs.toDouble()
        } else {
            1.0
        }
        val flatUnpaidBreakMs = if (!hasFixedBreak && breakPayType == BreakPayType.UNPAID && unpaidBreakMinutes > 0 && plannedTotalMs == null) {
            unpaidBreakMinutes * 60_000L
        } else {
            0L
        }

        val nowLocal = LocalDateTime.ofInstant(Instant.ofEpochMilli(currentEffectiveNow), zone)
        val currentMinuteOfDay = nowLocal.hour * 60 + nowLocal.minute
        val inFixedBreakNow = hasFixedBreak && PayrollCalculator.isInsideFixedBreak(
            currentMinuteOfDay,
            fixedBreakStartMinute,
            fixedBreakEndMinute
        )

        var earnedWon = 0.0
        var activeWorkMsAccumulated = 0L

        if (!hasFixedBreak &&
            !allowance.nightAllowanceEnabled &&
            !allowance.overtimeAllowanceEnabled &&
            !allowance.holidayAllowanceEnabled
        ) {
            val rawActiveMs = (totalIntervalMs * legacyPauseFactor * proportionalUnpaidFactor).roundToLong()
            activeWorkMsAccumulated = (rawActiveMs - flatUnpaidBreakMs).coerceAtLeast(0L)
            earnedWon = when (payType) {
                PayType.HOURLY -> (unitAmount / 3_600_000.0) * activeWorkMsAccumulated
                PayType.DAILY, PayType.PER_TASK -> {
                    val denomMs = if (plannedTotalMs != null) (plannedTotalMs * proportionalUnpaidFactor).coerceAtLeast(1.0) else (8.0 * 3_600_000.0)
                    (unitAmount / denomMs) * activeWorkMsAccumulated
                }
            }
        } else {
            val stepMs = 60_000L
            var lastEpochDay = Long.MIN_VALUE
            var lastHoliday = false
            val combinedFactor = legacyPauseFactor * proportionalUnpaidFactor
            for ((segStart, segEnd) in workIntervals) {
                var wallMs = segStart
                while (wallMs < segEnd) {
                    val zoneOffsetSec = zone.rules.getOffset(Instant.ofEpochMilli(wallMs)).totalSeconds.toLong()
                    val localSec = Math.floorDiv(wallMs, 1000L) + zoneOffsetSec
                    val secIntoMin = Math.floorMod(localSec, 60L)
                    val msIntoMin = secIntoMin * 1000L + Math.floorMod(wallMs, 1000L)
                    val chunkEnd = min(segEnd, wallMs + (stepMs - msIntoMin))
                    val chunkDurationMs = chunkEnd - wallMs
                    val epochDay = Math.floorDiv(localSec, 86_400L)
                    val wallMin = Math.floorMod(localSec, 86_400L).toInt() / 60
                    if (epochDay != lastEpochDay) {
                        lastEpochDay = epochDay
                        lastHoliday = PayrollCalculator.isHolidayMinute(
                            LocalDate.ofEpochDay(epochDay),
                            allowance,
                            forceHolidayPay = false
                        )
                    }
                    val isChunkFixedBreak = hasFixedBreak && PayrollCalculator.isInsideFixedBreak(
                        wallMin,
                        fixedBreakStartMinute,
                        fixedBreakEndMinute
                    )
                    if (!isChunkFixedBreak) {
                        val weightedMs = (chunkDurationMs * combinedFactor).roundToLong()
                        activeWorkMsAccumulated += weightedMs
                        val night = PayrollCalculator.isNightMinute(wallMin, allowance)
                        val overtime = allowance.overtimeAllowanceEnabled && activeWorkMsAccumulated > 8L * 3_600_000L
                        val holiday = lastHoliday
                        var mult = 1.0
                        if (night) mult += 0.5
                        if (overtime) mult += 0.5
                        if (holiday) mult += 0.5

                        val chunkEarned = when (payType) {
                            PayType.HOURLY -> (unitAmount / 3_600_000.0) * weightedMs * mult
                            PayType.DAILY, PayType.PER_TASK -> {
                                val denomMs = if (plannedTotalMs != null) (plannedTotalMs * proportionalUnpaidFactor).coerceAtLeast(1.0) else (8.0 * 3_600_000.0)
                                (unitAmount / denomMs) * weightedMs
                            }
                        }
                        earnedWon += chunkEarned
                    }
                    wallMs = chunkEnd
                }
            }
            if (flatUnpaidBreakMs > 0L) {
                val netWorkMs = (activeWorkMsAccumulated - flatUnpaidBreakMs).coerceAtLeast(0L)
                earnedWon = if (activeWorkMsAccumulated > 0L && netWorkMs > 0L) {
                    earnedWon * (netWorkMs.toDouble() / activeWorkMsAccumulated.toDouble())
                } else {
                    0.0
                }
                activeWorkMsAccumulated = netWorkMs
            }
        }

        // Instantaneous current boost check
        val nightNow = PayrollCalculator.isNightMinute(currentMinuteOfDay, allowance)
        val overtimeNow = allowance.overtimeAllowanceEnabled && activeWorkMsAccumulated > 8L * 3_600_000L
        val holidayNow = PayrollCalculator.isHolidayMinute(nowLocal.toLocalDate(), allowance, forceHolidayPay = false)
        val boostReasons = buildList {
            if (nightNow) add("야간 1.5x")
            if (overtimeNow) add("연장 1.5x")
            if (holidayNow) add("휴일 1.5x")
        }
        var currentMult = 1.0
        if (nightNow) currentMult += 0.5
        if (overtimeNow) currentMult += 0.5
        if (holidayNow) currentMult += 0.5

        val effectivelyPaused = isManualPaused || inFixedBreakNow
        val pauseReason = when {
            isManualPaused -> "수동 휴게 중"
            inFixedBreakNow -> "고정 휴게 시간 (${PayrollCalculator.formatMinutes(fixedBreakStartMinute)}~${PayrollCalculator.formatMinutes(fixedBreakEndMinute)})"
            else -> null
        }

        val perSecRate = if (effectivelyPaused || (flatUnpaidBreakMs > 0L && activeWorkMsAccumulated == 0L)) {
            0.0
        } else {
            when (payType) {
                PayType.HOURLY -> (unitAmount / 3600.0) * proportionalUnpaidFactor * currentMult
                PayType.DAILY, PayType.PER_TASK -> {
                    val denomSec = if (plannedTotalMs != null) (plannedTotalMs / 1000.0) else (8.0 * 3600.0)
                    unitAmount / max(1.0, denomSec)
                }
            }
        }

        val progress = if (plannedTotalMs != null && plannedTotalMs > 0L) {
            ((nowEpochMillis - startEpochMillis).toDouble() / plannedTotalMs.toDouble()).toFloat().coerceIn(0f, 1f)
        } else null

        val remainingMs = plannedEndEpochMillis?.let { max(0L, it - nowEpochMillis) }

        return LiveShiftSnapshot(
            runtimeKey = runtimeKey,
            isManualStopwatch = isManualStopwatch,
            stopwatchId = stopwatchId,
            jobId = jobId,
            title = title,
            emoji = emoji,
            kind = kind,
            colorHex = colorHex,
            startEpochMillis = startEpochMillis,
            plannedEndEpochMillis = plannedEndEpochMillis,
            liveEarnedWon = earnedWon,
            perSecondRateWon = perSecRate,
            perMinuteRateWon = perSecRate * 60.0,
            progressFraction = progress,
            remainingMillis = remainingMs,
            elapsedWorkMillis = activeWorkMsAccumulated,
            isPaused = effectivelyPaused,
            isManualPaused = isManualPaused,
            pauseReason = pauseReason,
            isBoostActive = boostReasons.isNotEmpty() && payType == PayType.HOURLY,
            boostMultiplier = if (payType == PayType.HOURLY) currentMult else 1.0,
            boostReasons = boostReasons,
            payType = payType,
            unitAmount = unitAmount
        )
    }

    internal fun buildWorkIntervals(
        startMs: Long,
        endMs: Long,
        pauseIntervals: List<PauseInterval>
    ): List<Pair<Long, Long>> {
        if (endMs <= startMs) return emptyList()
        if (pauseIntervals.isEmpty()) return listOf(startMs to endMs)
        val clamped = pauseIntervals
            .mapNotNull { p ->
                val s = max(startMs, p.startEpochMillis)
                val e = min(endMs, p.endEpochMillis)
                if (e > s) s to e else null
            }
            .sortedBy { it.first }
        if (clamped.isEmpty()) return listOf(startMs to endMs)
        val work = mutableListOf<Pair<Long, Long>>()
        var cursor = startMs
        for ((pStart, pEnd) in clamped) {
            if (pStart > cursor) work += cursor to pStart
            if (pEnd > cursor) cursor = pEnd
        }
        if (cursor < endMs) work += cursor to endMs
        return work
    }
}
