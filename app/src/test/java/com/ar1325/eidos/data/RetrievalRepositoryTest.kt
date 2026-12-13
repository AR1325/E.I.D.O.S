package com.ar1325.eidos.data

import androidx.sqlite.db.SupportSQLiteQuery
import com.ar1325.eidos.data.local.MemoryEntity
import com.ar1325.eidos.data.local.MemoryRelationshipEntity
import com.ar1325.eidos.data.local.RetrievalDao
import com.ar1325.eidos.data.local.SourceChunkEntity
import com.ar1325.eidos.data.local.SourceChunkSearchRow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RetrievalRepositoryTest {
    @Test
    fun searchCombinesMemoriesSourcesEvidenceAndGraphNeighbors() = runBlocking {
        val directMemory = memory(1L, "Idea original")
        val sourceLinkedMemory = memory(2L, "Nota respaldada")
        val graphNeighbor = memory(3L, "Proyecto relacionado")
        val chunk = SourceChunkEntity(
            id = "chunk-1",
            sourceId = "source-1",
            chunkIndex = 0,
            content = "El proyecto conecta varias ideas.",
            charStart = 0,
            charEnd = 35,
            createdAt = 100L
        )
        val firstRelation = relationship("edge-1", 1L, 2L)
        val secondRelation = relationship("edge-2", 2L, 3L)
        val dao = FakeRetrievalDao(
            memoryMatches = listOf(directMemory),
            sourceMatches = listOf(
                SourceChunkSearchRow(
                    chunk = chunk,
                    sourceName = "plan.md",
                    sourceMimeType = "text/markdown"
                )
            ),
            sourceLinkedMemories = listOf(sourceLinkedMemory),
            relationships = listOf(firstRelation, secondRelation),
            relatedMemories = listOf(graphNeighbor)
        )

        val result = RetrievalRepository(dao).search("  proyecto   contexto ")

        assertEquals("proyecto   contexto", result.query)
        assertEquals(listOf(directMemory), result.memoryMatches)
        assertEquals(1, result.sourceMatches.size)
        assertEquals("plan.md", result.sourceMatches.single().sourceName)
        assertEquals(chunk, result.sourceMatches.single().chunk)
        assertEquals(listOf(sourceLinkedMemory), result.sourceLinkedMemories)
        assertEquals(listOf(firstRelation, secondRelation), result.relationships)
        assertEquals(listOf(graphNeighbor), result.relatedMemories)

        assertTrue(dao.memoryQuery?.sql.orEmpty().contains("memories_fts MATCH ?"))
        assertTrue(dao.sourceQuery?.sql.orEmpty().contains("source_chunks_fts MATCH ?"))
        assertEquals(listOf("source-1"), dao.requestedSourceIds)
        assertEquals(setOf(1L, 2L), dao.requestedRelationshipMemoryIds?.toSet())
        assertEquals(listOf(3L), dao.requestedRelatedMemoryIds)
    }

    @Test
    fun blankQueryReturnsEmptyResultWithoutTouchingDatabase() = runBlocking {
        val dao = FakeRetrievalDao()
        val result = RetrievalRepository(dao).search("  !!!  ")

        assertTrue(result.isEmpty)
        assertEquals(null, dao.memoryQuery)
        assertEquals(null, dao.sourceQuery)
    }

    private fun memory(id: Long, title: String) = MemoryEntity(
        id = id,
        uuid = "uuid-$id",
        workspaceId = "default",
        memoryType = "note",
        title = title,
        content = "Contexto de prueba",
        normalizedContent = title.lowercase(),
        sourceId = null,
        epistemicStatus = "asserted",
        interpretationConfidence = null,
        createdAt = 1L,
        updatedAt = id,
        recordedAt = 1L,
        validFrom = 1L,
        validTo = null,
        currentRevisionId = null,
        deletedAt = null,
        sensitive = false
    )

    private fun relationship(
        id: String,
        from: Long,
        to: Long
    ) = MemoryRelationshipEntity(
        id = id,
        fromMemoryId = from,
        toMemoryId = to,
        relationshipType = "RELATED_TO",
        status = "confirmed",
        createdBy = "user",
        createdAt = 1L,
        note = null
    )

    private class FakeRetrievalDao(
        private val memoryMatches: List<MemoryEntity> = emptyList(),
        private val sourceMatches: List<SourceChunkSearchRow> = emptyList(),
        private val sourceLinkedMemories: List<MemoryEntity> = emptyList(),
        private val relationships: List<MemoryRelationshipEntity> = emptyList(),
        private val relatedMemories: List<MemoryEntity> = emptyList()
    ) : RetrievalDao {
        var memoryQuery: SupportSQLiteQuery? = null
            private set
        var sourceQuery: SupportSQLiteQuery? = null
            private set
        var requestedSourceIds: List<String> = emptyList()
            private set
        var requestedRelationshipMemoryIds: List<Long>? = null
            private set
        var requestedRelatedMemoryIds: List<Long> = emptyList()
            private set

        override suspend fun searchMemories(query: SupportSQLiteQuery): List<MemoryEntity> {
            memoryQuery = query
            return memoryMatches
        }

        override suspend fun searchSourceChunks(query: SupportSQLiteQuery): List<SourceChunkSearchRow> {
            sourceQuery = query
            return sourceMatches
        }

        override suspend fun findSourceChunks(chunkIds: List<String>): List<SourceChunkSearchRow> =
            sourceMatches.filter { it.chunk.id in chunkIds }

        override suspend fun findRelationships(memoryIds: List<Long>): List<MemoryRelationshipEntity> {
            requestedRelationshipMemoryIds = memoryIds
            return relationships.filter {
                it.fromMemoryId in memoryIds || it.toMemoryId in memoryIds
            }
        }

        override suspend fun findMemories(memoryIds: List<Long>): List<MemoryEntity> {
            requestedRelatedMemoryIds = memoryIds
            return relatedMemories.filter { it.id in memoryIds }
        }

        override suspend fun findMemoriesForSources(sourceIds: List<String>): List<MemoryEntity> {
            requestedSourceIds = sourceIds
            return sourceLinkedMemories
        }
    }
}
