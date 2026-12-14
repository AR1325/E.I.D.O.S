package com.ar1325.eidos.data

import android.os.SystemClock
import android.util.Log
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ar1325.eidos.data.local.EidosDatabase
import com.ar1325.eidos.data.local.MemoryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Random

/** Room-backed benchmark of memory embedding reads, validation, BLOB decoding and ranking. */
@RunWith(AndroidJUnit4::class)
class RoomSemanticRetrievalBenchmarkTest {
    @Test
    fun comparesFullAndPagedRoomRetrievalOnGalaxyA55() = runBlocking {
        if (!isPhysicalGalaxyA55()) {
            Log.i(TAG, "SKIP: physical Galaxy A55 required; device=" + android.os.Build.MODEL)
            return@runBlocking
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, EidosDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val modelId = "benchmark/multilingual-e5-small"
        val revision = "synthetic-v1"
        val dimension = 384
        val pageSize = 64
        val topK = 48
        val sizes = listOf(100, 1_000, 5_000, 10_000)
        val repetitions = 5
        val random = Random(0xE1D05L)
        val query = randomVector(random, dimension)
        val now = System.currentTimeMillis()

        try {
            database.openHelper.writableDatabase.execSQL(
                "INSERT INTO workspaces (id, name, createdAt, updatedAt) VALUES (?, ?, ?, ?)",
                arrayOf<Any>("benchmark", "Benchmark", now, now)
            )

            val memories = ArrayList<MemoryEntity>(sizes.last())
            database.withTransaction {
                repeat(sizes.last()) { index ->
                    val title = "Benchmark memory " + index
                    val body = "Synthetic semantic retrieval record about topic " + (index % 97) + " and item " + index
                    val memory = MemoryEntity(
                        uuid = "benchmark-" + index,
                        workspaceId = "benchmark",
                        memoryType = "note",
                        title = title,
                        content = body,
                        normalizedContent = (title + " " + body).lowercase(),
                        sourceId = null,
                        epistemicStatus = "asserted",
                        interpretationConfidence = null,
                        createdAt = now,
                        updatedAt = now,
                        recordedAt = now,
                        validFrom = now,
                        validTo = null,
                        currentRevisionId = null,
                        deletedAt = null,
                        sensitive = false
                    )
                    val id = database.memoryDao().insert(memory)
                    memories += memory.copy(id = id)
                }
            }

            val vectors = memories.map { randomVector(random, dimension) }
            val store = EmbeddingStore(
                memoryDao = database.memoryDao(),
                sourceChunkDao = database.sourceChunkDao(),
                memoryEmbeddingDao = database.memoryEmbeddingDao(),
                sourceChunkEmbeddingDao = database.sourceChunkEmbeddingDao()
            )

            Log.i(TAG, "START device=" + android.os.Build.MODEL + " dimension=" + dimension +
                " pageSize=" + pageSize + " topK=" + topK +
                "; Room in-memory DB, memory rows only, ONNX excluded")

            sizes.forEach { size ->
                database.memoryEmbeddingDao().deleteForModel(modelId, revision)
                val drafts = memories.take(size).mapIndexed { index, memory ->
                    MemoryEmbeddingDraft(
                        memoryId = memory.id,
                        sourceTextSnapshot = memory.title + "\n" + memory.content,
                        vector = vectors[index],
                        embeddedAt = now
                    )
                }
                val indexed = store.indexMemoryBatch(modelId, revision, drafts)
                assertEquals("All synthetic memories should be indexed", size, indexed)

                repeat(1) {
                    fullSearch(store, query, modelId, revision, topK)
                    pagedSearch(store, query, modelId, revision, pageSize, topK)
                }
                val fullTimes = LongArray(repetitions) { measureSuspend {
                    fullSearch(store, query, modelId, revision, topK)
                } }
                val pagedTimes = LongArray(repetitions) { measureSuspend {
                    pagedSearch(store, query, modelId, revision, pageSize, topK)
                } }

                val full = fullSearch(store, query, modelId, revision, topK)
                val paged = pagedSearch(store, query, modelId, revision, pageSize, topK)
                assertEquals("Paged Room retrieval must preserve exact top-K at N=" + size,
                    full.map { it.item }, paged.map { it.item })
                full.zip(paged).forEach { (a, b) ->
                    assertEquals(a.similarity, b.similarity, 0.000001f)
                }

                Log.i(TAG, "RESULT n=" + size +
                    " full_median_ms=" + (percentile(fullTimes, 0.50) / 1_000_000.0) +
                    " full_p95_ms=" + (percentile(fullTimes, 0.95) / 1_000_000.0) +
                    " paged_median_ms=" + (percentile(pagedTimes, 0.50) / 1_000_000.0) +
                    " paged_p95_ms=" + (percentile(pagedTimes, 0.95) / 1_000_000.0) +
                    " exact_topk_match=true")
            }
        } finally {
            database.close()
        }
    }

    private suspend fun fullSearch(
        store: EmbeddingStore, query: FloatArray, modelId: String, revision: String, topK: Int
    ): List<SemanticMatch<Long>> {
        val candidates = store.currentMemoryEmbeddings(modelId, revision)
        return withContext(Dispatchers.Default) {
            SemanticVectorSearch.rank(query, candidates.map { it.memory.id to it.vector }, topK)
        }
    }

    private suspend fun pagedSearch(
        store: EmbeddingStore, query: FloatArray, modelId: String, revision: String,
        pageSize: Int, topK: Int
    ): List<SemanticMatch<Long>> {
        val retained = linkedMapOf<Long, FloatArray>()
        var afterId = 0L
        while (true) {
            val page = store.currentMemoryEmbeddingsPage(modelId, revision, afterId, pageSize)
            withContext(Dispatchers.Default) {
                val merged = buildList<Pair<Long, FloatArray>>(retained.size + page.items.size) {
                    retained.forEach { (id, vector) -> add(id to vector) }
                    page.items.forEach { add(it.memory.id to it.vector) }
                }
                val ranked = SemanticVectorSearch.rank(query, merged, topK)
                val vectorsById = merged.associate { it.first to it.second }
                retained.clear()
                ranked.forEach { match -> vectorsById[match.item]?.let { retained[match.item] = it } }
            }
            if (!page.hasMore) break
            afterId = checkNotNull(page.nextAfterId)
        }
        return withContext(Dispatchers.Default) {
            SemanticVectorSearch.rank(query, retained.entries.map { it.key to it.value }, topK)
        }
    }

    private fun isPhysicalGalaxyA55(): Boolean =
        android.os.Build.MANUFACTURER.equals("samsung", ignoreCase = true) &&
            android.os.Build.MODEL.startsWith("SM-A556")

    private fun randomVector(random: Random, dimension: Int): FloatArray =
        FloatArray(dimension) { random.nextFloat() * 2f - 1f }

    private suspend fun measureSuspend(block: suspend () -> Unit): Long {
        val start = SystemClock.elapsedRealtimeNanos()
        block()
        return SystemClock.elapsedRealtimeNanos() - start
    }

    private fun percentile(samples: LongArray, percentile: Double): Long {
        val sorted = samples.sorted()
        val index = kotlin.math.ceil(percentile * sorted.size).toInt().coerceIn(1, sorted.size) - 1
        return sorted[index]
    }

    private companion object {
        const val TAG = "EIDOS_ROOM_BENCH"
    }
}
