# Motor de IA local

## Objetivo
Interpretación y síntesis útiles sin depender de servicios remotos. La memoria y la búsqueda textual funcionan aunque no haya un LLM instalado.

## Dirección acordada
- Dispositivo: Samsung Galaxy A55, 8 GB RAM.
- Ejecución: CPU-only, sin depender de GPU.
- Runtime candidato: llama.cpp.
- Formato: GGUF.
- Modelo de referencia: Qwen2.5-3B-Instruct.
- Cuantización inicial: Q4_K_M.
- Contexto inicial de prueba: 2,048 tokens, ajustable mediante benchmarks.

Es una configuración experimental, no una garantía de compatibilidad o rendimiento. Comparar con modelos de 1.5B–2B y otras opciones cercanas. La elección final depende de pruebas reales.

## Presupuesto
El tamaño del archivo no equivale a RAM total. Medir pesos, KV cache, buffers, runtime, memoria de la app, picos, tiempo de carga, tokens por segundo, temperatura, throttling, batería y estabilidad. No fijar hilos ni contexto definitivo sin pruebas.

## Ciclo de vida
Instalar/importar con consentimiento, verificar integridad, cargar bajo demanda, limitar sesiones, cancelar con seguridad y liberar memoria. Degradar a funciones no generativas bajo presión de memoria. No mantener el modelo residente por defecto.

## Contratos
InferenceEngine: cargar, generar, cancelar, descargar y reportar capacidades.
ModelManager: instalar, verificar, activar y retirar.
InferenceScheduler: limitar concurrencia y respetar recursos.
ModelInfo, InferenceRequest e InferenceResult: contratos neutrales al runtime.

El dominio no depende de llama.cpp ni de clases de un proveedor.

## Tareas
Extracción de entidades y conceptos, clasificación, propuesta de relaciones, resumen y síntesis fundamentada. Lo determinista se resuelve con código normal. Validar salidas estructuradas; una salida inválida nunca se persiste como dato confirmado.

## Embeddings
Separados del LLM generativo. Seleccionar un modelo multilingüe local y medir español e inglés. Registrar versión del modelo con cada vector; reconstruir el índice si cambia.

## Recuperación antes de generación
Recuperar por texto, semántica, grafo y tiempo; fusionar evidencia; construir contexto mínimo; generar; verificar respaldo; mostrar fuentes e incertidumbre. Nunca enviar toda la base de datos al modelo.

## Evaluación
Conjunto local de preguntas en español con respuestas presentes y ausentes. Medir precisión, fidelidad, alucinaciones, extracción, formato, latencia, RAM, temperatura y batería. Comparar en condiciones equivalentes.

## Distribución
Revisar licencias de modelos y dependencias. No subir pesos al repositorio. Informar modelo y origen al usuario.
