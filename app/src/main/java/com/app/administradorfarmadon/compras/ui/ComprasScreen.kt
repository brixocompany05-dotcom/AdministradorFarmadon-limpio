package com.app.administradorfarmadon.compras.ui

import androidx.activity.compose.BackHandler
import androidx.navigation.NavController
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.app.administradorfarmadon.compras.logica.ComprasViewModel
import com.app.administradorfarmadon.compras.logica.calcularDerivadosCompras
import com.app.administradorfarmadon.compras.ui.componentes.comun.ComprasModalesHost
import com.app.administradorfarmadon.compras.ui.componentes.comun.ComprasTopBar
import com.app.administradorfarmadon.compras.ui.componentes.cuentas.PestanaCuentasPorPagar
import com.app.administradorfarmadon.compras.ui.componentes.historial.PestanaHistorialPedidos
import com.app.administradorfarmadon.compras.ui.componentes.proveedores.PestanaProveedores
import com.app.administradorfarmadon.compras.ui.componentes.reposicion.PestanaReposicion
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Pantalla principal del módulo de compras (R5, R14).
 *
 * Responsabilidad única:
 * Orquestar la vista de nivel superior de Compras, coordinando la barra superior,
 * las pestañas activas, los modales globales y la propagación de eventos al [ComprasViewModel].
 * No realiza cálculos de negocio ni persiste datos directamente.
 */
