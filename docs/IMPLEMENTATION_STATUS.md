# Estado de implementación

## Android Foundation + Cognitive Memory Core

**Rama:** `feature/android-foundation`  
**Versión de app:** `0.2.0-alpha02`  
**Estado:** modelo de memoria v2, historial consultable y API de relaciones/evidencias implementados en código; CI del commit actual en curso. La migración aún requiere prueba instrumentada y el dispositivo real falta.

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
- Diálogo de historial para consultar versiones previas con fecha y motivo.
- Diálogo de conexiones para consultar enlaces, crear relaciones confirmadas por el usuario y revisar propuestas pendientes.
- API de relaciones/evidencias: relaciones creadas por el usuario quedan confirmadas; propuestas del sistema quedan pendientes hasta revisión.
- Validación de existencia de memoria y fuente antes de guardar evidencia.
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
3. Instalar en Galaxy A55 y probar captura, edición, historial, búsqueda, borrado y persistencia tras reinicio.
4. Añadir UI para consultar evidencias y creación de evidencia desde fuentes.
5. Incorporar FTS5, fragmentación, exportación/restauración y propuesta de aprendizaje.

### Todavía no implementado
- OCR, importación general de archivos y procesamiento de conversaciones.
- Embeddings y recuperación semántica.
- Motor LLM local.
- LearningProposal y feedback persistente.
- Cifrado de campos sensibles.
- Temporalidad bitemporal completa con cierre automático de intervalos históricos.

No declarar la fase completa hasta superar CI, pruebas de migración y prueba en dispositivo.
