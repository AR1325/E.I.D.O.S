package com.ar1325.eidos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.ar1325.eidos.ui.EidosApp
import com.ar1325.eidos.ui.theme.EidosTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as EidosApplication
        setContent {
            EidosTheme {
                EidosApp(
                    repository = app.memoryRepository,
                    knowledgeRepository = app.memoryKnowledgeRepository,
                    sourceRepository = app.sourceRepository,
                    learningProposalRepository = app.learningProposalRepository,
                    retrievalRepository = app.retrievalRepository,
                    localEmbeddingModelInstaller = app.localEmbeddingModelInstaller,
                    createSemanticIndexingService = app::createSemanticIndexingService,
                    createHybridRetrievalRepository = app::createHybridRetrievalRepository,
                    invalidateSemanticProvider = app::invalidateSemanticProvider
                )
            }
        }
    }
}
