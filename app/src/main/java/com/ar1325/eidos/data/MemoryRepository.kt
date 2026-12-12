package com.ar1325.eidos.data

import com.ar1325.eidos.data.local.MemoryDao
import com.ar1325.eidos.data.local.MemoryEntity
import kotlinx.coroutines.flow.Flow

class MemoryRepository(
    private val dao: MemoryDao
) {
    fun observeMemories(query: String): Flow<List<MemoryEntity>> =
        dao.observeMemories(query.trim())

    suspend fun save(
        id: Long?,
        title: String,
        content: String,
        createdAt: Long?
    ) {
        val now = System.currentTimeMillis()
        val cleanTitle = title.trim().ifBlank { "Sin título" }
        val memory = MemoryEntity(
            id = id ?: 0,
            title = cleanTitle,
            content = content.trim(),
            createdAt = createdAt ?: now,
            updatedAt = now
        )
        if (id == null) dao.insert(memory) else dao.update(memory)
    }

    suspend fun delete(memory: MemoryEntity) {
        dao.delete(memory)
    }
}
