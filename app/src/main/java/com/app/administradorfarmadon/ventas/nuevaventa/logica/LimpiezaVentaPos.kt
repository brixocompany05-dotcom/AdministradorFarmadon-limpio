package com.app.administradorfarmadon.ventas.nuevaventa.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta

/**
 * Deja la pantalla lista para una venta nueva sin arrastrar rastros de la anterior.
 *
 * Es la ÚNICA limpieza del contrato de venta: carrito, cliente, descuento, pagos,
 * huella de idempotencia y avisos. La usan vaciar y la recuperación del borrador
 * para que ningún campo viejo se reutilice por error (R14/R25).
 *
 * No toca la caja, los métodos de pago, la configuración de la sede ni la venta
 * ya confirmada (`ventaExitosa` se conserva): esos datos se gobiernan aparte.
 */
internal fun NuevaVentaUiState.limpiarVentaActual(): NuevaVentaUiState = copy(
    carrito = emptyList(),
    mapaDisponibilidad = emptyMap(),
    alertaItemProducto = null,
    cliente = ClienteDeVenta(),
    cuentaSaldoCentimos = 0L,
    cuentaLimiteCentimos = 0L,
    cuentaPermiteFiado = false,
    cuentaProximoVencimientoMs = 0L,
    cuentaCargando = false,
    descuento = 0.0,
    resultadoConsultaDoc = null,
    mostrarOverlayCobro = false,
    mostrarDialogoDescuento = false,
    lineasPago = emptyList(),
    idempotenciaIdActual = "",
    pausaOrigenId = "",
    ventaEnDuda = false,
    consultandoVentaEnDuda = false,
    busquedaTexto = "",
    buscando = false,
    resultadosBusqueda = emptyList(),
    busquedaTruncada = false,
    busquedaSinResultados = false,
    itemEliminadoParaDeshacer = null,
    tokenDeshacerItem = 0L,
    carritoVaciadoParaDeshacer = null,
    descuentoVaciadoParaDeshacer = 0.0,
    clienteVaciadoParaDeshacer = null,
    lineasPagoVaciadoParaDeshacer = null,
    tokenDeshacerVaciar = 0L,
    error = null,
    errorFrescura = null,
    mensajeExito = null,
    imprimiendoTicket = false,
    mensajeImpresion = null,
    errorImpresion = null,
    vaciandoCarrito = false
)
