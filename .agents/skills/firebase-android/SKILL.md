---
name: firebase-android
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

- Antes de guardar, se vuelve a leer el estado actual y se comprueba que la acción todavía sea válida.
- La revisión y el guardado ocurren juntos. No se permite revisar un dato, dejar pasar tiempo y luego escribir una copia vieja.
- Si una acción cambia varios documentos que deben permanecer juntos, se guardan juntos o ninguno. Si no caben en una única operación atómica, no se ejecuta parcialmente y se consulta al dueño antes de adoptar otra estrategia.
- `FieldValue.serverTimestamp()` solo se usa en campos de primer nivel o submapos directos. Nunca se coloca dentro de arreglos ni de `arrayUnion()`; en listas se usa una fecha real válida.
- Cuando una operación agrega, reduce, mueve o ajusta stock o lotes, se marca la actividad del producto mediante `ActividadProductoHelper` dentro del flujo común de escritura y de forma atómica. Ningún flujo de inventario puede omitir esa marca.
- Solo se modifican los campos que cambian. El resto se conserva.
- Las pantallas y el estado no acceden a Firebase directamente; usan la parte del proyecto encargada de leer y guardar datos.
- No se adivinan identificadores, rutas, campos ni valores. Primero se comprueba la información real.

## 4. Repeticiones y cambios simultáneos

- Cada escritura que pueda duplicar dinero, stock, documentos o movimientos recibe un identificador único.
- Un doble toque, un reintento o una reconexión no pueden crear dos operaciones con la misma identidad lógica. Dos operaciones legítimas y separadas pueden producir datos parecidos.
- Si otra persona o terminal cambió el dato que esta acción necesita, la operación se rechaza o se fusiona únicamente según la regla existente, con un mensaje claro.
- Después de un conflicto, la pantalla se actualiza con el estado real. Nunca se sobrescribe el cambio ajeno con la copia antigua.
- No se usan esperas para fingir que se solucionó un conflicto.

## 5. Verdad de los datos y de los errores

- El éxito se anuncia solo después de que Firebase confirme el guardado.
- Si el guardado falla, la persona permanece en el mismo paso, conserva lo escrito cuando sea seguro y recibe la causa real y el siguiente paso.
- Un error nunca se convierte en lista vacía, cero, estado simulado ni éxito.
- La causa se conserva para el programador y se explica a la persona sin inventar motivos.
- No se declara falta de conexión antes de que Firebase confirme ese problema.
- La pantalla distingue entre carga, vacío real, error real y datos anteriores que se están actualizando.
- Las fechas y horas salen de una fuente real. Nunca se estiman, completan con datos falsos ni se escriben como si hubieran ocurrido.
- No se crean datos de prueba, relleno, nombres de ejemplo ni estados decorativos en la aplicación real. Las pruebas automatizadas pueden usar datos aislados que nunca se inyecten en Firestore real.
- Si no existen datos, la pantalla muestra el vacío real.

## 6. Después de guardar

- La acción se bloquea mientras está en proceso.
- Si falla de forma reintentable y el contexto sigue siendo válido, no se cierra el formulario ni se borra el trabajo de la persona.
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
- [ ] No se inventan datos, fechas, estados ni resultados.
- [ ] Después de guardar, toda la pantalla refleja el estado nuevo.
- [ ] Las pruebas o registros son proporcionales al impacto y demuestran estos puntos.
