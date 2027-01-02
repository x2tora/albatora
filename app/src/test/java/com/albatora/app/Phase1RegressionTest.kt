package com.albatora.app

import com.albatora.app.data.AlbaToraStateHolder
import com.albatora.app.domain.AnalyticsCalculator
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.round

class Phase1RegressionTest {

    @Test
    fun insurance4Uses2026StatutoryRate() {
        assertEquals(97_200L, PayrollCalculator.computeTaxAmount(1_000_000L, TaxMode.INSURANCE_4, 0.0, true))
        assertTrue(TaxMode.INSURANCE_4.label.contains("9.72%"))
    }

    @Test
    fun constitutionDayHolidayAppliesFrom2026OnwardOnly() {
        assertFalse(PayrollCalculator.isKoreanPublicHoliday(LocalDate.of(2025, 7, 17)))
        assertTrue(PayrollCalculator.isKoreanPublicHoliday(LocalDate.of(2026, 7, 17)))
        assertTrue(PayrollCalculator.isKoreanPublicHoliday(LocalDate.of(2027, 7, 17)))
    }

    @Test
    fun rawDurationMinutesReturnsZeroWhenStartEqualsEnd() {
        assertEquals(0, PayrollCalculator.rawDurationMinutes(540, 540))
        assertEquals(60, PayrollCalculator.rawDurationMinutes(540, 600))
        assertEquals(480, PayrollCalculator.rawDurationMinutes(22 * 60, 6 * 60))
    }

    @Test
    fun pausedStopwatchClockOutDoesNotDoubleDeductPauseAndPreservesExtraDeduction() {
        val zone = ZoneId.systemDefault()
        val startMs = LocalDateTime.of(2026, 11, 13, 9, 0).atZone(zone).toInstant().toEpochMilli()
        val pauseAtMs = LocalDateTime.of(2026, 11, 13, 12, 0).atZone(zone).toInstant().toEpochMilli()
        val clockOutMs = LocalDateTime.of(2026, 11, 13, 13, 0).atZone(zone).toInstant().toEpochMilli()

        val sw = ActiveStopwatchSession(
            id = "sw_paused",
            title = "카페 대타",
            kind = JobKind.SHORT_TERM,
            payType = PayType.HOURLY,
            unitAmount = 10_000L,
            startEpochMillis = startMs,
            isPaused = true,
            pausedAtEpochMillis = pauseAtMs,
            accumulatedManualPauseMillis = 15L * 60_000L,
            unpaidBreakMinutes = 10,
            breakPayType = BreakPayType.UNPAID,
            fixedBreakStartMinute = 11 * 60,
            fixedBreakEndMinute = 11 * 60 + 10,
            extraDeduction = 3_500L
        )
        val rec = AlbaToraStateHolder.buildStopwatchClockOutRecord(sw, clockOutMs, zone, recordId = "rec_test")
        // Clamped end is 12:00 (not 13:00), and only the 15m prior pause + 10m unpaidBreak are stored (NOT +60m!).
        assertEquals(12 * 60, rec.endMinute)
        assertEquals(25, rec.breakMinutes)
        assertEquals(3_500L, rec.extraDeduction)
        assertEquals(11 * 60, rec.fixedBreakStartMinute)
        assertEquals(11 * 60 + 10, rec.fixedBreakEndMinute)
    }

