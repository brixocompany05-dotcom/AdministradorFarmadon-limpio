# Flujo de aprobación de una farmacia (BrixoPanel ↔ Farmadon)

> Documento de referencia. Escrito a partir del código verificado el 10/11/2026.
> Cada afirmación cita el archivo y la línea de donde sale. Si el código cambia,
> este documento deja de ser verdad y debe revisarse.

---

## 0. Quién manda a leer este archivo

Lo manda a leer el **`AGENTS.md`** (sección 8, "Mapa de reglas y su dueña"),
bajo la regla **R21 — Puerta de ingreso verificada**. Ahí se listan los documentos
a los que hay que ir según el tema.

**Nota honesta (regla de verdad):** el `AGENTS.md` referencia `docs/puerta-de-ingreso.md`
para la R21, pero **ese archivo todavía no existe** en el repo. Este documento
(`docs/flujo-aprobacion-farmacia.md`) es el que sí existe y cubre el flujo de la
puerta de ingreso por aprobación (registro → solicitud → BrixoPanel decide → acceso).
Para que la R21 apunte a un archivo real, `AGENTS.md` quedó enlazado a este documento.

---

## 1. La idea en una frase

El negocio se registra en Farmadon y **envía una solicitud**. Esa solicitud nace
**pendiente** y con el acceso **desactivado**. **BrixoPanel** la revisa y decide:
**la aprueba** (el negocio entra) o **la rechaza** (no entra y ve por qué).
Farmadon no decide nada: solo ejecuta lo que BrixoPanel escribió.

En lenguaje de negocio:

> Farmadon es la app que usa el negocio. BrixoPanel es la central que aprueba o
> rechaza. El negocio pide entrar; la central responde; Farmadon obedece.

---

## 2. Quién es quién

| Actor | Qué hace | Dónde vive |
|-------|----------|------------|
| **Negocio (postulante)** | Se registra y envía la solicitud. | App Farmadon |
| **BrixoPanel** | Revisa la solicitud y la **aprueba, observa o rechaza**. Crea el negocio real al aprobar. | `C:\Users\braya\AndroidStudioProjects\BrixoPanelAdministrativo` |
| **Farmadon** | Crea la solicitud, la observa en vivo y ejecuta la decisión. No decide. | Este repo |

---

## 3. El camino del dato, paso a paso

### Paso 1 — El negocio se registra y envía la solicitud

En `RegistroFarmaciaRegistroExecutor.guardarEnFirestoreConTransaccion` se escribe,
**todo junto en una transacción** (o se guarda completo o no se guarda):

1. La solicitud en `farmaciapp/app/solicitudes/{ruc}`:
   - `"estado" to "pendiente"` (línea 278)
   - `"registroCompleto" to true` (línea 283)
   - `"version" to 1`, con `fechaSolicitud` y `fechaCreacion` del servidor.
2. El usuario dueño en `farmaciapp/app/usuarios_farmacia/{uid}`:
   - `"rol" to "Dueño"`, `"esDueno" to true`
   - **`"acceso" to false`** (línea 321) → la cuenta existe pero **no puede entrar**.
   - `"clienteId" to ""` (aún no tiene negocio asignado).
3. Un sello de historial `"accion" to "SOLICITUD_CREADA"` con `"actor" to "HUMAN_CLIENTE"`
   (líneas 301-313).

**Qué significa:** el usuario quedó creado pero aislado. Sin acceso y sin negocio.

### Paso 2 — Cuatro candados antes de crear la solicitud

`RegistroFiltros.verificar` revisa, en orden, y corta en el primero que falle
(`RegistroFiltros.kt`):

1. **¿Ya es cliente?** Existe `farmaciapp/app/farmacias/{ruc}` → "Este RUC ya está registrado".
2. **¿Ya hay solicitud en proceso?** La solicitud existe y su `estado` está en
   `ESTADOS_SOLICITUD_ACTIVA = {pendiente, en_revision, observada}` (línea 28)
   → "Este RUC ya tiene una solicitud en proceso. Espera la revisión de BRIXO."
   - **`rechazada` NO bloquea:** permite reintento legítimo.
3. **¿Está en la lista negra?** → acceso restringido.
4. **¿El plan elegido sigue activo?** → "Elige otro".

### Paso 3 — BrixoPanel revisa y decide

BrixoPanel comparte la **misma ruta canónica** de solicitudes. El comentario del
código lo dice textual en `EcosistemaPaths.kt` (línea 28):

