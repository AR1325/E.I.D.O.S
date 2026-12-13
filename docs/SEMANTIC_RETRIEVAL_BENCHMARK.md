# EIDOS · Semantic retrieval benchmark

## Purpose
The current retrieval path is intentionally lexical and evidence-aware:
- FTS indexes memory records and imported source chunks.
- Matching source IDs can resolve to memories through stored evidence.
- Existing typed graph relationships add one bounded context hop.
- Every result retains its source record and provenance.

The next layer is semantic retrieval. It must improve recall for paraphrases and related concepts without replacing FTS, provenance, or user-approved graph relationships.

## Candidate models

### Primary benchmark: intfloat/multilingual-e5-small
- Approximately 0.1B parameters according to the model listing.
- 384-dimensional embeddings and 12 transformer layers.
- Model card lists MIT licensing and 94 languages.
- Retrieval input convention is mandatory: prefix user queries with `query: ` and indexed passages with `passage: `, including for non-English text.
- The reference usage truncates inputs at 512 tokens, uses attention-mask-aware mean pooling, then L2-normalizes the output vectors.

This is the starting candidate for the Galaxy A55 CPU-only benchmark because the embedding size and vector width are modest. It is not approved for production until its Spanish retrieval quality and real device latency are measured.

Source: https://huggingface.co/intfloat/multilingual-e5-small

### Comparison candidate: BAAI/bge-m3
- MIT-licensed model card.
- 1024-dimensional embeddings and up to 8192-token sequence length.
- Supports more than 100 languages and offers dense, sparse and multi-vector representations.

Its flexibility is attractive, but the larger embedding dimension and model architecture may raise CPU latency, memory use and storage costs on the A55. Keep it as a comparison candidate, not the default.

Source: https://huggingface.co/BAAI/bge-m3

## Android runtime
Evaluate ONNX Runtime for Android first:
- Official Android package supports Java/Kotlin integration.
- CPU is the default execution provider.
- Android also offers XNNPACK and NNAPI; the initial product benchmark must remain CPU-only, so do not enable NNAPI or GPU delegates.
- For quantized ONNX models, begin with the CPU execution provider. Compare CPU and XNNPACK only when the model representation and measured result justify it.

Source: https://onnxruntime.ai/docs/tutorials/mobile/

## Retrieval architecture

Keep FTS and the knowledge graph as first-class sources of recall.

1. **Lexical retrieval:** FTS candidate sets from `memories_fts` and `source_chunks_fts`.
2. **Dense retrieval:** cosine search over normalized local embeddings for active memories and source chunks.
3. **Candidate fusion:** merge lexical and dense candidate lists with reciprocal-rank fusion initially. Do not add raw FTS ranks and cosine scores directly without calibration.
4. **Evidence expansion:** resolve source-linked memories through `memory_evidence`.
5. **Graph expansion:** expand one hop through non-rejected typed relationships, with an explicit cap.
6. **Presentation:** retain result type, source ID, chunk ID, character offsets, memory ID, relation type and epistemic status. Do not turn retrieved material into an answer until a local synthesis model is connected.

No network service, server-side embedding API or automatic graph mutation is permitted.

## Storage and lifecycle proposal
- Add model-versioned embedding records for memories and source chunks. Store the model ID, model revision, vector dimension, source text hash, creation time and vector bytes.
- Use a unique key per entity ID + model ID + model revision so changing the embedding model does not silently mix vector spaces.
- Re-embed a memory when its searchable text changes. Re-embed a chunk when its content changes. Delete the corresponding embedding when the source entity is deleted.
- Keep original memory and document text in the existing Room tables. Embeddings are derived data and can be rebuilt from those records.
- Start with normalized float vectors for correctness. Benchmark compact storage (for example, half precision or int8) only after measuring retrieval quality and numeric drift.
- Run bulk embedding as a serialized, cancellable WorkManager job. Search queries may embed lazily; the embedding runtime must be unloaded when idle and must not block the capture UI.

## Benchmark protocol

Test on the actual Galaxy A55, CPU-only, with no GPU or NNAPI delegate. Also measure on the Lenovo/Dell development hosts only as secondary data.

Use a small, manually judged Spanish-first corpus containing:
- exact keyword matches,
- paraphrases with different wording,
- conceptually related but non-identical memories,
- contradictory or disputed memories,
- source-backed memories,
- queries with temporal context,
- negative cases that should return no result.

Measure:
- Recall@5 and Recall@10,
- MRR@10 and nDCG@10,
- embedding cold-load time and time-to-first-vector,
- vectors per second during initial indexing,
- p50/p95 query embedding latency,
- p50/p95 total retrieval latency,
- peak and retained RAM,
- SQLite/vector storage size,
- temperature, sustained throttling and battery impact.

Run query tests at 100, 1,000 and 5,000 indexed entities, including mixed memory + source-chunk data. Preserve the same labelled query set for all models. Report exact device/build/model revisions and runtime options with every result.

## Acceptance gates
- No network permission or remote AI dependency.
- CPU-only inference verified in runtime configuration and profiler.
- Semantic retrieval improves recall on paraphrase cases without significantly degrading exact-match precision.
- Provenance remains available for every retrieved result.
- Re-indexing is deterministic, cancellable and safe to repeat.
- Memory usage, latency and thermal behaviour remain acceptable on the A55 during a sustained session.

Until these gates pass, EIDOS continues to use the validated lexical + evidence + graph retrieval path as its reliable baseline.

## Current implementation snapshot (draft PR #6)
The storage and provider boundary are now present in the application branch:
- Room schema v8 adds `memory_embeddings` and `source_chunk_embeddings`, keyed by entity + model ID + immutable model revision. Both tables retain dimension, float32 little-endian bytes, canonical source-text SHA-256 and timestamp.
- Foreign keys cascade when a memory or source chunk is deleted. The v1→v8 migration test exercises the new rows and cascade behaviour.
- `EmbeddingVectorCodec` encodes/decodes float32 vectors, rejects invalid dimensions/non-finite values, calculates cosine similarity and provides SHA-256 hashing.
- `EmbeddingStore` checks source hashes before returning vectors, rejects indexing of sensitive memories, and verifies the source snapshot again after inference to avoid attaching a stale vector to edited content.
- `LocalEmbeddingProvider` and `EmbeddingIndexingService` define the local inference contract, including model revision, dimension, token limit, query/passage prefixes and result validation.

Still deliberately not implemented: an ONNX Runtime provider, tokenizer/model assets, background bulk indexing, vector candidate search, reciprocal-rank fusion or generated answer synthesis. The app does not yet perform semantic inference. Do not infer performance or retrieval-quality results from the storage tests.

Model files must remain outside Git. Select an ARM-compatible, CPU-optimized E5 export only after measuring the exact artifact on the physical A55; a desktop-specific quantized file is not an acceptable substitute.
