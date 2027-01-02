package com.albatora.app.domain

import androidx.compose.runtime.Immutable
import com.albatora.app.model.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToLong

@Immutable
data class ShiftFinancialBreakdown(
    val rawDurationMinutes: Int,
    val paidWorkMinutes: Int,
    val nightMinutes: Int,
    val overtimeMinutes: Int,
    val holidayMinutes: Int,
    val basePay: Long,
    val allowancePay: Long,
    val siteBonus: Long,
    val grossPay: Long,
    val agencyFee: Long,
    val taxAmount: Long,
    val transportExpense: Long,
    val mealExpense: Long,
    val netPay: Long,
    val extraDeduction: Long = 0L,
    val nonTaxableAllowance: Long = 0L
)

@Immutable
data class WeeklyHolidaySummary(
    val weekStartDate: LocalDate,
    val weekEndDate: LocalDate,
    val paidRegularMinutes: Int,
    val eligible: Boolean,
    val excludedByAbsenceOrEarlyLeave: Boolean,
    val weeklyHolidayPay: Long,
    val jobId: String? = null
)

@Immutable
data class LiveShiftSnapshot(
    val runtimeKey: String,
    val isManualStopwatch: Boolean,
    val stopwatchId: String?,
    val jobId: String?,
    val title: String,
    val emoji: String = "",
    val kind: JobKind,
    val colorHex: Long,
    val startEpochMillis: Long,
    val plannedEndEpochMillis: Long?,
    val liveEarnedWon: Double,
    val perSecondRateWon: Double,
    val perMinuteRateWon: Double,
    val progressFraction: Float?,
    val remainingMillis: Long?,
    val elapsedWorkMillis: Long,
    val isPaused: Boolean,
    val isManualPaused: Boolean,
    val pauseReason: String?,
    val isBoostActive: Boolean,
    val boostMultiplier: Double,
    val boostReasons: List<String>,
    val payType: PayType,
    val unitAmount: Long
)

@Immutable
data class LiveDashboardSnapshot(
    val activeShifts: List<LiveShiftSnapshot> = emptyList(),
    val totalEarnedWon: Double = 0.0,
    val totalPerSecondRateWon: Double = 0.0,
    val totalPerMinuteRateWon: Double = 0.0,
    val anyBoostActive: Boolean = false,
    val maxBoostMultiplier: Double = 1.0
)

@Immutable
data class RecoverableShiftCandidate(
    val runtimeKey: String,
    val jobId: String,
    val title: String,
    val dateIso: String,
    val startEpochMillis: Long,
    val endEpochMillis: Long
)

@Immutable
data class ResolvedRecordItem(
    val record: WorkRecord,
    val job: Job?,
    val isVirtualSchedule: Boolean,
    val breakdown: ShiftFinancialBreakdown
)

@Immutable
data class CalendarDayScheduleItem(
    val title: String,
    val emoji: String = "",
    val colorHex: Long,
    val jobId: String?,
    val record: WorkRecord?,
    val scheduleSlot: ScheduleSlot?,
    val status: ShiftStatus,
    val isVirtualFuture: Boolean,
    val isCurrentlyLive: Boolean,
    val startMinute: Int,
    val endMinute: Int,
    val estimatedNetPay: Long,
    val paymentStatus: PaymentStatus?,
    val isVirtualSchedule: Boolean = false
)

@Immutable
data class SettlementSummary(
    val periodStart: LocalDate,
    val periodEnd: LocalDate,
    val totalWorkMinutes: Int,
    val shiftCount: Int,
    val totalBasePay: Long,
    val totalAllowancePay: Long,
    val totalWeeklyHolidayPay: Long,
    val totalSiteBonus: Long,
    val totalGrossPay: Long,
    val totalAgencyFee: Long,
    val totalTaxAmount: Long,
    val totalExpenses: Long,
    val totalNetPay: Long,
    val unpaidAmount: Long,
    val unpaidCount: Int,
    val items: List<ResolvedRecordItem>,
    val weeklyHolidayBreakdown: List<WeeklyHolidaySummary>,
    val totalExtraDeduction: Long = 0L,
    val totalNonTaxableAllowance: Long = 0L
)

@Immutable
data class PaydayCountdownInfo(
    val jobId: String,
    val jobName: String,
    val colorHex: Long,
    val nominalPayday: LocalDate,
    val adjustedPayday: LocalDate,
    val dDay: Long,
    val wasAdjusted: Boolean,
    val estimatedPeriodNetPay: Long
)

object PayrollCalculator {

    val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    internal val KOR_ZONE: ZoneId = ZoneId.systemDefault()

    fun parseDate(dateStr: String, fallback: LocalDate = LocalDate.now()): LocalDate =
        runCatching { LocalDate.parse(dateStr, DATE_FMT) }.getOrDefault(fallback)

    fun formatDate(date: LocalDate): String = date.format(DATE_FMT)

    fun formatMinutes(minuteOfDay: Int): String {
        val m = ((minuteOfDay % 1440) + 1440) % 1440
        return String.format(Locale.US, "%02d:%02d", m / 60, m % 60)
    }

    fun rawDurationMinutes(startMinute: Int, endMinute: Int): Int {
        val diff = endMinute - startMinute
        return when {
            diff > 0 -> diff
            diff == 0 -> 0
            else -> (1440 - startMinute) + endMinute
        }
    }

    fun resolveScheduleStartGate(
        job: Job,
        records: List<WorkRecord>,
        fallbackToday: LocalDate = LocalDate.now()
    ): LocalDate {
        if (job.scheduleStartDate.isNotBlank()) {
            return parseDate(job.scheduleStartDate, fallbackToday)
        }
        val earliestRecordDate = records
            .asSequence()
            .filter { it.jobId == job.id && it.date.isNotBlank() }
            .mapNotNull { runCatching { LocalDate.parse(it.date, DATE_FMT) }.getOrNull() }
            .minOrNull()
        return earliestRecordDate ?: fallbackToday
    }

    fun recommendedBreakMinutes(totalMinutes: Int): Int {
        if (totalMinutes < 240) return 0
        return (totalMinutes / 240) * 30
    }

