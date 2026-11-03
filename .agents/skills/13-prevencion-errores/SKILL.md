---
name: 13-prevencion-errores
description: Diseña flujos que previenen errores, guían a la persona y dejan recuperación clara. Úsala cuando una acción pueda duplicarse, perder trabajo, producir una decisión equivocada o dejar estados confusos.
---

# PREVENCIÓN DE ERRORES Y GUÍA DEL SISTEMA

## Propósito

Cuando el sistema puede anticipar un error importante, debe ayudar antes de la decisión. Los únicos errores inevitables son internet, sesión o permiso denegado; se comunican de forma honesta.

## Los únicos tres errores aceptables (R28)

A la persona solo pueden llegar como error operativo estas tres causas reales:

1. **Internet caído o sin conexión:** se conserva el trabajo y se reintenta cuando la conexión vuelva.
2. **Sesión cerrada, vencida o revocada:** se conserva el trabajo y se pide volver a iniciar sesión.
3. **Permiso denegado:** se explica qué acceso falta y a quién pedirlo.

Cualquier otro fallo —datos inválidos que no se detectaron antes de enviar, contenido distinto, documento inexistente, estado inesperado, null, conflicto, regla del servidor o error técnico— es un **defecto del sistema**. No se acepta como flujo normal ni se tapa con un mensaje genérico de "intenta de nuevo". Se corrige en la causa raíz: se valida antes de enviar, se hace la operación atómica e idempotente, se reconcilia el estado o se corrige el código o la regla que lo produjo.

La causa debe ser real y verificada: no se disfraza un defecto de "sin conexión" o "permiso denegado". Si la sesión o el permiso deberían ser válidos, es un defecto de configuración y se corrige.

Un botón "REINTENTAR" solo es válido para las tres causas aceptables; debe conservar lo escrito, no duplicar la operación y explicar qué se está reintentando. Si el reintento no puede resolver el problema, no es una solución: es un defecto pendiente.

## Confirmación solo en acciones destructivas

No interrumpir una tarea normal con *"¿Estás seguro?"*. Pedir confirmación únicamente al anular ventas, revertir dinero, eliminar registros o descartar un formulario donde la persona ya escribió datos.

## Antes del error

Para cada acción identificar:

- qué condición vuelve peligrosa o inválida la decisión;
- qué información ya conoce el sistema para detectarla;
- qué puede mostrar antes de confirmar;
- qué dato o paso puede eliminarse porque es repetido;
- cómo se evita que una repetición ejecute dos veces la misma consecuencia.

Prevenir no significa añadir bloqueos por miedo. Significa poner la información correcta
en el momento correcto y reservar las interrupciones para consecuencias realmente importantes.

## Flujo guiado

La persona debe saber:

1. qué está haciendo;
2. qué necesita completar;
3. qué va a cambiar;
4. cómo confirmar;
5. cómo cancelar o volver;
6. qué ocurrió después.

El sistema debe conservar lo que ya se escribió cuando un paso posterior falla, siempre que
conservarlo no genere una operación incompleta. Si el conjunto debe ser indivisible, no
mostrar éxito ni dejar una mitad presentada como terminada.

## Estados y retroalimentación

Diseñar estados reales de carga, validación, guardado, éxito, error, cancelación y salida.
Mientras una acción está en vuelo, evitar duplicados y devolver el control en todos los
caminos: éxito, error, cancelación, cierre e interrupción.

Los mensajes deben decir qué pasó y cuál es el siguiente paso. Nunca ocultar el motivo con
un texto genérico ni convertir incertidumbre en confirmación.

### Regla de bloqueo y éxito visible

Si la acción queda invalidada por una regla de negocio o un conflicto real (duplicado, estado no permitido, falta crítica o condición de carrera), la persona debe verlo en la interfaz exactamente en el campo, panel o botón afectado. El bloqueo visual debe ser claro, concreto y profesional, no un registro técnico ni un mensaje silencioso.

Cuando la operación se completa, la pantalla debe reflejar ese éxito de forma visible y honesta: mensaje breve, aviso en pantalla, estado actualizado o confirmación clara. No se puede anunciar un éxito solo porque el código ejecutó una línea; debe existir resultado visible para la persona.

### Regla de captura de errores

El bloque que captura una falla debe registrar la causa para el programador y entregar un resultado honesto al flujo de la aplicación. No se usa para ocultar un problema, inventar un motivo ni convertir una operación fallida en un falso éxito. La persona recibe la explicación y el siguiente paso; el programador conserva la causa técnica. Si la causa no es internet, sesión o permiso denegado, el trabajo no termina en ese mensaje: se registra como defecto y se corrige en la raíz (R28).

## Datos y decisiones

Los números, fechas, límites, disponibilidad y consecuencias deben venir de fuentes
verificadas. La persona elige o confirma; no debería hacer cálculos que el sistema puede
hacer. Si una decisión depende de un dato que puede cambiar, verificarlo justo antes de
aplicarla.

## Después

Una acción no termina con un cartel. Confirmar qué quedó actualizado, quién debe verlo,
qué nueva acción se habilita, qué rastro queda y qué verá la persona al volver más tarde.
No crear tareas, alertas o pendientes si la acción física que las justificaría nunca
ocurrió.

## Criterio de cierre

El mejor flujo es aquel donde la persona entiende más, recuerda menos, se equivoca menos y
puede recuperarse sin perder trabajo. Si para proteger una acción se añadieron pasos que no
reducen un riesgo real, simplificarla.
