# Plan E2: cerrar las 8 diferencias Farmadon ↔ BrixoPanel

Dos agentes compararon y cada diferencia se verificó en código. Este plan las
cierra sin adivinar negocio.

## Decisión BRIXO (tomada 2026-10-13)

Las pruebas, cortesías y planes gratis SÍ pueden pagar con comprobante, en la
misma ventana de 7 días. Por eso el punto 6 se corrige abriendo el panel, no
frenando Farmadon.

## Orden y dependencias

Farmadon (lo ejecuto yo cuando lo ordenes): F1 → F7 → F5 → F3F.
BrixoPanel (su agente): P8 → P3B → P2 → P6A → P4.
F7 usa lo de F1; P3B toca las mismas líneas que P8 (hacer juntos).

## Parte Farmadon

### F1 — Escribir `suscripcionId` al reportar (cierra #1)

`solicitud…/reportepago/datos/SolicitudPagoRepository.kt`, mapa de :174-192:
agregar `"suscripcionId" to subSnapVentana.id` (ya está en mano desde :143).
Sin él, el panel se salta el hecho OBSERVADO y el historial pierde las
observaciones. Verificar: reportar y leer el documento creado.

### F7 — Hecho SUBSANADA al corregir (cierra #7)

Mismo archivo, `subsanarPagoObservado` (:226-269), dentro de la misma
transacción: escribir el hecho `ticket__SUBSANADA` (estado SUBSANADA, actor
FARMACIA, detalle "La farmacia corrigió su comprobante") en la auditoría del
contrato. Resolver el contrato así: `suscripcionId` del documento si existe;
si no (comprobantes viejos), leer el contrato como en :137-147; si tampoco
hay, corregir igual y saltar solo el hecho. Agregar `SUBSANADA` a
`HistorialPagoRegistro.EstadoPago` y rama en `PlanFacturacionMapper` (:126-133)
hacia `"PAGO_SUBSANADO"`, verificando que `traducirConcepto` y la UI lo
nombren bien. Verificar: corregir y ver el paso en el historial.

### F5 — Precio del catálogo como tercer eslabón (cierra #5)

`observarResumenPlan` (:349-385): si `precioAlContratar` y `precio` están en
cero o ausentes y hay `planId` (el documento lo trae,
`PlanFacturacionMapper.kt:26`), leer una vez `compartido/ecosistema/planes/
{planId}` → `precioMensual` y usarlo. Misma cadena que el panel
(`precioProximaRenovacion` sigue primero, vía `ReportarPagoViewModel.kt:85`).
Verificar: contrato en cero + catálogo con precio → deja reportar.

### F3F — Banco y Nº en los hechos propios (cierra #3, lado Farmadon)

`HistorialPagoRegistro.armarHecho` (:58-75): agregar parámetros `banco = ""`,
`numeroOperacion = ""` (con default para no romper el test) y guardarlos
arriba del hecho (el mapper los lee ahí, `PlanFacturacionMapper.kt:153-154`).
Pasar `comando.banco` / `comando.numeroOperacion` en :198-205 y en el hecho
de F7. Extender `HistorialPagoRegistroTest` con las claves nuevas. Verificar:
el historial muestra banco y Nº en vez de "N/A".

## Parte BrixoPanel

Base: `app/src/main/java/com/brixo/panel/clientes/`.

### P8 — Banco vacío, nunca inventado (cierra #8)

`datos/ClientesMappers.kt:159`: `?: "BCP"` → `?: ""`. Endurecer en el mismo
toque (misma familia): en `PagosRepository.aprobarSolicitudPago` usar los
valores del servidor (`bancoServidor`, `opServidor`) en el motivo del
historial (:220), la descripción (:301, :325) y la metadata (:302-308); en
`observarSolicitudPago` leer banco/Nº del `solFresca` ya obtenido (:360) para
el texto de auditoría (:411). Verificar: compilar + pruebas.

### P3B — `numeroOperacion` en la metadata (cierra #3, lado panel)

`PagosRepository`: en la metadata de aprobar (:302-308) y observar (:412-419),
renombrar `"op"` → `"numeroOperacion"` (con los valores del servidor según
P8). `"banco"` y `"monto"` quedan igual. Verificar: aprobar/observar y leer
el hecho.

### P2 — Hecho aprobado con patrón `ticket__PASO` (cierra #2)

`PagosRepository.kt:294`: `.document(solicitud.id)` →
`.document("${solicitud.id}__${SolicitudPago.ESTADO_APROBADO}")` y actualizar
el comentario (:290-293). Seguro: nadie lee auditoría por id en ningún repo
(ambos leen la colección); los hechos viejos conservan su id. Verificar:
aprobar y leer el id creado.

### P6A — Pruebas/cortesías pagan en ventana (cierra #6)

1. Nueva función pura en `logica/CalculadorEstadoSuscripcion.kt` (testeable):
   `puedeConvertirConVoucher(sub, hoyIso)` = estado real PRUEBA/CORTESÍA o
   período gratis, con 0 a 7 días restantes a `fechaFin`
   (`VENTANA_PAGO_DIAS`, sin copiar el número).
2. `PagosRepository.kt:164-171`: aceptar también cuando esa función dé true.
   El mensaje de ventana cerrada sigue valiendo (dice "últimos 7 días").
3. Verificado: `RENOVAR` apila el mes pago tras la prueba
   (`CalculadorPeriodos.kt:57-64,73`, estado final ACTIVA) y la cadena de
   precio cae al catálogo cuando el contrato está en cero. Agregar pruebas
   del helper (prueba en ventana sí, con 20 días no, cortesía en ventana sí).
4. Decidido por BRIXO (2026-10-13): SÍ. Los días de cortesía se respetan y el
   mes pago empieza el día que acaba la cortesía (`CORTESIA` en `activa`,
   aplicado por el panel en `CalculadorPeriodos.kt:60`). Sin cambios pendientes.
   Verificar: reportar desde una prueba en ventana y aprobar en el panel.

### P4 — Símbolo derivado igual que Farmadon (cierra #4)

`Cliente` ya trae `monedaOperativa` (`modelo/Cliente.kt:34`; verificar que el
mapper la lea, si no agregarla). Nueva función pura en `logica`
(`simboloPara(moneda)`, mismo mapa que Farmadon: USD→$, EUR→€, COP/CLP/ARS→$,
VES→Bs., resto→S/) y pasar `monedaOperativa` junto al `simboloMoneda` por las
5 fichas de E1; el prefijo usa símbolo directo, si no derivado, si no vacío.
Verificar: cliente peruano, extranjero y legado sin moneda.

## Reglas (ambos lados)

Tres capas; UI sin Firebase; cada cambio en su archivo y responsabilidad;
KDoc en lo tocado; ningún rediseño visual; compilar limpio y suites en verde
(Farmadon: suscripción + plan; panel: clientes).

## Prueba viva final (cubre los 8)

Contrato en cero paga con precio de catálogo (F5); prueba en ventana reporta
y se aprueba (P6A); observar deja su paso, corregir deja el suyo, aprobar el
suyo, cada uno con banco y Nº visibles (F1, F7, F3F, P3B, P2); cliente
extranjero y legado ven su moneda bien (P4); comprobante sin banco muestra
vacío, no "BCP" (P8).

## Fuera de alcance

Parte C (reglas/consola), Parte D general, otros "S/" peruanos por naturaleza
(SUNAT, ventas), experiencia de prueba ante vencimiento (pendiente BRIXO).
