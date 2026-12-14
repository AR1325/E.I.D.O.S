package com.ar1325.eidos

import android.app.Application
import android.content.ComponentCallbacks2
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class EidosApplication : Application() {
    private lateinit var database: EidosDatabase
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val semanticProviderMutex = Mutex()
    private var semanticProvider: LocalEmbeddingProvider? = null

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


    /** Reuses one verified provider across operations; checksum work and session creation run on IO. */
    private suspend fun getSemanticProvider(): LocalEmbeddingProvider = semanticProviderMutex.withLock {
        semanticProvider ?: withContext(Dispatchers.IO) {
            LocalEmbeddingRuntimeFactory.createMultilingualE5Small(
                modelDirectory = File(filesDir, "models/multilingual-e5-small")
            )
        }.also { semanticProvider = it }
    }

    suspend fun invalidateSemanticProvider() = semanticProviderMutex.withLock {
        try {
            semanticProvider?.unload()
        } finally {
            // Never retain a provider reference after an unload failure; a later request
            // must re-verify assets and create a fresh native session.
            semanticProvider = null
        }
    }

    suspend fun createSemanticIndexingService(): EmbeddingIndexingService {
        check(::database.isInitialized) { "La base de datos aún no está inicializada." }
        return EmbeddingIndexingService(
            provider = getSemanticProvider(),
            memoryDao = database.memoryDao(),
            sourceChunkDao = database.sourceChunkDao(),
            store = embeddingStore
        )
    }


    /** Builds an opt-in hybrid retriever backed by the application-owned local provider. */
    suspend fun createHybridRetrievalRepository(): HybridRetrievalRepository {
        check(::database.isInitialized) { "La base de datos aún no está inicializada." }
        val indexingService = createSemanticIndexingService()
        val descriptor = EmbeddingModelCatalog.multilingualE5Small.descriptor
        return HybridRetrievalRepository(
            lexicalSearch = retrievalRepository::search,
            embedQuery = indexingService::embedQuery,
            modelId = descriptor.modelId,
            modelRevision = descriptor.modelRevision,
            semanticCandidates = embeddingStore,
            dao = database.retrievalDao()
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
                EidosDatabase.MIGRATION_8_9,
                EidosDatabase.MIGRATION_9_10
            )
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    EidosDatabase.createMemorySearchIndex(db)
                    EidosDatabase.createSourceChunkSearchIndex(db)
                    EidosDatabase.createEmbeddingInvalidationTriggers(db)
                    EidosDatabase.createSourceSensitiveInvalidationTrigger(db)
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
            memoryEvidenceDao = database.memoryEvidenceDao(),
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
        applicationScope.launch(Dispatchers.IO) {
            runCatching { sourceRepository.cleanupOrphanedFiles() }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            applicationScope.launch { runCatching { invalidateSemanticProvider() } }
        }
    }
}