    @Test
    fun scheduledClockOutRespectsPauseSlotBreakAndGraceWindowForEarlyLeave() {
        val zone = ZoneId.systemDefault()
        val job = Job(
            id = "job_reg",
            name = "편의점",
            kind = JobKind.REGULAR,
            payType = PayType.HOURLY,
            baseAmount = 10_320L,
            schedules = listOf(
                ScheduleSlot(
                    dayOfWeek = 5, // Friday
                    startMinute = 9 * 60,
                    endMinute = 15 * 60,
                    autoRecommendBreak = false,
                    breakMinutes = 30,
                    breakPayType = BreakPayType.UNPAID,
                    fixedBreakStartMinute = 12 * 60,
                    fixedBreakEndMinute = 12 * 60 + 30
                )
            )
        )
        val startMs = LocalDateTime.of(2026, 11, 13, 9, 0).atZone(zone).toInstant().toEpochMilli()
        val fiveMinEarlyMs = LocalDateTime.of(2026, 11, 13, 14, 55).atZone(zone).toInstant().toEpochMilli()
        val twentyMinEarlyMs = LocalDateTime.of(2026, 11, 13, 14, 40).atZone(zone).toInstant().toEpochMilli()
        val pausedAtMs = LocalDateTime.of(2026, 11, 13, 14, 50).atZone(zone).toInstant().toEpochMilli()

        val normalRec = AlbaToraStateHolder.buildScheduledClockOutRecord(job, startMs, null, fiveMinEarlyMs, zone, "r1")
        assertEquals(ShiftStatus.NORMAL, normalRec.status)
        assertEquals(30, normalRec.breakMinutes)
        assertEquals(12 * 60, normalRec.fixedBreakStartMinute)
        assertEquals(12 * 60 + 30, normalRec.fixedBreakEndMinute)

        val earlyRec = AlbaToraStateHolder.buildScheduledClockOutRecord(job, startMs, null, twentyMinEarlyMs, zone, "r2")
        assertEquals(ShiftStatus.EARLY_LEAVE, earlyRec.status)

        val pausedRt = ScheduledShiftRuntime(
            key = "job_reg_$startMs",
            jobId = "job_reg",
            isManualPaused = true,
            manualPausedAtEpochMillis = pausedAtMs,
            accumulatedManualPauseMillis = 10L * 60_000L
        )
        val pausedRec = AlbaToraStateHolder.buildScheduledClockOutRecord(job, startMs, pausedRt, fiveMinEarlyMs, zone, "r3")
        assertEquals(14 * 60 + 50, pausedRec.endMinute)
        assertEquals(40, pausedRec.breakMinutes) // 30 slot + 10 prior manual pause (no +5m double deduction)
        assertEquals(ShiftStatus.NORMAL, pausedRec.status) // 10 min before 15:00 < 15 min threshold
    }

    @Test
    fun stampTemplatePreservesExtraDeductionAndTotalsReconcile() {
        val tpl = ShortTermTemplate(
            id = "tpl_1",
            name = "물류",
            startMinute = 9 * 60,
            endMinute = 18 * 60,
            payType = PayType.DAILY,
            unitAmount = 150_000L,
            transportExpense = 5_000L,
            extraDeduction = 7_000L,
            taxMode = TaxMode.NONE
        )
        val rec = AlbaToraStateHolder.stampTemplateRecord(tpl, LocalDate.of(2026, 11, 10), "r_tpl")
        assertEquals(7_000L, rec.extraDeduction)

        val state = AlbaToraDataState(records = listOf(rec))
        val summary = PayrollCalculator.calculateSettlementSummary(
            state = state,
            fromDate = LocalDate.of(2026, 11, 1),
            toDate = LocalDate.of(2026, 11, 30)
        )
        assertEquals(7_000L, summary.totalExtraDeduction)
        assertEquals(
            summary.totalNetPay,
            summary.totalGrossPay - summary.totalTaxAmount - summary.totalAgencyFee - summary.totalExpenses - summary.totalExtraDeduction
        )

        val analytics = AnalyticsCalculator.evaluate(state, YearMonth.of(2026, 11), monthCount = 1)
        assertEquals(7_000L, analytics.payBreakdown.extraDeductions)
    }

