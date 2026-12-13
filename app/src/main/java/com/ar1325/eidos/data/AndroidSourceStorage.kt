package com.ar1325.eidos.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale

class AndroidSourceStorage(context: Context) : SourceStorage {
    private val appContext = context.applicationContext

    override suspend fun copyTextDocument(uri: String, sourceId: String): StoredTextDocument =
        withContext(Dispatchers.IO) {
            val parsedUri = Uri.parse(uri)
            require(parsedUri.scheme == "content") { "Selecciona un documento desde Android." }
            val resolver = appContext.contentResolver
            val queriedName = resolver.query(
                parsedUri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
            )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }

            val displayName = sanitizeDisplayName(queriedName ?: parsedUri.lastPathSegment)
            val extension = extensionOf(displayName)
            val mime = (
                resolver.getType(parsedUri)
                    ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
                    ?: "text/plain"
                ).substringBefore(';').lowercase(Locale.ROOT)

            require(isSupportedText(displayName, mime)) {
                "Se admiten documentos TXT, Markdown, CSV, JSON, XML, HTML y YAML."
            }

            val directory = File(appContext.filesDir, "sources")
            if (!directory.exists() && !directory.mkdirs()) {
                throw IllegalStateException("No se pudo crear el almacenamiento privado de fuentes.")
            }
            val safeExtension = extension.takeIf { it.matches(Regex("[a-z0-9]{1,10}")) } ?: "txt"
            val relativePath = "sources/" + sourceId + "." + safeExtension
            val destination = File(directory, sourceId + "." + safeExtension)
            val digest = MessageDigest.getInstance("SHA-256")
            val textBytes = ByteArrayOutputStream()
            var totalBytes = 0L

            try {
                val input = resolver.openInputStream(parsedUri)
                    ?: throw IllegalArgumentException("Android no pudo abrir el documento.")
                input.use { stream ->
                    FileOutputStream(destination).use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val read = stream.read(buffer)
                            if (read < 0) break
                            totalBytes += read
                            require(totalBytes <= MAX_DOCUMENT_BYTES) {
                                "El documento supera el límite de 4 MiB."
                            }
                            digest.update(buffer, 0, read)
                            output.write(buffer, 0, read)
                            textBytes.write(buffer, 0, read)
                        }
                        output.fd.sync()
                    }
                }

                val decoded = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(textBytes.toByteArray()))
                    .toString()
                    .removePrefix("\uFEFF")
                require('\u0000' !in decoded) {
                    "El archivo parece binario y no se puede tratar como texto."
                }

                StoredTextDocument(
                    displayName = displayName,
                    mimeType = mime,
                    sizeBytes = totalBytes,
                    sha256 = digest.digest().joinToString("") { byte -> "%02x".format(byte) },
                    privatePath = relativePath,
                    text = decoded
                )
            } catch (error: Throwable) {
                destination.delete()
                throw error
            }
        }

    override suspend fun delete(privatePath: String) = withContext(Dispatchers.IO) {
        require(privatePath.startsWith("sources/") && !privatePath.contains("..")) {
            "Solo se pueden eliminar archivos dentro del directorio de fuentes."
        }
        val root = File(appContext.filesDir, "sources").canonicalFile
        val target = File(appContext.filesDir, privatePath).canonicalFile
        require(target.path.startsWith(root.path + File.separator)) {
            "La ruta de almacenamiento no es válida."
        }
        if (target.exists() && !target.delete()) {
            throw IllegalStateException("No se pudo eliminar el archivo privado de la fuente.")
        }
        Unit
    }

    override suspend fun cleanupOrphans(referencedPaths: Set<String>): Int = withContext(Dispatchers.IO) {
        val directory = File(appContext.filesDir, "sources").canonicalFile
        if (!directory.exists()) return@withContext 0
        val rootPrefix = directory.path + File.separator
        val referenced = referencedPaths.map { path -> File(appContext.filesDir, path).canonicalFile.path }.toSet()
        val safeAgeCutoff = System.currentTimeMillis() - ORPHAN_MIN_AGE_MILLIS
        var removed = 0
        directory.listFiles()?.forEach { file ->
            val canonical = file.canonicalFile
            if (canonical.path.startsWith(rootPrefix) && canonical.isFile &&
                canonical.path !in referenced && canonical.lastModified() < safeAgeCutoff && file.delete()
            ) {
                removed++
            }
        }
        removed
    }

    private fun sanitizeDisplayName(value: String?): String =
        value?.substringAfterLast('/')?.filterNot { it.isISOControl() }?.trim()?.take(180)
            ?.takeIf { it.isNotBlank() } ?: "Documento de texto"

    private fun extensionOf(name: String): String =
        name.substringAfterLast('.', "").lowercase(Locale.ROOT)
            .takeIf { it.matches(Regex("[a-z0-9]{1,10}")) } ?: "txt"

    private fun isSupportedText(name: String, mime: String): Boolean {
        val extensions = setOf(
            "txt", "md", "markdown", "csv", "json", "xml",
            "html", "htm", "yaml", "yml", "log", "properties"
        )
        val mimes = setOf(
            "application/json", "application/xml", "application/yaml",
            "application/x-yaml", "application/javascript"
        )
        return mime.startsWith("text/") || mime in mimes || extensionOf(name) in extensions
    }

    private companion object {
        const val MAX_DOCUMENT_BYTES = 4L * 1024L * 1024L
        const val ORPHAN_MIN_AGE_MILLIS = 60L * 60L * 1000L
    }
}
