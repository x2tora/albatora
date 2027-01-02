package com.albatora.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import com.albatora.app.model.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class AlbaToraDatabaseHelper private constructor(
    context: Context,
    private val json: Json
) : SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
        db.rawQuery("PRAGMA synchronous = NORMAL", null).close()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS jobs (
                id TEXT PRIMARY KEY NOT NULL,
                sort_order INTEGER NOT NULL,
                payload_json TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS work_records (
                id TEXT PRIMARY KEY NOT NULL,
                job_id TEXT,
                date_iso TEXT NOT NULL,
                payment_status TEXT NOT NULL,
                is_pinned INTEGER NOT NULL DEFAULT 0,
                payload_json TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_work_records_date ON work_records(date_iso DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_work_records_job ON work_records(job_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_work_records_payment_status ON work_records(payment_status)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS templates (
                id TEXT PRIMARY KEY NOT NULL,
                sort_order INTEGER NOT NULL,
                payload_json TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS tangible_items (
                id TEXT PRIMARY KEY NOT NULL,
                sort_order INTEGER NOT NULL,
                payload_json TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS wishlist_goals (
                id TEXT PRIMARY KEY NOT NULL,
                sort_order INTEGER NOT NULL,
                payload_json TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS archived_goals (
                id TEXT PRIMARY KEY NOT NULL,
                sort_order INTEGER NOT NULL,
                payload_json TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS active_stopwatches (
                id TEXT PRIMARY KEY NOT NULL,
                payload_json TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS scheduled_runtimes (
                key_id TEXT PRIMARY KEY NOT NULL,
                payload_json TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS app_settings (
                id INTEGER PRIMARY KEY NOT NULL CHECK (id = 1),
                payload_json TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS local_snapshots (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                created_at_ms INTEGER NOT NULL,
                reason TEXT NOT NULL,
                job_count INTEGER NOT NULL,
                record_count INTEGER NOT NULL,
                state_json TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_local_snapshots_created ON local_snapshots(created_at_ms DESC, id DESC)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS actual_settlements (
                id TEXT PRIMARY KEY NOT NULL,
                job_id TEXT NOT NULL,
                period_start_iso TEXT NOT NULL,
                period_end_iso TEXT NOT NULL,
                payload_json TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_actual_settlements_job ON actual_settlements(job_id)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS corrupt_rows (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                table_name TEXT NOT NULL,
                row_id TEXT NOT NULL,
                payload_json TEXT NOT NULL,
                error_message TEXT NOT NULL,
                captured_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
    }

    fun hasStoredState(): Boolean {
        val db = readableDatabase
        db.rawQuery("SELECT COUNT(*) FROM app_settings", null).use { cursor ->
            if (cursor.moveToFirst() && cursor.getInt(0) > 0) return true
        }
        return false
    }

    fun hasAnyDataRows(): Boolean {
        val db = readableDatabase
        return hasAnyDataRowsLocked(db)
    }

    private fun hasAnyDataRowsLocked(db: SQLiteDatabase): Boolean {
        val tables = listOf(
            "app_settings", "jobs", "work_records", "templates",
            "tangible_items", "wishlist_goals", "archived_goals",
            "actual_settlements", "active_stopwatches", "scheduled_runtimes"
        )
        for (table in tables) {
            db.rawQuery("SELECT EXISTS(SELECT 1 FROM $table LIMIT 1)", null).use { cursor ->
                if (cursor.moveToFirst() && cursor.getInt(0) == 1) return true
            }
        }
        return false
    }

    private data class CorruptRowBackup(
        val tableName: String,
        val rowId: String,
        val payloadJson: String,
        val errorMessage: String
    )

    private fun <T> decodeOrQuarantine(
        tableName: String,
        rowId: String,
        rawJson: String,
        quarantined: MutableList<CorruptRowBackup>,
        decoder: (String) -> T
    ): T? {
        return try {
            decoder(rawJson)
        } catch (t: Throwable) {
            val msg = t.message ?: t::class.java.simpleName
            Log.e(TAG, "Corrupt row quarantined in $tableName (id=$rowId): $msg", t)
            quarantined += CorruptRowBackup(tableName, rowId, rawJson, msg)
            null
        }
    }

    private fun persistQuarantinedRows(entries: List<CorruptRowBackup>) {
        if (entries.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            val now = System.currentTimeMillis()
            for (entry in entries) {
                var alreadySaved = false
                db.rawQuery(
                    "SELECT 1 FROM corrupt_rows WHERE table_name = ? AND row_id = ? AND payload_json = ? LIMIT 1",
                    arrayOf(entry.tableName, entry.rowId, entry.payloadJson)
                ).use { c ->
                    alreadySaved = c.moveToFirst()
                }
                if (!alreadySaved) {
                    val cv = ContentValues().apply {
                        put("table_name", entry.tableName)
                        put("row_id", entry.rowId)
                        put("payload_json", entry.payloadJson)
                        put("error_message", entry.errorMessage)
                        put("captured_at_ms", now)
                    }
                    db.insert("corrupt_rows", null, cv)
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun loadState(): AlbaToraDataState? {
        val db = readableDatabase
        var settings: AppSettings? = null
        var hasOtherData = false
        val jobs = mutableListOf<Job>()
        val records = mutableListOf<WorkRecord>()
        val templates = mutableListOf<ShortTermTemplate>()
        val tangibleItems = mutableListOf<TangibleItem>()
        val wishlistGoals = mutableListOf<WishlistGoal>()
        val archivedGoals = mutableListOf<ArchivedGoalAchievement>()
        val actualSettlements = mutableListOf<ActualSettlementRecord>()
        val activeStopwatches = mutableListOf<ActiveStopwatchSession>()
        val scheduledRuntimes = mutableListOf<ScheduledShiftRuntime>()
        val quarantined = mutableListOf<CorruptRowBackup>()

        db.beginTransaction()
        try {
            db.rawQuery("SELECT id, payload_json FROM app_settings WHERE id = 1", null).use { c ->
                if (c.moveToFirst()) {
                    hasOtherData = true
                    settings = decodeOrQuarantine("app_settings", c.getString(0), c.getString(1), quarantined) {
                        json.decodeFromString<AppSettings>(it)
                    }
                }
            }
            if (settings == null) {
                hasOtherData = hasOtherData || hasAnyDataRowsLocked(db)
                if (!hasOtherData) {
                    db.setTransactionSuccessful()
                    return null
                }
                // Preserve intact tables even if app_settings row is missing or corrupt.
                settings = AppSettings()
            }
            db.rawQuery("SELECT id, payload_json FROM jobs ORDER BY sort_order ASC", null).use { c ->
                while (c.moveToNext()) {
                    decodeOrQuarantine("jobs", c.getString(0), c.getString(1), quarantined) {
                        json.decodeFromString<Job>(it)
                    }?.let(jobs::add)
                }
            }
            db.rawQuery("SELECT id, payload_json FROM work_records ORDER BY date_iso DESC, id ASC", null).use { c ->
                while (c.moveToNext()) {
                    decodeOrQuarantine("work_records", c.getString(0), c.getString(1), quarantined) {
                        json.decodeFromString<WorkRecord>(it)
                    }?.let(records::add)
                }
            }
            db.rawQuery("SELECT id, payload_json FROM templates ORDER BY sort_order ASC", null).use { c ->
                while (c.moveToNext()) {
                    decodeOrQuarantine("templates", c.getString(0), c.getString(1), quarantined) {
                        json.decodeFromString<ShortTermTemplate>(it)
                    }?.let(templates::add)
                }
            }
            db.rawQuery("SELECT id, payload_json FROM tangible_items ORDER BY sort_order ASC", null).use { c ->
                while (c.moveToNext()) {
                    decodeOrQuarantine("tangible_items", c.getString(0), c.getString(1), quarantined) {
                        json.decodeFromString<TangibleItem>(it)
                    }?.let(tangibleItems::add)
                }
            }
            db.rawQuery("SELECT id, payload_json FROM wishlist_goals ORDER BY sort_order ASC", null).use { c ->
                while (c.moveToNext()) {
                    decodeOrQuarantine("wishlist_goals", c.getString(0), c.getString(1), quarantined) {
                        json.decodeFromString<WishlistGoal>(it)
                    }?.let(wishlistGoals::add)
                }
            }
            db.rawQuery("SELECT id, payload_json FROM archived_goals ORDER BY sort_order ASC", null).use { c ->
                while (c.moveToNext()) {
                    decodeOrQuarantine("archived_goals", c.getString(0), c.getString(1), quarantined) {
                        json.decodeFromString<ArchivedGoalAchievement>(it)
                    }?.let(archivedGoals::add)
                }
            }
            db.rawQuery("SELECT id, payload_json FROM actual_settlements ORDER BY period_start_iso DESC, id ASC", null).use { c ->
                while (c.moveToNext()) {
                    decodeOrQuarantine("actual_settlements", c.getString(0), c.getString(1), quarantined) {
                        json.decodeFromString<ActualSettlementRecord>(it)
                    }?.let(actualSettlements::add)
                }
            }
            db.rawQuery("SELECT id, payload_json FROM active_stopwatches", null).use { c ->
                while (c.moveToNext()) {
                    decodeOrQuarantine("active_stopwatches", c.getString(0), c.getString(1), quarantined) {
                        json.decodeFromString<ActiveStopwatchSession>(it)
                    }?.let(activeStopwatches::add)
                }
            }
            db.rawQuery("SELECT key_id, payload_json FROM scheduled_runtimes", null).use { c ->
                while (c.moveToNext()) {
                    decodeOrQuarantine("scheduled_runtimes", c.getString(0), c.getString(1), quarantined) {
                        json.decodeFromString<ScheduledShiftRuntime>(it)
                    }?.let(scheduledRuntimes::add)
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        if (quarantined.isNotEmpty()) {
            runCatching { persistQuarantinedRows(quarantined) }
                .onFailure { Log.e(TAG, "Failed to persist quarantined corrupt rows", it) }
        }

        return AlbaToraDataState(
            jobs = jobs,
            records = records,
            templates = templates,
            tangibleItems = tangibleItems,
            wishlistGoals = wishlistGoals,
            archivedGoals = archivedGoals,
            actualSettlements = actualSettlements,
            activeStopwatches = activeStopwatches,
            scheduledRuntimes = scheduledRuntimes,
            settings = settings,
            schemaVersion = 3
        )
    }

    private inline fun inTransaction(block: (SQLiteDatabase) -> Unit) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            block(db)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun upsertJobLocked(db: SQLiteDatabase, job: Job, sortOrder: Int) {
        val cv = ContentValues().apply {
            put("id", job.id)
            put("sort_order", sortOrder)
            put("payload_json", json.encodeToString(job))
        }
        db.insertWithOnConflict("jobs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun upsertRecordLocked(db: SQLiteDatabase, rec: WorkRecord) {
        val cv = ContentValues().apply {
            put("id", rec.id)
            put("job_id", rec.jobId)
            put("date_iso", rec.date)
            put("payment_status", rec.paymentStatus.name)
            put("is_pinned", if (rec.isPinned) 1 else 0)
            put("payload_json", json.encodeToString(rec))
        }
        db.insertWithOnConflict("work_records", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun upsertTemplateLocked(db: SQLiteDatabase, tpl: ShortTermTemplate, sortOrder: Int) {
        val cv = ContentValues().apply {
            put("id", tpl.id)
            put("sort_order", sortOrder)
            put("payload_json", json.encodeToString(tpl))
        }
        db.insertWithOnConflict("templates", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun upsertTangibleItemLocked(db: SQLiteDatabase, item: TangibleItem, sortOrder: Int) {
        val cv = ContentValues().apply {
            put("id", item.id)
            put("sort_order", sortOrder)
            put("payload_json", json.encodeToString(item))
        }
        db.insertWithOnConflict("tangible_items", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun upsertWishlistGoalLocked(db: SQLiteDatabase, goal: WishlistGoal, sortOrder: Int) {
        val cv = ContentValues().apply {
            put("id", goal.id)
            put("sort_order", sortOrder)
            put("payload_json", json.encodeToString(goal))
        }
        db.insertWithOnConflict("wishlist_goals", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun upsertArchivedGoalLocked(db: SQLiteDatabase, goal: ArchivedGoalAchievement, sortOrder: Int) {
        val cv = ContentValues().apply {
            put("id", goal.id)
            put("sort_order", sortOrder)
            put("payload_json", json.encodeToString(goal))
        }
        db.insertWithOnConflict("archived_goals", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun upsertActualSettlementLocked(db: SQLiteDatabase, record: ActualSettlementRecord) {
        val cv = ContentValues().apply {
            put("id", record.id)
            put("job_id", record.jobId)
            put("period_start_iso", record.periodStartIso)
            put("period_end_iso", record.periodEndIso)
            put("payload_json", json.encodeToString(record))
        }
        db.insertWithOnConflict("actual_settlements", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun upsertActualSettlement(record: ActualSettlementRecord) {
        inTransaction { db -> upsertActualSettlementLocked(db, record) }
    }

    fun deleteActualSettlementRow(id: String) {
        inTransaction { db -> db.delete("actual_settlements", "id = ?", arrayOf(id)) }
    }

    private fun upsertStopwatchLocked(db: SQLiteDatabase, sw: ActiveStopwatchSession) {
        val cv = ContentValues().apply {
            put("id", sw.id)
            put("payload_json", json.encodeToString(sw))
        }
        db.insertWithOnConflict("active_stopwatches", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun upsertScheduledRuntimeLocked(db: SQLiteDatabase, rt: ScheduledShiftRuntime) {
        val cv = ContentValues().apply {
            put("key_id", rt.key)
            put("payload_json", json.encodeToString(rt))
        }
        db.insertWithOnConflict("scheduled_runtimes", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun saveSettingsLocked(db: SQLiteDatabase, settings: AppSettings) {
        val cv = ContentValues().apply {
            put("id", 1)
            put("payload_json", json.encodeToString(settings))
        }
        db.insertWithOnConflict("app_settings", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun upsertJob(job: Job, sortOrder: Int) {
        inTransaction { db -> upsertJobLocked(db, job, sortOrder) }
    }

    fun deleteJobRow(
        jobId: String,
        deleteRecords: Boolean = false,
        stopwatchIdsToDelete: Collection<String> = emptyList(),
        runtimeKeysToDelete: Collection<String> = emptyList(),
        preSnapshotState: AlbaToraDataState? = null,
        preSnapshotReason: String? = null
    ) {
        inTransaction { db ->
            if (preSnapshotState != null && preSnapshotReason != null) {
                insertSnapshotLocked(db, preSnapshotState, preSnapshotReason)
            }
            db.delete("jobs", "id = ?", arrayOf(jobId))
            if (deleteRecords) {
                db.delete("work_records", "job_id = ?", arrayOf(jobId))
            }
            stopwatchIdsToDelete.forEach { swId ->
                db.delete("active_stopwatches", "id = ?", arrayOf(swId))
            }
            runtimeKeysToDelete.forEach { key ->
                db.delete("scheduled_runtimes", "key_id = ?", arrayOf(key))
            }
        }
    }

    fun upsertRecord(record: WorkRecord) {
        inTransaction { db -> upsertRecordLocked(db, record) }
    }

    fun upsertRecords(records: Collection<WorkRecord>) {
        if (records.isEmpty()) return
        inTransaction { db ->
            records.forEach { upsertRecordLocked(db, it) }
        }
    }

    fun deleteRecordRow(
        recordId: String,
        snapshotState: AlbaToraDataState? = null,
        snapshotReason: String? = null
    ) {
        inTransaction { db ->
            db.delete("work_records", "id = ?", arrayOf(recordId))
            if (snapshotState != null && snapshotReason != null) {
                insertSnapshotLocked(db, snapshotState, snapshotReason)
            }
        }
    }

    fun deleteRecordRows(
        recordIds: Collection<String>,
        preSnapshotState: AlbaToraDataState? = null,
        preSnapshotReason: String? = null
    ) {
        if (recordIds.isEmpty()) return
        inTransaction { db ->
            if (preSnapshotState != null && preSnapshotReason != null) {
                insertSnapshotLocked(db, preSnapshotState, preSnapshotReason)
            }
            recordIds.forEach { id ->
                db.delete("work_records", "id = ?", arrayOf(id))
            }
        }
    }

    fun upsertTemplate(template: ShortTermTemplate, sortOrder: Int) {
        inTransaction { db -> upsertTemplateLocked(db, template, sortOrder) }
    }

    fun deleteTemplateRow(templateId: String) {
        inTransaction { db -> db.delete("templates", "id = ?", arrayOf(templateId)) }
    }

    fun upsertTangibleItem(item: TangibleItem, sortOrder: Int, updatedSettings: AppSettings? = null) {
        inTransaction { db ->
            upsertTangibleItemLocked(db, item, sortOrder)
            if (updatedSettings != null) saveSettingsLocked(db, updatedSettings)
        }
    }

    fun deleteTangibleItemRow(itemId: String, updatedSettings: AppSettings? = null) {
        inTransaction { db ->
            db.delete("tangible_items", "id = ?", arrayOf(itemId))
            if (updatedSettings != null) saveSettingsLocked(db, updatedSettings)
        }
    }

    fun upsertWishlistGoal(goal: WishlistGoal, sortOrder: Int) {
        inTransaction { db -> upsertWishlistGoalLocked(db, goal, sortOrder) }
    }

    fun deleteWishlistGoalRow(goalId: String) {
        inTransaction { db -> db.delete("wishlist_goals", "id = ?", arrayOf(goalId)) }
    }

    fun archiveWishlistGoalRows(goalId: String, archivedGoals: List<ArchivedGoalAchievement>) {
        inTransaction { db ->
            db.delete("wishlist_goals", "id = ?", arrayOf(goalId))
            db.delete("archived_goals", null, null)
            archivedGoals.forEachIndexed { idx, archived ->
                upsertArchivedGoalLocked(db, archived, idx)
            }
        }
    }

    fun deleteArchivedGoalRow(archiveId: String) {
        inTransaction { db -> db.delete("archived_goals", "id = ?", arrayOf(archiveId)) }
    }

    fun upsertStopwatch(session: ActiveStopwatchSession) {
        inTransaction { db -> upsertStopwatchLocked(db, session) }
    }

    fun deleteStopwatchRow(stopwatchId: String) {
        inTransaction { db -> db.delete("active_stopwatches", "id = ?", arrayOf(stopwatchId)) }
    }

    fun clockOutStopwatchTx(stopwatchId: String, record: WorkRecord) {
        inTransaction { db ->
            db.delete("active_stopwatches", "id = ?", arrayOf(stopwatchId))
            upsertRecordLocked(db, record)
        }
    }

    fun upsertScheduledRuntime(runtime: ScheduledShiftRuntime) {
        inTransaction { db -> upsertScheduledRuntimeLocked(db, runtime) }
    }

    fun deleteScheduledRuntimeRow(runtimeKey: String) {
        inTransaction { db -> db.delete("scheduled_runtimes", "key_id = ?", arrayOf(runtimeKey)) }
    }

    fun deleteScheduledRuntimeRows(runtimeKeys: Collection<String>) {
        if (runtimeKeys.isEmpty()) return
        inTransaction { db ->
            runtimeKeys.forEach { key ->
                db.delete("scheduled_runtimes", "key_id = ?", arrayOf(key))
            }
        }
    }

    fun clockOutScheduledTx(runtime: ScheduledShiftRuntime, record: WorkRecord?) {
        inTransaction { db ->
            upsertScheduledRuntimeLocked(db, runtime)
            if (record != null) {
                upsertRecordLocked(db, record)
            }
        }
    }

    fun saveSettingsRow(settings: AppSettings) {
        inTransaction { db -> saveSettingsLocked(db, settings) }
    }

    fun saveStateTransaction(
        state: AlbaToraDataState,
        snapshotReason: String? = null
    ) {
        inTransaction { db ->
            db.delete("jobs", null, null)
            state.jobs.forEachIndexed { idx, job -> upsertJobLocked(db, job, idx) }

            db.delete("work_records", null, null)
            state.records.forEach { rec -> upsertRecordLocked(db, rec) }

            db.delete("templates", null, null)
            state.templates.forEachIndexed { idx, tpl -> upsertTemplateLocked(db, tpl, idx) }

            db.delete("tangible_items", null, null)
            state.tangibleItems.forEachIndexed { idx, item -> upsertTangibleItemLocked(db, item, idx) }

            db.delete("wishlist_goals", null, null)
            state.wishlistGoals.forEachIndexed { idx, goal -> upsertWishlistGoalLocked(db, goal, idx) }

            db.delete("archived_goals", null, null)
            state.archivedGoals.forEachIndexed { idx, goal -> upsertArchivedGoalLocked(db, goal, idx) }

            db.delete("actual_settlements", null, null)
            state.actualSettlements.forEach { rec -> upsertActualSettlementLocked(db, rec) }

            db.delete("active_stopwatches", null, null)
            state.activeStopwatches.forEach { sw -> upsertStopwatchLocked(db, sw) }

            db.delete("scheduled_runtimes", null, null)
            state.scheduledRuntimes.forEach { rt -> upsertScheduledRuntimeLocked(db, rt) }

            saveSettingsLocked(db, state.settings)

            if (snapshotReason != null) {
                insertSnapshotLocked(db, state, snapshotReason)
            }
        }
    }

    fun insertSnapshot(state: AlbaToraDataState, reason: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            insertSnapshotLocked(db, state, reason)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun insertSnapshotLocked(db: SQLiteDatabase, state: AlbaToraDataState, reason: String) {
        val cv = ContentValues().apply {
            put("created_at_ms", System.currentTimeMillis())
            put("reason", reason)
            put("job_count", state.jobs.size)
            put("record_count", state.records.size)
            put("state_json", json.encodeToString(state.copy(schemaVersion = 3)))
        }
        db.insert("local_snapshots", null, cv)
        // Retain only the newest MAX_LOCAL_SNAPSHOTS entries
        db.execSQL(
            """
            DELETE FROM local_snapshots
            WHERE id NOT IN (
                SELECT id FROM local_snapshots
                ORDER BY created_at_ms DESC, id DESC
                LIMIT $MAX_LOCAL_SNAPSHOTS
            )
            """.trimIndent()
        )
    }

    fun listLocalSnapshots(): List<LocalSnapshotMeta> {
        val list = mutableListOf<LocalSnapshotMeta>()
        readableDatabase.rawQuery(
            """
            SELECT id, created_at_ms, reason, job_count, record_count
            FROM local_snapshots
            ORDER BY created_at_ms DESC, id DESC
            LIMIT $MAX_LOCAL_SNAPSHOTS
            """.trimIndent(),
            null
        ).use { c ->
            while (c.moveToNext()) {
                list += LocalSnapshotMeta(
                    id = c.getLong(0),
                    createdAtMillis = c.getLong(1),
                    reason = c.getString(2),
                    jobCount = c.getInt(3),
                    recordCount = c.getInt(4)
                )
            }
        }
        return list
    }

    fun loadSnapshotState(snapshotId: Long): AlbaToraDataState? {
        readableDatabase.rawQuery(
            "SELECT state_json FROM local_snapshots WHERE id = ?",
            arrayOf(snapshotId.toString())
        ).use { c ->
            if (c.moveToFirst()) {
                return runCatching {
                    json.decodeFromString<AlbaToraDataState>(c.getString(0))
                }.getOrNull()
            }
        }
        return null
    }

    companion object {
        private const val TAG = "AlbaToraDB"
        const val DATABASE_NAME = "albatora_local.db"
        const val DATABASE_VERSION = 3
        const val MAX_LOCAL_SNAPSHOTS = 7

        internal val compactJson: Json = Json {
            prettyPrint = false
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        @Volatile
        private var INSTANCE: AlbaToraDatabaseHelper? = null

        fun getInstance(context: Context): AlbaToraDatabaseHelper =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: AlbaToraDatabaseHelper(context.applicationContext, compactJson).also {
                    INSTANCE = it
                }
            }
    }
}
