package com.albatora.app.domain

import com.albatora.app.model.Job
import com.albatora.app.model.PayType
import com.albatora.app.model.ShiftStatus
import com.albatora.app.model.WorkRecord
import java.time.DayOfWeek
import java.time.temporal.WeekFields
import kotlin.math.roundToLong

object WeeklyHolidayCalculator {

    fun calculateWeeklyHolidaySummaries(
        job: Job,
        recordsForJob: List<WorkRecord>
    ): List<WeeklyHolidaySummary> {
        if (job.payType != PayType.HOURLY || !job.weeklyHoliday.enabled || recordsForJob.isEmpty()) {
            return emptyList()
        }
        val weekFields = WeekFields.ISO
        val grouped = recordsForJob.groupBy { rec ->
            val d = PayrollCalculator.parseDate(rec.date)
            d.get(weekFields.weekBasedYear()) to d.get(weekFields.weekOfWeekBasedYear())
        }
        return grouped.entries.sortedBy { it.key.first * 100 + it.key.second }.map { (_, weekRecords) ->
            val firstDate = weekRecords.minOf { PayrollCalculator.parseDate(it.date) }
            val weekStart = firstDate.with(DayOfWeek.MONDAY)
            val weekEnd = weekStart.plusDays(6)
            val hasAbsOrEarly = weekRecords.any {
                it.status == ShiftStatus.ABSENT || it.status == ShiftStatus.EARLY_LEAVE
            }
            val totalPaidMinutes = weekRecords.sumOf { rec ->
                when (rec.status) {
                    ShiftStatus.ABSENT, ShiftStatus.OVERTIME -> 0
                    else -> PayrollCalculator.calculateShiftFinancials(rec).paidWorkMinutes
                }
            }
            val excludedByRule = job.weeklyHoliday.excludeOnAbsenceOrEarlyLeave && hasAbsOrEarly
            val meetsHours = totalPaidMinutes >= 15 * 60 || (job.weeklyHoliday.forceIncludeUnder15h && totalPaidMinutes > 0)
            val eligible = !excludedByRule && meetsHours
            val cappedHours = (totalPaidMinutes.coerceAtMost(40 * 60)) / 60.0
            val avgWage = PayrollCalculator.effectiveJobWage(job, weekEnd)
            val weeklyHolidayPay = if (eligible) {
                ((cappedHours / 40.0) * 8.0 * avgWage).roundToLong()
            } else {
                0L
            }
            WeeklyHolidaySummary(
                weekStartDate = weekStart,
                weekEndDate = weekEnd,
                paidRegularMinutes = totalPaidMinutes,
                eligible = eligible,
                excludedByAbsenceOrEarlyLeave = excludedByRule,
                weeklyHolidayPay = weeklyHolidayPay,
                jobId = job.id
            )
        }
    }
}
