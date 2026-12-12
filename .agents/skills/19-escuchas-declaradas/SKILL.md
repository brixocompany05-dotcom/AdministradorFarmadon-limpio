---
name: 19-escuchas-declaradas
description: Autoridad de inventario y gobierno de escuchas en tiempo real de Firestore (R35): obliga a declarar toda escucha tocada con archivo y ruta, prohíbe disfrazar listeners de esquemas viejos, mantiene actualizado docs/escuchas-declaradas.md y exige aprobación explícita ("¿La dejo? Sí o No") antes de conservar cualquier escucha legada.
---

# 19 — Escuchas Declaradas (R35)

## Regla madre
Ninguna escucha en tiempo real puede quedar escondida ni heredar esquemas viejos en silencio. Toda tarea que cree, modifique o revise una escucha de Firestore debe declararla en tabla con su ruta y origen exactos, actualizar el inventario oficial (`docs/escuchas-declaradas.md`) y pedir aprobación explícita antes de dejar viva cualquier escucha de esquema viejo.

---

## 1. Estímulos y Frenos Automáticos
Si al tocar un módulo que lee Firestore detectas cualquiera de estas señales, DETENTE y ejecuta la acción obligatoria:

| Señal / Estímulo detectado | Acción obligatoria |
| :--- | :--- |
| Vas a cerrar una tarea que creó, tocó o revisó un listener de Firestore sin incluir la tabla de declaración | **BLOQUEADO (R35).** Sin la tabla Declaración de escuchas (y la frase de cierre), la tarea no puede cerrarse. |
| Encuentras una escucha leyendo una colección reemplazada, un documento legado o una ruta por nombre en vez de ID | **NO LA DEJES EN SILENCIO.** Márcala como Vieja y pregunta exactamente: «Queda una escucha vieja en [módulo], ruta [ruta]. ¿La dejo? Sí o No.» |
| Estás por renombrar una escucha vieja para que parezca nueva o dejar dos listeners a la misma colección "por compatibilidad" | **PROHIBIDO.** No se disfrazan escuchas viejas ni se duplican listeners ocultos; se declara la verdad y se resuelve de raíz. |
| Dijiste "no hay escuchas viejas" revisando solo `addSnapshotListener` sin buscar `.snapshots()` ni `callbackFlow` | **REVISA COMPLETO.** Barre los 5 patrones obligatorios (Sección 3) dentro del alcance del módulo tocado (`02-inspeccion-quirurgica`). |
| Agregaste, modificaste o eliminaste una escucha pero no actualizaste `docs/escuchas-declaradas.md` | **ACTUALIZA EL INVENTARIO.** El archivo `docs/escuchas-declaradas.md` debe quedar sincronizado en la misma entrega. |
| Quedó un listener dentro de un repositorio o DataSource huérfano que ya nadie usa | **ELIMINA EL CÓDIGO MUERTO (03).** Un listener inactivo o sin consumidor válido no se conserva "por si acaso". |

---

## 2. Qué se Considera una Escucha Vieja (Cero Disfraces)
Una escucha se clasifica obligatoriamente como Vieja si cumple cualquiera de estas 4 condiciones:

- **Colección reemplazada:** Sigue leyendo una colección o subcolección deprecada (ej. `proveedores_nombres` o `proveedores_ruc` por sede).
- **Identidad duplicada:** Lee una ficha que aún arrastra datos de identidad global cuando esa identidad ya vive en su colección maestra (SSOT).
- **Ruta por nombre:** Construye el camino del documento usando un nombre editable en lugar del ID inmutable oficial.
- **Documento legado sin escritura:** Escucha un documento o rama que el flujo actual ya no escribe.

**Prohibiciones contra disfraces**
- Prohibido renombrar variables o funciones de una escucha vieja para hacerla pasar por Nuevo.
- Prohibido mantener dos escuchas paralelas a la misma colección "por compatibilidad" sin declarar ambas en la tabla.
- Prohibido dejar listeners vivos dentro de repositorios o clases en desuso.

---

## 3. Alcance Obligatorio de Búsqueda (Estándar 2026 · R24)
Antes de afirmar que no existen escuchas viejas en el módulo tocado y sus dependencias directas (`02-inspeccion-quirurgica`), se deben inspeccionar explícitamente estos 5 patrones:

