package com.ar1325.eidos.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.Locale
import java.util.UUID

@Database(
    entities = [
        WorkspaceEntity::class,
        SourceEntity::class,
        MemoryEntity::class,
        MemoryRevisionEntity::class,
        MemoryRelationshipEntity::class,
        MemoryEvidenceEntity::class,
        AppSettingEntity::class,
        SourceChunkEntity::class,
        LearningProposalEntity::class,
        MemoryEmbeddingEntity::class,
        SourceChunkEmbeddingEntity::class
    ],
    version = 10,
    exportSchema = true
)
abstract class EidosDatabase : RoomDatabase() {
    abstract fun memoryDao(): MemoryDao
    abstract fun sourceDao(): SourceDao
    abstract fun sourceChunkDao(): SourceChunkDao
    abstract fun retrievalDao(): RetrievalDao
    abstract fun memoryRevisionDao(): MemoryRevisionDao
    abstract fun memoryRelationshipDao(): MemoryRelationshipDao
    abstract fun memoryEvidenceDao(): MemoryEvidenceDao
    abstract fun appSettingDao(): AppSettingDao
    abstract fun learningProposalDao(): LearningProposalDao
    abstract fun memoryEmbeddingDao(): MemoryEmbeddingDao
    abstract fun sourceChunkEmbeddingDao(): SourceChunkEmbeddingDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                val now = System.currentTimeMillis()
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS workspaces (" +
                        "id TEXT NOT NULL, name TEXT NOT NULL, " +
                        "createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, PRIMARY KEY(id))"
                )
                database.execSQL(
                    "INSERT OR IGNORE INTO workspaces (id, name, createdAt, updatedAt) " +
                        "VALUES ('default', 'Personal', ?, ?)",
                    arrayOf(now, now)
                )
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS sources (" +
                        "id TEXT NOT NULL, sourceType TEXT NOT NULL, displayName TEXT NOT NULL, " +
                        "originalUri TEXT, mimeType TEXT, sizeBytes INTEGER, sha256 TEXT, " +
                        "capturedAt INTEGER, createdAt INTEGER NOT NULL, PRIMARY KEY(id))"
                )
                database.execSQL("CREATE INDEX IF NOT EXISTS index_sources_createdAt ON sources(createdAt)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_sources_sha256 ON sources(sha256)")

                database.execSQL("DROP INDEX IF EXISTS index_memories_updatedAt")
                database.execSQL("ALTER TABLE memories RENAME TO memories_legacy")
                database.execSQL(
                    "CREATE TABLE memories (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, uuid TEXT NOT NULL, " +
                        "workspaceId TEXT NOT NULL, memoryType TEXT NOT NULL, title TEXT NOT NULL, " +
                        "content TEXT NOT NULL, normalizedContent TEXT NOT NULL, sourceId TEXT, " +
                        "epistemicStatus TEXT NOT NULL, interpretationConfidence REAL, " +
                        "createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, recordedAt INTEGER NOT NULL, " +
                        "validFrom INTEGER NOT NULL, validTo INTEGER, currentRevisionId TEXT, " +
                        "deletedAt INTEGER, sensitive INTEGER NOT NULL, " +
                        "FOREIGN KEY(workspaceId) REFERENCES workspaces(id) " +
                        "ON UPDATE NO ACTION ON DELETE RESTRICT, " +
                        "FOREIGN KEY(sourceId) REFERENCES sources(id) " +
                        "ON UPDATE NO ACTION ON DELETE SET NULL)"
                )
                database.execSQL(
                    "CREATE TABLE memory_revisions (" +
                        "revisionId TEXT NOT NULL, memoryId INTEGER NOT NULL, revisionNumber INTEGER NOT NULL, " +
                        "title TEXT NOT NULL, content TEXT NOT NULL, author TEXT NOT NULL, reason TEXT, " +
                        "recordedAt INTEGER NOT NULL, validFrom INTEGER NOT NULL, validTo INTEGER, " +
                        "epistemicStatus TEXT NOT NULL, interpretationConfidence REAL, PRIMARY KEY(revisionId), " +
                        "FOREIGN KEY(memoryId) REFERENCES memories(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                database.execSQL(
                    "CREATE UNIQUE INDEX index_memory_revisions_memoryId_revisionNumber " +
                        "ON memory_revisions(memoryId, revisionNumber)"
                )
                database.execSQL(
                    "CREATE INDEX index_memory_revisions_recordedAt ON memory_revisions(recordedAt)"
                )

