package com.albatora.app.data

import android.content.Context
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.LocalSnapshotMeta
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class AlbaToraRepository(context: Context) {

    private val legacyJsonFile = File(context.applicationContext.filesDir, "albatora_state_v1.json")
    private val migratedMarkerFile = File(context.applicationContext.filesDir, "albatora_state_v1.json.migrated")

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val dbHelper = AlbaToraDatabaseHelper(context.applicationContext, json)

    fun load(): AlbaToraDataState {
        // 1. Primary ACID SQLite storage
        runCatching { dbHelper.loadState() }.getOrNull()?.let { return it }

        // 2. Lossless automatic migration from legacy flat JSON file
        if (legacyJsonFile.exists()) {
            val migrated = runCatching {
                val raw = legacyJsonFile.readText(Charsets.UTF_8)
                val decoded = json.decodeFromString<AlbaToraDataState>(raw)
                migrateLegacyState(raw, decoded).copy(schemaVersion = 2)
            }.getOrNull()

            if (migrated != null) {
                runCatching {
                    dbHelper.saveStateTransaction(migrated, snapshotReason = "JSON 자동 마이그레이션")
                    legacyJsonFile.renameTo(migratedMarkerFile)
                }
                return migrated
            }
        }

        // 3. Fresh install empty state
        return AlbaToraDataState.initialEmptyState().copy(schemaVersion = 2).also { initial ->
            runCatching { dbHelper.saveStateTransaction(initial) }
        }
    }

    fun save(state: AlbaToraDataState, snapshotReason: String? = null) {
        runCatching {
            dbHelper.saveStateTransaction(state.copy(schemaVersion = 2), snapshotReason = snapshotReason)
        }
    }

    fun listLocalSnapshots(): List<LocalSnapshotMeta> =
        runCatching { dbHelper.listLocalSnapshots() }.getOrDefault(emptyList())

    fun createLocalSnapshot(state: AlbaToraDataState, reason: String) {
        runCatching { dbHelper.insertSnapshot(state, reason) }
    }

    fun loadLocalSnapshot(snapshotId: Long): AlbaToraDataState? =
        runCatching { dbHelper.loadSnapshotState(snapshotId) }.getOrNull()

    fun exportToJson(state: AlbaToraDataState): String = json.encodeToString(state)

    fun importFromJson(rawJson: String): Result<AlbaToraDataState> = runCatching {
        val trimmed = rawJson.trim()
        val decoded = json.decodeFromString<AlbaToraDataState>(trimmed)
        migrateLegacyState(trimmed, decoded).copy(schemaVersion = 2)
    }

    companion object {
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

        fun mergeStates(current: AlbaToraDataState, imported: AlbaToraDataState): AlbaToraDataState {
            return current.copy(
                jobs = (current.jobs + imported.jobs).distinctBy { it.id },
                records = (current.records + imported.records).distinctBy { it.id },
                templates = (current.templates + imported.templates).distinctBy { it.id },
                tangibleItems = (current.tangibleItems + imported.tangibleItems).distinctBy { it.id },
                wishlistGoals = (current.wishlistGoals + imported.wishlistGoals).distinctBy { it.id },
                archivedGoals = (current.archivedGoals + imported.archivedGoals).distinctBy { it.id },
                schemaVersion = 2
            )
        }

        fun <T> retainLatestSnapshots(items: List<T>, maxKeep: Int = AlbaToraDatabaseHelper.MAX_LOCAL_SNAPSHOTS): List<T> {
            return if (items.size <= maxKeep) items else items.take(maxKeep)
        }
    }
}
