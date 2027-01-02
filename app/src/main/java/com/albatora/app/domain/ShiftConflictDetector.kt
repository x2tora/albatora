package com.albatora.app.domain

import androidx.compose.runtime.Immutable
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.Job
import com.albatora.app.model.ScheduleSlot
import com.albatora.app.model.ShiftStatus
import com.albatora.app.model.WorkRecord
import java.time.LocalDate

enum class WeeklyHoursTier(val label: String) {
    UNDER_15("15시간 미만"),
    ELIGIBLE_15_40("주휴 대상 (15~40h)"),
    OVERTIME_40_52("연장 주의 (40~52h)"),
    OVER_52("법정 한도 초과 (52h+)")
}

@Immutable
data class ShiftOverlapConflict(
    val otherTitle: String,
    val otherDateOrDay: String,
    val otherTimeRange: String,
    val overlapMinutes: Int
)

object ShiftConflictDetector {

    fun classifyWeeklyHours(totalPaidMinutes: Int): WeeklyHoursTier = when {
        totalPaidMinutes > 52 * 60 -> WeeklyHoursTier.OVER_52
        totalPaidMinutes > 40 * 60 -> WeeklyHoursTier.OVERTIME_40_52
        totalPaidMinutes >= 15 * 60 -> WeeklyHoursTier.ELIGIBLE_15_40
        else -> WeeklyHoursTier.UNDER_15
    }

    /**
     * Checks overlap between two (startMinute, endMinute) windows on the same day or across midnight.
     * Returns overlapping minutes (> 0 when conflicting).
     */
    fun overlapMinutes(
        startA: Int,
        durationA: Int,
        startB: Int,
        durationB: Int
    ): Int {
        if (durationA <= 0 || durationB <= 0) return 0
        val aEnd = startA + durationA
        val bEnd = startB + durationB
        val direct = minOf(aEnd, bEnd) - maxOf(startA, startB)
        if (direct > 0) return direct
        return 0
    }

    fun findConflictsForJob(
        state: AlbaToraDataState,
        candidate: Job
    ): List<ShiftOverlapConflict> {
        if (candidate.isArchived || candidate.schedules.isEmpty()) return emptyList()
        val others = state.jobs.filter { !it.isArchived && it.id != candidate.id && it.schedules.isNotEmpty() }
        val dayNames = mapOf(1 to "월", 2 to "화", 3 to "수", 4 to "목", 5 to "금", 6 to "토", 7 to "일")
        val conflicts = mutableListOf<ShiftOverlapConflict>()

        for (slot in candidate.schedules) {
            val durA = PayrollCalculator.rawDurationMinutes(slot.startMinute, slot.endMinute)
            for (other in others) {
                for (otherSlot in other.schedules) {
                    val durB = PayrollCalculator.rawDurationMinutes(otherSlot.startMinute, otherSlot.endMinute)
                    val ov = weeklySlotOverlapMinutes(slot, durA, otherSlot, durB)
                    if (ov > 0) {
                        conflicts += ShiftOverlapConflict(
                            otherTitle = other.name,
                            otherDateOrDay = "매주 ${dayNames[otherSlot.dayOfWeek] ?: otherSlot.dayOfWeek}요일",
                            otherTimeRange = "${PayrollCalculator.formatMinutes(otherSlot.startMinute)}~${PayrollCalculator.formatMinutes(otherSlot.endMinute)}",
                            overlapMinutes = ov
                        )
                    }
                }
            }
        }
        return conflicts.distinctBy { Triple(it.otherTitle, it.otherDateOrDay, it.otherTimeRange) }
    }

    private fun weeklySlotOverlapMinutes(
        slotA: ScheduleSlot,
        durA: Int,
        slotB: ScheduleSlot,
        durB: Int
    ): Int {
        val aStartWeek = (slotA.dayOfWeek - 1) * 1440 + slotA.startMinute
        val bStartWeek = (slotB.dayOfWeek - 1) * 1440 + slotB.startMinute
        val weekLen = 7 * 1440
        var best = 0
        for (shift in intArrayOf(-weekLen, 0, weekLen)) {
            val ov = overlapMinutes(aStartWeek, durA, bStartWeek + shift, durB)
            if (ov > best) best = ov
        }
        return best
    }

    fun findConflictsForRecord(
        state: AlbaToraDataState,
        candidate: WorkRecord
    ): List<ShiftOverlapConflict> {
        if (candidate.status == ShiftStatus.ABSENT) return emptyList()
        val date = PayrollCalculator.parseDate(candidate.date)
        val candDur = PayrollCalculator.rawDurationMinutes(candidate.startMinute, candidate.endMinute) +
            candidate.overtimeMinutes.coerceAtLeast(0)
        val candStart = candidate.startMinute + candidate.lateMinutes.coerceAtLeast(0)
        val conflicts = mutableListOf<ShiftOverlapConflict>()

        val checkDates = listOf(date.minusDays(1), date, date.plusDays(1))
        for (d in checkDates) {
            val dayOffset = java.time.temporal.ChronoUnit.DAYS.between(date, d).toInt() * 1440
            val items = PayrollCalculator.resolveCalendarDayItems(state, d)
            for (item in items) {
                if (item.status == ShiftStatus.ABSENT) continue
                val rec = item.record
                if (rec != null && rec.id == candidate.id) continue
                // Skip the virtual slot that this override record belongs to
                if (candidate.jobId != null && item.jobId == candidate.jobId && d == date &&
                    (candidate.slotStartMinute == item.startMinute || (candidate.slotStartMinute == null && candidate.startMinute == item.startMinute))
                ) {
                    continue
                }
                val itemDur = PayrollCalculator.rawDurationMinutes(item.startMinute, item.endMinute) +
                    (rec?.overtimeMinutes?.coerceAtLeast(0) ?: 0)
                val itemStart = dayOffset + item.startMinute + (rec?.lateMinutes?.coerceAtLeast(0) ?: 0)
                val ov = overlapMinutes(candStart, candDur, itemStart, itemDur)
                if (ov > 0) {
                    conflicts += ShiftOverlapConflict(
                        otherTitle = item.title,
                        otherDateOrDay = PayrollCalculator.formatDate(d),
                        otherTimeRange = "${PayrollCalculator.formatMinutes(item.startMinute)}~${PayrollCalculator.formatMinutes(item.endMinute)}",
                        overlapMinutes = ov
                    )
                }
            }
        }
        return conflicts.distinctBy { Triple(it.otherTitle, it.otherDateOrDay, it.otherTimeRange) }
    }

    fun totalWeeklyPaidMinutesAcrossJobs(
        state: AlbaToraDataState,
        date: LocalDate
    ): Int {
        val weekStart = date.with(java.time.DayOfWeek.MONDAY)
        return (0..6).sumOf { offset ->
            val d = weekStart.plusDays(offset.toLong())
            PayrollCalculator.resolveCalendarDayItems(state, d)
                .filter { it.status != ShiftStatus.ABSENT }
                .sumOf { item ->
                    item.record?.let { PayrollCalculator.calculateShiftFinancials(it).paidWorkMinutes }
                        ?: PayrollCalculator.rawDurationMinutes(item.startMinute, item.endMinute)
                }
        }
    }
}
