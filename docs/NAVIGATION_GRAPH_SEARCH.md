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

The current spatial layout is a deterministic radial arrangement for compact screens. It is a readable first graph view, not yet a force-directed or zoomable canvas. Node positions are presentation-only; the underlying IDs and relationship types remain authoritative.

## Full-text search
Database schema version 5 introduces an external-content FTS index:
- Primary engine: SQLite FTS5 with unicode61 and diacritic removal.
- Compatibility path: FTS4 with the same table name when the device SQLite build does not expose FTS5.
- Insert, update and delete triggers keep the index synchronized with memories.
- Migration 4→5 builds the index from existing records.
- New installations create the index after Room creates the base schema.
- Queries tokenize user input, quote each token and combine terms with AND; results remain filtered to non-deleted memories and sorted by update time.
- Room observes the memories entity for reactive updates.

This remains local SQLite search. It is not semantic or vector search, and it does not index imported source chunks yet. Semantic retrieval can be layered on later without replacing the source-of-truth database.

## Validation requirements
- Instrumented migration test verifies that legacy memory content is indexed and that update triggers remove stale terms and add new terms.
- CI must pass both unit tests and Android migration/install smoke tests before this work is considered validated.
- Runtime behaviour must still be checked on the Galaxy A55, especially FTS5 availability and graph rendering performance.