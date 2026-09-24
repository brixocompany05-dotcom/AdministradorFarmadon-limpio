# POS Farmadon · ¿Qué le falta para ser una herramienta moderna 2026?

> Informe de investigación — 16 de septiembre de 2026.
> Revisión hecha sobre el código real del módulo de ventas (ventas, cobro, caja, clientes, reportes),
> después de cerrar la Fase 11 (unificación de avisos y formularios en una sola hoja lateral).
> Lenguaje de farmacia: sin tecnicismos. La evidencia técnica está al final, en el anexo.

---

## 1. Lo que ya está bien (para ubicarnos)

El POS de Farmadon ya hace cosas que muchas farmacias no tienen:

- Busca por nombre, código de barras y **principio activo**.
- Elige solo el lote que **primero vence** (FEFO) y guarda en la venta qué lote salió.
- Muestra stock en vivo y bloquea vender más de lo que hay.
- Cobra mixto (efectivo + Yape + tarjeta en una misma venta) y calcula el vuelto, con tope de vuelto por sede.
- **Factura electrónica real a SUNAT** (boleta, factura, nota de crédito y baja) con cola y reintento si se cae el internet.
- Imprime ticket por Bluetooth, permite reimprimir y avisa si falló el papel sin perder la venta.
- Consulta **DNI/RUC de verdad** (RENIEC/SUNAT) y guarda al cliente en el directorio con su historial.
- Maneja devoluciones y cambios con nota de crédito, y anulación con motivo y revisión previa.
- Arqueo ciego, conteo por denominaciones, movimientos de caja y ajuste de cierre con candados.
- **Cada cajero con su propia caja** en su propia tablet, sin pisarse.
- Analítica con 7 secciones (resumen, ventas, rentabilidad, inventario, compras, clientes, caja).
- Modo oscuro activado por defecto y atajos F1–F4 / Enter / Esc.

**Conclusión de base:** el cimiento es serio. Lo que sigue no es "arreglar", es "completar para 2026".

---

## 2. Lo que le falta (ordenado por lo que duele en el día a día)

### 2.1 Vender aunque se caiga el internet — el hueco más grave

Hoy, si se corta la conexión, el POS **no deja cerrar la venta**: el carrito se conserva, pero la venta
no se guarda y no hay forma de vender hasta que vuelva la red. Una farmacia no puede parar por eso.

```
╔══════════════════════════════════════════╗
║  HOY, SIN INTERNET                       ║
║  ┌────────────────────────────────────┐  ║
║  │ Cobrar  →  "Sin conexión"          │  ║
║  │ La venta NO se guarda              │  ║
║  │ El cliente se va sin su medicina   │  ║
║  └────────────────────────────────────┘  ║
║  LO QUE DEBERÍA PASAR                    ║
║  ┌────────────────────────────────────┐  ║
║  │ Cobrar  →  "Guardado, se enviará   │  ║
║  │            al volver la señal"     │  ║
║  │ Ticket igual sale por Bluetooth    │  ║
║  └────────────────────────────────────┘  ║
╚══════════════════════════════════════════╝
```

Es el cambio más delicado (toca stock y dinero), así que se diseña con candados: numeración
provisional, revalidación al subir y aviso visible de "ventas por enviar".

### 2.2 Cobrar como se cobra en 2026

- **No hay QR real de Yape/Plin.** Hoy solo se *marca* "pagado con Yape"; no se genera un QR con el
  monto ni se confirma el pago. Igual con tarjeta: no hay integración con terminal, solo la etiqueta.
- **Nadie pide el número de operación** de la transferencia o la tarjeta al cobrar (el sistema podría
  imprimirlo, pero nunca lo pregunta): complica cuadrar con el banco.
- **No existe redondeo** (a 0.10 o 0.50), típico en efectivo.
- **El cajón de dinero no se abre solo** al cobrar.
- **No se puede enviar el comprobante al cliente** por WhatsApp o correo; solo se imprime o se
  descarga el PDF a mano.

### 2.3 Promociones y precio flexible

- **No hay promociones**: ni 2x1, ni combos, ni descuento por producto, ni precio por cantidad
  mayorista. Solo existe un descuento general de toda la venta, con tope por sede.
