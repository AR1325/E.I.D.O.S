package com.ar1325.eidos.data

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Converts model output to a stable float32 little-endian representation for SQLite BLOBs.
 * Vectors are expected to be finite and non-zero before similarity calculations.
 */
object EmbeddingVectorCodec {
    fun encode(vector: FloatArray): ByteArray {
        require(vector.isNotEmpty()) { "El vector no puede estar vacío." }
        require(vector.all { it.isFinite() }) { "El vector contiene valores no finitos." }

        return ByteBuffer.allocate(vector.size * Float.SIZE_BYTES)
            .order(ByteOrder.LITTLE_ENDIAN)
            .apply { vector.forEach { putFloat(it) } }
            .array()
    }

    fun decode(bytes: ByteArray, dimension: Int): FloatArray {
        require(dimension > 0) { "La dimensión debe ser mayor que cero." }
        require(bytes.size == dimension * Float.SIZE_BYTES) {
            "El tamaño del BLOB no coincide con la dimensión declarada."
        }
        return ByteBuffer.wrap(bytes)
            .order(ByteOrder.LITTLE_ENDIAN)
            .asFloatBuffer()
            .let { buffer -> FloatArray(dimension) { buffer.get() } }
            .also { vector ->
                require(vector.all { it.isFinite() }) { "El vector almacenado contiene valores no finitos." }
            }
    }

    fun cosineSimilarity(left: FloatArray, right: FloatArray): Float {
        require(left.isNotEmpty() && left.size == right.size) {
            "Los vectores deben tener la misma dimensión y no estar vacíos."
        }
        require(left.all { it.isFinite() } && right.all { it.isFinite() }) {
            "La similitud no admite valores no finitos."
        }

        var dot = 0.0
        var leftNorm = 0.0
        var rightNorm = 0.0
        for (index in left.indices) {
            val a = left[index].toDouble()
            val b = right[index].toDouble()
            dot += a * b
            leftNorm += a * a
            rightNorm += b * b
        }
        require(leftNorm > 0.0 && rightNorm > 0.0) {
            "La similitud coseno no está definida para vectores nulos."
        }
        return (dot / (kotlin.math.sqrt(leftNorm) * kotlin.math.sqrt(rightNorm)))
            .toFloat()
            .coerceIn(-1f, 1f)
    }

    fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString(separator = "") { byte ->
            "%02x".format(byte.toInt() and 0xff)
        }
    }
}
