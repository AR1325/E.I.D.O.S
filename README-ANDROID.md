# EIDOS Android

Base Android local de EIDOS. Incluye captura, edición, búsqueda, clasificación epistémica, revisiones históricas y relaciones tipadas entre recuerdos con Room. No requiere Internet, cuenta, API ni modelo generativo.

## Requisitos de desarrollo
- Android Studio compatible con Android Gradle Plugin 9.4.0.
- JDK 17.
- Android SDK Platform 37.2.
- Gradle Wrapper 9.6.0 incluido. No necesitas instalar Gradle globalmente.

## Abrir
Abre la raíz del repositorio en Android Studio y sincroniza Gradle. Si Android Studio ofrece actualizar Gradle o AGP, revisa los cambios antes de aceptarlos.

## Ejecutar
Selecciona el módulo `app` y ejecútalo en un dispositivo Android o emulador. El manifiesto no declara permiso INTERNET. La base `eidos-memory.db` vive en el espacio privado de la aplicación.

Desde una terminal en la raíz del repositorio puedes compilar con:

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

En Windows usa `gradlew.bat` con los mismos argumentos.

## Incluido en esta iteración
- Crear, editar, buscar y eliminar recuerdos.
- Selector de tipo: idea, experiencia, decisión, observación, conocimiento, contexto de proyecto, preferencia y nota.
- Estado epistémico explícito: declarado, observado, inferido, verificado, hipótesis, disputado y retirado.
- Historial de revisiones consultable desde el editor.
- Al editar, la versión anterior cierra su intervalo de validez y la nueva versión comienza uno nuevo en la misma transacción.
- Guardar sin cambios no genera una revisión artificial.
- Relaciones tipadas consultables y gestionables desde la interfaz.
- Relaciones creadas por el usuario confirmadas; propuestas del sistema requieren revisión.
- Entidades locales para fuentes y evidencias, con validación de sus referencias en el repositorio.
- Migración desde el primer esquema, preservando los registros previos.
- Tema oscuro neutral y persistencia local.

## Limitaciones conocidas
- El historial todavía no permite restaurar una revisión desde la interfaz.
- Las entidades de fuente y evidencia aún no cuentan con un flujo completo de importación/creación visible.
- No hay todavía exportación ni restauración.
- No se ha integrado inferencia, embeddings, FTS5 ni OCR.
- No hay cifrado de campos sensibles a nivel de aplicación. No guardar contraseñas ni datos especialmente sensibles en esta alpha.
- La migración Room v1→v2 tiene prueba instrumentada, pendiente de completar CI en emulador.
- La aplicación todavía debe probarse en el Galaxy A55.

## Verificación
La CI ejecuta pruebas unitarias, genera el APK debug y ejecuta la prueba de migración v1→v2 en emulador. El emulador de CI se inicia con TCG cuando no hay aceleración KVM disponible, mediante la variable `ANDROID_I_WANT_MY_TCG=yes`. Cuando el workflow completa con éxito, publica `eidos-debug-apk` durante 14 días.

Antes de declarar la fase completa:
1. Obtener CI verde, incluida la migración.
2. Instalar en el Galaxy A55.
3. Probar captura, edición, clasificación, historial, búsqueda, conexiones y borrado.
4. Forzar cierre y comprobar la persistencia al reabrir.
