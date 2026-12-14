package com.ar1325.eidos.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.sqlite.db.SupportSQLiteQuery
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {
    @RawQuery(observedEntities = [MemoryEntity::class])
    fun observeMemories(query: SupportSQLiteQuery): Flow<List<MemoryEntity>>

    @RawQuery(observedEntities = [MemoryEntity::class])
    fun pagingMemories(query: SupportSQLiteQuery): androidx.paging.PagingSource<Int, MemoryEntity>

    @RawQuery(observedEntities = [MemoryEntity::class])
    fun observeMemoryCount(query: SupportSQLiteQuery): Flow<Int>

    @Query(
        "SELECT * FROM memories WHERE deletedAt IS NULL AND sensitive = 0 " +
            "ORDER BY updatedAt DESC, id DESC LIMIT :limit"
    )
    fun observeRecentMemories(limit: Int): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories WHERE id = :id AND deletedAt IS NULL LIMIT 1")
    suspend fun findById(id: Long): MemoryEntity?

    @Query("SELECT * FROM memories WHERE id IN (:ids) AND deletedAt IS NULL")
    suspend fun findByIds(ids: List<Long>): List<MemoryEntity>

    @Query("SELECT COUNT(*) FROM memories WHERE deletedAt IS NULL AND sensitive = 0")
    suspend fun countForEmbedding(): Int

    @Query("SELECT * FROM memories WHERE deletedAt IS NULL AND sensitive = 0 AND id > :afterId ORDER BY id LIMIT :limit")
    suspend fun pageForEmbedding(limit: Int, afterId: Long): List<MemoryEntity>

    @Insert
    suspend fun insert(memory: MemoryEntity): Long

    @Update
    suspend fun update(memory: MemoryEntity)

    @Delete
    suspend fun delete(memory: MemoryEntity)
}

@Dao
interface SourceDao {
    @Query("SELECT * FROM sources ORDER BY createdAt DESC, id DESC")
    fun observeSources(): Flow<List<SourceEntity>>

    @Query("SELECT * FROM sources ORDER BY createdAt DESC, id DESC")
    fun pagingSources(): androidx.paging.PagingSource<Int, SourceEntity>

    @Query("SELECT COUNT(*) FROM sources")
    fun observeSourceCount(): Flow<Int>

    @Query("SELECT * FROM sources WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): SourceEntity?

    @Query("SELECT * FROM sources WHERE sha256 = :sha256 LIMIT 1")
    suspend fun findBySha256(sha256: String): SourceEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(source: SourceEntity)

    @androidx.room.Update
    suspend fun update(source: SourceEntity)

    @Query("DELETE FROM sources WHERE id = :sourceId")
    suspend fun deleteById(sourceId: String): Int

    @Query("SELECT privatePath FROM sources WHERE privatePath IS NOT NULL")
    suspend fun allPrivatePaths(): List<String>
}

@Dao
interface SourceChunkDao {
    @Query("SELECT * FROM source_chunks WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): SourceChunkEntity?

    @Query("SELECT * FROM source_chunks WHERE id IN (:ids)")
    suspend fun findByIds(ids: List<String>): List<SourceChunkEntity>

    @Query(
        "SELECT source_chunks.* FROM source_chunks INNER JOIN sources ON sources.id = source_chunks.sourceId " +
            "WHERE source_chunks.id IN (:ids) AND sources.ingestionStatus = 'ready' AND sources.sensitive = 0"
    )
    suspend fun findEligibleByIds(ids: List<String>): List<SourceChunkEntity>

    @Query(
        "SELECT COUNT(*) FROM source_chunks INNER JOIN sources ON sources.id = source_chunks.sourceId " +
            "WHERE sources.ingestionStatus = 'ready' AND sources.sensitive = 0"
    )
    suspend fun countReadyForEmbedding(): Int

    @Query(
        "SELECT source_chunks.* FROM source_chunks INNER JOIN sources ON sources.id = source_chunks.sourceId " +
            "WHERE sources.ingestionStatus = 'ready' AND sources.sensitive = 0 AND source_chunks.id > :afterId " +
            "ORDER BY source_chunks.id LIMIT :limit"
    )
    suspend fun pageReadyForEmbedding(limit: Int, afterId: String): List<SourceChunkEntity>

    @Query("SELECT * FROM source_chunks WHERE sourceId = :sourceId ORDER BY chunkIndex ASC")
    fun observeChunks(sourceId: String): Flow<List<SourceChunkEntity>>

    @Query("SELECT * FROM source_chunks WHERE sourceId = :sourceId ORDER BY chunkIndex ASC")
    fun pagingChunks(sourceId: String): androidx.paging.PagingSource<Int, SourceChunkEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(chunks: List<SourceChunkEntity>)

    @Query("DELETE FROM source_chunks WHERE sourceId = :sourceId")
    suspend fun deleteForSource(sourceId: String): Int

    @Query("DELETE FROM source_chunks WHERE id = :id")
    suspend fun deleteById(id: String): Int
}

@Dao
interface MemoryRevisionDao {
    @Query("SELECT * FROM memory_revisions WHERE memoryId = :memoryId ORDER BY revisionNumber DESC")
    fun observeRevisions(memoryId: Long): Flow<List<MemoryRevisionEntity>>

