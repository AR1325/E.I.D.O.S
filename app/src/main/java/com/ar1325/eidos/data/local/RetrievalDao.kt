package com.ar1325.eidos.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import androidx.room.RawQuery
import androidx.sqlite.db.SupportSQLiteQuery

data class SourceChunkSearchRow(
    @Embedded val chunk: SourceChunkEntity,
    val sourceName: String,
    val sourceMimeType: String?
)

@Dao
interface RetrievalDao {
    @RawQuery
    suspend fun searchMemories(query: SupportSQLiteQuery): List<MemoryEntity>

    @RawQuery
    suspend fun searchSourceChunks(query: SupportSQLiteQuery): List<SourceChunkSearchRow>

    @Query(
        "SELECT source_chunks.*, sources.displayName AS sourceName, sources.mimeType AS sourceMimeType " +
            "FROM source_chunks INNER JOIN sources ON sources.id = source_chunks.sourceId " +
            "WHERE sources.ingestionStatus = 'ready' AND source_chunks.id IN (:chunkIds)"
    )
    suspend fun findSourceChunks(chunkIds: List<String>): List<SourceChunkSearchRow>

    @Query(
        "SELECT * FROM memory_relationships " +
            "WHERE status != 'rejected' AND " +
            "(fromMemoryId IN (:memoryIds) OR toMemoryId IN (:memoryIds)) " +
            "ORDER BY createdAt DESC"
    )
    suspend fun findRelationships(memoryIds: List<Long>): List<MemoryRelationshipEntity>

    @Query("SELECT * FROM memories WHERE id IN (:memoryIds) AND deletedAt IS NULL AND sensitive = 0")
    suspend fun findMemories(memoryIds: List<Long>): List<MemoryEntity>

    @Query(
        "SELECT DISTINCT memories.* FROM memories " +
            "INNER JOIN memory_evidence ON memory_evidence.memoryId = memories.id " +
            "WHERE memory_evidence.sourceId IN (:sourceIds) AND memories.deletedAt IS NULL AND memories.sensitive = 0"
    )
    suspend fun findMemoriesForSources(sourceIds: List<String>): List<MemoryEntity>
}
