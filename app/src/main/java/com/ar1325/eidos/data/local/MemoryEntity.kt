package com.ar1325.eidos.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object MemoryTypes {
    const val NOTE = "note"
    const val IDEA = "idea"
    const val EXPERIENCE = "experience"
    const val DECISION = "decision"
    const val OBSERVATION = "observation"
    const val KNOWLEDGE = "knowledge"
    const val PROJECT_CONTEXT = "project_context"
    const val PREFERENCE = "preference"

    val all = setOf(NOTE, IDEA, EXPERIENCE, DECISION, OBSERVATION, KNOWLEDGE, PROJECT_CONTEXT, PREFERENCE)
}

object EpistemicStatuses {
    const val ASSERTED = "asserted"
    const val OBSERVED = "observed"
    const val INFERRED = "inferred"
    const val VERIFIED = "verified"
    const val HYPOTHESIS = "hypothesis"
    const val DISPUTED = "disputed"
    const val RETRACTED = "retracted"

    val all = setOf(ASSERTED, OBSERVED, INFERRED, VERIFIED, HYPOTHESIS, DISPUTED, RETRACTED)
}

object RelationshipTypes {
    const val RELATED_TO = "RELATED_TO"
    const val DERIVED_FROM = "DERIVED_FROM"
    const val SUPPORTS = "SUPPORTS"
    const val CONTRADICTS = "CONTRADICTS"
    const val PART_OF = "PART_OF"
    const val DEPENDS_ON = "DEPENDS_ON"
    const val CREATED_FROM = "CREATED_FROM"
    const val EXPERIENCED_BY = "EXPERIENCED_BY"
    const val APPLIES_TO = "APPLIES_TO"
    const val EVOLVED_FROM = "EVOLVED_FROM"

    val all = setOf(RELATED_TO, DERIVED_FROM, SUPPORTS, CONTRADICTS, PART_OF, DEPENDS_ON, CREATED_FROM, EXPERIENCED_BY, APPLIES_TO, EVOLVED_FROM)
}

object ProposalStatuses {
    const val PENDING = "pending"
    const val ACCEPTED = "accepted"
    const val CORRECTED = "corrected"
    const val REJECTED = "rejected"

    val all = setOf(PENDING, ACCEPTED, CORRECTED, REJECTED)
}

object RelationshipStatuses {
    const val PROPOSED = "proposed"
    const val CONFIRMED = "confirmed"
    const val REJECTED = "rejected"
}

@Entity(tableName = "workspaces")
data class WorkspaceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "sources",
    indices = [Index(value = ["createdAt"]), Index(value = ["sha256"])]
)
data class SourceEntity(
    @PrimaryKey val id: String,
    val sourceType: String,
    val displayName: String,
    val originalUri: String?,
    val mimeType: String?,
    val sizeBytes: Long?,
    val sha256: String?,
    val capturedAt: Long?,
    val createdAt: Long,
    val privatePath: String? = null,
    @ColumnInfo(defaultValue = "'pending'") val ingestionStatus: String = "pending",
    @ColumnInfo(defaultValue = "0") val sensitive: Boolean = false
)

@Entity(
    tableName = "source_chunks",
    foreignKeys = [
        ForeignKey(entity = SourceEntity::class, parentColumns = ["id"], childColumns = ["sourceId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index(value = ["sourceId", "chunkIndex"], unique = true)]
)
data class SourceChunkEntity(
    @PrimaryKey val id: String,
    val sourceId: String,
    val chunkIndex: Int,
    val content: String,
    val charStart: Int,
    val charEnd: Int,
    val createdAt: Long
)

@Entity(
    tableName = "memories",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = SourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["updatedAt"]),
        Index(value = ["uuid"], unique = true),
        Index(value = ["workspaceId"]),
        Index(value = ["sourceId"]),
        Index(value = ["currentRevisionId"]),
        Index(value = ["deletedAt"])
    ]
)
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String,
    val workspaceId: String,
    val memoryType: String,
    val title: String,
    val content: String,
    val normalizedContent: String,
    val sourceId: String?,
    val epistemicStatus: String,
    val interpretationConfidence: Double?,
    val createdAt: Long,
    val updatedAt: Long,
    val recordedAt: Long,
    val validFrom: Long,
    val validTo: Long?,
    val currentRevisionId: String?,
    val deletedAt: Long?,
    val sensitive: Boolean
)

@Entity(
    tableName = "memory_revisions",
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["memoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["memoryId", "revisionNumber"], unique = true),
        Index(value = ["recordedAt"])
    ]
)
data class MemoryRevisionEntity(
    @PrimaryKey val revisionId: String,
    val memoryId: Long,
    val revisionNumber: Int,
    val title: String,
    val content: String,
    val author: String,
    val reason: String?,
    val recordedAt: Long,
    val validFrom: Long,
    val validTo: Long?,
    val epistemicStatus: String,
    val interpretationConfidence: Double?
)

@Entity(
    tableName = "memory_relationships",
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["fromMemoryId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["toMemoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["fromMemoryId", "toMemoryId", "relationshipType"], unique = true),
        Index(value = ["toMemoryId"]),
        Index(value = ["status"])
    ]
)
data class MemoryRelationshipEntity(
    @PrimaryKey val id: String,
    val fromMemoryId: Long,
    val toMemoryId: Long,
    val relationshipType: String,
    val status: String,
    val createdBy: String,
    val createdAt: Long,
    val note: String?
)

@Entity(
    tableName = "memory_evidence",
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["memoryId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["memoryId"]), Index(value = ["sourceId"])]
)
data class MemoryEvidenceEntity(
    @PrimaryKey val id: String,
    val memoryId: Long,
    val sourceId: String?,
    val evidenceType: String,
    val locator: String?,
    val excerpt: String?,
    val note: String?,
    val epistemicStatus: String,
    val createdAt: Long
)

@Entity(tableName = "app_settings")
data class AppSettingEntity(
    @PrimaryKey val key: String,
    val value: String,
    val updatedAt: Long
)
