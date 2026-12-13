# EIDOS · Navigation, graph and retrieval

## Navigation
The Android workspace exposes five destinations:
- **Inicio:** capture and recent memory search.
- **Explorar:** the cognitive graph and its memory index.
- **Fuentes:** imported local documents and their source details.
- **Aprendizaje:** pending proposals with explicit user review.
- **Conversar:** local retrieval across memories, imported document chunks, evidence links and one-hop graph context. It does not generate answers until the local synthesis engine is implemented.

The navigation shell and retrieval pipeline are local. No network permission or hosted AI service is required.

## Cognitive graph
The graph is generated from Room records:
- A node corresponds to one persisted, non-deleted memory.
- An edge corresponds to one persisted relationship whose endpoints are both visible.
- Rejected relationships are excluded.
- Confirmed relationships use a solid line; proposed relationships use a dashed line.
- Selecting a memory opens its real detail record.
- The canvas supports pinch zoom, drag-to-pan, tap selection and a contextual preview.
- A selected node can open the existing connection manager to create a confirmed relationship or review a proposed one.
- A memory with no edges remains visible as an isolated node.

The current spatial layout is a deterministic radial arrangement for compact screens. Node positions are presentation-only; the underlying IDs and relationship types remain authoritative.

## Full-text indexing
Database schema version 7 maintains two local full-text indexes:
- `memories_fts` indexes memory titles and content.
- `source_chunks_fts` indexes extracted text fragments from imported documents.
- Primary engine: SQLite FTS5 with unicode61 and diacritic removal.
- Compatibility path: self-contained FTS4 indexes when the device SQLite build does not expose FTS5.
- Insert, update and delete triggers keep each index synchronized.
- Migration 4→5 creates the original memory index; migration 5→6 repairs the Android-compatible memory index; migration 6→7 creates and backfills the document-fragment index.
- New installations create both indexes after Room creates the base schema.
- Search tokenizes user input, quotes each token and combines terms with AND. Results are limited and local.

## Retrieval pipeline
`RetrievalRepository` performs a bounded, explainable retrieval pass:
1. Search persisted memories using `memories_fts`.
2. Search imported document fragments using `source_chunks_fts`, preserving source ID, fragment index and exact character offsets.
3. Follow existing `memory_evidence` links from matching sources to memories already grounded in those documents.
4. Expand one hop through non-rejected typed graph relationships.
5. Return each result with its original record, provenance and relationship metadata.

The conversation screen displays these result classes separately: direct memory matches, source fragments, memories linked by evidence and graph neighbors. It does not pretend that lexical matches are semantic understanding or present generated answers. Embedding search, vector ranking, temporal fusion and local-model synthesis remain later layers.

## Validation requirements
- Instrumented migration test exercises the 1→7 migration chain, checks memory search after repair, verifies document fragment indexing, and confirms deleted records leave no search result.
- Unit tests verify that memory, source, evidence and graph results are assembled without losing their references.
- CI must pass unit tests and Android migration/install smoke tests before this work is considered validated.
- Runtime behaviour still needs to be checked on the Galaxy A55, especially search latency and graph rendering performance.