    @Test
    fun liveShiftWalksRealWorkIntervalsForNightAllowanceAndAppliesUnpaidBreakWithoutPlannedEnd() {
        val zone = ZoneId.systemDefault()
        // Start 21:00, pause 21:30..22:00 (30m), evaluate at 22:30 -> 30m regular + 30m night (1.5x)!
        val startMs = LocalDateTime.of(2026, 11, 13, 21, 0).atZone(zone).toInstant().toEpochMilli()
        val pauseStartMs = LocalDateTime.of(2026, 11, 13, 21, 30).atZone(zone).toInstant().toEpochMilli()
        val pauseEndMs = LocalDateTime.of(2026, 11, 13, 22, 0).atZone(zone).toInstant().toEpochMilli()
        val nowMs = LocalDateTime.of(2026, 11, 13, 22, 30).atZone(zone).toInstant().toEpochMilli()

        val state = AlbaToraDataState(
            activeStopwatches = listOf(
                ActiveStopwatchSession(
                    id = "sw_night",
                    title = "야간",
                    payType = PayType.HOURLY,
                    unitAmount = 10_000L,
                    startEpochMillis = startMs,
                    accumulatedManualPauseMillis = 30L * 60_000L,
                    pauseIntervals = listOf(PauseInterval(pauseStartMs, pauseEndMs)),
                    allowance = AllowanceSettings(nightAllowanceEnabled = true)
                ),
                ActiveStopwatchSession(
                    id = "sw_break",
                    title = "무급휴게",
                    payType = PayType.HOURLY,
                    unitAmount = 10_000L,
                    startEpochMillis = startMs,
                    plannedEndEpochMillis = null,
                    unpaidBreakMinutes = 30,
                    breakPayType = BreakPayType.UNPAID
                )
            )
        )
        val live = PayrollCalculator.evaluateLiveDashboard(state, nowMs)
        val nightSnap = live.activeShifts.first { it.stopwatchId == "sw_night" }
        // 0.5h * 10,000 + 0.5h * 15,000 = 12,500원
        assertEquals(12_500.0, nightSnap.liveEarnedWon, 5.0)

        val breakSnap = live.activeShifts.first { it.stopwatchId == "sw_break" }
        // 90m elapsed - 30m unpaid break = 60m paid -> 10,000원
        assertEquals(10_000.0, breakSnap.liveEarnedWon, 5.0)
    }

    @Test
    fun scheduleStartDateBlankFallsBackToEarliestRecordOrToday() {
        val today = LocalDate.of(2026, 11, 20)
        val job = Job(id = "j1", name = "카페", scheduleStartDate = "")
        val records = listOf(
            WorkRecord(id = "r1", jobId = "j1", title = "카페", date = "2026-11-12", startMinute = 540, endMinute = 900),
            WorkRecord(id = "r2", jobId = "j1", title = "카페", date = "2026-11-05", startMinute = 540, endMinute = 900)
        )
        assertEquals(LocalDate.of(2026, 11, 5), PayrollCalculator.resolveScheduleStartGate(job, records, today))
        assertEquals(today, PayrollCalculator.resolveScheduleStartGate(job, emptyList(), today))
    }

    @Test
    fun severanceTwelveMonthsUses365DaysAndIsEligible() {
        val workedDays = round(12 * 365.0 / 12.0).toLong()
        assertEquals(365L, workedDays)
        val (eligible, _, amount) = PayrollCalculator.calculateSeverancePay(
            monthlyAvgWage = 1_800_000L,
            workedDays = workedDays,
            weeklyAvgHours = 30.0
        )
        assertTrue(eligible)
        assertEquals(1_800_000L, amount)
    }

    @Test
    fun multiSlotSameDayVirtualIdsAreUniqueAndMarkedVirtual() {
        val date = LocalDate.of(2026, 11, 16) // Monday = 1
        val job = Job(
            id = "j_multi",
            name = "split",
            kind = JobKind.REGULAR,
            payType = PayType.HOURLY,
            baseAmount = 10_320L,
            scheduleStartDate = "2026-11-01",
            schedules = listOf(
                ScheduleSlot(dayOfWeek = 1, startMinute = 9 * 60, endMinute = 12 * 60),
                ScheduleSlot(dayOfWeek = 1, startMinute = 17 * 60, endMinute = 21 * 60)
            )
        )
        val state = AlbaToraDataState(jobs = listOf(job))
        val afterDay = LocalDateTime.of(2026, 11, 17, 0, 0)

        val calItems = PayrollCalculator.resolveCalendarDayItems(state, date, afterDay)
        assertEquals(2, calItems.size)
        assertTrue(calItems.all { it.isVirtualSchedule })
        assertNotEquals(calItems[0].record!!.id, calItems[1].record!!.id)
        assertEquals("cal_j_multi_2026-11-16_540", calItems[0].record!!.id)
        assertEquals("cal_j_multi_2026-11-16_1020", calItems[1].record!!.id)

        val earned = PayrollCalculator.resolveEarnedRecords(state, date, date, afterDay)
        assertEquals(2, earned.size)
        assertNotEquals(earned[0].record.id, earned[1].record.id)
    }

