package com.ar1325.eidos.data

import com.ar1325.eidos.data.local.SourceChunkDao
import com.ar1325.eidos.data.local.SourceChunkEntity
import com.ar1325.eidos.data.local.SourceDao
import com.ar1325.eidos.data.local.SourceEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceRepositoryTest {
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

    private class Fixture(text: String) {
        val sources = FakeSourceDao()
        val chunks = FakeSourceChunkDao()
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
        val repository = SourceRepository(sources, chunks, storage, DirectTransactionRunner)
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

    private class FakeSourceDao : SourceDao {
        val items = MutableStateFlow<List<SourceEntity>>(emptyList())
        override fun observeSources(): Flow<List<SourceEntity>> = items.asStateFlow()
        override suspend fun findById(id: String): SourceEntity? =
            items.value.firstOrNull { it.id == id }
        override suspend fun findBySha256(sha256: String): SourceEntity? =
            items.value.firstOrNull { it.sha256 == sha256 }
        override suspend fun insert(source: SourceEntity) {
            items.value = items.value + source
        }
    }

    private class FakeSourceChunkDao : SourceChunkDao {
        val items = MutableStateFlow<List<SourceChunkEntity>>(emptyList())
        override suspend fun findById(id: String): SourceChunkEntity? =
            items.value.firstOrNull { it.id == id }
        override suspend fun findByIds(ids: List<String>): List<SourceChunkEntity> =
            items.value.filter { it.id in ids }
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
}
