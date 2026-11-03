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
import com.app.administradorfarmadon.compartido.util.TiempoHumanoUtils
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.TipoEstadoFarmadon
import com.app.administradorfarmadon.inventario.compartido.modelo.calcularStockMaximoPresentacion
import com.app.administradorfarmadon.inventario.compartido.ui.LectorCodigoBarrasCamaraDialog
import com.app.administradorfarmadon.ventas.compartido.logica.descripcionTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.logica.esTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.compartido.ui.POSEmptyState
import com.app.administradorfarmadon.ventas.compartido.ui.POSEstadoBar
import com.app.administradorfarmadon.ventas.compartido.ui.PanelCajaCerrada
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.ui.DialogoCambiarPresentacion
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.ui.DialogoConfirmarVaciarCarrito
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.ui.DialogoModificarCantidad
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.ui.PanelCarritoPos
import com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui.DialogoDescuento
import com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui.PanelLiquidacionPos
import com.app.administradorfarmadon.ventas.nuevaventa.logica.DisponibilidadItemCarrito
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaViewModel
import com.app.administradorfarmadon.ventas.nuevaventa.logica.OrigenAlertaProducto
import com.app.administradorfarmadon.ventas.nuevaventa.logica.SugerenciaPresentacion
import com.app.administradorfarmadon.ventas.nuevaventa.suspendidas.ui.DialogoConflictoReanudacion
import com.app.administradorfarmadon.ventas.nuevaventa.suspendidas.ui.DialogoConfirmarEliminarSuspendidaApple
import com.app.administradorfarmadon.ventas.nuevaventa.suspendidas.ui.DialogoVentasSuspendidasApple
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

    // Ocultar resultados de búsqueda al abrir cualquier modal sin robar el foco al cerrar
    LaunchedEffect(
        uiState.mostrarOverlayCobro,
        uiState.mostrarSheetSuspendidas,
        uiState.ventaPendienteReanudacion,
        mostrarCamaraEscaneo,
        itemParaEditarCantidad,
        itemParaCambiarPresentacion,
        checklistExpandido,
        mostrarDialogoConfirmarVaciar
    ) {
        val hayModalAbierto = uiState.mostrarOverlayCobro ||
            uiState.mostrarSheetSuspendidas ||
            uiState.ventaPendienteReanudacion != null ||
            mostrarCamaraEscaneo ||
            itemParaEditarCantidad != null ||
            itemParaCambiarPresentacion != null ||
            checklistExpandido ||
            mostrarDialogoConfirmarVaciar

        if (hayModalAbierto) {
            mostrarResultadosBusqueda = false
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

            if ((!uiState.cajaConsultada || !uiState.cajaLecturaVigente) && !esTurnoVencido) {
                PanelCajaCerrada(
                    titulo = "CONSULTANDO TURNO",
                    descripcion = "Verificando el estado de tu turno de caja. Espera un momento.",
                    textoBoton = "REINTENTAR",
                    onAbrirCaja = { viewModel.reconectar() },
                    modifier = Modifier.weight(1f)
                )
            } else if (esCajaCerrada && !esTurnoVencido) {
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
                    onCambiarPresentacionDirecto = { prodId, presIdActual, nuevaPresId ->
                        viewModel.cambiarPresentacionItem(prodId, presIdActual, nuevaPresId)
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
                        val totalUnidades = uiState.carrito.sumOf { it.cantidad }
                        val cantItems = uiState.carrito.size
                        // Si es 1 solo producto y la cantidad es 1: NO preguntar, vaciar directo de inmediato
                        if (cantItems <= 1 && totalUnidades <= 1) {
                            viewModel.vaciarCarrito()
                        } else if (uiState.carrito.isNotEmpty()) {
                            mostrarDialogoConfirmarVaciar = true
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
                        onAsignarClienteManual = { tipo, num, nom, dir ->
                            viewModel.asignarClienteManual(tipo, num, nom, dir)
                        },
                        onAbrirDialogoDescuento = { viewModel.abrirDialogoDescuento() },
                        onAjustarDescuentoAlTope = { viewModel.ajustarDescuentoAlTope() },
                        onActualizarLineasPago = { viewModel.actualizarLineasPago(it) },
                        onConfirmarVenta = { viewModel.confirmarVenta(context) },
                        onDescartarVentaExitosa = { viewModel.confirmarAvisoImpresion() },
                        onVerVenta = { venta -> onVerVenta(venta) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Franja de Estado única del mostrador: reservada exclusivamente para fallos críticos del sistema
        if (!bloqueoMostrador) {
            when {
                // Lectura de caja/métodos no vigente: banner no descartable (Punto 3).
                (!uiState.cajaLecturaVigente || !uiState.metodosPagoLecturaVigente) && !uiState.ventaEnDuda -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.PELIGRO,
                        mensaje = if (!uiState.cajaLecturaVigente) "El turno no está confirmado. No se puede cobrar hasta reintentar." else "Los métodos de pago no están confirmados.",
                        textoAccion = "REINTENTAR",
                        onAccion = { viewModel.reconectar() },
                        onCerrar = null
                    )
                }
                // Venta en duda: resultado incierto. No se puede editar el carrito.
                // Solo reintentar la misma venta o descartar y empezar otra.
                uiState.ventaEnDuda -> {
                    Surface(
                        color = FDColors.ErrorSubtle,
                        shape = FDShapes.Small,
                        border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = uiState.error ?: "Estamos verificando si la venta se registró.",
                                style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                color = FDColors.Error,
                                modifier = Modifier.weight(1f),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            val consultando = uiState.consultandoVentaEnDuda
                            val bloqueado = consultando || uiState.procesandoCobro
                            TextButton(
                                onClick = { viewModel.consultarVentaEnDuda() },
                                enabled = !bloqueado
                            ) {
                                Text(
                                    if (consultando) "CONSULTANDO..." else "CONSULTAR",
                                    style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black),
                                    color = if (bloqueado) FDColors.TextTertiary else FDColors.Error
                                )
                            }
                            TextButton(
                                onClick = { viewModel.descartarVentaEnDuda() },
                                enabled = !bloqueado
                            ) {
                                Text(
                                    "DESCARTAR",
                                    style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black),
                                    color = if (bloqueado) FDColors.TextTertiary else FDColors.Error
                                )
                            }
                        }
                    }
                }
                // Stock/precio sin frescura: aviso no bloqueante con reintento real (R8).
                uiState.errorFrescura != null -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.ALERTA,
                        mensaje = uiState.errorFrescura ?: "",
                        textoAccion = "REINTENTAR",
                        onAccion = { viewModel.reintentarFrescura() },
                        onCerrar = { viewModel.limpiarMensajes() }
                    )
                }
                // Escuchas vivas caídas: cada una muestra su aviso y reintentar (Punto 3).
                uiState.errorCaja != null -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.PELIGRO,
                        mensaje = uiState.errorCaja ?: "",
                        textoAccion = "REINTENTAR",
                        onAccion = { viewModel.reconectar() },
                        onCerrar = { viewModel.limpiarMensajes() }
                    )
                }
                uiState.errorMetodosPago != null -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.PELIGRO,
                        mensaje = uiState.errorMetodosPago ?: "",
                        textoAccion = "REINTENTAR",
                        onAccion = { viewModel.reconectar() },
                        onCerrar = { viewModel.limpiarMensajes() }
                    )
                }
                uiState.errorSuspendidas != null -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.ALERTA,
                        mensaje = uiState.errorSuspendidas ?: "",
                        textoAccion = "REINTENTAR",
                        onAccion = { viewModel.reconectar() },
                        onCerrar = { viewModel.limpiarMensajes() }
                    )
                }
                uiState.errorClientes != null -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.ALERTA,
                        mensaje = uiState.errorClientes ?: "",
                        textoAccion = "REINTENTAR",
                        onAccion = { viewModel.reconectar() },
                        onCerrar = { viewModel.limpiarMensajes() }
                    )
                }
                uiState.errorEmisor != null -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.ALERTA,
                        mensaje = uiState.errorEmisor ?: "",
                        textoAccion = "REINTENTAR",
                        onAccion = { viewModel.reconectar() },
                        onCerrar = { viewModel.limpiarMensajes() }
                    )
                }
                // Aviso aislado de lectura de reglas: tiene REINTENTAR real (reanuda la escucha).
                uiState.errorLecturaPos != null -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.PELIGRO,
                        mensaje = uiState.errorLecturaPos ?: "",
                        textoAccion = "REINTENTAR",
                        onAccion = { viewModel.reconectar() },
                        onCerrar = { viewModel.limpiarMensajes() }
                    )
                }
                uiState.error != null -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.PELIGRO,
                        mensaje = uiState.error ?: "",
                        onCerrar = { viewModel.limpiarMensajes() }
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

        // Modal Apple de Ventas en Pausa (Suspendidas)
        if (uiState.mostrarSheetSuspendidas) {
            DialogoVentasSuspendidasApple(
                ventas = uiState.ventasSuspendidasVisibles,
                simboloMoneda = simboloMoneda,
                descartandoVentaId = uiState.descartandoVentaId,
                reanudandoVentaId = uiState.reanudandoVentaId,
                suspendiendoVenta = uiState.suspendiendoVenta,
                onCerrar = { viewModel.cerrarSheetSuspendidas() },
                onEliminar = { id -> viewModel.solicitarDescartarSuspendida(id) },
                onReanudar = { susp -> viewModel.solicitarReanudarVenta(susp) }
            )
        }

        // Confirmación destructiva de eliminación de venta en pausa (Apple Alert)
        uiState.confirmarEliminarSuspendidaId?.let { idAEliminar ->
            val susp = uiState.ventasSuspendidas.firstOrNull { it.id == idAEliminar }
            val estaDescartando = uiState.descartandoVentaId == idAEliminar
            DialogoConfirmarEliminarSuspendidaApple(
                ventaSuspendida = susp,
                simboloMoneda = simboloMoneda,
                estaEliminando = estaDescartando,
                onCancelar = { viewModel.cancelarDescartarSuspendida() },
                onConfirmarEliminar = { viewModel.descartarVentaSuspendida(idAEliminar) }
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
