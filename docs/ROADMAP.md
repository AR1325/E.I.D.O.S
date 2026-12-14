# Hoja de ruta

Las fases distinguen código presente, pruebas automatizadas y validación real en el Galaxy A55.

## Fase 0: fundación
- [x] Identidad, visión y principios.
- [x] Autonomía asistida y memoria cognitiva.
- [x] Arquitectura local-first y dirección CPU-only.
- [x] Modelo de datos conceptual y decisiones principales.

## Fase 1: Android mínimo
- [x] Kotlin + Jetpack Compose y diseño base.
- [x] Gradle Wrapper y build reproducible.
- [x] Room, workspace y captura manual.
- [x] Listar, abrir, editar, buscar y eliminar recuerdos.
- [x] Pruebas unitarias de repositorio.
- [x] Cadena de migraciones hasta Room v10.
- [x] CI con pruebas unitarias, lint, migraciones instrumentadas y smoke test de APK.
- [ ] Validación funcional completa en Galaxy A55.

## Fase 2: fuentes e ingesta
- [x] Selector Android mediante Storage Access Framework.
- [x] Metadatos MIME, tamaño, URI, hash y fecha.
- [x] Copia de originales al almacenamiento privado.
- [x] Extracción UTF-8 para TXT, Markdown, CSV, JSON, XML, HTML y YAML.
- [x] Fragmentación con offsets y solapamiento.
- [x] Deduplicación por hash.
- [x] Biblioteca de fuentes y vista de fragmentos.
- [x] Vincular fragmentos a recuerdos como evidencia trazable.
- [x] Índices FTS para recuerdos y fragmentos.
- [x] Clasificación sensible de fuentes, excluidas de FTS y embeddings.
- [x] Eliminación coordinada de fuentes y derivados.
- [x] Limpieza inicial de archivos huérfanos antiguos.
- [ ] PDF/DOCX y otros formatos de documento.
- [ ] OCR on-device.
- [ ] Progreso, cancelación y reintentos visibles para ingesta extensa.
- [ ] Validación completa en Galaxy A55.

## Fase 3: memoria cognitiva
- [x] Tipos de memoria y estados epistémicos.
- [x] Clasificación sensible y exclusión de la recuperación.
- [x] Relaciones tipadas y estados de propuesta, confirmación y rechazo.
- [x] Evidencia con vínculo a fuente y localizador de fragmento.
- [x] Revisiones numeradas e intervalos de validez.
- [x] Persistencia de LearningProposal con aceptación, rechazo y corrección revisables.
- [ ] Conceptos y entidades normalizados.
- [ ] Afirmaciones separadas de recuerdos y evidencia.
- [ ] Aplicar propuestas aceptadas como cambios explícitos y versionados; hoy la aceptación solo registra la revisión.
- [ ] Restauración de revisiones desde la interfaz.
- [ ] Tiempo válido editable y consultas temporales.

## Fase 4: embeddings locales
- [x] Proveedor ONNX CPU detrás de una interfaz local.
- [x] Instalación manual de modelo/tokenizer con hashes fijados.
- [x] Tokenizer local y pooling de embeddings.
- [x] Indexación por lotes, cancelable e incremental.
- [x] Reutilización controlada de la sesión ONNX.
- [ ] Validación real de CPU, RAM, batería y térmica en A55.
- [ ] Pruebas end-to-end con el paquete ONNX y tokenizer reales.
- [ ] Runtime generativo CPU-only detrás de InferenceEngine.
- [ ] Evaluar modelos GGUF y licencias antes de distribución.

## Fase 5: recuperación híbrida
- [x] Búsqueda FTS local.
- [x] Embedding multilingüe local e índice versionado.
- [x] Búsqueda semántica paginada con top-K global.
- [x] Fusión de candidatos léxicos y semánticos por ranking.
- [x] Expansión acotada por evidencia y relaciones tipadas.
- [x] Procedencia preservada en resultados.
- [ ] Fusión temporal y consultas bitemporales.
- [ ] Evaluación de español: Recall@K, MRR y nDCG.
- [ ] Decidir si ANN/HNSW aporta una mejora medida frente al escaneo exacto.
- [ ] Contexto acotado y síntesis fundamentada con fuentes.

## Fase 6: privacidad y robustez
- [x] Clasificación sensible de recuerdos y fuentes.
- [x] Exclusión de contenido sensible de FTS y embeddings.
- [x] Eliminación de fuentes y derivados.
- [x] Reconciliación de archivos huérfanos antiguos.
- [x] Verificación de hashes de activos de modelos.
- [ ] Cifrado en reposo con Android Keystore.
- [ ] Exportación/restauración verificables y cifradas.
- [ ] Pruebas de interrupción, corrupción y recuperación.
- [ ] Política completa de backups, retención y purga de copias.

## Fase 7: experiencia cognitiva
- [x] Explorador de relaciones reales.
- [x] Límite de nodos dibujados en el canvas para proteger el rendimiento.
- [x] Paginación Room de recuerdos, fuentes, selectores de destino y fragmentos de documentos.
- [x] Paginación de relaciones por recuerdo, conteo escalar y comprobación dirigida de duplicados.
- [ ] Paginación de aristas del grafo y carga de vecindarios bajo demanda para espacios grandes.
- [ ] Grafo espacial escalable, filtrable y navegable a gran escala.
- [ ] Proyectos, experiencias y línea temporal.
- [ ] Contradicciones y relaciones conflictivas.
- [ ] Patrones cognitivos revisables.
- [ ] Panel de recursos, consumo y salud.

## Prioridad inmediata

1. Ejecutar benchmarks controlados y pruebas funcionales de privacidad en el Galaxy A55.
2. Revisar el esquema Room v10 exportado por CI y decidir si se incorpora al repositorio como referencia.
3. Paginar aristas del grafo y diseñar carga de vecindarios bajo demanda; medir propuestas, revisiones y evidencia para decidir si también requieren Paging.
4. Diseñar cifrado y exportación/restauración antes de añadir síntesis generativa.
5. Reintroducir CodeQL cuando el extractor Java/Kotlin admita Kotlin 2.5.0.

El HEAD actual tiene CI verde, pero no se considera validado físicamente en el Galaxy A55. No se introduce un LLM generativo hasta garantizar captura, procedencia, integridad, privacidad, recuperación y corrección.
