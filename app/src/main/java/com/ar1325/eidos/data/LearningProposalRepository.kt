package com.ar1325.eidos.data

import com.ar1325.eidos.data.local.LearningProposalDao
import com.ar1325.eidos.data.local.LearningProposalEntity
import com.ar1325.eidos.data.local.LearningProposalTypes
import com.ar1325.eidos.data.local.MemoryDao
import com.ar1325.eidos.data.local.ProposalStatuses
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class LearningProposalRepository(
    private val proposalDao: LearningProposalDao,
    private val memoryDao: MemoryDao
) {
    fun observe(status: String? = null): Flow<List<LearningProposalEntity>> {
        require(status == null || status in ProposalStatuses.all) {
            "Estado de propuesta no válido."
        }
        return proposalDao.observe(status)
    }

    suspend fun propose(
        proposalType: String,
        proposedValue: String,
        rationale: String,
        evidenceSummary: String,
        targetMemoryId: Long? = null,
        confidence: Double? = null
    ): String {
        require(proposalType in LearningProposalTypes.all) { "Tipo de propuesta no válido." }
        require(proposedValue.isNotBlank()) { "La propuesta no puede estar vacía." }
        require(rationale.isNotBlank()) { "La propuesta necesita una justificación." }
        require(evidenceSummary.isNotBlank()) { "La propuesta necesita un resumen de evidencia." }
        require(confidence == null || confidence in 0.0..1.0) {
            "La confianza debe estar entre 0 y 1."
        }
        if (targetMemoryId != null) {
            require(memoryDao.findById(targetMemoryId) != null) {
                "El recuerdo asociado ya no existe."
            }
        }

        val id = UUID.randomUUID().toString()
        proposalDao.insert(
            LearningProposalEntity(
                id = id,
                proposalType = proposalType,
                targetMemoryId = targetMemoryId,
                proposedValue = proposedValue.trim(),
                rationale = rationale.trim(),
                evidenceSummary = evidenceSummary.trim(),
                confidence = confidence,
                status = ProposalStatuses.PENDING,
                createdAt = System.currentTimeMillis(),
                reviewedAt = null,
                reviewNote = null
            )
        )
        return id
    }

    suspend fun review(
        id: String,
        decision: String,
        note: String? = null
    ): Boolean {
        require(decision in setOf(
            ProposalStatuses.ACCEPTED,
            ProposalStatuses.CORRECTED,
            ProposalStatuses.REJECTED
        )) { "La decisión de revisión no es válida." }
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
        require(decision != ProposalStatuses.CORRECTED || cleanNote != null) {
            "Una corrección necesita una nota que describa el cambio."
        }
        return proposalDao.reviewPending(
            id = id,
            status = decision,
            reviewedAt = System.currentTimeMillis(),
            reviewNote = cleanNote
        ) == 1
    }
}
