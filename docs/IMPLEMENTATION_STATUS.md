# Estado de implementación

## Iteración Android Foundation

**Rama:** `feature/android-foundation`  
**Estado:** scaffold de código creado; aún no compilado ni probado en dispositivo.

### Incluido
- Proyecto Gradle Kotlin DSL con catálogo central de versiones.
- Android app module con Kotlin, Jetpack Compose y Material 3.
- Persistencia local Room/SQLite.
- Entidad inicial `MemoryEntity`, DAO y repositorio.
- Pantalla inicial EIDOS en tema oscuro neutral.
- Crear, editar, eliminar y buscar recuerdos localmente.
- Manifiesto sin permiso INTERNET y con backups automáticos desactivados.

### Versiones de herramientas fijadas
- Android Gradle Plugin 9.4.0.
- Gradle 9.6.0.
- Kotlin 2.4.21.
- KSP 2.3.15.
- Compose BOM 2026.12.00.
- Room 2.8.5.
- JDK 17 y Android SDK 37.

Las versiones se fijaron consultando las tablas oficiales de compatibilidad y versiones disponibles al crear esta iteración. Deben sincronizarse y compilarse en Android Studio antes de considerarse validadas.

### Verificación añadida
- Pruebas unitarias del repositorio para creación y actualización de recuerdos.
- GitHub Actions para ejecutar `:app:testDebugUnitTest` y `:app:assembleDebug` en cada PR hacia `main` y pushes a ramas `feature/**`.

### Pendiente antes de cerrar esta iteración
1. Generar y añadir Gradle Wrapper completo (scripts y JAR).
2. Confirmar que la CI termina correctamente y corregir incompatibilidades detectadas.
3. Instalar en Galaxy A55.
4. Probar captura, edición, búsqueda, borrado y persistencia tras forzar cierre.
5. Añadir pruebas de Room y migración inicial.
6. Revisar accesibilidad, teclado, insets y estados vacíos.

### Limitaciones conocidas
- No hay inferencia, embeddings ni OCR.
- No hay importación de archivos.
- No hay exportación/restauración.
- No se ha implementado todavía el modelo de memoria completo, la temporalidad bitemporal ni las propuestas de aprendizaje.
- La búsqueda actual usa LIKE y es una base temporal; FTS5 se incorporará en la siguiente iteración de persistencia.

No declarar esta fase completa hasta superar las pruebas en dispositivo.
