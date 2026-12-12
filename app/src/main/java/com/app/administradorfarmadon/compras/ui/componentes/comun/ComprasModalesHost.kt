package com.app.administradorfarmadon.compras.ui.componentes.comun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.app.administradorfarmadon.compras.logica.ComprasUiState
import com.app.administradorfarmadon.compras.logica.ComprasViewModel
import com.app.administradorfarmadon.compras.pagos.logica.EtiquetaMetodoPago
import com.app.administradorfarmadon.compras.ui.componentes.cuentas.DialogoAnularFactura
import com.app.administradorfarmadon.compras.ui.componentes.cuentas.DialogoNotaCredito
import com.app.administradorfarmadon.compras.ui.componentes.cuentas.DialogoProrrogarVencimiento
import com.app.administradorfarmadon.compras.ui.componentes.cuentas.PanelRegistrarPago
import com.app.administradorfarmadon.compras.ui.componentes.reposicion.DialogoErrorEnvioPedido
import com.app.administradorfarmadon.compras.ui.componentes.reposicion.RecepcionMercaderiaCargando
import com.app.administradorfarmadon.compras.ui.componentes.reposicion.RecepcionMercaderiaPanel

/**
 * Host de modales y diálogos globales del módulo de compras (R5, R14, R25).
 *
 * Responsabilidad única:
 * Renderizar de forma desacoplada los diálogos y paneles flotantes de compras
 * según el estado vigente ([ComprasUiState]), delegando los eventos en [ComprasViewModel].
 *
 * La recepción de mercadería ya no es un diálogo: se dibuja como pantalla completa
 * dentro del contenedor raíz de compras.
 */
