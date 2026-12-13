package com.ar1325.eidos.data

import androidx.sqlite.db.SupportSQLiteQuery
import com.ar1325.eidos.data.local.MemoryEntity
import com.ar1325.eidos.data.local.MemoryRelationshipEntity
import com.ar1325.eidos.data.local.RetrievalDao
import com.ar1325.eidos.data.local.SourceChunkEntity
import com.ar1325.eidos.data.local.SourceChunkSearchRow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HybridRetrievalRepositoryTest {
    @Test
    fun fusesLexicalAndSemanticResultsAndExpandsSourceEvidenceAndGraph() = runBlocking {
        val lexicalMemory = memory(1L, "Coincidencia literal")
        val semanticMemory = memory(2L, "Una idea sobre astronomía")
        val evidenceMemory = memory(3L, "Nota respaldada por documento")
        val graphNeighbor = memory(4L, "Proyecto relacionado")
        val chunk = SourceChunkEntity(
            id = "chunk-1", sourceId = "source-1", chunkIndex = 0,
            content = "Observación astronómica", charStart = 0, charEnd = 24, createdAt = 10L
        )
        val relationship = relationship("edge-1", 2L, 4L)
        val candidates = FakeCandidates(
            memories = listOf(
                CurrentMemoryEmbedding(lexicalMemory, floatArrayOf(0f, 1f)),
                CurrentMemoryEmbedding(semanticMemory, floatArrayOf(0.7f, 0.7f))
            ),
            chunks = listOf(CurrentSourceChunkEmbedding(chunk, floatArrayOf(1f, 0f)))
        )
        val dao = FakeRetrievalDao(
            sourceRows = listOf(SourceChunkSearchRow(chunk, "notes.md", "text/markdown")),
            evidence = listOf(evidenceMemory),
            relationships = listOf(relationship),
            memories = listOf(lexicalMemory, semanticMemory, graphNeighbor)
        )
        val lexical = RetrievalResult(
            query = "astronomía",
            memoryMatches = listOf(lexicalMemory),
            sourceMatches = emptyList(),
            sourceLinkedMemories = emptyList(),
            relationships = emptyList(),
            relatedMemories = emptyList()
        )
        val repository = HybridRetrievalRepository(
            lexicalSearch = { lexical },
            embedQuery = { floatArrayOf(1f, 0f) },
            modelId = "test-model",
            modelRevision = "r1",
            semanticCandidates = candidates,
            dao = dao
        )

        val result = repository.search("  astronomía  ")

        assertEquals("astronomía", result.query)
        assertEquals(3, result.hits.size)
        assertEquals("memory:1", result.hits[0].candidate.stableKey)
        assertEquals(1, result.hits[0].lexicalRank)
        assertEquals(3, result.hits[0].semanticRank)
        assertEquals("source:chunk-1", result.hits[1].candidate.stableKey)
        val sourceHit = result.hits[1].candidate as HybridRetrievalCandidate.SourceHit
        assertEquals("notes.md", sourceHit.source.sourceName)
        assertEquals(chunk, sourceHit.source.chunk)
        assertEquals("memory:2", result.hits[2].candidate.stableKey)
        assertEquals(listOf(evidenceMemory), result.sourceLinkedMemories)
        assertEquals(listOf(relationship), result.relationships)
        assertEquals(listOf(graphNeighbor), result.relatedMemories)
        assertNotNull(result.hits[1].cosineSimilarity)
        assertTrue(dao.requestedSourceIds.contains("source-1"))
    }

    @Test
    fun semanticSearchPagesCandidatesAndKeepsOnlyTheGlobalTopK() = runBlocking {
        val all = (1L..130L).map { id ->
            val vector = if (id == 130L) floatArrayOf(1f, 0f) else floatArrayOf(0f, 1f)
            CurrentMemoryEmbedding(memory(id, "Recuerdo $id"), vector)
        }
        var memoryPageCalls = 0
        var fullMemoryReads = 0
        val pagedCandidates = object : SemanticEmbeddingCandidates {
            override suspend fun currentMemoryEmbeddings(
                modelId: String,
                modelRevision: String
            ): List<CurrentMemoryEmbedding> {
                fullMemoryReads++
                return all
            }

            override suspend fun currentSourceChunkEmbeddings(
                modelId: String,
                modelRevision: String
            ): List<CurrentSourceChunkEmbedding> = emptyList()

            override suspend fun currentMemoryEmbeddingsPage(
                modelId: String,
                modelRevision: String,
                afterMemoryId: Long,
                limit: Int
            ): MemoryEmbeddingCandidatePage {
                memoryPageCalls++
                val remaining = all.filter { it.memory.id > afterMemoryId }
                val items = remaining.take(limit)
                return MemoryEmbeddingCandidatePage(
                    items = items,
                    nextAfterId = items.lastOrNull()?.memory?.id,
                    hasMore = remaining.size > limit
                )
            }

            override suspend fun currentSourceChunkEmbeddingsPage(
                modelId: String,
                modelRevision: String,
                afterChunkId: String,
                limit: Int
            ) = SourceChunkEmbeddingCandidatePage(emptyList(), null, false)
        }
        val dao = FakeRetrievalDao(memories = all.map { it.memory })
        val repository = HybridRetrievalRepository(
            lexicalSearch = { RetrievalResult.empty(it) },
            embedQuery = { floatArrayOf(1f, 0f) },
            modelId = "test-model",
            modelRevision = "r1",
            semanticCandidates = pagedCandidates,
            dao = dao
        )

        val result = repository.search("consulta", limit = 3)

        assertEquals(3, memoryPageCalls)
        assertEquals(0, fullMemoryReads)
        assertEquals("memory:130", result.hits.first().candidate.stableKey)
        assertEquals(3, result.hits.size)
    }

    @Test
    fun semanticRankingComparesMemoryAndSourceChunksInOneGlobalCandidateSet() = runBlocking {
        val memoryHit = memory(1L, "Recuerdo poco similar")
        val chunk = SourceChunkEntity(
            id = "chunk-best", sourceId = "source-best", chunkIndex = 0,
            content = "El fragmento más relevante", charStart = 0, charEnd = 27, createdAt = 1L
        )
        val candidates = FakeCandidates(
            memories = listOf(CurrentMemoryEmbedding(memoryHit, floatArrayOf(0f, 1f))),
            chunks = listOf(CurrentSourceChunkEmbedding(chunk, floatArrayOf(1f, 0f)))
        )
        val dao = FakeRetrievalDao(
            sourceRows = listOf(SourceChunkSearchRow(chunk, "research.txt", "text/plain"))
        )
        val repository = HybridRetrievalRepository(
            lexicalSearch = { RetrievalResult.empty(it) },
            embedQuery = { floatArrayOf(1f, 0f) },
            modelId = "test-model",
            modelRevision = "r1",
            semanticCandidates = candidates,
            dao = dao
        )

        val result = repository.search("consulta")

        assertEquals("source:chunk-best", result.hits.first().candidate.stableKey)
        assertEquals(1f, result.hits.first().cosineSimilarity ?: 0f, 0.00001f)
        assertEquals("research.txt", (result.hits.first().candidate as HybridRetrievalCandidate.SourceHit).source.sourceName)
    }

    @Test
    fun blankQueryReturnsEmptyWithoutCallingLexicalOrSemanticEngines() = runBlocking {
        var lexicalCalls = 0
        var semanticCalls = 0
        val repository = HybridRetrievalRepository(
            lexicalSearch = { lexicalCalls++; RetrievalResult.empty(it) },
            embedQuery = { semanticCalls++; floatArrayOf(1f, 0f) },
            modelId = "test-model",
            modelRevision = "r1",
            semanticCandidates = FakeCandidates(),
            dao = FakeRetrievalDao()
        )

        val result = repository.search("   ")

        assertTrue(result.isEmpty)
        assertEquals(0, lexicalCalls)
        assertEquals(0, semanticCalls)
    }

    private fun memory(id: Long, title: String) = MemoryEntity(
        id = id, uuid = "uuid-$id", workspaceId = "default", memoryType = "note",
        title = title, content = "Contenido", normalizedContent = title.lowercase(),
        sourceId = null, epistemicStatus = "asserted", interpretationConfidence = null,
        createdAt = 1L, updatedAt = 1L, recordedAt = 1L, validFrom = 1L, validTo = null,
        currentRevisionId = null, deletedAt = null, sensitive = false
    )

    private fun relationship(id: String, from: Long, to: Long) = MemoryRelationshipEntity(
        id = id, fromMemoryId = from, toMemoryId = to, relationshipType = "RELATED_TO",
        status = "confirmed", createdBy = "user", createdAt = 1L, note = null
    )

    private class FakeCandidates(
        private val memories: List<CurrentMemoryEmbedding> = emptyList(),
        private val chunks: List<CurrentSourceChunkEmbedding> = emptyList()
    ) : SemanticEmbeddingCandidates {
        override suspend fun currentMemoryEmbeddings(modelId: String, modelRevision: String) = memories
        override suspend fun currentSourceChunkEmbeddings(modelId: String, modelRevision: String) = chunks
        override suspend fun currentMemoryEmbeddingsPage(
            modelId: String, modelRevision: String, afterMemoryId: Long, limit: Int
        ): MemoryEmbeddingCandidatePage {
            val remaining = memories.filter { it.memory.id > afterMemoryId }.sortedBy { it.memory.id }
            val items = remaining.take(limit)
            return MemoryEmbeddingCandidatePage(items, items.lastOrNull()?.memory?.id, remaining.size > limit)
        }
        override suspend fun currentSourceChunkEmbeddingsPage(
            modelId: String, modelRevision: String, afterChunkId: String, limit: Int
        ): SourceChunkEmbeddingCandidatePage {
            val remaining = chunks.filter { it.chunk.id > afterChunkId }.sortedBy { it.chunk.id }
            val items = remaining.take(limit)
            return SourceChunkEmbeddingCandidatePage(items, items.lastOrNull()?.chunk?.id, remaining.size > limit)
        }
    }

    private class FakeRetrievalDao(
        private val sourceRows: List<SourceChunkSearchRow> = emptyList(),
        private val evidence: List<MemoryEntity> = emptyList(),
        private val relationships: List<MemoryRelationshipEntity> = emptyList(),
        private val memories: List<MemoryEntity> = emptyList()
    ) : RetrievalDao {
        var requestedSourceIds: List<String> = emptyList()
        override suspend fun searchMemories(query: SupportSQLiteQuery) = emptyList<MemoryEntity>()
        override suspend fun searchSourceChunks(query: SupportSQLiteQuery) = emptyList<SourceChunkSearchRow>()
        override suspend fun findSourceChunks(chunkIds: List<String>) = sourceRows.filter { it.chunk.id in chunkIds }
        override suspend fun findMemoriesForSources(sourceIds: List<String>): List<MemoryEntity> {
            requestedSourceIds = sourceIds
            return evidence
        }
        override suspend fun findRelationships(memoryIds: List<Long>) = relationships.filter {
            it.fromMemoryId in memoryIds || it.toMemoryId in memoryIds
        }
        override suspend fun findMemories(memoryIds: List<Long>) = memories.filter { it.id in memoryIds }
    }
}
