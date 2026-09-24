package com.app.administradorfarmadon.compras.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.app.administradorfarmadon.compras.logica.ComprasViewModel
import com.app.administradorfarmadon.compras.logica.agruparProductosPorProveedor
import com.app.administradorfarmadon.compras.logica.deudaPendienteProveedor
import com.app.administradorfarmadon.compras.logica.facturasPendientesCountProveedor
import com.app.administradorfarmadon.compras.logica.facturasPagadasCountProveedor
import com.app.administradorfarmadon.compras.logica.filtrarProveedoresDirectorio
import com.app.administradorfarmadon.compras.logica.pedidosActivosPorProveedor
import com.app.administradorfarmadon.compras.logica.pedidosEnCaminoPorProducto
import com.app.administradorfarmadon.compras.logica.productosDelProveedorSeleccionado
import com.app.administradorfarmadon.compras.logica.seleccionarProveedorEntidad
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.ui.componentes.DialogoAnularFactura
import com.app.administradorfarmadon.compras.ui.componentes.DialogoCrearProveedor
import com.app.administradorfarmadon.compras.ui.componentes.DialogoNotaCredito
import com.app.administradorfarmadon.compras.ui.componentes.DialogoProrrogarVencimiento
import com.app.administradorfarmadon.compras.ui.componentes.PestanaHistorialPedidos
import com.app.administradorfarmadon.compras.ui.componentes.RecepcionMercaderiaPanel
import com.app.administradorfarmadon.compras.ui.componentes.PanelRegistrarPago
import com.app.administradorfarmadon.compras.ui.componentes.PestanaCuentasPorPagar
import com.app.administradorfarmadon.compras.ui.componentes.PestanaProveedores
import com.app.administradorfarmadon.compras.ui.componentes.PestanaReposicion
import com.app.administradorfarmadon.compras.logica.saldoYaAcreditadoPorNotas
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium

