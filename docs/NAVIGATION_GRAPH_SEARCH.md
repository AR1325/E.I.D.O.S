# EIDOS · Navigation, graph and full-text search

## Navigation
The Android workspace exposes five destinations:
- **Inicio:** capture and recent memory search.
- **Explorar:** the cognitive graph and its memory index.
- **Fuentes:** imported local documents and their source details.
- **Aprendizaje:** pending proposals with explicit user review.
- **Conversar:** reserved for grounded retrieval and the local model. Until those engines exist, the screen states that it is not active rather than simulating an answer.

The navigation shell is local and does not require network access.

## Cognitive graph
The graph is generated from Room records:
- A node corresponds to one persisted, non-deleted memory.
- An edge corresponds to one persisted relationship whose endpoints are both visible.
- Rejected relationships are excluded.
- Confirmed relationships use a solid line; proposed relationships use a dashed line.
- Selecting a memory opens its real detail record.
- A memory with no edges remains visible as an isolated node.

The current spatial layout is a deterministic radial arrangement for compact screens. The canvas supports pinch zoom, drag-to-pan, tap selection, a selected-node preview and direct opening of the underlying memory record. From a selected node, the user can open the existing connection manager to create a confirmed relationship or review a proposed one. Node positions are presentation-only; the underlying IDs and relationship types remain authoritative.

## Full-text search
Database schema version 6 maintains a local full-text index:
- Primary engine: SQLite FTS5 with unicode61 and diacritic removal, using an external-content table backed by `memories`.
- Compatibility path: FTS4 with a self-contained index when the device SQLite build does not expose FTS5. This duplicates indexed text but avoids stale-term behavior seen with external-content FTS4 on older Android SQLite builds.
- Insert, update and delete triggers keep either index synchronized with memories.
- Migration 4→5 creates the original index layout; migration 5→6 rebuilds it using the corrected FTS4 fallback while preserving all memory records.
- New installations create the current index after Room creates the base schema.
- Queries tokenize user input, quote each token and combine terms with AND; results remain filtered to non-deleted memories and sorted by update time.
- Room observes the memories entity for reactive updates.

This remains local SQLite search. It is not semantic or vector search, and it does not index imported source chunks yet. Semantic retrieval can be layered on later without replacing the source-of-truth database.

## Validation requirements
- Instrumented migration test exercises the 1→6 migration chain, verifies that the old index is rebuilt, old terms disappear after edits, new terms are indexed and deleted memories leave no search result.
- CI must pass both unit tests and Android migration/install smoke tests before this work is considered validated.
- Runtime behaviour must still be checked on the Galaxy A55, especially FTS5 availability and graph rendering performance.
