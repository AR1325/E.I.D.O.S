# EIDOS Android

Primera base funcional de Android. Esta iteración implementa captura, edición, eliminación y búsqueda local de recuerdos con Room. No requiere Internet, cuenta, API ni modelo generativo.

## Requisitos de desarrollo
- Android Studio compatible con Android Gradle Plugin 9.4.0.
- JDK 17.
- Android SDK Platform 37.
- Gradle Wrapper 9.6.0 incluido. No necesitas instalar Gradle globalmente.

## Abrir
Abre la raíz del repositorio en Android Studio y sincroniza Gradle. Si Android Studio ofrece actualizar Gradle o AGP, no aceptes cambios automáticos sin revisar el catálogo de versiones.

## Ejecutar
Selecciona el módulo `app` y ejecútalo en un dispositivo Android o emulador. El manifiesto no declara permiso INTERNET. La base `eidos-memory.db` se almacena en el espacio privado de la aplicación.

Desde una terminal en la raíz del repositorio puedes compilar con:

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

En Windows usa `gradlew.bat` con los mismos argumentos.

## Primera entrega
- Captura de recuerdos con título y contenido.
- Edición y eliminación.
- Búsqueda textual por título y contenido.
- Orden por última actualización.
- Tema oscuro neutral.
- Persistencia local con Room.

## Limitaciones conocidas
- No hay todavía exportación ni restauración.
- No se ha integrado inferencia ni embeddings.
- No se ha implementado todavía la política de memoria completa ni borrado criptográfico.
- El esquema Room está en versión inicial y necesitará migraciones antes de distribuir datos de producción.
- Este scaffold aún debe compilarse y probarse en un entorno Android real.

## Verificación
La CI ejecuta pruebas unitarias del repositorio y genera un APK debug en cada PR hacia `main` y en pushes a ramas `feature/**`. El workflow utiliza el Gradle Wrapper y, cuando termina correctamente, publica `eidos-debug-apk` durante 14 días. Esto no sustituye las pruebas en el Galaxy A55.

Antes de declarar la fase completa:
1. Sincronizar Gradle.
2. Ejecutar `test` y `assembleDebug`.
3. Instalar en el Galaxy A55.
4. Crear, editar, buscar y borrar recuerdos.
5. Forzar cierre y verificar persistencia al reabrir.
