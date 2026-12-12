---
name: 16-auditoria-verdad-impacto
description: Protocolo forense obligatorio de auditoría real en código (R20): prohíbe asumir por nombres o compilación, exige pruebas línea por línea, evaluación de valores límite, simulación temporal de dos actores, efecto dominó y reporte con evidencia verificable alineado con 15-comunicacion-socio-producto.
---

# 16 — Auditoría de Verdad e Impacto (R20)

## Regla madre
Compilar no demuestra verdad; el camino feliz no es evidencia. Auditar es demostrar con líneas físicas de código qué ocurre realmente cuando el sistema enfrenta errores, valores límite, interrupciones, cambios de contexto y dos personas operando a la vez. Si no se leyó la línea exacta o no se ejecutó el camino, se declara explícitamente como no verificado.

---

## 1. Estímulos y Frenos Automáticos
Si durante una auditoría o revisión pre-entrega detectas cualquiera de estas señales, DETENTE y corrige el análisis de inmediato:

| Señal / Estímulo detectado | Acción obligatoria |
| :--- | :--- |
| Estás a punto de aprobar algo porque la función se llama `guardarConcurrenciaSegura()` o tiene un comentario que dice "atómico" | **STOP (R20).** Abre la implementación y verifica la línea exacta (`runTransaction`, `operationId`, `version`). Prohibido confiar en nombres o comentarios. |
| Solo verificaste el flujo con datos válidos ("camino feliz") | **ROMPE EL PREDICADO.** Prueba mentalmente o con test unitario: 0, negativos, `null`, `""`, listas vacías, decimales extremos y formatos mezclados. |
| Auditaste un flujo de dinero, stock, caja o pedidos asumiendo un solo usuario con buen internet | **SIMULA DOS ACTORES.** Recorre la línea de tiempo T=0s, T=5s, T=60s, timeout tras escritura, reconexión y cambio de sede. |
| Declaraste "todo bien" sin listar qué partes no pudiste comprobar (ej. solo leíste código, sin ejecutar en dispositivo) | **PROHIBIDO.** La ausencia de evidencia se declara explícitamente en el bloque "Qué no se pudo verificar". |
| Reportaste un hallazgo solo diciendo "hay un bug en el ViewModel" sin ruta, impacto humano ni mecanismo | **COMPLETA LA EVIDENCIA.** Todo hallazgo exige ruta:línea, condición disparadora, esperado vs. observado e impacto real. |
| Te pusiste a refactorizar o editar código durante una tarea que era solo de auditoría | **NO TOQUES CÓDIGO.** Audita, documenta con evidencia y pregunta antes de modificar (salvo que la tarea ya incluya corregir). |

---

## 2. Profundidad Proporcional al Impacto (Alineado con 00)
La auditoría no es burocracia para un ajuste menor; su rigor escala con el riesgo:

| Nivel | Alcance | Qué se audita obligatoriamente |
| :--- | :--- | :--- |
| Bajo | Texto, estilo, layout local sin lógica | Intención visual, ausencia de estados imposibles y compilación. |
| Medio | Filtros, estados UI, navegación local | Trazado completo (`ui/ ➔ logica/`), valores límite, cancelación/Atrás y gate de `07-ssot-derived-state-udf`. |
| Crítico | Datos, dinero, stock, lotes, permisos, sedes o múltiples módulos | Protocolo Forense R20 completo (los 5 cortes + simulación 2 actores + efecto dominó + gates de 06/08/09/10/11). |

---

## 3. Protocolo Forense R20 (Los 5 Cortes Obligatorios)
Al auditar un flujo Medio o Crítico, ejecutar estos 5 cortes en orden, respetando el alcance quirúrgico (`02-inspeccion-quirurgica` · R24):

**Corte 1 — Trazado real y verificación física del mecanismo**
Seguir la cadena real desde el toque en pantalla hasta el servidor (Composable ➔ ViewModel ➔ Validador ➔ Repositorio ➔ Firestore/Consumidores) comprobando en línea exacta:

- ¿La validación y escritura crítica están dentro del mismo `runTransaction` o hay un `.get()` suelto antes de un `.update()`?
- ¿`negocioId` y `sedeId` salen de la sesión oficial o de un parámetro manipulable?
- ¿Se conservan los campos intactos (escritura parcial) y se marca actividad de producto (`ActividadProductoHelper`) si toca stock/lotes?
- ¿Hay valores por defecto inventados, relojes locales en vez de `serverTimestamp()` o errores disfrazados de lista vacía/éxito?

**Corte 2 — Predicados y valores límite**
Auditar toda condición `if`, `when`, filtro o cálculo de negocio contra bordes hostiles:

