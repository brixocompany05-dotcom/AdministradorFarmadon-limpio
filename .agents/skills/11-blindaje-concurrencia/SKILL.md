---
name: 11-blindaje-concurrencia
description: Protege escrituras compartidas contra doble toque, reintento, pantallas viejas y conflictos entre personas o terminales. Úsala en operaciones compartidas o simultáneas.
---

# Blindaje contra concurrencia

## Propósito y Autoridad

Evitar que dos personas, dos terminales, dos toques o un reintento modifiquen un mismo dato y produzcan un resultado imposible.

- **Autoridad temática:** Esta skill es la autoridad del proyecto para transacciones atómicas, control de carreras, precondiciones de versión, resolución de conflictos entre terminales e idempotencia.
- **Frontera con Firebase:** Para acceso a Firestore, contexto de farmacia y sucursal (R1), ciclo de vida de consultas y mapeo de errores, la autoridad es **`08-firebase-android`**.

Esta skill se aplica a operaciones compartidas o críticas. Un cambio local sin datos compartidos se revisa con una lista proporcional.

## La pantalla no es la fuente de verdad

La pantalla, un botón deshabilitado, una variable local o una lectura anterior solo muestran una fotografía temporal. La decisión final se toma contra el estado actual del servidor.

Antes de una escritura importante:

1. se identifica el recurso y su contexto;
2. **lectura y validación atómica en servidor:** la lectura del estado actual, la comprobación de la transición y la escritura se ejecutan dentro de la misma transacción atómica (`runTransaction`) o con precondición de versión en el servidor. Prohibido confiar en una lectura previa independiente fuera de la transacción;
3. se escribe usando el estado verificado en el servidor, no una copia vieja.

## Garantías necesarias

- La revisión y el guardado forman una sola operación atómica en el servidor cuando comparten datos.
- Si cambian varios documentos que deben permanecer juntos, se guardan juntos o ninguno en una sola operación atómica. Si supera los límites atómicos de Firebase, se detiene la ejecución insegura inmediatamente, se explica la limitación técnica al equipo y se implementa una estrategia verificable de consistencia (bitácora idempotente por fases, dos fases o compensación) antes de escribir.
- Solo se modifican los campos que pertenecen a la operación.
- Una escritura que pueda duplicar dinero, stock, documentos o movimientos recibe una identidad única.
- Un reintento después de que se agote el tiempo de espera debe reconocer la misma operación, no crear otra.
- Si otra persona ya cambió el recurso, la operación se rechaza o se fusiona según la regla existente; no se decide con datos viejos.
- Las reglas de farmacia y sucursal se comprueban también en el servidor.

## Casos que deben revisarse

Cuando apliquen, considerar:

- doble toque o doble envío;
- dos personas o dos dispositivos;
- pantalla vieja;
- transición ya realizada por otra terminal;
- tiempo de espera agotado después de que el servidor quizá terminó;
- reconexión y reintento;
- datos eliminados o incompletos;
- operaciones reintentables frente a operaciones ya consumidas.

No se usan esperas, retardos ni botones deshabilitados como sustitutos de la protección de datos.

## Resultado de un conflicto

Después de un conflicto:

1. se rechaza la acción incompatible;
2. se obtiene el estado actual;
3. se actualiza solo lo que cambió;
4. se explica qué ocurrió sin inventar quién lo hizo;
5. se permite continuar únicamente si el estado nuevo lo permite.

Un conflicto no se convierte en un error vacío ni en un éxito.

## Errores comunes

- confiar solo en la pantalla;
- escribir sobre una copia antigua;
- ocultar un conflicto;
- reintentar automáticamente una operación crítica sin identidad;
- usar una espera como protección;
- permitir que el servidor procese dos veces la misma acción sin reconocerla.

## Límite de la skill

Esta skill no crea roles, permisos ni reglas nuevas. Para cambios de seguridad o de negocio se consulta al dueño y se sigue la implementación existente.

## Cierre

Una operación compartida está protegida cuando se puede responder:

- ¿qué pasa si se ejecuta dos veces?
- ¿qué pasa si la pantalla está vieja?
- ¿qué pasa si otra persona actúa primero?
- ¿qué pasa si el servidor terminó pero no respondió?
- ¿qué fuente de verdad decide?
- ¿qué ve la persona si pierde la carrera?
- ¿qué se actualiza después?

Si alguna respuesta no está definida, la operación no se declara terminada.