@Composable
fun ComprasModalesHost(
    state: ComprasUiState,
    saldoYaAcreditadoFacturaAnular: Double,
    viewModel: ComprasViewModel,
    simboloMoneda: String = state.simboloMoneda,
    onRegistrarNuevoProducto: (proveedorId: String, proveedorNombre: String) -> Unit = { _, _ -> }
) {
    // Al cambiar de sucursal/contexto real (incremento de generacionContextoActual), se cierran los diálogos.
    // Usamos contextoPrevio para que NO se cierren indebidamente al entrar en composición o al regresar de una navegación (R10, R22).
    var contextoPrevio by remember { mutableIntStateOf(viewModel.generacionContextoActual) }
    LaunchedEffect(viewModel.generacionContextoActual) {
        if (contextoPrevio != viewModel.generacionContextoActual) {
            contextoPrevio = viewModel.generacionContextoActual
            if (state.mostrarDialogoProveedor) viewModel.cerrarDialogoProveedor()
            if (state.facturaParaProrrogaId != null) viewModel.cerrarDialogoProrroga()
            if (state.facturaParaNotaCreditoId != null) viewModel.cerrarDialogoNotaCredito()
            if (state.facturaParaAnularId != null) viewModel.cerrarDialogoAnularFactura()
            if (state.facturaParaAbonarId != null) viewModel.cerrarDialogoAbono()
            if (state.mostrarRecepcionMercaderia) viewModel.cerrarRecepcionMercaderia()
            if (state.dialogoErrorEnvio != null) viewModel.cerrarDialogoErrorEnvio()
        }
    }

    // 1. Diálogo de Prorrogar Vencimiento de Factura
    state.facturaParaProrrogaId?.let { id ->
        val facturaViva = state.facturas.find { it.id == id }
        if (facturaViva != null) {
            DialogoProrrogarVencimiento(
                factura = facturaViva,
                estadoFactura = facturaViva.estadoPago,
                procesando = state.procesandoProrroga,
                errorProrroga = state.errorProrroga,
                onDismiss = { viewModel.cerrarDialogoProrroga() },
                onConfirmarProrroga = { nf, mot ->
                    viewModel.prorrogarVencimientoFactura(facturaViva.id, nf, mot)
                }
            )
        } else {
            LaunchedEffect(id) { viewModel.cerrarDialogoProrroga() }
        }
    }

    // 3. Diálogo de Registro de Nota de Crédito
    state.facturaParaNotaCreditoId?.let { id ->
        val facturaViva = state.facturas.find { it.id == id }
        if (facturaViva != null) {
            DialogoNotaCredito(
                factura = facturaViva,
                facturasTodas = state.facturas,
                procesando = state.procesandoNotaCredito,
                estadoFactura = facturaViva.estadoPago,
                autorizadoPlata = viewModel.esUsuarioAutorizadoPlata,
                errorNotaCredito = state.errorNotaCredito,
                simboloMoneda = simboloMoneda,
                onDismiss = { viewModel.cerrarDialogoNotaCredito() },
                onConfirmarNota = { num, monto, motivo, prodId, prodNombre, lote, cant, lineas ->
                    viewModel.registrarNotaCredito(
                        facturaViva.id,
                        num,
                        monto,
                        motivo,
                        prodId,
                        prodNombre,
                        lote,
                        cant,
                        lineas
                    )
                }
            )
        } else {
            LaunchedEffect(id) { viewModel.cerrarDialogoNotaCredito() }
        }
    }

    // 4. Diálogo informativo de Error en Envío de Pedido
    state.dialogoErrorEnvio?.let { mensaje ->
        DialogoErrorEnvioPedido(
            mensaje = mensaje,
            onDismiss = { viewModel.cerrarDialogoErrorEnvio() }
        )
    }

    // 5. Diálogo de Anular Factura de Compra (SSOT R25)
    state.facturaParaAnularId?.let { id ->
        val fact = state.facturas.find { it.id == id }
        if (fact != null) {
            // El medio de devolución sale del catálogo real de la sede, no de una
            // lista fija: si la sede usa Yape, Plin o transferencia, aparece eso.
            val metodosDevolucion = remember(state.metodosPago) {
                state.metodosPago
                    .filter { EtiquetaMetodoPago.esValidaParaProveedor(it) }
                    .map { EtiquetaMetodoPago.nombreCorto(EtiquetaMetodoPago.deInstancia(it)) }
                    .distinctBy { it.lowercase() }
            }
            DialogoAnularFactura(
                factura = fact,
                lineas = state.lineasAnulacion,
                cargandoLineas = state.cargandoLineasAnulacion,
                procesando = state.procesandoAnulacion,
                autorizadoPlata = viewModel.esUsuarioAutorizadoPlata,
                errorAnulacion = state.errorAnulacion,
                saldoYaAcreditado = saldoYaAcreditadoFacturaAnular,
                simboloMoneda = simboloMoneda,
                metodosDevolucion = metodosDevolucion,
                onDismiss = { viewModel.cerrarDialogoAnularFactura() },
                onConfirmar = { motivo, plata, metodo, referencia, conDevolucion, devolverRetenidas ->
                    viewModel.confirmarAnulacionFactura(
                        motivo,
                        plata,
                        metodo,
                        referencia,
                        conDevolucion,
                        devolverRetenidas
                    )
                },
                // Camino de salida cuando la compra ya se vendió en parte: se cierra la
                // anulación y se abre la nota de crédito por lo que sí se devuelve (R22).
                onIrANotaCredito = { factura ->
                    viewModel.cerrarDialogoAnularFactura()
                    viewModel.abrirDialogoNotaCredito(factura)
                }
            )
        } else {
            LaunchedEffect(id) { viewModel.cerrarDialogoAnularFactura() }
        }
    }

    // 6. Pantalla completa de Recepción de Mercadería (no es un diálogo)
    state.pedidoParaRecepcionar?.let { pedido ->
        if (state.mostrarRecepcionMercaderia) {
            val pedidoEnAbiertos = state.pedidosAbiertos.find { it.id == pedido.id }
            val pedidoVivo = pedidoEnAbiertos ?: pedido
            val miIdentificador = remember {
                com.app.administradorfarmadon.compras.modelo.identificadorPresenciaActual()
            }
            val ahoraMs = com.app.administradorfarmadon.compartido.logica.HoraServidor.ahoraMs()
            val presenciaAjena = if (pedidoVivo.presenciaAjenaActiva(miIdentificador, ahoraMs)) {
                pedidoVivo.recepcionEditandoPor.ifBlank { "Otro usuario" }
            } else null

            val ordenRemovidaDeAbiertos = !state.pedidosAbiertosCargando &&
                state.pedidosAbiertosError == null &&
                pedidoEnAbiertos == null

            if (state.cargandoIndiceRecepcion) {
                RecepcionMercaderiaCargando()
            } else {
                // Estricto por ID: con nombres duplicados, el nombre pinta saldo ajeno.
                val proveedorRecepcion = state.proveedores.firstOrNull {
                    it.id.isNotBlank() && it.id == pedido.proveedorId
                }
                RecepcionMercaderiaPanel(
                    pedido = pedido,
                    facturaExistente = state.facturaRecepcionExistente,
                    procesando = state.procesandoRecepcion,
                    indiceLotes = state.indiceLotesOrden,
                    presenciaAjena = presenciaAjena,
                    saldoAFavorDisponible = proveedorRecepcion?.saldoAFavor ?: 0.0,
                    // El detalle nace del mismo historial del proveedor: cada
                    // nota con su origen, fecha y responsable.
                    creditosSaldoAFavor =
                        proveedorRecepcion?.calcularCreditosDisponibles().orEmpty(),
                    metodosPago = state.metodosPago,
                    facturasExistentes = state.facturas,
                    catalogoProductos = state.todosLosProductos,
                    categorias = state.categoriasProducto,
                    errorServidor = state.errorRecepcion,
                    errorIndiceLotes = state.errorIndiceLotes,
                    mostrarAvisoOrdenCerrada = state.mostrarAvisoOrdenCerrada || ordenRemovidaDeAbiertos,
                    mostrarAvisoOrdenActualizada = !ordenRemovidaDeAbiertos && (state.mostrarAvisoOrdenActualizada || (pedidoVivo.version > pedido.version)),
                    onActualizarOrden = { viewModel.actualizarRecepcion(pedido.id) },
                    nuevoProductoRecienCreado = state.nuevoProductoParaRecepcion,
                    onConsumirNuevoProducto = { viewModel.consumirNuevoProductoRecepcion() },
                    onRegistrarNuevoProducto = onRegistrarNuevoProducto,
                    onDismiss = { viewModel.cerrarRecepcionMercaderia() },
                    simboloMoneda = simboloMoneda,
                    onAsentarRecepcion = { numFact, condPago, fVencPago, fEmisionPapel, montFact, pagado, metodoPago, pagosRec, saldoUsado, itemsRec, cerrarConAj, notasActa, causaDif, detalleDif, faltantesDescartados ->
                        viewModel.asentarRecepcionPedido(
                            pedido.id, numFact, condPago, fVencPago, fEmisionPapel, montFact,
                            pagado, metodoPago, pagosRec, saldoUsado, itemsRec, cerrarConAj, notasActa,
                            causaDif, detalleDif, faltantesDescartados
                        )
                    }
                )
            }
        }
    }

    // 7. Panel de Registrar Pago / Abono
    state.facturaParaAbonarId?.let { id ->
        val facturaViva = state.facturas.find { it.id == id }
        if (facturaViva != null) {
            PanelRegistrarPago(
                factura = facturaViva,
                metodosPago = state.metodosPago,
                procesando = state.procesandoPago,
                estadoFactura = facturaViva.estadoPago,
                mensajeError = state.errorAbono ?: state.mensajeError,
                simboloMoneda = simboloMoneda,
                onFacturaInvalida = { explicacion ->
                    viewModel.cerrarDialogoAbonoConExplicacion(explicacion)
                },
                onVolver = { viewModel.cerrarDialogoAbono() },
                onGuardar = { m, met, num, pagos ->
                    viewModel.registrarAbonoFactura(facturaViva.id, m, met, num, pagos)
                }
            )
        } else {
            LaunchedEffect(id) { viewModel.cerrarDialogoAbono() }
        }
    }
}
