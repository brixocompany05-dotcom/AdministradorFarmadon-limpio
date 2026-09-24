package com.app.administradorfarmadon.ventas.nuevaventa.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.TipoEstadoFarmadon
import com.app.administradorfarmadon.facturacion.envio.worker.FacturacionEnvioWorker
import com.app.administradorfarmadon.inventario.compartido.modelo.calcularStockMaximoPresentacion
import com.app.administradorfarmadon.inventario.compartido.ui.LectorCodigoBarrasCamaraDialog
import com.app.administradorfarmadon.ventas.compartido.logica.descripcionTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.logica.esTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.compartido.ui.POSEmptyState
import com.app.administradorfarmadon.ventas.compartido.ui.POSEstadoBar
import com.app.administradorfarmadon.ventas.compartido.ui.POSSideSheet
import com.app.administradorfarmadon.ventas.compartido.ui.PanelCajaCerrada
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.ui.DialogoCambiarPresentacion
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.ui.DialogoConfirmarVaciarCarrito
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.ui.DialogoModificarCantidad
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.ui.PanelCarritoPos
import com.app.administradorfarmadon.ventas.nuevaventa.cliente.ui.DialogoCliente
import com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui.DialogoDescuento
import com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui.PanelLiquidacionPos
import com.app.administradorfarmadon.ventas.nuevaventa.logica.DisponibilidadItemCarrito
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaViewModel
import com.app.administradorfarmadon.ventas.nuevaventa.logica.OrigenAlertaProducto
import com.app.administradorfarmadon.ventas.nuevaventa.logica.SugerenciaPresentacion
import com.app.administradorfarmadon.ventas.nuevaventa.suspendidas.ui.DialogoConflictoReanudacion
import com.app.administradorfarmadon.ventas.nuevaventa.ui.componentes.ChecklistAperturaBarra
import com.app.administradorfarmadon.ventas.nuevaventa.ui.componentes.ChecklistAperturaOverlay
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * PANTALLA PRINCIPAL DE NUEVA VENTA / PUNTO DE VENTA (POS).
 * Arquitectura Enterprise SaaS Tablet: Documento Continuo (60%) + Liquidación Financiera en Vivo (40%).
 */