    @Query("SELECT COALESCE(MAX(revisionNumber), 0) + 1 FROM memory_revisions WHERE memoryId = :memoryId")
    suspend fun nextRevisionNumber(memoryId: Long): Int

    @Query(
        "UPDATE memory_revisions SET validTo = :validTo " +
            "WHERE revisionId = :revisionId AND memoryId = :memoryId AND validTo IS NULL"
    )
    suspend fun closeValidityInterval(
        revisionId: String,
        memoryId: Long,
        validTo: Long
    ): Int

    @Insert
    suspend fun insert(revision: MemoryRevisionEntity)
}

@Dao
interface MemoryRelationshipDao {
    @Query(
        "SELECT * FROM memory_relationships " +
            "WHERE fromMemoryId = :memoryId OR toMemoryId = :memoryId " +
            "ORDER BY createdAt DESC"
    )
    fun observeForMemory(memoryId: Long): Flow<List<MemoryRelationshipEntity>>

    @Query(
        "SELECT * FROM memory_relationships " +
            "WHERE fromMemoryId = :memoryId OR toMemoryId = :memoryId " +
            "ORDER BY createdAt DESC, id DESC"
    )
    fun pagingForMemory(memoryId: Long): androidx.paging.PagingSource<Int, MemoryRelationshipEntity>

    @Query(
        "SELECT COUNT(*) FROM memory_relationships " +
            "WHERE fromMemoryId = :memoryId OR toMemoryId = :memoryId"
    )
    fun observeCountForMemory(memoryId: Long): Flow<Int>

    @Query(
        "SELECT EXISTS(SELECT 1 FROM memory_relationships " +
            "WHERE fromMemoryId = :fromMemoryId AND toMemoryId = :toMemoryId " +
            "AND relationshipType = :relationshipType)"
    )
    fun observeRelationshipExists(
        fromMemoryId: Long,
        toMemoryId: Long,
        relationshipType: String
    ): Flow<Boolean>

    @Query("SELECT * FROM memory_relationships ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MemoryRelationshipEntity>>

    @Query(
        "SELECT * FROM memory_relationships " +
            "WHERE fromMemoryId IN (:memoryIds) AND toMemoryId IN (:memoryIds) " +
            "ORDER BY createdAt DESC"
    )
    fun observeForMemories(memoryIds: List<Long>): Flow<List<MemoryRelationshipEntity>>

    @Query("SELECT * FROM memory_relationships WHERE id = :relationshipId LIMIT 1")
    suspend fun findById(relationshipId: String): MemoryRelationshipEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(relationship: MemoryRelationshipEntity)

    @Query("UPDATE memory_relationships SET status = :status WHERE id = :relationshipId")
    suspend fun updateStatus(relationshipId: String, status: String): Int
}

@Dao
interface MemoryEvidenceDao {
    @Query("SELECT * FROM memory_evidence WHERE memoryId = :memoryId ORDER BY createdAt DESC")
    fun observeForMemory(memoryId: Long): Flow<List<MemoryEvidenceEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(evidence: MemoryEvidenceEntity)

    @Query("DELETE FROM memory_evidence WHERE sourceId = :sourceId")
    suspend fun deleteForSource(sourceId: String): Int
}

@Dao
interface AppSettingDao {
    @Query("SELECT * FROM app_settings WHERE key = :key LIMIT 1")
    suspend fun findByKey(key: String): AppSettingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(setting: AppSettingEntity)
}
