package com.ar1325.eidos.data

data class StoredTextDocument(
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val sha256: String,
    val privatePath: String,
    val text: String
)

interface SourceStorage {
    suspend fun copyTextDocument(uri: String, sourceId: String): StoredTextDocument
    suspend fun delete(privatePath: String)

    /** Removes old files under sources/ that have no matching database record. */
    suspend fun cleanupOrphans(referencedPaths: Set<String>): Int = 0
}
