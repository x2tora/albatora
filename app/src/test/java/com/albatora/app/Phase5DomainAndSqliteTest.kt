package com.albatora.app

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.albatora.app.data.AlbaToraDatabaseHelper
import com.albatora.app.data.AlbaToraRepository
import com.albatora.app.domain.ExportManager
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.domain.ResolvedRecordItem
import com.albatora.app.domain.WeeklyHolidaySummary
import com.albatora.app.model.ActiveStopwatchSession
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.AppSettings
import com.albatora.app.model.BreakPayType
import com.albatora.app.model.Job
import com.albatora.app.model.JobKind
import com.albatora.app.model.PayType
import com.albatora.app.model.PaymentStatus
import com.albatora.app.model.ShiftStatus
import com.albatora.app.model.ShortTermTemplate
import com.albatora.app.model.TaxMode
import com.albatora.app.model.WeeklyHolidayRule
import com.albatora.app.model.WishlistGoal
import com.albatora.app.model.WorkRecord
import com.albatora.app.service.LiveUpdateNotificationHelper
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.util.Locale
import kotlin.math.round

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Phase5DomainAndSqliteTest {

    private val json = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Before
    fun setUp() {
        resetDatabaseAndSingleton()
    }

    @After
    fun tearDown() {
        resetDatabaseAndSingleton()
    }

    private fun resetDatabaseAndSingleton() {
        val context = RuntimeEnvironment.getApplication()
        val instanceField = AlbaToraDatabaseHelper::class.java.getDeclaredField("INSTANCE")
        instanceField.isAccessible = true
        val existing = instanceField.get(null) as? AlbaToraDatabaseHelper
        existing?.close()
        instanceField.set(null, null)

        val dbFile = context.getDatabasePath(AlbaToraDatabaseHelper.DATABASE_NAME)
        listOf(
            dbFile,
            File("${dbFile.path}-wal"),
            File("${dbFile.path}-shm"),
            File("${dbFile.path}-journal")
        ).forEach { file ->
            if (file.exists()) file.delete()
        }
    }

    @Test
    fun sqliteEnablesWriteAheadLogging() {
        val context = RuntimeEnvironment.getApplication()
        val helper = AlbaToraDatabaseHelper.getInstance(context)
        val db = helper.writableDatabase

        assertTrue(db.isWriteAheadLoggingEnabled)
        db.rawQuery("PRAGMA journal_mode", null).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("wal", cursor.getString(0).lowercase(Locale.ROOT))
        }
    }

    @Test
    fun v1ToV2MigrationQuarantinesCorruptRows() {
        val context = RuntimeEnvironment.getApplication()
        val dbFile = context.getDatabasePath(AlbaToraDatabaseHelper.DATABASE_NAME)
        dbFile.parentFile?.mkdirs()

        val validJob = Job(
            id = "job_ok",
            name = "카페 본점",
            baseAmount = 10_320L,
            createdAtMillis = FIXED_EPOCH_MS
        )
        val validRecord = WorkRecord(
            id = "rec_ok",
            jobId = "job_ok",
            title = "카페 본점",
            date = "2026-12-18",
            startMinute = 9 * 60,
            endMinute = 14 * 60,
            unitAmount = 10_320L,
            createdAtMillis = FIXED_EPOCH_MS
        )

        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { rawDb ->
            rawDb.execSQL(
                """
                CREATE TABLE jobs (
                    id TEXT PRIMARY KEY NOT NULL,
                    sort_order INTEGER NOT NULL,
                    payload_json TEXT NOT NULL
                )
                """.trimIndent()
            )
            rawDb.execSQL(
                """
                CREATE TABLE work_records (
                    id TEXT PRIMARY KEY NOT NULL,
                    job_id TEXT,
                    date_iso TEXT NOT NULL,
                    payment_status TEXT NOT NULL,
                    is_pinned INTEGER NOT NULL DEFAULT 0,
                    payload_json TEXT NOT NULL
                )
                """.trimIndent()
            )
            rawDb.execSQL(
                """
                CREATE TABLE app_settings (
                    id INTEGER PRIMARY KEY NOT NULL CHECK (id = 1),
                    payload_json TEXT NOT NULL
                )
                """.trimIndent()
            )

            rawDb.insert("app_settings", null, ContentValues().apply {
                put("id", 1)
                put("payload_json", json.encodeToString(AppSettings(onboardingCompleted = true)))
            })
            rawDb.insert("jobs", null, ContentValues().apply {
                put("id", validJob.id)
                put("sort_order", 0)
                put("payload_json", json.encodeToString(validJob))
            })
            rawDb.insert("jobs", null, ContentValues().apply {
                put("id", "job_corrupt")
                put("sort_order", 1)
                put("payload_json", "<<<broken-job>>>")
            })
            rawDb.insert("work_records", null, ContentValues().apply {
                put("id", validRecord.id)
                put("job_id", validRecord.jobId)
                put("date_iso", validRecord.date)
                put("payment_status", validRecord.paymentStatus.name)
                put("is_pinned", 0)
                put("payload_json", json.encodeToString(validRecord))
            })
            rawDb.insert("work_records", null, ContentValues().apply {
                put("id", "rec_corrupt")
                put("job_id", "job_ok")
                put("date_iso", "2026-12-19")
                put("payment_status", PaymentStatus.UNPAID.name)
                put("is_pinned", 0)
                put("payload_json", "{not-valid-json")
            })
            rawDb.version = 1
        }

        val helper = AlbaToraDatabaseHelper.getInstance(context)
        val loaded = helper.loadState()
        assertNotNull(loaded)
        assertEquals(3, loaded!!.schemaVersion)
        assertEquals(3, helper.writableDatabase.version)
        assertTrue(loaded.settings.onboardingCompleted)
        assertEquals(listOf("job_ok"), loaded.jobs.map { it.id })
        assertEquals(listOf("rec_ok"), loaded.records.map { it.id })

        val quarantined = mutableListOf<Triple<String, String, String>>()
        helper.readableDatabase.rawQuery(
            "SELECT table_name, row_id, payload_json, error_message FROM corrupt_rows ORDER BY table_name ASC, row_id ASC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                assertTrue(cursor.getString(3).isNotBlank())
                quarantined += Triple(cursor.getString(0), cursor.getString(1), cursor.getString(2))
            }
        }
        assertEquals(
            listOf(
                Triple("jobs", "job_corrupt", "<<<broken-job>>>"),
                Triple("work_records", "rec_corrupt", "{not-valid-json")
            ),
            quarantined
        )

        // Reloading must not duplicate already-quarantined entries.
        helper.loadState()
        helper.readableDatabase.rawQuery("SELECT COUNT(*) FROM corrupt_rows", null).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(2, cursor.getInt(0))
        }
    }

    @Test
    fun preOverwriteLocalSnapshotCreatesAndRestoresPreviousState() {
        val context = RuntimeEnvironment.getApplication()
        val repo = AlbaToraRepository(context)

        val original = AlbaToraDataState(
            jobs = listOf(Job(id = "j1", name = "카페", baseAmount = 11_000L, createdAtMillis = FIXED_EPOCH_MS)),
            records = listOf(
                WorkRecord(
                    id = "r1",
                    jobId = "j1",
                    title = "카페",
                    date = "2026-12-10",
                    startMinute = 9 * 60,
                    endMinute = 15 * 60,
                    unitAmount = 11_000L,
                    createdAtMillis = FIXED_EPOCH_MS
                )
            ),
            settings = AppSettings(onboardingCompleted = true),
            schemaVersion = 2
        )
        repo.save(original)
        repo.createLocalSnapshot(original, "덮어쓰기 직전 백업")

        val overwritten = AlbaToraDataState(
            jobs = listOf(Job(id = "j2", name = "물류센터", kind = JobKind.SHORT_TERM, createdAtMillis = FIXED_EPOCH_MS)),
            records = emptyList(),
            settings = AppSettings(onboardingCompleted = true, defaultMinWage = 10_320L),
            schemaVersion = 2
        )
        repo.save(overwritten)
        assertEquals(listOf("j2"), repo.load().jobs.map { it.id })
        assertTrue(repo.load().records.isEmpty())

        val snapshots = repo.listLocalSnapshots()
        assertEquals(1, snapshots.size)
        assertEquals("덮어쓰기 직전 백업", snapshots[0].reason)
        assertEquals(1, snapshots[0].jobCount)
        assertEquals(1, snapshots[0].recordCount)

        val restored = repo.loadLocalSnapshot(snapshots[0].id)
        assertNotNull(restored)
        repo.save(restored!!)

        val reloaded = repo.load()
        assertEquals(listOf("j1"), reloaded.jobs.map { it.id })
        assertEquals("카페", reloaded.jobs.first().name)
        assertEquals(listOf("r1"), reloaded.records.map { it.id })
    }

    @Test
    fun incrementalUpsertAndDeleteRoundTripPersistsChanges() {
        val context = RuntimeEnvironment.getApplication()
        val repo = AlbaToraRepository(context)
        repo.load()

        val job = Job(id = "j_inc", name = "편의점", baseAmount = 10_320L, createdAtMillis = FIXED_EPOCH_MS)
        val recA = WorkRecord(
            id = "r_a",
            jobId = job.id,
            title = "편의점",
            date = "2026-12-20",
            startMinute = 9 * 60,
            endMinute = 13 * 60,
            paymentStatus = PaymentStatus.UNPAID,
            createdAtMillis = FIXED_EPOCH_MS
        )
        val recB = WorkRecord(
            id = "r_b",
            jobId = job.id,
            title = "편의점",
            date = "2026-12-21",
            startMinute = 14 * 60,
            endMinute = 18 * 60,
            paymentStatus = PaymentStatus.UNPAID,
            createdAtMillis = FIXED_EPOCH_MS
        )
        val template = ShortTermTemplate(id = "tpl_1", name = "행사 스태프")
        val goal = WishlistGoal(id = "g_1", title = "태블릿", emoji = "favorites", targetAmount = 600_000L, createdAtMillis = FIXED_EPOCH_MS)
        val stopwatch = ActiveStopwatchSession(
            id = "sw_1",
            jobId = job.id,
            title = "편의점",
            startEpochMillis = FIXED_EPOCH_MS
        )

        repo.upsertJob(job, 0)
        repo.upsertRecords(listOf(recA, recB))
        repo.upsertTemplate(template, 0)
        repo.upsertWishlistGoal(goal, 0)
        repo.upsertStopwatch(stopwatch)
        repo.saveSettingsRow(AppSettings(onboardingCompleted = true, amoledBlackEnabled = true))

        val afterInsert = repo.load()
        assertEquals(listOf("j_inc"), afterInsert.jobs.map { it.id })
        assertEquals(setOf("r_a", "r_b"), afterInsert.records.map { it.id }.toSet())
        assertEquals(listOf("tpl_1"), afterInsert.templates.map { it.id })
        assertEquals(listOf("g_1"), afterInsert.wishlistGoals.map { it.id })
        assertEquals(listOf("sw_1"), afterInsert.activeStopwatches.map { it.id })
        assertTrue(afterInsert.settings.amoledBlackEnabled)

        repo.upsertRecord(recA.copy(paymentStatus = PaymentStatus.PAID, isPinned = true))
        repo.deleteRecordRow("r_b")
        repo.deleteTemplateRow("tpl_1")
        repo.deleteWishlistGoalRow("g_1")

        val afterUpdate = repo.load()
        assertEquals(listOf("r_a"), afterUpdate.records.map { it.id })
        assertEquals(PaymentStatus.PAID, afterUpdate.records.first().paymentStatus)
        assertTrue(afterUpdate.records.first().isPinned)
        assertTrue(afterUpdate.templates.isEmpty())
        assertTrue(afterUpdate.wishlistGoals.isEmpty())

        repo.deleteJobRow(
            jobId = job.id,
            deleteRecords = true,
            stopwatchIdsToDelete = listOf("sw_1")
        )
        val afterCascadeDelete = repo.load()
        assertTrue(afterCascadeDelete.jobs.isEmpty())
        assertTrue(afterCascadeDelete.records.isEmpty())
        assertTrue(afterCascadeDelete.activeStopwatches.isEmpty())
    }

    @Test
    fun payroll2026RulesCoverInsurance4ConstitutionDayWeeklyHolidayAndSeveranceBoundaries() {
        // TaxMode.INSURANCE_4 = 9.72% (2026 statutory rate)
        val insuredRecord = WorkRecord(
            id = "r_ins",
            title = "주간 사무",
            date = "2026-12-15",
            startMinute = 9 * 60,
            endMinute = 19 * 60,
            payType = PayType.DAILY,
            unitAmount = 250_000L,
            taxMode = TaxMode.INSURANCE_4
        )
        val insuredBreakdown = PayrollCalculator.calculateShiftFinancials(insuredRecord)
        assertEquals(24_300L, insuredBreakdown.taxAmount) // 250,000 * 0.0972
        assertEquals(225_700L, insuredBreakdown.netPay)

        // Constitution Day (July 17) restored as public holiday from 2026 onward only
        assertFalse(PayrollCalculator.isKoreanPublicHoliday(LocalDate.of(2025, 7, 17)))
        assertTrue(PayrollCalculator.isKoreanPublicHoliday(LocalDate.of(2026, 7, 17)))

        // Weekly holiday pay with fixed unpaid break and OVERTIME exclusion
        val hourlyJob = Job(
            id = "j_wh_2026",
            name = "카페",
            kind = JobKind.REGULAR,
            payType = PayType.HOURLY,
            baseAmount = 10_320L,
            weeklyHoliday = WeeklyHolidayRule(enabled = true, excludeOnAbsenceOrEarlyLeave = true)
        )
        val weekRecords = listOf(
            // 9h raw - 1h fixed unpaid break = 8h paid
            WorkRecord(
                id = "w1",
                jobId = hourlyJob.id,
                title = "카페",
                date = "2026-12-14",
                startMinute = 9 * 60,
                endMinute = 18 * 60,
                breakMinutes = 0,
                breakPayType = BreakPayType.UNPAID,
                fixedBreakStartMinute = 12 * 60,
                fixedBreakEndMinute = 13 * 60,
                unitAmount = 10_320L
            ),
            // 8h raw - 1h fixed unpaid break = 7h paid (total = 15h exactly)
            WorkRecord(
                id = "w2",
                jobId = hourlyJob.id,
                title = "카페",
                date = "2026-12-15",
                startMinute = 9 * 60,
                endMinute = 17 * 60,
                breakMinutes = 0,
                breakPayType = BreakPayType.UNPAID,
                fixedBreakStartMinute = 12 * 60,
                fixedBreakEndMinute = 13 * 60,
                unitAmount = 10_320L
            ),
            // OVERTIME shift's regular worked minutes count toward weekly holiday, while overtimeMinutes do not inflate it
            WorkRecord(
                id = "w3",
                jobId = hourlyJob.id,
                title = "카페",
                date = "2026-12-16",
                startMinute = 9 * 60,
                endMinute = 15 * 60,
                overtimeMinutes = 60,
                status = ShiftStatus.OVERTIME,
                unitAmount = 10_320L
            )
        )
        val wh = PayrollCalculator.calculateWeeklyHolidaySummaries(hourlyJob, weekRecords).single()
        assertTrue(wh.eligible)
        assertEquals(21 * 60, wh.paidRegularMinutes)
        assertEquals(43_344L, wh.weeklyHolidayPay) // (21 / 40) * 8 * 10,320

        // Severance: 12 months = 365 days boundary & 15h weekly boundary
        val twelveMonthsDays = round(12 * 365.0 / 12.0).toLong()
        assertEquals(365L, twelveMonthsDays)
        assertFalse(PayrollCalculator.calculateSeverancePay(2_400_000L, 364L, 20.0).first)
        assertFalse(PayrollCalculator.calculateSeverancePay(2_400_000L, 365L, 14.9).first)
        val (eligible, _, amount) = PayrollCalculator.calculateSeverancePay(2_400_000L, twelveMonthsDays, 20.0)
        assertTrue(eligible)
        assertEquals(2_400_000L, amount)
    }

    @Test
    fun computeBackupDiffAndMergeStatesReportCountsAndImportedUpdatesWin() {
        val j1 = Job(id = "j1", name = "카페", createdAtMillis = FIXED_EPOCH_MS)
        val j2 = Job(id = "j2", name = "서점", createdAtMillis = FIXED_EPOCH_MS)
        val r1Current = WorkRecord(
            id = "r1",
            jobId = "j1",
            title = "카페",
            date = "2026-12-10",
            startMinute = 540,
            endMinute = 900,
            isPinned = true,
            tags = listOf("단골", "오픈"),
            memo = "기존 메모",
            createdAtMillis = FIXED_EPOCH_MS
        )
        val r2Unchanged = WorkRecord(
            id = "r2",
            jobId = "j1",
            title = "카페",
            date = "2026-12-11",
            startMinute = 540,
            endMinute = 900,
            createdAtMillis = FIXED_EPOCH_MS
        )
        val r3Added = WorkRecord(
            id = "r3",
            jobId = "j2",
            title = "서점",
            date = "2026-12-12",
            startMinute = 600,
            endMinute = 1020,
            tags = listOf("대타"),
            createdAtMillis = FIXED_EPOCH_MS
        )
        val g1 = WishlistGoal(id = "g1", title = "헤드폰", emoji = "favorites", targetAmount = 300_000L, createdAtMillis = FIXED_EPOCH_MS)
        val g2 = WishlistGoal(id = "g2", title = "노트북", emoji = "briefcase", targetAmount = 1_500_000L, createdAtMillis = FIXED_EPOCH_MS)

        val current = AlbaToraDataState(
            jobs = listOf(j1),
            records = listOf(r1Current, r2Unchanged),
            wishlistGoals = listOf(g1),
            schemaVersion = 3
        )
        val imported = AlbaToraDataState(
            jobs = listOf(j1, j2),
            records = listOf(
                r1Current.copy(isPinned = false, tags = emptyList(), memo = "덮어쓸 메모"),
                r2Unchanged,
                r3Added
            ),
            wishlistGoals = listOf(g1, g2),
            schemaVersion = 3
        )

        val diff = AlbaToraRepository.computeBackupDiff(current, imported)
        assertEquals(3, diff.added)
        assertEquals(1, diff.updated)
        assertEquals(3, diff.unchanged)
        assertEquals("근무지 2 · 기록 3 · 목표 2", diff.detailLabel)

        val merged = AlbaToraRepository.mergeStates(current, imported)
        assertEquals(3, merged.schemaVersion)
        assertEquals(2, merged.jobs.size)
        assertEquals(3, merged.records.size)
        assertEquals(2, merged.wishlistGoals.size)
        val mergedR1 = merged.records.first { it.id == "r1" }
        assertFalse(mergedR1.isPinned)
        assertTrue(mergedR1.tags.isEmpty())
        assertEquals("덮어쓸 메모", mergedR1.memo)
        assertEquals(listOf("대타"), merged.records.first { it.id == "r3" }.tags)
    }

    @Test
    fun csvEscapesFormulaInjectionPrefixesAndAppendsOnlyPayableWeeklyHolidayRows() {
        val records = listOf(
            WorkRecord(
                id = "f1",
                title = "=SUM(A1:A2)",
                date = "2026-12-10",
                startMinute = 540,
                endMinute = 780,
                memo = "+1+1"
            ),
            WorkRecord(
                id = "f2",
                title = "-2*3",
                date = "2026-12-11",
                startMinute = 540,
                endMinute = 780,
                memo = "@HYPERLINK(\"https://example.com\")"
            )
        ).map { rec ->
            ResolvedRecordItem(
                record = rec,
                job = null,
                isVirtualSchedule = false,
                breakdown = PayrollCalculator.calculateShiftFinancials(rec)
            )
        }

        val payableWeekly = WeeklyHolidaySummary(
            weekStartDate = LocalDate.of(2026, 12, 7),
            weekEndDate = LocalDate.of(2026, 12, 13),
            paidRegularMinutes = 20 * 60,
            eligible = true,
            excludedByAbsenceOrEarlyLeave = false,
            weeklyHolidayPay = 41_280L,
            jobId = "j1"
        )
        val zeroWeekly = WeeklyHolidaySummary(
            weekStartDate = LocalDate.of(2026, 12, 14),
            weekEndDate = LocalDate.of(2026, 12, 20),
            paidRegularMinutes = 10 * 60,
            eligible = false,
            excludedByAbsenceOrEarlyLeave = false,
            weeklyHolidayPay = 0L,
            jobId = "j1"
        )

        val csv = ExportManager.buildCsvContent(
            items = records,
            includeBom = true,
            weeklyHolidaySummary = listOf(payableWeekly, zeroWeekly)
        )

        assertTrue(csv.contains(",'=SUM(A1:A2),"))
        assertTrue(csv.contains(",'+1+1"))
        assertTrue(csv.contains(",'-2*3,"))
        assertTrue(csv.contains("\"'@HYPERLINK(\"\"https://example.com\"\")\""))
        assertTrue(csv.contains("2026-12-13,주휴수당 (2026-12-07~2026-12-13),주휴수당"))
        assertTrue(csv.contains(",41280,정산포함,"))
        assertFalse(csv.contains("2026-12-14~2026-12-20"))
    }

    @Test
    fun promotedChipTextIsAlwaysStrictlyAtMostSevenChars() {
        val amounts = listOf(
            -5_000.0,
            0.0,
            500.0,
            9_999.0,
            10_000.0,
            99_999.0,
            125_400.0,
            999_999.0,
            1_250_000.0,
            9_999_999.0,
            10_500_000.0,
            99_999_999.0,
            100_000_000.0,
            999_999_999.0
        )
        for (amount in amounts) {
            for (paused in listOf(false, true)) {
                val chip = LiveUpdateNotificationHelper.formatPromotedChipText(amount, paused)
                assertTrue("Expected non-empty chip for $amount (paused=$paused)", chip.isNotEmpty())
                assertTrue(
                    "Chip '$chip' (len=${chip.length}) exceeds 7 chars for amount=$amount paused=$paused",
                    chip.length <= 7
                )
            }
        }
        assertEquals("0원", LiveUpdateNotificationHelper.formatPromotedChipText(0.0, false))
        assertEquals("12.5만원", LiveUpdateNotificationHelper.formatPromotedChipText(125_400.0, false))
        assertEquals("휴게12.5만", LiveUpdateNotificationHelper.formatPromotedChipText(125_400.0, true))
        assertEquals("1050만원", LiveUpdateNotificationHelper.formatPromotedChipText(10_500_000.0, false))
        assertEquals("10천만", LiveUpdateNotificationHelper.formatPromotedChipText(100_000_000.0, false))
    }

    companion object {
        private const val FIXED_EPOCH_MS = 1_766_379_000_000L
    }
}
