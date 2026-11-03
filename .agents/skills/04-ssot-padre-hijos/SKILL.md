---
name: 04-ssot-padre-hijos
description: Dueña de R25 — Modelo Padre-Hijos para escrituras multirrama: Clase Padre de Contratos, transacción atómica y cero huérfanos. Úsala al crear, modificar o refactorizar operaciones que tocan 2 o más colecciones o ramas.
---

# SKILL — PADRE-HIJOS (R25)

## Reglas obligatorias

1. **Una sola fuente de verdad (SSOT):** cada regla, dato y comportamiento compartido debe tener un único responsable. Prohibido duplicar lógica o mantener fuentes independientes que puedan contradecirse.

2. **Modelo Padre-Hijos:** cuando una operación afecte a varias entidades o ramas relacionadas, un modelo padre canónico e inmutable debe definir los datos y generar determinísticamente sus representaciones hijas. Todos los consumidores deben respetar esa fuente.

3. **Cero Huérfanos (R25):** toda escritura multirrama relacionada debe pasar por una única puerta canónica y utilizar garantías de atomicidad apropiadas en Firebase (`runTransaction` o `writeBatch`). Si la atomicidad no es posible, debe existir recuperación verificable.

4. **UDF en la UI:** la pantalla observa el estado autorizado y emite acciones; los datos derivados se calculan desde su fuente, sin copias locales paralelas. La dueña del **estado derivado y UDF** (contadores, filtros, proyecciones) es [`15-ssot-derived-state-udf`](../15-ssot-derived-state-udf/SKILL.md).

5. **Checklist de escritura multirrama (Padre de Contratos):**
   - [ ] ¿Hay una sola clase Padre que genera los mapas de todas las ramas?
   - [ ] ¿Los campos compartidos (moneda, país, titular, fechas, RUC, totales) salen de la misma variable del Padre?
   - [ ] ¿Las escrituras van empaquetadas en una sola transacción atómica (`runTransaction` / `writeBatch`)?
   - [ ] ¿Es imposible que una rama hermana quede con un valor distinto al de otra?
   - [ ] ¿Cada escritura multirrama controlada tiene los parámetros del Padre congelados antes de generar los hijos (`ParametrosPadre` ➔ `PaqueteContrato`)?

6. **Propagación de cambios:** al modificar una regla o modelo compartido, todos sus consumidores deben utilizar la versión actualizada. Identifica dependencias, elimina implementaciones obsoletas y verifica los resultados.

7. **Responsabilidades separadas:** ningún componente debe convertirse en una clase gigante. Separa interfaz, reglas de negocio y persistencia sin crear capas innecesarias.

## Aplicación y aceptación

Aplica esta Skill obligatoriamente al módulo solicitado, sin refactorizar otros módulos sin autorización. Verifica mediante código y pruebas que exista una única fuente por concepto, que los consumidores sean coherentes y que no haya escrituras contradictorias ni inconsistencias silenciosas.

**Principio innegociable: un origen autoritativo, hijos coherentes, cambios propagados y cero duplicaciones contradictorias.**
