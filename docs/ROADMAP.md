# Hoja de ruta

Las fases se validan con pruebas reales en el Galaxy A55. Una pantalla o una clase aislada no significa que una fase esté completa.

## Fase 0: fundación
- [x] Identidad y visión.
- [x] Autonomía asistida y memoria cognitiva.
- [x] Privacidad y evolución reversible.
- [x] Arquitectura local-first.
- [x] Dirección CPU-only.
- [x] Modelo de datos conceptual.
- [ ] Revisar documentos con el usuario.

## Fase 1: Android mínimo
- [x] Scaffold inicial Kotlin + Jetpack Compose añadido en `feature/android-foundation` (compilación pendiente).
- [ ] Build reproducible.
- [ ] Navegación y diseño base.
- [ ] Room y primera migración.
- [ ] Workspace local.
- [ ] Captura manual de texto.
- [ ] Listar, abrir, editar y eliminar.
- [ ] Pruebas de persistencia y migración.\n- [x] Pruebas unitarias iniciales del repositorio y CI para test/build (ejecución pendiente de resultado).

Salida: captura y recuperación textual sin modelo ni Internet.

## Fase 2: fuentes e ingesta
- [ ] Importación mediante Storage Access Framework.
- [ ] Metadatos, hashes y procedencia.
- [ ] Extracción de texto.
- [ ] OCR on-device.
- [ ] Fragmentación con referencias.
- [ ] Errores, cancelación y reintentos.
- [ ] FTS5 y pruebas.

Salida: cada fragmento rastreable hasta su fuente.

## Fase 3: memoria cognitiva
- [ ] Conceptos y entidades.
- [ ] Afirmaciones y evidencia.
- [ ] Relaciones tipadas.
- [ ] Propuestas revisables.
- [ ] Revisiones y temporalidad.
- [ ] Interfaz de revisión y corrección.

Salida: relaciones aceptables, corregibles o rechazables sin perder procedencia.

## Fase 4: inferencia local
- [ ] Runtime CPU-only detrás de InferenceEngine.
- [ ] Catálogo e instalación de GGUF.
- [ ] Probar Qwen2.5-3B-Instruct Q4_K_M.
- [ ] Comparar modelos menores.
- [ ] Medir RAM, latencia, temperatura y batería.
- [ ] Carga bajo demanda y liberación.
- [ ] Validación de salidas.

Salida: inferencia estable en A55 sin dependencia de GPU.

## Fase 5: recuperación híbrida
- [ ] Embedding multilingüe local.
- [ ] Índice vectorial versionado.
- [ ] Búsqueda textual, semántica, relacional y temporal.
- [ ] Contexto acotado.
- [ ] Fuentes visibles.
- [ ] Pruebas contra alucinaciones.

Salida: respuestas que distinguen evidencia, inferencia y ausencia de información.

## Fase 6: privacidad y robustez
- [ ] Autorizaciones sensibles.
- [ ] Cifrado con Android Keystore.
- [ ] Exportación y restauración.
- [ ] Eliminación de datos y derivados.
- [ ] Pruebas de interrupción y corrupción.
- [ ] Revisión de dependencias y permisos.

## Fase 7: experiencia cognitiva
- [ ] Explorador de conocimiento.
- [ ] Proyectos y experiencias.
- [ ] Línea temporal.
- [ ] Contradicciones.
- [ ] Patrones cognitivos revisables.
- [ ] Panel de recursos y salud.

## Prioridad inmediata
No empezar entrenando un modelo ni construyendo un grafo visual complejo. Primero una app Android pequeña y fiable que capture una memoria, la persista con procedencia y permita recuperarla. Todo lo demás depende de ese flujo.
