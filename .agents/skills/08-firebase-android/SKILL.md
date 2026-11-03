---
name: 08-firebase-android
description: Protege contexto de farmacia y sucursal, frescura de datos, lecturas, escrituras atómicas, idempotencia y errores honestos de Firebase. Úsala en cualquier flujo que lea o escriba Firestore.
---

# Firebase Android — Datos correctos y vigentes

## Propósito

Usar Firebase sin mezclar datos, mostrar información vieja, inventar valores, duplicar operaciones ni guardar cambios a medias.

Esta skill no promete que Firebase nunca falle. Exige que ninguna falla quede oculta, que los datos se mantengan íntegros y que la pantalla solo muestre lo que se ha verificado.

## 1. Contexto de farmacia y sucursal

- La farmacia actual siempre sale de la sesión oficial, nunca de la pantalla.
- Cuando el dato pertenezca a una sucursal, también debe verificarse su sucursal.
- Antes de mostrar o guardar un documento, hay que comprobar a qué farmacia y sucursal pertenece.
- Si el contexto no existe o no coincide, la operación no debe continuar y se explica la causa.
- Al cambiar de farmacia, sucursal, cuenta o pantalla, se cancelan las lecturas que pueden cancelarse y se descartan las respuestas tardías del contexto anterior.
- La aplicación y las reglas del servidor deben impedir el acceso a datos de otra farmacia o de una sucursal no autorizada.
- Cualquier cambio de permisos o reglas se propone al dueño antes de aplicarse.

## 2. Elección de la lectura

- **Escucha en vivo:** cuando la información puede cambiar mientras la persona decide.
- **Recarga:** cuando una actualización breve no cambia la decisión y el flujo permite recargar.
- **Lectura puntual:** para una acción inmediata, un dato inmutable o una consulta que no deja una vista mutable congelada. Antes de guardar, se vuelve a comprobar el estado actual.

Una lectura aislada no puede dejar una pantalla congelada indefinidamente.

Cada lectura tiene un ámbito y un ciclo de vida definidos por la pantalla o flujo que la creó. Al salir o cambiar el contexto, se cancela si es posible y sus respuestas tardías se descartan.

Para evitar lecturas innecesarias:

- pedir solo los datos y campos necesarios;
- filtrar antes de traer los registros;
- pedirla por partes y limitar cuántas filas se traen cuando la lista sea grande;
- mostrar el total o una indicación clara cuando la pantalla solo muestra una parte de los resultados;
- no traer una colección completa para descartar registros dentro de la pantalla;
- no recargar todo cuando solo cambió una lista, un detalle, un resumen o un contador.

## 3. Revisión y guardado

- **Validación y escritura atómica (no releer por separado):** Una lectura seguida de una escritura independiente deja una ventana de carrera. La validación del estado y la escritura deben ejecutarse dentro de la misma transacción atómica (`runTransaction`), con precondición de versión o candado del servidor. No se confía en una lectura previa fuera de la transacción.
- Si una acción cambia varios documentos que deben permanecer juntos, se guardan juntos o ninguno en una sola operación atómica. Si supera los límites atómicos de Firebase (ej. límite de 500 operaciones o servicios externos), se detiene la ejecución insegura inmediatamente, se explica la limitación técnica y se implementa una estrategia verificable de consistencia (ej. bitácora idempotente por fases con reconciliación) antes de continuar.
- `FieldValue.serverTimestamp()` solo se usa en campos de primer nivel o submapos directos. Nunca se coloca dentro de arreglos ni de `arrayUnion()`; en listas se usa una fecha real válida.
- Cuando una operación agrega, reduce, mueve o ajusta stock o lotes, se marca la actividad del producto mediante `ActividadProductoHelper` dentro del flujo común de escritura y de forma atómica. Ningún flujo de inventario puede omitir esa marca.
- Solo se modifican los campos que cambian. El resto se conserva.
- Las pantallas y el estado no acceden a Firebase directamente; usan la parte del proyecto encargada de leer y guardar datos.
- No se adivinan identificadores, rutas, campos ni valores. Primero se comprueba la información real.

## 4. Repeticiones y cambios simultáneos (Autoridad: `11-blindaje-concurrencia`)

- La protección contra doble toque, carreras, conflictos entre terminales, idempotencia y reintentos se rige por su skill especializada: **`11-blindaje-concurrencia`**.
- **Persistencia en Firebase:** Cada escritura susceptible de duplicar dinero o stock debe registrar su huella/identificador único. En caso de conflicto de datos en el servidor, no se sobrescribe con datos viejos; se relee en la transacción y se notifica el estado real.

