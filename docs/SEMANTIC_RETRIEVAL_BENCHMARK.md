# EIDOS · Semantic retrieval benchmark

## Purpose
The current retrieval path is evidence-aware and local:
- FTS indexes memory records and imported source chunks.
- Source IDs can resolve to memories through stored evidence.
- Typed graph relationships add one bounded context hop.
- Every result retains provenance.

The semantic layer improves recall for paraphrases and related concepts without replacing FTS, provenance, or user-approved graph relationships.

## Candidate models

### Primary benchmark: intfloat/multilingual-e5-small
- Approximately 0.1B parameters.
- 384-dimensional embeddings and 12 transformer layers.
- Model card lists MIT licensing and 94 languages.
- Retrieval convention: prefix queries with `query: ` and passages with `passage: `.
- Reference usage truncates at 512 tokens, uses attention-mask-aware mean pooling, then L2-normalizes output vectors.

This is the starting candidate for the Galaxy A55 CPU-only benchmark. It is not approved for production until Spanish retrieval quality and real-device latency are measured.

Source: https://huggingface.co/intfloat/multilingual-e5-small

### Comparison candidate: BAAI/bge-m3
- MIT-licensed model card.
- 1024-dimensional embeddings and up to 8192-token sequence length.
- Supports more than 100 languages and offers dense, sparse and multi-vector representations.

Keep it as a comparison candidate, not the default. Its larger embedding dimension and architecture may raise CPU latency, memory use and storage costs on the A55.

Source: https://huggingface.co/BAAI/bge-m3

## Android runtime
Evaluate ONNX Runtime for Android:
- CPU is the baseline execution provider.
- Do not enable NNAPI or GPU delegates in the initial product benchmark.
- Compare CPU and XNNPACK only when the model artifact and measured result justify it.

Source: https://onnxruntime.ai/docs/tutorials/mobile/

## Retrieval architecture

1. **Lexical retrieval:** FTS candidate sets from memories and source chunks.
2. **Dense retrieval:** cosine search over normalized local embeddings.
3. **Candidate fusion:** reciprocal-rank fusion initially. Do not add raw FTS ranks and cosine scores directly without calibration.
4. **Evidence expansion:** resolve source-linked memories through `memory_evidence`.
5. **Graph expansion:** one bounded hop through non-rejected typed relationships.
6. **Presentation:** retain result type, source ID, chunk ID, character offsets, memory ID, relation type and epistemic status.

No network service, remote embedding API or automatic graph mutation is permitted. Generated answer synthesis remains outside this phase.

## Storage and lifecycle
- Embeddings are versioned by model ID and immutable model revision.
- Persist dimension, float32 little-endian vector bytes, canonical source-text SHA-256 and timestamp.
- Foreign keys and invalidation triggers keep derived vectors aligned with their source records.
- Sensitive memories must not be indexed.
- Re-embed content when its searchable text changes; delete derived embeddings when the source entity is deleted.
- Keep original text in Room. Embeddings are derived data and can be rebuilt.
- Model files remain outside Git and are installed by the user after hash verification.

## Benchmark protocol

Test on the actual Galaxy A55, CPU-only, with no GPU or NNAPI delegate. Development-host results are secondary and must not be presented as phone performance.

Use a manually judged Spanish-first corpus containing:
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

Run query tests at 100, 1,000 and 5,000 indexed entities, then 10,000+ if the device remains stable. Include mixed memory + source-chunk data and preserve the same labelled query set for all strategies. Report exact device/build/model revisions and runtime options with every result.

## Exact scan vs ANN decision

The current implementation reads embeddings in keyset-paged batches and keeps a bounded global top-K. This controls peak candidate memory, but it still visits every eligible vector and therefore remains O(N) in database reads and cosine calculations.

Do not add HNSW merely because the dataset may grow. Compare:
1. Current exact paged scan.
2. HNSW or another approximate-nearest-neighbour index, only if a maintained Android-compatible implementation is available and its persistence/lifecycle are safe.

For each strategy, compare:
- p50/p95 latency at 100, 1,000, 5,000 and 10,000+ vectors,
- peak RAM and persistent index size,
- Recall@5/10 against exact cosine results,
- index build time and incremental update/delete cost,
- cold-start cost and crash/recovery behaviour,
- behaviour after model revision changes.

The exact scan remains the correctness oracle. ANN is acceptable only if its latency/RAM gain is material and recall loss is within a documented tolerance. If the measured A55 workload is already responsive, keep the simpler exact implementation.

## Acceptance gates
- No network permission or remote AI dependency.
- CPU-only inference verified in runtime configuration and profiler.
- Semantic retrieval improves recall on paraphrase cases without significantly degrading exact-match precision.
- Provenance remains available for every retrieved result.
- Re-indexing is deterministic, cancellable and safe to repeat.
- Memory usage, latency and thermal behaviour remain acceptable on the A55 during a sustained session.
- ANN, if selected, must be measured against exact search and retain acceptable recall.

Until these gates pass, EIDOS continues to treat lexical + evidence + graph retrieval as its reliable baseline.

## Current implementation snapshot · PR #9 / Room v10

