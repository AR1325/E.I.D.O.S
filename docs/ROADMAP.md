# Hoja de ruta

Las fases se validan con pruebas reales en el Galaxy A55. Las casillas de implementación distinguen código presente de validación en dispositivo.

## Fase 0: fundación
- [x] Identidad y visión.
- [x] Autonomía asistida y memoria cognitiva.
- [x] Arquitectura local-first y dirección CPU-only.
- [x] Modelo de datos conceptual y decisiones principales.

## Fase 1: Android mínimo
- [x] Kotlin + Jetpack Compose y diseño base.
- [x] Gradle Wrapper y build reproducible.
- [x] Room v4, workspace y captura manual.
- [x] Listar, abrir, editar, buscar y eliminar recuerdos.
- [x] Pruebas unitarias de repositorio.
- [x] Prueba instrumentada de migración 1→2→3→4 implementada.
- [ ] CI verde que incluya migración instrumentada.
- [ ] Validación funcional en Galaxy A55.

## Fase 2: fuentes e ingesta
- [x] Selector Android mediante Storage Access Framework.
- [x] Metadatos MIME, tamaño, URI, hash y fecha.
- [x] Copia de originales al almacenamiento privado.
- [x] Extracción UTF-8 para TXT, Markdown, CSV, JSON, XML, HTML y YAML.
- [x] Fragmentación con offsets y solapamiento.
- [x] Deduplicación por hash.
- [x] Biblioteca de fuentes y vista de fragmentos.
- [x] Vincular fragmentos a recuerdos como evidencia trazable.
- [ ] PDF/DOCX y otros formatos de documento.
- [ ] OCR on-device.
- [ ] Progreso, cancelación y reintentos visibles.
- [ ] FTS5 y pruebas de consistencia.
- [ ] Validación completa en Galaxy A55.

Salida: cada fragmento rastreable hasta su fuente original y enlazable con conocimiento existente.

## Fase 3: memoria cognitiva
- [x] Tipos de memoria y estados epistémicos.
- [x] Relaciones tipadas y estados de propuesta, confirmación y rechazo.
- [x] Evidencia con vínculo a fuente y localizador de fragmento.
- [x] Revisiones numeradas e intervalos de validez.
- [ ] Conceptos y entidades normalizados.
- [ ] Afirmaciones separadas de recuerdos y evidencia.
- [x] Persistencia de LearningProposal con aceptación, rechazo y corrección revisables.
- [ ] Interfaz de revisión y feedback contextual para propuestas.
- [ ] Restauración de revisiones desde la interfaz.
- [ ] Tiempo válido editable y consultas temporales.

## Fase 4: inferencia local
- [ ] Runtime CPU-only detrás de InferenceEngine.
- [ ] Catálogo e instalación de modelos GGUF.
- [ ] Probar Qwen2.5-3B-Instruct Q4_K_M y comparar alternativas.
- [ ] Medir RAM, latencia, temperatura y batería en A55.
- [ ] Carga bajo demanda, liberación y validación de salidas.

## Fase 5: recuperación híbrida
- [ ] Búsqueda textual con FTS5.
- [ ] Embedding multilingüe local e índice versionado.
- [ ] Búsqueda semántica, relacional y temporal.
- [ ] Contexto acotado y reranking local.
- [ ] Fuentes visibles en cada respuesta.
- [ ] Pruebas contra alucinaciones y contradicciones.

## Fase 6: privacidad y robustez
- [ ] Autorización explícita antes de guardar datos sensibles.
- [ ] Cifrado en reposo con Android Keystore.
- [ ] Exportación y restauración verificables.
- [ ] Eliminación de originales, fragmentos, índices y derivados.
- [ ] Pruebas de interrupción, corrupción y recuperación.

## Fase 7: experiencia cognitiva
- [ ] Explorador de conocimiento.
- [ ] Proyectos, experiencias y línea temporal.
- [ ] Contradicciones y relaciones conflictivas.
- [ ] Patrones cognitivos revisables.
- [ ] Panel de recursos, consumo y salud.

## Prioridad inmediata
1. Conseguir CI verde para la migración 1→4, ingesta e instalación de APK en emulador.
2. Validar la importación y vinculación de evidencia en Galaxy A55.
3. Añadir FTS5 antes de incorporar un modelo generativo.
4. Implementar propuestas de aprendizaje revisables.

No cargar un LLM ni construir un grafo visual complejo antes de garantizar captura, procedencia, integridad, recuperación y corrección.
