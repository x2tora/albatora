package com.albatora.app.data

import android.content.Context
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.BackupDiffSummary
import com.albatora.app.model.LocalSnapshotMeta

internal class AlbaBackupCoordinator(
    private val appContext: Context,
    private val repository: AlbaToraRepository,
    private val getState: () -> AlbaToraDataState,
    private val replaceState: (AlbaToraDataState) -> Unit,
    private val persistWithPreSnapshot: (
        before: AlbaToraDataState,
        next: AlbaToraDataState,
        preSnapshotReason: String
    ) -> Unit,
    private val updateWithPreSnapshot: (
        preSnapshotReason: String,
        transform: (AlbaToraDataState) -> AlbaToraDataState
    ) -> Unit,
    private val updateLastAutoBackupMillis: (Long) -> Unit
) {

    fun exportBackupJson(): String = repository.exportToJson(getState())

    fun previewBackupJson(rawJson: String): Result<AlbaToraDataState> =
        repository.importFromJson(rawJson)

    fun computeBackupDiff(imported: AlbaToraDataState): BackupDiffSummary =
        AlbaToraRepository.computeBackupDiff(getState(), imported)

    fun importBackupJson(rawJson: String): Result<Unit> {
        val result = repository.importFromJson(rawJson)
        return result.map { imported ->
            val beforeImport = getState()
            replaceState(imported)
            persistWithPreSnapshot(beforeImport, imported, "JSON 덮어쓰기 직전 자동 백업")
        }
    }

    fun mergeBackupJson(rawJson: String): Result<Unit> {
        val result = repository.importFromJson(rawJson)
        return result.map { imported ->
            updateWithPreSnapshot("JSON 병합 직전 자동 백업") { current ->
                AlbaToraRepository.mergeStates(current, imported)
            }
        }
    }

    fun listLocalSnapshots(): List<LocalSnapshotMeta> = repository.listLocalSnapshots()

    fun createLocalSnapshot(reason: String = "수동 스냅샷") {
        repository.createLocalSnapshot(getState(), reason)
    }

    fun restoreLocalSnapshot(snapshotId: Long): Result<Unit> = runCatching {
        val restored = repository.loadLocalSnapshot(snapshotId)
            ?: error("스냅샷을 찾을 수 없습니다.")
        val beforeRestore = getState()
        replaceState(restored)
        persistWithPreSnapshot(beforeRestore, restored, "스냅샷 복원 직전 자동 백업")
    }

    fun runAutoBackupNow(): Result<String> {
        val treeUri = getState().settings.autoBackupTreeUri
            ?: return Result.failure(IllegalStateException("자동 백업 폴더가 설정되지 않았습니다."))
        val rawJson = exportBackupJson()
        return AutoBackupManager.writeBackupToTree(appContext, treeUri, rawJson).onSuccess {
            updateLastAutoBackupMillis(System.currentTimeMillis())
        }
    }

    fun readLatestAutoBackup(): Result<String> {
        val treeUri = getState().settings.autoBackupTreeUri
            ?: return Result.failure(IllegalStateException("자동 백업 폴더가 설정되지 않았습니다."))
        return AutoBackupManager.readLatestBackupFromTree(appContext, treeUri)
    }

    fun resetAllData() {
        val beforeReset = getState()
        val fresh = AlbaToraDataState.initialEmptyState().copy(
            settings = beforeReset.settings,
            schemaVersion = 2
        )
        replaceState(fresh)
        persistWithPreSnapshot(beforeReset, fresh, "초기화 직전 자동 백업")
    }
}
