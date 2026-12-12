# Estado de implementación

## Android Foundation + Cognitive Memory Core

**Rama:** `feature/android-foundation`  
**Versión de app:** `0.2.0-alpha02`  
**Estado:** modelo de memoria v2 implementado en código; CI pendiente para el commit actual y pruebas en dispositivo pendientes.

### Implementado
- Kotlin, Jetpack Compose y Material 3.
- Room/SQLite como persistencia local.
- Gradle Wrapper oficial 9.6.0, scripts Unix/Windows y JAR.
- Workflow CI con pruebas, build debug y subida del APK durante 14 días.
- Memorias con UUID estable y clave interna compatible con registros existentes.
- Tipos de memoria: note, idea, experience, decision, observation, knowledge, project_context y preference.
- Estados epistémicos: asserted, observed, inferred, verified, hypothesis, disputed y retracted.
- Temporalidad registrada: recordedAt, validFrom y validTo.
- Procedencia mediante workspace y source.
- Confianza de interpretación separada del estado epistémico.
- Revisiones numeradas que conservan snapshots en cada creación y edición.
- Relaciones tipadas con estados de aprobación.
- Evidencia vinculada a memorias y fuentes.
- Borrado físico con cascada de revisiones, relaciones y evidencias.
- Selector de tipo en el editor.
- Pruebas unitarias de creación, normalización, tipos, historial, búsqueda y borrado.

### Migración
La migración Room 1→2 reconstruye la tabla de recuerdos conservando los registros previos, genera UUIDs y crea una revisión inicial por recuerdo. La base nueva crea el workspace personal por defecto.

### Toolchain
- Android Gradle Plugin 9.4.0.
- Gradle 9.6.0.
- Kotlin 2.5.0 / KSP 2.3.15.
- Compose BOM 2026.12.00.
- Room 2.8.5.
- JDK 17 / compileSdk 37.2 / minSdk 26.

### Pendiente de validación
1. Confirmar CI verde para el commit que añade Room v2 y la migración.
2. Añadir pruebas instrumentadas de migración con una base v1 real.
3. Instalar en Galaxy A55 y probar captura, edición, historial, búsqueda, borrado y persistencia tras reinicio.
4. Añadir UI para consultar el historial y revisar relaciones/evidencias.
5. Incorporar FTS5, fragmentación, exportación/restauración y propuesta de aprendizaje.

### Todavía no implementado
- OCR, importación general de archivos y procesamiento de conversaciones.
- Embeddings y recuperación semántica.
- Motor LLM local.
- LearningProposal y feedback persistente.
- Cifrado de campos sensibles.
- Temporalidad bitemporal completa con cierre automático de intervalos históricos.

No declarar la fase completa hasta superar CI, pruebas de migración y prueba en dispositivo.
