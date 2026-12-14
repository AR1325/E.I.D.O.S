package com.ar1325.eidos.data

import com.ar1325.eidos.data.local.MemoryDao
import com.ar1325.eidos.data.local.MemoryEntity
import com.ar1325.eidos.data.local.MemoryEvidenceDao
import com.ar1325.eidos.data.local.MemoryEvidenceEntity
import com.ar1325.eidos.data.local.MemoryRelationshipDao
import com.ar1325.eidos.data.local.MemoryRelationshipEntity
import com.ar1325.eidos.data.local.SourceDao
import com.ar1325.eidos.data.local.SourceEntity
import com.ar1325.eidos.data.local.RelationshipStatuses
import com.ar1325.eidos.data.local.RelationshipTypes
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryKnowledgeRepositoryTest {
    @Test
    fun systemRelationshipStartsAsProposalAndCanBeApproved() = runBlocking {
        val fixture = Fixture()
        val first = fixture.addMemory("Idea A")
        val second = fixture.addMemory("Idea B")

        val proposal = fixture.repository.proposeRelationship(
            first,
            second,
            RelationshipTypes.RELATED_TO,
            "Comparten contexto"
        )

        assertEquals(RelationshipStatuses.PROPOSED, proposal.status)
        assertEquals("system", proposal.createdBy)

        fixture.repository.reviewRelationship(proposal.id, accepted = true)

        assertEquals(
            RelationshipStatuses.CONFIRMED,
            fixture.relationships.findById(proposal.id)?.status
        )
    }

    @Test
    fun userCreatedRelationshipIsConfirmedImmediately() = runBlocking {
        val fixture = Fixture()
        val first = fixture.addMemory("Decisión")
        val second = fixture.addMemory("Proyecto")

        val relationship = fixture.repository.createRelationship(
            first,
            second,
            RelationshipTypes.APPLIES_TO
        )

        assertEquals(RelationshipStatuses.CONFIRMED, relationship.status)
        assertEquals("user", relationship.createdBy)
    }

    @Test
    fun selfRelationshipIsRejected() = runBlocking {
        val fixture = Fixture()
        val memory = fixture.addMemory("Una idea")

        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                fixture.repository.createRelationship(
                    memory,
                    memory,
                    RelationshipTypes.RELATED_TO
                )
            }
        }
        assertTrue(fixture.relationships.items.value.isEmpty())
    }

    @Test
    fun graphRelationshipsAreRestrictedToTheRequestedVisibleMemories() = runBlocking {
        val fixture = Fixture()
        val first = fixture.addMemory("Primero")
        val second = fixture.addMemory("Segundo")
        val third = fixture.addMemory("Tercero")
        fixture.repository.createRelationship(first, second, RelationshipTypes.RELATED_TO)
        fixture.repository.createRelationship(first, third, RelationshipTypes.RELATED_TO)

        val visible = fixture.repository.observeRelationshipsForMemories(listOf(first, second)).first()

        assertEquals(1, visible.size)
        assertEquals(setOf(first, second), setOf(visible.single().fromMemoryId, visible.single().toMemoryId))
    }

    @Test
    fun pagedRelationshipsUsesTheRequestedMemoryId() = runBlocking {
        val fixture = Fixture()
        val memoryId = fixture.addMemory("Relaciones paginadas")

        fixture.repository.pagedRelationships(memoryId).first()

        assertTrue(fixture.relationships.pagingSourceRequested)
        assertEquals(memoryId, fixture.relationships.requestedMemoryId)
    }

    @Test
    fun relationshipCountIncludesIncomingAndOutgoingEdges() = runBlocking {
        val fixture = Fixture()
        val first = fixture.addMemory("Primero")
        val second = fixture.addMemory("Segundo")
        val third = fixture.addMemory("Tercero")
        fixture.repository.createRelationship(first, second, RelationshipTypes.RELATED_TO)
        fixture.repository.createRelationship(third, first, RelationshipTypes.SUPPORTS)

        assertEquals(2, fixture.repository.observeRelationshipCount(first).first())
        assertEquals(1, fixture.repository.observeRelationshipCount(second).first())
    }

    @Test
    fun relationshipExistenceChecksTheExactDirectedTuple() = runBlocking {
        val fixture = Fixture()
        val first = fixture.addMemory("Origen")
        val second = fixture.addMemory("Destino")
        fixture.repository.createRelationship(first, second, RelationshipTypes.RELATED_TO)

        assertTrue(
            fixture.repository.observeRelationshipExists(
                first,
                second,
                RelationshipTypes.RELATED_TO
            ).first()
        )
        assertFalse(
            fixture.repository.observeRelationshipExists(
                second,
                first,
                RelationshipTypes.RELATED_TO
            ).first()
        )
        assertFalse(
            fixture.repository.observeRelationshipExists(
                first,
                second,
                RelationshipTypes.SUPPORTS
            ).first()
        )
    }

    @Test
    fun evidenceRequiresExistingMemoryAndSource() = runBlocking {
        val fixture = Fixture()
        val memoryId = fixture.addMemory("Una afirmación")
        val source = SourceEntity(
            id = "source-1",
            sourceType = "document",
            displayName = "Apunte",
            originalUri = null,
            mimeType = "text/plain",
            sizeBytes = null,
            sha256 = null,
            capturedAt = null,
            createdAt = 10L
        )
        fixture.sources.insert(source)

        val evidence = fixture.repository.addEvidence(
            memoryId = memoryId,
            sourceId = source.id,
            evidenceType = "excerpt",
            excerpt = "  Texto que respalda la afirmación  "
        )

        assertEquals(source.id, evidence.sourceId)
        assertEquals("Texto que respalda la afirmación", evidence.excerpt)
        assertEquals("observed", evidence.epistemicStatus)
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                fixture.repository.addEvidence(
                    memoryId,
                    sourceId = "missing",
                    evidenceType = "excerpt"
                )
            }
        }
        Unit
    }

    @Test
    fun evidenceCannotCopyExcerptFromSensitiveSource() = runBlocking {
        val fixture = Fixture()
        val memoryId = fixture.addMemory("Una afirmación")
        val source = SourceEntity(
            id = "private-source",
            sourceType = "document",
            displayName = "Privado",
            originalUri = null,
            mimeType = "text/plain",
            sizeBytes = null,
            sha256 = null,
            capturedAt = null,
            createdAt = 10L,
            sensitive = true
        )
        fixture.sources.insert(source)

        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                fixture.repository.addEvidence(
                    memoryId = memoryId,
                    sourceId = source.id,
                    evidenceType = "excerpt",
                    excerpt = "Información sensible"
                )
            }
        }
        Unit
    }

    private class Fixture {
        val memories = FakeMemoryDao()
        val sources = FakeSourceDao()
        val relationships = FakeRelationshipDao()
        private val evidence = FakeEvidenceDao()

        val repository = MemoryKnowledgeRepository(
            memoryDao = memories,
            sourceDao = sources,
            relationshipDao = relationships,
            evidenceDao = evidence,
            transactionRunner = DirectTransactionRunner
        )

        suspend fun addMemory(title: String): Long = memories.insert(
            MemoryEntity(
                uuid = "uuid-" + title,
                workspaceId = "default",
                memoryType = "note",
                title = title,
                content = "",
                normalizedContent = title.lowercase(),
                sourceId = null,
                epistemicStatus = "asserted",
                interpretationConfidence = null,
                createdAt = 1L,
                updatedAt = 1L,
                recordedAt = 1L,
                validFrom = 1L,
                validTo = null,
                currentRevisionId = null,
                deletedAt = null,
                sensitive = false
            )
        )
    }

    private object DirectTransactionRunner : TransactionRunner {
        override suspend fun <T> withTransaction(block: suspend () -> T): T = block()
    }

    private class FakeMemoryDao : MemoryDao {
        private val items = MutableStateFlow<List<MemoryEntity>>(emptyList())
        private var nextId = 1L

        override fun observeMemories(query: SupportSQLiteQuery): Flow<List<MemoryEntity>> = items.asStateFlow()
        override fun pagingMemories(
            query: SupportSQLiteQuery
        ): androidx.paging.PagingSource<Int, MemoryEntity> = emptyPagingSource()
        override fun observeMemoryCount(query: SupportSQLiteQuery): Flow<Int> = MutableStateFlow(0)
        override fun observeRecentMemories(limit: Int): Flow<List<MemoryEntity>> = items.asStateFlow()
        override suspend fun findById(id: Long): MemoryEntity? = items.value.firstOrNull { it.id == id }
        override suspend fun findByIds(ids: List<Long>): List<MemoryEntity> = items.value.filter { it.id in ids }
        override suspend fun countForEmbedding(): Int = items.value.count { it.deletedAt == null && !it.sensitive }
        override suspend fun pageForEmbedding(
            limit: Int,
            afterId: Long
        ): List<MemoryEntity> = items.value
            .filter { it.deletedAt == null && !it.sensitive && it.id > afterId }
            .sortedBy { it.id }
            .take(limit)
        override suspend fun insert(memory: MemoryEntity): Long {
            val id = nextId++
            items.value = items.value + memory.copy(id = id)
            return id
        }
        override suspend fun update(memory: MemoryEntity) {
            items.value = items.value.map { if (it.id == memory.id) memory else it }
        }
        override suspend fun delete(memory: MemoryEntity) {
            items.value = items.value.filterNot { it.id == memory.id }
        }
    }

    private class FakeSourceDao : SourceDao {
        private val items = MutableStateFlow<List<SourceEntity>>(emptyList())
        override fun observeSources(): Flow<List<SourceEntity>> = items.asStateFlow()
        override fun observeSourceCount(): Flow<Int> = items.map { it.size }
        override fun pagingSources(): androidx.paging.PagingSource<Int, SourceEntity> = emptyPagingSource()
        override suspend fun findById(id: String): SourceEntity? = items.value.firstOrNull { it.id == id }
        override suspend fun findBySha256(sha256: String): SourceEntity? =
            items.value.firstOrNull { it.sha256 == sha256 }
        override suspend fun insert(source: SourceEntity) {
            items.value = items.value + source
        }
        override suspend fun update(source: SourceEntity) {
            items.value = items.value.map { if (it.id == source.id) source else it }
        }
        override suspend fun deleteById(sourceId: String): Int {
            val before = items.value.size
            items.value = items.value.filterNot { it.id == sourceId }
            return before - items.value.size
        }
        override suspend fun allPrivatePaths(): List<String> = items.value.mapNotNull { it.privatePath }
    }

    private class FakeRelationshipDao : MemoryRelationshipDao {
        val items = MutableStateFlow<List<MemoryRelationshipEntity>>(emptyList())
        var pagingSourceRequested = false
        var requestedMemoryId: Long? = null

        override fun pagingForMemory(memoryId: Long): androidx.paging.PagingSource<Int, MemoryRelationshipEntity> {
            pagingSourceRequested = true
            requestedMemoryId = memoryId
            return emptyPagingSource()
        }

        override fun observeCountForMemory(memoryId: Long): Flow<Int> =
            items.asStateFlow().map { values ->
                values.count { it.fromMemoryId == memoryId || it.toMemoryId == memoryId }
            }

        override fun observeRelationshipExists(
            fromMemoryId: Long,
            toMemoryId: Long,
            relationshipType: String
        ): Flow<Boolean> = items.asStateFlow().map { values ->
            values.any {
                it.fromMemoryId == fromMemoryId &&
                    it.toMemoryId == toMemoryId &&
                    it.relationshipType == relationshipType
            }
        }

        override fun observeAll(): Flow<List<MemoryRelationshipEntity>> = items.asStateFlow()

        override fun observeForMemories(memoryIds: List<Long>): Flow<List<MemoryRelationshipEntity>> =
            items.asStateFlow().map { values ->
                values.filter { it.fromMemoryId in memoryIds && it.toMemoryId in memoryIds }
            }

        override fun observeForMemory(memoryId: Long): Flow<List<MemoryRelationshipEntity>> =
            items.asStateFlow().map { values ->
                values.filter { it.fromMemoryId == memoryId || it.toMemoryId == memoryId }
            }
        override suspend fun findById(relationshipId: String): MemoryRelationshipEntity? =
            items.value.firstOrNull { it.id == relationshipId }
        override suspend fun insert(relationship: MemoryRelationshipEntity) {
            items.value = items.value + relationship
        }
        override suspend fun updateStatus(relationshipId: String, status: String): Int {
            var changed = 0
            items.value = items.value.map {
                if (it.id == relationshipId) {
                    changed = 1
                    it.copy(status = status)
                } else it
            }
            return changed
        }
    }

    private class FakeEvidenceDao : MemoryEvidenceDao {
        private val items = MutableStateFlow<List<MemoryEvidenceEntity>>(emptyList())
        override fun observeForMemory(memoryId: Long): Flow<List<MemoryEvidenceEntity>> =
            items.asStateFlow()
        override suspend fun insert(evidence: MemoryEvidenceEntity) {
            items.value = items.value + evidence
        }
        override suspend fun deleteForSource(sourceId: String): Int {
            val before = items.value.size
            items.value = items.value.filterNot { it.sourceId == sourceId }
            return before - items.value.size
        }
    }
    private companion object {
        fun <T : Any> emptyPagingSource(): androidx.paging.PagingSource<Int, T> =
            object : androidx.paging.PagingSource<Int, T>() {
                override suspend fun load(params: androidx.paging.PagingSource.LoadParams<Int>) =
                    androidx.paging.PagingSource.LoadResult.Page<Int, T>(emptyList(), null, null)
                override fun getRefreshKey(state: androidx.paging.PagingState<Int, T>): Int? = null
            }
    }

}