    @Test
    fun weeklyHolidayHandlesFixedBreakOvertimeRegularMinutesCrossMonthDailyWorkerTaxAndAnalyticsShares() {
        val job = Job(
            id = "j_wh",
            name = "일용시급",
            kind = JobKind.REGULAR,
            payType = PayType.HOURLY,
            baseAmount = 10_000L,
            taxMode = TaxMode.DAILY_WORKER,
            dailyWorkerIncludeLocalTax = true,
            weeklyHoliday = WeeklyHolidayRule(enabled = true, excludeOnAbsenceOrEarlyLeave = true)
        )
        // Cross-month week: Mon 2026-11-30 (8h, 1h fixed unpaid -> 7h) + Tue 2026-12-01 (9h, 1h fixed unpaid -> 8h) = 15h
        // Plus Wed 2026-12-02 shift with 5h regular + 2h overtimeMinutes -> regular 5h COUNTS (total 20h), extra 2h OT excluded!
        val rMon = WorkRecord(
            id = "m", jobId = "j_wh", title = "일용시급", date = "2026-11-30",
            startMinute = 9 * 60, endMinute = 17 * 60, breakMinutes = 0,
            breakPayType = BreakPayType.UNPAID, fixedBreakStartMinute = 12 * 60, fixedBreakEndMinute = 13 * 60,
            unitAmount = 10_000L, taxMode = TaxMode.DAILY_WORKER
        )
        val rTue = WorkRecord(
            id = "t", jobId = "j_wh", title = "일용시급", date = "2026-12-01",
            startMinute = 9 * 60, endMinute = 18 * 60, breakMinutes = 0,
            breakPayType = BreakPayType.UNPAID, fixedBreakStartMinute = 12 * 60, fixedBreakEndMinute = 13 * 60,
            unitAmount = 10_000L, taxMode = TaxMode.DAILY_WORKER
        )
        val rOt = WorkRecord(
            id = "ot", jobId = "j_wh", title = "일용시급", date = "2026-12-02",
            startMinute = 9 * 60, endMinute = 14 * 60, overtimeMinutes = 120, status = ShiftStatus.OVERTIME,
            unitAmount = 10_000L, taxMode = TaxMode.DAILY_WORKER
        )
        val state = AlbaToraDataState(jobs = listOf(job), records = listOf(rMon, rTue, rOt))

        val novSummary = PayrollCalculator.calculateSettlementSummary(
            state, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)
        )
        assertEquals(0L, novSummary.totalWeeklyHolidayPay)

        val decSummary = PayrollCalculator.calculateSettlementSummary(
            state, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)
        )
        // 20h regular (7h + 8h + 5h; extra 2h overtimeMinutes excluded) -> (20/40) * 8 * 10,000 = 40,000원
        assertEquals(40_000L, decSummary.totalWeeklyHolidayPay)
        // DAILY_WORKER tax on weekly holiday pay = 40,000 * 0.0297 = 1,188원 (no second 150k exemption!)
        assertEquals(1_188L, decSummary.totalTaxAmount)

        val analytics = AnalyticsCalculator.evaluate(state, YearMonth.of(2026, 12), monthCount = 1)
        assertEquals(1, analytics.workplaceShares.size)
        // Workplace share netPay must equal totalNetWon (includes weekly holiday pay minus tax)
        assertEquals(analytics.totalNetWon, analytics.workplaceShares.first().netPay)
    }
}
