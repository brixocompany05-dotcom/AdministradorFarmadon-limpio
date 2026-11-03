# Plan — Cerrar Nota de Crédito (Facturas · Cuentas por Pagar)

> Documento de trabajo. Describe lo que falta para dejar la nota de crédito cerrada y
> apta a producción. No incluye código: solo alcance, archivos, criterios y verificación.

---

## 1. Estado actual (verificado)

**Hecho**
- El mensaje de estado de la factura quedó en **una sola frase**:
  *"Cubierta por notas de crédito · no queda saldo por pagar ni por acreditar."*
- La sección de la factura ahora es **"NOTAS DE CRÉDITO"** con su **total acreditado**
  (`factura.totalAjustes`) y **no se dibuja si no hay notas**.
- Compila (`:app:compileDebugKotlin`).

**Verificado de punta a punta (auditoría de esta sesión)**
- Una sola transacción para factura + proveedor + orden + registro de la operación.
- Idempotencia por operación, huella y número de documento (no duplica).
- Aislamiento de farmacia y sede; factura anulada bloqueada.
- Límite por monto ajustable y por unidades disponibles (con lote).
- Crédito generado se asienta en el saldo a favor del proveedor con su historial.
- El acta de la nota se guarda con tipo `NOTA_CREDITO` y **no cuenta como entrega física**.

**Pendiente (este plan)**
1. Quitar la fila duplicada del resumen de datos de la factura.
2. Enlace tocable **proveedor → factura de origen** desde el movimiento de saldo a favor.

---

## 2. Pieza A — Una sola sección de notas (cerrar duplicado)

### A.1 Retirar el dato repetido
- **Archivo:** `app/src/main/java/com/app/administradorfarmadon/compras/ui/componentes/cuentas/SeccionDatosFactura.kt`
- **Cambio:** retirar el ítem con etiqueta **"Notas de crédito aplicadas"** (hoy repite el
  mismo total que ya muestra la sección "NOTAS DE CRÉDITO").
- **Motivo:** un dato, un lugar (R25). Hoy la factura muestra el total de notas dos veces.
- **Criterio de aceptación:** el total de notas aparece **una sola vez** en la factura y
  coincide con `factura.totalAjustes`.
- **Efecto secundario:** ninguno en cálculos; es una fila informativa.

### A.2 (Decisión pendiente, no bloqueante) Destino por nota
- El modelo `AjusteFactura` **no guarda** a dónde fue cada nota (factura o saldo a favor).
- Mostrarlo por nota exige **agregar el campo al contrato** del ajuste y escribirlo en la
  transacción. Es cambio de contrato: se consulta a BRIXO antes de hacerlo.
- **Recomendación:** no tocarlo ahora. La sección ya dice el hecho (monto acreditado) y el
  saldo a favor se ve en la ficha del proveedor.

---

## 3. Pieza B — Rastro tocable proveedor → factura

### B.1 Fila del movimiento
- **Archivo:** `app/src/main/java/com/app/administradorfarmadon/compras/ui/componentes/proveedores/PanelEstadoCuentaProveedor.kt`
- **Cambio:** parámetro nuevo `onAbrirFacturaOrigen: (String) -> Unit = {}`.
- En la lista de movimientos (`historialSaldoAFavor`): si `movimiento.facturaId` no está
  vacío, la fila se puede tocar (indicador tipo chevron). Si está vacío, la fila queda
  estática, sin señales de acción.
- **Criterio:** nunca una fila "tocable" que no haga nada.

### B.2 Cadena de paso (Padre → Hijos)
1. `PanelDetalleProveedor.kt` — recibe `onAbrirFacturaOrigen` y lo pasa a la sección de saldo.
2. `PestanaProveedores.kt` — lo recibe y lo pasa en **las dos** ramas (compacta y dos columnas).
3. `ComprasScreen.kt` — lambda que:
   - cambia a la pestaña Facturas (`viewModel.seleccionarTab("CUENTAS")`),
   - selecciona la factura (`viewModel.seleccionarFactura(id)`),
   - cierra la ficha del proveedor (el método que ya usa la pantalla para deseleccionar).

### B.3 Comportamiento esperado
- Tocar el movimiento abre **esa** factura, con la pestaña correcta y el proveedor cerrado.
- Si la factura no está en el mes cargado, el detalle ya soporta mostrarla con el aviso
  de "fuera del filtro" (comportamiento existente).

---

## 4. Orden de ejecución

1. **A.1** → compilar.
2. **B.1 + B.2** → compilar.
3. Verificación manual (abajo).
4. Cierre.

---

## 5. Verificación (tres casos reales)

