# Hoja de ruta

Las fases se validan con pruebas reales en el Galaxy A55. Una pantalla o una clase aislada no significa que una fase esté completa. Las casillas de implementación distinguen código presente de validación en dispositivo.

## Fase 0: fundación
- [x] Identidad y visión.
- [x] Autonomía asistida y memoria cognitiva.
- [x] Privacidad y evolución reversible definidas.
- [x] Arquitectura local-first.
- [x] Dirección CPU-only.
- [x] Modelo de datos conceptual y decisiones principales.

Salida: criterios de diseño y límites acordados.

## Fase 1: Android mínimo
- [x] Scaffold Kotlin + Jetpack Compose.
- [x] Gradle Wrapper y build reproducible.
- [x] Interfaz base oscura y captura manual.
- [x] Room/SQLite y workspace predeterminado.
- [x] Listar, abrir, editar, buscar y eliminar recuerdos.
- [x] Pruebas unitarias de repositorio.
- [x] Prueba instrumentada de migración 1→2 implementada.
- [ ] CI verde que incluya migración instrumentada.
- [ ] Validación funcional en Galaxy A55.

Salida: captura y recuperación textual sin modelo ni Internet.

## Fase 2: fuentes e ingesta
- [ ] Selector de documentos mediante Storage Access Framework.
- [x] Esquema de metadatos de fuente (tipo, MIME, tamaño, URI, hash y fecha).
- [ ] Copia controlada de originales al almacenamiento privado.
- [ ] Extracción de texto.
- [ ] OCR on-device.
- [ ] Fragmentación con referencias a la fuente.
- [ ] Errores, cancelación, progreso y reintentos.
- [ ] FTS5 y pruebas de consistencia.

Salida: cada fragmento rastreable hasta su fuente original.

## Fase 3: memoria cognitiva
- [x] Tipos de memoria y estados epistémicos.
- [x] Relaciones tipadas y estados de propuesta, confirmación y rechazo.
- [x] Entidades de evidencia y procedencia.
- [x] Revisiones numeradas e historial consultable.
- [x] Cierre transaccional del período de validez al editar.
- [x] Validación de recuerdos y fuentes vinculados a relaciones/evidencia.
- [ ] Conceptos y entidades normalizados.
- [ ] Afirmaciones separadas de recuerdos y evidencia.
- [ ] LearningProposal y feedback persistente.
- [ ] Restauración de revisiones desde la interfaz.
- [ ] UI para adjuntar fuentes y evidencia.
- [ ] Tiempo válido editable por el usuario y consultas temporales.

Salida: conocimiento trazable y corregible, con propuestas revisables y sin mutaciones silenciosas.

## Fase 4: inferencia local
- [ ] Runtime CPU-only detrás de InferenceEngine.
- [ ] Catálogo e instalación de modelos GGUF.
- [ ] Probar Qwen2.5-3B-Instruct Q4_K_M.
- [ ] Comparar modelos menores por licencia, calidad y rendimiento.
- [ ] Medir RAM, latencia, temperatura y batería en A55.
- [ ] Carga bajo demanda y liberación.
- [ ] Validación de salidas estructuradas y fidelidad a fuentes.

Salida: inferencia estable en A55 sin dependencia de GPU.

## Fase 5: recuperación híbrida
- [ ] Búsqueda textual con FTS5.
- [ ] Embedding multilingüe local.
- [ ] Índice vectorial versionado.
- [ ] Búsqueda semántica, relacional y temporal.
- [ ] Contexto acotado y reranking local.
- [ ] Fuentes visibles en cada respuesta.
- [ ] Pruebas contra alucinaciones y contradicciones.

Salida: respuestas que distinguen evidencia, inferencia y ausencia de información.

## Fase 6: privacidad y robustez
- [ ] Autorización explícita antes de guardar datos sensibles.
- [ ] Cifrado en reposo con Android Keystore.
- [ ] Exportación y restauración verificables.
- [ ] Eliminación de originales, fragmentos, índices y derivados.
- [ ] Pruebas de interrupción, corrupción y recuperación.
- [ ] Revisión de dependencias, permisos y superficie de ataque.

## Fase 7: experiencia cognitiva
- [ ] Explorador de conocimiento.
- [ ] Proyectos y experiencias.
- [ ] Línea temporal.
- [ ] Contradicciones y relaciones conflictivas.
- [ ] Patrones cognitivos revisables.
- [ ] Panel de recursos, consumo y salud del sistema.

## Prioridad inmediata
1. Conseguir CI verde con pruebas unitarias y migración instrumentada.
2. Instalar el APK y validar el flujo completo en el Galaxy A55.
3. Completar la ingesta real de fuentes y la UI de evidencia.
4. Incorporar FTS5 antes de añadir un modelo generativo.
5. Implementar propuestas de aprendizaje persistentes y revisables.

No cargar un LLM ni construir un grafo visual complejo antes de garantizar captura, procedencia, integridad, recuperación y corrección.
