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

**Precisión importante:** Qwen2.5-3B tiene 3.09B parámetros totales (2.77B sin embeddings); no es un modelo exacto de 2.5B. Su variante Q4_K_M ocupa aproximadamente 2.1 GB según la ficha oficial. Se usa como candidato cercano, no como selección definitiva. Comparar con modelos de 1.5B–2B y otras opciones de tamaño próximo. La elección final depende de pruebas reales.\n\n**Licencia:** el checkpoint oficial Qwen2.5-3B está bajo Qwen Research License, que limita el uso a investigación o evaluación no comercial. Antes de distribuir EIDOS con ese modelo o habilitar usos comerciales, revisar el acuerdo y obtener otra licencia si corresponde. Como línea base con licencia Apache 2.0, evaluar Qwen2.5-1.5B-Instruct-GGUF Q4_K_M (aprox. 1.12 GB). No tratar la licencia del runtime como si fuera la licencia del modelo.

## Presupuesto
El tamaño del archivo no equivale a RAM total. Medir pesos, KV cache, buffers, runtime, memoria de la app, picos, tiempo de carga, tokens por segundo, temperatura, throttling, batería y estabilidad. No fijar hilos ni contexto definitivo sin pruebas.

## Integración Android\n\nLa documentación oficial de llama.cpp incluye un ejemplo de binding Android en `examples/llama.android`, con lectura de metadatos GGUF y carga desde almacenamiento privado mediante una fachada Kotlin. Es el primer camino de integración que conviene evaluar antes de escribir un puente JNI propio. La configuración de EIDOS deberá mantener desactivado cualquier offload a GPU y validar en el dispositivo qué backend se está utilizando. La ruta NDK/CMake para `arm64-v8a` también está documentada oficialmente.\n\n## Ciclo de vida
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
\n## Fuentes técnicas\n- Modelo y parámetros: https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF\n- Licencia Qwen Research: https://huggingface.co/Qwen/Qwen2.5-3B/blob/main/LICENSE\n- Alternativa Qwen2.5-1.5B GGUF y licencia Apache 2.0: https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF\n- Binding Android de llama.cpp: https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md\n