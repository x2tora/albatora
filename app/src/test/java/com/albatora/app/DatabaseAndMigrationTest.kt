package com.albatora.app

import com.albatora.app.data.AlbaToraRepository
import com.albatora.app.domain.ShiftTextParser
import com.albatora.app.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DatabaseAndMigrationTest {

    @Test
    fun shiftTextParserExtractsDateTimeWageAndTags() {
        val today = LocalDate.of(2026, 12, 22)
        val parsed = ShiftTextParser.parse("12/22 카페 14:00~20:00 시급 11,500원 #대타 #주말", today)
        assertEquals(LocalDate.of(2026, 12, 22), parsed.date)
        assertEquals(14 * 60, parsed.startMinute)
        assertEquals(20 * 60, parsed.endMinute)
        assertEquals(PayType.HOURLY, parsed.payType)
        assertEquals(11500L, parsed.amount)
        assertEquals(listOf("대타", "주말"), parsed.tags)
        assertEquals("카페", parsed.title)
    }

    @Test
    fun shiftTextParserExtractsManWonDailyPay() {
        val today = LocalDate.of(2026, 12, 22)
        val parsed = ShiftTextParser.parse("어제 물류센터 09:00-18:00 13.5만원 #단기", today)
        assertEquals(LocalDate.of(2026, 12, 21), parsed.date)
        assertEquals(9 * 60, parsed.startMinute)
        assertEquals(18 * 60, parsed.endMinute)
        assertEquals(PayType.DAILY, parsed.payType)
        assertEquals(135_000L, parsed.amount)
        assertTrue(parsed.tags.contains("단기"))
    }

    @Test
    fun mergeStatesAppliesImportedUpdatesWithoutDuplicates() {
        val r1 = WorkRecord(
            id = "r1",
            title = "카페",
            date = "2026-12-20",
            startMinute = 540,
            endMinute = 900,
            isPinned = true,
            tags = listOf("단골")
        )
        val r2 = WorkRecord(
            id = "r2",
            title = "행사",
            date = "2026-12-21",
            startMinute = 600,
            endMinute = 1080,
            tags = listOf("단기")
        )
        val merged = AlbaToraRepository.mergeStates(
            current = AlbaToraDataState(records = listOf(r1)),
            imported = AlbaToraDataState(records = listOf(r1.copy(isPinned = false), r2))
        )
        assertEquals(2, merged.records.size)
        assertEquals(false, merged.records.first { it.id == "r1" }.isPinned)
        assertEquals(listOf("단기"), merged.records.first { it.id == "r2" }.tags)
        assertEquals(3, merged.schemaVersion)
    }

    @Test
    fun retainLatestSnapshotsCapsAtSeven() {
        val list = (1..12).toList()
        val retained = AlbaToraRepository.retainLatestSnapshots(list)
        assertEquals(7, retained.size)
        assertEquals((1..7).toList(), retained)
    }
}
