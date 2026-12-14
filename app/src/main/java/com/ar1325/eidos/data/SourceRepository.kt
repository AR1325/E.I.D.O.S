package com.ar1325.eidos.data

import com.ar1325.eidos.data.local.SourceChunkDao
import com.ar1325.eidos.data.local.SourceChunkEntity
import com.ar1325.eidos.data.local.SourceDao
import com.ar1325.eidos.data.local.SourceEntity
import com.ar1325.eidos.data.local.MemoryEvidenceDao
import kotlinx.coroutines.flow.Flow
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import java.util.UUID

data class SourceImportResult(
    val source: SourceEntity,
    val duplicate: Boolean,
    val chunkCount: Int
)

class SourceRepository(
    private val sourceDao: SourceDao,
    private val sourceChunkDao: SourceChunkDao,
    private val memoryEvidenceDao: MemoryEvidenceDao,
    private val storage: SourceStorage,
    private val transactionRunner: TransactionRunner
) {
    fun observeSources(): Flow<List<SourceEntity>> = sourceDao.observeSources()

    fun observeSourceCount(): Flow<Int> = sourceDao.observeSourceCount()

    fun pagedSources(): Flow<PagingData<SourceEntity>> = Pager(
        config = PagingConfig(
            pageSize = 24,
            initialLoadSize = 24,
            prefetchDistance = 6,
            enablePlaceholders = false,
            maxSize = 72
        ),
        pagingSourceFactory = { sourceDao.pagingSources() }
    ).flow
    fun pagedChunks(sourceId: String): Flow<PagingData<SourceChunkEntity>> = Pager(
        config = PagingConfig(pageSize = 24, initialLoadSize = 24, prefetchDistance = 6, enablePlaceholders = false, maxSize = 72),
        pagingSourceFactory = { sourceChunkDao.pagingChunks(sourceId) }
    ).flow

    suspend fun findSource(id: String): SourceEntity? = sourceDao.findById(id)

    suspend fun setSensitive(sourceId: String, sensitive: Boolean) {
        transactionRunner.withTransaction {
            val source = sourceDao.findById(sourceId)
                ?: throw IllegalArgumentException("La fuente ya no existe.")
            if (source.sensitive != sensitive) sourceDao.update(source.copy(sensitive = sensitive))
        }
    }

    suspend fun deleteSource(sourceId: String) {
        val privatePath = transactionRunner.withTransaction {
            val source = sourceDao.findById(sourceId)
                ?: throw IllegalArgumentException("La fuente ya no existe.")
            // Evidence excerpts are copies of source content, so they are purged as well.
            memoryEvidenceDao.deleteForSource(sourceId)
            // Remove child rows while the parent remains queryable by FTS delete triggers.
            sourceChunkDao.deleteForSource(sourceId)
            check(sourceDao.deleteById(sourceId) == 1) { "No se pudo eliminar el registro de la fuente." }
            source.privatePath
        }
        if (privatePath != null) storage.delete(privatePath)
    }

    suspend fun cleanupOrphanedFiles(): Int =
        storage.cleanupOrphans(sourceDao.allPrivatePaths().toSet())
    fun observeChunks(sourceId: String): Flow<List<SourceChunkEntity>> =
        sourceChunkDao.observeChunks(sourceId)

    suspend fun importDocument(uri: String, sensitive: Boolean = false): SourceImportResult {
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
            ingestionStatus = if (drafts.isEmpty()) "empty" else "ready",
            sensitive = sensitive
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
                if (duplicate != null) {
                    // A sensitive re-import upgrades the existing record rather than silently
                    // discarding the user's privacy choice.
                    if (sensitive && !duplicate.sensitive) {
                        duplicate.copy(sensitive = true).also { sourceDao.update(it) }
                    } else duplicate
                } else {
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
