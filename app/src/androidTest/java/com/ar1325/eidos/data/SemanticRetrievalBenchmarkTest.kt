package com.ar1325.eidos.data

import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Random

/**
 * Device-side CPU benchmark for the exact cosine ranking kernel.
 *
 * This intentionally isolates vector ranking from ONNX query embedding and SQLite I/O.
 * Run on a physical Galaxy A55 for meaningful device numbers. It is not a database
 * end-to-end benchmark and must not be used to claim Room paging latency.
 */
@RunWith(AndroidJUnit4::class)
class SemanticRetrievalBenchmarkTest {
    @Test
    fun comparesFullScanWithPagedTopKAtIncreasingCorpusSizes() {
        if (!isPhysicalGalaxyA55()) {
            Log.i(TAG, "SKIP: physical Galaxy A55 required; device=" + android.os.Build.MODEL)
            return
        }
        val sizes = listOf(100, 1_000, 5_000, 10_000)
        val dimension = 384
        val pageSize = 64
        val topK = 48
        val warmups = 2
        val repetitions = 7
        val random = Random(0xE1D05L)
        val query = randomVector(random, dimension)

        Log.i(TAG, "START dimension=" + dimension + " pageSize=" + pageSize +
            " topK=" + topK + " warmups=" + warmups + " repetitions=" + repetitions +
            "; ranking-only, SQLite/ONNX excluded")

        sizes.forEach { size ->
            val corpus = List(size) { index -> index to randomVector(random, dimension) }

            repeat(warmups) {
                SemanticVectorSearch.rank(query, corpus, topK)
                rankPaged(query, corpus, pageSize, topK)
            }

            val fullTimes = LongArray(repetitions) {
                measureNanos { SemanticVectorSearch.rank(query, corpus, topK) }
            }
            val pagedTimes = LongArray(repetitions) {
                measureNanos { rankPaged(query, corpus, pageSize, topK) }
            }

            val fullResult = SemanticVectorSearch.rank(query, corpus, topK)
            val pagedResult = rankPaged(query, corpus, pageSize, topK)
            assertEquals(
                "Paged exact top-K must match the full exact scan at N=" + size,
                fullResult.map { it.item },
                pagedResult.map { it.item }
            )
            fullResult.zip(pagedResult).forEach { (full, paged) ->
                assertEquals(full.similarity, paged.similarity, 0.000001f)
            }

            val fullMedian = percentile(fullTimes, 0.50)
            val fullP95 = percentile(fullTimes, 0.95)
            val pagedMedian = percentile(pagedTimes, 0.50)
            val pagedP95 = percentile(pagedTimes, 0.95)
            Log.i(TAG, "RESULT n=" + size + " dim=" + dimension +
                " full_median_ms=" + (fullMedian / 1_000_000.0) +
                " full_p95_ms=" + (fullP95 / 1_000_000.0) +
                " paged_median_ms=" + (pagedMedian / 1_000_000.0) +
                " paged_p95_ms=" + (pagedP95 / 1_000_000.0) +
                " exact_topk_match=true")
            assertTrue("Full scan duration must be positive", fullMedian > 0L)
            assertTrue("Paged scan duration must be positive", pagedMedian > 0L)
        }

        Log.i(TAG, "COMPLETE device=" + android.os.Build.MODEL +
            " sdk=" + android.os.Build.VERSION.SDK_INT)
    }

    private fun rankPaged(
        query: FloatArray,
        corpus: List<Pair<Int, FloatArray>>,
        pageSize: Int,
        topK: Int
    ): List<SemanticMatch<Int>> {
        val retained = linkedMapOf<Int, FloatArray>()
        corpus.chunked(pageSize).forEach { page ->
            val merged = buildList<Pair<Int, FloatArray>>(retained.size + page.size) {
                retained.forEach { (key, vector) -> add(key to vector) }
                addAll(page)
            }
            val ranked = SemanticVectorSearch.rank(query, merged, topK)
            val vectorsByKey = merged.associate { it.first to it.second }
            retained.clear()
            ranked.forEach { match ->
                vectorsByKey[match.item]?.let { retained[match.item] = it }
            }
        }
        return SemanticVectorSearch.rank(
            queryVector = query,
            candidates = retained.entries.map { it.key to it.value },
            limit = topK
        )
    }

    private fun isPhysicalGalaxyA55(): Boolean =
        android.os.Build.MANUFACTURER.equals("samsung", ignoreCase = true) &&
            android.os.Build.MODEL.startsWith("SM-A556")

    private fun randomVector(random: Random, dimension: Int): FloatArray =
        FloatArray(dimension) { random.nextFloat() * 2f - 1f }

    private fun measureNanos(block: () -> Unit): Long {
        val start = SystemClock.elapsedRealtimeNanos()
        block()
        return SystemClock.elapsedRealtimeNanos() - start
    }

    private fun percentile(samples: LongArray, percentile: Double): Long {
        val sorted = samples.sorted()
        val index = kotlin.math.ceil(percentile * sorted.size).toInt()
            .coerceIn(1, sorted.size) - 1
        return sorted[index]
    }

    private companion object {
        const val TAG = "EIDOS_BENCH"
    }
}
