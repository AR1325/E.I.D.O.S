package com.ar1325.eidos.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "memory_embeddings",
    primaryKeys = ["memoryId", "modelId", "modelRevision"],
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["memoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["modelId", "modelRevision", "memoryId"])]
)
data class MemoryEmbeddingEntity(
    val memoryId: Long,
    val modelId: String,
    val modelRevision: String,
    val dimension: Int,
    /** Packed float32 vector bytes; encoding and dimension are validated by the indexer. */
    val vectorData: ByteArray,
    /** SHA-256 of the canonical text used to produce this vector. */
    val contentHash: String,
    val embeddedAt: Long
)

@Entity(
    tableName = "source_chunk_embeddings",
    primaryKeys = ["chunkId", "modelId", "modelRevision"],
    foreignKeys = [
        ForeignKey(
            entity = SourceChunkEntity::class,
            parentColumns = ["id"],
            childColumns = ["chunkId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["modelId", "modelRevision", "chunkId"])]
)
data class SourceChunkEmbeddingEntity(
    val chunkId: String,
    val modelId: String,
    val modelRevision: String,
    val dimension: Int,
    val vectorData: ByteArray,
    val contentHash: String,
    val embeddedAt: Long
)