@Composable
fun ComprasScreen(
    viewModel: ComprasViewModel,
    pestanaInicial: String? = null,
    modifier: Modifier = Modifier
) {
    val currentDensity = LocalDensity.current
    val scaledDensity = remember(currentDensity) {
        Density(
            density = currentDensity.density * 0.90f,
            fontScale = currentDensity.fontScale * 0.90f
        )
    }

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        val s = recordarMedidaAdaptativa()
        val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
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

    // BackHandler quiet —” teclado primero, luego diálogos, luego nada (sin competencia)
    val focusManagerCompras = LocalFocusManager.current
    val keyboardControllerCompras = LocalSoftwareKeyboardController.current
    val densityCompras = LocalDensity.current
    val isKeyboardVisibleCompras = WindowInsets.ime.getBottom(densityCompras) > 0
    BackHandler(enabled = true) {
        when {
            isKeyboardVisibleCompras -> { keyboardControllerCompras?.hide(); focusManagerCompras.clearFocus(force = true) }
            state.dialogoErrorEnvio != null -> viewModel.cerrarDialogoErrorEnvio()
            state.mostrarDialogoProveedor -> if (!state.guardandoProveedor) viewModel.cerrarDialogoProveedor()
            state.mostrarDialogoAnulacion -> if (!state.procesandoAnulacion) viewModel.cerrarDialogoAnularFactura()
            state.facturaParaAbonarId != null -> if (!state.procesandoPago) viewModel.cerrarDialogoAbono()
            state.facturaParaNotaCreditoId != null -> if (!state.procesandoNotaCredito) viewModel.cerrarDialogoNotaCredito()
            state.facturaParaProrrogaId != null -> if (!state.procesandoProrroga) viewModel.cerrarDialogoProrroga()
            state.mostrarDialogoRecepcion -> if (!state.procesandoRecepcion) viewModel.cerrarDialogoRecepcion()
            state.productoPendienteConfirmar != null -> viewModel.descartarAdicionExtra()
            else -> { /* quiet: sin navegación forzada, deja que el sistema decida */ }
        }
    }

    // Derivados memorizados por insumo desde la capa lógica: un toque al carrito
    // (solo cambia pedidosPorProveedor) NO recalcula catálogo, grupos ni deudas.
    // Misma regla que antes, calculada una sola vez por cambio real.
    val gruposPorProveedor = remember(state.todosLosProductos, state.proveedores, state.busquedaQuery) {
        agruparProductosPorProveedor(state.todosLosProductos, state.proveedores, state.busquedaQuery)
    }
    val enCamino = remember(state.pedidosGuardados) {
        pedidosEnCaminoPorProducto(state.pedidosGuardados)
    }
    val pedidosActivos = remember(state.pedidosPorProveedor, state.todosLosProductos, state.proveedores) {
        pedidosActivosPorProveedor(state.pedidosPorProveedor, state.todosLosProductos, state.proveedores)
    }
    val provSel = remember(state.proveedores, state.proveedorSeleccionadoId) {
        seleccionarProveedorEntidad(state.proveedores, state.proveedorSeleccionadoId)
    }
    val factSel = state.facturaSeleccionada

    LaunchedEffect(state.cargando, state.proveedorSeleccionadoId, provSel) {
        if (!state.cargando && state.proveedorSeleccionadoId != null && provSel == null) {
            viewModel.deseleccionarProveedorPorRetiroRemoto()
        }
    }
    LaunchedEffect(state.cargando, state.facturaSeleccionadaId, factSel) {
        if (!state.cargando && state.facturaSeleccionadaId != null && factSel == null) {
            viewModel.deseleccionarFacturaPorRetiroRemoto()
        }
    }

    LaunchedEffect(state.mensajeExito, state.mensajeError, state.mensajeInfo) {
        state.mensajeExito?.let { snackbarHostState.showSnackbar(it); viewModel.consumirMensajeExito() }
        state.mensajeError?.let { snackbarHostState.showSnackbar(it); viewModel.consumirMensajeError() }
        state.mensajeInfo?.let { snackbarHostState.showSnackbar(it); viewModel.consumirMensajeInfo() }
    }

    if (state.mostrarDialogoProveedor) {
        DialogoCrearProveedor(
            proveedorEditando = state.proveedorEditando,
            proveedoresExistentes = state.proveedores,
            guardando = state.guardandoProveedor,
            errorGuardado = state.errorGuardadoProveedor,
            onGuardar = { nom, ruc, cont, tel, em, dir, min -> viewModel.guardarProveedor(nom, ruc, cont, tel, em, dir, min) },
            onDismiss = { viewModel.cerrarDialogoProveedor() }
        )
    }
    state.facturaParaProrrogaId?.let { id ->
        val facturaViva = state.facturas.find { it.id == id }
        if (facturaViva != null) {
            DialogoProrrogarVencimiento(
                factura = facturaViva,
                estadoFactura = facturaViva.estadoPago,
                procesando = state.procesandoProrroga,
                mensajeErrorServidor = state.mensajeError,
                onDismiss = { viewModel.cerrarDialogoProrroga() },
                onConfirmarProrroga = { nf -> viewModel.prorrogarVencimientoFactura(facturaViva.id, nf) }
            )
        } else {
            LaunchedEffect(id) { viewModel.cerrarDialogoProrroga() }
        }
    }
    state.facturaParaNotaCreditoId?.let { id ->
        val facturaViva = state.facturas.find { it.id == id }
        if (facturaViva != null) {
            DialogoNotaCredito(
                factura = facturaViva,
                procesando = state.procesandoNotaCredito,
                estadoFactura = facturaViva.estadoPago,
                autorizadoPlata = viewModel.esUsuarioAutorizadoPlata,
                errorNotaCredito = state.errorNotaCredito,
                onDismiss = { viewModel.cerrarDialogoNotaCredito() },
                onConfirmarNota = { num, monto, motivo, prodId, prodNombre, lote, cant ->
                    viewModel.registrarNotaCredito(facturaViva.id, num, monto, motivo, prodId, prodNombre, lote, cant)
                }
            )
        } else {
            LaunchedEffect(id) { viewModel.cerrarDialogoNotaCredito() }
        }
    }

    state.dialogoErrorEnvio?.let { mensaje ->
        Dialog(onDismissRequest = { viewModel.cerrarDialogoErrorEnvio() }) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = FDColors.SurfaceElevated,
                border = BorderStroke(1.dp, FDColors.Border),
                modifier = Modifier.widthIn(max = 480.dp).padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "No se agregó este intento a la orden.",
                        style = FDType.Heading3.copy(fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        text = mensaje,
                        style = FDType.Body,
                        color = FDColors.TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(
                            onClick = { viewModel.cerrarDialogoErrorEnvio() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = FDColors.Primary,
                                contentColor = FDColors.PrimaryText
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Entendido", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = FDColors.Background,
            modifier = modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)
        ) { paddingValues ->
            Column(Modifier.fillMaxSize().padding(paddingValues)) {
                // Tabs principales — iOS Segmented Control
                if (!pestanasOcultas) {
                    Surface(
                        color = FDColors.InputBackground,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.8.dp, FDColors.InputBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = s.padScreenH)
                            .padding(top = 6.dp, bottom = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                "REPOSICION" to "Pedido a Proveedor",
                                "HISTORIAL" to "Historial de Pedidos",
                                "PROVEEDORES" to "Proveedores",
                                "CUENTAS" to "Facturas / Cuentas"
                            ).forEach { (tabKey, label) ->
                                val selected = state.tabSeleccionada == tabKey
                                Surface(
                                    onClick = { viewModel.seleccionarTab(tabKey) },
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (selected) FDColors.SurfaceElevated else Color.Transparent,
                                    border = if (selected) BorderStroke(0.8.dp, FDColors.Border) else null,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = FDType.Label.copy(
                                                fontSize = 11.5.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                letterSpacing = 0.3.sp
                                            ),
                                            color = if (selected) FDColors.TextPrimary else FDColors.TextSecondary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                state.errorEscucha?.let { motivo ->
                    Surface(
                        color = FDColors.Error.copy(alpha = 0.06f), shape = RoundedCornerShape(s.radiusInput),
                        border = BorderStroke(s.borderWidth, FDColors.Error.copy(alpha = 0.20f)),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = s.padScreenH, vertical = s.xs)
                    ) {
                        Row(Modifier.padding(s.sm), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(s.xs)) {
                            Icon(Icons.Filled.WifiOff, null, tint = FDColors.Error, modifier = Modifier.size(s.iconSmall * 0.85f))
                            Text("No se pudo actualizar: $motivo", style = FDType.Caption.copy(fontSize = s.textLabel.value.sp, fontFamily = InterPremium), color = FDColors.Error, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                viewModel.reintentarEscuchas()
                                viewModel.reintentarSincronizacionCarrito()
                            }) { Text("REINTENTAR ACTUALIZACIÓN", color = FDColors.Error, fontWeight = FontWeight.Bold, fontSize = 10.5.sp) }
                        }
                    }
                }

                state.envioExitosoNumeroOrden?.let { numOrden ->
                    Surface(
                        color = FDColors.Success.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(s.radiusInput),
                        border = BorderStroke(s.borderWidth, FDColors.Success.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = s.padScreenH, vertical = s.xs)
                    ) {
                        Row(
                            Modifier.padding(s.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(s.xs)
                        ) {
                            Icon(Icons.Filled.CheckCircle, null, tint = FDColors.Success, modifier = Modifier.size(s.iconSmall))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "¡Pedido confirmado! Orden: $numOrden",
                                    style = FDType.Body.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                                    color = FDColors.Success
                                )
                                Text(
                                    text = "Proveedor: ${state.envioExitosoProveedor ?: "Proveedor"} · ${state.unidadesExitoEnvio} unidades · Estado: ${state.envioExitosoEstado ?: "EN CAMINO"}",
                                    style = FDType.Caption.copy(fontSize = 11.sp),
                                    color = FDColors.TextSecondary
                                )
                            }
                            TextButton(onClick = { viewModel.consumirEnvioExitoso() }) {
                                Text("ENTENDIDO", color = FDColors.Success, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    }
                }

                Box(Modifier.weight(1f).fillMaxWidth().background(FDColors.Background)) {
                    when (state.tabSeleccionada) {
                        "REPOSICION" -> PestanaReposicion(
                            productosAgrupadosPorProveedor = gruposPorProveedor,
                            pedidosActivos = pedidosActivos,
                            pedidosGuardados = state.pedidosGuardados,
                            proveedores = state.proveedores,
                            pedidosPorProveedor = state.pedidosPorProveedor,
                            contribuidoresCarrito = state.contribuidoresCarrito,
                            onModificarCantidadProducto = { prod, delta -> viewModel.modificarCantidadProducto(prod, delta) },
                            onRealizarPedido = { viewModel.confirmarPedidoEnviado(it) },
                            onLimpiarPedidoProveedor = { viewModel.limpiarPedidoProveedor(it) },
                            enviandoPedido = state.enviandoPedido,
                            enCaminoPorProducto = enCamino,
                            productoPendienteConfirmar = state.productoPendienteConfirmar,
                            cantidadExtraPropuesta = state.cantidadExtraPropuesta,
                            onConfirmarAdicionExtra = { viewModel.confirmarAdicionExtra() },
                            onDescartarAdicionExtra = { viewModel.descartarAdicionExtra() },
                            onVincularProducto = { prod, prov, cant -> viewModel.vincularProductoAProveedor(prod.id, prov, cant) },
                            onRecibirMercaderia = { viewModel.abrirDialogoRecepcion(it) },
                            onCerrarConAjuste = { orden, onRes -> viewModel.cerrarOrdenConAjuste(orden.id, onResultado = onRes) },
                            onDescartarProducto = { pid, prodId, onRes -> viewModel.descartarProductoDePedido(pid, prodId, onResultado = onRes) },
                            onCancelarPedido = { pid, onRes -> viewModel.cancelarPedidoEnviado(pid, onResultado = onRes) },
                            listaState = viewModel.listaReposicion,
                            cargando = state.cargando,
                            errorEscucha = state.errorEscucha,
                            envioExitosoProveedor = state.envioExitosoProveedor,
                            unidadesExitoEnvio = state.unidadesExitoEnvio,
                            envioExitosoNumeroOrden = state.envioExitosoNumeroOrden,
                            envioExitosoEstado = state.envioExitosoEstado,
                            proveedoresConTrabajoPendiente = state.proveedoresConTrabajoPendiente,
                            onReintentar = {
                                viewModel.reintentarEscuchas()
                                viewModel.reintentarSincronizacionCarrito()
                            },
                            onConsumirEnvioExitoso = { viewModel.consumirEnvioExitoso() },
                            onProveedorAbiertoChange = { pestanasOcultas = it },
                            onProveedorSeleccionadoChange = { viewModel.establecerProveedorAbiertoReposicion(it) }
                        )
                        "HISTORIAL" -> PestanaHistorialPedidos(
                            pedidosGuardados = state.pedidosGuardados,
                            simboloMoneda = SessionManager.monedaSimbolo.ifBlank { "S/" },
                            s = s,
                            cargando = state.cargando,
                            errorEscucha = state.errorEscucha,
                            onReintentar = { viewModel.reintentarEscuchas() },
                            onRecibirMercaderia = { viewModel.abrirDialogoRecepcion(it) },
                            onCerrarConAjuste = { orden, onRes -> viewModel.cerrarOrdenConAjuste(orden.id, onResultado = onRes) },
                            onDescartarProducto = { pid, prodId, onRes -> viewModel.descartarProductoDePedido(pid, prodId, onResultado = onRes) },
                            onCancelarPedido = { pid, onRes -> viewModel.cancelarPedidoEnviado(pid, onResultado = onRes) },
                            anexandoFactura = state.anexandoFactura,
                            errorAnexarFactura = state.errorAnexarFactura,
                            onAnexarFactura = { pid, num, monto, cond, venc, emi ->
                                viewModel.anexarFacturaAOrden(pid, num, monto, cond, venc, emi)
                            }
                        )
                        "PROVEEDORES" -> {
                            val provSelLocal = provSel
                            val deuda = remember(state.facturas, provSelLocal, state.proveedores) {
                                if (provSelLocal != null) deudaPendienteProveedor(state.facturas, provSelLocal, state.proveedores) else 0.0
                            }
                            val cantFact = remember(state.facturas, provSelLocal, state.proveedores) {
                                if (provSelLocal != null) facturasPendientesCountProveedor(state.facturas, provSelLocal, state.proveedores) else 0
                            }
                            val cantFactPagadas = remember(state.facturas, provSelLocal, state.proveedores) {
                                if (provSelLocal != null) facturasPagadasCountProveedor(state.facturas, provSelLocal, state.proveedores) else 0
                            }
                            val delProveedor = remember(state.todosLosProductos, state.facturas, state.proveedores, state.proveedorSeleccionadoId) {
                                productosDelProveedorSeleccionado(
                                    state.todosLosProductos, state.facturas, state.proveedores, state.proveedorSeleccionadoId
                                )
                            }
                            val dirFiltrado = remember(state.proveedores, state.busquedaQuery) {
                                filtrarProveedoresDirectorio(state.proveedores, state.busquedaQuery)
                            }
                            PestanaProveedores(
                                proveedores = dirFiltrado,
                                todosLosProveedores = state.proveedores,
                                proveedorSeleccionado = provSelLocal,
                                deudaPendiente = deuda,
                                facturasPendientesCount = cantFact,
                                facturasPagadasCount = cantFactPagadas,
                                subTabActual = state.subTabProveedor,
                                productosDelProveedor = delProveedor,
                                todosLosProductos = state.todosLosProductos,
                                pedidosGuardados = state.pedidosGuardados,
                                eliminandoProveedor = state.eliminandoProveedor,
                                onSeleccionarSubTab = { viewModel.seleccionarSubTabProveedor(it) },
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
                                onVincularProducto = { prod, prov, onR -> viewModel.vincularProductoAProveedor(prod.id, prov, onResultado = onR) },
                                onDesvincularProducto = { prod -> viewModel.desvincularProductoDeProveedor(prod.id) },
                                onCobrarSaldoAFavor = { monto, doc, onComplete -> viewModel.cobrarSaldoAFavor(provSel?.id ?: "", monto, doc, onComplete) },
                                onDeclararSaldoPerdido = { monto, motivo, onComplete -> viewModel.declararSaldoPerdido(provSel?.id ?: "", monto, motivo, onComplete) },
                                listaState = viewModel.listaProveedores,
                                cargando = state.cargando,
                                errorEscucha = state.errorEscucha
                            )
                        }
                        "CUENTAS" -> PestanaCuentasPorPagar(
                            facturas = state.facturas, facturaSeleccionada = state.facturaSeleccionada, filtroEstado = state.filtroEstadoFactura, procesandoPago = state.procesandoPago,
                            onSeleccionarFactura = { viewModel.seleccionarFactura(it) }, onCambiarFiltroEstado = { viewModel.setFiltroEstadoFactura(it) },
                            onAbrirDialogoAbono = { viewModel.abrirDialogoAbono(it) },
                            onAbrirDialogoNotaCredito = { viewModel.abrirDialogoNotaCredito(it) },
                            onAbrirDialogoProrroga = { viewModel.abrirDialogoProrroga(it) },
                            onAbrirDialogoAnular = { viewModel.abrirDialogoAnularFactura(it) },
                            listaState = viewModel.listaCuentas,
                            documentosConError = state.documentosFacturaConError
                        )
                    }
                }
            }
        }

        state.facturaParaAnular?.let { fact ->
            val saldoYaAcreditado = remember(state.proveedores, fact.id) {
                saldoYaAcreditadoPorNotas(
                    state.proveedores.firstOrNull { it.id == fact.proveedorId }, fact.id
                )
            }
            DialogoAnularFactura(
                factura = fact,
                lineas = state.lineasAnulacion,
                cargandoLineas = state.cargandoLineasAnulacion,
                procesando = state.procesandoAnulacion,
                autorizadoPlata = viewModel.esUsuarioAutorizadoPlata,
                errorAnulacion = state.errorAnulacion,
                saldoYaAcreditado = saldoYaAcreditado,
                onDismiss = { viewModel.cerrarDialogoAnularFactura() },
                onConfirmar = { motivo, plata, metodo, referencia, conDevolucion -> viewModel.confirmarAnulacionFactura(motivo, plata, metodo, referencia, conDevolucion) }
            )
        }

        state.pedidoParaRecepcionar?.let { pedido ->
            if (state.mostrarDialogoRecepcion) {
                if (state.cargandoIndiceRecepcion) {
                    Dialog(onDismissRequest = {}) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = FDColors.SurfaceElevated,
                            border = BorderStroke(1.dp, FDColors.Border)
                        ) {
                            Row(
                                modifier = Modifier.padding(24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    color = FDColors.Primary,
                                    strokeWidth = 3.dp
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        "Preparando recepción...",
                                        style = FDType.Body.copy(fontWeight = FontWeight.Bold),
                                        color = FDColors.TextPrimary
                                    )
                                    Text(
                                        "Verificando lotes e historial del pedido",
                                        style = FDType.Caption,
                                        color = FDColors.TextTertiary
                                    )
                                }
                            }
                        }
                    }
                } else {
                    RecepcionMercaderiaPanel(
                        pedido = pedido,
                        facturaExistente = state.facturaRecepcionExistente,
                        procesando = state.procesandoRecepcion,
                        indiceLotes = state.indiceLotesOrden,
                        // Estricto por ID: con nombres duplicados, el nombre pinta saldo ajeno.
                        saldoAFavorDisponible = state.proveedores.firstOrNull {
                            it.id.isNotBlank() && it.id == pedido.proveedorId
                        }?.saldoAFavor ?: 0.0,
                        metodosPago = state.metodosPago,
                        facturasExistentes = state.facturas,
                        catalogoProductos = state.todosLosProductos,
                        errorServidor = state.errorRecepcion,
                        errorIndiceLotes = state.errorIndiceLotes,
                        onDismiss = { viewModel.cerrarDialogoRecepcion() },
                        onAsentarRecepcion = { numFact, condPago, fVencPago, fEmisionPapel, montFact, pagado, metodoPago, pagosRec, saldoUsado, itemsRec, cerrarConAj, notasActa ->
                            viewModel.asentarRecepcionPedido(pedido.id, numFact, condPago, fVencPago, fEmisionPapel, montFact, pagado, metodoPago, pagosRec, saldoUsado, itemsRec, cerrarConAj, notasActa)
                        }
                    )
                }
            }
        }

        state.facturaParaAbonarId?.let { id ->
            val facturaViva = state.facturas.find { it.id == id }
            if (facturaViva != null) {
                PanelRegistrarPago(
                    factura = facturaViva,
                    metodosPago = state.metodosPago,
                    procesando = state.procesandoPago,
                    estadoFactura = facturaViva.estadoPago,
                    onVolver = { viewModel.cerrarDialogoAbono() },
                    onGuardar = { m, met, num, pagos -> viewModel.registrarAbonoFactura(facturaViva.id, m, met, num, pagos) }
                )
            } else {
                LaunchedEffect(id) { viewModel.cerrarDialogoAbono() }
            }
        }
    }
}
}

@Composable
private fun TabQuiet(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    s: MedidaAdaptativa
) {
    Surface(
        color = if (selected) FDColors.SurfaceElevated else Color.Transparent,
        shape = RoundedCornerShape(topStart = s.radiusInput, topEnd = s.radiusInput),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = s.gapXLarge, vertical = s.gapMedium),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label.uppercase(),
                style = FDType.Label.copy(
                    fontSize = 12.5.sp,
                    fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    fontFamily = InterPremium
                ),
                color = if (selected) FDColors.Primary else FDColors.TextTertiary
            )
        }
    }
}