    fun effectiveJobWage(job: Job, date: LocalDate): Long {
        if (job.wageHistory.isEmpty()) return job.baseAmount
        val dateIso = formatDate(date)
        val matched = job.wageHistory
            .filter { it.effectiveFromDate <= dateIso }
            .maxByOrNull { it.effectiveFromDate }
        return matched?.hourlyOrBaseAmount ?: job.baseAmount
    }

    private val variableHolidays: Set<LocalDate> = buildSet {
        // 2025 KR lunar & substitute holidays
        listOf(
            "2025-01-27", "2025-01-28", "2025-01-29", "2025-01-30",
            "2025-03-03", "2025-05-05", "2025-05-06", "2025-06-03",
            "2025-10-05", "2025-10-06", "2025-10-07", "2025-10-08",
            // 2026 KR lunar & substitute holidays
            "2026-02-16", "2026-02-17", "2026-02-18",
            "2026-03-02", "2026-05-24", "2026-05-25",
            "2026-06-03", "2026-08-17",
            "2026-09-24", "2026-09-25", "2026-09-26",
            "2026-10-05",
            // 2027 KR lunar & substitute holidays
            "2027-02-06", "2027-02-07", "2027-02-08", "2027-02-09",
            "2027-05-13", "2027-08-16",
            "2027-09-14", "2027-09-15", "2027-09-16",
            "2027-10-04", "2027-10-11", "2027-12-27",
            // 2028 KR lunar & substitute holidays
            "2028-01-26", "2028-01-27", "2028-01-28",
            "2028-05-02", "2028-05-08",
            "2028-10-02", "2028-10-03", "2028-10-04", "2028-10-05"
        ).forEach { add(LocalDate.parse(it)) }
    }

    fun isKoreanPublicHoliday(date: LocalDate): Boolean {
        val m = date.monthValue
        val d = date.dayOfMonth
        val fixed = (m == 1 && d == 1) ||
            (m == 3 && d == 1) ||
            (m == 5 && d == 5) ||
            (m == 6 && d == 6) ||
            (m == 7 && d == 17 && date.year >= 2026) ||
            (m == 8 && d == 15) ||
            (m == 10 && d == 3) ||
            (m == 10 && d == 9) ||
            (m == 12 && d == 25)
        return fixed || date in variableHolidays
    }

    fun isWeekend(date: LocalDate): Boolean =
        date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY

    fun isNonWorkingDayForPayday(date: LocalDate): Boolean =
        isWeekend(date) || isKoreanPublicHoliday(date)

    fun adjustPayday(nominalDate: LocalDate, rule: PaydayHolidayRule): LocalDate {
        if (rule == PaydayHolidayRule.EXACT_DAY) return nominalDate
        var cursor = nominalDate
        var guard = 0
        while (isNonWorkingDayForPayday(cursor) && guard < 14) {
            cursor = when (rule) {
                PaydayHolidayRule.PREV_BUSINESS_DAY -> cursor.minusDays(1)
                PaydayHolidayRule.NEXT_BUSINESS_DAY -> cursor.plusDays(1)
                PaydayHolidayRule.EXACT_DAY -> cursor
            }
            guard++
        }
        return cursor
    }

    internal fun buildSlotKey(jobId: String, dateIso: String, startMinute: Int): String =
        "$jobId|$dateIso|$startMinute"

    internal fun isSlotOverriddenByExplicit(
        slotStartMinute: Int,
        daySlotCount: Int,
        explicitForJobDate: List<WorkRecord>
    ): Boolean {
        if (explicitForJobDate.isEmpty()) return false
        if (explicitForJobDate.any { it.slotStartMinute == slotStartMinute }) return true
        val legacyUnscoped = explicitForJobDate.filter { it.slotStartMinute == null }
        if (legacyUnscoped.isEmpty()) return false
        if (daySlotCount <= 1) return true
        return legacyUnscoped.any { it.startMinute == slotStartMinute }
    }

    internal fun isHolidayMinute(date: LocalDate, allowance: AllowanceSettings, forceHolidayPay: Boolean): Boolean {
        if (forceHolidayPay) return true
        if (!allowance.holidayAllowanceEnabled) return false
        if (isKoreanPublicHoliday(date)) return true
        return allowance.holidayIncludesWeekends && isWeekend(date)
    }

    internal fun isNightMinute(minuteOfDay: Int, allowance: AllowanceSettings): Boolean {
        if (!allowance.nightAllowanceEnabled) return false
        val m = ((minuteOfDay % 1440) + 1440) % 1440
        return m >= 22 * 60 || m < 6 * 60
    }

    internal fun isInsideFixedBreak(
        minuteOfDay: Int,
        fixedStart: Int?,
        fixedEnd: Int?
    ): Boolean {
        if (fixedStart == null || fixedEnd == null || fixedStart == fixedEnd) return false
        val m = ((minuteOfDay % 1440) + 1440) % 1440
        val s = ((fixedStart % 1440) + 1440) % 1440
        val e = ((fixedEnd % 1440) + 1440) % 1440
        return if (s < e) m in s until e else (m >= s || m < e)
    }

    fun computeTaxAmount(
        taxableGross: Long,
        taxMode: TaxMode,
        customTaxRatePercent: Double,
        dailyWorkerIncludeLocalTax: Boolean,
        insuranceComponents: FourMajorInsuranceSelection = FourMajorInsuranceSelection()
    ): Long {
        if (taxableGross <= 0L) return 0L
        return when (taxMode) {
            TaxMode.NONE -> 0L
            TaxMode.FREELANCE_3_3 -> (taxableGross * 0.033).roundToLong()
            TaxMode.INSURANCE_4 -> (taxableGross * insuranceComponents.effectiveRate()).roundToLong()
            TaxMode.DAILY_WORKER -> {
                val excess = (taxableGross - 150_000L).coerceAtLeast(0L)
                if (excess == 0L) return 0L
                // 소득세법 제86조 소액부징수: 소득세액이 1,000원 미만(일급 약 187,000원 이하)이면 원천징수 면제
                val incomeTax = (excess * 0.027).roundToLong()
                if (incomeTax < 1_000L) return 0L
                if (dailyWorkerIncludeLocalTax) (excess * 0.0297).roundToLong() else incomeTax
            }
            TaxMode.CUSTOM -> (taxableGross * (customTaxRatePercent.coerceIn(0.0, 99.0) / 100.0)).roundToLong()
        }
    }