@Composable
fun SubmoduloNuevaVenta(
    simboloMoneda: String = "S/",
    viewModel: NuevaVentaViewModel = viewModel(),
    onNavigate: ((String) -> Unit)? = null,
    onVerVenta: (Venta) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val esTurnoVencido = uiState.estadoCaja.esTurnoVencido
    val esCajaCerrada = uiState.estadoCaja.estado != CajaSesion.ESTADO_ABIERTA
    val bloqueoMostrador = esTurnoVencido || esCajaCerrada
    val context = LocalContext.current
    val focusRequesterBuscador = remember { FocusRequester() }
    val focusManagerPantalla = LocalFocusManager.current

    var mostrarCamaraEscaneo by remember { mutableStateOf(false) }
    var itemParaEditarCantidad by remember { mutableStateOf<ItemVenta?>(null) }
    var origenEdicionCantidad by remember { mutableStateOf(OrigenAlertaProducto.CARRITO) }
    var itemParaCambiarPresentacion by remember { mutableStateOf<Pair<ItemVenta, List<SugerenciaPresentacion>>?>(null) }
    var mostrarResultadosBusqueda by remember { mutableStateOf(false) }
    var checklistExpandido by remember { mutableStateOf(false) }
    var mostrarDialogoConfirmarVaciar by remember { mutableStateOf(false) }

    // Tocar el panel de pago también oculta los resultados (igual que el carrito).
    // El buscador y su lista manejan sus propios toques: no se cierran solos al elegir.
    val ocultarDropdownAlTocarPago = Modifier.pointerInput(mostrarResultadosBusqueda) {
        if (!mostrarResultadosBusqueda) return@pointerInput
        awaitEachGesture {
            awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = false)
            mostrarResultadosBusqueda = false
            focusManagerPantalla.clearFocus()
        }
    }

    // Foto de la impresora de esta caja al entrar al POS (R3: se ve antes de cobrar).
    LaunchedEffect(Unit) {
        try { viewModel.refrescarEstadoImpresora(context) } catch (_: Exception) {}
    }

    // Checklist de Apertura de Caja / Turno
    val checklistPendientes = remember(uiState.checklist, esTurnoVencido) {
        val todos = uiState.checklist.obtenerItems()
        val base = if (esTurnoVencido) todos.filter { it.clave != "CAJA" } else todos
        base.filter { !it.completado }
    }

    LaunchedEffect(checklistPendientes.isEmpty()) {
        if (checklistPendientes.isEmpty()) checklistExpandido = false
    }

    // Sincronizar apertura del desplegable de búsqueda con el texto escrito
    LaunchedEffect(uiState.busquedaTexto) {
        mostrarResultadosBusqueda = uiState.busquedaTexto.isNotBlank()
    }

    // Foco automático e ininterrumpido en el buscador al iniciar o cerrar modales
    LaunchedEffect(
        uiState.mostrarOverlayCobro,
        uiState.mostrarDialogoCliente,
        uiState.mostrarDialogoSuspender,
        uiState.mostrarSheetSuspendidas,
        uiState.ventaPendienteReanudacion,
        mostrarCamaraEscaneo,
        itemParaEditarCantidad,
        itemParaCambiarPresentacion,
        checklistExpandido,
        mostrarDialogoConfirmarVaciar
    ) {
        val hayModalAbierto = uiState.mostrarOverlayCobro ||
            uiState.mostrarDialogoCliente ||
            uiState.mostrarDialogoSuspender ||
            uiState.mostrarSheetSuspendidas ||
            uiState.ventaPendienteReanudacion != null ||
            mostrarCamaraEscaneo ||
            itemParaEditarCantidad != null ||
            itemParaCambiarPresentacion != null ||
            checklistExpandido ||
            mostrarDialogoConfirmarVaciar

        if (hayModalAbierto) {
            mostrarResultadosBusqueda = false
        } else if (!bloqueoMostrador) {
            delay(120)
            try {
                focusRequesterBuscador.requestFocus()
            } catch (_: Exception) {}
        }
    }

    // Solo el éxito se autolimpia; el error queda hasta cierre manual (R3).
    LaunchedEffect(uiState.mensajeExito) {
        if (uiState.mensajeExito != null) {
            delay(4000)
            viewModel.limpiarMensajes()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Checklist Bar Superior
            if (!bloqueoMostrador && uiState.checklistCargado && checklistPendientes.isNotEmpty()) {
                ChecklistAperturaBarra(
                    pendientes = checklistPendientes,
                    onVer = { checklistExpandido = true }
                )
            }

            if (esCajaCerrada && !esTurnoVencido) {
                PanelCajaCerrada(
                    titulo = "TURNO CERRADO",
                    descripcion = "No tienes un turno de caja abierto. Ábrelo para operar en el punto de venta.",
                    textoBoton = "ABRIR TURNO",
                    onAbrirCaja = { onNavigate?.invoke("CIERRE DE CAJA") },
                    modifier = Modifier.weight(1f)
                )
            } else if (esTurnoVencido) {
                val descTurno = uiState.estadoCaja.descripcionTurnoVencido()
                val desc = if (descTurno.isNotBlank()) {
                    "Tienes un turno pendiente de cierre $descTurno. Debes resolver el cierre antes de operar en el punto de venta."
                } else {
                    "Tienes un turno de caja pendiente de cierre. Debes resolver el cierre antes de operar en el punto de venta."
                }
                PanelCajaCerrada(
                    titulo = "TURNO VENCIDO",
                    descripcion = desc,
                    textoBoton = "IR AL CIERRE",
                    icono = Icons.Default.LockClock,
                    onAbrirCaja = { onNavigate?.invoke("CIERRE DE CAJA") },
                    modifier = Modifier.weight(1f)
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                // ───────────────────────────── PANEL IZQUIERDO: BUSCADOR Y CARRITO (60%) ─────────────────────────────
                PanelCarritoPos(
                    uiState = uiState,
                    simboloMoneda = simboloMoneda,
                    bloqueoMostrador = bloqueoMostrador,
                    esTurnoVencido = esTurnoVencido,
                    esCajaCerrada = esCajaCerrada,
                    focusRequesterBuscador = focusRequesterBuscador,
                    mostrarResultadosBusqueda = mostrarResultadosBusqueda,
                    onMostrarResultadosBusquedaChange = { mostrarResultadosBusqueda = it },
                    onBusquedaChange = { viewModel.onBusquedaChange(it) },
                    onEjecutarBusquedaInmediata = { viewModel.ejecutarBusquedaInmediata() },
                    onAbrirOverlayCobro = { viewModel.abrirOverlayCobro() },
                    onAbrirCamara = { mostrarCamaraEscaneo = true },
                    onLimpiarBusqueda = { viewModel.limpiarBusqueda() },
                    onSumarItemCarrito = { item ->
                        viewModel.cambiarCantidadItem(item.productoId, item.presentacionId, 1, OrigenAlertaProducto.CARRITO)
                    },
                    onRestarItemCarrito = { item ->
                        viewModel.cambiarCantidadItem(item.productoId, item.presentacionId, -1, OrigenAlertaProducto.CARRITO)
                    },
                    onClickCantidadCarrito = { item ->
                        origenEdicionCantidad = OrigenAlertaProducto.CARRITO
                        itemParaEditarCantidad = item
                    },
                    onCambiarPresentacionCarrito = { item, sugerencias ->
                        itemParaCambiarPresentacion = Pair(item, sugerencias)
                    },
                    onEliminarItemCarrito = { item ->
                        viewModel.eliminarItemCarrito(item.productoId, item.presentacionId)
                    },
                    onToggleRecetaCarrito = { item, ver ->
                        viewModel.setRecetaItemVerificada(item.productoId, item.presentacionId, ver)
                    },
                    onDeshacerEliminarItem = { viewModel.deshacerEliminarItem() },
                    onDescartarDeshacerItem = { viewModel.descartarDeshacerItem() },
                    onLimpiarAlertaProducto = { viewModel.limpiarAlertaProducto() },
                    onSumarItemBuscador = { prod, pres ->
                        val enCarrito = uiState.carrito.any { it.productoId == prod.indice && it.presentacionId == pres.presentacionId }
                        if (enCarrito) {
                            viewModel.cambiarCantidadItem(prod.indice, pres.presentacionId, 1, OrigenAlertaProducto.BUSCADOR)
                        } else {
                            viewModel.agregarAlCarrito(prod, pres, 1, OrigenAlertaProducto.BUSCADOR)
                        }
                    },
                    onRestarItemBuscador = { prod, pres ->
                        viewModel.cambiarCantidadItem(prod.indice, pres.presentacionId, -1, OrigenAlertaProducto.BUSCADOR)
                    },
                    onClickCantidadBuscador = { prod, pres ->
                        origenEdicionCantidad = OrigenAlertaProducto.BUSCADOR
                        val itemExistente = uiState.carrito.firstOrNull { it.productoId == prod.indice && it.presentacionId == pres.presentacionId }
                        if (itemExistente != null) {
                            itemParaEditarCantidad = itemExistente
                        } else {
                            itemParaEditarCantidad = ItemVenta(
                                productoId = prod.indice,
                                presentacionId = pres.presentacionId,
                                nombreProducto = prod.nombre,
                                presentacionNombre = pres.nombre,
                                precioUnitario = pres.precioventa,
                                cantidad = 1,
                                subtotal = pres.precioventa
                            )
                        }
                    },
                    onBloqueoBuscadorClick = { motivo, prod, pres ->
                        viewModel.notificarAlertaProducto(prod.indice, pres.presentacionId, motivo, OrigenAlertaProducto.BUSCADOR)
                    },
                    onSuspenderVenta = { viewModel.suspenderVentaDirecta() },
                    onAbrirSheetSuspendidas = { viewModel.abrirSheetSuspendidas() },
                    onSolicitarVaciarCarrito = {
                        mostrarResultadosBusqueda = false
                        if (uiState.carrito.isNotEmpty()) {
                            mostrarDialogoConfirmarVaciar = true
                        } else {
                            viewModel.vaciarCarrito()
                        }
                    },
                    onNavigateCierreCaja = { onNavigate?.invoke("CIERRE DE CAJA") },
                    modifier = Modifier.weight(0.6f)
                )

                // ───────────────────────────── PANEL DERECHO: LIQUIDACIÓN OPERACIONAL (40%) ─────────────────────────────
                Box(
                    modifier = Modifier
                        .weight(0.4f)
                        .fillMaxHeight()
                        .then(ocultarDropdownAlTocarPago)
                ) {
                    PanelLiquidacionPos(
                        uiState = uiState,
                        simboloMoneda = simboloMoneda,
                        bloqueoMostrador = bloqueoMostrador,
                        onConsultarDoc = { doc -> viewModel.consultarDocumentoAuto(doc) },
                        onAplicarResultadoDoc = { res -> viewModel.aplicarResultadoCliente(res) },
                        onLimpiarResultadoDoc = { viewModel.limpiarResultadoConsultaDoc() },
                        onLimpiarCliente = { viewModel.limpiarCliente() },
                        onAbrirManualCliente = { viewModel.abrirDialogoCliente() },
                        onAbrirDialogoDescuento = { viewModel.abrirDialogoDescuento() },
                        onAjustarDescuentoAlTope = { viewModel.ajustarDescuentoAlTope() },
                        onActualizarLineasPago = { viewModel.actualizarLineasPago(it) },
                        onConfirmarVenta = { viewModel.confirmarVenta(context) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Franja de Estado única del mostrador: cuando el panel de bloqueo está visible, la franja no se muestra: una sola voz
        if (!bloqueoMostrador) {
            val ventaOk = uiState.ventaExitosa
            when {
                uiState.error != null -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.PELIGRO,
                        mensaje = uiState.error ?: "",
                        onCerrar = { viewModel.limpiarMensajes() }
                    )
                }
                ventaOk != null && uiState.imprimiendoTicket -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.NEUTRO,
                        mensaje = "Enviando la boleta ${ventaOk.numeroCompleto} a la impresora…"
                    )
                }
                ventaOk != null && uiState.errorImpresion == "pendiente" -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.ALERTA,
                        mensaje = "Venta ${ventaOk.numeroCompleto} registrada · La boleta no salió. Reimprime desde Ventas del día.",
                        textoAccion = "VER VENTA",
                        onAccion = { onVerVenta(ventaOk) },
                        onCerrar = { viewModel.confirmarAvisoImpresion() }
                    )
                }
                ventaOk != null && uiState.mensajeImpresion == "ok" -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.EXITO,
                        mensaje = "Venta ${ventaOk.numeroCompleto} registrada · $simboloMoneda ${String.format(Locale.US, "%.2f", ventaOk.total)}"
                    )
                }
                uiState.mensajeExito != null -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.EXITO,
                        mensaje = uiState.mensajeExito ?: ""
                    )
                }
            }
        }
    }

        // ───────────────────────────── ESCÁNER DE CÁMARA REAL ─────────────────────────────
        if (mostrarCamaraEscaneo) {
            LectorCodigoBarrasCamaraDialog(
                onCodigoDetectado = { codigo ->
                    viewModel.onBusquedaChange(codigo)
                    mostrarCamaraEscaneo = false
                },
                onDismiss = { mostrarCamaraEscaneo = false }
            )
        }

        // Diálogo para Modificar Cantidad Directa
        itemParaEditarCantidad?.let { itemOriginal ->
            val itemVivo = uiState.carrito.firstOrNull {
                it.productoId == itemOriginal.productoId && it.presentacionId == itemOriginal.presentacionId
            } ?: itemOriginal
            val clave = "${itemVivo.productoId}_${itemVivo.presentacionId}"
            val disp = uiState.mapaDisponibilidad[clave]
            val prodMolde = uiState.resultadosBusqueda.firstOrNull { it.indice == itemVivo.productoId }
            val stockMax = if (disp is DisponibilidadItemCarrito.Disponible && disp.stockDisponible != Int.MAX_VALUE) {
                disp.stockDisponible
            } else if (prodMolde != null) {
                val s = prodMolde.calcularStockMaximoPresentacion(itemVivo.presentacionId)
                if (s != Int.MAX_VALUE) s else null
            } else null

            DialogoModificarCantidad(
                item = itemVivo,
                stockMaximo = stockMax,
                simboloMoneda = simboloMoneda,
                onDismiss = { itemParaEditarCantidad = null },
                onConfirmar = { nuevaCant ->
                    viewModel.setCantidadItem(itemVivo.productoId, itemVivo.presentacionId, nuevaCant, origenEdicionCantidad)
                    itemParaEditarCantidad = null
                }
            )
        }

        // Diálogo para Cambiar Presentación Agotada
        itemParaCambiarPresentacion?.let { (itemOriginal, sugerencias) ->
            val itemVivo = uiState.carrito.firstOrNull {
                it.productoId == itemOriginal.productoId && it.presentacionId == itemOriginal.presentacionId
            } ?: itemOriginal

            DialogoCambiarPresentacion(
                item = itemVivo,
                sugerencias = sugerencias,
                simboloMoneda = simboloMoneda,
                onDismiss = { itemParaCambiarPresentacion = null },
                onSeleccionar = { nuevaPresId ->
                    viewModel.cambiarPresentacionItem(itemVivo.productoId, itemVivo.presentacionId, nuevaPresId)
                    itemParaCambiarPresentacion = null
                }
            )
        }

        // Checklist Overlay
        if (checklistExpandido && checklistPendientes.isNotEmpty()) {
            ChecklistAperturaOverlay(
                pendientes = checklistPendientes,
                onRecoger = { checklistExpandido = false },
                onNavigate = onNavigate
            )
        }

        // Diálogo de Descuento
        if (uiState.mostrarDialogoDescuento) {
            DialogoDescuento(
                uiState = uiState,
                simboloMoneda = simboloMoneda,
                onDismiss = { viewModel.cerrarDialogoDescuento() },
                onAplicar = { monto ->
                    viewModel.aplicarDescuento(monto)
                }
            )
        }

        // Sincronización en segundo plano al registrar venta exitosa
        uiState.ventaExitosa?.let { venta ->
            LaunchedEffect(venta.id) {
                val farmaciaId = SessionManager.clienteIdGarantizado
                FacturacionEnvioWorker.encolarReintento(context, farmaciaId)
            }
        }

        // Diálogo de Selección / Consulta de Cliente
        if (uiState.mostrarDialogoCliente) {
            DialogoCliente(
                clienteActual = uiState.cliente,
                directorioClientes = uiState.directorioClientes,
                onDismiss = { viewModel.cerrarDialogoCliente() },
                onGuardar = { cliente, guardarDir -> viewModel.guardarClienteYEstablecer(cliente, guardarDir) }
            )
        }

        // Diálogo de Conflicto de Reanudación de Venta Suspendida
        uiState.ventaPendienteReanudacion?.let { susp ->
            DialogoConflictoReanudacion(
                ventaSuspendida = susp,
                itemsCarritoActual = uiState.totalItems,
                totalCarritoActual = uiState.total,
                simboloMoneda = simboloMoneda,
                estaProcesando = uiState.reanudandoVentaId == susp.id,
                onDismiss = { viewModel.cancelarDialogoReanudacion() },
                onVaciarYReanudar = { viewModel.confirmarReanudacionVaciarYReanudar() },
                onAnadirACarrito = { viewModel.confirmarReanudacionAnadirACarrito() }
            )
        }

        // SideSheet de Ventas Suspendidas
        POSSideSheet(
            visible = uiState.mostrarSheetSuspendidas,
            onClose = { viewModel.cerrarSheetSuspendidas() },
            titulo = "Ventas Suspendidas"
        ) {
            if (uiState.ventasSuspendidas.isEmpty()) {
                POSEmptyState(
                    icono = Icons.Default.PauseCircle,
                    titulo = "Sin ventas suspendidas",
                    subtitulo = "Las ventas que dejes en pausa aparecerán aquí para retomarlas en cualquier momento."
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "El precio y el stock reales se confirman al abrir. Nada se pierde al reanudar.",
                        style = FDType.Caption.copy(fontSize = 11.sp),
                        color = FDColors.TextSecondary
                    )
                    uiState.ventasSuspendidas.forEach { susp ->
                        Surface(
                            color = FDColors.InputBackground,
                            shape = FDShapes.Small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                val tituloCard = if (susp.nota.isNotBlank()) {
                                    susp.nota
                                } else if (susp.cliente.nombre.isNotBlank() &&
                                    !susp.cliente.nombre.equals("Cliente General", ignoreCase = true) &&
                                    !susp.cliente.nombre.equals("Consumidor Final", ignoreCase = true)
                                ) {
                                    susp.cliente.nombre
                                } else {
                                    "Venta en pausa"
                                }
                                val mostrarNotaSeparada = susp.nota.isNotBlank() && tituloCard != susp.nota

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        tituloCard,
                                        style = FDType.Body.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        "$simboloMoneda ${String.format(Locale.US, "%.2f", susp.total)}",
                                        style = FDType.Numeric.copy(fontWeight = FontWeight.Black, color = FDColors.Primary)
                                    )
                                }
                                Text(
                                    "${susp.items.size} productos · ${susp.creadoPorNombre} · ${com.app.administradorfarmadon.compartido.util.TiempoHumanoUtils.formatearCorto(susp.fechaMs)}",
                                    style = FDType.Caption,
                                    color = FDColors.TextSecondary
                                )
                                if (mostrarNotaSeparada) {
                                    Text("Nota: \"${susp.nota}\"", style = FDType.Caption.copy(color = FDColors.TextTertiary))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val estaBorrandoEste = uiState.descartandoVentaId == susp.id
                                    val estaReanudandoEste = uiState.reanudandoVentaId == susp.id
                                    val operacionEnCurso = uiState.reanudandoVentaId != null || uiState.descartandoVentaId != null || uiState.suspendiendoVenta

                                    OutlinedButton(
                                        onClick = { viewModel.solicitarDescartarSuspendida(susp.id) },
                                        enabled = !operacionEnCurso,
                                        shape = FDShapes.Small,
                                        modifier = Modifier.weight(1f).height(38.dp)
                                    ) {
                                        if (estaBorrandoEste) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp,
                                                color = FDColors.Error
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("Borrando...", color = FDColors.Error, style = FDType.Caption.copy(fontWeight = FontWeight.Bold))
                                        } else {
                                            Text("Eliminar", color = if (operacionEnCurso) FDColors.TextTertiary else FDColors.Error, style = FDType.Caption)
                                        }
                                    }
                                    Button(
                                        onClick = { viewModel.solicitarReanudarVenta(susp) },
                                        enabled = !operacionEnCurso,
                                        shape = FDShapes.Small,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = FDColors.Primary,
                                            disabledContainerColor = if (estaReanudandoEste) FDColors.Primary else FDColors.InputBackground.copy(alpha = 0.6f),
                                            disabledContentColor = if (estaReanudandoEste) Color.White else FDColors.TextTertiary
                                        ),
                                        modifier = Modifier.weight(1.5f).height(38.dp)
                                    ) {
                                        if (estaReanudandoEste) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp,
                                                color = Color.White
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("Reanudando...", style = FDType.Caption.copy(fontWeight = FontWeight.Bold, color = Color.White))
                                        } else {
                                            Text("Reanudar", style = FDType.Caption.copy(fontWeight = FontWeight.Bold))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Confirmación destructiva de eliminación de venta suspendida
        uiState.confirmarEliminarSuspendidaId?.let { idAEliminar ->
            val susp = uiState.ventasSuspendidas.firstOrNull { it.id == idAEliminar }
            val estaDescartando = uiState.descartandoVentaId == idAEliminar
            POSSideSheet(
                visible = true,
                onClose = { viewModel.cancelarDescartarSuspendida() },
                cerrable = !estaDescartando,
                titulo = "¿Eliminar esta venta en pausa?",
                contenido = {
                    Text(
                        (if (susp != null) "\"${susp.nota.ifBlank { "Venta en pausa" }}\" por $simboloMoneda ${String.format(Locale.US, "%.2f", susp.total)}: " else "") +
                            "sus productos vuelven al estante y no se puede deshacer.",
                        style = FDType.Body,
                        color = FDColors.TextSecondary
                    )
                },
                acciones = {
                    TextButton(
                        onClick = { viewModel.cancelarDescartarSuspendida() },
                        enabled = !estaDescartando,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Conservar", color = FDColors.TextSecondary, style = FDType.Label.copy(fontWeight = FontWeight.Bold))
                    }
                    TextButton(
                        onClick = { viewModel.descartarVentaSuspendida(idAEliminar) },
                        enabled = !estaDescartando,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (estaDescartando) {
                            Text("Eliminando...", color = FDColors.Error, style = FDType.Label.copy(fontWeight = FontWeight.Bold))
                        } else {
                            Text("Eliminar", color = FDColors.Error, style = FDType.Label.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            )
        }

        // Confirmación para vaciar carrito
        if (mostrarDialogoConfirmarVaciar) {
            val totalUnidades = uiState.carrito.sumOf { it.cantidad }
            DialogoConfirmarVaciarCarrito(
                cantidadItems = totalUnidades,
                onDismiss = { mostrarDialogoConfirmarVaciar = false },
                onConfirmar = {
                    mostrarDialogoConfirmarVaciar = false
                    viewModel.vaciarCarrito()
                }
            )
        }
    }
}
