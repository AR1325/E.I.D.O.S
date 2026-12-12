package com.ar1325.eidos.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object LearningProposalTypes {
    const val COGNITIVE_PATTERN = "cognitive_pattern"
    const val MEMORY_INTERPRETATION = "memory_interpretation"
    const val RELATIONSHIP = "relationship"
    const val PROFILE_FACT = "profile_fact"

    val all = setOf(COGNITIVE_PATTERN, MEMORY_INTERPRETATION, RELATIONSHIP, PROFILE_FACT)
}

@Entity(
    tableName = "learning_proposals",
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["targetMemoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["status", "createdAt"]),
        Index(value = ["targetMemoryId"])
    ]
)
data class LearningProposalEntity(
    @PrimaryKey val id: String,
    val proposalType: String,
    val targetMemoryId: Long?,
    val proposedValue: String,
    val rationale: String,
    val evidenceSummary: String,
    val confidence: Double?,
    val status: String,
    val createdAt: Long,
    val reviewedAt: Long?,
    val reviewNote: String?
)