    fun computeAgencyFee(gross: Long, value: Double, feeType: FeeType): Long {
        if (gross <= 0L || value <= 0.0) return 0L
        return when (feeType) {
            FeeType.PERCENT -> (gross * (value.coerceIn(0.0, 99.0) / 100.0)).roundToLong()
            FeeType.FIXED -> value.roundToLong().coerceAtLeast(0L)
        }
    }

    fun calculateShiftFinancials(record: WorkRecord): ShiftFinancialBreakdown {
        if (record.status == ShiftStatus.ABSENT) {
            return ShiftFinancialBreakdown(
                rawDurationMinutes = 0,
                paidWorkMinutes = 0,
                nightMinutes = 0,
                overtimeMinutes = 0,
                holidayMinutes = 0,
                basePay = 0L,
                allowancePay = 0L,
                siteBonus = 0L,
                grossPay = 0L,
                agencyFee = 0L,
                taxAmount = 0L,
                transportExpense = 0L,
                mealExpense = 0L,
                netPay = 0L,
                extraDeduction = 0L,
                nonTaxableAllowance = 0L
            )
        }

        val baseScheduledMinutes = rawDurationMinutes(record.startMinute, record.endMinute)
        val lateMinutes = record.lateMinutes.coerceAtLeast(0)
        val extraOtMinutes = record.overtimeMinutes.coerceAtLeast(0)
        val manualPauseMinutes = record.manualPauseMinutes.coerceAtLeast(0)
        val regularWorkedRaw = (baseScheduledMinutes - lateMinutes).coerceAtLeast(0)
        val rawMinutes = regularWorkedRaw + extraOtMinutes

        val hasFixedUnpaidBreak = record.breakPayType == BreakPayType.UNPAID &&
            record.fixedBreakStartMinute != null && record.fixedBreakEndMinute != null &&
            record.fixedBreakStartMinute != record.fixedBreakEndMinute

        val startDate = parseDate(record.date)

        var paidMinuteUnits = 0.0
        var nightMinCount = 0.0
        var overtimeMinCount = 0.0
        var holidayMinCount = 0.0
        var basePayExact = 0.0
        var allowanceExact = 0.0

        val regularUnpaidBreak = if (!hasFixedUnpaidBreak && record.breakPayType == BreakPayType.UNPAID) {
            record.breakMinutes.coerceAtLeast(0) + manualPauseMinutes
        } else {
            manualPauseMinutes
        }
        val nonFixedUnpaidRatio = if (!hasFixedUnpaidBreak && regularUnpaidBreak > 0 && regularWorkedRaw > 0) {
            (regularWorkedRaw - regularUnpaidBreak).coerceAtLeast(0).toDouble() / regularWorkedRaw.toDouble()
        } else {
            1.0
        }

        val perMinBaseRate = when (record.payType) {
            PayType.HOURLY -> record.unitAmount / 60.0
            PayType.DAILY, PayType.PER_TASK -> 0.0
        }

        var accumulatedPaidUnits = 0.0
        var fixedBreakSkippedCount = 0

        val needMinuteWalk = hasFixedUnpaidBreak ||
            record.allowance.nightAllowanceEnabled ||
            record.allowance.overtimeAllowanceEnabled ||
            record.allowance.holidayAllowanceEnabled ||
            record.forceHolidayPay ||
            extraOtMinutes > 0

        if (!needMinuteWalk) {
            paidMinuteUnits = regularWorkedRaw * nonFixedUnpaidRatio
            if (record.payType == PayType.HOURLY) {
                basePayExact = perMinBaseRate * paidMinuteUnits
            }
        } else {
            var currentDate = startDate
            val startTotalMins = (record.startMinute.coerceAtLeast(0)) + lateMinutes
            currentDate = currentDate.plusDays((startTotalMins / 1440).toLong())
            var minuteOfDay = startTotalMins % 1440
            var isHolidayDay = isHolidayMinute(currentDate, record.allowance, record.forceHolidayPay)

            // 1. Walk regular worked portion
            for (offset in 0 until regularWorkedRaw) {
                if (hasFixedUnpaidBreak && isInsideFixedBreak(minuteOfDay, record.fixedBreakStartMinute, record.fixedBreakEndMinute)) {
                    fixedBreakSkippedCount++
                } else {
                    val unitWeight = if (hasFixedUnpaidBreak) 1.0 else nonFixedUnpaidRatio
                    accumulatedPaidUnits += unitWeight
                    paidMinuteUnits += unitWeight

                    val night = isNightMinute(minuteOfDay, record.allowance)
                    val overtime = record.allowance.overtimeAllowanceEnabled && accumulatedPaidUnits > 480.0
                    val holiday = isHolidayDay

                    if (night) nightMinCount += unitWeight
                    if (overtime) overtimeMinCount += unitWeight
                    if (holiday) holidayMinCount += unitWeight

                    if (record.payType == PayType.HOURLY) {
                        var extraMult = 0.0
                        if (night) extraMult += 0.5
                        if (overtime) extraMult += 0.5
                        if (holiday) extraMult += 0.5
                        basePayExact += perMinBaseRate * unitWeight
                        allowanceExact += perMinBaseRate * unitWeight * extraMult
                    }
                }
                minuteOfDay++
                if (minuteOfDay >= 1440) {
                    minuteOfDay = 0
                    currentDate = currentDate.plusDays(1)
                    isHolidayDay = isHolidayMinute(currentDate, record.allowance, record.forceHolidayPay)
                }
            }

            // 2. Walk explicit partial overtime extension minutes (never multiplies regular hours by 1.5x!)
            if (extraOtMinutes > 0) {
                val baseAfterRegularPause = if (hasFixedUnpaidBreak) {
                    (regularWorkedRaw - fixedBreakSkippedCount - manualPauseMinutes).coerceAtLeast(0).toDouble()
                } else {
                    accumulatedPaidUnits
                }
                var otAccum = baseAfterRegularPause
                for (offset in 0 until extraOtMinutes) {
                    otAccum += 1.0
                    paidMinuteUnits += 1.0
                    overtimeMinCount += 1.0

                    val night = isNightMinute(minuteOfDay, record.allowance)
                    val holiday = isHolidayDay
                    if (night) nightMinCount += 1.0
                    if (holiday) holidayMinCount += 1.0

                    if (record.payType == PayType.HOURLY) {
                        var extraMult = 0.0
                        if (record.allowance.overtimeAllowanceEnabled) extraMult += 0.5
                        if (night) extraMult += 0.5
                        if (holiday) extraMult += 0.5
                        basePayExact += perMinBaseRate
                        allowanceExact += perMinBaseRate * extraMult
                    }
                    minuteOfDay++
                    if (minuteOfDay >= 1440) {
                        minuteOfDay = 0
                        currentDate = currentDate.plusDays(1)
                        isHolidayDay = isHolidayMinute(currentDate, record.allowance, record.forceHolidayPay)
                    }
                }
            }
        }

        val effectiveRegularPaidMinutes = if (hasFixedUnpaidBreak) {
            (regularWorkedRaw - fixedBreakSkippedCount - manualPauseMinutes).coerceAtLeast(0)
        } else {
            (regularWorkedRaw - regularUnpaidBreak).coerceAtLeast(0)
        }
        val effectivePaidMinutes = effectiveRegularPaidMinutes + extraOtMinutes

        // Adjust fixed-break manualPause deduction for hourly basePayExact accurately
        if (hasFixedUnpaidBreak && manualPauseMinutes > 0 && record.payType == PayType.HOURLY && regularWorkedRaw > 0) {
            val regularAfterFixed = (regularWorkedRaw - fixedBreakSkippedCount).coerceAtLeast(0)
            if (regularAfterFixed > 0) {
                val ratio = effectiveRegularPaidMinutes.toDouble() / regularAfterFixed.toDouble()
                val otBase = perMinBaseRate * extraOtMinutes
                basePayExact = (basePayExact - otBase).coerceAtLeast(0.0) * ratio + otBase
            }
        }

        val basePay: Long
        val allowancePay: Long
        when (record.payType) {
            PayType.HOURLY -> {
                basePay = basePayExact.roundToLong()
                allowancePay = allowanceExact.roundToLong()
            }
            PayType.DAILY, PayType.PER_TASK -> {
                basePay = record.unitAmount
                allowancePay = if (extraOtMinutes > 0) {
                    val baseHours = (effectiveRegularPaidMinutes.coerceAtLeast(60)) / 60.0
                    val hourlyEq = record.unitAmount.toDouble() / baseHours
                    val otMult = if (record.allowance.overtimeAllowanceEnabled) 1.5 else 1.0
                    (hourlyEq * (extraOtMinutes / 60.0) * otMult).roundToLong()
                } else {
                    0L
                }
            }
        }

        val nonTaxableAllowance = record.employerNonTaxableAllowance.coerceAtLeast(0L)
        val grossPay = basePay + allowancePay + record.siteBonus
        val agencyFee = computeAgencyFee(grossPay, record.agencyFeeValue, record.agencyFeeType)
        val taxAmount = computeTaxAmount(
            taxableGross = grossPay,
            taxMode = record.taxMode,
            customTaxRatePercent = record.customTaxRatePercent,
            dailyWorkerIncludeLocalTax = record.dailyWorkerIncludeLocalTax,
            insuranceComponents = record.insuranceComponents
        )
        val netPay = grossPay - agencyFee - taxAmount - record.transportExpense - record.mealExpense - record.extraDeduction + nonTaxableAllowance

        return ShiftFinancialBreakdown(
            rawDurationMinutes = rawMinutes,
            paidWorkMinutes = effectivePaidMinutes,
            nightMinutes = nightMinCount.roundToLong().toInt(),
            overtimeMinutes = overtimeMinCount.roundToLong().toInt(),
            holidayMinutes = holidayMinCount.roundToLong().toInt(),
            basePay = basePay,
            allowancePay = allowancePay,
            siteBonus = record.siteBonus,
            grossPay = grossPay,
            agencyFee = agencyFee,
            taxAmount = taxAmount,
            transportExpense = record.transportExpense,
            mealExpense = record.mealExpense,
            netPay = netPay,
            extraDeduction = record.extraDeduction,
            nonTaxableAllowance = nonTaxableAllowance
        )
    }

