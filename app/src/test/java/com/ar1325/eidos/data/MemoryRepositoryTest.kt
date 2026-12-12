package com.ar1325.eidos.data

import com.ar1325.eidos.data.local.MemoryDao
import com.ar1325.eidos.data.local.MemoryEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryRepositoryTest {
    @Test
    fun saveTrimsFieldsAndCreatesMemory() = runBlocking {
        val dao = FakeMemoryDao()
        val repository = MemoryRepository(dao)

        repository.save(
            id = null,
            title = "  Una idea  ",
            content = "  Texto de prueba  ",
            createdAt = null
        )

        val saved = dao.memories.value.single()
        assertEquals("Una idea", saved.title)
        assertEquals("Texto de prueba", saved.content)
        assertEquals(saved.updatedAt, saved.createdAt)
        assertNotEquals(0L, saved.id)
    }

    @Test
    fun saveUsesFallbackTitleWhenTitleIsBlank() = runBlocking {
        val dao = FakeMemoryDao()
        val repository = MemoryRepository(dao)

        repository.save(
            id = null,
            title = "   ",
            content = "Una observación",
            createdAt = null
        )

        assertEquals("Sin título", dao.memories.value.single().title)
    }

    @Test
    fun updatePreservesCreationTimeAndChangesUpdatedTime() = runBlocking {
        val dao = FakeMemoryDao()
        val repository = MemoryRepository(dao)
        dao.insert(
            MemoryEntity(
                id = 7,
                title = "Antes",
                content = "",
                createdAt = 100L,
                updatedAt = 100L
            )
        )

        repository.save(
            id = 7,
            title = "Después",
            content = "Actualizado",
            createdAt = 100L
        )

        val saved = dao.memories.value.single()
        assertEquals("Después", saved.title)
        assertEquals(100L, saved.createdAt)
        assertNotEquals(100L, saved.updatedAt)
    }

    @Test
    fun observeMemoriesPassesTrimmedQueryToDao() {
        val dao = FakeMemoryDao()
        val repository = MemoryRepository(dao)

        repository.observeMemories("  contexto personal  ")

        assertEquals("contexto personal", dao.lastObservedQuery)
    }

    @Test
    fun deleteRemovesTheSelectedMemory() = runBlocking {
        val dao = FakeMemoryDao()
        val repository = MemoryRepository(dao)
        val memory = MemoryEntity(
            id = 4,
            title = "Para eliminar",
            content = "Contenido",
            createdAt = 100L,
            updatedAt = 100L
        )
        dao.insert(memory)

        repository.delete(memory)

        assertTrue(dao.memories.value.isEmpty())
    }

    private class FakeMemoryDao : MemoryDao {
        val memories = MutableStateFlow<List<MemoryEntity>>(emptyList())
        var lastObservedQuery: String? = null
            private set
        private var nextId = 1L

        override fun observeMemories(query: String): Flow<List<MemoryEntity>> {
            lastObservedQuery = query
            return memories.asStateFlow()
        }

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
}
