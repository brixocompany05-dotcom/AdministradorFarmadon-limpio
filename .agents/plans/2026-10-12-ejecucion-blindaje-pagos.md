## Paquete de ejecución: blindaje total del pago (código + base de datos)

Aprobado por el dueño ("procede"). Parte Farmadon aplicada aquí. Parte B
(validador, transacción, motivo 4, 12 pruebas) aplicada por otro agente y
verificada por lectura. Pendiente: Parte C (reglas/consola) y Parte D (prueba viva).

## Parte A — Farmadon (APLICADO Y VERIFICADO AQUÍ)

Ticket jubilado al aprobarse (`ReportarPagoViewModel.kt`, bloque collect de
`observarUltimaSolicitud`): si la constancia de ESTE ticket queda aprobada, se
genera ticket nuevo en el acto. Cubre el diálogo abierto durante la aprobación
y el reporte del mes siguiente en la misma sesión. Reintentos intactos (solo
rota en APROBADA, estado terminal). Propiedad real usada: `esAprobada`.

## Parte B — Panel código (APLICADA Y VERIFICADA POR LECTURA)

B1. Nuevo validador puro `clientes/logica/ReglasAprobacionVoucher.kt` (objeto
JVM, estilo `ReglasCuentaPais`; ajustar al estilo local):

- `TOLERANCIA_MONTO = 0.005`, `sealed interface Resultado { Valido; Invalido(motivo) }`.
- `validarMonto(montoReportado, precioEsperado)`: rechaza no-finito (NaN/Infinito),
  <= 0, precio indeterminado, y reportado + tolerancia < esperado. Mensaje menor:
  "MONTO_MENOR: Lo pagado es menor al precio del plan. Observa la constancia en
  vez de aprobarla."
- `validarIdentidad(op, banco, clienteId)`: rechaza cualquiera en blanco.

B2. Transacción aprobar (`PagosRepository.kt`, `aprobarSolicitudPago`):

(a) Reemplazar el bloque de monto (líneas ~144-148):
```
            val montoReal = (solFresca.getDouble("montoReportado")
                ?: solFresca.getLong("montoReportado")?.toDouble() ?: 0.0)
            if (montoReal <= 0.0) {
                throw Exception("MONTO_INVALIDO: ...")
            }
```
por extracción + identidad desde el SERVIDOR (no del objeto de pantalla):
```
            val montoReal = (solFresca.getDouble("montoReportado")
                ?: solFresca.getLong("montoReportado")?.toDouble() ?: 0.0)
            val opServidor = (solFresca.getString("numeroOperacion") ?: "").trim()
            val bancoServidor = (solFresca.getString("banco") ?: "").trim()
            val clienteServidor = (solFresca.getString("clienteId") ?: "").trim()
            when (val c = ReglasAprobacionVoucher.validarIdentidad(opServidor, bancoServidor, clienteServidor)) {
                is ReglasAprobacionVoucher.Resultado.Invalido -> throw Exception(c.motivo)
                ReglasAprobacionVoucher.Resultado.Valido -> Unit
            }
```

(b) Tras leer plan (`planSnapshot`, ~línea 173), resolver precio esperado y
validar monto (precioPagado guarda lo reportado, que es veraz; aquí se impide
el ciclo completo por pago menor):
```
            val precioEsperado = sub.precioProximaRenovacion
                ?: sub.precioAlContratar.takeIf { it > 0 }
                ?: <precio del plan visto en consola>
            when (val c = ReglasAprobacionVoucher.validarMonto(montoReal, precioEsperado)) {
                is ReglasAprobacionVoucher.Resultado.Invalido -> throw Exception(c.motivo)
                ReglasAprobacionVoucher.Resultado.Valido -> Unit
            }
```
Nota: verificar en consola qué campo de precio trae el plan y al menos una
suscripción real; si el esperado es indeterminable, el validador frena con
mensaje explícito (cerrado, no silencioso).

(c) Candados con valores del servidor: en `cleanOp`/`lockOpRef` y en los dos
mapas de candado, usar `opServidor`/`clienteServidor` en vez de
`solicitud.numeroOperacion`/`solicitud.clienteId`. Textos de mensajes y
auditoría se dejan como están.

B3. Motivo fijo 4 en `MOTIVOS_OBSERVACION` (`ObservarPagoDialog.kt`):
"El monto pagado es menor al precio del plan". Sin más cambios (el selector ya
es obligatorio).

B4. Pruebas unitarias nuevas `ReglasAprobacionVoucherTest` (estilo
`ReglasEvaluacionSolicitudTest`): menor, igual, mayor, cero, negativo, NaN,
Infinito, polvo decimal (99.999 vs 100.0 pasa), identidad en blanco.

B5. Compilar panel limpio + pruebas en verde.

## Parte C — Reglas y consola (dueño o agente con acceso)

C0. Consola: anotar qué reglas están publicadas hoy y desde qué proyecto se
publicó la última vez. Sin esto no se despliega nada.

C1. Sello del agente (una vez por agente, Admin SDK, y el agente vuelve a
entrar para refrescar su sesión):
`admin.auth().setCustomUserClaims(uid, { agenteBrixo: true })`

C2. Archivo único = el de Farmadon como base + agregados (publicar una vez):
- `function esAgenteBrixo() { return request.auth != null && request.auth.token.agenteBrixo == true; }`
- `match /compartido/ecosistema/vouchers_validados/{doc}`: lectura autenticada,
  escritura solo agente.
- `match /brixo/configuracion`: lectura autenticada, escritura solo agente
  (ruta real que lee la farmacia; la vieja con guion bajo no se usa).
- Agregar `|| esAgenteBrixo()` a: `suscripciones/{doc}`, `suscripciones/.../auditoria/{doc}`,
  `clientes/{doc}` (solo lo que el panel toca). Aislamiento por farmacia intacto.
- NO se cambia `solicitudes_pago` (sigue autenticado, resguardo en app como hoy;
  migrarla a rutas por farmacia queda como futuro, fuera de este plan).

C3. Un solo camino de publicación: quitar los bloques `firestore` e `indexes` del
`firebase.json` del panel (conserva database/functions/emuladores); fusionar
ambos `firestore.indexes.json` en el lado Farmadon; desplegar reglas+índices
solo desde ahí; verificar en consola; documentarlo en ambos proyectos.

C4. Primero emuladores (el panel ya los trae configurados): correr aprobar /
observar contra las reglas nuevas en local antes de producción.

## Parte D — Prueba viva (base vacía, primera vez real)

D1. Feliz: reportar → aprobar → vigencia extendida, candados creados, auditoría creada.
D2. Observar → corregir cambiando número → aprobar → Antes/Ahora visible.
D3. Negativos (todos deben fallar con mensaje claro): doble aprobación, mismo Nº
en otra constancia, monto menor, documento trucho en blanco/NaN creado desde consola.
D4. Siguiente ciclo: nuevo reporte crea documento NUEVO (prueba de jubilación del ticket).
D5. Compilación limpia + pruebas verdes en ambos proyectos.

Marcha atrás: republicar reglas anteriores desde el historial de consola;
código sin migraciones (revertir archivos). Sin cambios de forma en documentos
existentes.