> "Ruta canónica compartida con BrixoPanel, que **aprueba u observa** aquí."

BrixoPanel cambia el campo `estado` de `farmaciapp/app/solicitudes/{ruc}` y, al
**aprobar**, crea el negocio real en `farmaciapp/app/farmacias/{ruc}` y habilita
el acceso del usuario.

Los estados que BrixoPanel puede dejar (verificados en `LoginUiState.etiqueta` y
`LoginIncidenteTipo`):

| Estado | Etiqueta que ve el negocio | Puede entrar |
|--------|----------------------------|:------------:|
| `pendiente` | PENDIENTE — "Solicitud enviada" | No |
| `en_revision` | EN REVISIÓN | No |
| `observada` | (con `correccionSolicitada`) CORRECCIÓN SOLICITADA | No |
| `aprobada` | APROBADA — "¡Tu cuenta fue aprobada!" | **Sí** |
| `rechazada` | RECHAZADA — "Tu solicitud no fue aprobada" | No (puede reintentar) |

### Paso 4 — Farmadon observa la decisión en vivo

`SolicitudAccesoGestor` escucha la solicitud en tiempo real
(`observarSolicitudEnTiempoReal` → `procesarEstadoSolicitud`):

- Lee el `estado` **del servidor** (`Source.SERVER`), nunca de la copia del teléfono.
- Si `estado == "aprobada"` → muestra "¡Tu cuenta fue aprobada! Ingresando..." y
  resuelve la sesión (`resolverSesionUsuario`).
- Si es cualquier otro estado → muestra la etiqueta y el `mensajeBrixo` /
  `motivoRechazo` / `motivoObservacion` que dejó la central.

### Paso 5 — Reintento después de un rechazo

Si BrixoPanel rechazó, el negocio puede volver a enviar. La transacción
**conserva la línea de tiempo anterior** y sella un
`"tipo" to "REINTENTO_DESPUES_RECHAZO"` (líneas 248-296), para que BrixoPanel vea
el contexto completo (por qué fue rechazado antes) al revisar de nuevo.

---

## 4. Rutas canónicas (para no inventar rutas)

Definidas en `AuthPaths.kt` y `EcosistemaPaths.kt`:

| Qué | Ruta |
|-----|------|
| Solicitudes de alta | `farmaciapp/app/solicitudes/{ruc}` |
| Usuarios de farmacia | `farmaciapp/app/usuarios_farmacia/{uid}` |
| Negocio real (lo crea BrixoPanel al aprobar) | `farmaciapp/app/farmacias/{ruc}` |
| Historial de tiempos de solicitud | `brixo/panel/historialdetiemposolicitudes` |
| Solicitudes de **pago** (ruta compartida, BrixoPanel aprueba/observa) | `compartido/ecosistema/solicitudes_pago` |

> Ojo: **solicitudes de alta** y **solicitudes de pago** son dos cosas distintas.
> Las de alta viven en `farmaciapp/app/solicitudes`; las de pago en
> `compartido/ecosistema/solicitudes_pago`.

---

## 5. Las cinco reglas que sostienen este flujo

1. **Aislamiento (R1).** Cada solicitud y cada usuario cuelgan de un RUC/uid
   propio. Ningún negocio ve la solicitud de otro.
2. **Ingreso verificado (R21).** Nadie entra sin usuario con `acceso == true`,
   negocio resuelto y suscripción legible. Al registrarse, `acceso` arranca en
   `false` a propósito.
3. **Verdad de los datos (R3, R9).** La solicitud + el usuario + el historial se
   guardan en **una transacción**: completo o nada.
4. **Sin fallos mudos (R19).** Si la escucha en vivo cae, se muestra la causa real
   de Firebase; nunca se deja un estado fantasma.
5. **Un solo camino de escritura (R5.1).** La solicitud se escribe solo en el
   ejecutor de registro; la pantalla no escribe en la base.

---

## 6. Lo que este documento NO cubre (no verificado aquí)

- El **interior de BrixoPanel** (cómo se ve la bandeja de solicitudes, quién
  aprueba, los plazos). Vive en otro repo y no se revisó para este documento.
- Las **reglas de seguridad** `firestore.rules` que habilitan que el postulante
  cree/consulte su solicitud por RUC sin cuenta. Existen en el repo, pero su
  auditoría fina no formó parte de esta redacción.

