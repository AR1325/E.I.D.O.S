# EIDOS · Navigation, graph and retrieval

## Navigation

The Android workspace exposes five destinations:
- **Inicio:** capture and recent memory search.
- **Explorar:** the cognitive graph and memory index.
- **Fuentes:** imported local documents, privacy classification and source details.
- **Aprendizaje:** pending proposals with explicit user review.
- **Conversar:** local retrieval across memories, imported document chunks, evidence links, semantic candidates and one-hop graph context. It does not generate natural-language answers until the local synthesis engine is implemented.

The navigation shell and retrieval pipeline are local. No network permission or hosted AI service is required.

## Cognitive graph

The graph is generated from Room records:
- A node corresponds to one persisted, non-deleted memory.
- An edge corresponds to a persisted relationship whose endpoints are visible and non-sensitive.
- Rejected relationships are excluded.
- Confirmed relationships use a solid line; proposed relationships use a dashed line.
- Selecting a memory opens its real detail record.
- The canvas supports pinch zoom, drag-to-pan, tap selection and a contextual preview.
- The current canvas draws at most 80 recent memories. The full memory list remains available below it to avoid unbounded per-frame canvas work.
- A selected node can open the existing connection manager to create a confirmed relationship or review a proposed one.
- A memory with no edges remains visible as an isolated node.

The spatial layout is a deterministic radial arrangement for compact screens. Node positions are presentation-only; underlying IDs and relationship types remain authoritative.

## Full-text indexing

Room v10 maintains two local full-text indexes:
- `memories_fts` indexes non-sensitive memory titles and content.
- `source_chunks_fts` indexes extracted fragments from non-sensitive sources.
- Primary engine: SQLite FTS5 with unicode61 and diacritic removal.
- Compatibility path: self-contained FTS4 indexes when the device SQLite build does not expose FTS5.
- Insert, update and delete triggers keep each index synchronized.
- Sensitivity transitions remove/reinsert the relevant index entries; sensitive content is never included in rebuilt indexes.
- Migration v9→v10 adds source sensitivity and reconstructs both FTS indexes.

## Retrieval pipeline

`RetrievalRepository` performs a bounded, explainable lexical pass:
1. Search persisted non-sensitive memories using `memories_fts`.
2. Search non-sensitive imported document fragments using `source_chunks_fts`, preserving source ID, fragment index and exact character offsets.
3. Follow existing `memory_evidence` links from matching sources to non-sensitive memories grounded in those documents.
4. Expand one hop through relationships whose two endpoint memories are non-sensitive and non-deleted.
5. Return each result with its original record, provenance and relationship metadata.

The optional hybrid retrieval adds local dense vectors and reciprocal-rank fusion. Sensitive memories and sources are excluded again when candidate pages resolve from Room, not only at the UI layer.

The conversation screen displays result classes separately. It does not pretend that lexical matches are semantic understanding or present generated answers. Local-model synthesis remains future work.

## Validation requirements

- Instrumented migration test exercises the v1→v10 chain, checks FTS maintenance, source-sensitive toggles, embeddings and deletion.
- Unit tests verify pagination, incremental indexing, source deletion and repository behaviour.
- CI executes unit tests, Android Lint, migration/install smoke tests and APK build.
- Runtime behaviour still needs to be measured on the Galaxy A55, especially query latency, memory pressure and graph rendering performance.
