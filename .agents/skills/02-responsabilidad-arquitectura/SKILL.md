---
name: 02-responsabilidad-arquitectura
description: Mantiene responsabilidades claras entre interfaz, estado, lógica y datos, sin fragmentación artificial ni arquitectura hipotética. Úsala en arquitectura o refactor.
---

# 02 — Responsabilidad y arquitectura

## Objetivo

Mantener el código fácil de leer y de cambiar, con una responsabilidad clara por pieza y sin crear estructura por intuición.

## Regla práctica

- La interfaz muestra el estado y captura acciones.
- El estado y la lógica coordinan las reglas de la tarea.
- La capa de datos lee y guarda información.
- Firebase, autenticación y persistencia no se llaman directamente desde una pantalla.
- Una pieza no acumula interfaz, reglas, navegación, acceso a datos y manejo de errores sin una razón clara.
- Las carpetas `ui/`, `logica/` y `datos/` son una guía cuando el módulo las necesita; no son una obligación artificial.

## Antes de agregar o mover código

Responder:

1. ¿La responsabilidad pertenece realmente a esta pieza?
2. ¿Ya existe una pieza que debería encargarse de ella?
3. ¿Estoy separando responsabilidades o solo dividiendo código?
4. ¿La separación mejora la comprensión y el mantenimiento?
5. ¿El cambio está dentro del alcance aprobado?

Si una separación no responde a una necesidad real, no se crea.

## Prohibiciones

- No crear una clase o capa para una función hipotética.
- No fragmentar archivos para cumplir un límite de líneas.
- No hacer un refactor general porque el código parece viejo.
- No crear una segunda fuente de verdad.
- No cambiar arquitectura sin un problema real y consumidores revisados.

## Cierre arquitectónico

- [ ] Cada pieza tiene una responsabilidad que se puede explicar en una frase.
- [ ] La interfaz, el estado, la lógica y los datos están separados cuando sus trabajos son distintos.
- [ ] La fuente de verdad de cada dato es una sola.
- [ ] No se añadieron capas, carpetas o abstracciones sin motivo.
- [ ] Los consumidores del cambio fueron revisados.
- [ ] La solución sigue siendo más simple después del cambio.
