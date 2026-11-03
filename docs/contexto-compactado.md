# Contexto compactado — Compras (Nota de crédito y Anulación)

> Handoff para retomar sin releer la conversación. Última actualización: 28 oct 2026, 13:55 (America/Lima).

## 1. Entorno

- Proyecto: `C:\Users\braya\AndroidStudioProjects\AdministradorFarmadon-limpio-main` (Kotlin + Compose).
- Compilar: `.\gradlew.bat :app:compileDebugKotlin` · APK: `:app:assembleDebug` · Tablet por adb inalámbrico.
- Prohibido: comandos git, escanear todo el proyecto (R24), pisar archivos de otro trabajador (R27).
- Diseño: Apple ("EstiloApple"), limpio, profesional, sin look Android. Nada a medias.

## 2. Preferencias de BRIXO

- Respuestas cortas y precisas, sin detalle de código salvo que lo pida.
- Cada revisión: primero lo que ya está bien, luego puntos reales con ejemplo del día a día y solución concreta.
- Si algo se rompe o hay callejón sin salida, la pantalla debe ofrecer la salida (no solo el aviso).
- Nada de APIs pagas para consultar RUC.

## 3. Veredictos dados

| Módulo | Veredicto |
|---|---|
| Pedidos a proveedor | Apto (ventana de 50 con paginación aceptada) |
| Recepción (completa y parcial) | Apto |
| Historial de pedidos | Apto |
| Proveedores (alta, edición, archivo) | Apto |
| **Nota de crédito** | **Apto a producción** |
| **Anular factura** | **Terminado; falta certificar build** (bloqueo ajeno) |

## 4. Nota de crédito — cerrado

**Motor verificado:** una sola transacción (factura + proveedor + orden + bitácora), idempotencia por operación/huella/número, aislamiento farmacia-sede, factura anulada bloqueada, topes de monto y de unidades por línea/lote, crédito a favor = aumento del exceso pagado (no se infla), historial con responsable.

**Cambios de esta sesión**
- `DialogoNotaCredito.kt`: número sugerido ya no bloquea entre proveedores distintos (se compara solo con el mismo proveedor); monto nace **vacío** (el botón "Todo" sigue a un toque); vista previa solo con monto real; botón dice el monto exacto; aviso cuando el motivo implica salida física ("la mercadería se descuenta desde el lote").
- `ComprasConsultas.kt`: `numeroNotaYaRegistrada()` (regla única, compara por proveedor).
- `CatalogoMotivosNotaCredito.kt`: `exigeSalidaFisica()`.
- `SeccionDatosFactura.kt` / `SeccionHistorialPagos.kt`: sin fila duplicada; total de notas una sola vez y sección oculta si no hay notas.
- `PanelEstadoCuentaProveedor.kt` + cadena hasta `ComprasScreen.kt`: movimiento de saldo tocable → abre factura de origen (`toqueApple`, no onda Android).
- `SaldoAFavorFirestore.kt`: el ingreso por anulación guarda `facturaId` (movimiento enlazable).

**Residuales**
- Enlace solo para facturas dentro de las últimas 100 cargadas.
- El servidor dedupe por factura, no por proveedor (la pantalla sí).
- Sin tests automáticos (el source set de tests no compila por desfases previos).
- A.2 pendiente de decisión: guardar a dónde fue cada nota (factura o saldo a favor) exige cambiar el contrato de `AjusteFactura`.

## 5. Anular factura — terminado en código

**Lógica de negocio implementada**
1. **Re-facturar tras anular** (Camino 2, error de papel/duplicado): la recepción se marca `comprobanteAnulado`; la orden vuelve a estar pendiente de papel. En Historial aparece aviso, insignia "Comprobante anulado" y botón **"Registrar comprobante correcto"**; al anexar el nuevo comprobante la marca se limpia.
2. **Devolución parcial con salida real**: si ya no quedan unidades en estante, el Camino 1 queda bloqueado y una tarjeta explica el hecho con el botón **"Registrar nota de crédito"**, que cierra la anulación y abre la nota de la misma factura.
3. Mensajes en singular/plural, resumen "QUEDARÁ ESCRITO" coherente, mensaje de éxito con el siguiente paso.

**Archivos tocados**
- Datos: `AnulacionFacturaRepository.kt`, `ResultadoAnulacionFactura.kt`, `AnexarFacturaPedidoRepository.kt`, `RecepcionContrato.kt`, `PedidosLecturaDatos.kt`, `SaldoAFavorFirestore.kt`.
- Lógica: `ModelosCompras.kt` (`RecepcionEntrega.comprobanteAnulado`), `HistorialPedidosLogica.kt`, `CatalogoMotivosNotaCredito.kt`, `ComprasConsultas.kt`.
- UI: `DialogoAnularFactura.kt`, `ReposicionDetallePedidoRealizado.kt`, `DialogoNotaCredito.kt`, `ComprasModalesHost.kt`, `PanelEstadoCuentaProveedor.kt`.

**Verificado en tablet (capturas)**
- `docs/mockups/anular-devolucion-bloqueada.png` — bloqueo con la tarjeta y el botón.
- `docs/mockups/anular-a-nota-credito.png` — el botón abre la nota de crédito de la misma factura.
- **No se ejecutó una anulación real** (dato del usuario); el flujo de re-facturar está verificado en código.

## 6. Bloqueo actual (R27)

El proyecto **no compila** por una refactorización en curso en otro módulo (no tocar):
- `inventario/crearproductogeneral/ui/CrearProductoGeneralScreen.kt` — errores de sintaxis y referencias a secciones aún no creadas (`SeccionIdentificacionApple`, etc.).
- `inventario/crearproductogeneral/ui/componentes/FormularioCrearProductoApple.kt` — `BotonAyudaIa` privada, `contenido`/`unidad` sin resolver.
- Estado: archivos modificados por otro trabajador minutos atrás; la tablet tiene instalada la versión funcional (falta solo el último retoque visual: botón sólido y "1 unidad").

## 7. Próximos pasos al retomar

1. Esperar a que termine la refactorización ajena → `:app:compileDebugKotlin` y `:app:assembleDebug` → instalar.
2. Probar una anulación real en datos de prueba: Camino 2 → Historial → "Registrar comprobante correcto"; y Camino 1 con unidades vendidas → botón a nota de crédito.
3. Decidir A.2 (destino por nota) si se quiere mostrar en la factura.
4. Opcional: tests del cálculo de anulación/nota (hoy sin red de seguridad).

## 8. Reglas vivas

- R24 inspección quirúrgica · R25 Padre-Hijos/SSOT · R27 no pisar trabajo ajeno · R28 solo internet/sesión/permiso son errores aceptables.
- Ante build roto en archivo ajeno: parar, reportar y no "arreglar a escondidas".