@Composable
fun ComprasScreen(
    viewModel: ComprasViewModel,
    pestanaInicial: String? = null,
    navController: NavController? = null,
    onNavigateToCrearProducto: ((proveedorId: String, proveedorNombre: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()
        val state by viewModel.uiState.collectAsStateWithLifecycle()
        val snackbarHostState = remember { SnackbarHostState() }

        // Escucha si regresamos de la pantalla canónica de "nuevo_producto" con un ID recién creado
        val backStackEntry = navController?.currentBackStackEntry
        val nuevoProdIdFlow = backStackEntry?.savedStateHandle?.getStateFlow<String?>("nuevoProductoIdParaRecepcion", null)
        val nuevoProdId by nuevoProdIdFlow?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(null) }

        LaunchedEffect(nuevoProdId) {
            val prodId = nuevoProdId
            if (!prodId.isNullOrBlank()) {
                backStackEntry?.savedStateHandle?.remove<String>("nuevoProductoIdParaRecepcion")
                viewModel.incorporarNuevoProductoARecepcion(prodId)
            }
        }
        // Con pedido abierto (detalle de proveedor) las pestañas se ocultan para
        // dar pantalla completa; al volver reaparecen solas.
        var pestanasOcultas by remember { mutableStateOf(false) }

        LaunchedEffect(pestanaInicial) {
            if (!pestanaInicial.isNullOrBlank()) {
                val tab = when (pestanaInicial.uppercase()) {
                    "PROVEEDORES", "COMPRAS_PROVEEDORES", "INVENTARIO_PROVEEDORES", "COMPRAS_DISTRIBUIDORES" -> "PROVEEDORES"
                    "CUENTAS", "CUENTAS_POR_PAGAR", "COMPRAS_FACTURAS", "FACTURAS" -> "CUENTAS"
                    else -> "REPOSICION"
                }
                viewModel.seleccionarTab(tab)
            }
        }

        // BackHandler: solo intercepta si hay algo que cerrar (teclado o diálogo).
        val focusManagerCompras = LocalFocusManager.current
        val keyboardControllerCompras = LocalSoftwareKeyboardController.current
        val densityCompras = LocalDensity.current
        val isKeyboardVisibleCompras = WindowInsets.ime.getBottom(densityCompras) > 0
        val hayDialogoCompras = state.dialogoErrorEnvio != null ||
            state.mostrarDialogoProveedor ||
            state.facturaParaAnularId != null ||
            state.facturaParaAbonarId != null ||
            state.facturaParaNotaCreditoId != null ||
            state.facturaParaProrrogaId != null ||
            state.mostrarRecepcionMercaderia ||
            state.productoPendienteConfirmar != null

        BackHandler(enabled = isKeyboardVisibleCompras || hayDialogoCompras) {
            when {
                isKeyboardVisibleCompras -> { keyboardControllerCompras?.hide(); focusManagerCompras.clearFocus(force = true) }
                state.dialogoErrorEnvio != null -> viewModel.cerrarDialogoErrorEnvio()
                state.mostrarDialogoProveedor -> if (!state.guardandoProveedor) viewModel.cerrarDialogoProveedor()
                state.facturaParaAnularId != null -> if (!state.procesandoAnulacion) viewModel.cerrarDialogoAnularFactura()
                state.facturaParaAbonarId != null -> if (!state.procesandoPago) viewModel.cerrarDialogoAbono()
                state.facturaParaNotaCreditoId != null -> if (!state.procesandoNotaCredito) viewModel.cerrarDialogoNotaCredito()
                state.facturaParaProrrogaId != null -> if (!state.procesandoProrroga) viewModel.cerrarDialogoProrroga()
                state.mostrarRecepcionMercaderia -> if (!state.procesandoRecepcion) viewModel.cerrarRecepcionMercaderia()
                state.productoPendienteConfirmar != null -> viewModel.descartarAdicionExtra()
                else -> { /* quiet: sin navegación forzada, deja que el sistema decida */ }
            }
        }

        // Derivados de negocio calculados limpiamente en la capa lógica
        val derivados = remember(
            state.todosLosProductos,
            state.proveedores,
            state.busquedaQuery,
            state.pedidosAbiertos,
            state.pedidosPorProveedor,
            state.proveedorSeleccionadoId,
            state.facturas,
            state.facturaParaAnular
        ) {
            calcularDerivadosCompras(state)
        }

        val provSel = derivados.proveedorSeleccionado
        val factSel = state.facturaSeleccionada

        // Deselección real: solo cuenta un id con contenido. Un id vacío ("") es un
        // cierre normal de la ficha, no un retiro remoto, y jamás puede disparar el
        // aviso falso de "ya no existe" (R3, R19, F5).
        LaunchedEffect(state.cargando, state.proveedorSeleccionadoId, provSel) {
            if (!state.cargando && !state.proveedorSeleccionadoId.isNullOrBlank() && provSel == null) {
                viewModel.deseleccionarProveedorPorRetiroRemoto()
            }
        }
        LaunchedEffect(state.cargando, state.facturaSeleccionadaId, factSel) {
            if (!state.cargando && !state.facturaSeleccionadaId.isNullOrBlank() && factSel == null) {
                viewModel.deseleccionarFacturaPorRetiroRemoto()
            }
        }

        val hayModalAbierto = state.facturaParaAbonarId != null ||
            state.facturaParaProrrogaId != null ||
            state.facturaParaNotaCreditoId != null ||
            state.facturaParaAnular != null ||
            state.mostrarRecepcionMercaderia ||
            state.mostrarDialogoProveedor ||
            state.dialogoErrorEnvio != null

        LaunchedEffect(state.mensajeExito, state.mensajeError, state.mensajeInfo, hayModalAbierto) {
            state.mensajeExito?.let { texto ->
                viewModel.consumirMensajeExito()
                snackbarHostState.showSnackbar(texto)
            }
            if (!hayModalAbierto) {
                state.mensajeError?.let { texto ->
                    viewModel.consumirMensajeError()
                    snackbarHostState.showSnackbar(texto)
                }
            }
            state.mensajeInfo?.let { texto ->
                viewModel.consumirMensajeInfo()
                snackbarHostState.showSnackbar(texto)
            }
        }

        Box(Modifier.fillMaxSize()) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = EstiloApple.fondoAgrupado,
                modifier = modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)
            ) { paddingValues ->
                Column(Modifier.fillMaxSize().padding(paddingValues)) {
                    // Barra superior: selector de tabs y banners de conexión/notificación
                    ComprasTopBar(
                        tabSeleccionada = state.tabSeleccionada,
                        pestanasOcultas = pestanasOcultas,
                        errorEscucha = state.errorEscucha,
                        envioExitosoNumeroOrden = state.envioExitosoNumeroOrden,
                        envioExitosoProveedor = state.envioExitosoProveedor,
                        unidadesExitoEnvio = state.unidadesExitoEnvio,
                        envioExitosoEstado = state.envioExitosoEstado,
                        medidaAdaptativa = s,
                        onTabSeleccionada = { viewModel.seleccionarTab(it) },
                        onReintentarEscuchas = {
                            viewModel.reintentarEscuchas()
                            viewModel.reintentarSincronizacionCarrito()
                        },
                        onConsumirEnvioExitoso = { viewModel.consumirEnvioExitoso() }
                    )

                    // Contenido principal según la pestaña activa
                    Box(Modifier.weight(1f).fillMaxWidth().background(EstiloApple.fondoAgrupado)) {
                        when (state.tabSeleccionada) {
                            "REPOSICION" -> PestanaReposicion(
                                productosAgrupadosPorProveedor = derivados.gruposPorProveedor,
                                pedidosActivos = derivados.pedidosActivos,
                                pedidosAbiertos = state.pedidosAbiertos,
                                proveedores = state.proveedores,
                                pedidosPorProveedor = state.pedidosPorProveedor,
                                contribuidoresCarrito = state.contribuidoresCarrito,
                                generacionContexto = viewModel.generacionContextoActual,
                                onModificarCantidadProducto = { prod, delta -> viewModel.modificarCantidadProducto(prod, delta) },
                                onModificarCantidadEnCarrito = { claveProv, prodId, delta ->
                                    viewModel.modificarCantidadEnCarritoProveedor(claveProv, prodId, delta)
                                },
                                onRealizarPedido = { viewModel.confirmarPedidoEnviado(it) },
                                onLimpiarPedidoProveedor = { viewModel.limpiarPedidoProveedor(it) },
                                onQuitarProductoDelCarrito = { claveProv, prodId -> viewModel.quitarProductoDelCarrito(claveProv, prodId) },
                                onMoverPedidoSinProveedor = { proveedor, guardarComoHabitual, onResultado ->
                                    viewModel.moverPedidoSinProveedorAProveedor(
                                        proveedor = proveedor,
                                        guardarComoHabitual = guardarComoHabitual,
                                        onResultado = onResultado
                                    )
                                },
                                onCrearProveedor = {
                                    viewModel.seleccionarTab("PROVEEDORES")
                                    viewModel.abrirDialogoCrearProveedor()
                                },
                                enviandoPedido = state.enviandoPedido,
                                enCaminoPorProducto = derivados.pedidosEnCamino,
                                productoPendienteConfirmar = state.productoPendienteConfirmar,
                                cantidadExtraPropuesta = state.cantidadExtraPropuesta,
                                onConfirmarAdicionExtra = { viewModel.confirmarAdicionExtra() },
                                onDescartarAdicionExtra = { viewModel.descartarAdicionExtra() },
                                onVincularProducto = { prod, prov, cant, onR -> viewModel.vincularProductoAProveedor(prod.id, prov, cant, onResultado = onR) },
                                onRecibirMercaderia = { viewModel.abrirRecepcionMercaderia(it) },
                                onCerrarConAjuste = { orden, onRes -> viewModel.cerrarOrdenConAjuste(orden.id, onResultado = onRes) },
                                onCancelarPedido = { pid, onRes -> viewModel.cancelarPedidoEnviado(pid, onResultado = onRes) },
                                onDescartarFaltantes = { orden, productoIds, onRes -> viewModel.descartarFaltantesPedido(orden.id, productoIds, onRes) },
                                anexandoFactura = state.anexandoFactura,
                                errorAnexarFactura = state.errorAnexarFactura,
                                onAnexarFactura = { pid, num, monto, cond, venc, emi, metodo, comp, causa ->
                                    viewModel.anexarFacturaAOrden(
                                        pedidoId = pid,
                                        numeroFactura = num,
                                        montoTotal = monto,
                                        condicionPago = cond,
                                        fechaVencimientoPago = venc,
                                        fechaEmisionPapel = emi,
                                        metodoPago = metodo,
                                        numeroComprobantePago = comp,
                                        causaDiferencia = causa
                                    )
                                },
                                listaState = viewModel.listaReposicion,
                                catalogoCargando = state.catalogoCargando,
                                catalogoError = state.catalogoError,
                                pedidosCargando = state.pedidosAbiertosCargando,
                                pedidosError = state.pedidosAbiertosError,
                                hayMasAbiertos = state.abiertosHayMas,
                                cargandoMasAbiertos = state.cargandoMasAbiertos,
                                errorMasAbiertos = state.errorMasAbiertos,
                                onCargarMasPedidos = { viewModel.cargarMasPedidosAbiertos() },
                                envioExitosoProveedor = state.envioExitosoProveedor,
                                unidadesExitoEnvio = state.unidadesExitoEnvio,
                                envioExitosoNumeroOrden = state.envioExitosoNumeroOrden,
                                envioExitosoEstado = state.envioExitosoEstado,
                                proveedoresConTrabajoPendiente = state.proveedoresConTrabajoPendiente,
                                simboloMoneda = state.simboloMoneda,
                                onReintentar = {
                                    viewModel.reintentarEscuchas()
                                    viewModel.reintentarSincronizacionCarrito()
                                },
                                onProveedorAbiertoChange = { pestanasOcultas = it },
                                onProveedorSeleccionadoChange = { viewModel.establecerProveedorAbiertoReposicion(it) }
                            )
                            "HISTORIAL" -> PestanaHistorialPedidos(
                                pedidosHistorialTotal = state.pedidosHistorialTotal,
                                simboloMoneda = state.simboloMoneda,
                                s = s,
                                generacionContexto = viewModel.generacionContextoActual,
                                cargando = state.historialCargando,
                                errorEscucha = state.historialError,
                                onReintentar = { viewModel.reintentarHistorial() },
                                cargandoMesPedidos = state.cargandoMesPedidos,
                                errorPedidosMes = state.errorPedidosMes,
                                horaConsultaMesMs = state.horaConsultaMesMs,
                                onSolicitarMesServidor = { anio, mes -> viewModel.cargarHistorialDelMes(anio, mes) },
                                onActualizarMesServidor = { anio, mes -> viewModel.actualizarHistorialDelMes(anio, mes) },
                                historialMesHayMas = state.historialMesHayMas,
                                totalHistorialMes = state.totalHistorialMes,
                                cargandoMasHistorial = state.cargandoMasHistorial,
                                errorMasHistorial = state.errorMasHistorial,
                                onCargarMasHistorial = { viewModel.cargarMasHistorial() },
                                busquedaHistorialQuery = state.busquedaHistorialQuery,
                                busquedaHistorialResultados = state.busquedaHistorialResultados,
                                busquedaHistorialCargando = state.busquedaHistorialCargando,
                                busquedaHistorialError = state.busquedaHistorialError,
                                onBuscar = { viewModel.buscarEnHistorial(it) },
                                onReintentarBusqueda = { viewModel.reintentarBusquedaHistorial() }
                            )
                            "PROVEEDORES" -> PestanaProveedores(
                                proveedores = derivados.proveedoresFiltradosDirectorio,
                                todosLosProveedores = state.proveedores,
                                proveedorSeleccionado = provSel,
                                deudaPendiente = derivados.deudaPendienteProveedor,
                                facturasPendientesCount = derivados.facturasPendientesCount,
                                productosDelProveedor = derivados.productosDelProveedorSeleccionado,
                                todosLosProductos = state.todosLosProductos,
                                pedidosAbiertos = state.pedidosAbiertos,
                                eliminandoProveedor = state.eliminandoProveedor,
                                procesandoSaldoAFavor = state.procesandoSaldoAFavor,
                                mostrarFormulario = state.mostrarDialogoProveedor,
                                proveedorEditando = state.proveedorEditando,
                                guardandoProveedor = state.guardandoProveedor,
                                errorGuardadoProveedor = state.errorGuardadoProveedor,
                                paisIso = state.paisIso,
                                onConsultarDocumento = { tipo, num, cb -> viewModel.consultarDocumentoProveedor(tipo, num, cb) },
                                onBuscarRuc = { num, cb -> viewModel.buscarRucProveedor(num, cb) },
                                onGuardarProveedor = { nom, ruc, cont, tel, em, dir, min ->
                                    viewModel.guardarProveedor(nom, ruc, cont, tel, em, dir, min)
                                },
                                onCerrarFormulario = { viewModel.cerrarDialogoProveedor() },
                                onSeleccionarProveedor = { viewModel.seleccionarProveedor(it) },
                                onCrearProveedor = { viewModel.abrirDialogoCrearProveedor() },
                                onEditarProveedor = { viewModel.abrirDialogoEditarProveedor(it) },
                                onDarDeBajaProveedor = { prov, nuevoProv, desvincular, cb ->
                                    viewModel.darDeBajaProveedor(prov, nuevoProv, desvincular, cb)
                                },
                                onReactivarProveedor = { prov, cb ->
                                    viewModel.reactivarProveedor(prov, cb)
                                },
                                onMigrarProductosLegados = { cb ->
                                    viewModel.migrarProductosLegadosCoincidencia(cb)
                                },
                                onAvisoContexto = { viewModel.avisarContextoVencido(it) },
                                onVincularProducto = { prod, prov, cant, onR -> viewModel.vincularProductoAProveedor(prod.id, prov, cant, onResultado = onR) },
                                onDesvincularProducto = { prod, onR -> viewModel.desvincularProductoDeProveedor(prod.id, onR) },
                                onDeclararSaldoPerdido = { monto, motivo, consumos, onComplete -> viewModel.declararSaldoPerdido(provSel?.id ?: "", monto, motivo, consumos, onComplete) },
                                facturasProveedor = derivados.facturasProveedor,
                                onAplicarCreditoFactura = { factId, consumos, notas, onComplete -> viewModel.aplicarCreditoAFactura(provSel?.id ?: "", factId, consumos, notas, onComplete) },
                                onRegistrarReembolso = { doc, consumos, motivo, onComplete -> viewModel.registrarReembolsoCredito(provSel?.id ?: "", doc, consumos, 0.0, motivo, onComplete) },
                                onAbrirFacturaOrigen = { facturaId ->
                                    // Rastro proveedor → factura de origen (Padre → Hijos):
                                    // pestaña Facturas, esa factura seleccionada y la ficha
                                    // del proveedor cerrada, en un solo gesto (R14, R25).
                                    viewModel.seleccionarTab("CUENTAS")
                                    viewModel.seleccionarFactura(facturaId)
                                    viewModel.seleccionarProveedor("")
                                },
                                listaState = viewModel.listaProveedores,
                                cargando = state.cargando,
                                errorEscucha = state.errorEscucha,
                                simboloMoneda = state.simboloMoneda
                            )
                            "CUENTAS" -> PestanaCuentasPorPagar(
                                facturas = state.facturas,
                                facturaSeleccionada = state.facturaSeleccionada,
                                filtroEstado = state.filtroEstadoFactura,
                                procesandoPago = state.procesandoPago,
                                procesandoNotaCredito = state.procesandoNotaCredito,
                                generacionContexto = viewModel.generacionContextoActual,
                                onSeleccionarFactura = { viewModel.seleccionarFactura(it) },
                                onCambiarFiltroEstado = { viewModel.setFiltroEstadoFactura(it) },
                                onAbrirDialogoAbono = { viewModel.abrirDialogoAbono(it) },
                                onAbrirDialogoNotaCredito = { viewModel.abrirDialogoNotaCredito(it) },
                                onAbrirDialogoProrroga = { viewModel.abrirDialogoProrroga(it) },
                                onAbrirDialogoAnular = { viewModel.abrirDialogoAnularFactura(it) },
                                listaState = viewModel.listaCuentas,
                                documentosConError = state.documentosFacturaConError,
                                cargando = state.facturasCargando,
                                errorEscucha = state.facturasError,
                                onReintentar = { viewModel.reintentarEscuchas() },
                                pedidos = state.pedidosHistorialTotal,
                                puedeVerPendientes = viewModel.esUsuarioAutorizadoPlata,
                                revisionEnCursoFacturaId = state.revisionEnCursoFacturaId,
                                onMarcarRevisada = { viewModel.marcarFacturaRevisada(it) },
                                facturasBusquedaExacta = state.facturasBusquedaExacta,
                                buscandoFacturaExacta = state.buscandoFacturaExacta,
                                errorBusquedaFacturaExacta = state.errorBusquedaFacturaExacta,
                                onBuscarFacturaExacta = { numero -> viewModel.buscarFacturaPorNumeroExacto(numero) },
                                onLimpiarBusquedaFacturaExacta = { viewModel.limpiarBusquedaFacturaExacta() },
                                simboloMoneda = state.simboloMoneda
                            )
                        }
                    }
                }
            }

            ComprasModalesHost(
                state = state,
                saldoYaAcreditadoFacturaAnular = derivados.saldoYaAcreditadoFacturaAnular,
                viewModel = viewModel,
                simboloMoneda = state.simboloMoneda,
                onRegistrarNuevoProducto = { provId, provNom ->
                    onNavigateToCrearProducto?.invoke(provId, provNom)
                }
            )
        }
    }
