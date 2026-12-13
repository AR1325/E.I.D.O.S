package com.ar1325.eidos.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface MemoryEmbeddingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(embedding: MemoryEmbeddingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(embeddings: List<MemoryEmbeddingEntity>)

    @Query(
        "SELECT * FROM memory_embeddings " +
            "WHERE memoryId = :memoryId AND modelId = :modelId AND modelRevision = :modelRevision LIMIT 1"
    )
    suspend fun find(
        memoryId: Long,
        modelId: String,
        modelRevision: String
    ): MemoryEmbeddingEntity?

    @Query("SELECT * FROM memory_embeddings WHERE modelId = :modelId AND modelRevision = :modelRevision")
    suspend fun findAllForModel(modelId: String, modelRevision: String): List<MemoryEmbeddingEntity>

    @Query(
        "SELECT * FROM memory_embeddings WHERE modelId = :modelId AND modelRevision = :modelRevision " +
            "AND memoryId > :afterMemoryId ORDER BY memoryId LIMIT :limit"
    )
    suspend fun findPageForModel(
        modelId: String,
        modelRevision: String,
        afterMemoryId: Long,
        limit: Int
    ): List<MemoryEmbeddingEntity>

    @Query("DELETE FROM memory_embeddings WHERE memoryId = :memoryId")
    suspend fun deleteForMemory(memoryId: Long): Int

    @Query("DELETE FROM memory_embeddings WHERE modelId = :modelId AND modelRevision = :modelRevision")
    suspend fun deleteForModel(modelId: String, modelRevision: String): Int
}

@Dao
interface SourceChunkEmbeddingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(embedding: SourceChunkEmbeddingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(embeddings: List<SourceChunkEmbeddingEntity>)

    @Query(
        "SELECT * FROM source_chunk_embeddings " +
            "WHERE chunkId = :chunkId AND modelId = :modelId AND modelRevision = :modelRevision LIMIT 1"
    )
    suspend fun find(
        chunkId: String,
        modelId: String,
        modelRevision: String
    ): SourceChunkEmbeddingEntity?

    @Query("SELECT * FROM source_chunk_embeddings WHERE modelId = :modelId AND modelRevision = :modelRevision")
    suspend fun findAllForModel(modelId: String, modelRevision: String): List<SourceChunkEmbeddingEntity>

    @Query(
        "SELECT * FROM source_chunk_embeddings WHERE modelId = :modelId AND modelRevision = :modelRevision " +
            "AND chunkId > :afterChunkId ORDER BY chunkId LIMIT :limit"
    )
    suspend fun findPageForModel(
        modelId: String,
        modelRevision: String,
        afterChunkId: String,
        limit: Int
    ): List<SourceChunkEmbeddingEntity>

    @Query("DELETE FROM source_chunk_embeddings WHERE chunkId = :chunkId")
    suspend fun deleteForChunk(chunkId: String): Int

    @Query("DELETE FROM source_chunk_embeddings WHERE modelId = :modelId AND modelRevision = :modelRevision")
    suspend fun deleteForModel(modelId: String, modelRevision: String): Int
}
