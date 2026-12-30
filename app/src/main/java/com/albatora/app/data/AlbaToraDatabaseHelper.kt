package com.albatora.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import com.albatora.app.model.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class AlbaToraDatabaseHelper(
    context: Context,
    private val json: Json
) : SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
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
            "active_stopwatches", "scheduled_runtimes"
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
            activeStopwatches = activeStopwatches,
            scheduledRuntimes = scheduledRuntimes,
            settings = settings ?: AppSettings(),
            schemaVersion = 2
        )
    }

    fun saveStateTransaction(
        state: AlbaToraDataState,
        snapshotReason: String? = null
    ) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("jobs", null, null)
            state.jobs.forEachIndexed { idx, job ->
                val cv = ContentValues().apply {
                    put("id", job.id)
                    put("sort_order", idx)
                    put("payload_json", json.encodeToString(job))
                }
                db.insertWithOnConflict("jobs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            db.delete("work_records", null, null)
            state.records.forEach { rec ->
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

            db.delete("templates", null, null)
            state.templates.forEachIndexed { idx, tpl ->
                val cv = ContentValues().apply {
                    put("id", tpl.id)
                    put("sort_order", idx)
                    put("payload_json", json.encodeToString(tpl))
                }
                db.insertWithOnConflict("templates", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            db.delete("tangible_items", null, null)
            state.tangibleItems.forEachIndexed { idx, item ->
                val cv = ContentValues().apply {
                    put("id", item.id)
                    put("sort_order", idx)
                    put("payload_json", json.encodeToString(item))
                }
                db.insertWithOnConflict("tangible_items", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            db.delete("wishlist_goals", null, null)
            state.wishlistGoals.forEachIndexed { idx, goal ->
                val cv = ContentValues().apply {
                    put("id", goal.id)
                    put("sort_order", idx)
                    put("payload_json", json.encodeToString(goal))
                }
                db.insertWithOnConflict("wishlist_goals", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            db.delete("archived_goals", null, null)
            state.archivedGoals.forEachIndexed { idx, goal ->
                val cv = ContentValues().apply {
                    put("id", goal.id)
                    put("sort_order", idx)
                    put("payload_json", json.encodeToString(goal))
                }
                db.insertWithOnConflict("archived_goals", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            db.delete("active_stopwatches", null, null)
            state.activeStopwatches.forEach { sw ->
                val cv = ContentValues().apply {
                    put("id", sw.id)
                    put("payload_json", json.encodeToString(sw))
                }
                db.insertWithOnConflict("active_stopwatches", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            db.delete("scheduled_runtimes", null, null)
            state.scheduledRuntimes.forEach { rt ->
                val cv = ContentValues().apply {
                    put("key_id", rt.key)
                    put("payload_json", json.encodeToString(rt))
                }
                db.insertWithOnConflict("scheduled_runtimes", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            val settingsCv = ContentValues().apply {
                put("id", 1)
                put("payload_json", json.encodeToString(state.settings))
            }
            db.insertWithOnConflict("app_settings", null, settingsCv, SQLiteDatabase.CONFLICT_REPLACE)

            if (snapshotReason != null) {
                insertSnapshotLocked(db, state, snapshotReason)
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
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
            put("state_json", json.encodeToString(state.copy(schemaVersion = 2)))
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
        const val DATABASE_VERSION = 2
        const val MAX_LOCAL_SNAPSHOTS = 7
    }
}
