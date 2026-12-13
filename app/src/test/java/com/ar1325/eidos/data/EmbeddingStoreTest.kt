package com.ar1325.eidos.data

import androidx.sqlite.db.SupportSQLiteQuery
import com.ar1325.eidos.data.local.MemoryDao
import com.ar1325.eidos.data.local.MemoryEmbeddingDao
import com.ar1325.eidos.data.local.MemoryEmbeddingEntity
import com.ar1325.eidos.data.local.MemoryEntity
import com.ar1325.eidos.data.local.SourceChunkDao
import com.ar1325.eidos.data.local.SourceChunkEmbeddingDao
import com.ar1325.eidos.data.local.SourceChunkEmbeddingEntity
import com.ar1325.eidos.data.local.SourceChunkEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmbeddingStoreTest {
    @Test
    fun memoryEmbeddingRoundTripsAndIsBoundToContentHash() = runBlocking {
        val memory = memory()
        val memoryDao = FakeMemoryDao(mutableMapOf(memory.id to memory))
        val memoryEmbeddings = FakeMemoryEmbeddingDao()
        val store = store(memoryDao, FakeSourceChunkDao(), memoryEmbeddings, FakeChunkEmbeddingDao())
        val vector = floatArrayOf(0.25f, 0.5f, -0.75f)

        store.indexMemory(memory.id, MODEL, REVISION, "A thought\nOriginal content", vector, embeddedAt = 123L)

        val indexed = store.currentMemoryEmbeddings(MODEL, REVISION).single()
        assertEquals(memory.id, indexed.memory.id)
        assertTrue(vector.contentEquals(indexed.vector))
        assertEquals(123L, memoryEmbeddings.items.single().embeddedAt)

        memoryDao.items[memory.id] = memory.copy(content = "Contenido actualizado")
        assertTrue(store.currentMemoryEmbeddings(MODEL, REVISION).isEmpty())
        assertTrue(memoryEmbeddings.items.isEmpty())
    }

    @Test
    fun rejectsSnapshotWhenMemoryChangesDuringEmbeddingGeneration() = runBlocking {
        val memory = memory()
        val dao = FakeMemoryDao(mutableMapOf(memory.id to memory))
        val embeddings = FakeMemoryEmbeddingDao()
        val store = store(dao, FakeSourceChunkDao(), embeddings, FakeChunkEmbeddingDao())
        dao.items[memory.id] = memory.copy(content = "Changed while model was running")

        val failure = runCatching {
            store.indexMemory(
                memory.id, MODEL, REVISION,
                "A thought\nOriginal content",
                floatArrayOf(1f, 0f)
            )
        }

        assertTrue(failure.isFailure)
        assertTrue(embeddings.items.isEmpty())
    }

    @Test
    fun sensitiveMemoriesAreNotIndexedOrReturned() = runBlocking {
        val sensitive = memory(sensitive = true)
        val dao = FakeMemoryDao(mutableMapOf(sensitive.id to sensitive))
        val embeddings = FakeMemoryEmbeddingDao()
        val store = store(dao, FakeSourceChunkDao(), embeddings, FakeChunkEmbeddingDao())

        val failure = runCatching { store.indexMemory(sensitive.id, MODEL, REVISION, "A thought\nOriginal content", floatArrayOf(1f, 0f)) }

        assertTrue(failure.isFailure)
        assertTrue(embeddings.items.isEmpty())
    }

    @Test
    fun markingAnAlreadyIndexedMemorySensitivePurgesItsDerivedVectors() = runBlocking {
        val memory = memory()
        val dao = FakeMemoryDao(mutableMapOf(memory.id to memory))
        val embeddings = FakeMemoryEmbeddingDao()
        val store = store(dao, FakeSourceChunkDao(), embeddings, FakeChunkEmbeddingDao())
        store.indexMemory(memory.id, MODEL, REVISION, "A thought\nOriginal content", floatArrayOf(1f, 0f))
        assertEquals(1, embeddings.items.size)

        dao.items[memory.id] = memory.copy(sensitive = true)
        assertTrue(store.currentMemoryEmbeddings(MODEL, REVISION).isEmpty())
        assertTrue(embeddings.items.isEmpty())
    }

    @Test
    fun sourceChunkEmbeddingIsSkippedAfterSourceTextChanges() = runBlocking {
        val chunk = SourceChunkEntity(
            id = "chunk-1",
            sourceId = "source-1",
            chunkIndex = 0,
            content = "Original document fragment",
            charStart = 0,
            charEnd = 26,
            createdAt = 10L
        )
        val chunkDao = FakeSourceChunkDao(mutableMapOf(chunk.id to chunk))
        val chunkEmbeddings = FakeChunkEmbeddingDao()
        val store = store(FakeMemoryDao(mutableMapOf()), chunkDao, FakeMemoryEmbeddingDao(), chunkEmbeddings)

        store.indexSourceChunk(chunk.id, MODEL, REVISION, "Original document fragment", floatArrayOf(0f, 1f), embeddedAt = 456L)

        assertTrue(store.currentSourceChunkEmbeddings(MODEL, REVISION).single().vector.contentEquals(floatArrayOf(0f, 1f)))
        chunkDao.items[chunk.id] = chunk.copy(content = "Edited document fragment")
        assertTrue(store.currentSourceChunkEmbeddings(MODEL, REVISION).isEmpty())
        assertTrue(chunkEmbeddings.items.isEmpty())
    }

    @Test
    fun indexingServiceAppliesModelPrefixesAndPersistsQueryCompatibleVectors() = runBlocking {
        val memory = memory()
        val memoryDao = FakeMemoryDao(mutableMapOf(memory.id to memory))
        val chunkDao = FakeSourceChunkDao()
        val memoryEmbeddings = FakeMemoryEmbeddingDao()
        val provider = FakeProvider()
        val store = store(memoryDao, chunkDao, memoryEmbeddings, FakeChunkEmbeddingDao())
        val service = EmbeddingIndexingService(provider, memoryDao, chunkDao, store)

        assertTrue(service.indexMemory(memory.id))
        val queryVector = service.embedQuery("  ¿Dónde quedó el proyecto?  ")

        assertEquals("passage: A thought Original content", provider.inputs[0])
        assertEquals("query: ¿Dónde quedó el proyecto?", provider.inputs[1])
        assertTrue(queryVector.contentEquals(floatArrayOf(0.6f, 0.8f)))
        assertTrue(store.currentMemoryEmbeddings(provider.descriptor.modelId, provider.descriptor.modelRevision).isNotEmpty())
    }

    @Test
    fun indexingServiceSkipsSensitiveMemoriesBeforeModelInvocation() = runBlocking {
        val memory = memory(sensitive = true)
        val dao = FakeMemoryDao(mutableMapOf(memory.id to memory))
        val provider = FakeProvider()
        val store = store(dao, FakeSourceChunkDao(), FakeMemoryEmbeddingDao(), FakeChunkEmbeddingDao())
        val service = EmbeddingIndexingService(provider, dao, FakeSourceChunkDao(), store)

        assertFalse(service.indexMemory(memory.id))
        assertTrue(provider.inputs.isEmpty())
    }

    @Test
    fun indexAllSkipsVectorsThatAreAlreadyCurrent() = runBlocking {
        val memory = memory()
        val memoryDao = FakeMemoryDao(mutableMapOf(memory.id to memory))
        val embeddings = FakeMemoryEmbeddingDao()
        val provider = FakeProvider()
        val store = store(memoryDao, FakeSourceChunkDao(), embeddings, FakeChunkEmbeddingDao())
        store.indexMemory(memory.id, MODEL, REVISION, EmbeddingText.memory(memory), floatArrayOf(0.6f, 0.8f))
        val service = EmbeddingIndexingService(provider, memoryDao, FakeSourceChunkDao(), store)

        val result = service.indexAll()

        assertEquals(1, result.memoriesProcessed)
        assertEquals(1, result.memoriesIndexed)
        assertTrue("An unchanged embedding must not invoke ONNX again", provider.inputs.isEmpty())
    }

    @Test
    fun indexAllReembedsOnlyWhenContentHashChanges() = runBlocking {
        val memory = memory()
        val memoryDao = FakeMemoryDao(mutableMapOf(memory.id to memory))
        val embeddings = FakeMemoryEmbeddingDao()
        val provider = FakeProvider()
        val store = store(memoryDao, FakeSourceChunkDao(), embeddings, FakeChunkEmbeddingDao())
        store.indexMemory(memory.id, MODEL, REVISION, EmbeddingText.memory(memory), floatArrayOf(0.6f, 0.8f))
        memoryDao.items[memory.id] = memory.copy(content = "Changed")
        val service = EmbeddingIndexingService(provider, memoryDao, FakeSourceChunkDao(), store)

        val result = service.indexAll()

        assertEquals(1, result.memoriesIndexed)
        assertEquals(1, provider.inputs.size)
        assertEquals("passage: A thought Changed", provider.inputs.single())
    }

    @Test
    fun indexAllSkipsVectorsThatAreAlreadyCurrent() = runBlocking {
        val memory = memory()
        val memoryDao = FakeMemoryDao(mutableMapOf(memory.id to memory))
        val embeddings = FakeMemoryEmbeddingDao()
        val provider = FakeProvider()
        val chunkDao = FakeSourceChunkDao()
        val store = store(memoryDao, chunkDao, embeddings, FakeChunkEmbeddingDao())
        store.indexMemory(memory.id, MODEL, REVISION, EmbeddingText.memory(memory), floatArrayOf(0.6f, 0.8f))
        val service = EmbeddingIndexingService(provider, memoryDao, chunkDao, store)

        val result = service.indexAll()

        assertEquals(1, result.memoriesProcessed)
        assertEquals(1, result.memoriesIndexed)
        assertTrue("An unchanged embedding must not invoke ONNX again", provider.inputs.isEmpty())
    }

    @Test
    fun indexAllReembedsOnlyWhenContentHashChanges() = runBlocking {
        val memory = memory()
        val memoryDao = FakeMemoryDao(mutableMapOf(memory.id to memory))
        val embeddings = FakeMemoryEmbeddingDao()
        val provider = FakeProvider()
        val chunkDao = FakeSourceChunkDao()
        val store = store(memoryDao, chunkDao, embeddings, FakeChunkEmbeddingDao())
        store.indexMemory(memory.id, MODEL, REVISION, EmbeddingText.memory(memory), floatArrayOf(0.6f, 0.8f))
        memoryDao.items[memory.id] = memory.copy(content = "Changed")
        val service = EmbeddingIndexingService(provider, memoryDao, chunkDao, store)

        val result = service.indexAll()

        assertEquals(1, result.memoriesIndexed)
        assertEquals(1, provider.inputs.size)
        assertEquals("passage: A thought Changed", provider.inputs.single())
    }

    @Test
    fun indexAllPagesMemoriesAndChunksSkipsSensitiveAndReportsProgress() = runBlocking {
        val firstMemory = memory().copy(id = 7L, uuid = "memory-7", title = "Local models")
        val sensitiveMemory = memory(sensitive = true).copy(id = 8L, uuid = "memory-8")
        val memoryDao = FakeMemoryDao(mutableMapOf(7L to firstMemory, 8L to sensitiveMemory))
        val firstChunk = SourceChunkEntity(
            id = "chunk-a", sourceId = "source-a", chunkIndex = 0,
            content = "Document about local inference", charStart = 0, charEnd = 30, createdAt = 1L
        )
        val secondChunk = SourceChunkEntity(
            id = "chunk-b", sourceId = "source-b", chunkIndex = 0,
            content = "Document about memory graphs", charStart = 0, charEnd = 29, createdAt = 2L
        )
        val chunkDao = FakeSourceChunkDao(mapOf(firstChunk.id to firstChunk, secondChunk.id to secondChunk).toMutableMap())
        val memoryEmbeddings = FakeMemoryEmbeddingDao()
        val chunkEmbeddings = FakeChunkEmbeddingDao()
        val provider = FakeProvider()
        val store = store(memoryDao, chunkDao, memoryEmbeddings, chunkEmbeddings)
        val service = EmbeddingIndexingService(provider, memoryDao, chunkDao, store)
        val progress = mutableListOf<EmbeddingIndexProgress>()

        val final = service.indexAll(batchSize = 1) { update -> progress += update }

        assertEquals(1, final.memoriesTotal)
        assertEquals(1, final.memoriesIndexed)
        assertEquals(2, final.sourceChunksTotal)
        assertEquals(2, final.sourceChunksIndexed)
        assertEquals(3, final.totalProcessed)
        assertTrue(final.isComplete)
        assertEquals(1, memoryEmbeddings.items.size)
        assertEquals(2, chunkEmbeddings.items.size)
        assertTrue(progress.size >= 4)
        assertEquals("passage: ", provider.inputs.first().take(9))
        assertTrue(provider.inputs.none { it.contains("uuid-8") })
    }

    @Test
    fun embeddingStoreReturnsStableKeysetPagesForMemoriesAndSourceChunks() = runBlocking {
        val firstMemory = memory()
        val secondMemory = memory().copy(id = 8L, uuid = "memory-8", title = "Second thought")
        val memoryDao = FakeMemoryDao(
            mutableMapOf(firstMemory.id to firstMemory, secondMemory.id to secondMemory)
        )
        val firstChunk = SourceChunkEntity(
            id = "chunk-a", sourceId = "source-a", chunkIndex = 0,
            content = "First source fragment", charStart = 0, charEnd = 22, createdAt = 1L
        )
        val secondChunk = SourceChunkEntity(
            id = "chunk-b", sourceId = "source-b", chunkIndex = 0,
            content = "Second source fragment", charStart = 0, charEnd = 23, createdAt = 2L
        )
        val chunkDao = FakeSourceChunkDao(
            mutableMapOf(firstChunk.id to firstChunk, secondChunk.id to secondChunk)
        )
        val store = store(memoryDao, chunkDao, FakeMemoryEmbeddingDao(), FakeChunkEmbeddingDao())
        store.indexMemory(firstMemory.id, MODEL, REVISION, EmbeddingText.memory(firstMemory), floatArrayOf(1f, 0f))
        store.indexMemory(secondMemory.id, MODEL, REVISION, EmbeddingText.memory(secondMemory), floatArrayOf(0f, 1f))
        store.indexSourceChunk(firstChunk.id, MODEL, REVISION, EmbeddingText.sourceChunk(firstChunk), floatArrayOf(1f, 0f))
        store.indexSourceChunk(secondChunk.id, MODEL, REVISION, EmbeddingText.sourceChunk(secondChunk), floatArrayOf(0f, 1f))

        val memoryPage1 = store.currentMemoryEmbeddingsPage(MODEL, REVISION, 0L, 1)
        val memoryPage2 = store.currentMemoryEmbeddingsPage(
            MODEL, REVISION, checkNotNull(memoryPage1.nextAfterId), 1
        )
        val chunkPage1 = store.currentSourceChunkEmbeddingsPage(MODEL, REVISION, "", 1)
        val chunkPage2 = store.currentSourceChunkEmbeddingsPage(
            MODEL, REVISION, checkNotNull(chunkPage1.nextAfterId), 1
        )

        assertEquals(listOf(7L), memoryPage1.items.map { it.memory.id })
        assertTrue(memoryPage1.hasMore)
        assertEquals(listOf(8L), memoryPage2.items.map { it.memory.id })
        assertFalse(memoryPage2.hasMore)
        assertEquals(listOf("chunk-a"), chunkPage1.items.map { it.chunk.id })
        assertTrue(chunkPage1.hasMore)
        assertEquals(listOf("chunk-b"), chunkPage2.items.map { it.chunk.id })
        assertFalse(chunkPage2.hasMore)
    }

    @Test
    fun differentModelRevisionsRemainSeparated() = runBlocking {
        val memory = memory()
        val embeddings = FakeMemoryEmbeddingDao()
        val store = store(FakeMemoryDao(mutableMapOf(memory.id to memory)), FakeSourceChunkDao(), embeddings, FakeChunkEmbeddingDao())

        store.indexMemory(memory.id, MODEL, REVISION, "A thought\nOriginal content", floatArrayOf(1f, 0f))
        store.indexMemory(memory.id, MODEL, "revision-2", "A thought\nOriginal content", floatArrayOf(0f, 1f))

        assertEquals(2, embeddings.items.size)
        assertTrue(store.currentMemoryEmbeddings(MODEL, REVISION).single().vector.contentEquals(floatArrayOf(1f, 0f)))
        assertTrue(store.currentMemoryEmbeddings(MODEL, "revision-2").single().vector.contentEquals(floatArrayOf(0f, 1f)))
    }

    private fun store(
        memoryDao: FakeMemoryDao,
        chunkDao: FakeSourceChunkDao,
        memoryEmbeddingDao: FakeMemoryEmbeddingDao,
        chunkEmbeddingDao: FakeChunkEmbeddingDao
    ) = EmbeddingStore(memoryDao, chunkDao, memoryEmbeddingDao, chunkEmbeddingDao)

    private fun memory(sensitive: Boolean = false) = MemoryEntity(
        id = 7L,
        uuid = "memory-7",
        workspaceId = "default",
        memoryType = "note",
        title = "A thought",
        content = "Original content",
        normalizedContent = "a thought original content",
        sourceId = null,
        epistemicStatus = "asserted",
        interpretationConfidence = null,
        createdAt = 1L,
        updatedAt = 2L,
        recordedAt = 2L,
        validFrom = 1L,
        validTo = null,
        currentRevisionId = "revision-1",
        deletedAt = null,
        sensitive = sensitive
    )

    private class FakeProvider : LocalEmbeddingProvider {
        override val descriptor = EmbeddingModelDescriptor(
            modelId = "eidos-test-model",
            modelRevision = "test-revision-1",
            dimension = 2,
            maxSequenceTokens = 512,
            queryPrefix = "query: ",
            passagePrefix = "passage: "
        )
        val inputs = mutableListOf<String>()
        override suspend fun embed(inputs: List<String>): List<FloatArray> {
            this.inputs += inputs
            return inputs.map { floatArrayOf(0.6f, 0.8f) }
        }
    }

    private class FakeMemoryDao(val items: MutableMap<Long, MemoryEntity>) : MemoryDao {
        override fun observeMemories(query: SupportSQLiteQuery): Flow<List<MemoryEntity>> = emptyFlow()
        override suspend fun findById(id: Long): MemoryEntity? = items[id]?.takeIf { it.deletedAt == null }
        override suspend fun findByIds(ids: List<Long>): List<MemoryEntity> = ids.mapNotNull(items::get).filter { it.deletedAt == null }
        override suspend fun countForEmbedding(): Int = items.values.count { it.deletedAt == null && !it.sensitive }
        override suspend fun pageForEmbedding(limit: Int, afterId: Long): List<MemoryEntity> = items.values.filter { it.deletedAt == null && !it.sensitive && it.id > afterId }.sortedBy { it.id }.take(limit)
        override suspend fun insert(memory: MemoryEntity): Long { items[memory.id] = memory; return memory.id }
        override suspend fun update(memory: MemoryEntity) { items[memory.id] = memory }
        override suspend fun delete(memory: MemoryEntity) { items.remove(memory.id) }
    }

    private class FakeSourceChunkDao(val items: MutableMap<String, SourceChunkEntity> = mutableMapOf()) : SourceChunkDao {
        override suspend fun findById(id: String): SourceChunkEntity? = items[id]
        override suspend fun findByIds(ids: List<String>): List<SourceChunkEntity> = ids.mapNotNull(items::get)
        override suspend fun findEligibleByIds(ids: List<String>): List<SourceChunkEntity> = ids.mapNotNull(items::get)
        override suspend fun countReadyForEmbedding(): Int = items.size
        override suspend fun pageReadyForEmbedding(limit: Int, afterId: String): List<SourceChunkEntity> = items.values.filter { it.id > afterId }.sortedBy { it.id }.take(limit)
        override fun observeChunks(sourceId: String): Flow<List<SourceChunkEntity>> = emptyFlow()
        override suspend fun insertAll(chunks: List<SourceChunkEntity>) { chunks.forEach { items[it.id] = it } }
        override suspend fun deleteById(id: String): Int = if (items.remove(id) != null) 1 else 0
    }

    private class FakeMemoryEmbeddingDao : MemoryEmbeddingDao {
        val items = mutableListOf<MemoryEmbeddingEntity>()
        override suspend fun upsert(embedding: MemoryEmbeddingEntity) {
            items.removeAll { it.memoryId == embedding.memoryId && it.modelId == embedding.modelId && it.modelRevision == embedding.modelRevision }
            items += embedding
        }
        override suspend fun upsertAll(embeddings: List<MemoryEmbeddingEntity>) { embeddings.forEach { upsert(it) } }
        override suspend fun find(memoryId: Long, modelId: String, modelRevision: String) =
            items.firstOrNull { it.memoryId == memoryId && it.modelId == modelId && it.modelRevision == modelRevision }
        override suspend fun findAllForModel(modelId: String, modelRevision: String) =
            items.filter { it.modelId == modelId && it.modelRevision == modelRevision }
        override suspend fun findForMemories(modelId: String, modelRevision: String, memoryIds: List<Long>) =
            items.filter { it.modelId == modelId && it.modelRevision == modelRevision && it.memoryId in memoryIds }
        override suspend fun findPageForModel(
            modelId: String, modelRevision: String, afterMemoryId: Long, limit: Int
        ) = items.filter {
            it.modelId == modelId && it.modelRevision == modelRevision && it.memoryId > afterMemoryId
        }.sortedBy { it.memoryId }.take(limit)
        override suspend fun deleteForMemory(memoryId: Long): Int { val before = items.size; items.removeAll { it.memoryId == memoryId }; return before - items.size }
        override suspend fun deleteForModel(modelId: String, modelRevision: String): Int { val before = items.size; items.removeAll { it.modelId == modelId && it.modelRevision == modelRevision }; return before - items.size }
    }

    private class FakeChunkEmbeddingDao : SourceChunkEmbeddingDao {
        val items = mutableListOf<SourceChunkEmbeddingEntity>()
        override suspend fun upsert(embedding: SourceChunkEmbeddingEntity) {
            items.removeAll { it.chunkId == embedding.chunkId && it.modelId == embedding.modelId && it.modelRevision == embedding.modelRevision }
            items += embedding
        }
        override suspend fun upsertAll(embeddings: List<SourceChunkEmbeddingEntity>) { embeddings.forEach { upsert(it) } }
        override suspend fun find(chunkId: String, modelId: String, modelRevision: String) =
            items.firstOrNull { it.chunkId == chunkId && it.modelId == modelId && it.modelRevision == modelRevision }
        override suspend fun findAllForModel(modelId: String, modelRevision: String) =
            items.filter { it.modelId == modelId && it.modelRevision == modelRevision }
        override suspend fun findForChunks(modelId: String, modelRevision: String, chunkIds: List<String>) =
            items.filter { it.modelId == modelId && it.modelRevision == modelRevision && it.chunkId in chunkIds }
        override suspend fun findPageForModel(
            modelId: String, modelRevision: String, afterChunkId: String, limit: Int
        ) = items.filter {
            it.modelId == modelId && it.modelRevision == modelRevision && it.chunkId > afterChunkId
        }.sortedBy { it.chunkId }.take(limit)
        override suspend fun deleteForChunk(chunkId: String): Int { val before = items.size; items.removeAll { it.chunkId == chunkId }; return before - items.size }
        override suspend fun deleteForModel(modelId: String, modelRevision: String): Int { val before = items.size; items.removeAll { it.modelId == modelId && it.modelRevision == modelRevision }; return before - items.size }
    }

    private companion object {
        const val MODEL = "intfloat/multilingual-e5-small"
        const val REVISION = "test-revision"
    }
}
