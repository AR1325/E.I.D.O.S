package com.ar1325.eidos.data

import com.ar1325.eidos.data.local.SourceChunkDao
import com.ar1325.eidos.data.local.SourceChunkEntity
import com.ar1325.eidos.data.local.SourceDao
import com.ar1325.eidos.data.local.SourceEntity
import com.ar1325.eidos.data.local.MemoryEvidenceDao
import com.ar1325.eidos.data.local.MemoryEvidenceEntity
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceRepositoryTest {
    @Test
    fun pagedSourcesCreatesRoomPagingSource() = runBlocking {
        val fixture = Fixture("Source pagination")

        fixture.repository.pagedSources().first()

        assertTrue(fixture.sources.pagingSourceRequested)
    }

    @Test
    fun sourceCountReflectsPersistedSources() = runBlocking {
        val fixture = Fixture("Source count")
        assertEquals(0, fixture.repository.observeSourceCount().first())

        fixture.repository.importDocument("content://picker/count")

        assertEquals(1, fixture.repository.observeSourceCount().first())
    }

    @Test
    fun pagedChunksUsesSourceScopedRoomPagingSource() = runBlocking {
        val fixture = Fixture("Chunk paging source")
        fixture.repository.pagedChunks("source-1").first()
        assertTrue(fixture.chunks.pagingChunksRequested)
        assertEquals("source-1", fixture.chunks.requestedSourceId)
    }

    @Test
    fun importCopiesSourceMetadataAndExtractsChunks() = runBlocking {
        val fixture = Fixture("A cognitive memory source. ".repeat(100))
        val result = fixture.repository.importDocument("content://picker/document/1")
        assertFalse(result.duplicate)
        assertEquals("notes.md", result.source.displayName)
        assertEquals("ready", result.source.ingestionStatus)
        assertTrue(result.source.privatePath?.startsWith("sources/") == true)
        assertTrue(result.source.sha256?.isNotBlank() == true)
        assertTrue(result.chunkCount > 1)
        assertEquals(1, fixture.sources.items.value.size)
        assertEquals(result.chunkCount, fixture.chunks.items.value.size)
        assertTrue(fixture.chunks.items.value.all { it.sourceId == result.source.id })
    }

    @Test
    fun duplicateContentIsNotStoredTwiceAndTemporaryCopyIsRemoved() = runBlocking {
        val fixture = Fixture("Same document content")
        val first = fixture.repository.importDocument("content://picker/first")
        val second = fixture.repository.importDocument("content://picker/second")
        assertFalse(first.duplicate)
        assertTrue(second.duplicate)
        assertEquals(first.source.id, second.source.id)
        assertEquals(1, fixture.sources.items.value.size)
        assertEquals(1, fixture.storage.deletedPaths.size)
        assertEquals(1, fixture.chunks.items.value.size)
    }

    @Test
    fun sensitiveImportIsMarkedAndDuplicateSensitiveImportUpgradesExistingSource() = runBlocking {
        val fixture = Fixture("Same private document")
        val first = fixture.repository.importDocument("content://picker/first")
        val second = fixture.repository.importDocument("content://picker/second", sensitive = true)
        assertFalse(first.source.sensitive)
        assertTrue(second.duplicate)
        assertTrue(second.source.sensitive)
        assertTrue(fixture.sources.items.value.single().sensitive)
    }

    @Test
    fun deleteSourceRemovesMetadataAndPrivateOriginal() = runBlocking {
        val fixture = Fixture("Document to delete")
        val imported = fixture.repository.importDocument("content://picker/delete")
        fixture.repository.deleteSource(imported.source.id)
        assertTrue(fixture.sources.items.value.isEmpty())
        assertTrue("All child chunks must be purged", fixture.chunks.items.value.isEmpty())
        assertTrue(fixture.storage.deletedPaths.contains(imported.source.privatePath))
    }

    private class Fixture(text: String) {
        val chunks = FakeSourceChunkDao()
        val sources = FakeSourceDao(chunks)
        val evidence = FakeMemoryEvidenceDao()
        val storage = FakeStorage(
            StoredTextDocument(
                displayName = "notes.md",
                mimeType = "text/markdown",
                sizeBytes = text.toByteArray().size.toLong(),
                sha256 = "stable-hash",
                privatePath = "sources/placeholder.md",
                text = text
            )
        )
        val repository = SourceRepository(sources, chunks, evidence, storage, DirectTransactionRunner)
    }

    private class FakeMemoryEvidenceDao : MemoryEvidenceDao {
        override fun observeForMemory(memoryId: Long) = emptyFlow<List<MemoryEvidenceEntity>>()
        override suspend fun insert(evidence: MemoryEvidenceEntity) = Unit
        override suspend fun deleteForSource(sourceId: String): Int = 0
    }

    private object DirectTransactionRunner : TransactionRunner {
        override suspend fun <T> withTransaction(block: suspend () -> T): T = block()
    }

    private class FakeStorage(private val template: StoredTextDocument) : SourceStorage {
        val deletedPaths = mutableListOf<String>()
        override suspend fun copyTextDocument(uri: String, sourceId: String): StoredTextDocument =
            template.copy(privatePath = "sources/" + sourceId + ".md")
        override suspend fun delete(privatePath: String) {
            deletedPaths += privatePath
        }
    }

    private class FakeSourceDao(private val chunks: FakeSourceChunkDao) : SourceDao {
        val items = MutableStateFlow<List<SourceEntity>>(emptyList())
        var pagingSourceRequested = false
        override fun observeSources(): Flow<List<SourceEntity>> = items.asStateFlow()
        override fun observeSourceCount(): Flow<Int> = items.map { it.size }
        override fun pagingSources(): androidx.paging.PagingSource<Int, SourceEntity> {
            pagingSourceRequested = true
            return emptyPagingSource()
        }
        override suspend fun findById(id: String): SourceEntity? =
            items.value.firstOrNull { it.id == id }
        override suspend fun findBySha256(sha256: String): SourceEntity? =
            items.value.firstOrNull { it.sha256 == sha256 }
        override suspend fun insert(source: SourceEntity) {
            items.value = items.value + source
        }
        override suspend fun update(source: SourceEntity) {
            items.value = items.value.map { if (it.id == source.id) source else it }
        }
        override suspend fun deleteById(sourceId: String): Int {
            val before = items.value.size
            items.value = items.value.filterNot { it.id == sourceId }
            chunks.removeForSource(sourceId)
            return before - items.value.size
        }
        override suspend fun allPrivatePaths(): List<String> = items.value.mapNotNull { it.privatePath }
    }

    private class FakeSourceChunkDao : SourceChunkDao {
        var pagingChunksRequested = false
        var requestedSourceId: String? = null
        override fun pagingChunks(sourceId: String): androidx.paging.PagingSource<Int, SourceChunkEntity> {
            pagingChunksRequested = true
            requestedSourceId = sourceId
            return emptyPagingSource()
        }
        val items = MutableStateFlow<List<SourceChunkEntity>>(emptyList())
        override suspend fun findById(id: String): SourceChunkEntity? =
            items.value.firstOrNull { it.id == id }
        override suspend fun findByIds(ids: List<String>): List<SourceChunkEntity> =
            items.value.filter { it.id in ids }
        override suspend fun findEligibleByIds(ids: List<String>): List<SourceChunkEntity> =
            items.value.filter { it.id in ids }
        override suspend fun deleteForSource(sourceId: String): Int {
            val before = items.value.size
            removeForSource(sourceId)
            return before - items.value.size
        }
        fun removeForSource(sourceId: String) { items.value = items.value.filterNot { it.sourceId == sourceId } }
        override suspend fun countReadyForEmbedding(): Int = items.value.size
        override suspend fun pageReadyForEmbedding(limit: Int, afterId: String): List<SourceChunkEntity> =
            items.value.filter { it.id > afterId }.sortedBy { it.id }.take(limit)
        override fun observeChunks(sourceId: String): Flow<List<SourceChunkEntity>> =
            items.asStateFlow()
        override suspend fun insertAll(chunks: List<SourceChunkEntity>) {
            items.value = items.value + chunks
        }

        override suspend fun deleteById(id: String): Int {
            val before = items.value.size
            items.value = items.value.filterNot { it.id == id }
            return before - items.value.size
        }
    }
    private companion object {
        fun <T : Any> emptyPagingSource(): androidx.paging.PagingSource<Int, T> =
            object : androidx.paging.PagingSource<Int, T>() {
                override suspend fun load(params: androidx.paging.PagingSource.LoadParams<Int>) =
                    androidx.paging.PagingSource.LoadResult.Page<Int, T>(emptyList(), null, null)
                override fun getRefreshKey(state: androidx.paging.PagingState<Int, T>): Int? = null
            }
    }

}
