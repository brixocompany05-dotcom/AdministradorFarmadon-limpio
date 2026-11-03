# Plan: aviso estilo WhatsApp al llegar un comprobante (BrixoPanel)

## 1. Objetivo

Cuando cualquier farmacia envía su constancia (nueva o corregida), el agente de
BRIXO se entera en segundos, esté donde esté del panel:

- **App visible:** cartel flotante silencioso con farmacia, banco, Nº y monto +
  botón VER CLIENTE que abre la ficha directo en Contabilidad.
- **App en fondo (proceso vivo):** notificación del sistema con sonido, que al
  tocarla abre lo mismo. Varias pendientes se apilan en la bandeja del sistema
  (como WhatsApp); en pantalla manda un solo cartel (gana el último).
- **Contador** de comprobantes pendientes en el menú lateral.
- **Cero duplicados, cero avalanchas, cero fantasmas** (sección 5).

## 2. Precedentes verificados (copiar, no inventar)

| Pieza | Archivo verificado |
|---|---|
| Vigilante global con 1 listener, semilla anti-avalancha, memoria por agente | `solicitudes/data/SolicitudesNuevasMonitor.kt` |
| Lógica pura de nuevos/corregidos/contadores | `solicitudes/data/LogicaSolicitudesNuevas.kt` |
| Dos caras (cartel en visible, sistema en fondo), dedup 10s, supresión si se está viendo | `solicitudes/notificaciones/NotificacionCenter.kt` |
| Canal con sonido, id estable por item, tap con deep-link, jamás crashea | `solicitudes/notificaciones/NotificacionesSistema.kt` |
| Arranque/parada por sesión + badge en shell | `navegacion/BrixoNavGraph.kt:118-127,240` |
| Deep-link a ficha de cliente (ya existe y sirve) | `MainActivity.kt:52-55,180-183` + `BrixoNavGraph.kt:189-202` |
| Regla única de atendible (PENDIENTE/SUBSANADA) — REUTILIZAR, no copiar | `clientes/logica/EstadoSolicitudPago.kt` |
| Marcador de corrección (espejo de `fechaCorreccion`) | `SolicitudPago.subsanadaAt` (ya existe en el modelo) |

## 3. Arquitectura (3 capas, espejo)

**Nuevos (dueños únicos):**

- `clientes/datos/VouchersNuevosMonitor.kt` — objeto vigilante global.
  Escucha `compartido/ecosistema/solicitudes_pago` filtrando por
  `EstadoSolicitudPago.esAtendible` (PENDIENTE + SUBSANADA), límite honesto
  (100) con badge "99+" si se topa. Sin paginación de pantalla (no hay cola
  global de vouchers, solo avisos + contador).
- `clientes/logica/LogicaVouchersNuevos.kt` — pura JVM, testeable:
  `nuevas(items, vistos)`, `detectarCorrecciones(items, ultimaSubsanadaVista)`,
  `contarPendientes(items)`, `vivasParaMi(...)` para cancelación.

**Modificados:**

- `NotificacionCenter` — tercer canal `notificarVoucher(...)` + `AvisoVoucherEnVivo`
  (botón "VER CLIENTE", lleva `clienteDestinoId`). Reutiliza el dedup, la
  visibilidad y la supresión. Nuevo proveedor `proveedorClienteSiendoVisto`:
  si el agente tiene abierta ESA ficha, no se avisa (espejo del silencio honesto).
- `NotificacionesSistema` — canal `vouchers_nuevos` (IMPORTANCE_HIGH + sonido,
  igual que solicitudes) + `mostrarVoucherNuevo(...)` con extras
  `abrir_clientes=true` + `cliente_id` (ya los entiende `MainActivity`).
  Mapa de ids SEPARADO o claves prefijadas (`V_`), jamás mezclar llaves con
  solicitudes (cancelar exacto, sin colisiones).
- `BrixoNavGraph` — `iniciar/detener` del monitor junto al de solicitudes +
  `badgeVouchers` al shell (verificar firma de `BrixoNavigationShell`).
