# Estado de implementación

## Android Foundation + Cognitive Memory Core

**Rama:** `feature/android-foundation`  
**Versión preparada:** `0.3.0-alpha04`  
**Estado:** memoria v2, historial, relaciones tipadas y cierre transaccional de intervalos de validez implementados. La CI completa con prueba instrumentada y la validación en Galaxy A55 siguen pendientes.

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
- Al editar, el intervalo de la revisión anterior se cierra y la nueva versión comienza su validez en la misma transacción.
- Guardados sin cambios no crean revisiones duplicadas.
- Procedencia mediante workspace y source.
- Confianza de interpretación separada del estado epistémico.
- Revisiones numeradas que conservan snapshots en cada creación y edición.
- Diálogo de historial con versiones, fecha y motivo.
- Relaciones tipadas, consultables y gestionables desde la interfaz.
- Conexiones creadas por el usuario quedan confirmadas; propuestas del sistema requieren revisión.
- Evidencia vinculada a memorias y fuentes, con validación de referencias.
- Borrado físico con cascada de revisiones, relaciones y evidencias.
- Pruebas unitarias para persistencia, intervalos temporales, revisiones, relaciones y evidencia.

### Migración
La migración Room 1→2 conserva registros anteriores, genera UUIDs y crea una revisión inicial por recuerdo. La prueba instrumentada existe, pero la primera ejecución no llegó a correrla: el emulador murió al arrancar porque el runner usó `-accel off` sin la variable de autorización que exige la versión actual del emulador. El workflow incorpora esa variable para el próximo intento.

### Validación
- Los commits `35dd462` y `dfd0c761` superaron compilación, pruebas unitarias y ensamblado del APK.
- La prueba instrumentada de migración no se cuenta como aprobada hasta que el runner la ejecute y concluya con éxito.
- La nueva lógica temporal requiere una ejecución de CI posterior a estos cambios.
- Prueba en Galaxy A55 todavía pendiente.

### Toolchain
- Android Gradle Plugin 9.4.0.
- Gradle 9.6.0.
- Kotlin 2.5.0 / KSP 2.3.15.
- Compose BOM 2026.12.00.
- Room 2.8.5.
- JDK 17 / compileSdk 37.2 / minSdk 26.

### Pendiente
1. Obtener CI verde incluyendo migración instrumentada y nuevas pruebas temporales.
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
- Temporalidad bitemporal completa con cierre automático de intervalos históricos y tiempo válido editable por el usuario.

No declarar la fase completa hasta superar CI, pruebas de migración y prueba en dispositivo.
