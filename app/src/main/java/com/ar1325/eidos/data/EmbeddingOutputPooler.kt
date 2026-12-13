package com.ar1325.eidos.data

import java.nio.FloatBuffer

/** Attention-mask-aware pooling for transformer outputs shaped [batch, sequence, dimension]. */
object EmbeddingOutputPooler {
    fun pool(
        values: FloatBuffer,
        batch: PaddedTokenBatch,
        descriptor: EmbeddingModelDescriptor
    ): List<FloatArray> {
        val dimension = descriptor.dimension
        val expectedElements = batch.batchSize * batch.sequenceLength * dimension
        require(values.remaining() == expectedElements) {
            "La cantidad de valores de salida no coincide con la forma declarada."
        }

        return List(batch.batchSize) { row ->
            val vector = FloatArray(dimension)
            val rowOffset = row * batch.sequenceLength
            val activeTokens = (0 until batch.sequenceLength).filter { token ->
                batch.attentionMask[rowOffset + token] != 0L
            }
            require(activeTokens.isNotEmpty()) { "Una secuencia no contiene tokens activos." }

            when (descriptor.pooling) {
                EmbeddingPoolingStrategy.CLS -> {
                    val tokenOffset = (rowOffset + activeTokens.first()) * dimension
                    for (column in 0 until dimension) {
                        vector[column] = values.get(tokenOffset + column)
                    }
                }
                EmbeddingPoolingStrategy.MEAN -> {
                    for (token in activeTokens) {
                        val tokenOffset = (rowOffset + token) * dimension
                        for (column in 0 until dimension) {
                            vector[column] += values.get(tokenOffset + column)
                        }
                    }
                    for (column in 0 until dimension) {
                        vector[column] /= activeTokens.size.toFloat()
                    }
                }
            }

            require(vector.all { it.isFinite() }) { "El modelo generó valores no finitos." }
            if (descriptor.l2Normalized) normalize(vector) else vector
        }
    }

    private fun normalize(vector: FloatArray): FloatArray {
        val norm = kotlin.math.sqrt(vector.sumOf { value -> value.toDouble() * value.toDouble() })
        require(norm > 0.0 && norm.isFinite()) { "El modelo generó un embedding nulo." }
        return FloatArray(vector.size) { index -> (vector[index] / norm).toFloat() }
    }
}
