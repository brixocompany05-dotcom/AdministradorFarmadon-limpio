---
name: 05-estado-post-mutacion
description: Gobierna el ciclo completo de una acción que cambia datos: bloqueo, confirmación, errores, conflicto, cancelación y estado posterior. Úsala en ventas, cobros, inventario, pagos o cualquier mutación.
---

# Estado posterior a la mutación

## Propósito

Gobernar qué ocurre después de que una persona intenta guardar, cobrar, anular, recibir, devolver, editar o cambiar un dato.

La regla central es simple: la pantalla solo puede mostrar un resultado verificado. Una operación no se marca como exitosa ni se limpia como confirmada hasta que el servidor la confirma. Una cancelación o un resultado desconocido siguen su propia clasificación y nunca se muestran como éxito.

## Ciclo de una mutación visible

1. La acción se bloquea inmediatamente para evitar repeticiones.
2. Se ejecuta contra el estado actual.
3. Se clasifica el resultado.
4. Se conserva, invalida o cierra el contexto según esa clasificación.
5. Se actualizan únicamente los datos afectados.
6. Se muestra el estado nuevo.

## Clasificación del resultado

### Éxito confirmado

- Se muestra la confirmación real.
- Se limpia el estado temporal.
- Se cierra o retira el formulario o diálogo consumido.
- Se invalidan las representaciones antiguas.
- Se refrescan las fuentes vivas o recargables necesarias.
- Atrás no vuelve a abrir una operación ya terminada.

### Error reintentable

- Se conserva el contexto y lo escrito cuando sea seguro.
- Se muestra la causa real y el siguiente paso.
- Se permite reintentar solo por internet, sesión o permiso denegado, y si la acción sigue siendo válida (R28).

> **R28:** solo internet caído, sesión cerrada, vencida o revocada, o permiso denegado son errores reintentables. Cualquier otro fallo es un defecto: se corrige en la causa raíz y no se presenta como un "intenta de nuevo".

### Conflicto o contexto obsoleto

- Se cierra o invalida el formulario que apunta a un estado que ya cambió.
- Se actualiza la pantalla con la verdad actual.
- Se explica el cambio sin inventar su causa.

### Error permanente de negocio

- Se mantiene el contexto para que la persona entienda qué corregir.
- Se muestra el motivo concreto.
- Se bloquea la acción inválida en el lugar donde aparece.

> **R28:** un error permanente de negocio no es un fallo técnico ni se reintenta: se explica en el campo o estado que la persona debe corregir. Si el sistema no puede explicarlo, es un defecto.

### Cancelación del usuario

- Se reconoce como cancelación consciente, no como error ni como éxito.
- Se libera el bloqueo de la acción.
- Se conserva o se descarta lo escrito según lo que la persona espera al cancelar.
- Se informa que la operación no se aplicó.

### Resultado desconocido o pendiente

- Se marca como pendiente hasta que el servidor confirme o falle de forma concluyente.
- No se muestra éxito ni se limpia el estado temporal.
- Se ofrece el siguiente paso: reintentar con la misma identidad o consultar el estado real.
- Un reintento tras un tiempo de espera agotado debe reconocer la misma operación, no crear otra.

## Reglas de actualización

- Una mutación exitosa invalida las representaciones anteriores de la entidad modificada.
- No se recarga todo el módulo si solo cambió un detalle, contador, resumen o lista.
- No se conserva un modelo temporal como si fuera la fuente de verdad.
- Una escucha en vivo se cancela cuando su pantalla o contexto deja de necesitarla.
- Una respuesta tardía de un contexto anterior no puede pintar la pantalla nueva.

## Qué no hacer

- No se anuncia éxito antes de la confirmación.
- No se transforma un error en vacío, cero o estado simulado.
- No se deja activo el botón de una operación ya consumida.
- No se conserva un formulario que apunta a un recurso eliminado o incompatible.
- No se reintenta a ciegas una escritura crítica.
- No se usa "intenta de nuevo" como solución a un fallo que no sea de internet, sesión o permiso.
- No se limpian datos escritos cuando el error todavía permite corregirlos.

## Mutaciones automáticas

Una mutación que no tiene interfaz visible no necesita una pantalla ni un historial de navegación, pero sí necesita una fuente de verdad, un resultado verificable, manejo honesto de errores y prevención de duplicados.

## Antes de terminar

- [ ] La acción se bloquea mientras está en proceso.
- [ ] El éxito se confirma antes de mostrarlo.
- [ ] Los errores reintentables conservan el trabajo útil.
- [ ] Solo los tres errores aceptables se presentan como reintentables; el resto está corregido o registrado como defecto (R28).
- [ ] Los conflictos invalidan el contexto que ya no sirve.
- [ ] La cancelación se reconoce como tal y no como error o éxito.
- [ ] Un resultado desconocido queda como pendiente, no como éxito.
- [ ] El éxito limpia el estado temporal.
- [ ] Solo se actualizan los datos afectados.
- [ ] Atrás no reabre una operación consumida.
- [ ] Se prueban también la cancelación, el conflicto y el reintento cuando aplican.
