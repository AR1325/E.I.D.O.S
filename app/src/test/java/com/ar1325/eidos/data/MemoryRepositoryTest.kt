package com.ar1325.eidos.data

import com.ar1325.eidos.data.local.MemoryDao
import com.ar1325.eidos.data.local.MemoryEntity
import com.ar1325.eidos.data.local.MemoryRevisionDao
import com.ar1325.eidos.data.local.MemoryRevisionEntity
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryRepositoryTest {
    @Test
    fun saveTrimsFieldsAndCreatesFirstRevision() = runBlocking {
        val dao = FakeMemoryDao()
        val revisions = FakeMemoryRevisionDao()
        val repository = repository(dao, revisions)

        val id = repository.save(null, "  Una idea  ", "  Texto de prueba  ", null, "idea")

        val saved = dao.memories.value.single()
        val revision = revisions.items.value.single()
        assertEquals(id, saved.id)
        assertEquals("Una idea", saved.title)
        assertEquals("Texto de prueba", saved.content)
        assertEquals("idea", saved.memoryType)
        assertEquals("asserted", saved.epistemicStatus)
        assertEquals(saved.createdAt, saved.validFrom)
        assertEquals(1, revision.revisionNumber)
        assertEquals(saved.currentRevisionId, revision.revisionId)
        assertEquals("user", revision.author)
        assertEquals(null, revision.validTo)
    }

    @Test
    fun blankTitleUsesFallback() = runBlocking {
        val dao = FakeMemoryDao()
        val repository = repository(dao, FakeMemoryRevisionDao())

        repository.save(null, "   ", "Una observación", null)

        assertEquals("Sin título", dao.memories.value.single().title)
    }

    @Test
    fun updatePreservesCreationTimeAndClosesPreviousValidityInterval() = runBlocking {
        val dao = FakeMemoryDao()
        val revisions = FakeMemoryRevisionDao()
        val repository = repository(dao, revisions)

        val id = repository.save(null, "Antes", "", 100L)
        val firstRevision = revisions.items.value.single()
        repository.save(id, "Después", "Actualizado", 100L)

        val saved = dao.memories.value.single()
        val history = revisions.items.value
        val closedRevision = history.first { it.revisionNumber == 1 }
        val currentRevision = history.first { it.revisionNumber == 2 }

        assertEquals("Después", saved.title)
        assertEquals(100L, saved.createdAt)
        assertEquals(2, history.size)
        assertEquals(setOf(1, 2), history.map { it.revisionNumber }.toSet())
        assertNotEquals(firstRevision.revisionId, currentRevision.revisionId)
        assertEquals(currentRevision.revisionId, saved.currentRevisionId)
        assertNotNull(closedRevision.validTo)
        assertEquals(currentRevision.validFrom, closedRevision.validTo)
        assertEquals(currentRevision.validFrom, saved.validFrom)
        assertEquals(null, currentRevision.validTo)
    }

    @Test
    fun savingUnchangedMemoryDoesNotCreateDuplicateRevision() = runBlocking {
        val dao = FakeMemoryDao()
        val revisions = FakeMemoryRevisionDao()
        val repository = repository(dao, revisions)

        val id = repository.save(null, "Sin cambios", "Contenido", 100L)
        repository.save(id, "Sin cambios", "Contenido", 100L)

        assertEquals(1, revisions.items.value.size)
        assertEquals(100L, dao.memories.value.single().createdAt)
    }

    @Test
    fun observeMemoriesBuildsFullTextQuery() {
        val dao = FakeMemoryDao()
        val repository = repository(dao, FakeMemoryRevisionDao())

        repository.observeMemories("  CONTEXTO Personal  ")

        assertTrue(dao.lastObservedSql.orEmpty().contains("memories_fts MATCH ?"))
        assertEquals(1, dao.lastObservedArgCount)
    }

    @Test
    fun pagedMemoriesUsesTheSanitizedFullTextExpression() = runBlocking {
        val dao = FakeMemoryDao()
        val repository = repository(dao, FakeMemoryRevisionDao())

        repository.pagedMemories("CONTEXTO personal").first()

        assertTrue(dao.lastPagingSql.orEmpty().contains("memories_fts MATCH ?"))
        assertEquals(1, dao.lastPagingArgCount)
    }

    @Test
    fun pagedMemoriesLeavesUnfilteredListUnrestrictedBySearchPrivacyFilter() = runBlocking {
        val dao = FakeMemoryDao()
        val repository = repository(dao, FakeMemoryRevisionDao())

        repository.pagedMemories("").first()

        assertTrue(!dao.lastPagingSql.orEmpty().contains("memories_fts MATCH ?"))
        assertEquals(0, dao.lastPagingArgCount)
    }

    @Test
    fun observeMemoryCountUsesTheSameSearchAndPrivacyFilterAsTheList() = runBlocking {
        val dao = FakeMemoryDao()
        val repository = repository(dao, FakeMemoryRevisionDao())

        repository.observeMemoryCount("CONTEXTO personal").first()

        assertTrue(dao.lastCountSql.orEmpty().contains("SELECT COUNT(*)"))
        assertTrue(dao.lastCountSql.orEmpty().contains("memories_fts MATCH ?"))
        assertTrue(dao.lastCountSql.orEmpty().contains("sensitive = 0"))
        assertEquals(1, dao.lastCountArgCount)
    }

    @Test
    fun observeMemoryCountWithoutSearchIncludesSensitiveMemories() = runBlocking {
        val dao = FakeMemoryDao()
        val repository = repository(dao, FakeMemoryRevisionDao())

        repository.observeMemoryCount("").first()

        assertTrue(dao.lastCountSql.orEmpty().contains("SELECT COUNT(*)"))
        assertTrue(!dao.lastCountSql.orEmpty().contains("memories_fts MATCH ?"))
        assertTrue(!dao.lastCountSql.orEmpty().contains("sensitive = 0"))
        assertEquals(0, dao.lastCountArgCount)
    }

    @Test
    fun findMemoriesByIdsSplitsLargeIdSetsIntoSafeSqlBatches() = runBlocking {
        val dao = FakeMemoryDao()
        val repository = repository(dao, FakeMemoryRevisionDao())

        repository.findMemoriesByIds((1L..1001L).toList())

        assertEquals(listOf(900, 101), dao.findByIdsBatchSizes)
    }

    @Test
    fun deleteRemovesTheSelectedMemory() = runBlocking {
        val dao = FakeMemoryDao()
        val repository = repository(dao, FakeMemoryRevisionDao())
        val id = repository.save(null, "Para eliminar", "Contenido", null)
        val memory = dao.findById(id)!!

        repository.delete(memory)

        assertTrue(dao.memories.value.isEmpty())
    }

    @Test
    fun sensitiveFlagIsPersistedAndPreservedWhenAnEditOmitsIt() = runBlocking {
        val dao = FakeMemoryDao()
        val repository = repository(dao, FakeMemoryRevisionDao())
        val id = repository.save(null, "Privado", "Contenido", null, sensitive = true)
        assertTrue(dao.findById(id)?.sensitive == true)
        repository.save(id, "Privado editado", "Contenido actualizado", null)
        assertTrue(
            "An ordinary edit must preserve the existing privacy classification",
            dao.findById(id)?.sensitive == true
        )
    }

    @Test
    fun saveBatchPersistsSensitiveClassificationForEveryBlock() = runBlocking {
        val dao = FakeMemoryDao()
        val repository = repository(dao, FakeMemoryRevisionDao())

        repository.saveBatch(
            listOf(
                MemoryDraft("Privado A", "Contenido A", sensitive = true),
                MemoryDraft("Privado B", "Contenido B", sensitive = true)
            )
        )

        assertEquals(2, dao.memories.value.size)
        assertTrue(dao.memories.value.all { it.sensitive })
    }

    @Test
    fun unknownTypeFallsBackToNote() = runBlocking {
        val dao = FakeMemoryDao()
        val repository = repository(dao, FakeMemoryRevisionDao())

        repository.save(null, "Una idea", "", null, "unknown")

        assertEquals("note", dao.memories.value.single().memoryType)
    }

    @Test
    fun everySavedMemoryHasACurrentRevision() = runBlocking {
        val dao = FakeMemoryDao()
        val revisions = FakeMemoryRevisionDao()
        val repository = repository(dao, revisions)

        repository.save(null, "Con historial", "", null)

        val currentId = dao.memories.value.single().currentRevisionId
        assertNotNull(currentId)
        assertTrue(revisions.items.value.any { it.revisionId == currentId })
    }

    @Test
    fun saveBatchPersistsAllNonBlankDraftsInOneTransaction() = runBlocking {
        val dao = FakeMemoryDao()
        val revisions = FakeMemoryRevisionDao()
        var transactionCount = 0
        val runner = object : TransactionRunner {
            override suspend fun <T> withTransaction(block: suspend () -> T): T {
                transactionCount += 1
                return block()
            }
        }
        val repository = MemoryRepository(dao, revisions, runner)

        val ids = repository.saveBatch(
            listOf(
                MemoryDraft("Proyecto local", "Investigar modelos locales"),
                MemoryDraft("NEXUS", "Una idea para mejorar el panel"),
                MemoryDraft("   ", "  ")
            )
        )

        assertEquals(2, ids.size)
        assertEquals(2, dao.memories.value.size)
        assertEquals(2, revisions.items.value.size)
        assertEquals(1, transactionCount)
        assertEquals(setOf("Proyecto local", "NEXUS"), dao.memories.value.map { it.title }.toSet())
        assertTrue(dao.memories.value.all { memory ->
            revisions.items.value.any { it.memoryId == memory.id && it.revisionId == memory.currentRevisionId }
        })
    }
    private fun repository(
        dao: FakeMemoryDao,
        revisions: FakeMemoryRevisionDao
    ) = MemoryRepository(dao, revisions, DirectTransactionRunner)

    private object DirectTransactionRunner : TransactionRunner {
        override suspend fun <T> withTransaction(block: suspend () -> T): T = block()
    }

    private class FakeMemoryDao : MemoryDao {
        val memories = MutableStateFlow<List<MemoryEntity>>(emptyList())
        var lastObservedSql: String? = null
            private set
        var lastObservedArgCount: Int = 0
            private set
        var lastPagingSql: String? = null
            private set
        var lastPagingArgCount: Int = 0
            private set
        var lastCountSql: String? = null
            private set
        var lastCountArgCount: Int = 0
            private set
        val findByIdsBatchSizes = mutableListOf<Int>()
        private var nextId = 1L

        override fun observeMemories(query: SupportSQLiteQuery): Flow<List<MemoryEntity>> {
            lastObservedSql = query.sql
            lastObservedArgCount = query.argCount
            return memories.asStateFlow()
        }

        override fun pagingMemories(query: SupportSQLiteQuery): androidx.paging.PagingSource<Int, MemoryEntity> {
            lastPagingSql = query.sql
            lastPagingArgCount = query.argCount
            return emptyPagingSource()
        }

        override fun observeRecentMemories(limit: Int): Flow<List<MemoryEntity>> =
            memories.asStateFlow()

        override fun observeMemoryCount(query: SupportSQLiteQuery): Flow<Int> {
            lastCountSql = query.sql
            lastCountArgCount = query.argCount
            return memories.map { rows ->
                rows.count { memory ->
                    memory.deletedAt == null && (query.argCount == 0 || !memory.sensitive)
                }
            }
        }

        override suspend fun findById(id: Long): MemoryEntity? =
            memories.value.firstOrNull { it.id == id }

        override suspend fun findByIds(ids: List<Long>): List<MemoryEntity> {
            findByIdsBatchSizes += ids.size
            return memories.value.filter { it.id in ids }
        }

        override suspend fun countForEmbedding(): Int =
            memories.value.count { it.deletedAt == null && !it.sensitive }

        override suspend fun pageForEmbedding(limit: Int, afterId: Long): List<MemoryEntity> =
            memories.value.filter { it.deletedAt == null && !it.sensitive && it.id > afterId }
                .sortedBy { it.id }.take(limit)

        override suspend fun insert(memory: MemoryEntity): Long {
            val id = if (memory.id == 0L) nextId++ else memory.id
            memories.value = memories.value + memory.copy(id = id)
            return id
        }

        override suspend fun update(memory: MemoryEntity) {
            memories.value = memories.value.map {
                if (it.id == memory.id) memory else it
            }
        }

        override suspend fun delete(memory: MemoryEntity) {
            memories.value = memories.value.filterNot { it.id == memory.id }
        }
    }

    private class FakeMemoryRevisionDao : MemoryRevisionDao {
        val items = MutableStateFlow<List<MemoryRevisionEntity>>(emptyList())

        override fun observeRevisions(memoryId: Long): Flow<List<MemoryRevisionEntity>> =
            items.asStateFlow().map { all ->
                all.filter { it.memoryId == memoryId }.sortedByDescending { it.revisionNumber }
            }

        override suspend fun nextRevisionNumber(memoryId: Long): Int =
            (items.value.filter { it.memoryId == memoryId }
                .maxOfOrNull { it.revisionNumber } ?: 0) + 1

        override suspend fun closeValidityInterval(
            revisionId: String,
            memoryId: Long,
            validTo: Long
        ): Int {
            var changed = 0
            items.value = items.value.map { revision ->
                if (
                    revision.revisionId == revisionId &&
                    revision.memoryId == memoryId &&
                    revision.validTo == null
                ) {
                    changed = 1
                    revision.copy(validTo = validTo)
                } else {
                    revision
                }
            }
            return changed
        }

        override suspend fun insert(revision: MemoryRevisionEntity) {
            items.value = items.value + revision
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
