package com.ar1325.eidos.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.UUID

/**
 * Installs user-selected model assets into app-private storage.
 * It never opens a network connection, and never replaces a verified asset until the
 * incoming file has passed its expected SHA-256 check.
 */
class AndroidLocalEmbeddingModelInstaller(context: Context) {
    private val appContext = context.applicationContext
    val modelDirectory: File
        get() = File(appContext.filesDir, "models/multilingual-e5-small")

    suspend fun verify(): LocalModelAssetVerification = withContext(Dispatchers.IO) {
        LocalModelAssetVerifier.verify(modelDirectory, EmbeddingModelCatalog.multilingualE5Small)
    }

    suspend fun installModel(uri: String): LocalModelAssetVerification = withContext(Dispatchers.IO) {
        val spec = EmbeddingModelCatalog.multilingualE5Small.model
        installAsset(uri, spec, MAX_MODEL_BYTES)
        LocalModelAssetVerifier.verify(modelDirectory, EmbeddingModelCatalog.multilingualE5Small)
    }

    suspend fun installTokenizer(uri: String): LocalModelAssetVerification = withContext(Dispatchers.IO) {
        val spec = EmbeddingModelCatalog.multilingualE5Small.tokenizer
        installAsset(uri, spec, MAX_TOKENIZER_BYTES)
        LocalModelAssetVerifier.verify(modelDirectory, EmbeddingModelCatalog.multilingualE5Small)
    }

    private fun installAsset(uri: String, spec: LocalModelAssetSpec, maxBytes: Long) {
        require(uri.isNotBlank()) { "La ubicación del archivo está vacía." }
        val parsed = Uri.parse(uri)
        require(parsed.scheme == "content") { "Selecciona el archivo desde el selector de Android." }

        val root = modelDirectory.canonicalFile
        val destination = File(root, spec.relativePath).canonicalFile
        require(destination.toPath().startsWith(root.toPath())) {
            "La ruta del recurso sale del directorio privado del modelo."
        }
        val parent = destination.parentFile
            ?: throw IllegalStateException("La ruta del archivo no tiene directorio padre.")
        if (!parent.exists() && !parent.mkdirs()) {
            throw IllegalStateException("No se pudo crear el directorio privado del modelo.")
        }

        val temporary = File(parent, destination.name + ".partial-" + UUID.randomUUID())
        try {
            val input = appContext.contentResolver.openInputStream(parsed)
                ?: throw IllegalArgumentException("Android no pudo abrir el archivo seleccionado.")
            val actualHash = copyAndHash(input, temporary, maxBytes)
            require(actualHash == spec.sha256) {
                "El SHA-256 del archivo no coincide. Esperado: ${spec.sha256}; recibido: $actualHash"
            }
            moveIntoPlace(temporary, destination)
        } catch (error: Throwable) {
            temporary.delete()
            throw error
        }
    }

    private fun copyAndHash(input: InputStream, destination: File, maxBytes: Long): String {
        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        input.use { stream ->
            FileOutputStream(destination).use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = stream.read(buffer)
                    if (read < 0) break
                    total += read
                    require(total <= maxBytes) { "El archivo supera el tamaño permitido para este recurso." }
                    digest.update(buffer, 0, read)
                    output.write(buffer, 0, read)
                }
                output.fd.sync()
            }
        }
        require(total > 0L) { "El archivo seleccionado está vacío." }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
    }

    private fun moveIntoPlace(source: File, destination: File) {
        try {
            Files.move(
                source.toPath(),
                destination.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(source.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private companion object {
        const val MAX_MODEL_BYTES = 160L * 1024L * 1024L
        const val MAX_TOKENIZER_BYTES = 32L * 1024L * 1024L
    }
}