    fun calculateWeeklyHolidaySummaries(
        job: Job,
        recordsForJob: List<WorkRecord>
    ): List<WeeklyHolidaySummary> =
        WeeklyHolidayCalculator.calculateWeeklyHolidaySummaries(job, recordsForJob)

    fun getSettlementPeriod(
        job: Job,
        anchorMonth: YearMonth
    ): Pair<LocalDate, LocalDate> {
        val targetBaseMonth = if (job.settlementPrevMonthCycle) anchorMonth.minusMonths(1) else anchorMonth
        return when (job.settlementMode) {
            SettlementPeriodMode.FIRST_TO_END -> {
                targetBaseMonth.atDay(1) to targetBaseMonth.atEndOfMonth()
            }
            SettlementPeriodMode.PREV_N_PLUS_1_TO_N -> {
                val n = job.settlementCutoffDay.coerceIn(1, 28)
                val startMonth = targetBaseMonth.minusMonths(1)
                val startDay = (n + 1).coerceAtMost(startMonth.lengthOfMonth())
                val endDay = n.coerceAtMost(targetBaseMonth.lengthOfMonth())
                startMonth.atDay(startDay) to targetBaseMonth.atDay(endDay)
            }
            SettlementPeriodMode.CUSTOM_RANGE -> {
                val sDay = job.settlementCustomStartDay.coerceIn(1, 31)
                val eDay = job.settlementCustomEndDay.coerceIn(1, 31)
                if (sDay <= eDay) {
                    val actualS = sDay.coerceAtMost(targetBaseMonth.lengthOfMonth())
                    val actualE = eDay.coerceAtMost(targetBaseMonth.lengthOfMonth())
                    targetBaseMonth.atDay(actualS) to targetBaseMonth.atDay(actualE)
                } else {
                    val prevM = targetBaseMonth.minusMonths(1)
                    val actualS = sDay.coerceAtMost(prevM.lengthOfMonth())
                    val actualE = eDay.coerceAtMost(targetBaseMonth.lengthOfMonth())
                    prevM.atDay(actualS) to targetBaseMonth.atDay(actualE)
                }
            }
        }
    }

