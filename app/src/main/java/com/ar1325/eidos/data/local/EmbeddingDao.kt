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
        "SELECT memory_embeddings.* FROM memory_embeddings " +
            "INNER JOIN memories ON memories.id = memory_embeddings.memoryId " +
            "WHERE memory_embeddings.memoryId = :memoryId " +
            "AND memory_embeddings.modelId = :modelId " +
            "AND memory_embeddings.modelRevision = :modelRevision " +
            "AND memories.deletedAt IS NULL AND memories.sensitive = 0 LIMIT 1"
    )
    suspend fun find(
        memoryId: Long,
        modelId: String,
        modelRevision: String
    ): MemoryEmbeddingEntity?

    @Query(
        "SELECT memory_embeddings.* FROM memory_embeddings " +
            "INNER JOIN memories ON memories.id = memory_embeddings.memoryId " +
            "WHERE memory_embeddings.modelId = :modelId " +
            "AND memory_embeddings.modelRevision = :modelRevision " +
            "AND memories.deletedAt IS NULL AND memories.sensitive = 0"
    )
    suspend fun findAllForModel(modelId: String, modelRevision: String): List<MemoryEmbeddingEntity>

    @Query(
        "SELECT memory_embeddings.* FROM memory_embeddings " +
            "INNER JOIN memories ON memories.id = memory_embeddings.memoryId " +
            "WHERE memory_embeddings.modelId = :modelId " +
            "AND memory_embeddings.modelRevision = :modelRevision " +
            "AND memory_embeddings.memoryId IN (:memoryIds) " +
            "AND memories.deletedAt IS NULL AND memories.sensitive = 0"
    )
    suspend fun findForMemories(modelId: String, modelRevision: String, memoryIds: List<Long>): List<MemoryEmbeddingEntity>

    @Query(
        "SELECT memory_embeddings.* FROM memory_embeddings " +
            "INNER JOIN memories ON memories.id = memory_embeddings.memoryId " +
            "WHERE memory_embeddings.modelId = :modelId " +
            "AND memory_embeddings.modelRevision = :modelRevision " +
            "AND memory_embeddings.memoryId > :afterMemoryId " +
            "AND memories.deletedAt IS NULL AND memories.sensitive = 0 " +
            "ORDER BY memory_embeddings.memoryId LIMIT :limit"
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
        "SELECT source_chunk_embeddings.* FROM source_chunk_embeddings " +
            "INNER JOIN source_chunks ON source_chunks.id = source_chunk_embeddings.chunkId " +
            "INNER JOIN sources ON sources.id = source_chunks.sourceId " +
            "WHERE source_chunk_embeddings.chunkId = :chunkId " +
            "AND source_chunk_embeddings.modelId = :modelId " +
            "AND source_chunk_embeddings.modelRevision = :modelRevision " +
            "AND sources.ingestionStatus = 'ready' AND sources.sensitive = 0 LIMIT 1"
    )
    suspend fun find(
        chunkId: String,
        modelId: String,
        modelRevision: String
    ): SourceChunkEmbeddingEntity?

    @Query(
        "SELECT source_chunk_embeddings.* FROM source_chunk_embeddings " +
            "INNER JOIN source_chunks ON source_chunks.id = source_chunk_embeddings.chunkId " +
            "INNER JOIN sources ON sources.id = source_chunks.sourceId " +
            "WHERE source_chunk_embeddings.modelId = :modelId " +
            "AND source_chunk_embeddings.modelRevision = :modelRevision " +
            "AND sources.ingestionStatus = 'ready' AND sources.sensitive = 0"
    )
    suspend fun findAllForModel(modelId: String, modelRevision: String): List<SourceChunkEmbeddingEntity>

    @Query(
        "SELECT source_chunk_embeddings.* FROM source_chunk_embeddings " +
            "INNER JOIN source_chunks ON source_chunks.id = source_chunk_embeddings.chunkId " +
            "INNER JOIN sources ON sources.id = source_chunks.sourceId " +
            "WHERE source_chunk_embeddings.modelId = :modelId " +
            "AND source_chunk_embeddings.modelRevision = :modelRevision " +
            "AND sources.ingestionStatus = 'ready' AND sources.sensitive = 0 " +
            "AND source_chunk_embeddings.chunkId IN (:chunkIds)"
    )
    suspend fun findForChunks(modelId: String, modelRevision: String, chunkIds: List<String>): List<SourceChunkEmbeddingEntity>

    @Query(
        "SELECT source_chunk_embeddings.* FROM source_chunk_embeddings " +
            "INNER JOIN source_chunks ON source_chunks.id = source_chunk_embeddings.chunkId " +
            "INNER JOIN sources ON sources.id = source_chunks.sourceId " +
            "WHERE source_chunk_embeddings.modelId = :modelId " +
            "AND source_chunk_embeddings.modelRevision = :modelRevision " +
            "AND sources.ingestionStatus = 'ready' AND sources.sensitive = 0 " +
            "AND source_chunk_embeddings.chunkId > :afterChunkId " +
            "ORDER BY source_chunk_embeddings.chunkId LIMIT :limit"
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
