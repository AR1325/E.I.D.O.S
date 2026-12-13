package com.ar1325.eidos

import android.app.Application
import java.io.File
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ar1325.eidos.data.MemoryKnowledgeRepository
import com.ar1325.eidos.data.AndroidSourceStorage
import com.ar1325.eidos.data.MemoryRepository
import com.ar1325.eidos.data.EmbeddingStore
import com.ar1325.eidos.data.EmbeddingIndexingService
import com.ar1325.eidos.data.HybridRetrievalRepository
import com.ar1325.eidos.data.LocalEmbeddingRuntimeFactory
import com.ar1325.eidos.data.EmbeddingModelCatalog
import com.ar1325.eidos.data.AndroidLocalEmbeddingModelInstaller
import com.ar1325.eidos.data.LocalEmbeddingProvider
import com.ar1325.eidos.data.LearningProposalRepository
import com.ar1325.eidos.data.RoomTransactionRunner
import com.ar1325.eidos.data.SourceRepository
import com.ar1325.eidos.data.RetrievalRepository
import com.ar1325.eidos.data.local.EidosDatabase

class EidosApplication : Application() {
    private lateinit var database: EidosDatabase

    lateinit var memoryRepository: MemoryRepository
        private set

    lateinit var memoryKnowledgeRepository: MemoryKnowledgeRepository
        private set

    lateinit var sourceRepository: SourceRepository
        private set

    lateinit var learningProposalRepository: LearningProposalRepository
        private set

    lateinit var retrievalRepository: RetrievalRepository
        private set

    lateinit var embeddingStore: EmbeddingStore
        private set

    lateinit var localEmbeddingModelInstaller: AndroidLocalEmbeddingModelInstaller
        private set


    /** Creates an optional local CPU embedding provider when a verified model package exists. */
    fun createSemanticEmbeddingProvider(): LocalEmbeddingProvider =
        LocalEmbeddingRuntimeFactory.createMultilingualE5Small(
            modelDirectory = File(filesDir, "models/multilingual-e5-small")
        )

    fun createSemanticIndexingService(): EmbeddingIndexingService {
        check(::database.isInitialized) { "La base de datos aún no está inicializada." }
        return EmbeddingIndexingService(
            provider = createSemanticEmbeddingProvider(),
            memoryDao = database.memoryDao(),
            sourceChunkDao = database.sourceChunkDao(),
            store = embeddingStore
        )
    }


    /** Builds an opt-in hybrid retriever; the caller owns and must unload its local session. */
    fun createHybridRetrievalRepository(): HybridRetrievalRepository {
        check(::database.isInitialized) { "La base de datos aún no está inicializada." }
        val indexingService = createSemanticIndexingService()
        val descriptor = EmbeddingModelCatalog.multilingualE5Small.descriptor
        return HybridRetrievalRepository(
            lexicalSearch = retrievalRepository::search,
            embedQuery = indexingService::embedQuery,
            modelId = descriptor.modelId,
            modelRevision = descriptor.modelRevision,
            semanticCandidates = embeddingStore,
            dao = database.retrievalDao(),
            unloadModel = indexingService::unload
        )
    }
    override fun onCreate() {
        super.onCreate()
        localEmbeddingModelInstaller = AndroidLocalEmbeddingModelInstaller(applicationContext)
        database = Room.databaseBuilder(
            applicationContext,
            EidosDatabase::class.java,
            "eidos-memory.db"
        )
            .addMigrations(
                EidosDatabase.MIGRATION_1_2,
                EidosDatabase.MIGRATION_2_3,
                EidosDatabase.MIGRATION_3_4,
                EidosDatabase.MIGRATION_4_5,
                EidosDatabase.MIGRATION_5_6,
                EidosDatabase.MIGRATION_6_7,
                EidosDatabase.MIGRATION_7_8,
                EidosDatabase.MIGRATION_8_9
            )
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    EidosDatabase.createMemorySearchIndex(db)
                    EidosDatabase.createSourceChunkSearchIndex(db)
                    EidosDatabase.createEmbeddingInvalidationTriggers(db)
                    val now = System.currentTimeMillis()
                    db.execSQL(
                        "INSERT INTO workspaces (id, name, createdAt, updatedAt) " +
                            "VALUES ('default', 'Personal', ?, ?)",
                        arrayOf(now, now)
                    )
                }
            })
            .build()

        val transactionRunner = RoomTransactionRunner(database)
        memoryRepository = MemoryRepository(
            dao = database.memoryDao(),
            revisionDao = database.memoryRevisionDao(),
            transactionRunner = transactionRunner
        )
        memoryKnowledgeRepository = MemoryKnowledgeRepository(
            memoryDao = database.memoryDao(),
            sourceDao = database.sourceDao(),
            relationshipDao = database.memoryRelationshipDao(),
            evidenceDao = database.memoryEvidenceDao(),
            transactionRunner = transactionRunner
        )
        sourceRepository = SourceRepository(
            sourceDao = database.sourceDao(),
            sourceChunkDao = database.sourceChunkDao(),
            storage = AndroidSourceStorage(applicationContext),
            transactionRunner = transactionRunner
        )
        learningProposalRepository = LearningProposalRepository(
            proposalDao = database.learningProposalDao(),
            memoryDao = database.memoryDao()
        )

        retrievalRepository = RetrievalRepository(
            dao = database.retrievalDao()
        )

        embeddingStore = EmbeddingStore(
            memoryDao = database.memoryDao(),
            sourceChunkDao = database.sourceChunkDao(),
            memoryEmbeddingDao = database.memoryEmbeddingDao(),
            sourceChunkEmbeddingDao = database.sourceChunkEmbeddingDao(),
            transactionRunner = transactionRunner
        )
    }
}
