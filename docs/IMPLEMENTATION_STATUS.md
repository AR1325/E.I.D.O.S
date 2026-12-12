# Estado de implementación

## Android Foundation + Cognitive Memory Core

**Rama:** `feature/android-foundation`  
**Versión preparada:** `0.3.0-alpha03`  
**Estado:** memoria v2, historial y relaciones tipadas implementados. El siguiente commit incluye selector de estado epistémico y corrección del entorno del emulador. Aún debe superar CI completa y prueba en Galaxy A55.

### Implementado
- Kotlin, Jetpack Compose y Material 3.
- Room/SQLite como persistencia local.
- Gradle Wrapper oficial 9.6.0, scripts Unix/Windows y JAR.
- Workflow CI con pruebas unitarias, APK debug y prueba instrumentada de migración.
- Memorias con UUID estable y clave interna compatible con registros existentes.
- Tipos: note, idea, experience, decision, observation, knowledge, project_context y preference.
- Estados: asserted, observed, inferred, verified, hypothesis, disputed y retracted.
- Selector de tipo y estado epistémico en el editor.
- Temporalidad registrada: recordedAt, validFrom y validTo.
- Procedencia mediante workspace y source.
- Confianza de interpretación separada del estado epistémico.
- Revisiones numeradas que conservan snapshots en cada creación y edición.
- Diálogo de historial con versiones, fecha y motivo.
- Relaciones tipadas, consultables y gestionables desde la interfaz.
- Conexiones creadas por el usuario quedan confirmadas; propuestas del sistema requieren revisión.
- Evidencia vinculada a memorias y fuentes, con validación de referencias.
- Borrado físico con cascada de revisiones, relaciones y evidencias.
- Pruebas unitarias para persistencia, revisiones, relaciones y evidencia.

### Migración
La migración Room 1→2 conserva registros anteriores, genera UUIDs y crea una revisión inicial por recuerdo. La prueba instrumentada existe, pero la primera ejecución no llegó a correrla: el emulador murió al arrancar porque el runner usó `-accel off` sin la variable de autorización que exige la versión actual del emulador. El workflow incorpora esa variable para el próximo intento.

### Validación
- El commit `35dd462` superó pruebas unitarias y ensamblado del APK.
- El commit `dfd0c761` también superó compilación, pruebas unitarias y ensamblado.
- La prueba instrumentada de migración no se ejecutó en `dfd0c761` porque el emulador no pudo arrancar; no se cuenta como aprobada ni como fallo de la migración.
- El próximo commit reintenta la prueba con la variable de entorno requerida por TCG.
- Prueba en Galaxy A55 todavía pendiente.

### Toolchain
- Android Gradle Plugin 9.4.0.
- Gradle 9.6.0.
- Kotlin 2.5.0 / KSP 2.3.15.
- Compose BOM 2026.12.00.
- Room 2.8.5.
- JDK 17 / compileSdk 37.2 / minSdk 26.

### Pendiente
1. Obtener CI verde incluyendo migración instrumentada.
2. Instalar en Galaxy A55 y validar captura, edición, búsqueda, historial, conexiones, borrado y persistencia.
3. Crear UI para fuentes y evidencias.
4. Incorporar FTS5 y fragmentación.
5. Implementar exportación/restauración y borrado verificable.
6. Añadir LearningProposal y feedback persistente.
7. Incorporar cifrado de información sensible antes de permitir almacenarla.

### Todavía no implementado
- OCR e importación general de archivos/conversaciones.
- Embeddings y recuperación semántica.
- Motor LLM local.
- LearningProposal y feedback persistente.
- Cifrado de campos sensibles.
- Temporalidad bitemporal completa con cierre automático de intervalos históricos.

No declarar la fase completa hasta superar CI, pruebas de migración y prueba en dispositivo.
