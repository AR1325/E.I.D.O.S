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

Implemented in the current draft branch: the Android ONNX Runtime CPU provider, a local Hugging Face tokenizer adapter, verified manual model installation, user-started cancellable batch indexing, cosine candidate ranking and optional Reciprocal Rank Fusion over lexical + semantic candidates. Generated answer synthesis is deliberately not implemented. The app does not download or bundle model weights. Do not infer real-device performance or retrieval-quality results from build and storage tests alone.

Model files must remain outside Git. Select an ARM-compatible, CPU-optimized E5 export only after measuring the exact artifact on the physical A55; a desktop-specific quantized file is not an acceptable substitute.

## Model package installation path
The first Android integration uses the pinned `Xenova/multilingual-e5-small` ONNX export and the Hugging Face tokenizer JSON. The expected model and tokenizer SHA-256 values are held in `EmbeddingModelCatalog`; upstream currently lists the quantized ONNX file at approximately 118 MB and `tokenizer.json` at approximately 17.1 MB.

Installation is deliberately user-initiated. EIDOS exposes buttons that open these pinned Hugging Face downloads in the system browser:
1. Download [the quantized ONNX model](https://huggingface.co/Xenova/multilingual-e5-small/resolve/761b726dd34fb83930e26aab4e9ac3899aa1fa78/onnx/model_quantized.onnx?download=true) and [the tokenizer JSON](https://huggingface.co/Xenova/multilingual-e5-small/resolve/761b726dd34fb83930e26aab4e9ac3899aa1fa78/tokenizer.json?download=true).
2. In the app, open **Fuentes → Motor semántico local** and select each file with Android's document picker.
3. EIDOS streams each file to a temporary file in app-private storage, enforces a size limit, calculates SHA-256, and only replaces the installed asset after the hash matches.
4. The provider factory verifies both assets again before creating an ONNX Runtime session. No model download is performed by the app.

The default model directory is `files/models/multilingual-e5-small/`; the model path is `onnx/model_quantized.onnx` and the tokenizer path is `tokenizer.json`. The app has no broad storage permission or `INTERNET` permission for this workflow.

## Android inference integration status
- ONNX Runtime Android is pinned as a dependency. `AndroidOnnxEmbeddingProvider` lazily creates a sequential CPU session, batches tokenized input, performs attention-mask-aware mean pooling (or configured CLS pooling), L2-normalizes when requested, and exposes cancellation-safe `unload()` to release native resources.
- `HuggingFaceJsonLocalTokenizer` parses the local `tokenizer.json` through SKaiNET's Hugging Face tokenizer frontend. It uses the tokenizer's declared padding token ID.
- The Sources screen opens the pinned model/tokenizer URLs in the external browser, installs the selected files into app-private storage and verifies SHA-256 before replacing an existing copy. EIDOS itself has no `INTERNET` permission for this flow.
- User-started indexing pages through non-sensitive memories and ready source chunks in batches (default 16), shows progress, supports cancellation, checks source snapshots again before persistence and relies on SQLite invalidation triggers to purge stale or sensitive derived vectors.
- Conversation exposes optional hybrid retrieval only after the installed model assets pass verification. The default lexical + evidence + graph route remains available as the fallback.
- Android CI for PR #6 passes unit tests, `assembleDebug`, v1→v8 migration/instrumentation tests, emulator installation and launch. The alpha09 APK is restricted to `arm64-v8a` and `x86_64`.

Still pending: load the actual downloaded ONNX/tokenizer pair and benchmark on a physical Galaxy A55. Record cold-load and warm-inference latency, throughput, peak RAM, thermal behaviour, battery impact and Spanish retrieval metrics (Recall@5/10, MRR@10 and nDCG@10). The hybrid path remains experimental until those gates pass. Generated answer synthesis is not implemented.
