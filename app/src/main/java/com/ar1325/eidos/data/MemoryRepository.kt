package com.ar1325.eidos.data

import com.ar1325.eidos.data.local.EpistemicStatuses
import com.ar1325.eidos.data.local.MemoryDao
import com.ar1325.eidos.data.local.MemoryEntity
import com.ar1325.eidos.data.local.MemoryRevisionDao
import com.ar1325.eidos.data.local.MemoryRevisionEntity
import com.ar1325.eidos.data.local.MemoryTypes
import kotlinx.coroutines.flow.Flow
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.sqlite.db.SimpleSQLiteQuery
import java.text.Normalizer
import java.util.Locale
import java.util.UUID

data class MemoryDraft(
    val title: String,
    val content: String,
    val memoryType: String = MemoryTypes.NOTE,
    val epistemicStatus: String = EpistemicStatuses.ASSERTED,
    val sensitive: Boolean = false
)

class MemoryRepository(
    private val dao: MemoryDao,
    private val revisionDao: MemoryRevisionDao,
    private val transactionRunner: TransactionRunner
) {
    fun observeMemories(query: String): Flow<List<MemoryEntity>> {
        val expression = ftsExpression(query)
        val sql = if (expression.isBlank()) {
            "SELECT * FROM memories WHERE deletedAt IS NULL ORDER BY updatedAt DESC"
        } else {
            "SELECT * FROM memories WHERE deletedAt IS NULL AND sensitive = 0 AND id IN (" +
                "SELECT rowid FROM memories_fts WHERE memories_fts MATCH ?) " +
                "ORDER BY updatedAt DESC"
        }
        val args = if (expression.isBlank()) emptyArray() else arrayOf(expression)
        return dao.observeMemories(SimpleSQLiteQuery(sql, args))
    }

    fun pagedMemories(query: String): Flow<PagingData<MemoryEntity>> {
        val expression = ftsExpression(query)
        val sql = buildString {
            append("SELECT * FROM memories WHERE deletedAt IS NULL")
            if (expression.isNotBlank()) {
                append(
                    " AND sensitive = 0 AND id IN (" +
                        "SELECT rowid FROM memories_fts WHERE memories_fts MATCH ?)"
                )
            }
            append(" ORDER BY updatedAt DESC, id DESC")
        }
        val args = if (expression.isBlank()) emptyArray() else arrayOf(expression)
        val pagingQuery = SimpleSQLiteQuery(sql, args)
        return Pager(
            config = PagingConfig(
                pageSize = 40,
                initialLoadSize = 40,
                prefetchDistance = 8,
                enablePlaceholders = false,
                maxSize = 120
            ),
            pagingSourceFactory = { dao.pagingMemories(pagingQuery) }
        ).flow
    }

    fun observeMemoryCount(query: String): Flow<Int> {
        val expression = ftsExpression(query)
        val sql = buildString {
            append("SELECT COUNT(*) FROM memories WHERE deletedAt IS NULL")
            if (expression.isNotBlank()) {
                append(
                    " AND sensitive = 0 AND id IN (" +
                        "SELECT rowid FROM memories_fts WHERE memories_fts MATCH ?)"
                )
            }
        }
        val args = if (expression.isBlank()) emptyArray() else arrayOf(expression)
        return dao.observeMemoryCount(SimpleSQLiteQuery(sql, args))
    }

    fun observeRecentMemories(limit: Int): Flow<List<MemoryEntity>> {
        require(limit > 0) { "El límite de recuerdos debe ser positivo." }
        return dao.observeRecentMemories(limit)
    }

    suspend fun findMemoriesByIds(ids: List<Long>): List<MemoryEntity> =
        ids.distinct().chunked(900).flatMap { batch -> dao.findByIds(batch) }

    fun observeRevisions(memoryId: Long): Flow<List<MemoryRevisionEntity>> =
        revisionDao.observeRevisions(memoryId)

    suspend fun save(
        id: Long?,
        title: String,
        content: String,
        createdAt: Long?,
        memoryType: String? = null,
        epistemicStatus: String? = null,
        sensitive: Boolean? = null
    ): Long = transactionRunner.withTransaction {
        saveInsideTransaction(id, title, content, createdAt, memoryType, epistemicStatus, sensitive)
    }

    /**
     * Persists a group of captures in one database transaction.
     */
    suspend fun saveBatch(drafts: List<MemoryDraft>): List<Long> {
        val validDrafts = drafts.filter { it.title.isNotBlank() || it.content.isNotBlank() }
        if (validDrafts.isEmpty()) return emptyList()

        return transactionRunner.withTransaction {
            validDrafts.map { draft ->
                saveInsideTransaction(
                    id = null,
                    title = draft.title,
                    content = draft.content,
                    createdAt = null,
                    memoryType = draft.memoryType,
                    epistemicStatus = draft.epistemicStatus,
                    sensitive = draft.sensitive
                )
            }
        }
    }

    private suspend fun saveInsideTransaction(
        id: Long?,
        title: String,
        content: String,
        createdAt: Long?,
        memoryType: String?,
        epistemicStatus: String?,
        sensitive: Boolean?
    ): Long {
        val existing = id?.let { requestedId ->
            dao.findById(requestedId)
                ?: throw IllegalArgumentException("El recuerdo solicitado ya no existe.")
        }
        val cleanTitle = title.trim().ifBlank { "Sin título" }
        val cleanContent = content.trim()
        val selectedType = memoryType?.takeIf { it in MemoryTypes.all }
            ?: existing?.memoryType ?: MemoryTypes.NOTE
        val selectedStatus = epistemicStatus?.takeIf { it in EpistemicStatuses.all }
            ?: existing?.epistemicStatus ?: EpistemicStatuses.ASSERTED
        val selectedSensitive = sensitive ?: existing?.sensitive ?: false

        if (
            existing != null &&
            existing.title == cleanTitle &&
            existing.content == cleanContent &&
            existing.memoryType == selectedType &&
            existing.epistemicStatus == selectedStatus &&
            existing.sensitive == selectedSensitive
        ) {
            return existing.id
        }

        val wallClockNow = System.currentTimeMillis()
        val now = maxOf(wallClockNow, (existing?.validFrom ?: (wallClockNow - 1L)) + 1L)

        if (existing != null) {
            existing.currentRevisionId?.let { currentRevisionId ->
                check(
                    revisionDao.closeValidityInterval(
                        revisionId = currentRevisionId,
                        memoryId = existing.id,
                        validTo = now
                    ) == 1
                ) {
                    "No se pudo cerrar el período de validez de la versión anterior."
                }
            }
        }

        val draft = if (existing == null) {
            val creationTime = createdAt ?: now
            MemoryEntity(
                uuid = UUID.randomUUID().toString(),
                workspaceId = "default",
                memoryType = selectedType,
                title = cleanTitle,
                content = cleanContent,
                normalizedContent = normalize(cleanTitle + " " + cleanContent),
                sourceId = null,
                epistemicStatus = selectedStatus,
                interpretationConfidence = null,
                createdAt = creationTime,
                updatedAt = now,
                recordedAt = now,
                validFrom = creationTime,
                validTo = null,
                currentRevisionId = null,
                deletedAt = null,
                sensitive = selectedSensitive
            )
        } else {
            existing.copy(
                memoryType = selectedType,
                title = cleanTitle,
                content = cleanContent,
                normalizedContent = normalize(cleanTitle + " " + cleanContent),
                epistemicStatus = selectedStatus,
                updatedAt = now,
                recordedAt = now,
                validFrom = now,
                validTo = null,
                sensitive = selectedSensitive
            )
        }

        val persisted = if (existing == null) {
            draft.copy(id = dao.insert(draft))
        } else {
            dao.update(draft)
            draft
        }

        val revision = MemoryRevisionEntity(
            revisionId = UUID.randomUUID().toString(),
            memoryId = persisted.id,
            revisionNumber = revisionDao.nextRevisionNumber(persisted.id),
            title = persisted.title,
            content = persisted.content,
            author = "user",
            reason = if (existing == null) "Creación inicial" else "Edición manual",
            recordedAt = now,
            validFrom = persisted.validFrom,
            validTo = null,
            epistemicStatus = persisted.epistemicStatus,
            interpretationConfidence = persisted.interpretationConfidence
        )
        revisionDao.insert(revision)
        dao.update(persisted.copy(currentRevisionId = revision.revisionId))
        return persisted.id
    }

    suspend fun delete(memory: MemoryEntity) {
        dao.delete(memory)
    }

    private fun normalize(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT)
            .trim()
            .replace(Regex("\\s+"), " ")

    private fun ftsExpression(value: String): String {
        val tokens = value.lowercase(Locale.ROOT)
            .split(Regex("\\s+"))
            .map { token -> token.replace(Regex("[^\\p{L}\\p{N}_]"), "") }
            .filter { it.isNotBlank() }
            .distinct()
        return tokens.joinToString(" AND ") { token ->
            "\"" + token.replace("\"", "\"\"") + "\"*"
        }
    }
}
