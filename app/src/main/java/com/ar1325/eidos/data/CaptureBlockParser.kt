package com.ar1325.eidos.data

/** Splits pasted text into independent captures using one or more blank lines. */
fun parseCaptureBlocks(rawText: String): List<String> {
    if (rawText.isBlank()) return emptyList()

    return rawText.trim()
        .split(Regex("\\r?\\n[\\t ]*\\r?\\n+"))
        .map { it.trim() }
        .filter { it.isNotBlank() }
}
