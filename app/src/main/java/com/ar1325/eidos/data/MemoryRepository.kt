package com.ar1325.eidos.data

import com.ar1325.eidos.data.local.EpistemicStatuses
import com.ar1325.eidos.data.local.MemoryDao
import com.ar1325.eidos.data.local.MemoryEntity
import com.ar1325.eidos.data.local.MemoryRevisionDao
import com.ar1325.eidos.data.local.MemoryRevisionEntity
import com.ar1325.eidos.data.local.MemoryTypes
import kotlinx.coroutines.flow.Flow
import java.util.Locale
import java.util.UUID

class MemoryRepository(
    private val dao: MemoryDao,
    private val revisionDao: MemoryRevisionDao,
    private val transactionRunner: TransactionRunner
) {
    fun observeMemories(query: String): Flow<List<MemoryEntity>> =
        dao.observeMemories(normalize(query))

    fun observeRevisions(memoryId: Long): Flow<List<MemoryRevisionEntity>> =
        revisionDao.observeRevisions(memoryId)

    suspend fun save(
        id: Long?,
        title: String,
        content: String,
        createdAt: Long?,
        memoryType: String? = null,
        epistemicStatus: String? = null
    ): Long = transactionRunner.withTransaction {
        val existing = id?.let { requestedId ->
            dao.findById(requestedId)
                ?: throw IllegalArgumentException("El recuerdo solicitado ya no existe.")
        }
        val now = System.currentTimeMillis()
        val cleanTitle = title.trim().ifBlank { "Sin título" }
        val cleanContent = content.trim()
        val selectedType = memoryType?.takeIf { it in MemoryTypes.all }
            ?: existing?.memoryType ?: MemoryTypes.NOTE
        val selectedStatus = epistemicStatus?.takeIf { it in EpistemicStatuses.all }
            ?: existing?.epistemicStatus ?: EpistemicStatuses.ASSERTED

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
                sensitive = false
            )
        } else {
            existing.copy(
                memoryType = selectedType,
                title = cleanTitle,
                content = cleanContent,
                normalizedContent = normalize(cleanTitle + " " + cleanContent),
                epistemicStatus = selectedStatus,
                updatedAt = now,
                recordedAt = now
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
            validTo = persisted.validTo,
            epistemicStatus = persisted.epistemicStatus,
            interpretationConfidence = persisted.interpretationConfidence
        )
        revisionDao.insert(revision)
        dao.update(persisted.copy(currentRevisionId = revision.revisionId))
        persisted.id
    }

    suspend fun delete(memory: MemoryEntity) {
        dao.delete(memory)
    }

    private fun normalize(value: String): String =
        value.trim().lowercase(Locale.ROOT)
}