| Caso | Qué se mira |
|---|---|
| Nota parcial | Total de notas = monto; deuda baja; unidades acreditadas por línea; no aparece duplicado en datos |
| Nota que cubre todo | Estado "cubierta por notas"; botones de pago y nota apagados; un solo mensaje |
| Anulación con nota previa | El diálogo de anulación descuenta lo ya acreditado; no devuelve dos veces |
| Enlace desde proveedor | Tocar el movimiento abre la factura correcta; sin `facturaId` la fila no es tocable |

---

## 6. Riesgos y mitigaciones

| Riesgo | Mitigación |
|---|---|
| Cambiar de pestaña con la factura fuera del mes | El detalle ya la mantiene con aviso de "fuera del filtro" |
| Fila tocable sin destino | Solo se habilita con `facturaId` no vacío |
| Duplicar cálculos de saldo | Todo sale de `FacturaCompra` y `Proveedor` (SSOT); no se recalcula a mano |
| Retirar una fila que alguien lee | El mismo dato queda en la sección "NOTAS DE CRÉDITO" con total |

---

## 7. Reglas del `AGENTS.md` que aplica

- **R25 (Padre-Hijos / SSOT):** el detalle de notas sale de `factura.ajustesFactura`; el
  saldo, de `historialSaldoAFavor`. Cero listas paralelas.
- **R23 (código limpio):** componente y fila dedicados, KDoc en lo que se crea o cambia.
- **R6:** al retirar la fila duplicada, se borra lo que reemplaza (sin código muerto).
- **R18 / F7:** una sola acción por fila, sin mensajes repetidos ni botones duplicados.
- **Apple:** tarjeta limpia, tipografía del sistema, chevron únicamente cuando hay acción.
- **R3:** si no hay notas, no se dibuja la sección; si un movimiento no tiene factura, no
  se ofrece un enlace falso.

---

## 8. Definición de terminado

- [x] Una sola sección de notas, con su total.
- [x] Sin fila duplicada en los datos de la factura.
- [x] Movimiento de saldo a favor tocable → abre la factura de origen.
- [x] Fila no tocable cuando no hay factura.
- [x] Compila.
- [ ] Los tres casos revisados (parcial, total, anulación con nota).
- [x] Sin código muerto ni mensajes duplicados.

---

## 9. Fuera de alcance (no se toca en este plan)

- Cambiar el contrato de `AjusteFactura` para guardar el destino por nota (requiere BRIXO).
- Rediseñar el diálogo de nota de crédito o su recibo.
- Impresión / PDF de la nota.
- Tests automáticos (el set de tests del proyecto no compila hoy por desfases previos).

---

## 10. Ejecución (28 oct 2026)

**Pieza A.1 — hecha.** `SeccionDatosFactura.kt` ya no repite el total de notas: el desglose
muestra papel, efectivo, abonado y saldo; el total acreditado vive **una sola vez** en la
sección "NOTAS DE CRÉDITO" del historial (`SeccionHistorialPagos.kt`).

**Pieza B — hecha y encadenada.**
- `PanelEstadoCuentaProveedor.kt`: cada movimiento con `facturaId` **cargado** es tocable y
  muestra chevron; con el toque del módulo (`toqueApple`), no con la onda de Android.
- `PanelDetalleProveedor.kt` → `PestanaProveedores.kt` (compacta y dos columnas) → `ComprasScreen.kt`:
  el toque cambia a Facturas, selecciona esa factura y cierra la ficha del proveedor.

**Verificado en código**
- La guarda de la fila usa `facturasProveedor`, que es un subconjunto de `state.facturas`; por
  eso la factura abierta siempre existe en pantalla y **nunca** aparece el aviso falso de
  "el comprobante ya no existe".
- La pestaña Facturas mantiene el detalle aunque la factura quede fuera del mes o del filtro,
  con su aviso de contexto.
- `:app:compileDebugKotlin` y `:app:assembleDebug` en verde; APK instalado en la tablet.

**Sin verificar (y por qué)**
- La revisión visual en la tablet quedó bloqueada: el equipo está en la pantalla de bloqueo con
  PIN y no se puede desbloquear por cable (las capturas salen en negro por ser pantalla segura).
  Se retoma en cuanto BRIXO desbloquee la tablet.

**Residual honesto (no rompe nada)**
- El enlace solo aparece si la factura está dentro de las **últimas 100 facturas** que la
  pantalla mantiene cargadas. Una nota de crédito sobre una factura más antigua no muestra
  chevron (fila estática, sin promesa falsa). Abrirlo exigiría leer la factura por id.

**Sigue pendiente de BRIXO**
- A.2: guardar a dónde fue cada nota (factura o saldo a favor) dentro del contrato del ajuste.
