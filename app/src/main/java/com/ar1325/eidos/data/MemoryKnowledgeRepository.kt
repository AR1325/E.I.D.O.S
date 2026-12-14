package com.ar1325.eidos.data

import com.ar1325.eidos.data.local.EpistemicStatuses
import com.ar1325.eidos.data.local.MemoryDao
import com.ar1325.eidos.data.local.MemoryEvidenceDao
import com.ar1325.eidos.data.local.MemoryEvidenceEntity
import com.ar1325.eidos.data.local.MemoryRelationshipDao
import com.ar1325.eidos.data.local.MemoryRelationshipEntity
import com.ar1325.eidos.data.local.RelationshipStatuses
import com.ar1325.eidos.data.local.RelationshipTypes
import com.ar1325.eidos.data.local.SourceDao
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.util.UUID

class MemoryKnowledgeRepository(
    private val memoryDao: MemoryDao,
    private val sourceDao: SourceDao,
    private val relationshipDao: MemoryRelationshipDao,
    private val evidenceDao: MemoryEvidenceDao,
    private val transactionRunner: TransactionRunner
) {
    fun observeRelationships(memoryId: Long): Flow<List<MemoryRelationshipEntity>> =
        relationshipDao.observeForMemory(memoryId)

    fun pagedRelationships(memoryId: Long): Flow<PagingData<MemoryRelationshipEntity>> = Pager(
        config = PagingConfig(
            pageSize = 20,
            initialLoadSize = 20,
            prefetchDistance = 5,
            enablePlaceholders = false,
            maxSize = 60
        ),
        pagingSourceFactory = { relationshipDao.pagingForMemory(memoryId) }
    ).flow

    fun observeRelationshipCount(memoryId: Long): Flow<Int> =
        relationshipDao.observeCountForMemory(memoryId)

    fun observeRelationshipExists(
        fromMemoryId: Long,
        toMemoryId: Long,
        relationshipType: String
    ): Flow<Boolean> = relationshipDao.observeRelationshipExists(
        fromMemoryId,
        toMemoryId,
        relationshipType
    )

    fun observeAllRelationships(): Flow<List<MemoryRelationshipEntity>> =
        relationshipDao.observeAll()

    fun observeRelationshipsForMemories(memoryIds: List<Long>): Flow<List<MemoryRelationshipEntity>> {
        val distinctIds = memoryIds.distinct()
        return if (distinctIds.isEmpty()) {
            flowOf(emptyList())
        } else {
            relationshipDao.observeForMemories(distinctIds)
        }
    }

    fun observeEvidence(memoryId: Long): Flow<List<MemoryEvidenceEntity>> =
        evidenceDao.observeForMemory(memoryId)

    suspend fun createRelationship(
        fromMemoryId: Long,
        toMemoryId: Long,
        relationshipType: String,
        note: String? = null
    ): MemoryRelationshipEntity = saveRelationship(
        fromMemoryId = fromMemoryId,
        toMemoryId = toMemoryId,
        relationshipType = relationshipType,
        note = note,
        createdBy = "user",
        status = RelationshipStatuses.CONFIRMED
    )

    suspend fun proposeRelationship(
        fromMemoryId: Long,
        toMemoryId: Long,
        relationshipType: String,
        note: String? = null
    ): MemoryRelationshipEntity = saveRelationship(
        fromMemoryId = fromMemoryId,
        toMemoryId = toMemoryId,
        relationshipType = relationshipType,
        note = note,
        createdBy = "system",
        status = RelationshipStatuses.PROPOSED
    )

    suspend fun reviewRelationship(relationshipId: String, accepted: Boolean) {
        transactionRunner.withTransaction {
            val relationship = relationshipDao.findById(relationshipId)
                ?: throw IllegalArgumentException("La relación ya no existe.")
            require(relationship.status == RelationshipStatuses.PROPOSED) {
                "Solo se pueden revisar relaciones propuestas."
            }
            val newStatus = if (accepted) {
                RelationshipStatuses.CONFIRMED
            } else {
                RelationshipStatuses.REJECTED
            }
            check(relationshipDao.updateStatus(relationshipId, newStatus) == 1) {
                "No se pudo actualizar el estado de la relación."
            }
        }
    }

    suspend fun addEvidence(
        memoryId: Long,
        sourceId: String?,
        evidenceType: String,
        locator: String? = null,
        excerpt: String? = null,
        note: String? = null,
        epistemicStatus: String = EpistemicStatuses.OBSERVED
    ): MemoryEvidenceEntity = transactionRunner.withTransaction {
        require(memoryDao.findById(memoryId) != null) {
            "El recuerdo asociado no existe."
        }
        if (sourceId != null) {
            val source = sourceDao.findById(sourceId)
                ?: throw IllegalArgumentException("La fuente asociada no existe.")
            require(!source.sensitive) {
                "No se puede copiar evidencia de una fuente clasificada como sensible."
            }
        }
        require(evidenceType.isNotBlank()) { "El tipo de evidencia es obligatorio." }
        require(epistemicStatus in EpistemicStatuses.all) {
            "El estado epistémico no es válido."
        }

        val evidence = MemoryEvidenceEntity(
            id = UUID.randomUUID().toString(),
            memoryId = memoryId,
            sourceId = sourceId,
            evidenceType = evidenceType.trim(),
            locator = locator?.trim()?.ifBlank { null },
            excerpt = excerpt?.trim()?.ifBlank { null },
            note = note?.trim()?.ifBlank { null },
            epistemicStatus = epistemicStatus,
            createdAt = System.currentTimeMillis()
        )
        evidenceDao.insert(evidence)
        evidence
    }

    private suspend fun saveRelationship(
        fromMemoryId: Long,
        toMemoryId: Long,
        relationshipType: String,
        note: String?,
        createdBy: String,
        status: String
    ): MemoryRelationshipEntity = transactionRunner.withTransaction {
        require(fromMemoryId != toMemoryId) {
            "Un recuerdo no puede relacionarse consigo mismo."
        }
        require(relationshipType in RelationshipTypes.all) {
            "El tipo de relación no está reconocido."
        }
        require(memoryDao.findById(fromMemoryId) != null) {
            "El recuerdo de origen no existe."
        }
        require(memoryDao.findById(toMemoryId) != null) {
            "El recuerdo de destino no existe."
        }

        val relationship = MemoryRelationshipEntity(
            id = UUID.randomUUID().toString(),
            fromMemoryId = fromMemoryId,
            toMemoryId = toMemoryId,
            relationshipType = relationshipType,
            status = status,
            createdBy = createdBy,
            createdAt = System.currentTimeMillis(),
            note = note?.trim()?.ifBlank { null }
        )
        relationshipDao.insert(relationship)
        relationship
    }
}