    fun nominalPaydayForMonth(job: Job, month: YearMonth): LocalDate {
        val day = job.paydayDay.coerceIn(1, month.lengthOfMonth())
        return month.atDay(day)
    }

    fun expectedPaydayForRecord(job: Job, shiftDate: LocalDate): LocalDate {
        val shiftYm = YearMonth.from(shiftDate)
        val anchorCandidates = listOf(shiftYm, shiftYm.plusMonths(1), shiftYm.plusMonths(2))
        val matchedAnchor = anchorCandidates.firstOrNull { candidate ->
            val (pStart, pEnd) = getSettlementPeriod(job, candidate)
            !shiftDate.isBefore(pStart) && !shiftDate.isAfter(pEnd)
        } ?: if (job.settlementPrevMonthCycle) shiftYm.plusMonths(1) else shiftYm

        val (_, periodEnd) = getSettlementPeriod(job, matchedAnchor)
        val nominalInAnchor = nominalPaydayForMonth(job, matchedAnchor)
        val paydayMonth = if (nominalInAnchor.isBefore(shiftDate) || nominalInAnchor.isBefore(periodEnd.minusDays(5))) {
            matchedAnchor.plusMonths(1)
        } else {
            matchedAnchor
        }
        return adjustPayday(nominalPaydayForMonth(job, paydayMonth), job.paydayHolidayRule)
    }

    fun isUnpaidRecordDue(
        state: AlbaToraDataState,
        rec: WorkRecord,
        today: LocalDate = LocalDate.now()
    ): Boolean {
        if (rec.paymentStatus != PaymentStatus.UNPAID) return false
        val shiftDate = parseDate(rec.date, today)
        if (shiftDate.isAfter(today)) return false

        val linkedJob = rec.jobId?.let { id -> state.jobs.find { it.id == id } }
            ?: return true

        val payday = expectedPaydayForRecord(linkedJob, shiftDate)
        return today.isAfter(payday)
    }

    fun resolveEarnedRecords(
        state: AlbaToraDataState,
        fromDate: LocalDate,
        toDate: LocalDate,
        now: LocalDateTime = LocalDateTime.now()
    ): List<ResolvedRecordItem> {
        val jobsById = state.jobs.associateBy { it.id }
        val explicitInRange = state.records.filter {
            val d = parseDate(it.date)
            !d.isBefore(fromDate) && !d.isAfter(toDate)
        }
        val explicitByJobDate = explicitInRange
            .filter { it.jobId != null }
            .groupBy { "${it.jobId}|${it.date}" }

        val items = mutableListOf<ResolvedRecordItem>()
        explicitInRange.forEach { rec ->
            val job = rec.jobId?.let { jobsById[it] }
            items += ResolvedRecordItem(
                record = rec,
                job = job,
                isVirtualSchedule = false,
                breakdown = calculateShiftFinancials(rec)
            )
        }

        val today = now.toLocalDate()
        val effectiveEnd = if (toDate.isAfter(today)) today else toDate
        if (!effectiveEnd.isBefore(fromDate)) {
            state.jobs.filter { !it.isArchived && it.kind == JobKind.REGULAR && it.schedules.isNotEmpty() }.forEach { job ->
                val startGate = resolveScheduleStartGate(job, state.records, today)
                val loopStart = if (fromDate.isAfter(startGate)) fromDate else startGate
                val nonTaxablePerShift = (job.employerNonTaxableMealPerShift + job.employerNonTaxableTransportPerShift).coerceAtLeast(0L)
                var cursor = loopStart
                while (!cursor.isAfter(effectiveEnd)) {
                    val dateStr = formatDate(cursor)
                    val matchingSlots = job.schedules.filter { it.dayOfWeek == cursor.dayOfWeek.value }
                    val explicitForDay = explicitByJobDate["${job.id}|$dateStr"].orEmpty()
                    matchingSlots.forEach { slot ->
                        if (!isSlotOverriddenByExplicit(slot.startMinute, matchingSlots.size, explicitForDay)) {
                            val shiftStartDt = LocalDateTime.of(cursor, LocalTime.of(slot.startMinute / 60, slot.startMinute % 60))
                            val dur = rawDurationMinutes(slot.startMinute, slot.endMinute)
                            val shiftEndDt = shiftStartDt.plusMinutes(dur.toLong())
                            if (!shiftEndDt.isAfter(now)) {
                                val breakMins = if (slot.autoRecommendBreak) recommendedBreakMinutes(dur) else slot.breakMinutes
                                val wage = effectiveJobWage(job, cursor)
                                val virtualRec = WorkRecord(
                                    id = "virtual_${job.id}_${dateStr}_${slot.startMinute}",
                                    jobId = job.id,
                                    title = job.name,
                                    emoji = job.emoji,
                                    kind = JobKind.REGULAR,
                                    colorHex = job.colorHex,
                                    date = dateStr,
                                    startMinute = slot.startMinute,
                                    endMinute = slot.endMinute,
                                    status = ShiftStatus.NORMAL,
                                    payType = job.payType,
                                    unitAmount = wage,
                                    breakMinutes = breakMins,
                                    breakPayType = slot.breakPayType,
                                    fixedBreakStartMinute = slot.fixedBreakStartMinute,
                                    fixedBreakEndMinute = slot.fixedBreakEndMinute,
                                    employerNonTaxableAllowance = nonTaxablePerShift,
                                    taxMode = job.taxMode,
                                    customTaxRatePercent = job.customTaxRatePercent,
                                    dailyWorkerIncludeLocalTax = job.dailyWorkerIncludeLocalTax,
                                    insuranceComponents = job.insuranceComponents,
                                    allowance = job.allowance,
                                    slotStartMinute = slot.startMinute,
                                    paymentStatus = PaymentStatus.PAID
                                )
                                items += ResolvedRecordItem(
                                    record = virtualRec,
                                    job = job,
                                    isVirtualSchedule = true,
                                    breakdown = calculateShiftFinancials(virtualRec)
                                )
                            }
                        }
                    }
                    cursor = cursor.plusDays(1)
                }
            }
        }
        return items.sortedWith(compareByDescending<ResolvedRecordItem> { it.record.date }.thenByDescending { it.record.startMinute })
    }

