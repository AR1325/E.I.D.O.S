package com.ar1325.eidos.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.paging.PagingSource
import androidx.room.Room
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ar1325.eidos.data.LearningProposalRepository
import com.ar1325.eidos.data.RetrievalRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MemoryMigrationTest {
    @Test
    fun migrationPreservesLegacyMemoriesAndCreatesInitialRevisions() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val databaseName = "eidos-migration-test.db"
        context.deleteDatabase(databaseName)

        LegacyV1Database(context, databaseName).writableDatabase.close()

        val database = Room.databaseBuilder(
            context,
            EidosDatabase::class.java,
            databaseName
        )
            .addMigrations(
                EidosDatabase.MIGRATION_1_2,
                EidosDatabase.MIGRATION_2_3,
                EidosDatabase.MIGRATION_3_4,
                EidosDatabase.MIGRATION_4_5,
                EidosDatabase.MIGRATION_5_6,
                EidosDatabase.MIGRATION_6_7,
                EidosDatabase.MIGRATION_7_8,
                EidosDatabase.MIGRATION_8_9,
                EidosDatabase.MIGRATION_9_10
            )
            .allowMainThreadQueries()
            .build()

        try {
            database.query(
                "SELECT name FROM sqlite_master WHERE type = 'index' AND name IN (?, ?)",
                arrayOf(
                    "index_memory_embeddings_modelId_modelRevision_memoryId",
                    "index_source_chunk_embeddings_modelId_modelRevision_chunkId"
                )
            ).use { cursor ->
                assertEquals("Las consultas paginadas deben tener índices compuestos", 2, cursor.count)
            }

            val initialMemoryCount = database.memoryDao().observeMemoryCount(
                SimpleSQLiteQuery(
                    "SELECT COUNT(*) FROM memories WHERE deletedAt IS NULL",
                    emptyArray()
                )
            ).first()
            assertEquals("El conteo Room incluye todos los recuerdos activos", 2, initialMemoryCount)
            val matchingMemoryCount = database.memoryDao().observeMemoryCount(
                SimpleSQLiteQuery(
                    "SELECT COUNT(*) FROM memories WHERE deletedAt IS NULL AND sensitive = 0 " +
                        "AND id IN (SELECT rowid FROM memories_fts WHERE memories_fts MATCH ?)",
                    arrayOf("\"contenido\"*")
                )
            ).first()
            assertEquals("El conteo FTS debe coincidir con los resultados buscables", 1, matchingMemoryCount)
            assertEquals(0, database.sourceDao().observeSourceCount().first())

            val first = database.memoryDao().findById(7L)
            val second = database.memoryDao().findById(8L)

            assertNotNull(first)
            assertNotNull(second)

            val relationshipDao = database.memoryRelationshipDao()
            relationshipDao.insert(
                MemoryRelationshipEntity(
                    id = "relationship-forward",
                    fromMemoryId = 7L,
                    toMemoryId = 8L,
                    relationshipType = RelationshipTypes.RELATED_TO,
                    status = RelationshipStatuses.CONFIRMED,
                    createdBy = "user",
                    createdAt = 1_000L,
                    note = null
                )
            )
            relationshipDao.insert(
                MemoryRelationshipEntity(
                    id = "relationship-reverse",
                    fromMemoryId = 8L,
                    toMemoryId = 7L,
                    relationshipType = RelationshipTypes.SUPPORTS,
                    status = RelationshipStatuses.CONFIRMED,
                    createdBy = "user",
                    createdAt = 1_001L,
                    note = null
                )
            )
            assertEquals(2, relationshipDao.observeCountForMemory(7L).first())
            assertEquals(2, relationshipDao.observeCountForMemory(8L).first())
            assertTrue(
                relationshipDao.relationshipExists(7L, 8L, RelationshipTypes.RELATED_TO)
            )
            assertFalse(
                relationshipDao.relationshipExists(8L, 7L, RelationshipTypes.RELATED_TO)
            )
            assertFalse(
                relationshipDao.relationshipExists(7L, 8L, RelationshipTypes.SUPPORTS)
            )
            val relationshipPage = relationshipDao.pagingForMemory(7L).load(
                PagingSource.LoadParams.Refresh(
                    key = null,
                    loadSize = 1,
                    placeholdersEnabled = false
                )
            )
            assertTrue(relationshipPage is PagingSource.LoadResult.Page<*, *>)
            if (relationshipPage is PagingSource.LoadResult.Page<*, *>) {
                assertEquals(
                    listOf("relationship-reverse"),
                    relationshipPage.data.map { (it as MemoryRelationshipEntity).id }
                )
            }

            assertEquals("Migración", first?.title)
            assertEquals("Contenido que debe conservarse", first?.content)

            database.query(
                "SELECT rowid FROM memories_fts WHERE memories_fts MATCH ?",
                arrayOf("\"contenido\"*")
            ).use { cursor ->
                assertTrue("El índice de texto completo debe encontrar el recuerdo migrado", cursor.moveToFirst())
                assertEquals(7L, cursor.getLong(0))
            }

            database.memoryDao().update(
                first!!.copy(title = "Memoria revisada", content = "Texto actualizado para indexación")
            )
            database.query(
                "SELECT rowid FROM memories_fts WHERE memories_fts MATCH ?",
                arrayOf("\"contenido\"*")
            ).use { cursor ->
                assertTrue("El índice debe retirar el contenido anterior", !cursor.moveToFirst())
            }
            database.query(
                "SELECT rowid FROM memories_fts WHERE memories_fts MATCH ?",
                arrayOf("\"actualizado\"*")
            ).use { cursor ->
                assertTrue("El índice debe incluir las ediciones", cursor.moveToFirst())
                assertEquals(7L, cursor.getLong(0))
            }
            val secondToDelete = database.memoryDao().findById(8L)
            assertNotNull(secondToDelete)
            database.memoryDao().delete(secondToDelete!!)
            database.query(
                "SELECT rowid FROM memories_fts WHERE memories_fts MATCH ?",
                arrayOf("\"segundo\"*")
            ).use { cursor ->
                assertTrue("El índice debe retirar recuerdos eliminados", !cursor.moveToFirst())
            }

            assertEquals(100L, first?.createdAt)
            assertEquals(200L, first?.updatedAt)
            assertEquals(200L, first?.recordedAt)
            assertEquals("default", first?.workspaceId)
            assertTrue(first?.uuid?.isNotBlank() == true)
            assertNotNull(first?.currentRevisionId)

            val revisions = database.memoryRevisionDao()
                .observeRevisions(7L)
                .first()
            assertEquals(1, revisions.size)
            assertEquals("Migración inicial", revisions.single().reason)
            assertEquals(first?.currentRevisionId, revisions.single().revisionId)
            assertEquals(first?.title, revisions.single().title)
            assertEquals(first?.content, revisions.single().content)

            val source = SourceEntity(
                id = "migration-source",
                sourceType = "document",
                displayName = "legacy.txt",
                originalUri = null,
                mimeType = "text/plain",
                sizeBytes = 15L,
                sha256 = "migration-hash",
                capturedAt = 300L,
                createdAt = 300L,
                privatePath = "sources/migration-source.txt",
                ingestionStatus = "ready"
            )
            database.sourceDao().insert(source)
            assertEquals(1, database.sourceDao().observeSourceCount().first())
            assertEquals(
                source.privatePath,
                database.sourceDao().findBySha256("migration-hash")?.privatePath
            )

            database.sourceChunkDao().insertAll(
                listOf(
                    SourceChunkEntity(
                        id = "migration-chunk",
                        sourceId = source.id,
                        chunkIndex = 0,
                        content = "Texto de prueba",
                        charStart = 0,
                        charEnd = 15,
                        createdAt = 300L
                    )
                )
            )
            database.sourceChunkEmbeddingDao().upsert(
                SourceChunkEmbeddingEntity(
                    chunkId = "migration-chunk",
                    modelId = "intfloat/multilingual-e5-small",
                    modelRevision = "test-revision",
                    dimension = 384,
                    vectorData = ByteArray(384 * 4),
                    contentHash = "chunk-hash",
                    embeddedAt = 310L
                )
            )
            database.memoryEmbeddingDao().upsert(
                MemoryEmbeddingEntity(
                    memoryId = 7L,
                    modelId = "intfloat/multilingual-e5-small",
                    modelRevision = "test-revision",
                    dimension = 384,
                    vectorData = ByteArray(384 * 4),
                    contentHash = "memory-hash",
                    embeddedAt = 310L
                )
            )
            assertNotNull(
                database.memoryEmbeddingDao().find(
                    memoryId = 7L,
                    modelId = "intfloat/multilingual-e5-small",
                    modelRevision = "test-revision"
                )
            )
            assertNotNull(
                database.sourceChunkEmbeddingDao().find(
                    chunkId = "migration-chunk",
                    modelId = "intfloat/multilingual-e5-small",
                    modelRevision = "test-revision"
                )
            )

            val pendingSource = source.copy(
                id = "pending-source",
                displayName = "pending.txt",
                sha256 = "pending-source-hash",
                privatePath = "sources/pending-source.txt",
                ingestionStatus = "pending"
            )
            database.sourceDao().insert(pendingSource)
            assertEquals(2, database.sourceDao().observeSourceCount().first())
            database.sourceChunkDao().insertAll(
                listOf(
                    SourceChunkEntity(
                        id = "pending-chunk",
                        sourceId = pendingSource.id,
                        chunkIndex = 0,
                        content = "Fragmento todavía pendiente",
                        charStart = 0,
                        charEnd = 28,
                        createdAt = 320L
                    )
                )
            )
            database.sourceChunkEmbeddingDao().upsert(
                SourceChunkEmbeddingEntity(
                    chunkId = "pending-chunk",
                    modelId = "intfloat/multilingual-e5-small",
                    modelRevision = "test-revision",
                    dimension = 384,
                    vectorData = ByteArray(384 * 4),
                    contentHash = "pending-chunk-hash",
                    embeddedAt = 330L
                )
            )
            val readyEmbeddingPage = database.sourceChunkEmbeddingDao().findPageForModel(
                modelId = "intfloat/multilingual-e5-small",
                modelRevision = "test-revision",
                afterChunkId = "",
                limit = 10
            )
            assertEquals(
                "La recuperación semántica debe excluir fuentes que aún no están listas",
                listOf("migration-chunk"),
                readyEmbeddingPage.map { it.chunkId }
            )
            val protectedSource = source.copy(
                id = "sensitive-source",
                displayName = "private.txt",
                sha256 = "sensitive-source-hash",
                privatePath = "sources/sensitive-source.txt",
                sensitive = true
            )
            database.sourceDao().insert(protectedSource)
            assertEquals(3, database.sourceDao().observeSourceCount().first())
            database.sourceChunkDao().insertAll(
                listOf(
                    SourceChunkEntity(
                        id = "sensitive-chunk",
                        sourceId = protectedSource.id,
                        chunkIndex = 0,
                        content = "Secreto confidencial",
                        charStart = 0,
                        charEnd = 20,
                        createdAt = 340L
                    )
                )
            )
            database.sourceChunkEmbeddingDao().upsert(
                SourceChunkEmbeddingEntity(
                    chunkId = "sensitive-chunk",
                    modelId = "intfloat/multilingual-e5-small",
                    modelRevision = "sensitive-source-test",
                    dimension = 384,
                    vectorData = ByteArray(384 * 4),
                    contentHash = "sensitive-hash",
                    embeddedAt = 341L
                )
            )
            assertTrue(
                "La resolución directa de fragmentos también debe excluir fuentes sensibles",
                database.retrievalDao().findSourceChunks(listOf("sensitive-chunk")).isEmpty()
            )
            assertTrue(
                "Los vectores de fuentes sensibles no deben aparecer en páginas semánticas",
                database.sourceChunkEmbeddingDao().findPageForModel(
                    "intfloat/multilingual-e5-small", "sensitive-source-test", "", 10
                ).isEmpty()
            )
            assertTrue(
                "La consulta de indexación incremental no debe leer vectores sensibles",
                database.sourceChunkEmbeddingDao().findForChunks(
                    "intfloat/multilingual-e5-small", "sensitive-source-test", listOf("sensitive-chunk")
                ).isEmpty()
            )
            database.query(
                "SELECT rowid FROM source_chunks_fts WHERE source_chunks_fts MATCH ?",
                arrayOf("\"confidencial\"*")
            ).use { cursor ->
                assertTrue("Los fragmentos sensibles no deben incluirse en FTS", !cursor.moveToFirst())
            }
            database.sourceDao().update(protectedSource.copy(sensitive = false))
            assertEquals(
                "Una fuente no sensible vuelve a estar disponible en la resolución de fragmentos",
                listOf("sensitive-chunk"),
                database.retrievalDao().findSourceChunks(listOf("sensitive-chunk")).map { it.chunk.id }
            )
            assertEquals(
                "Una fuente no sensible y lista vuelve a estar disponible para recuperación semántica",
                listOf("sensitive-chunk"),
                database.sourceChunkEmbeddingDao().findPageForModel(
                    "intfloat/multilingual-e5-small", "sensitive-source-test", "", 10
                ).map { it.chunkId }
            )
            database.query(
                "SELECT rowid FROM source_chunks_fts WHERE source_chunks_fts MATCH ?",
                arrayOf("\"confidencial\"*")
            ).use { cursor ->
                assertTrue("Al retirar la clasificación sensible, la fuente vuelve a indexarse", cursor.moveToFirst())
            }
            database.memoryEvidenceDao().insert(
                MemoryEvidenceEntity(
                    id = "sensitive-source-evidence",
                    memoryId = 7L,
                    sourceId = protectedSource.id,
                    evidenceType = "excerpt",
                    locator = "chars:0-20",
                    excerpt = "Secreto confidencial",
                    note = null,
                    epistemicStatus = EpistemicStatuses.OBSERVED,
                    createdAt = 342L
                )
            )
            database.sourceDao().update(protectedSource.copy(sensitive = false).copy(sensitive = true))
            assertTrue(
                "La consulta masiva no debe leer BLOBs de fuentes sensibles",
                database.sourceChunkEmbeddingDao().findAllForModel(
                    "intfloat/multilingual-e5-small", "sensitive-source-test"
                ).isEmpty()
            )
            assertTrue(
                "La lectura puntual no debe devolver vectores de fuentes sensibles",
                database.sourceChunkEmbeddingDao().find(
                    "sensitive-chunk", "intfloat/multilingual-e5-small", "sensitive-source-test"
                ) == null
            )
            assertTrue(
                "Al volver a marcar la fuente como sensible, sus vectores deben desaparecer",
                database.sourceChunkEmbeddingDao().findPageForModel(
                    "intfloat/multilingual-e5-small", "sensitive-source-test", "", 10
                ).isEmpty()
            )
            database.query(
                "SELECT rowid FROM source_chunks_fts WHERE source_chunks_fts MATCH ?",
                arrayOf("\"confidencial\"*")
            ).use { cursor ->
                assertTrue("Al marcar una fuente sensible, FTS debe purgar sus términos", !cursor.moveToFirst())
            }
            assertEquals(
                null,
                database.sourceChunkEmbeddingDao().find(
                    chunkId = "sensitive-chunk",
                    modelId = "intfloat/multilingual-e5-small",
                    modelRevision = "sensitive-source-test"
                )
            )
            assertEquals(
                null,
                database.memoryEvidenceDao().observeForMemory(7L).first()
                    .first { it.id == "sensitive-source-evidence" }.excerpt
            )

            val chunks = database.sourceChunkDao().observeChunks(source.id).first()
            assertEquals(1, chunks.size)
            assertEquals("Texto de prueba", chunks.single().content)
            assertEquals(15, chunks.single().charEnd)

            database.query(
                "SELECT rowid FROM source_chunks_fts WHERE source_chunks_fts MATCH ?",
                arrayOf("\"prueba\"*")
            ).use { cursor ->
                assertTrue("El índice debe encontrar fragmentos de documentos", cursor.moveToFirst())
            }
            database.memoryEvidenceDao().insert(
                MemoryEvidenceEntity(
                    id = "retrieval-evidence",
                    memoryId = 7L,
                    sourceId = source.id,
                    evidenceType = "excerpt",
                    locator = "chars:0-15",
                    excerpt = "Texto de prueba",
                    note = null,
                    epistemicStatus = EpistemicStatuses.OBSERVED,
                    createdAt = 350L
                )
            )
            val retrieval = RetrievalRepository(database.retrievalDao()).search("prueba")
            assertEquals(1, retrieval.sourceMatches.size)
            assertEquals("legacy.txt", retrieval.sourceMatches.single().sourceName)
            assertEquals(listOf(7L), retrieval.sourceLinkedMemories.map { it.id })

            assertEquals(1, database.sourceChunkDao().deleteById("migration-chunk"))
            assertEquals(
                null,
                database.sourceChunkEmbeddingDao().find(
                    chunkId = "migration-chunk",
                    modelId = "intfloat/multilingual-e5-small",
                    modelRevision = "test-revision"
                )
            )
            database.query(
                "SELECT rowid FROM source_chunks_fts WHERE source_chunks_fts MATCH ?",
                arrayOf("\"prueba\"*")
            ).use { cursor ->
                assertTrue("El índice debe retirar fragmentos eliminados", !cursor.moveToFirst())
            }

            val retrievalAfterDelete = RetrievalRepository(database.retrievalDao()).search("prueba")
            assertTrue(retrievalAfterDelete.sourceMatches.isEmpty())
            assertTrue(retrievalAfterDelete.sourceLinkedMemories.isEmpty())

            val proposal = LearningProposalEntity(
                id = "proposal-migration",
                proposalType = "cognitive_pattern",
                targetMemoryId = 7L,
                proposedValue = "Prefiere comparar alternativas",
                rationale = "Patrón observado en varias decisiones",
                evidenceSummary = "Dos recuerdos y una fuente",
                confidence = 0.82,
                status = ProposalStatuses.PENDING,
                createdAt = 500L,
                reviewedAt = null,
                reviewNote = null
            )
            database.learningProposalDao().insert(proposal)
            assertEquals(proposal, database.learningProposalDao().findById(proposal.id))
            assertEquals(
                1,
                database.learningProposalDao().reviewPending(
                    id = proposal.id,
                    status = ProposalStatuses.ACCEPTED,
                    reviewedAt = 600L,
                    reviewNote = "Confirmado por el usuario"
                )
            )
            assertEquals(
                ProposalStatuses.ACCEPTED,
                database.learningProposalDao().findById(proposal.id)?.status
            )

            val proposalRepository = LearningProposalRepository(
                proposalDao = database.learningProposalDao(),
                memoryDao = database.memoryDao()
            )
            val repositoryProposalId = proposalRepository.propose(
                proposalType = LearningProposalTypes.COGNITIVE_PATTERN,
                proposedValue = "Prefiere validar los cambios antes de integrarlos",
                rationale = "Se repite en decisiones de desarrollo",
                evidenceSummary = "Recuerdo 7 y sus revisiones",
                targetMemoryId = 7L,
                confidence = 0.91
            )
            val pending = proposalRepository.observe(ProposalStatuses.PENDING).first()
            assertTrue(pending.any { it.id == repositoryProposalId })
            assertTrue(
                proposalRepository.review(
                    id = repositoryProposalId,
                    decision = ProposalStatuses.CORRECTED,
                    note = "El patrón solo aplica a cambios de infraestructura"
                )
            )
            assertEquals(
                ProposalStatuses.CORRECTED,
                database.learningProposalDao().findById(repositoryProposalId)?.status
            )
            assertTrue(
                !proposalRepository.review(
                    id = repositoryProposalId,
                    decision = ProposalStatuses.ACCEPTED
                )
            )
            val memoryBeforeEdit = database.memoryDao().findById(7L)!!
            database.memoryDao().update(memoryBeforeEdit.copy(content = "Cambió después del embedding"))
            assertEquals(
                null,
                database.memoryEmbeddingDao().find(
                    memoryId = 7L,
                    modelId = "intfloat/multilingual-e5-small",
                    modelRevision = "test-revision"
                )
            )
            database.sourceChunkDao().insertAll(
                listOf(
                    SourceChunkEntity(
                        id = "migration-chunk-update",
                        sourceId = source.id,
                        chunkIndex = 1,
                        content = "Fragmento original",
                        charStart = 16,
                        charEnd = 34,
                        createdAt = 360L
                    )
                )
            )
            database.sourceChunkEmbeddingDao().upsert(
                SourceChunkEmbeddingEntity(
                    chunkId = "migration-chunk-update",
                    modelId = "intfloat/multilingual-e5-small",
                    modelRevision = "test-revision",
                    dimension = 384,
                    vectorData = ByteArray(384 * 4),
                    contentHash = "fragment-hash",
                    embeddedAt = 370L
                )
            )
            database.memoryEmbeddingDao().upsert(
                MemoryEmbeddingEntity(
                    memoryId = 7L,
                    modelId = "intfloat/multilingual-e5-small",
                    modelRevision = "sensitive-trigger-test",
                    dimension = 384,
                    vectorData = ByteArray(384 * 4),
                    contentHash = "sensitive-trigger-hash",
                    embeddedAt = 375L
                )
            )
            val memoryBeforeSensitive = database.memoryDao().findById(7L)!!
            database.memoryDao().update(memoryBeforeSensitive.copy(sensitive = true))
            assertTrue(
                "Las consultas masivas no deben devolver vectores de recuerdos sensibles",
                database.memoryEmbeddingDao().findAllForModel(
                    "intfloat/multilingual-e5-small", "sensitive-trigger-test"
                ).isEmpty()
            )
            assertTrue(
                "Las lecturas paginadas no deben devolver vectores de recuerdos sensibles",
                database.memoryEmbeddingDao().findPageForModel(
                    "intfloat/multilingual-e5-small", "sensitive-trigger-test", 0L, 10
                ).isEmpty()
            )
            assertEquals(
                null,
                database.memoryEmbeddingDao().find(
                    memoryId = 7L,
                    modelId = "intfloat/multilingual-e5-small",
                    modelRevision = "sensitive-trigger-test"
                )
            )
            database.memoryDao().update(memoryBeforeSensitive.copy(sensitive = false))
            database.openHelper.writableDatabase.execSQL(
                "UPDATE source_chunks SET content = ? WHERE id = ?",
                arrayOf("Fragmento actualizado", "migration-chunk-update")
            )
            assertEquals(
                null,
                database.sourceChunkEmbeddingDao().find(
                    chunkId = "migration-chunk-update",
                    modelId = "intfloat/multilingual-e5-small",
                    modelRevision = "test-revision"
                )
            )
            database.memoryDao().delete(memoryBeforeEdit)
            assertEquals(
                null,
                database.memoryEmbeddingDao().find(
                    memoryId = 7L,
                    modelId = "intfloat/multilingual-e5-small",
                    modelRevision = "test-revision"
                )
            )
        } finally {
            database.close()
            context.deleteDatabase(databaseName)
        }
    }

    private class LegacyV1Database(
        context: Context,
        name: String
    ) : SQLiteOpenHelper(context, name, null, 1) {
        override fun onCreate(database: SQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE memories (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "title TEXT NOT NULL, content TEXT NOT NULL, " +
                    "createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)"
            )
            database.execSQL(
                "CREATE INDEX index_memories_updatedAt ON memories(updatedAt)"
            )
            database.execSQL(
                "INSERT INTO memories (id, title, content, createdAt, updatedAt) " +
                    "VALUES (7, 'Migración', 'Contenido que debe conservarse', 100, 200)"
            )
            database.execSQL(
                "INSERT INTO memories (id, title, content, createdAt, updatedAt) " +
                    "VALUES (8, 'Segundo', 'Otro registro', 300, 400)"
            )
        }

        override fun onUpgrade(database: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }
}
