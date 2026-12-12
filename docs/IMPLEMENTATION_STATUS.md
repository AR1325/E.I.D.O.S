# Estado de implementación

## Iteración Android Foundation

**Rama:** `feature/android-foundation`  
**Estado:** scaffold de código creado; wrapper y CI configurados. La validación final del commit actual está pendiente y todavía no hay prueba en dispositivo.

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
- Kotlin 2.5.0.
- KSP 2.3.15.
- Compose BOM 2026.12.00.
- Room 2.8.5.
- JDK 17 y Android SDK 37.

Las versiones se fijaron consultando las tablas oficiales de compatibilidad y versiones disponibles al crear esta iteración. Deben sincronizarse y compilarse en Android Studio antes de considerarse validadas.

### Verificación añadida
- Pruebas unitarias del repositorio para creación y actualización de recuerdos.
- Gradle Wrapper oficial 9.6.0 (scripts Unix/Windows y JAR).
- GitHub Actions para ejecutar pruebas y `assembleDebug` mediante `./gradlew` en cada PR hacia `main` y pushes a ramas `feature/**`; publica el APK debug como artefacto.

### Pendiente antes de cerrar esta iteración
1. Confirmar que la CI del commit actual termina correctamente y que publica el APK debug.
2. Instalar el APK en Galaxy A55.
3. Probar captura, edición, búsqueda, borrado y persistencia tras forzar cierre.
4. Añadir pruebas de Room y migración inicial.
5. Revisar accesibilidad, teclado, insets y estados vacíos.

### Limitaciones conocidas
- No hay inferencia, embeddings ni OCR.
- No hay importación de archivos.
- No hay exportación/restauración.
- No se ha implementado todavía el modelo de memoria completo, la temporalidad bitemporal ni las propuestas de aprendizaje.
- La búsqueda actual usa LIKE y es una base temporal; FTS5 se incorporará en la siguiente iteración de persistencia.

No declarar esta fase completa hasta superar las pruebas en dispositivo.