- Android ONNX Runtime CPU provider and local Hugging Face tokenizer adapter are implemented.
- Model installation is user-initiated and verifies pinned SHA-256 values. No model weights are bundled or downloaded automatically by the app.
- Indexing is user-started, batched and cancellable; source snapshots are revalidated before persistence.
- Hybrid retrieval is optional and retains the lexical fallback.
- Semantic candidate reads use keyset pagination with a bounded global top-K across memory and source-chunk embeddings.
- Source metadata is resolved only for selected candidates; sensitive/deleted memories and sources not in `ready` ingestion state are filtered.
- Cosine ranking runs on `Dispatchers.Default`.
- Room v9 adds composite indexes on `(modelId, modelRevision, memoryId/chunkId)`.
- Unit and migration tests cover pagination, global top-K, mixed memory/source ranking, migration indexes and source readiness.

No physical A55 benchmark or Spanish retrieval-quality result has been recorded yet. CI success does not substitute for these measurements. The Room schema JSON files are also not currently committed; generated schema export must be verified and then versioned from actual Room output.

## Reproducing the ranking-only A55 benchmark

The instrumentation test is `com.ar1325.eidos.data.SemanticRetrievalBenchmarkTest`. It deliberately runs only when `Build.MODEL` starts with `SM-A556`, so CI emulators skip it.

With the repository checked out and the Galaxy A55 connected with USB debugging enabled:

```bash
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.ar1325.eidos.data.SemanticRetrievalBenchmarkTest
```

Collect the tagged measurements:

```bash
adb logcat -c
./gradlew :app:connectedDebugAndroidTest \\
  -Pandroid.testInstrumentationRunnerArguments.class=com.ar1325.eidos.data.SemanticRetrievalBenchmarkTest
adb logcat -d -s EIDOS_BENCH:I
```

The test emits one `RESULT` line per corpus size. Keep the complete output with device model, Android build, app commit, and battery/thermal conditions. Do not compare runs taken under different thermal states as if they were equivalent.

This benchmark measures only in-memory cosine ranking and the page-retention algorithm. It does not include Room cursor/query latency, BLOB decoding, ONNX query embedding, UI work, or source metadata resolution. A separate Room-backed end-to-end benchmark is required before making product performance claims.

## Reproducing the Room-backed Galaxy A55 benchmark

The Room-backed instrumentation test is `com.ar1325.eidos.data.RoomSemanticRetrievalBenchmarkTest`. It seeds 10,000 synthetic memory rows in an in-memory Room database, indexes deterministic 384-dimensional vectors at corpus sizes 100, 1,000, 5,000 and 10,000, then compares:
- the existing all-at-once `EmbeddingStore.currentMemoryEmbeddings` path plus exact ranking;
- the paged `currentMemoryEmbeddingsPage` path plus bounded global top-K ranking.

It includes Room query execution, entity resolution, content-hash validation, BLOB decoding and cosine ranking. It excludes ONNX query embedding, source-chunk retrieval, disk-backed database I/O, and UI rendering. The separate `SemanticRetrievalBenchmarkTest` isolates the in-memory ranking kernel.

Run on the physical Galaxy A55 with USB debugging enabled:

```bash
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.ar1325.eidos.data.RoomSemanticRetrievalBenchmarkTest
```

Collect the measurements:

```bash
adb logcat -c
./gradlew :app:connectedDebugAndroidTest \\
  -Pandroid.testInstrumentationRunnerArguments.class=com.ar1325.eidos.data.RoomSemanticRetrievalBenchmarkTest
adb logcat -d -s EIDOS_ROOM_BENCH:I
```

Preserve the full output with the device model, Android build, app commit, and battery/thermal conditions. This is an in-memory Room benchmark, not a disk-backed production benchmark. It gives a repeatable comparison of DAO, validation, decode and ranking overhead without mixing in unpredictable flash storage latency.



## Privacy and incremental-indexing update · Room v10

- Memories and sources carry an explicit sensitive flag. Sensitive content is excluded from FTS and semantic candidate pages.
- Changing a source to sensitive removes its source-chunk FTS entries, deletes stored source embeddings and clears excerpt copies linked as evidence.
- A sensitive re-import upgrades the existing deduplicated source record instead of silently ignoring the privacy choice.
- Source deletion purges evidence excerpts and database-derived fragments, vectors and FTS entries, then deletes the private original. Startup reconciliation removes old unreferenced source files.
- Indexing checks existing vectors by model revision, dimension, content hash and decodability, skipping current embeddings instead of repeating ONNX inference.
- The application reuses a verified ONNX provider across searches and indexing. Model checksum verification/session creation run off the main thread; memory pressure triggers explicit unload.
- The graph canvas draws a bounded recent subset while retaining the complete list.

These behaviours have automated unit/instrumentation coverage added in the current branch. CI and physical A55 validation must still pass before making production or performance claims.


## Remaining UI-scale boundary

The graph canvas draws a bounded subset of 80 recent non-sensitive memories and lazily renders list rows. The current repository observation still materializes the complete memory collection in memory; database-level paging and graph-neighborhood loading remain future work for very large workspaces. The canvas cap is not an end-to-end claim that all UI memory use is bounded.