                database.execSQL("CREATE INDEX index_memories_updatedAt ON memories(updatedAt)")
                database.execSQL("CREATE UNIQUE INDEX index_memories_uuid ON memories(uuid)")
                database.execSQL("CREATE INDEX index_memories_workspaceId ON memories(workspaceId)")
                database.execSQL("CREATE INDEX index_memories_sourceId ON memories(sourceId)")
                database.execSQL("CREATE INDEX index_memories_currentRevisionId ON memories(currentRevisionId)")
                database.execSQL("CREATE INDEX index_memories_deletedAt ON memories(deletedAt)")

                database.query(
                    "SELECT id, title, content, createdAt, updatedAt FROM memories_legacy"
                ).use { cursor ->
                    val idColumn = cursor.getColumnIndexOrThrow("id")
                    val titleColumn = cursor.getColumnIndexOrThrow("title")
                    val contentColumn = cursor.getColumnIndexOrThrow("content")
                    val createdColumn = cursor.getColumnIndexOrThrow("createdAt")
                    val updatedColumn = cursor.getColumnIndexOrThrow("updatedAt")

                    while (cursor.moveToNext()) {
                        val memoryId = cursor.getLong(idColumn)
                        val title = cursor.getString(titleColumn) ?: "Sin título"
                        val content = cursor.getString(contentColumn) ?: ""
                        val createdAt = cursor.getLong(createdColumn)
                        val updatedAt = cursor.getLong(updatedColumn)
                        val uuid = UUID.randomUUID().toString()
                        val revisionId = UUID.randomUUID().toString()
                        val normalized = (title + "\n" + content).trim().lowercase(Locale.ROOT)

                        database.execSQL(
                            "INSERT INTO memories (" +
                                "id, uuid, workspaceId, memoryType, title, content, normalizedContent, " +
                                "sourceId, epistemicStatus, interpretationConfidence, createdAt, updatedAt, " +
                                "recordedAt, validFrom, validTo, currentRevisionId, deletedAt, sensitive" +
                                ") VALUES (?, ?, 'default', 'note', ?, ?, ?, NULL, 'asserted', NULL, ?, ?, ?, ?, NULL, ?, NULL, 0)",
                            arrayOf<Any?>(
                                memoryId, uuid, title, content, normalized,
                                createdAt, updatedAt, updatedAt, createdAt, revisionId
                            )
                        )
                        database.execSQL(
                            "INSERT INTO memory_revisions (" +
                                "revisionId, memoryId, revisionNumber, title, content, author, reason, " +
                                "recordedAt, validFrom, validTo, epistemicStatus, interpretationConfidence" +
                                ") VALUES (?, ?, 1, ?, ?, 'user', 'Migración inicial', ?, ?, NULL, 'asserted', NULL)",
                            arrayOf<Any?>(revisionId, memoryId, title, content, updatedAt, createdAt)
                        )
                    }
                }
                database.execSQL("DROP TABLE memories_legacy")

