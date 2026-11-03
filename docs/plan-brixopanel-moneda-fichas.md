# Plan: moneda real en fichas de pago de BrixoPanel (E1)

Para el agente de BrixoPanel. Alcance: solo las 3 fichas que muestran montos del
flujo de comprobantes. Nada de reglas, candados, validadores ni otros módulos.

## El problema, en palabras simples

Lo que el panel GUARDA usa la moneda real del cliente (lee `simboloMoneda` de su
ficha). Pero lo que el panel MUESTRA en 3 lugares dice "S/" escrito a mano.
Hoy se ve bien porque todos los clientes son de Perú. El día del primer cliente
de otro país, el panel le muestra la moneda equivocada. Es como imprimir "soles"
a mano en la boleta aunque el sistema sepa que es otra moneda.

## Lo que se va a lograr

- Los 3 montos en pantalla salen del dato del cliente, igual que lo guardado.
- Si un cliente viejo no tiene símbolo, se muestra el número a secas (igual que
  al guardar: número antes que moneda inventada).
- Las 2 fichas sin comentario explicativo quedan documentadas.
- La arquitectura sigue limpia: cada ficha en su archivo, datos pasando de
  arriba hacia abajo, la pantalla sin tocar la base.

## Cambios (5 archivos, todos en `clientes/ui/`)

Base: `app/src/main/java/com/brixo/panel/clientes/`.

### Cambio 1 — `ui/componentes/DatosOperacionBancariaRow.kt`

- Agregar parámetro `simboloMoneda: String = ""` con su KDoc.
- Línea 38: `"S/ ${...}"` pasa a usar el símbolo recibido:
  prefijo = símbolo en blanco ? "" : "$símbolo ". Mismo formato `%.2f`.
- Agregar el comentario KDoc que hoy falta (qué muestra la fila y sus
  parámetros). Esta ficha la llama solo `SolicitudPagoCard.kt:148`.

### Cambio 2 — `ui/componentes/HistorialPagoFilaCard.kt`

- Agregar parámetro `simboloMoneda: String = ""` con su KDoc.
- Línea 116: `String.format(Locale.US, "S/ %,.2f", ...)` pasa a usar el símbolo
  recibido con la misma regla del prefijo. Esta ficha la llama solo
  `ContratoCobranzasBrixoCard.kt:146`.

### Cambio 3 — `ui/detalle/tab_plan/ContratoCobranzasBrixoCard.kt`

- Agregar parámetro `simboloMoneda: String = ""` con su KDoc.
- Línea 79 (`PRECIO MENSUAL PACTADO`): mismo reemplazo del "S/" fijo.
- Línea 146: pasar el símbolo a `HistorialPagoFilaCard`.
- La llama solo `TabContabilidadFacturacionScreen.kt:198`.

### Cambio 4 — `ui/detalle/tab_plan/SolicitudPagoCard.kt`

- Agregar parámetro `simboloMoneda: String = ""` con su KDoc.
- Línea 148: pasar el símbolo a `DatosOperacionBancariaRow`.
- La llama solo `TabContabilidadFacturacionScreen.kt:154`.

### Cambio 5 — `ui/detalle/tab_plan/TabContabilidadFacturacionScreen.kt`

- Ya recibe `cliente: Cliente` (línea 39) y `Cliente.kt:35` ya trae
  `simboloMoneda`. Solo pasar `cliente.simboloMoneda` en las llamadas de las
  líneas 154 y 198. Sin ningún otro cambio.

### Cambio 6 — KDoc faltante en `ui/componentes/SolicitudPagoAccionesBar.kt`

- Agregar comentario KDoc (qué botones muestra y cuándo se habilitan). Sin
  cambios de conducta. Es la única otra ficha del flujo sin KDoc.

## Reglas de arquitectura (obligatorias en estos cambios)

Verificado el 2026-10-13: el flujo de comprobantes ya cumple; estos cambios no
deben romperlo:

1. Tres capas: la pantalla solo muestra datos que recibe por parámetro. Cero
   Firebase en UI (hoy: cero imports de Firebase en `clientes/ui/`).
2. Cada ficha en su propio archivo con una sola responsabilidad (fila de datos,
   barra de botones, Antes/Ahora, motivos, visor, tarjeta, contrato, pestaña).
   No mezclar ni mover responsabilidades entre archivos.
3. El símbolo viaja de arriba hacia abajo por parámetros, con valor por defecto
   `""`. Ninguna ficha lo lee de la base ni de memoria global.
4. Toda función tocada queda con su comentario KDoc (qué hace, parámetros).
5. Sin pre-selecciones ni cambios visuales: mismo diseño, solo cambia de dónde
   sale el símbolo.

## Verificación

1. Compilar limpio, sin avisos nuevos.
2. Pruebas del panel en verde (incluye las 12 de `ReglasAprobacionVoucherTest`;
   este plan no las toca).
3. Prueba viva: abrir un cliente peruano (se ve "S/ ..."), un cliente con otro
   símbolo (se ve ese símbolo) y uno sin símbolo (número a secas), en la
   bandeja y en el historial.

## Fuera de alcance (no tocar)

- `PagosRepository`, `ReglasAprobacionVoucher`, candados, ventana de 7 días.
- Otros "S/" del panel (SUNAT, ventas, sucursales): son módulos peruanos por
  naturaleza, no parte del flujo de comprobantes.
- Reglas de base y consola (Parte C) y pruebas vivas generales (Parte D).