- `SessionManager` logout — `detener()` espejo de solicitudes.
- Detalle de cliente — verificar cómo se elige la pestaña inicial: si es
  trivial, el deep-link aterriza en Contabilidad; si no, abre la ficha y el
  agente toca Contabilidad (documentar lo elegido, no forzarlo).

**Sin tocar:** Farmadon (ya escribe todo: estado, banco, Nº, monto, clienteId,
`subsanadaAt`), reglas de Firestore (verificar lectura abierta del panel, que
es interno de confianza), `MainActivity` (los extras ya existen).

## 4. Cambios por archivo (orden de ejecución)

1. `LogicaVouchersNuevos.kt` (nuevo) + `LogicaVouchersNuevosTest` (nuevo).
2. `VouchersNuevosMonitor.kt` (nuevo): semilla en primera carga (cero ruido al
   abrir), memoria `idsVistos` + `ultimaSubsanadaVista` + `notificadas`, vida
   por agente igual que el espejo (cambio de agente olvida, reinicio conserva).
   Aviso de permiso: NO duplica — el monitor de solicitudes ya avisa una vez
   (mensaje global); este queda en silencio en ese punto.
3. `NotificacionCenter`: canal voucher + proveedor cliente-viendo + cancelación
   al dejar de ser atendible (aprobado/observado por otro agente → muere cartel
   y bandeja en el acto, espejo líneas 441-456 del monitor de solicitudes).
4. `NotificacionesSistema`: canal + mostrar + cancelar exacto + nunca-crashea.
5. `BrixoNavGraph` + shell: ciclo de vida + contador.
6. Deep-link Contabilidad: verificar y documentar.

## 5. Anti-duplicados (7 capas, todas obligatorias)

1. Semilla: la primera foto marca vistos sin avisar (cero avalancha al entrar).
2. Corrección solo re-avisa con `subsanadaAt` NUEVO por id (la 2ª corrección
   suena, la misma jamás repite).
3. Dedup 10s por `id+tipo` en el centro.
4. Id de notificación estable por comprobante: re-notificar ACTUALIZA, no duplica.
5. Cancelación al atender: si otro agente lo toma/aprueba/observa, el aviso
   muere en este dispositivo (cartel + bandeja).
6. Supresión si se está viendo esa ficha.
7. Cambio de agente olvida memoria; reinicio del mismo la conserva.

## 6. Casos borde (verificación viva obligatoria)

- Dos agentes y un comprobante: avisa a ambos; el primero que atiende lo
  silencia en ambos.
- Entrar/salir/reiniciar: ningún eco de comprobantes viejos.
- Sin permiso de notificaciones: un solo aviso global (no dos).
- Tocar aviso/cartel: abre la ficha (y Contabilidad si se logró).
- Cliente corrige 2 veces: suenan las 2, cada una una vez.
- 3 comprobantes juntos: 3 en bandeja del sistema, 1 cartel (el último).
- Sin red y reconexión: solo avisa lo realmente nuevo, no lo ya visto.
- Comprobante atendido con cartel en pantalla: el cartel muere en el acto.

## 7. Alcance honesto

- El vigilante vive mientras la app vive (visible o en fondo con proceso).
  App CERRADA por completo = silencio hasta reabrir (igual que solicitudes
  hoy). Fondo real con app cerrada es Fase 2 (servicio/FCM, decisión aparte).
- Sonido solo cuando nadie mira (cartel en pantalla = silencioso), misma ley
  que solicitudes: informa, no persigue.

## 8. Decisiones BRIXO (propuesta; confirmar antes de ejecutar)

1. Avisar nuevos + correcciones: SÍ.
2. Contador lateral: SÍ.
3. Sonido fuera de la app: SÍ.
4. Sin filtros (todos los montos/países avisan).
5. Fase 2 (app cerrada): DIFERIDA.

## 9. Cierre

Compilación limpia sin avisos nuevos + pruebas puras en verde + checklist
vivo de la sección 6 ejecutado en dispositivo. Sin atajos: un duplicado, un
eco o un fantasma en prueba viva = no terminado.
