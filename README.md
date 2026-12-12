# EIDOS

**Engine for Insight, Discovery, Organization and Synthesis**

> Una mente para construir significado. No recordar por recordar: comprender lo que permanece.

EIDOS es un sistema personal de memoria y conocimiento. Captura, organiza, relaciona, recupera e interpreta información a lo largo del tiempo. No es un chatbot con una base de datos: construye una representación contextual, trazable y evolutiva del conocimiento, las experiencias, los proyectos y los patrones de pensamiento que el usuario decide compartir.

## Principios
- Local-first y offline: el funcionamiento esencial no depende de servicios remotos.
- Memoria cognitiva: conserva contexto, relaciones, evidencia, temporalidad y procedencia.
- Autonomía asistida: el sistema propone; el usuario acepta, corrige o rechaza.
- Trazabilidad: las interpretaciones se vinculan a sus fuentes.
- Evolución reversible: las correcciones crean revisiones.
- Privacidad por diseño: los datos sensibles requieren autorización explícita.
- Independencia del modelo: la memoria no pertenece al LLM; los modelos son motores sustituibles.

## Dispositivo objetivo
Samsung Galaxy A55, 8 GB RAM, Android. La experiencia debe priorizar fluidez, consumo contenido y funcionamiento sin conexión.

### Inferencia local
- Runtime candidato: llama.cpp.
- Formato: GGUF.
- Modelo de referencia: Qwen2.5-3B-Instruct.
- Cuantización inicial: Q4_K_M.
- Ejecución: CPU-only, sin depender de GPU.
- Carga bajo demanda y liberación de memoria.

Esta configuración es un objetivo experimental. La compatibilidad y el rendimiento deben medirse en el A55 real.

## Arquitectura
Captura → ingesta → memoria → relaciones → cognición → recuperación → experiencia.

SQLite/Room será la fuente de verdad inicial; FTS5 cubrirá búsqueda textual. El grafo se representará mediante tablas relacionales tipadas. Los archivos originales vivirán en almacenamiento privado, fuera de grandes BLOBs de la base de datos.

## Aplicación Android
- [Guía de desarrollo y ejecución](README-ANDROID.md)
- [Estado de implementación](docs/IMPLEMENTATION_STATUS.md)
- [Hoja de ruta](docs/ROADMAP.md)

La primera alpha Android ya contiene captura textual, búsqueda local, clasificación epistémica, historial de revisiones y relaciones tipadas. La base sigue en una rama de revisión y aún necesita CI completa y pruebas en el Galaxy A55.

## Documentación
- [Visión](docs/VISION.md)
- [Arquitectura](docs/ARCHITECTURE.md)
- [Modelo cognitivo](docs/COGNITIVE_MODEL.md)
- [Modelo de datos](docs/DATA_MODEL.md)
- [Política de memoria](docs/MEMORY_POLICY.md)
- [Motor de IA local](docs/AI_ENGINE.md)
- [Seguridad](docs/SECURITY.md)
- [Hoja de ruta](docs/ROADMAP.md)
- [Registro de decisiones](docs/DECISIONS.md)
- [Benchmark en Galaxy A55](docs/DEVICE_BENCHMARK.md)

## Estado
Fase de implementación Android temprana. El código presente, las pruebas automatizadas y la validación en dispositivo se reportan por separado; no se declara una fase completa hasta que sus comprobaciones estén verdes.

## Licencia
Pendiente de decisión. No se asume ninguna licencia ni permiso de redistribución.
