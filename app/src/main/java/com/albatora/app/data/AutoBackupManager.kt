package com.albatora.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object AutoBackupManager {

    private const val BACKUP_PREFIX = "albatora_backup_"
    private const val LEGACY_BACKUP_PREFIX = "albatora_auto_backup_"
    private const val LATEST_FILE_NAME = "latest.json"
    private const val MAX_KEEP_FILES = 5

    fun persistTreePermission(context: Context, treeUri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
    }

    fun writeBackupToTree(
        context: Context,
        treeUriString: String,
        rawJson: String
    ): Result<String> = runCatching {
        val resolver = context.contentResolver
        val treeUri = Uri.parse(treeUriString)
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)

        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
        val fileName = "$BACKUP_PREFIX$stamp.json"
        val bytes = rawJson.toByteArray(Charsets.UTF_8)

        val createdUri = DocumentsContract.createDocument(
            resolver,
            parentDocUri,
            "application/json",
            fileName
        ) ?: error("백업 파일을 생성할 수 없습니다.")

        resolver.openOutputStream(createdUri)?.use { stream ->
            stream.write(bytes)
        } ?: error("백업 파일에 쓸 수 없습니다.")

        writeOrReplaceLatestJson(context, treeUri, treeDocId, parentDocUri, bytes)
        pruneOldBackups(context, treeUri, treeDocId)
        fileName
    }

    fun readLatestBackupFromTree(
        context: Context,
        treeUriString: String
    ): Result<String> = runCatching {
        val resolver = context.contentResolver
        val treeUri = Uri.parse(treeUriString)
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val children = listChildDocuments(context, treeUri, treeDocId)

        val targetDocId = children.firstOrNull { it.second == LATEST_FILE_NAME }?.first
            ?: children
                .filter { isTimestampedBackup(it.second) }
                .maxByOrNull { it.second }
                ?.first
            ?: error("백업 파일을 찾을 수 없습니다.")

        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, targetDocId)
        resolver.openInputStream(docUri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            ?: error("백업 파일을 읽을 수 없습니다.")
    }

    private fun writeOrReplaceLatestJson(
        context: Context,
        treeUri: Uri,
        treeDocId: String,
        parentDocUri: Uri,
        bytes: ByteArray
    ) {
        val resolver = context.contentResolver
        val existingLatest = listChildDocuments(context, treeUri, treeDocId)
            .filter { it.second == LATEST_FILE_NAME }

        val firstExisting = existingLatest.firstOrNull()
        if (firstExisting != null) {
            val existingUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, firstExisting.first)
            val updated = runCatching {
                resolver.openOutputStream(existingUri, "wt")?.use { it.write(bytes) } != null
            }.getOrDefault(false)
            if (updated) {
                existingLatest.drop(1).forEach { (dupId, _) ->
                    runCatching {
                        DocumentsContract.deleteDocument(
                            resolver,
                            DocumentsContract.buildDocumentUriUsingTree(treeUri, dupId)
                        )
                    }
                }
                return
            }
            existingLatest.forEach { (id, _) ->
                runCatching {
                    DocumentsContract.deleteDocument(
                        resolver,
                        DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                    )
                }
            }
        }

        val createdLatestUri = DocumentsContract.createDocument(
            resolver,
            parentDocUri,
            "application/json",
            LATEST_FILE_NAME
        ) ?: error("latest.json 파일을 생성할 수 없습니다.")

        resolver.openOutputStream(createdLatestUri)?.use { stream ->
            stream.write(bytes)
        } ?: error("latest.json 파일에 쓸 수 없습니다.")
    }

    private fun pruneOldBackups(context: Context, treeUri: Uri, treeDocId: String) {
        runCatching {
            val resolver = context.contentResolver
            val found = listChildDocuments(context, treeUri, treeDocId)
                .filter { isTimestampedBackup(it.second) }

            if (found.size > MAX_KEEP_FILES) {
                val toDelete = found.sortedBy { it.second }.dropLast(MAX_KEEP_FILES)
                for ((docId, _) in toDelete) {
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    DocumentsContract.deleteDocument(resolver, docUri)
                }
            }
        }
    }

    private fun listChildDocuments(
        context: Context,
        treeUri: Uri,
        treeDocId: String
    ): List<Pair<String, String>> {
        val resolver = context.contentResolver
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
        val found = mutableListOf<Pair<String, String>>()
        resolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME
            ),
            null,
            null,
            null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val docId = cursor.getString(0) ?: continue
                val name = cursor.getString(1) ?: continue
                found += docId to name
            }
        }
        return found
    }

    private fun isTimestampedBackup(fileName: String): Boolean =
        fileName.endsWith(".json") &&
            (fileName.startsWith(BACKUP_PREFIX) || fileName.startsWith(LEGACY_BACKUP_PREFIX))
}