    fun calculateSettlementSummary(
        state: AlbaToraDataState,
        fromDate: LocalDate,
        toDate: LocalDate,
        filterJobId: String? = null,
        onlyUnpaid: Boolean = false,
        now: LocalDateTime = LocalDateTime.now()
    ): SettlementSummary {
        val today = now.toLocalDate()
        var resolved = resolveEarnedRecords(state, fromDate, toDate, now)
        if (filterJobId != null) {
            resolved = resolved.filter { it.record.jobId == filterJobId }
        }
        if (onlyUnpaid) {
            resolved = resolved.filter { isUnpaidRecordDue(state, it.record, today) }
        }

        val jobsById = state.jobs.associateBy { it.id }
        val weeklySummaries = mutableListOf<WeeklyHolidaySummary>()
        var taxOnWeeklyHoliday = 0L
        if (!onlyUnpaid) {
            val expandedFrom = fromDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val expandedTo = toDate.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
            val weekContextResolved = if (expandedFrom != fromDate || expandedTo != toDate) {
                var ctx = resolveEarnedRecords(state, expandedFrom, expandedTo, now)
                if (filterJobId != null) ctx = ctx.filter { it.record.jobId == filterJobId }
                ctx
            } else {
                resolved
            }
            val weekContextByJob = weekContextResolved.filter { it.record.jobId != null }.groupBy { it.record.jobId!! }
            weekContextByJob.forEach { (jobId, jobItems) ->
                val job = jobsById[jobId] ?: return@forEach
                val jobWeeklies = calculateWeeklyHolidaySummaries(job, jobItems.map { it.record })
                    .filter { !it.weekEndDate.isBefore(fromDate) && !it.weekEndDate.isAfter(toDate) }
                weeklySummaries += jobWeeklies
                val jobWh = jobWeeklies.sumOf { it.weeklyHolidayPay }
                if (jobWh > 0L) {
                    taxOnWeeklyHoliday += if (job.taxMode == TaxMode.DAILY_WORKER) {
                        val rate = if (job.dailyWorkerIncludeLocalTax) 0.0297 else 0.027
                        (jobWh * rate).roundToLong()
                    } else {
                        computeTaxAmount(
                            taxableGross = jobWh,
                            taxMode = job.taxMode,
                            customTaxRatePercent = job.customTaxRatePercent,
                            dailyWorkerIncludeLocalTax = job.dailyWorkerIncludeLocalTax,
                            insuranceComponents = job.insuranceComponents
                        )
                    }
                }
            }
        }
        val weeklyHolidayTotal = weeklySummaries.sumOf { it.weeklyHolidayPay }

        // Aggregate same-day DAILY_WORKER shifts for the same job before applying 150,000원 exemption + 소액부징수
        var dailyWorkerAggregationTaxDelta = 0L
        resolved.asSequence()
            .filter {
                it.record.jobId != null &&
                    it.record.status != ShiftStatus.ABSENT &&
                    it.record.taxMode == TaxMode.DAILY_WORKER
            }
            .groupBy { Triple(it.record.jobId!!, it.record.date, it.record.dailyWorkerIncludeLocalTax) }
            .forEach { (_, group) ->
                if (group.size > 1) {
                    val combinedGross = group.sumOf { it.breakdown.grossPay }
                    val individualTaxSum = group.sumOf { it.breakdown.taxAmount }
                    val aggregatedTax = computeTaxAmount(
                        taxableGross = combinedGross,
                        taxMode = TaxMode.DAILY_WORKER,
                        customTaxRatePercent = 0.0,
                        dailyWorkerIncludeLocalTax = group.first().record.dailyWorkerIncludeLocalTax
                    )
                    dailyWorkerAggregationTaxDelta += (aggregatedTax - individualTaxSum)
                }
            }

        val baseSum = resolved.sumOf { it.breakdown.basePay }
        val allowanceSum = resolved.sumOf { it.breakdown.allowancePay }
        val bonusSum = resolved.sumOf { it.breakdown.siteBonus }
        val nonTaxableSum = resolved.sumOf { it.breakdown.nonTaxableAllowance }
        val grossSum = resolved.sumOf { it.breakdown.grossPay } + weeklyHolidayTotal
        val agencySum = resolved.sumOf { it.breakdown.agencyFee }
        val taxSum = resolved.sumOf { it.breakdown.taxAmount } + taxOnWeeklyHoliday + dailyWorkerAggregationTaxDelta
        val expenseSum = resolved.sumOf { it.breakdown.transportExpense + it.breakdown.mealExpense }
        val extraDeductionSum = resolved.sumOf { it.breakdown.extraDeduction }
        val netSum = resolved.sumOf { it.breakdown.netPay } + weeklyHolidayTotal - taxOnWeeklyHoliday - dailyWorkerAggregationTaxDelta
        val workMinutesSum = resolved.sumOf { it.breakdown.paidWorkMinutes }
        val unpaidItems = resolved.filter { isUnpaidRecordDue(state, it.record, today) }

        return SettlementSummary(
            periodStart = fromDate,
            periodEnd = toDate,
            totalWorkMinutes = workMinutesSum,
            shiftCount = resolved.count { it.record.status != ShiftStatus.ABSENT },
            totalBasePay = baseSum,
            totalAllowancePay = allowanceSum,
            totalWeeklyHolidayPay = weeklyHolidayTotal,
            totalSiteBonus = bonusSum,
            totalGrossPay = grossSum,
            totalAgencyFee = agencySum,
            totalTaxAmount = taxSum,
            totalExpenses = expenseSum,
            totalNetPay = netSum,
            unpaidAmount = unpaidItems.sumOf { it.breakdown.netPay },
            unpaidCount = unpaidItems.size,
            items = resolved,
            weeklyHolidayBreakdown = weeklySummaries,
            totalExtraDeduction = extraDeductionSum,
            totalNonTaxableAllowance = nonTaxableSum
        )
    }