- **No se puede cambiar el precio en el mostrador** (aunque sea con permiso del jefe), por ejemplo
  para unidades sueltas o un precio de ocasión.
- **Al vender no avisa "este lote está por vencer"** ni sugiere empujarlo con promoción; solo bloquea
  si ya venció. La farmacia pierde dinero en mermas que pudo vender a tiempo.

### 2.4 Medicamentos controlados y recetas (cumplimiento)

- Hoy solo hay una casilla "receta verificada" por producto, que bloquea el cobro y deja el nombre
  del cajero.
- **No existe el recetario/libro de control** (psicotrópicos y estupefacientes): ni datos del médico
  (colegiatura), ni del paciente, ni número de receta. Para 2026 esto es una exigencia sanitaria real,
  no un adorno.
- La clasificación "controlado" existe en el inventario, pero el POS la ignora.

### 2.5 Cierre de caja de verdad

- **No se puede imprimir el reporte de cierre (Cierre Z)**; el cierre vive solo en pantalla. El
  contador o el dueño no se llevan un papel.
- **No hay cambio rápido de cajero** en la misma tablet (fin de turno: hoy hay que cerrar sesión
  entera) ni **bloqueo por inactividad** (tablet desatendida = caja abierta a cualquiera).

### 2.6 Entender el negocio

- **No se puede exportar nada** (Excel/CSV/PDF): los reportes se ven en pantalla y punto.
- **No compara solo** (hoy vs ayer, vs la semana pasada, vs el mes pasado); el dato está declarado
  pero nunca se calcula.
- **No hay metas** ("queremos vender X al día").
- En el POS, **Ventas del Día muestra solo las ventas del cajero conectado**; lo consolidado de la
  sede vive en Analítica, no donde está la gente.
- **El historial del cliente no se ve en el POS** (está solo en el módulo Clientes).

### 2.7 Sucursales que trabajan juntas

- **Las transferencias entre sedes son una pantalla vacía** ("en construcción").
- El POS **no muestra stock de otra sede** para ofrecer "te lo traigo de la otra botica".

### 2.8 Que el cliente vuelva

- **No hay puntos, membresías ni cumpleaños**, ni avisos por WhatsApp. El directorio de clientes
  existe (con historial y ticket promedio), pero no se usa para retener.

### 2.9 Que cualquiera pueda usarlo desde el día uno

- **No hay tutorial ni guía inicial** (la pantalla de onboarding está vacía). Un cajero nuevo aprende
  preguntando.
- **No se puede ajustar tamaño de letra/densidad**, y hay **sonidos sin interruptor** para apagarlos.
- Ayuda contextual: solo el chat de soporte BRIXO.

---

## 3. Prioridad recomendada

| Prioridad | Qué | Por qué primero |
|---|---|---|
| 1 | Vender sin internet (cola de ventas) | Es el único hueco que **para la venta** por completo |
| 2 | Redondeo + cajón automático + número de operación | Barato, se siente de inmediato, ordena la caja |
| 3 | QR real Yape/Plin y comprobante por WhatsApp | Lo que el cliente de 2026 espera; requiere decidir proveedor |
| 4 | Reporte de cierre imprimible + cambio rápido de cajero | Fin de turno real, sin papel no hay control |
| 5 | Recetario de controlados | Cumplimiento sanitario; hay que confirmar el formato legal |
| 6 | Promociones + aviso "por vencer" + precio con permiso | Dinero y mermas |
| 7 | Exportar reportes + comparativas + metas | Decisiones del dueño |
| 8 | Transferencias entre sedes | Solo si operan varias sedes |
| 9 | Puntos/cumpleaños/onboarding/ajustes de usuario | Crecer y pulir |

**Sugerencia de arranque:** fases 1 y 2 juntas, porque la venta sin internet y el orden de caja son
lo que más se siente todos los días.

---

## 4. Notas honestas

- Varias ausencias son **decisiones deliberadas** del producto: nada de candados anti-hacker ni
  integraciones presuntuosas (regla R2 del proyecto). Lo que aquí se propone es operación real,
  no paranoia.