## 5. Verdad de los datos y de los errores

- El éxito se anuncia solo después de que Firebase confirme el guardado.
- Si el guardado falla, la persona permanece en el mismo paso, conserva lo escrito cuando sea seguro y recibe la causa real y el siguiente paso.
- Un error nunca se convierte en lista vacía, cero, estado simulado ni éxito.
- **Errores honestos y comprensibles (no volcado técnico crudo):** La excepción original se registra íntegra en los logs para diagnóstico del desarrollador. A la persona se le muestra un mensaje claro en lenguaje de negocio, 100% fiel a la causa real (ej. "La sesión de caja fue cerrada en otra terminal", "Sin conexión con el servidor") con un siguiente paso visible. Nunca se exponen trazas crudas de código ni se inventan pretextos.
- **Solo tres causas son errores aceptables (R28):** internet caído o sin conexión, sesión cerrada, vencida o revocada, y permiso denegado. Cada una se muestra con su causa real y una salida concreta: revisar la conexión y reintentar cuando vuelva; volver a iniciar sesión conservando lo escrito; pedir el acceso al administrador.
- **Todo lo demás es un defecto, no un mensaje:** datos inválidos que no se validaron antes de enviar, contenido distinto, documento inexistente, estado inesperado, null, conflicto, regla de Firestore o fallo técnico se previenen o se corrigen en la causa raíz con validación antes de enviar, transacción, idempotencia, reconciliación o corrección de reglas/código. Prohibido presentarlos como "ocurrió un error, intenta de nuevo" o usar REINTENTAR como única solución.
- **El reintento solo aplica a las tres causas aceptables:** debe conservar el trabajo, no duplicar la operación y decir qué se está reintentando. Si el reintento no puede resolver la causa, no es un error aceptable: es un defecto que debe corregirse.
- **La causa debe ser real y verificada:** no se disfraza un defecto de "sin conexión" o "permiso denegado". Si la sesión o el permiso deberían ser válidos, es un defecto de configuración y se corrige.
- No se declara falta de conexión antes de que Firebase confirme ese problema.
- La pantalla distingue entre carga, vacío real, error real y datos anteriores que se están actualizando.
- Si un flujo ejecuta varias consultas internas, todas comparten un solo camino de aviso y una sola recuperación: ninguna puede fallar en silencio mientras las demás siguen.
- Las fechas y horas salen de una fuente real. Nunca se estiman, completan con datos falsos ni se escriben como si hubieran ocurrido.
- No se crean datos de prueba, relleno, nombres de ejemplo ni estados decorativos en la aplicación real. Las pruebas automatizadas pueden usar datos aislados que nunca se inyecten en Firestore real.
- Si no existen datos, la pantalla muestra el vacío real.

## 6. Después de guardar

- La acción se bloquea mientras está en proceso.
- Si falla por internet, sesión o permiso denegado (las únicas causas reintentables, R28) y el contexto sigue siendo válido, no se cierra el formulario ni se borra el trabajo de la persona.
- Si tiene éxito, se cierra el contexto consumido, se borra el estado temporal y se muestran los datos nuevos verificados.
- Las listas, contadores, resúmenes y pantallas relacionadas que guardaban la versión anterior se actualizan.
- Al presionar Atrás, la persona no vuelve a un formulario que ya se completó.
- Si otra terminal cambia un dato que vuelve inválido el formulario, el formulario se cierra o se actualiza y la persona recibe una explicación clara.

## 7. Lista para dar por terminado

- [ ] Cada lectura y escritura comprueba la farmacia y, cuando corresponde, la sucursal.
- [ ] No se muestra información de un contexto anterior.
- [ ] Cada lectura tiene un ámbito y un ciclo de vida definidos.
- [ ] Las consultas piden solo lo necesario.
- [ ] La pantalla no queda congelada con datos viejos.
- [ ] Las operaciones con varios datos se guardan completas o no se guardan.
- [ ] Un doble toque, reintento o reconexión no duplica la operación.
- [ ] Dos personas no pueden sobrescribirse sin detectar el conflicto.
- [ ] Los errores muestran la causa real y no parecen éxito o vacío.
- [ ] Solo internet, sesión o permiso denegado llegan como error operativo; cualquier otro fallo está corregido en la raíz o registrado como defecto abierto (R28).
- [ ] Ningún flujo usa "intenta de nuevo" como única solución a un fallo que no sea de esas tres causas.
- [ ] No se inventan datos, fechas, estados ni resultados.
- [ ] Después de guardar, toda la pantalla refleja el estado nuevo.
- [ ] Las pruebas o registros son proporcionales al impacto y demuestran estos puntos.