    fun calculateGlobalUnpaidSummary(
        state: AlbaToraDataState,
        today: LocalDate = LocalDate.now()
    ): Pair<Long, List<ResolvedRecordItem>> {
        val unpaid = state.records
            .filter { isUnpaidRecordDue(state, it, today) }
            .map { rec ->
                ResolvedRecordItem(
                    record = rec,
                    job = rec.jobId?.let { id -> state.jobs.find { it.id == id } },
                    isVirtualSchedule = false,
                    breakdown = calculateShiftFinancials(rec)
                )
            }
            .sortedByDescending { it.record.date }
        return unpaid.sumOf { it.breakdown.netPay } to unpaid
    }

    fun calculateScheduledPendingUnpaidSummary(
        state: AlbaToraDataState,
        today: LocalDate = LocalDate.now()
    ): Pair<Long, List<ResolvedRecordItem>> {
        val pending = state.records
            .filter { it.paymentStatus == PaymentStatus.UNPAID && !isUnpaidRecordDue(state, it, today) }
            .map { rec ->
                ResolvedRecordItem(
                    record = rec,
                    job = rec.jobId?.let { id -> state.jobs.find { it.id == id } },
                    isVirtualSchedule = false,
                    breakdown = calculateShiftFinancials(rec)
                )
            }
            .sortedByDescending { it.record.date }
        return pending.sumOf { it.breakdown.netPay } to pending
    }

    fun calculateNextPaydays(state: AlbaToraDataState, today: LocalDate = LocalDate.now()): List<PaydayCountdownInfo> {
        val currentMonth = YearMonth.from(today)
        return state.jobs.filter { !it.isArchived }.map { job ->
            val nomThis = nominalPaydayForMonth(job, currentMonth)
            val adjThis = adjustPayday(nomThis, job.paydayHolidayRule)
            val (targetMonth, nomDate, adjDate) = if (!adjThis.isBefore(today)) {
                Triple(currentMonth, nomThis, adjThis)
            } else {
                val nextM = currentMonth.plusMonths(1)
                val nomNext = nominalPaydayForMonth(job, nextM)
                Triple(nextM, nomNext, adjustPayday(nomNext, job.paydayHolidayRule))
            }
            val (pStart, pEnd) = getSettlementPeriod(job, targetMonth)
            val estSummary = calculateSettlementSummary(state, pStart, pEnd, filterJobId = job.id)
            PaydayCountdownInfo(
                jobId = job.id,
                jobName = job.name,
                colorHex = job.colorHex,
                nominalPayday = nomDate,
                adjustedPayday = adjDate,
                dDay = ChronoUnit.DAYS.between(today, adjDate),
                wasAdjusted = nomDate != adjDate,
                estimatedPeriodNetPay = estSummary.totalNetPay
            )
        }.sortedBy { it.dDay }
    }

    fun resolveCalendarDayItems(
        state: AlbaToraDataState,
        date: LocalDate,
        now: LocalDateTime = LocalDateTime.now()
    ): List<CalendarDayScheduleItem> {
        val dateStr = formatDate(date)
        val jobsById = state.jobs.associateBy { it.id }
        val explicit = state.records.filter { it.date == dateStr }
        val explicitByJob = explicit.filter { it.jobId != null }.groupBy { it.jobId!! }
        val result = mutableListOf<CalendarDayScheduleItem>()

        explicit.forEach { rec ->
            val job = rec.jobId?.let { jobsById[it] }
            val br = calculateShiftFinancials(rec)
            result += CalendarDayScheduleItem(
                title = rec.title,
                emoji = rec.emoji.ifBlank { job?.emoji.orEmpty() },
                colorHex = rec.colorHex,
                jobId = job?.id,
                record = rec,
                scheduleSlot = null,
                status = rec.status,
                isVirtualFuture = date.isAfter(now.toLocalDate()),
                isCurrentlyLive = false,
                startMinute = rec.startMinute,
                endMinute = rec.endMinute,
                estimatedNetPay = br.netPay,
                paymentStatus = rec.paymentStatus,
                isVirtualSchedule = false
            )
        }

        val today = now.toLocalDate()
        state.jobs.filter { !it.isArchived && it.kind == JobKind.REGULAR }.forEach { job ->
            val startGate = resolveScheduleStartGate(job, state.records, today)
            if (date.isBefore(startGate)) return@forEach

            val matchingSlots = job.schedules.filter { it.dayOfWeek == date.dayOfWeek.value }
            val explicitForJob = explicitByJob[job.id].orEmpty()
            val nonTaxablePerShift = (job.employerNonTaxableMealPerShift + job.employerNonTaxableTransportPerShift).coerceAtLeast(0L)

            matchingSlots.forEach { slot ->
                if (isSlotOverriddenByExplicit(slot.startMinute, matchingSlots.size, explicitForJob)) return@forEach
                val dur = rawDurationMinutes(slot.startMinute, slot.endMinute)
                val breakMins = if (slot.autoRecommendBreak) recommendedBreakMinutes(dur) else slot.breakMinutes
                val wage = effectiveJobWage(job, date)
                val virtualRec = WorkRecord(
                    id = "cal_${job.id}_${dateStr}_${slot.startMinute}",
                    jobId = job.id,
                    title = job.name,
                    emoji = job.emoji,
                    kind = JobKind.REGULAR,
                    colorHex = job.colorHex,
                    date = dateStr,
                    startMinute = slot.startMinute,
                    endMinute = slot.endMinute,
                    status = ShiftStatus.NORMAL,
                    payType = job.payType,
                    unitAmount = wage,
                    breakMinutes = breakMins,
                    breakPayType = slot.breakPayType,
                    fixedBreakStartMinute = slot.fixedBreakStartMinute,
                    fixedBreakEndMinute = slot.fixedBreakEndMinute,
                    employerNonTaxableAllowance = nonTaxablePerShift,
                    taxMode = job.taxMode,
                    customTaxRatePercent = job.customTaxRatePercent,
                    dailyWorkerIncludeLocalTax = job.dailyWorkerIncludeLocalTax,
                    insuranceComponents = job.insuranceComponents,
                    allowance = job.allowance,
                    slotStartMinute = slot.startMinute
                )
                val startDt = LocalDateTime.of(date, LocalTime.of(slot.startMinute / 60, slot.startMinute % 60))
                val endDt = startDt.plusMinutes(dur.toLong())
                val isLive = !now.isBefore(startDt) && now.isBefore(endDt)
                val br = calculateShiftFinancials(virtualRec)
                result += CalendarDayScheduleItem(
                    title = job.name,
                    emoji = job.emoji,
                    colorHex = job.colorHex,
                    jobId = job.id,
                    record = virtualRec,
                    scheduleSlot = slot,
                    status = ShiftStatus.NORMAL,
                    isVirtualFuture = endDt.isAfter(now),
                    isCurrentlyLive = isLive,
                    startMinute = slot.startMinute,
                    endMinute = slot.endMinute,
                    estimatedNetPay = br.netPay,
                    paymentStatus = null,
                    isVirtualSchedule = true
                )
            }
        }
        return result.sortedBy { it.startMinute }
    }