- Otras dependen de **terceros o hardware**: terminal de tarjeta, proveedor de QR, báscula, pantalla
  de cliente. Se deciden con el negocio, no solo con código.
- La **venta sin internet** es la más delicada de todas: toca stock, dinero y comprobantes a la vez.
  Merece diseño cuidadoso y prueba en mostrador antes de encenderla.
- Ninguna de estas fases se construye sin aprobación explícita del dueño.

---

## 5. Anexo · Evidencia en código (para el dueño técnico)

Referencias clave verificadas durante la investigación:

| Tema | Evidencia |
|---|---|
| Búsqueda por tokens (nombre, principio activo) | `inventario/compartido/logica/BusquedaTokensHelper.kt`, `InventarioFirestoreRepository.kt:292-303` |
| FEFO automático + prioridad del dueño | `inventario/compartido/logica/UnidadVentaHelper.kt:142-225`; asignación final en `VentasRepository.kt:424-479` |
| Ítem guarda lote/vencimiento/costo | `ventas/compartido/modelo/ModelosVenta.kt:32-58` |
| Sin aviso "por vencer" en POS (solo bloqueo de vencidos) | `UnidadVentaHelper.kt:186-188`; `FilaProductoBusqueda.kt:84-88` |
| Receta: solo marca del cajero, sin médico/paciente/libro | `NuevaVentaViewModel.kt:1284-1302, 1592-1594`; `VentasRepository.kt:660-662` |
| Medios de pago fijos y activación por sede | `configuracion/metodospago/modelo/TipoPagoFijo.kt:83-162` |
| Sin QR ni integración de tarjeta (solo etiqueta) | `PanelPagoDirecto.kt:30-119`; cero coincidencias de QR/SDK de pasarela |
| N° de operación soportado pero nunca pedido | `ModelosVenta.kt:82`; `TicketEscPosBuilder.kt:107-109`; paneles lo mandan vacío |
| Vuelto validado UI + servidor + tope por sede | `PanelPagoEfectivo.kt:140-279`; `VentasRepository.kt:163-194`; `PosConfig.kt:58,67` |
| Facturación APISUNAT real con cola y reintento | `facturacion/envio/datos/ApisunatClient.kt`; `FacturacionEnvioWorker.kt:28-76` |
| Notas de crédito y bajas | `VentasRepository.kt:1005-1024, 1263-1325, 1635-1650` |
| Ticket ESC/POS Bluetooth + reimpresión | `configuracion/preferencias_sistema/impresion/logica/TicketEscPosBuilder.kt`; `VentasDiaViewModel.kt:310-344` |
| Sin cajón de dinero, sin USB, sin báscula, sin pantalla cliente | cero coincidencias en código |
| Sin cola local de ventas offline | `VentasRepository.kt:237` (transacción contra servidor); no hay worker de ventas |
| Borrador del carrito sobrevive (no es cola de ventas) | `VentaBorradorLocalStore.kt:9-22, 59-121` |
| Sin promociones ni price override | sin campos/UI; descuento único global `ModelosVenta.kt:102`, `GestorDescuentosPos.kt:30-55` |
| Varias cajas por sede (una por cajero) | `FarmadonPaths.kt:97-108`; `CajaRepository.kt:182-229` |
| Arqueo ciego, denominaciones, ajustes | `CierreCajaUiState.kt:57-63`; `CalculadoraArqueoPos.kt:13-14`; `CajaRepository.kt:259-449` |
| Sin Cierre Z imprimible | cero impresión en `ventas/cierrecaja` |
| Analítica 7 secciones, sin export ni comparativas | `analitica_reportes/...`; `AnaliticaKpis.kt:31` declarado sin cálculo |
| Modo oscuro, atajos, sin onboarding real | `ThemeViewModel.kt:15-27`; `PuntoVentaScreen.kt:99-119`; `ContenedorAplicacion.kt:736-752` |
| Preferencias de usuario muertas (UxPrefs) | `UxPrefs.kt:21-23` sin lectores ni UI |
| Comentario obsoleto "una caja por sede" | `CajaRepository.kt:31` (el código real es una por cajero) |