- `.snapshots(` (KTX 2026: `snapshots()` / `snapshots(MetadataChanges.INCLUDE)`).
- `.dataObjects(` (KTX 2026 sobre Query/DocumentReference).
- `addSnapshotListener`.
- `callbackFlow` (que envuelva listeners de Firestore).
- `ObservadorCatalogoFirestore.observar` (y cualquier Flow colectado en UI que dependa de Firestore).

---

## 4. Tabla Obligatoria de Declaración e Inventario Vivo

### A. Formato obligatorio en la respuesta final
Toda tarea que cree, modifique o revise escuchas debe incluir la sección **Declaración de escuchas** con esta estructura exacta (incluyendo Origen verificable para R20):

| Módulo | Ruta escuchada | Origen (Archivo:línea) | Esquema | Qué lee | Estado |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Compras · Proveedores | `farmacias/{f}/proveedores_maestros` | ProveedoresDs.kt:34 | Nuevo | Identidad global | Declarada |
| Compras · Proveedores | `farmacias/{f}/sucursales/{s}/proveedores` | ProveedoresDs.kt:58 | Nuevo | Operación y dinero de la sede | Declarada |
| Compras · Pedidos | `farmacias/{f}/sucursales/{s}/pedidosAbiertos` | PedidosDs.kt:21 | Nuevo | Órdenes abiertas | Declarada |

**Valores válidos de Estado:**
- **Declarada** (esquema nuevo activo y registrado)
- **Eliminada** (escucha vieja removida en esta entrega)
- **Vieja — pendiente de decisión** (solo mientras se formula la pregunta obligatoria)
- **Vieja aprobada por el usuario (YYYY-MM-DD · motivo)** (únicamente tras un «Sí» explícito de BRIXO)

### B. Inventario vivo en el repositorio
- El registro oficial de todas las escuchas activas vive en `docs/escuchas-declaradas.md`.
- Cualquier alta, cambio de ruta/esquema o eliminación de una escucha actualiza `docs/escuchas-declaradas.md` en la misma entrega.

---

## 5. Protocolo de Decisión ante Escucha Vieja (R35 · R30)
Al detectar una escucha vieja, se detiene su permanencia y se formula a BRIXO la pregunta exacta:

> «Queda una escucha vieja en [módulo], ruta [ruta]. ¿La dejo? Sí o No.»

- Si responde **«No»** (o no hay un «Sí» explícito): Se elimina la escucha del código, se corrige la base/consumidores si hace falta, se marca como **Eliminada** y se actualiza `docs/escuchas-declaradas.md`.
- Si responde **«Sí» explícito:** Se conserva únicamente marcada en la tabla y en `docs/escuchas-declaradas.md` como **Vieja aprobada por el usuario (YYYY-MM-DD · motivo)**.
- Si no existe ninguna escucha vieja tras revisar los 5 patrones: Se declara explícitamente en el cierre: «No queda ninguna escucha con código viejo.»

---

## 6. Fronteras entre Skills (Cero Solapamiento)
- Alcance quirúrgico de búsqueda sin escanear todo el repo ➔ `02-inspeccion-quirurgica` (R24).
- Ciclo de vida de listeners (`flatMapLatest`), `MetadataChanges` y aislamiento de sede ➔ `08-firebase-android`.
- Condición general de cierre sin pendientes y excepción R35 ➔ `18-cierre-cero-pendientes` (R30).

---

## 7. Gate de Auditoría Pre-Entrega
Antes de cerrar cualquier tarea que toque lecturas en tiempo real de Firestore, comprobar:

- [ ] **5 patrones barridos:** Se revisaron `.snapshots(`, `.dataObjects(`, `addSnapshotListener`, `callbackFlow` y `ObservadorCatalogoFirestore.observar` en el alcance tocado.
- [ ] **Tabla completa:** La respuesta incluye Declaración de escuchas con ruta, archivo:línea, esquema, qué lee y estado.
- [ ] **Inventario sincronizado:** `docs/escuchas-declaradas.md` refleja exactamente los cambios de esta entrega.
- [ ] **Cero escuchas viejas sin permiso:** O se confirmó «No queda ninguna escucha con código viejo.», o se eliminó, o cuenta con aprobación explícita con fecha y motivo.
