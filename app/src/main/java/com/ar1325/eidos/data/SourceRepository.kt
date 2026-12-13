package com.ar1325.eidos.data

import com.ar1325.eidos.data.local.SourceChunkDao
import com.ar1325.eidos.data.local.SourceChunkEntity
import com.ar1325.eidos.data.local.SourceDao
import com.ar1325.eidos.data.local.SourceEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

data class SourceImportResult(
    val source: SourceEntity,
    val duplicate: Boolean,
    val chunkCount: Int
)

class SourceRepository(
    private val sourceDao: SourceDao,
    private val sourceChunkDao: SourceChunkDao,
    private val storage: SourceStorage,
    private val transactionRunner: TransactionRunner
) {
    fun observeSources(): Flow<List<SourceEntity>> = sourceDao.observeSources()
    suspend fun findSource(id: String): SourceEntity? = sourceDao.findById(id)
    fun observeChunks(sourceId: String): Flow<List<SourceChunkEntity>> =
        sourceChunkDao.observeChunks(sourceId)

    suspend fun importDocument(uri: String): SourceImportResult {
        require(uri.isNotBlank()) { "La ubicación del documento está vacía." }
        val sourceId = UUID.randomUUID().toString()
        val stored = storage.copyTextDocument(uri, sourceId)
        val now = System.currentTimeMillis()
        val drafts = TextChunker.split(stored.text)
        val source = SourceEntity(
            id = sourceId,
            sourceType = "document",
            displayName = stored.displayName,
            originalUri = uri,
            mimeType = stored.mimeType,
            sizeBytes = stored.sizeBytes,
            sha256 = stored.sha256,
            capturedAt = now,
            createdAt = now,
            privatePath = stored.privatePath,
            ingestionStatus = if (drafts.isEmpty()) "empty" else "ready"
        )
        val chunks = drafts.map { draft ->
            SourceChunkEntity(
                id = UUID.randomUUID().toString(),
                sourceId = sourceId,
                chunkIndex = draft.chunkIndex,
                content = draft.content,
                charStart = draft.charStart,
                charEnd = draft.charEnd,
                createdAt = now
            )
        }

        val persisted = try {
            transactionRunner.withTransaction {
                val duplicate = sourceDao.findBySha256(stored.sha256)
                if (duplicate != null) duplicate
                else {
                    sourceDao.insert(source)
                    if (chunks.isNotEmpty()) sourceChunkDao.insertAll(chunks)
                    source
                }
            }
        } catch (error: Throwable) {
            runCatching { storage.delete(stored.privatePath) }
            throw error
        }

        val duplicate = persisted.id != sourceId
        if (duplicate) runCatching { storage.delete(stored.privatePath) }
        return SourceImportResult(
            source = persisted,
            duplicate = duplicate,
            chunkCount = if (duplicate) 0 else chunks.size
        )
    }
}
