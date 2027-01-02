package com.albatora.app.data

import android.content.Context
import android.util.Log
import com.albatora.app.model.ActiveStopwatchSession
import com.albatora.app.model.ActualSettlementRecord
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.AppSettings
import com.albatora.app.model.ArchivedGoalAchievement
import com.albatora.app.model.BackupDiffSummary
import com.albatora.app.model.Job
import com.albatora.app.model.LocalSnapshotMeta
import com.albatora.app.model.ScheduledShiftRuntime
import com.albatora.app.model.ShortTermTemplate
import com.albatora.app.model.TangibleItem
import com.albatora.app.model.WishlistGoal
import com.albatora.app.model.WorkRecord
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class AlbaToraRepository(context: Context) {

    private val legacyJsonFile = File(context.applicationContext.filesDir, "albatora_state_v1.json")
    private val migratedMarkerFile = File(context.applicationContext.filesDir, "albatora_state_v1.json.migrated")

    private val exportJson = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val dbHelper = AlbaToraDatabaseHelper.getInstance(context.applicationContext)

    private inline fun dbWrite(op: String, block: () -> Unit) {
        runCatching(block).onFailure { err ->
            Log.e(TAG, "DB write failed during $op", err)
        }
    }

    fun load(): AlbaToraDataState {
        // 1. Primary ACID SQLite storage
        val loadResult = runCatching { dbHelper.loadState() }
        val loadedState = loadResult.getOrNull()
        if (loadedState != null) return loadedState

        // Guard against ever wiping SQLite with an empty state when loadState() threw or rows exist.
        val dbHasRows = if (loadResult.isFailure) {
            true
        } else {
            runCatching { dbHelper.hasStoredState() || dbHelper.hasAnyDataRows() }.getOrDefault(true)
        }
        if (loadResult.isFailure || dbHasRows) {
            val cause = loadResult.exceptionOrNull()
            Log.e(TAG, "Primary SQLite load failed or returned null while rows exist; attempting snapshot recovery", cause)
            val recovered = listLocalSnapshots().firstNotNullOfOrNull { meta ->
                loadLocalSnapshot(meta.id)
            }
            if (recovered != null) {
                Log.w(TAG, "Recovered state from latest valid local snapshot without overwriting DB with empty state")
                return recovered.copy(schemaVersion = 3)
            }
            throw IllegalStateException(
                "데이터베이스를 불러오지 못했습니다. 기존 데이터 보호를 위해 초기화를 중단합니다.",
                cause
            )
        }

        // 2. Lossless automatic migration from legacy flat JSON file (DB is genuinely empty)
        if (legacyJsonFile.exists()) {
            val migrated = runCatching {
                val raw = legacyJsonFile.readText(Charsets.UTF_8)
                val decoded = exportJson.decodeFromString<AlbaToraDataState>(raw)
                migrateLegacyState(raw, decoded).copy(schemaVersion = 3)
            }.getOrNull()

            if (migrated != null) {
                dbWrite("legacyJsonMigration") {
                    dbHelper.saveStateTransaction(migrated, snapshotReason = "JSON 자동 마이그레이션")
                    legacyJsonFile.renameTo(migratedMarkerFile)
                }
                return migrated
            }
        }

        // 3. Fresh install empty state (only when DB is confirmed empty and no legacy JSON exists)
        return AlbaToraDataState.initialEmptyState().copy(schemaVersion = 3).also { initial ->
            dbWrite("initialSave") { dbHelper.saveStateTransaction(initial) }
        }
    }

    fun save(state: AlbaToraDataState, snapshotReason: String? = null) {
        dbWrite("save") {
            dbHelper.saveStateTransaction(state.copy(schemaVersion = 3), snapshotReason = snapshotReason)
        }
    }

    fun upsertJob(job: Job, sortOrder: Int) {
        dbWrite("upsertJob(${job.id})") { dbHelper.upsertJob(job, sortOrder) }
    }

    fun deleteJobRow(
        jobId: String,
        deleteRecords: Boolean = false,
        stopwatchIdsToDelete: Collection<String> = emptyList(),
        runtimeKeysToDelete: Collection<String> = emptyList(),
        preSnapshotState: AlbaToraDataState? = null,
        preSnapshotReason: String? = null
    ) {
        dbWrite("deleteJobRow($jobId)") {
            dbHelper.deleteJobRow(
                jobId = jobId,
                deleteRecords = deleteRecords,
                stopwatchIdsToDelete = stopwatchIdsToDelete,
                runtimeKeysToDelete = runtimeKeysToDelete,
                preSnapshotState = preSnapshotState,
                preSnapshotReason = preSnapshotReason
            )
        }
    }

    fun upsertRecord(record: WorkRecord) {
        dbWrite("upsertRecord(${record.id})") { dbHelper.upsertRecord(record) }
    }

    fun upsertRecords(records: Collection<WorkRecord>) {
        dbWrite("upsertRecords(${records.size})") { dbHelper.upsertRecords(records) }
    }

    fun deleteRecordRow(
        recordId: String,
        snapshotState: AlbaToraDataState? = null,
        snapshotReason: String? = null
    ) {
        dbWrite("deleteRecordRow($recordId)") {
            dbHelper.deleteRecordRow(recordId, snapshotState, snapshotReason)
        }
    }

    fun deleteRecordRows(
        recordIds: Collection<String>,
        preSnapshotState: AlbaToraDataState? = null,
        preSnapshotReason: String? = null
    ) {
        dbWrite("deleteRecordRows(${recordIds.size})") {
            dbHelper.deleteRecordRows(recordIds, preSnapshotState, preSnapshotReason)
        }
    }

    fun upsertTemplate(template: ShortTermTemplate, sortOrder: Int) {
        dbWrite("upsertTemplate(${template.id})") { dbHelper.upsertTemplate(template, sortOrder) }
    }

    fun deleteTemplateRow(templateId: String) {
        dbWrite("deleteTemplateRow($templateId)") { dbHelper.deleteTemplateRow(templateId) }
    }

    fun upsertTangibleItem(item: TangibleItem, sortOrder: Int, updatedSettings: AppSettings? = null) {
        dbWrite("upsertTangibleItem(${item.id})") { dbHelper.upsertTangibleItem(item, sortOrder, updatedSettings) }
    }

    fun deleteTangibleItemRow(itemId: String, updatedSettings: AppSettings? = null) {
        dbWrite("deleteTangibleItemRow($itemId)") { dbHelper.deleteTangibleItemRow(itemId, updatedSettings) }
    }

    fun upsertWishlistGoal(goal: WishlistGoal, sortOrder: Int) {
        dbWrite("upsertWishlistGoal(${goal.id})") { dbHelper.upsertWishlistGoal(goal, sortOrder) }
    }

    fun deleteWishlistGoalRow(goalId: String) {
        dbWrite("deleteWishlistGoalRow($goalId)") { dbHelper.deleteWishlistGoalRow(goalId) }
    }

    fun archiveWishlistGoalRows(goalId: String, archivedGoals: List<ArchivedGoalAchievement>) {
        dbWrite("archiveWishlistGoalRows($goalId)") { dbHelper.archiveWishlistGoalRows(goalId, archivedGoals) }
    }

    fun deleteArchivedGoalRow(archiveId: String) {
        dbWrite("deleteArchivedGoalRow($archiveId)") { dbHelper.deleteArchivedGoalRow(archiveId) }
    }

    fun upsertActualSettlement(record: ActualSettlementRecord) {
        dbWrite("upsertActualSettlement(${record.id})") { dbHelper.upsertActualSettlement(record) }
    }

    fun deleteActualSettlementRow(id: String) {
        dbWrite("deleteActualSettlementRow($id)") { dbHelper.deleteActualSettlementRow(id) }
    }

    fun upsertStopwatch(session: ActiveStopwatchSession) {
        dbWrite("upsertStopwatch(${session.id})") { dbHelper.upsertStopwatch(session) }
    }

    fun deleteStopwatchRow(stopwatchId: String) {
        dbWrite("deleteStopwatchRow($stopwatchId)") { dbHelper.deleteStopwatchRow(stopwatchId) }
    }

    fun clockOutStopwatchTx(stopwatchId: String, record: WorkRecord) {
        dbWrite("clockOutStopwatchTx($stopwatchId)") { dbHelper.clockOutStopwatchTx(stopwatchId, record) }
    }

    fun upsertScheduledRuntime(runtime: ScheduledShiftRuntime) {
        dbWrite("upsertScheduledRuntime(${runtime.key})") { dbHelper.upsertScheduledRuntime(runtime) }
    }

    fun deleteScheduledRuntimeRow(runtimeKey: String) {
        dbWrite("deleteScheduledRuntimeRow($runtimeKey)") { dbHelper.deleteScheduledRuntimeRow(runtimeKey) }
    }

    fun deleteScheduledRuntimeRows(runtimeKeys: Collection<String>) {
        dbWrite("deleteScheduledRuntimeRows(${runtimeKeys.size})") { dbHelper.deleteScheduledRuntimeRows(runtimeKeys) }
    }

    fun clockOutScheduledTx(runtime: ScheduledShiftRuntime, record: WorkRecord?) {
        dbWrite("clockOutScheduledTx(${runtime.key})") { dbHelper.clockOutScheduledTx(runtime, record) }
    }

    fun saveSettingsRow(settings: AppSettings) {
        dbWrite("saveSettingsRow") { dbHelper.saveSettingsRow(settings) }
    }

    fun listLocalSnapshots(): List<LocalSnapshotMeta> =
        runCatching { dbHelper.listLocalSnapshots() }
            .onFailure { Log.e(TAG, "Failed to list local snapshots", it) }
            .getOrDefault(emptyList())

    fun createLocalSnapshot(state: AlbaToraDataState, reason: String) {
        dbWrite("createLocalSnapshot") { dbHelper.insertSnapshot(state, reason) }
    }

    fun loadLocalSnapshot(snapshotId: Long): AlbaToraDataState? =
        runCatching { dbHelper.loadSnapshotState(snapshotId) }
            .onFailure { Log.e(TAG, "Failed to load local snapshot $snapshotId", it) }
            .getOrNull()

    fun exportToJson(state: AlbaToraDataState): String = exportJson.encodeToString(state)

    fun importFromJson(rawJson: String): Result<AlbaToraDataState> = runCatching {
        val trimmed = rawJson.trim()
        val decoded = exportJson.decodeFromString<AlbaToraDataState>(trimmed)
        migrateLegacyState(trimmed, decoded).copy(schemaVersion = 3)
    }

    companion object {
        private const val TAG = "AlbaToraRepository"

        /**
         * Upgrades legacy JSON snapshots that predate onboardingCompleted so existing
         * users with saved data skip first-run onboarding automatically.
         */
        fun migrateLegacyState(rawJson: String, decoded: AlbaToraDataState): AlbaToraDataState {
            val hasExplicitFlag = rawJson.contains("\"onboardingCompleted\"")
            val hasExistingData = decoded.jobs.isNotEmpty() ||
                decoded.records.isNotEmpty() ||
                decoded.templates.isNotEmpty() ||
                decoded.wishlistGoals.isNotEmpty()
            return if (!hasExplicitFlag && hasExistingData) {
                decoded.copy(settings = decoded.settings.copy(onboardingCompleted = true))
            } else {
                decoded
            }
        }

        /**
         * Merges an imported backup into current state so imported updates win on matching IDs
         * (consistent with [computeBackupDiff]), while keeping local-only items intact.
         */
        fun mergeStates(current: AlbaToraDataState, imported: AlbaToraDataState): AlbaToraDataState {
            return current.copy(
                jobs = (imported.jobs + current.jobs).distinctBy { it.id },
                records = (imported.records + current.records).distinctBy { it.id },
                templates = (imported.templates + current.templates).distinctBy { it.id },
                tangibleItems = (imported.tangibleItems + current.tangibleItems).distinctBy { it.id },
                wishlistGoals = (imported.wishlistGoals + current.wishlistGoals).distinctBy { it.id },
                archivedGoals = (imported.archivedGoals + current.archivedGoals).distinctBy { it.id },
                actualSettlements = (imported.actualSettlements + current.actualSettlements).distinctBy { it.id },
                schemaVersion = 3
            )
        }

        fun computeBackupDiff(
            current: AlbaToraDataState,
            imported: AlbaToraDataState
        ): BackupDiffSummary {
            fun <T> diffCount(
                curList: List<T>,
                impList: List<T>,
                idSelector: (T) -> String
            ): Triple<Int, Int, Int> {
                val curMap = curList.associateBy(idSelector)
                var added = 0
                var updated = 0
                var unchanged = 0
                for (item in impList) {
                    val existing = curMap[idSelector(item)]
                    when {
                        existing == null -> added++
                        existing == item -> unchanged++
                        else -> updated++
                    }
                }
                return Triple(added, updated, unchanged)
            }

            val (jobAdd, jobUpd, jobSame) = diffCount(current.jobs, imported.jobs) { it.id }
            val (recAdd, recUpd, recSame) = diffCount(current.records, imported.records) { it.id }
            val (goalAdd, goalUpd, goalSame) = diffCount(current.wishlistGoals, imported.wishlistGoals) { it.id }
            val (stlAdd, stlUpd, stlSame) = diffCount(current.actualSettlements, imported.actualSettlements) { it.id }
            val detail = "근무지 ${imported.jobs.size} · 기록 ${imported.records.size} · 목표 ${imported.wishlistGoals.size}"
            return BackupDiffSummary(
                added = jobAdd + recAdd + goalAdd + stlAdd,
                updated = jobUpd + recUpd + goalUpd + stlUpd,
                unchanged = jobSame + recSame + goalSame + stlSame,
                detailLabel = detail
            )
        }

        fun <T> retainLatestSnapshots(items: List<T>, maxKeep: Int = AlbaToraDatabaseHelper.MAX_LOCAL_SNAPSHOTS): List<T> {
            return if (items.size <= maxKeep) items else items.take(maxKeep)
        }
    }
}
