package com.app.administradorfarmadon.compras.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.navigation.NavController
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.logica.ComprasViewModel
import com.app.administradorfarmadon.compras.logica.calcularDerivadosCompras
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ALTURA_DOCK_VIORA_DP
import com.app.administradorfarmadon.compras.ui.componentes.comun.ComprasModalesHost
import com.app.administradorfarmadon.compras.ui.componentes.comun.ComprasTopBar
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.compras.ui.componentes.cuentas.PestanaCuentasPorPagar
import com.app.administradorfarmadon.compras.ui.componentes.historial.PestanaHistorialPedidos
import com.app.administradorfarmadon.compras.ui.componentes.proveedores.PestanaProveedores
import com.app.administradorfarmadon.compras.ui.componentes.reposicion.PestanaReposicion
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import kotlinx.coroutines.delay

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
    mostrarSedesCompartidas: Boolean = false,
    onNavigateToCrearProducto: ((proveedorId: String, proveedorNombre: String) -> Unit)? = null,
    onNavigateToCrearProductoDesdeDemanda: ((nombreSugerido: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()
    // Conserva el lugar exacto de cada pestaña (scroll, filtros y subpestañas)
    // cuando la persona va a otra vista y regresa (R18, R32).
    val tabStateHolder = rememberSaveableStateHolder()
        val state by viewModel.uiState.collectAsStateWithLifecycle()
        var avisoCompra by remember { mutableStateOf<AvisoCompra?>(null) }
        var avisoCompraVisible by remember { mutableStateOf(false) }
        LaunchedEffect(avisoCompra) {
            if (avisoCompra != null) {
                avisoCompraVisible = true
                delay(3600)
                avisoCompraVisible = false
                delay(200)
                avisoCompra = null
            }
        }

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

        val nuevoProdDemandaFlow = backStackEntry?.savedStateHandle?.getStateFlow<String?>("nuevoProductoIdDesdeDemanda", null)
        val nuevoProdDemandaId by nuevoProdDemandaFlow?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(null) }

        LaunchedEffect(nuevoProdDemandaId) {
            val prodId = nuevoProdDemandaId
            if (!prodId.isNullOrBlank()) {
                backStackEntry?.savedStateHandle?.remove<String>("nuevoProductoIdDesdeDemanda")
                viewModel.completarCreacionDesdeDemanda(prodId)
            }
        }

        // La foto del catálogo nace con la app. Al volver a esta pantalla se
        // vuelve a leer, para que el producto recién creado salga en
        // «Vincular producto» y en «Sin proveedor» sin cerrar la app.
        val cicloCompras = LocalLifecycleOwner.current.lifecycle
        DisposableEffect(cicloCompras) {
            val alVolver = LifecycleEventObserver { _, evento ->
                if (evento == Lifecycle.Event.ON_RESUME) {
                    viewModel.refrescarCatalogoAlVolverAPantalla()
                }
            }
            cicloCompras.addObserver(alVolver)
            if (cicloCompras.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                viewModel.refrescarCatalogoAlVolverAPantalla()
            }
            onDispose { cicloCompras.removeObserver(alVolver) }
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
        val tecladoCompras = LocalVioraKeyboardController.current

        LaunchedEffect(
            state.tabSeleccionada,
            state.mostrarRecepcionMercaderia,
            state.facturaParaAbonarId,
            state.mostrarDialogoProveedor
        ) {
            tecladoCompras?.cerrar()
        }

        val hayDialogoCompras = state.dialogoErrorEnvio != null ||
            state.mostrarDialogoProveedor ||
            state.facturaParaAnularId != null ||
            state.facturaParaAbonarId != null ||
            state.facturaParaNotaCreditoId != null ||
            state.facturaParaProrrogaId != null ||
            state.mostrarRecepcionMercaderia

        BackHandler(enabled = tecladoCompras?.visible == true || isKeyboardVisibleCompras || hayDialogoCompras) {
            when {
                tecladoCompras?.visible == true -> {
                    tecladoCompras?.cerrar()
                    focusManagerCompras.clearFocus(force = true)
                }
                isKeyboardVisibleCompras -> { keyboardControllerCompras?.hide(); focusManagerCompras.clearFocus(force = true) }
                state.dialogoErrorEnvio != null -> viewModel.cerrarDialogoErrorEnvio()
                state.mostrarDialogoProveedor -> if (!state.guardandoProveedor) viewModel.cerrarDialogoProveedor()
                state.facturaParaAnularId != null -> if (!state.procesandoAnulacion) viewModel.cerrarDialogoAnularFactura()
                state.facturaParaAbonarId != null -> if (!state.procesandoPago) viewModel.cerrarDialogoAbono()
                state.facturaParaNotaCreditoId != null -> if (!state.procesandoNotaCredito) viewModel.cerrarDialogoNotaCredito()
                state.facturaParaProrrogaId != null -> if (!state.procesandoProrroga) viewModel.cerrarDialogoProrroga()
                state.mostrarRecepcionMercaderia -> if (!state.procesandoRecepcion) viewModel.cerrarRecepcionMercaderia()
                else -> { /* quiet: sin navegación forzada, deja que el sistema decida */ }
            }
        }

        // Derivados de negocio calculados limpiamente en la capa lógica (R34: solo calcula lo que la pestaña activa necesita)
        val derivados = remember(
            state.tabSeleccionada,
            state.todosLosProductos,
            state.proveedores,
            state.busquedaQuery,
            state.pedidosAbiertos,
            state.pedidosPorProveedor,
            state.presentacionesCarrito,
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
        LaunchedEffect(state.cargando, state.tabSeleccionada, state.proveedorSeleccionadoId, provSel) {
            if (!state.cargando &&
                state.tabSeleccionada == "PROVEEDORES" &&
                !state.proveedorSeleccionadoId.isNullOrBlank() &&
                provSel == null
            ) {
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
                avisoCompra = AvisoCompra(texto, TipoAvisoCompra.EXITO)
            }
            if (!hayModalAbierto) {
                state.mensajeError?.let { texto ->
                    viewModel.consumirMensajeError()
                    avisoCompra = AvisoCompra(texto, TipoAvisoCompra.ERROR)
                }
            }
            state.mensajeInfo?.let { texto ->
                viewModel.consumirMensajeInfo()
                avisoCompra = AvisoCompra(texto, TipoAvisoCompra.INFO)
            }
        }

        // La confirmación del pedido vive unos segundos y se retira sola: no
        // queda ningún aviso fijo arriba ni estado viejo en memoria (R22/R32).
        LaunchedEffect(state.envioExitosoNumeroOrden) {
            if (state.envioExitosoNumeroOrden != null) {
                kotlinx.coroutines.delay(5_000L)
                viewModel.consumirEnvioExitoso()
            }
        }

        CompositionLocalProvider(LocalVioraKeyboardController provides tecladoCompras) {
            Box(Modifier.fillMaxSize()) {
                Scaffold(
                containerColor = EstiloApple.fondoAgrupado,
                modifier = modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)
            ) { paddingValues ->
                Column(Modifier.fillMaxSize().padding(paddingValues)) {
                    // Barra superior: selector de tabs y banners de conexión/notificación
                    ComprasTopBar(
                        tabSeleccionada = state.tabSeleccionada,
                        pestanasOcultas = pestanasOcultas,
                        errorEscucha = state.errorEscucha,
                        medidaAdaptativa = s,
                        onTabSeleccionada = { viewModel.seleccionarTab(it) },
                        onReintentarEscuchas = {
                            viewModel.reintentarEscuchas()
                            viewModel.reintentarSincronizacionCarrito()
                        }
                    )

                    // Contenido principal según la pestaña activa (despeja el teclado iPadOS inferior)
                    val tecladoVioraHabilitado by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
                    val despejarTecladoAbajo = tecladoCompras?.visible == true &&
                        tecladoVioraHabilitado &&
                        !state.mostrarDialogoProveedor &&
                        !state.mostrarRecepcionMercaderia &&
                        state.facturaParaAbonarId == null
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(EstiloApple.fondoAgrupado)
                            .padding(bottom = if (despejarTecladoAbajo) tecladoCompras?.reservaAlturaDp ?: ALTURA_DOCK_VIORA_DP else 0.dp)
                    ) {
                        tabStateHolder.SaveableStateProvider(state.tabSeleccionada) {
                            when (state.tabSeleccionada) {
                                "REPOSICION" -> PestanaReposicion(
                                    productosAgrupadosPorProveedor = derivados.gruposPorProveedor,
                                    pedidosActivos = derivados.pedidosActivos,
                                    pedidosAbiertos = state.pedidosAbiertos,
                                    proveedores = state.proveedores,
                                    pedidosPorProveedor = state.pedidosPorProveedor,
                                    contribuidoresCarrito = state.contribuidoresCarrito,
                                    presentacionesCarrito = state.presentacionesCarrito,
                                    onSeleccionarPresentacionCarrito = { claveProv, provId, provNombre, prod, pres ->
                                        viewModel.seleccionarPresentacionCarrito(
                                            proveedorClave = claveProv,
                                            proveedorId = provId,
                                            proveedorNombre = provNombre,
                                            producto = prod,
                                            presentacion = pres
                                        )
                                    },
                                    generacionContexto = viewModel.generacionContextoActual,
                                    onModificarCantidadProducto = { prod, delta -> viewModel.modificarCantidadProducto(prod, delta) },
                                    onPrepararPedidoSugerido = { viewModel.prepararPedidoSugerido() },
                                    puedePrepararPedidoSugerido = derivados.sugerenciasReposicion.isNotEmpty(),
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
                                    onVincularProducto = { prod, prov, cant, onR -> viewModel.vincularProductoAProveedor(prod.id, prov, cant, onResultado = onR) },
                                    onVincularProductosMasivo = { ids, prov, onR -> viewModel.vincularProductosMasivo(ids, prov, onResultado = onR) },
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
                                    demandaPerdidaPendiente = state.demandaPerdidaPendiente,
                                    demandaPerdidaError = state.demandaPerdidaError,
                                    procesandoDemandaId = state.procesandoDemandaId,
                                    onPedirDesdeDemanda = { item -> viewModel.pedirDesdeDemandaPerdida(item) },
                                    onCrearFichaDesdeDemanda = { item ->
                                        viewModel.prepararCreacionDesdeDemanda(item)
                                        onNavigateToCrearProductoDesdeDemanda?.invoke(item.nombreVisible)
                                    },
                                    onDescartarDemanda = { item -> viewModel.descartarDemandaPerdida(item) },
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
                                    onReintentarBusqueda = { viewModel.reintentarBusquedaHistorial() },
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
                                    }
                                )
                                "PROVEEDORES" -> PestanaProveedores(
                                    proveedores = derivados.proveedoresFiltradosDirectorio,
                                    todosLosProveedores = state.proveedores,
                                    proveedorSeleccionado = provSel,
                                    deudaPendiente = derivados.deudaPendienteProveedor,
                                    facturasPendientesCount = derivados.facturasPendientesCount,
                                    productosDelProveedor = derivados.productosDelProveedorSeleccionado,
                                    todosLosProductos = state.todosLosProductos,
                                    facturasTodas = state.facturas,
                                    pedidosAbiertos = state.pedidosAbiertos,
                                    eliminandoProveedor = state.eliminandoProveedor,
                                    procesandoSaldoAFavor = state.procesandoSaldoAFavor,
                                    mostrarFormulario = state.mostrarDialogoProveedor,
                                    proveedorEditando = state.proveedorEditando,
                                    guardandoProveedor = state.guardandoProveedor,
                                    errorGuardadoProveedor = state.errorGuardadoProveedor,
                                    paisIso = state.paisIso,
                                    sucursalNombre = state.sucursalNombre,
                                    mostrarSedesCompartidas = mostrarSedesCompartidas,
                                    onConsultarDocumento = { tipo, num, cb -> viewModel.consultarDocumentoProveedor(tipo, num, cb) },
                                    onBuscarRuc = { num, cb -> viewModel.buscarRucProveedor(num, cb) },
                                    onGuardarProveedor = { nom, ruc, cont, tel, em, dir, min ->
                                        viewModel.guardarProveedor(nom, ruc, cont, tel, em, dir, min)
                                    },
                                    onCerrarFormulario = { viewModel.cerrarDialogoProveedor() },
                                    onSeleccionarProveedor = { viewModel.seleccionarProveedor(it) },
                                    onCrearProveedor = { viewModel.abrirDialogoCrearProveedor() },
                                    onEditarProveedor = { viewModel.abrirDialogoEditarProveedor(it) },
                                    onNuevoPedido = { viewModel.seleccionarTab("REPOSICION") },
                                    onDarDeBajaProveedor = { prov, nuevoProv, desvincular, cb ->
                                        viewModel.darDeBajaProveedor(prov, nuevoProv, desvincular, cb)
                                    },
                                    onReactivarProveedor = { prov, cb ->
                                        viewModel.reactivarProveedor(prov, cb)
                                    },
                                    onAvisoContexto = { viewModel.avisarContextoVencido(it) },
                                    onVincularProducto = { prod, prov, cant, onR -> viewModel.vincularProductoAProveedor(prod.id, prov, cant, onResultado = onR) },
                                    onDesvincularProducto = { prod, onR -> viewModel.desvincularProductoDeProveedor(prod.id, onR) },
                                    onDeclararSaldoPerdido = { monto, motivo, consumos, onComplete -> viewModel.declararSaldoPerdido(provSel?.id ?: "", monto, motivo, consumos, onComplete) },
                                    facturasProveedor = derivados.facturasProveedor,
                                    onAplicarCreditoFactura = { factId, consumos, notas, onComplete -> viewModel.aplicarCreditoAFactura(provSel?.id ?: "", factId, consumos, notas, onComplete) },
                                    onRegistrarReembolso = { doc, consumos, motivo, onComplete -> viewModel.registrarReembolsoCredito(provSel?.id ?: "", doc, consumos, 0.0, motivo, onComplete) },
                                    onAbrirFacturaOrigen = { facturaId ->
                                        // Rastro proveedor → factura de origen con regreso
                                        // exacto a esta ficha y a su pestaña Historial (R18, R32).
                                        viewModel.abrirFacturaDesdeHistorialProveedor(
                                            provSel?.id ?: "",
                                            facturaId
                                        )
                                    },
                                    subpestanaSolicitada = state.subpestanaProveedorSolicitada,
                                    onSubpestanaSolicitadaConsumida = {
                                        viewModel.consumirSubpestanaProveedorSolicitada()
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
                                    onAnularAbono = { facturaId, abonoId ->
                                        viewModel.anularAbonoFactura(facturaId, abonoId)
                                    },
                                    listaState = viewModel.listaCuentas,
                                    documentosConError = state.documentosFacturaConError,
                                    cargando = state.facturasCargando,
                                    errorEscucha = state.facturasError,
                                    onReintentar = { viewModel.reintentarEscuchas() },
                                    facturasBusquedaExacta = state.facturasBusquedaExacta,
                                    buscandoFacturaExacta = state.buscandoFacturaExacta,
                                    errorBusquedaFacturaExacta = state.errorBusquedaFacturaExacta,
                                    onBuscarFacturaExacta = { numero -> viewModel.buscarFacturaPorNumeroExacto(numero) },
                                    onLimpiarBusquedaFacturaExacta = { viewModel.limpiarBusquedaFacturaExacta() },
                                    proveedorOrigenNombre = state.facturaOrigenProveedorId?.let { id ->
                                        state.proveedores.find { it.id == id }?.nombre
                                    },
                                    onVolverAProveedor = { viewModel.volverAHistorialProveedor() },
                                    autorizadoPlata = viewModel.esUsuarioAutorizadoPlata,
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

            AvisoAnimadoCompra(
                aviso = avisoCompra,
                visible = avisoCompraVisible,
                onDismiss = {
                    avisoCompraVisible = false
                    avisoCompra = null
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = 24.dp)
            )
            }
        }
    }
}

/** Tipo de resultado que se muestra como tarjeta flotante Apple, nunca Snackbar. */
private enum class TipoAvisoCompra { EXITO, ERROR, INFO }

/** Contenido de un aviso breve con su intención visual. */
private data class AvisoCompra(
    val mensaje: String,
    val tipo: TipoAvisoCompra
)

/**
 * Tarjeta flotante de resultado: aparece con una animación breve de escala y
 * se retira sola. No usa Snackbar ni Toast de Android (R31).
 *
 * @param aviso Texto y tipo de resultado; null cuando no hay nada que mostrar.
 * @param visible Controla la animación de entrada y salida.
 * @param onDismiss Permite cerrarla con un toque.
 * @param modifier Posición del overlay.
 */
@Composable
private fun AvisoAnimadoCompra(
    aviso: AvisoCompra?,
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + scaleIn(
            initialScale = 0.94f,
            animationSpec = tween(180, easing = FastOutSlowInEasing)
        ),
        exit = fadeOut(tween(160)) + scaleOut(
            targetScale = 0.96f,
            animationSpec = tween(160, easing = FastOutSlowInEasing)
        ),
        modifier = modifier
    ) {
        aviso?.let { actual ->
            val color = when (actual.tipo) {
                TipoAvisoCompra.EXITO -> EstiloApple.verde
                TipoAvisoCompra.ERROR -> EstiloApple.rojo
                TipoAvisoCompra.INFO -> EstiloApple.acento
            }
            val icono = when (actual.tipo) {
                TipoAvisoCompra.EXITO -> Icons.Default.Check
                TipoAvisoCompra.ERROR -> Icons.Default.WarningAmber
                TipoAvisoCompra.INFO -> Icons.Default.Info
            }
            val titulo = when (actual.tipo) {
                TipoAvisoCompra.EXITO -> "Listo"
                TipoAvisoCompra.ERROR -> "No se pudo"
                TipoAvisoCompra.INFO -> "Aviso"
            }
            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, color.copy(alpha = 0.25f)),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .toqueApple(enabled = true, onClick = onDismiss)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(color.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icono,
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = titulo,
                            style = TextStyle(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = color
                            )
                        )
                        Text(
                            text = actual.mensaje,
                            style = TextStyle(
                                fontSize = 12.5.sp,
                                color = EstiloApple.textoTitulo
                            ),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
