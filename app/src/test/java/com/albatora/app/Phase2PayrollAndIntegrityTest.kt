package com.albatora.app

import com.albatora.app.data.AlbaToraRepository
import com.albatora.app.data.LiveShiftController
import com.albatora.app.domain.DiscrepancyCauseKind
import com.albatora.app.domain.ExportManager
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.domain.SettlementDiscrepancyAnalyzer
import com.albatora.app.domain.ShiftConflictDetector
import com.albatora.app.domain.ShiftTextParser
import com.albatora.app.domain.WeeklyHoursTier
import com.albatora.app.model.*
import com.albatora.app.service.LiveUpdateNotificationHelper
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class Phase2PayrollAndIntegrityTest {

    @Test
    fun partialOvertimeAppliesHalfPremiumOnlyToOvertimeMinutesNotWholeShift() {
        val rec = WorkRecord(
            id = "ot_partial",
            jobId = "j1",
            title = "카페",
            date = "2026-11-10",
            startMinute = 9 * 60,
            endMinute = 15 * 60, // 6h regular
            overtimeMinutes = 60, // +1h overtime
            lateMinutes = 0,
            payType = PayType.HOURLY,
            unitAmount = 10_000L,
            allowance = AllowanceSettings(overtimeAllowanceEnabled = true)
        )
        val br = PayrollCalculator.calculateShiftFinancials(rec)
        // Regular 6h * 10,000 + Overtime 1h * 10,000 = 70,000 basePay; ONLY 1h * 5,000 = 5,000 allowancePay!
        assertEquals(7 * 60, br.paidWorkMinutes)
        assertEquals(60, br.overtimeMinutes)
        assertEquals(70_000L, br.basePay)
        assertEquals(5_000L, br.allowancePay)
        assertEquals(75_000L, br.netPay)
    }

    @Test
    fun lateMinutesDeductFromRegularPayWithoutWrappingAndPreserveWeeklyHoliday() {
        val job = Job(
            id = "j_late",
            name = "편의점",
            kind = JobKind.REGULAR,
            payType = PayType.HOURLY,
            baseAmount = 10_000L,
            weeklyHoliday = WeeklyHolidayRule(enabled = true, excludeOnAbsenceOrEarlyLeave = true)
        )
        val records = listOf(
            WorkRecord(
                id = "d1", jobId = job.id, title = job.name, date = "2026-11-09",
                startMinute = 9 * 60, endMinute = 17 * 60, lateMinutes = 15, unitAmount = 10_000L
            ),
            WorkRecord(
                id = "d2", jobId = job.id, title = job.name, date = "2026-11-10",
                startMinute = 9 * 60, endMinute = 17 * 60, status = ShiftStatus.EARLY_LEAVE, unitAmount = 10_000L
            )
        )
        val br1 = PayrollCalculator.calculateShiftFinancials(records[0])
        assertEquals(465, br1.paidWorkMinutes)
        assertEquals(77_500L, br1.basePay)

        // EARLY_LEAVE must preserve weekly holiday pay (total 465 + 480 = 945m >= 900m)
        val wh = PayrollCalculator.calculateWeeklyHolidaySummaries(job, records).single()
        assertTrue(wh.eligible)
        assertFalse(wh.excludedByAbsenceOrEarlyLeave)
        assertEquals(945, wh.paidRegularMinutes)
        assertTrue(wh.weeklyHolidayPay > 0L)
    }

    @Test
    fun absentShiftZeroesExpensesAndNeverProducesNegativeNetPay() {
        val absent = WorkRecord(
            id = "abs_1",
            title = "물류",
            date = "2026-11-10",
            startMinute = 9 * 60,
            endMinute = 18 * 60,
            status = ShiftStatus.ABSENT,
            payType = PayType.DAILY,
            unitAmount = 150_000L,
            transportExpense = 5_000L,
            mealExpense = 10_000L,
            extraDeduction = 3_000L,
            employerNonTaxableAllowance = 8_000L
        )
        val br = PayrollCalculator.calculateShiftFinancials(absent)
        assertEquals(0L, br.netPay)
        assertEquals(0L, br.transportExpense)
        assertEquals(0L, br.mealExpense)
        assertEquals(0L, br.extraDeduction)
        assertEquals(0L, br.nonTaxableAllowance)
    }

    @Test
    fun dailyWorkerSmallTaxExemptionAndSameDayAggregation() {
        assertEquals(0L, PayrollCalculator.computeTaxAmount(187_000L, TaxMode.DAILY_WORKER, 0.0, true))
        assertTrue(PayrollCalculator.computeTaxAmount(188_000L, TaxMode.DAILY_WORKER, 0.0, true) > 0L)

        // Two same-day 120,000원 shifts for the same job: each alone is exempt (<= 150k),
        // combined = 240,000원 -> excess 90,000원 * 0.0297 = 2,673원!
        val r1 = WorkRecord(
            id = "dw1", jobId = "j_dw", title = "현장", date = "2026-11-15",
            startMinute = 8 * 60, endMinute = 12 * 60, payType = PayType.DAILY,
            unitAmount = 120_000L, taxMode = TaxMode.DAILY_WORKER, dailyWorkerIncludeLocalTax = true
        )
        val r2 = r1.copy(id = "dw2", startMinute = 13 * 60, endMinute = 17 * 60)
        val summary = PayrollCalculator.calculateSettlementSummary(
            state = AlbaToraDataState(records = listOf(r1, r2)),
            fromDate = LocalDate.of(2026, 11, 15),
            toDate = LocalDate.of(2026, 11, 15)
        )
        assertEquals(240_000L, summary.totalGrossPay)
        assertEquals(2_673L, summary.totalTaxAmount)
        assertEquals(237_327L, summary.totalNetPay)
    }

    @Test
    fun forceHolidayPayOverridesDisabledHolidayAllowanceAndMultiSlotKeysStayIndependent() {
        val rec = WorkRecord(
            id = "fh1",
            title = "특근",
            date = "2026-11-10", // weekday
            startMinute = 9 * 60,
            endMinute = 13 * 60, // 4h
            payType = PayType.HOURLY,
            unitAmount = 10_000L,
            allowance = AllowanceSettings(holidayAllowanceEnabled = false),
            forceHolidayPay = true
        )
        val br = PayrollCalculator.calculateShiftFinancials(rec)
        assertEquals(240, br.holidayMinutes)
        assertEquals(20_000L, br.allowancePay)
        assertEquals(60_000L, br.netPay)

        // Multi-slot same-day separation: overriding morning slot must keep evening virtual slot intact.
        val job = Job(
            id = "j_split",
            name = "분할근무",
            kind = JobKind.REGULAR,
            payType = PayType.HOURLY,
            baseAmount = 10_000L,
            scheduleStartDate = "2026-11-01",
            schedules = listOf(
                ScheduleSlot(dayOfWeek = 1, startMinute = 9 * 60, endMinute = 12 * 60),
                ScheduleSlot(dayOfWeek = 1, startMinute = 17 * 60, endMinute = 21 * 60)
            )
        )
        val morningOverride = WorkRecord(
            id = "rec_morn",
            jobId = job.id,
            title = job.name,
            date = "2026-11-16", // Monday
            startMinute = 9 * 60,
            endMinute = 12 * 60,
            overtimeMinutes = 30,
            slotStartMinute = 9 * 60,
            isScheduledOverride = true
        )
        val cal = PayrollCalculator.resolveCalendarDayItems(
            state = AlbaToraDataState(jobs = listOf(job), records = listOf(morningOverride)),
            date = LocalDate.of(2026, 11, 16),
            now = LocalDateTime.of(2026, 11, 16, 22, 0)
        )
        assertEquals(2, cal.size)
        assertFalse(cal[0].isVirtualSchedule)
        assertTrue(cal[1].isVirtualSchedule)
        assertEquals(17 * 60, cal[1].startMinute)
    }

    @Test
    fun insuranceComponentsAndNonTaxableAllowanceCalculateAccurately() {
        val full = FourMajorInsuranceSelection()
        assertEquals(0.0972, full.effectiveRate(), 0.00001)
        val empOnly = FourMajorInsuranceSelection(
            nationalPension = false,
            healthInsurance = false,
            longTermCare = true, // ignored when healthInsurance = false
            employmentInsurance = true
        )
        assertEquals(0.009, empOnly.effectiveRate(), 0.00001)

        val rec = WorkRecord(
            id = "nt1",
            title = "사무",
            date = "2026-11-10",
            startMinute = 9 * 60,
            endMinute = 17 * 60,
            payType = PayType.DAILY,
            unitAmount = 100_000L,
            employerNonTaxableAllowance = 10_000L,
            taxMode = TaxMode.INSURANCE_4,
            insuranceComponents = empOnly
        )
        val br = PayrollCalculator.calculateShiftFinancials(rec)
        // Tax only applies to taxable 100,000 * 0.9% = 900원; non-taxable 10,000원 is added untouched!
        assertEquals(100_000L, br.grossPay)
        assertEquals(900L, br.taxAmount)
        assertEquals(10_000L, br.nonTaxableAllowance)
        assertEquals(109_100L, br.netPay)
    }

    @Test
    fun discrepancyAnalyzerDiagnosesMissingWeeklyHolidayAndTaxMismatch() {
        val job = Job(
            id = "j_d",
            name = "카페",
            kind = JobKind.REGULAR,
            payType = PayType.HOURLY,
            baseAmount = 10_000L,
            taxMode = TaxMode.FREELANCE_3_3,
            weeklyHoliday = WeeklyHolidayRule(enabled = true)
        )
        val summary = PayrollCalculator.calculateSettlementSummary(
            state = AlbaToraDataState(
                jobs = listOf(job),
                records = (9..13).map { day ->
                    WorkRecord(
                        id = "d$day", jobId = job.id, title = job.name,
                        date = "2026-11-%02d".format(day),
                        startMinute = 9 * 60, endMinute = 14 * 60, // 5h * 5 = 25h
                        unitAmount = 10_000L, taxMode = TaxMode.FREELANCE_3_3
                    )
                }
            ),
            fromDate = LocalDate.of(2026, 11, 1),
            toDate = LocalDate.of(2026, 11, 30)
        )
        // Missing weekly holiday (50,000 gross, ~48,350 net)
        val report = SettlementDiscrepancyAnalyzer.analyze(
            title = "카페",
            expectedSummary = summary,
            actualDepositedWon = summary.totalNetPay - 48_350L,
            job = job
        )
        assertTrue(report.causes.any { it.kind == DiscrepancyCauseKind.MISSING_WEEKLY_HOLIDAY })
    }

    @Test
    fun backupMergeIncludesActualSettlementsAndIgnoresLegacyAppLanguageKey() {
        val legacyJson = """{"settings":{"onboardingCompleted":true,"appLanguage":"en"}}"""
        val decoded = Json { ignoreUnknownKeys = true }.decodeFromString<AlbaToraDataState>(legacyJson)
        assertTrue(decoded.settings.onboardingCompleted)

        val s1 = ActualSettlementRecord("s1", "j1", "2026-10-01", "2026-10-31", 500_000L, 480_000L, "2026-11-10")
        val s2 = ActualSettlementRecord("s2", "j1", "2026-11-01", "2026-11-30", 520_000L, 520_000L, "2026-12-10")
        val merged = AlbaToraRepository.mergeStates(
            current = AlbaToraDataState(actualSettlements = listOf(s1)),
            imported = AlbaToraDataState(actualSettlements = listOf(s1.copy(actualDepositedWon = 500_000L), s2))
        )
        assertEquals(2, merged.actualSettlements.size)
        assertEquals(500_000L, merged.actualSettlements.first { it.id == "s1" }.actualDepositedWon)
    }

    @Test
    fun shiftTextParserHandles2400RoundingAndDecToJanRollover() {
        val decToday = LocalDate.of(2026, 12, 28)
        val parsed = ShiftTextParser.parse("1/2 야간 18:00~24:00 1.15만원 #야간", decToday)
        assertEquals(LocalDate.of(2027, 1, 2), parsed.date)
        assertEquals(18 * 60, parsed.startMinute)
        assertEquals(24 * 60, parsed.endMinute)
        assertEquals(11_500L, parsed.amount)
    }

    @Test
    fun liveShiftControllerPreservesPaidBreakAndAvoids24hWraparound() {
        val zone = ZoneId.of("Asia/Seoul")
        val startMs = LocalDateTime.of(2026, 11, 10, 9, 0).atZone(zone).toInstant().toEpochMilli()
        val endMs = startMs + 25L * 3_600_000L // 25 hours
        val sw = ActiveStopwatchSession(
            id = "sw_long",
            title = "장기근무",
            payType = PayType.HOURLY,
            unitAmount = 10_000L,
            startEpochMillis = startMs,
            accumulatedManualPauseMillis = 30L * 60_000L,
            unpaidBreakMinutes = 60,
            breakPayType = BreakPayType.PAID
        )
        val rec = LiveShiftController.buildStopwatchClockOutRecord(sw, endMs, zone, "r_long")
        assertEquals(BreakPayType.PAID, rec.breakPayType)
        assertEquals(60, rec.breakMinutes)
        assertEquals(30, rec.manualPauseMinutes)
        assertEquals(25 * 60, PayrollCalculator.rawDurationMinutes(rec.startMinute, rec.endMinute) + rec.overtimeMinutes)
    }

    @Test
    fun promotedChipDoesNotChopPausedOneMillionWonMidUnit() {
        assertEquals("휴게100만", LiveUpdateNotificationHelper.formatPromotedChipText(1_000_000.0, true))
        assertEquals("100.0만원", LiveUpdateNotificationHelper.formatPromotedChipText(1_000_000.0, false))
    }

    @Test
    fun conflictDetectorCatchesOvernightOverlapAndClassifies52h() {
        val state = AlbaToraDataState(
            jobs = listOf(
                Job(
                    id = "j1", name = "야간",
                    schedules = listOf(ScheduleSlot(dayOfWeek = 1, startMinute = 22 * 60, endMinute = 6 * 60))
                )
            )
        )
        val candidate = Job(
            id = "j2", name = "새벽",
            schedules = listOf(ScheduleSlot(dayOfWeek = 2, startMinute = 5 * 60, endMinute = 10 * 60))
        )
        val conflicts = ShiftConflictDetector.findConflictsForJob(state, candidate)
        assertEquals(1, conflicts.size)
        assertEquals(60, conflicts.first().overlapMinutes)
        assertEquals(WeeklyHoursTier.OVER_52, ShiftConflictDetector.classifyWeeklyHours(53 * 60))
        assertEquals(WeeklyHoursTier.OVERTIME_40_52, ShiftConflictDetector.classifyWeeklyHours(45 * 60))
    }

    @Test
    fun csvIncludesWeeklyHolidayTaxForConsistencyWithSettlementSummary() {
        val job = Job(id = "j_csv", name = "카페", taxMode = TaxMode.FREELANCE_3_3)
        val wh = com.albatora.app.domain.WeeklyHolidaySummary(
            weekStartDate = LocalDate.of(2026, 11, 9),
            weekEndDate = LocalDate.of(2026, 11, 15),
            paidRegularMinutes = 20 * 60,
            eligible = true,
            excludedByAbsenceOrEarlyLeave = false,
            weeklyHolidayPay = 40_000L,
            jobId = job.id
        )
        val csv = ExportManager.buildCsvContent(emptyList(), includeBom = false, weeklyHolidaySummary = listOf(wh), jobs = listOf(job))
        // 40,000 * 3.3% = 1,320 tax -> 38,680 net
        assertTrue(csv.contains(",1320,0,0,0,38680,정산포함,"))
    }
}