                database.execSQL(
                    "CREATE TABLE memory_relationships (" +
                        "id TEXT NOT NULL, fromMemoryId INTEGER NOT NULL, toMemoryId INTEGER NOT NULL, " +
                        "relationshipType TEXT NOT NULL, status TEXT NOT NULL, createdBy TEXT NOT NULL, " +
                        "createdAt INTEGER NOT NULL, note TEXT, PRIMARY KEY(id), " +
                        "FOREIGN KEY(fromMemoryId) REFERENCES memories(id) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                        "FOREIGN KEY(toMemoryId) REFERENCES memories(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                database.execSQL(
                    "CREATE UNIQUE INDEX index_memory_relationships_fromMemoryId_toMemoryId_relationshipType " +
                        "ON memory_relationships(fromMemoryId, toMemoryId, relationshipType)"
                )
                database.execSQL(
                    "CREATE INDEX index_memory_relationships_toMemoryId ON memory_relationships(toMemoryId)"
                )
                database.execSQL(
                    "CREATE INDEX index_memory_relationships_status ON memory_relationships(status)"
                )

                database.execSQL(
                    "CREATE TABLE memory_evidence (" +
                        "id TEXT NOT NULL, memoryId INTEGER NOT NULL, sourceId TEXT, evidenceType TEXT NOT NULL, " +
                        "locator TEXT, excerpt TEXT, note TEXT, epistemicStatus TEXT NOT NULL, " +
                        "createdAt INTEGER NOT NULL, PRIMARY KEY(id), " +
                        "FOREIGN KEY(memoryId) REFERENCES memories(id) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                        "FOREIGN KEY(sourceId) REFERENCES sources(id) ON UPDATE NO ACTION ON DELETE SET NULL)"
                )
                database.execSQL("CREATE INDEX index_memory_evidence_memoryId ON memory_evidence(memoryId)")
                database.execSQL("CREATE INDEX index_memory_evidence_sourceId ON memory_evidence(sourceId)")
                database.execSQL(
                    "CREATE TABLE app_settings (" +
                        "key TEXT NOT NULL, value TEXT NOT NULL, updatedAt INTEGER NOT NULL, PRIMARY KEY(key))"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE sources ADD COLUMN privatePath TEXT")
                database.execSQL(
                    "ALTER TABLE sources ADD COLUMN ingestionStatus TEXT NOT NULL DEFAULT 'pending'"
                )
                database.execSQL(
                    "CREATE TABLE source_chunks (" +
                        "id TEXT NOT NULL, sourceId TEXT NOT NULL, chunkIndex INTEGER NOT NULL, " +
                        "content TEXT NOT NULL, charStart INTEGER NOT NULL, charEnd INTEGER NOT NULL, " +
                        "createdAt INTEGER NOT NULL, PRIMARY KEY(id), " +
                        "FOREIGN KEY(sourceId) REFERENCES sources(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                database.execSQL(
                    "CREATE UNIQUE INDEX index_source_chunks_sourceId_chunkIndex " +
                        "ON source_chunks(sourceId, chunkIndex)"
                )
            }
        }
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE learning_proposals (" +
                        "id TEXT NOT NULL, proposalType TEXT NOT NULL, targetMemoryId INTEGER, " +
                        "proposedValue TEXT NOT NULL, rationale TEXT NOT NULL, evidenceSummary TEXT NOT NULL, " +
                        "confidence REAL, status TEXT NOT NULL, createdAt INTEGER NOT NULL, " +
                        "reviewedAt INTEGER, reviewNote TEXT, PRIMARY KEY(id), " +
                        "FOREIGN KEY(targetMemoryId) REFERENCES memories(id) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                database.execSQL(
                    "CREATE INDEX index_learning_proposals_status_createdAt " +
                        "ON learning_proposals(status, createdAt)"
                )
                database.execSQL(
                    "CREATE INDEX index_learning_proposals_targetMemoryId " +
                        "ON learning_proposals(targetMemoryId)"
                )
            }
        }


        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                createLegacyMemorySearchIndexV5(database)
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(database: SupportSQLiteDatabase) {
                rebuildMemorySearchIndex(database)
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(database: SupportSQLiteDatabase) {
                createLegacySourceChunkSearchIndex(database)
            }
        }
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS memory_embeddings (" +
                        "memoryId INTEGER NOT NULL, modelId TEXT NOT NULL, modelRevision TEXT NOT NULL, " +
                        "dimension INTEGER NOT NULL, vectorData BLOB NOT NULL, contentHash TEXT NOT NULL, " +
                        "embeddedAt INTEGER NOT NULL, PRIMARY KEY(memoryId, modelId, modelRevision), " +
                        "FOREIGN KEY(memoryId) REFERENCES memories(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                database.execSQL(
                    "CREATE INDEX index_memory_embeddings_modelId_modelRevision " +
                        "ON memory_embeddings(modelId, modelRevision)"
                )
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS source_chunk_embeddings (" +
                        "chunkId TEXT NOT NULL, modelId TEXT NOT NULL, modelRevision TEXT NOT NULL, " +
                        "dimension INTEGER NOT NULL, vectorData BLOB NOT NULL, contentHash TEXT NOT NULL, " +
                        "embeddedAt INTEGER NOT NULL, PRIMARY KEY(chunkId, modelId, modelRevision), " +
                        "FOREIGN KEY(chunkId) REFERENCES source_chunks(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                database.execSQL(
                    "CREATE INDEX index_source_chunk_embeddings_modelId_modelRevision " +
                        "ON source_chunk_embeddings(modelId, modelRevision)"
                )
                createEmbeddingInvalidationTriggers(database)
            }
        }


        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("DROP INDEX IF EXISTS index_memory_embeddings_modelId_modelRevision")
                database.execSQL(
                    "CREATE INDEX index_memory_embeddings_modelId_modelRevision_memoryId " +
                        "ON memory_embeddings(modelId, modelRevision, memoryId)"
                )
                database.execSQL("DROP INDEX IF EXISTS index_source_chunk_embeddings_modelId_modelRevision")
                database.execSQL(
                    "CREATE INDEX index_source_chunk_embeddings_modelId_modelRevision_chunkId " +
                        "ON source_chunk_embeddings(modelId, modelRevision, chunkId)"
                )
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE sources ADD COLUMN sensitive INTEGER NOT NULL DEFAULT 0")
                rebuildMemorySearchIndex(database)
                rebuildSourceChunkSearchIndex(database)
                createEmbeddingInvalidationTriggers(database)
                createSourceSensitiveInvalidationTrigger(database)
            }
        }

        /** Derived vectors are invalidated at the database boundary whenever their source changes. */
        fun createEmbeddingInvalidationTriggers(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TRIGGER IF NOT EXISTS memory_embeddings_invalidate_update " +
                    "AFTER UPDATE OF title, content, sensitive ON memories " +
                    "WHEN old.title != new.title OR old.content != new.content OR new.sensitive = 1 " +
                    "BEGIN DELETE FROM memory_embeddings WHERE memoryId = new.id; END"
            )
            database.execSQL(
                "CREATE TRIGGER IF NOT EXISTS source_chunk_embeddings_invalidate_update " +
                    "AFTER UPDATE OF content ON source_chunks " +
                    "WHEN old.content != new.content " +
                    "BEGIN DELETE FROM source_chunk_embeddings WHERE chunkId = new.id; END"
            )
        }

        fun createSourceSensitiveInvalidationTrigger(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TRIGGER IF NOT EXISTS source_sensitive_embeddings_invalidate " +
                    "AFTER UPDATE OF sensitive ON sources " +
                    "WHEN old.sensitive = 0 AND new.sensitive = 1 " +
                    "BEGIN DELETE FROM source_chunk_embeddings WHERE chunkId IN " +
                    "(SELECT id FROM source_chunks WHERE sourceId = new.id); " +
                    "UPDATE memory_evidence SET excerpt = NULL, note = NULL WHERE sourceId = new.id; END"
            )
        }

        private fun createLegacyMemorySearchIndexV5(database: SupportSQLiteDatabase) {
            val usesFts5 = runCatching {
                database.execSQL(
                    "CREATE VIRTUAL TABLE memories_fts USING fts5(" +
                        "title, content, content='memories', content_rowid='id', " +
                        "tokenize='unicode61 remove_diacritics 2')"
                )
            }.isSuccess

            if (!usesFts5) {
                database.execSQL(
                    "CREATE VIRTUAL TABLE memories_fts USING fts4(" +
                        "title, content, content='memories', tokenize=unicode61)"
                )
            }

            database.execSQL(
                "CREATE TRIGGER memories_fts_insert AFTER INSERT ON memories BEGIN " +
                    "INSERT INTO memories_fts(rowid, title, content) VALUES (new.id, new.title, new.content); END"
            )
            database.execSQL(
                "CREATE TRIGGER memories_fts_delete AFTER DELETE ON memories BEGIN " +
                    "INSERT INTO memories_fts(memories_fts, rowid, title, content) " +
                    "VALUES ('delete', old.id, old.title, old.content); END"
            )
            database.execSQL(
                "CREATE TRIGGER memories_fts_update AFTER UPDATE OF title, content ON memories BEGIN " +
                    "INSERT INTO memories_fts(memories_fts, rowid, title, content) " +
                    "VALUES ('delete', old.id, old.title, old.content); " +
                    "INSERT INTO memories_fts(rowid, title, content) VALUES (new.id, new.title, new.content); END"
            )
            database.execSQL("INSERT INTO memories_fts(memories_fts) VALUES ('rebuild')")
        }

        private fun createLegacySourceChunkSearchIndex(database: SupportSQLiteDatabase) {
            val usesFts5 = runCatching {
                database.execSQL(
                    "CREATE VIRTUAL TABLE source_chunks_fts USING fts5(" +
                        "content, content='source_chunks', content_rowid='rowid', " +
                        "tokenize='unicode61 remove_diacritics 2')"
                )
            }.isSuccess
            if (usesFts5) {
                database.execSQL(
                    "CREATE TRIGGER source_chunks_fts_insert AFTER INSERT ON source_chunks BEGIN " +
                        "INSERT INTO source_chunks_fts(rowid, content) VALUES (new.rowid, new.content); END"
                )
                database.execSQL(
                    "CREATE TRIGGER source_chunks_fts_delete AFTER DELETE ON source_chunks BEGIN " +
                        "INSERT INTO source_chunks_fts(source_chunks_fts, rowid, content) " +
                        "VALUES ('delete', old.rowid, old.content); END"
                )
                database.execSQL(
                    "CREATE TRIGGER source_chunks_fts_update AFTER UPDATE OF content ON source_chunks BEGIN " +
                        "INSERT INTO source_chunks_fts(source_chunks_fts, rowid, content) " +
                        "VALUES ('delete', old.rowid, old.content); " +
                        "INSERT INTO source_chunks_fts(rowid, content) VALUES (new.rowid, new.content); END"
                )
                database.execSQL("INSERT INTO source_chunks_fts(source_chunks_fts) VALUES ('rebuild')")
            } else {
                database.execSQL("CREATE VIRTUAL TABLE source_chunks_fts USING fts4(content, tokenize=unicode61)")
                database.execSQL(
                    "CREATE TRIGGER source_chunks_fts_insert AFTER INSERT ON source_chunks BEGIN " +
                        "INSERT INTO source_chunks_fts(rowid, content) VALUES (new.rowid, new.content); END"
                )
                database.execSQL(
                    "CREATE TRIGGER source_chunks_fts_delete AFTER DELETE ON source_chunks BEGIN " +
                        "DELETE FROM source_chunks_fts WHERE docid = old.rowid; END"
                )
                database.execSQL(
                    "CREATE TRIGGER source_chunks_fts_update AFTER UPDATE OF content ON source_chunks BEGIN " +
                        "DELETE FROM source_chunks_fts WHERE docid = old.rowid; " +
                        "INSERT INTO source_chunks_fts(rowid, content) VALUES (new.rowid, new.content); END"
                )
                database.execSQL(
                    "INSERT INTO source_chunks_fts(rowid, content) SELECT rowid, content FROM source_chunks"
                )
            }
        }

        fun rebuildSourceChunkSearchIndex(database: SupportSQLiteDatabase) {
            database.execSQL("DROP TRIGGER IF EXISTS source_chunks_fts_insert")
            database.execSQL("DROP TRIGGER IF EXISTS source_chunks_fts_update")
            database.execSQL("DROP TRIGGER IF EXISTS source_chunks_fts_delete")
            database.execSQL("DROP TRIGGER IF EXISTS source_chunks_fts_sensitive_on")
            database.execSQL("DROP TRIGGER IF EXISTS source_chunks_fts_sensitive_off")
            database.execSQL("DROP TABLE IF EXISTS source_chunks_fts")
            createSourceChunkSearchIndex(database)
        }

        fun createSourceChunkSearchIndex(database: SupportSQLiteDatabase) {
            val usesFts5 = runCatching {
                database.execSQL(
                    "CREATE VIRTUAL TABLE source_chunks_fts USING fts5(" +
                        "content, content='source_chunks', content_rowid='rowid', " +
                        "tokenize='unicode61 remove_diacritics 2')"
                )
            }.isSuccess

            if (usesFts5) {
                database.execSQL(
                    "CREATE TRIGGER source_chunks_fts_insert AFTER INSERT ON source_chunks " +
                        "WHEN EXISTS(SELECT 1 FROM sources WHERE id = new.sourceId AND sensitive = 0) BEGIN " +
                        "INSERT INTO source_chunks_fts(rowid, content) VALUES (new.rowid, new.content); END"
                )
                database.execSQL(
                    "CREATE TRIGGER source_chunks_fts_delete AFTER DELETE ON source_chunks " +
                        "WHEN EXISTS(SELECT 1 FROM sources WHERE id = old.sourceId AND sensitive = 0) BEGIN " +
                        "INSERT INTO source_chunks_fts(source_chunks_fts, rowid, content) " +
                        "VALUES ('delete', old.rowid, old.content); END"
                )
                database.execSQL(
                    "CREATE TRIGGER source_chunks_fts_update AFTER UPDATE OF content ON source_chunks " +
                        "WHEN EXISTS(SELECT 1 FROM sources WHERE id = old.sourceId AND sensitive = 0) BEGIN " +
                        "INSERT INTO source_chunks_fts(source_chunks_fts, rowid, content) " +
                        "VALUES ('delete', old.rowid, old.content); " +
                        "INSERT INTO source_chunks_fts(rowid, content) VALUES (new.rowid, new.content); END"
                )
                database.execSQL(
                    "CREATE TRIGGER source_chunks_fts_sensitive_on AFTER UPDATE OF sensitive ON sources " +
                        "WHEN old.sensitive = 0 AND new.sensitive = 1 BEGIN " +
                        "INSERT INTO source_chunks_fts(source_chunks_fts, rowid, content) " +
                        "SELECT 'delete', source_chunks.rowid, source_chunks.content " +
                        "FROM source_chunks WHERE source_chunks.sourceId = new.id; END"
                )
                database.execSQL(
                    "CREATE TRIGGER source_chunks_fts_sensitive_off AFTER UPDATE OF sensitive ON sources " +
                        "WHEN old.sensitive = 1 AND new.sensitive = 0 BEGIN " +
                        "INSERT INTO source_chunks_fts(rowid, content) " +
                        "SELECT rowid, content FROM source_chunks WHERE sourceId = new.id; END"
                )
                database.execSQL(
                    "INSERT INTO source_chunks_fts(rowid, content) " +
                        "SELECT source_chunks.rowid, source_chunks.content FROM source_chunks " +
                        "INNER JOIN sources ON sources.id = source_chunks.sourceId WHERE sources.sensitive = 0"
                )
            } else {
                database.execSQL(
                    "CREATE VIRTUAL TABLE source_chunks_fts USING fts4(content, tokenize=unicode61)"
                )
                database.execSQL(
                    "CREATE TRIGGER source_chunks_fts_insert AFTER INSERT ON source_chunks " +
                        "WHEN EXISTS(SELECT 1 FROM sources WHERE id = new.sourceId AND sensitive = 0) BEGIN " +
                        "INSERT INTO source_chunks_fts(rowid, content) VALUES (new.rowid, new.content); END"
                )
                database.execSQL(
                    "CREATE TRIGGER source_chunks_fts_delete AFTER DELETE ON source_chunks " +
                        "WHEN EXISTS(SELECT 1 FROM sources WHERE id = old.sourceId AND sensitive = 0) BEGIN " +
                        "DELETE FROM source_chunks_fts WHERE docid = old.rowid; END"
                )
                database.execSQL(
                    "CREATE TRIGGER source_chunks_fts_update AFTER UPDATE OF content ON source_chunks " +
                        "WHEN EXISTS(SELECT 1 FROM sources WHERE id = old.sourceId AND sensitive = 0) BEGIN " +
                        "DELETE FROM source_chunks_fts WHERE docid = old.rowid; " +
                        "INSERT INTO source_chunks_fts(rowid, content) VALUES (new.rowid, new.content); END"
                )
                database.execSQL(
                    "CREATE TRIGGER source_chunks_fts_sensitive_on AFTER UPDATE OF sensitive ON sources " +
                        "WHEN old.sensitive = 0 AND new.sensitive = 1 BEGIN " +
                        "DELETE FROM source_chunks_fts WHERE docid IN " +
                        "(SELECT rowid FROM source_chunks WHERE sourceId = new.id); END"
                )
                database.execSQL(
                    "CREATE TRIGGER source_chunks_fts_sensitive_off AFTER UPDATE OF sensitive ON sources " +
                        "WHEN old.sensitive = 1 AND new.sensitive = 0 BEGIN " +
                        "INSERT INTO source_chunks_fts(rowid, content) " +
                        "SELECT rowid, content FROM source_chunks WHERE sourceId = new.id; END"
                )
                database.execSQL(
                    "INSERT INTO source_chunks_fts(rowid, content) " +
                        "SELECT source_chunks.rowid, source_chunks.content FROM source_chunks " +
                        "INNER JOIN sources ON sources.id = source_chunks.sourceId WHERE sources.sensitive = 0"
                )
            }
        }

        fun rebuildMemorySearchIndex(database: SupportSQLiteDatabase) {
            database.execSQL("DROP TRIGGER IF EXISTS memories_fts_insert")
            database.execSQL("DROP TRIGGER IF EXISTS memories_fts_update")
            database.execSQL("DROP TRIGGER IF EXISTS memories_fts_delete")
            database.execSQL("DROP TRIGGER IF EXISTS memories_fts_sensitive_on")
            database.execSQL("DROP TRIGGER IF EXISTS memories_fts_sensitive_off")
            database.execSQL("DROP TABLE IF EXISTS memories_fts")
            createMemorySearchIndex(database)
        }

        fun createMemorySearchIndex(database: SupportSQLiteDatabase) {
            val usesFts5 = runCatching {
                database.execSQL(
                    "CREATE VIRTUAL TABLE memories_fts USING fts5(" +
                        "title, content, content='memories', content_rowid='id', " +
                        "tokenize='unicode61 remove_diacritics 2')"
                )
            }.isSuccess

            if (usesFts5) {
                database.execSQL(
                    "CREATE TRIGGER memories_fts_insert AFTER INSERT ON memories " +
                        "WHEN new.sensitive = 0 BEGIN " +
                        "INSERT INTO memories_fts(rowid, title, content) VALUES (new.id, new.title, new.content); END"
                )
                database.execSQL(
                    "CREATE TRIGGER memories_fts_delete AFTER DELETE ON memories " +
                        "WHEN old.sensitive = 0 BEGIN " +
                        "INSERT INTO memories_fts(memories_fts, rowid, title, content) " +
                        "VALUES ('delete', old.id, old.title, old.content); END"
                )
                database.execSQL(
                    "CREATE TRIGGER memories_fts_update AFTER UPDATE OF title, content ON memories " +
                        "WHEN old.sensitive = 0 AND new.sensitive = 0 BEGIN " +
                        "INSERT INTO memories_fts(memories_fts, rowid, title, content) " +
                        "VALUES ('delete', old.id, old.title, old.content); " +
                        "INSERT INTO memories_fts(rowid, title, content) VALUES (new.id, new.title, new.content); END"
                )
                database.execSQL(
                    "CREATE TRIGGER memories_fts_sensitive_on AFTER UPDATE OF sensitive ON memories " +
                        "WHEN old.sensitive = 0 AND new.sensitive = 1 BEGIN " +
                        "INSERT INTO memories_fts(memories_fts, rowid, title, content) " +
                        "VALUES ('delete', old.id, old.title, old.content); END"
                )
                database.execSQL(
                    "CREATE TRIGGER memories_fts_sensitive_off AFTER UPDATE OF sensitive ON memories " +
                        "WHEN old.sensitive = 1 AND new.sensitive = 0 BEGIN " +
                        "INSERT INTO memories_fts(rowid, title, content) VALUES (new.id, new.title, new.content); END"
                )
                database.execSQL(
                    "INSERT INTO memories_fts(rowid, title, content) " +
                        "SELECT id, title, content FROM memories WHERE sensitive = 0"
                )
            } else {
                database.execSQL(
                    "CREATE VIRTUAL TABLE memories_fts USING fts4(title, content, tokenize=unicode61)"
                )
                database.execSQL(
                    "CREATE TRIGGER memories_fts_insert AFTER INSERT ON memories " +
                        "WHEN new.sensitive = 0 BEGIN " +
                        "INSERT INTO memories_fts(rowid, title, content) VALUES (new.id, new.title, new.content); END"
                )
                database.execSQL(
                    "CREATE TRIGGER memories_fts_delete AFTER DELETE ON memories " +
                        "WHEN old.sensitive = 0 BEGIN DELETE FROM memories_fts WHERE docid = old.id; END"
                )
                database.execSQL(
                    "CREATE TRIGGER memories_fts_update AFTER UPDATE OF title, content ON memories " +
                        "WHEN old.sensitive = 0 AND new.sensitive = 0 BEGIN " +
                        "DELETE FROM memories_fts WHERE docid = old.id; " +
                        "INSERT INTO memories_fts(rowid, title, content) VALUES (new.id, new.title, new.content); END"
                )
                database.execSQL(
                    "CREATE TRIGGER memories_fts_sensitive_on AFTER UPDATE OF sensitive ON memories " +
                        "WHEN old.sensitive = 0 AND new.sensitive = 1 BEGIN " +
                        "DELETE FROM memories_fts WHERE docid = old.id; END"
                )
                database.execSQL(
                    "CREATE TRIGGER memories_fts_sensitive_off AFTER UPDATE OF sensitive ON memories " +
                        "WHEN old.sensitive = 1 AND new.sensitive = 0 BEGIN " +
                        "INSERT INTO memories_fts(rowid, title, content) VALUES (new.id, new.title, new.content); END"
                )
                database.execSQL(
                    "INSERT INTO memories_fts(rowid, title, content) " +
                        "SELECT id, title, content FROM memories WHERE sensitive = 0"
                )
            }
        }

    }
}
