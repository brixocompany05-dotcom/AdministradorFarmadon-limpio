---
name: 00-ejecucion-autonoma
description: Protocolo maestro de ejecución autónoma para el agente: carga de skills, nivel de riesgo, inspección quirúrgica, Clean Architecture, validación con evidencia y cierre sin pendientes.
---

# 00 — Ejecución autónoma

## Propósito
Coordinar el método de trabajo de principio a fin: entender el objetivo, aplicar el cambio mínimo limpio, verificar con evidencia real y cerrar sin pendientes. Las reglas detalladas de Firebase, concurrencia, UI, prevención y cierre viven en sus propias skills dueñas; esta skill coordina cuándo y cómo aplicarlas.

---

## Paso 0 — Carga de skills (obligatorio antes de tocar código)
1. Identificar el tipo de tarea y las capas que toca.
2. Leer `AGENTS.md` (§2, Mapa de activación) y cargar las skills dueñas aplicables.
3. Trabajar con las reglas cargadas, nunca de memoria.

---

## 1. Flujo proporcional al riesgo

| Nivel | Alcance | Ciclo obligatorio |
| :--- | :--- | :--- |
| **Bajo** | Ajustes visuales, textos, estilos o layout menor | Comprender ➔ cambio mínimo ➔ verificar en pantalla y compilar ➔ cerrar. |
| **Medio** | Estados de UI, filtros, navegación o flujos locales sin dinero ni stock | Inspeccionar flujo y consumidores ➔ cambio mínimo en Clean Architecture ➔ probar flujo completo y bordes + compilar ➔ cerrar. |
| **Crítico** | Datos, dinero, inventario, permisos, sucursales o concurrencia | Inspeccionar contratos (R25) ➔ planificar ➔ implementar en 3 capas ➔ validar estados y persistencia ➔ revisión adversarial (2 actores, sin red, reintentos) ➔ pruebas unitarias/compilación ➔ verificar en pantalla/BD ➔ cerrar con evidencia. |

---

## 2. Inspección quirúrgica y consultas (R24 · `02-inspeccion-quirurgica`)
- **Resolver en el código antes de preguntar:** Buscar la respuesta en el archivo objetivo, modelos, estado, persistencia y skills antes de consultar al dueño.
- **Cómo revisar consumidores sin violar R24:** Usar únicamente búsqueda dirigida por símbolo o referencia (`grep`/usos) sobre el dato o método modificado. Prohibido listar carpetas ajenas o explorar módulos fuera del alcance.
- **Cero invenciones:** No inventar nombres de archivos, campos, métodos ni reglas. Comprobar todo en el código real.

---

## 3. Reglas de ejecución
- **Clean Architecture (R5):** Respetar siempre las 3 capas: `ui/` (desacoplada de Firebase, dividida en `ui/componentes/`), `logica/` (validaciones puras y UDF) y `datos/` (puerta canónica R5.1 y DataSources). Prohibido crear monolitos.
- **Cambio mínimo:** Reutilizar lo existente, evitar refactors oportunistas y no ampliar el alcance sin permiso. *(Precargar un dato real ya confirmado según R33 no es inventar datos).*
- **Skills obligatorias en cambios críticos:** Todo cambio que toque datos, dinero, stock, usuarios o sucursales debe aplicar `08-firebase-android`, `09-blindaje-concurrencia`, `10-estado-post-mutacion` y `14-ahorro-trabajo-usuario`.
- **Respeto a trabajo ajeno (R27 · `17-no-pisar-trabajo-ajeno`):** Si un error bloquea la tarea y vive en código de otro dueño, detenerse y reportarlo. Si es una mejora independiente, anotarla sin mezclarla.
- **Límites del servidor:** Prohibido modificar reglas del servidor, permisos o planes sin aprobación expresa.

---

## 4. Cuándo detenerse y consultar
Detenerse solo si ocurre alguna de estas condiciones:
- Decisión de negocio genuinamente ambigua o con dos caminos válidos de consecuencias materiales distintas.
- Falta una regla, monto, firma o caso límite aprobado.
- Continuar arriesga pérdida, duplicación o corrupción de datos.
- Contradicción directa entre instrucciones del proyecto sin prioridad clara.

Al consultar, indicar en corto: **qué se comprobó**, **qué falta** y **qué decisión exacta se necesita**.

---

## 5. Validación, pruebas y evidencia
- **Revisión adversarial (niveles Medio y Crítico):** Antes de cerrar, comprobar: qué se hizo de más, qué borde faltó, si un dato puede duplicarse/perderse/quedar viejo, qué ve la persona si falla/cancela/repite y si dos terminales pueden chocar sobre el mismo recurso.
- **Desbloqueo con datos de prueba:** Si la verificación está bloqueada por falta de datos o estado cerrado, crear registros temporales solo en entorno de prueba/desarrollo para ejecutar el flujo real (sin inventar reglas de negocio).
- **Honestidad estricta:** Diferenciar claramente código inspeccionado, compilación, prueba ejecutada y persistencia verificada. Compilar no prueba el flujo; nunca afirmar "probado" o "resuelto" sin evidencia real.

---

## 6. Cierre obligatorio sin pendientes (R30 · `18-cierre-cero-pendientes`)
Prohibido cerrar con "Pendiente", "Por hacer", "Falta verificar" o "Siguientes pasos". Todo lo verificable se ejecuta antes de responder; la única excepción válida es un bloqueo ajeno vivo (R27) reportado con evidencia.

Todo cierre incluye estos 6 puntos:
1. **Qué cambió**, punto por punto respecto a lo solicitado.
2. **Por qué fue el cambio mínimo** y suficiente.
3. **Compilación** ejecutada y resultado.
4. **Verificación en pantalla/entorno** y datos de prueba creados o corregidos.
5. **Skills aplicadas** en una línea (ej.: `08-firebase-android + 09-blindaje-concurrencia + 14-ahorro-trabajo-usuario`).
6. **Mejoras UX aplicadas y sugerencias** (solo si tocó pantalla o flujo, respetando R32, R24 y R33).