- **Números y dinero:** 0, negativos (-1), decimales largos (0.3333), redondeos, stock exacto (`stock == cantidad`).
- **Texto y fechas:** `""`, solo espacios `"   "`, `null`, fechas límite (hoy, vencido, fin de mes/año), formatos mezclados.
- **Colecciones:** lista vacía, 1 solo elemento, duplicados exactos, listas grandes (>500 ítems).

**Corte 3 — Simulación temporal de dos actores (Datos compartidos)**
Para ventas, caja, pedidos, recepción, inventario o facturas, trazar la secuencia real entre Terminal A y Terminal B:

- **T = 0s:** Ambos abren el mismo recurso con la misma versión/stock.
- **T = 5s:** Terminal A confirma un cambio (cierra caja, consume stock, aprueba pedido).
- **T = 60s:** Terminal B intenta confirmar sobre su pantalla vieja. ¿El servidor lo rechaza? ¿Qué ve B? ¿Se destruye lo que B escribió?
- **Interrupciones:** Doble toque, timeout justo cuando el servidor sí escribió, reconexión posterior, cambio de sucursal o cierre de app a mitad del flujo.

**Corte 4 — Efecto dominó y consistencia cruzada**
Verificar qué ocurre después del "Éxito":

- ¿Qué otras pantallas, saldos, existencias, kardex, contadores o reportes dependen de este dato?
- ¿Se mantiene la misma regla de negocio en todos los caminos hermanos (F5: ej. crear vs. editar, anular con devolución vs. sin devolución)?
- ¿Queda rastro auditable para mañana y qué pasa si la persona presiona Atrás o vuelve al mismo documento horas después?

**Corte 5 — Modo crítico y simplicidad**
Asumir temporalmente que la solución actual tiene un hueco oculto:

- ¿Hay trabajo manual escondido, controles duplicados o estados intermedios que parpadean o borran texto?
- ¿Existe una alternativa más simple que elimine la causa raíz en vez de parcharla con avisos?

---

## 4. Gates Delegados (Sin Duplicar Criterios)
Durante la auditoría, verificar el cumplimiento de los gates de las skills dueñas aplicables:

- Multirrama atómica y cero huérfanos ➔ Gate de `06-ssot-padre-hijos` (R25).
- Sin estados duplicados ni copias en `remember` ➔ Gate de `07-ssot-derived-state-udf`.
- Aislamiento de sede, caché offline (`Source.SERVER`) y R28 ➔ Gate de `08-firebase-android`.
- `operationId`, `version` y transacciones puras ➔ Gate de `09-blindaje-concurrencia`.
- Bloqueo inmediato, matriz de 6 resultados y backstack (Atrás) ➔ Gate de `10-estado-post-mutacion`.
- Solo 3 errores operativos (R28) y cero alertas fantasma ➔ Gate de `11-prevencion-errores-guia`.
- Fricción mínima y cero duplicación visual ➔ Gate de `14-ahorro-trabajo-usuario` (R33).

---

## 5. Contrato de Evidencia y Salida (Alineado con 15 y 18)

### A. Los 4 datos forenses obligatorios en toda auditoría
Ningún punto auditado se da por cerrado sin registrar estos 4 elementos:

- **Mecanismo auditado:** `[Archivo.kt](file:///ruta/exacta#L10-L25)`.
- **Caso y condición evaluada:** qué borde, actor o secuencia se comprobó.
- **Esperado vs. observado en código:** qué exige la regla frente a lo que realmente hace la línea leída.
- **Qué no se pudo verificar:** caminos, entornos o pruebas en vivo que quedaron fuera del alcance de lectura.

### B. Cómo presentar la auditoría a BRIXO
- **Presentación externa:** Usar siempre la estructura humana de `15-comunicacion-socio-producto` (✅ Lo que ya está blindado ➔ ⚠️ Puntos reales: Qué ocurre hoy / Ejemplo del día a día / Solución concreta ➔ Pregunta corta de cierre), integrando los enlaces ruta:línea y un bloque breve de Qué no se pudo verificar al final.
- **Diferencia entre Auditoría e Implementación (R20 vs. R30):** Si la tarea es solo auditar, declarar qué no se pudo comprobar es honestidad obligatoria. Si la tarea incluye implementar y entregar, rige `18-cierre-cero-pendientes` (R30): todo lo verificable se prueba antes de cerrar.

---

## 6. Prueba Final del Día Completo
Antes de dar por aprobada una solución, responder con hechos:

> Si esto funcionara en una farmacia real durante un día completo —con hora punta, cambios simultáneos, cortes de internet y turnos distintos—, ¿seguiría siendo lógico, exacto, vigente y fácil de usar?

Si la respuesta no es un sí respaldado por líneas verificadas, la auditoría no está aprobada.