    fun evaluateLiveDashboard(
        state: AlbaToraDataState,
        nowEpochMillis: Long
    ): LiveDashboardSnapshot =
        LiveShiftEvaluator.evaluateLiveDashboard(state, nowEpochMillis)

    fun findRecoverableClockedOutShifts(
        state: AlbaToraDataState,
        nowEpochMillis: Long
    ): List<RecoverableShiftCandidate> =
        LiveShiftEvaluator.findRecoverableClockedOutShifts(state, nowEpochMillis)

    /**
     * Format payslip summary text for clipboard export.
     */
    fun buildPayslipText(
        title: String,
        summary: SettlementSummary
    ): String = buildString {
        appendLine("==============================")
        appendLine(" [알바토라] 급여 정산 명세서")
        appendLine(" $title")
        appendLine(" 기간: ${summary.periodStart} ~ ${summary.periodEnd}")
        appendLine("==============================")
        val totalHours = summary.totalWorkMinutes / 60
        val remMins = summary.totalWorkMinutes % 60
        appendLine("• 총 근무: ${summary.shiftCount}건 (${totalHours}시간 ${remMins}분)")
        appendLine("• 기본 급여: ${formatWon(summary.totalBasePay)}")
        if (summary.totalAllowancePay > 0L) {
            appendLine("• 가산 수당(야간/연장/휴일): +${formatWon(summary.totalAllowancePay)}")
        }
        if (summary.totalWeeklyHolidayPay > 0L) {
            appendLine("• 주휴수당: +${formatWon(summary.totalWeeklyHolidayPay)}")
        }
        if (summary.totalSiteBonus > 0L) {
            appendLine("• 현장 지원금/보너스: +${formatWon(summary.totalSiteBonus)}")
        }
        if (summary.totalNonTaxableAllowance > 0L) {
            appendLine("• 비과세 식대/교통비(지급): +${formatWon(summary.totalNonTaxableAllowance)}")
        }
        appendLine("------------------------------")
        appendLine("• 지급 총액(세전): ${formatWon(summary.totalGrossPay)}")
        if (summary.totalTaxAmount > 0L) {
            appendLine("• 세금 공제: -${formatWon(summary.totalTaxAmount)}")
        }
        if (summary.totalAgencyFee > 0L) {
            appendLine("• 플랫폼/인력 수수료: -${formatWon(summary.totalAgencyFee)}")
        }
        if (summary.totalExpenses > 0L) {
            appendLine("• 교통비/식비 지출: -${formatWon(summary.totalExpenses)}")
        }
        if (summary.totalExtraDeduction > 0L) {
            appendLine("• 추가 공제/가불: -${formatWon(summary.totalExtraDeduction)}")
        }
        appendLine("==============================")
        appendLine("▶ 최종 실수령(순수익): ${formatWon(summary.totalNetPay)}")
        if (summary.unpaidAmount > 0L) {
            appendLine("▶ 미수금(입금 대기): ${formatWon(summary.unpaidAmount)} (${summary.unpaidCount}건)")
        }
        appendLine("==============================")
        if (summary.items.isNotEmpty()) {
            appendLine("[상세 근무 내역]")
            summary.items.sortedBy { it.record.date }.forEach { item ->
                val r = item.record
                val b = item.breakdown
                val statusTag = when (r.status) {
                    ShiftStatus.NORMAL -> ""
                    else -> " [${r.status.label}]"
                }
                val payTag = if (r.kind == JobKind.SHORT_TERM || r.paymentStatus == PaymentStatus.UNPAID) {
                    " (${r.paymentStatus.badgeEmoji}${r.paymentStatus.label})"
                } else ""
                appendLine(
                    "- ${r.date} ${formatMinutes(r.startMinute)}~${formatMinutes(r.endMinute)} " +
                        "${r.title}$statusTag: ${formatWon(b.netPay)}$payTag"
                )
            }
        }
    }

    /**
     * Korean retirement severance calculator (근로기준법/퇴직급여보장법: 평균 30일분 일급 * 총 계속근로기간/365).
     * Requires >= 365 days & weekly >= 15h.
     */
    fun calculateSeverancePay(
        monthlyAvgWage: Long,
        workedDays: Long,
        weeklyAvgHours: Double
    ): Triple<Boolean, String, Long> {
        if (workedDays < 365L) {
            return Triple(false, "계속근로기간 1년(365일) 미만으로 법정 퇴직금 대상이 아닙니다.", 0L)
        }
        if (weeklyAvgHours < 15.0) {
            return Triple(false, "4주 평균 주당 소정근로시간 15시간 미만으로 법정 퇴직금 대상이 아닙니다.", 0L)
        }
        val estimatedDailyWage = monthlyAvgWage / 30.0
        val severance = (estimatedDailyWage * 30.0 * (workedDays.toDouble() / 365.0)).roundToLong()
        return Triple(true, "법정 퇴직금 지급 요건 충족 (30일분 평균임금 × 근속연수)", severance)
    }

    fun formatWon(amount: Long): String {
        val sign = if (amount < 0L) "-" else ""
        val abs = kotlin.math.abs(amount)
        return "$sign${String.format(Locale.US, "%,d", abs)}원"
    }

    fun formatWonDecimal(amount: Double): String {
        val sign = if (amount < 0.0) "-" else ""
        val abs = kotlin.math.abs(amount)
        return "$sign${String.format(Locale.US, "%,.1f", abs)}원"
    }

    fun formatDurationKorean(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "${h}시간 ${m}분"
            h > 0 -> "${h}시간"
            else -> "${m}분"
        }
    }
}
