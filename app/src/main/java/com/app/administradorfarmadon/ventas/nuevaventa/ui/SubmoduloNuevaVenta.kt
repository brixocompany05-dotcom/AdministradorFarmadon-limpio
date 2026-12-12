package com.app.administradorfarmadon.ventas.nuevaventa.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.compartido.util.TiempoHumanoUtils
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.TipoEstadoFarmadon
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.modelo.calcularStockMaximoPresentacion
import com.app.administradorfarmadon.ventas.cierrecaja.apertura.ui.AperturaTurnoConAviso
import com.app.administradorfarmadon.ventas.compartido.logica.descripcionTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.logica.esTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.ui.POSEmptyState
import com.app.administradorfarmadon.ventas.compartido.ui.POSEstadoBar
import com.app.administradorfarmadon.ventas.compartido.ui.PanelCajaCerrada
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.ui.PanelEquivalentesPos
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.ui.DialogoCambiarPresentacion
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.ui.DialogoModificarCantidad
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.ui.PanelCarritoPos
import com.app.administradorfarmadon.ventas.nuevaventa.receta.ui.PantallaVerificacionRecetaApple
import com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui.DialogoDescuento
import com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui.PanelLiquidacionPos
import com.app.administradorfarmadon.ventas.nuevaventa.logica.DisponibilidadItemCarrito
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaViewModel
import com.app.administradorfarmadon.ventas.nuevaventa.logica.OrigenAlertaProducto
import com.app.administradorfarmadon.ventas.nuevaventa.logica.SugerenciaPresentacion
import com.app.administradorfarmadon.ventas.nuevaventa.suspendidas.ui.DialogoConflictoReanudacion
import com.app.administradorfarmadon.ventas.nuevaventa.suspendidas.ui.DialogoConfirmarEliminarSuspendidaApple
import com.app.administradorfarmadon.ventas.nuevaventa.suspendidas.ui.DialogoVentasSuspendidasApple
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.ventas.nuevaventa.logica.AvisoEscaneoPos
import com.app.administradorfarmadon.ventas.nuevaventa.ui.componentes.AvisoFlotanteEscaneoPos
import com.app.administradorfarmadon.ventas.nuevaventa.ui.componentes.ChecklistAperturaBarra
import com.app.administradorfarmadon.ventas.nuevaventa.ui.componentes.ChecklistAperturaOverlay
import com.app.administradorfarmadon.ventas.nuevaventa.ui.componentes.FranjaPulsoDia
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
    onNavigate: ((String) -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    val esTurnoVencido = uiState.estadoCaja.esTurnoVencido
    val esCajaCerrada = uiState.estadoCaja.estado != CajaSesion.ESTADO_ABIERTA
    val bloqueoMostrador = esTurnoVencido || esCajaCerrada
    val context = LocalContext.current
    val focusRequesterBuscador = remember { FocusRequester() }
    val focusManagerPantalla = LocalFocusManager.current

    var itemParaEditarCantidad by remember { mutableStateOf<ItemVenta?>(null) }
    var origenEdicionCantidad by remember { mutableStateOf(OrigenAlertaProducto.CARRITO) }
    var itemParaCambiarPresentacion by remember { mutableStateOf<Pair<ItemVenta, List<SugerenciaPresentacion>>?>(null) }
    var mostrarResultadosBusqueda by remember { mutableStateOf(false) }
    var checklistExpandido by remember { mutableStateOf(false) }
    var mostrarVerificacionReceta by remember { mutableStateOf(false) }

    // Tocar el panel de pago también oculta los resultados (igual que el carrito).
    // El buscador y su lista manejan sus propios toques: no se cierran solos al elegir.
    val ocultarDropdownAlTocarPago = Modifier.pointerInput(mostrarResultadosBusqueda) {
        if (!mostrarResultadosBusqueda) return@pointerInput
        awaitEachGesture {
            awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = false)
            if (currentEvent.buttons.isSecondaryPressed) return@awaitEachGesture
            mostrarResultadosBusqueda = false
            focusManagerPantalla.clearFocus()
        }
    }

    // Foto de la impresora de esta caja al entrar al POS (R3: se ve antes de cobrar).
    LaunchedEffect(Unit) {
        try { viewModel.refrescarEstadoImpresora(context) } catch (_: Exception) {}
    }

    // La impresora puede desconectarse a media jornada: al recuperar foco de la
    // app se relee su estado local (barato), igual que al entrar (R3).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                try { viewModel.refrescarEstadoImpresora(context) } catch (_: Exception) {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Preferencia personal: al entrar al POS el buscador queda enfocado y listo
    // para escribir o escanear (la persona decide si la enciende).
    LaunchedEffect(Unit) {
        if (UxPrefs.focoAlBuscadorPos) {
            try { focusRequesterBuscador.requestFocus() } catch (_: Exception) {}
        }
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
        itemParaEditarCantidad,
        itemParaCambiarPresentacion,
        checklistExpandido,
        mostrarVerificacionReceta
    ) {
        val hayModalAbierto = uiState.mostrarOverlayCobro ||
            uiState.mostrarSheetSuspendidas ||
            uiState.ventaPendienteReanudacion != null ||
            itemParaEditarCantidad != null ||
            itemParaCambiarPresentacion != null ||
            checklistExpandido ||
            mostrarVerificacionReceta

        if (hayModalAbierto) {
            mostrarResultadosBusqueda = false
        }
    }

    LaunchedEffect(uiState.busquedaTexto) {
        if (uiState.busquedaTexto.isBlank()) {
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

    // Aviso flotante del escaneo: entra, se retira solo y un escaneo nuevo lo
    // reemplaza sin corte. No tapa la acción de cobrar ni detiene al cajero.
    var avisoEscaneoVisible by remember { mutableStateOf<AvisoEscaneoPos?>(null) }
    LaunchedEffect(uiState.avisoEscaneo?.timestamp) {
        val aviso = uiState.avisoEscaneo
        if (aviso != null) {
            avisoEscaneoVisible = aviso
            delay(2800)
            viewModel.limpiarAvisoEscaneo()
            avisoEscaneoVisible = null
        }
    }

    val bloqueoTurnoCaja = esTurnoVencido || esCajaCerrada || (!uiState.cajaConsultada || !uiState.cajaLecturaVigente)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Checklist Bar Superior
            if (!bloqueoMostrador && uiState.checklistCargado && checklistPendientes.isNotEmpty()) {
                ChecklistAperturaBarra(
                    pendientes = checklistPendientes,
                    onVer = { checklistExpandido = true }
                )
            }

            // Pulso del día: franja discreta, apagable como preferencia personal
            if (UxPrefs.pulsoDiaPos && uiState.pulsoDiaListo) {
                FranjaPulsoDia(
                    tickets = uiState.pulsoDiaTickets,
                    neto = uiState.pulsoDiaNeto,
                    simboloMoneda = simboloMoneda,
                    onClick = { onNavigate?.invoke("VENTAS DEL DÍA") }
                )
            }

            if (bloqueoTurnoCaja) {
                Box(modifier = Modifier.fillMaxSize().weight(1f))
            } else {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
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
                    onCambiarLoteCarrito = { prodId, presIdActual, loteNumero ->
                        viewModel.cambiarLoteItem(prodId, presIdActual, loteNumero)
                    },
                    onEliminarItemCarrito = { item ->
                        viewModel.eliminarItemCarrito(item.productoId, item.presentacionId)
                    },
                    onDeshacerEliminarItem = { viewModel.deshacerEliminarItem() },
                    onDescartarDeshacerItem = { viewModel.descartarDeshacerItem() },
                    onDeshacerVaciarCarrito = { viewModel.deshacerVaciarCarrito() },
                    onDescartarDeshacerVaciar = { viewModel.descartarDeshacerVaciar() },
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
                    onVerEquivalentesBuscador = { prod -> viewModel.abrirEquivalentesDesdeBuscador(prod) },
                    onVerEquivalentesCarrito = { item -> viewModel.abrirEquivalentesDesdeCarrito(item) },
                    onAnotarFaltanteBuscador = { prod -> viewModel.registrarFaltanteProductoAgotado(prod) },
                    onAnotarFaltanteNoEncontrado = { texto -> viewModel.registrarFaltanteNoEncontrado(texto) },
                    onSuspenderVenta = { viewModel.suspenderVentaDirecta() },
                    onAbrirSheetSuspendidas = { viewModel.abrirSheetSuspendidas() },
                    onSolicitarVaciarCarrito = {
                        mostrarResultadosBusqueda = false
                        // Vaciar directo, sin diálogo: la píldora «Deshacer» (5s)
                        // restaura la foto si fue un toque errado. Ritmo de mostrador.
                        if (uiState.carrito.isNotEmpty()) {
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
                        onAsignarClienteManual = { tipo, num, nom, dir ->
                            viewModel.asignarClienteManual(tipo, num, nom, dir)
                        },
                        onAbrirDialogoDescuento = { viewModel.abrirDialogoDescuento() },
                        onAjustarDescuentoAlTope = { viewModel.ajustarDescuentoAlTope() },
                        onToggleCanjearPuntos = { viewModel.toggleCanjearPuntos() },
                        onActualizarLineasPago = { viewModel.actualizarLineasPago(it) },
                        // Cobrar es la única puerta de verificación de receta: con
                        // recetas pendientes sube la pantalla completa; al confirmar
                        // se aplican los datos y el cobro sigue su curso normal.
                        onConfirmarVenta = {
                            if (uiState.requiereReceta && !uiState.recetaTodoVerificado) {
                                mostrarVerificacionReceta = true
                            } else {
                                viewModel.confirmarVenta(context)
                            }
                        },
                        onDescartarVentaExitosa = { viewModel.confirmarAvisoImpresion() },
                        onRegistrarAbonoCuenta = { montoCentimos, metodoTipoId, metodoNombre ->
                            viewModel.registrarAbonoCuenta(montoCentimos, metodoTipoId, metodoNombre)
                        },
                        onGuardarConfigCuenta = { permite, limiteCentimos, plazo ->
                            viewModel.guardarConfigCuentaCliente(permite, limiteCentimos, plazo)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            }
        }

        // ───────────────────────────── MODAL FLOTANTE APPLE IPADOS (BLOQUEO DE TURNO / CAJA) ─────────────────────────────
        if (bloqueoTurnoCaja) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (FDColors.isDark) Color.Black.copy(alpha = 0.45f) else Color.Transparent)
                    .clickable(enabled = false) {}, // Absorbe clics para blindar el mostrador de fondo
                contentAlignment = Alignment.Center
            ) {
                when {
                    (!uiState.cajaConsultada || !uiState.cajaLecturaVigente) && !esTurnoVencido -> {
                        PanelCajaCerrada(
                            titulo = "Sincronizando turno",
                            descripcion = "Verificando el estado de tu turno de caja en el servidor. Espera un momento.",
                            textoBoton = "Reintentar conexión",
                            badgeTexto = "Sincronización",
                            onAbrirCaja = { viewModel.reconectar() }
                        )
                    }
                    esCajaCerrada && !esTurnoVencido -> {
                        AperturaTurnoConAviso(
                            simboloMoneda = simboloMoneda,
                            procesando = uiState.abriendoCaja,
                            error = uiState.errorAperturaCaja,
                            onConfirmar = { fondo -> viewModel.abrirCaja(fondo) }
                        )
                    }
                    esTurnoVencido -> {
                        val descTurno = uiState.estadoCaja.descripcionTurnoVencido()
                        val desc = if (descTurno.isNotBlank()) {
                            "Existe un turno pendiente de cierre $descTurno. Para proteger el cuadre contable y el inventario, es necesario finalizar el turno anterior antes de iniciar nuevas ventas."
                        } else {
                            "Existe un turno de caja pendiente de cierre. Para proteger el cuadre contable y el inventario, es necesario finalizar el turno anterior antes de iniciar nuevas ventas."
                        }
                        PanelCajaCerrada(
                            titulo = "Turno previo por conciliar",
                            descripcion = desc,
                            textoBoton = "Resolver cierre de turno",
                            estadoCaja = uiState.estadoCaja,
                            badgeTexto = "Control de Caja",
                            simboloMoneda = simboloMoneda,
                            onAbrirCaja = { onNavigate?.invoke("CIERRE DE CAJA") }
                        )
                    }
                }
            }
        }

        // Franja de Estado única del mostrador: reservada exclusivamente para fallos críticos del sistema
        if (!bloqueoMostrador && !bloqueoTurnoCaja) {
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

        // Verificación de receta al cobrar: pantalla completa, única puerta.
        if (mostrarVerificacionReceta) {
            PantallaVerificacionRecetaApple(
                itemsReceta = uiState.carrito.filter { it.requiereReceta },
                cliente = uiState.cliente,
                procesando = uiState.procesandoCobro,
                onVolver = { mostrarVerificacionReceta = false },
                onConfirmar = { datosReceta ->
                    viewModel.verificarRecetaVenta(datosReceta)
                    mostrarVerificacionReceta = false
                    viewModel.confirmarVenta(context)
                }
            )
        }

        uiState.panelEquivalentes?.let { estadoEq ->
            PanelEquivalentesPos(
                estado = estadoEq,
                simboloMoneda = simboloMoneda,
                onCerrar = { viewModel.cerrarEquivalentes() },
                onReintentar = { viewModel.reintentarEquivalentes() },
                onSeleccionarEquivalente = { prodEq, presEq ->
                    val itemOriginal = estadoEq.itemCarritoAReemplazar
                    if (itemOriginal != null) {
                        viewModel.reemplazarConEquivalente(itemOriginal, prodEq, presEq)
                    } else {
                        viewModel.agregarEquivalenteAlCarrito(prodEq, presEq)
                    }
                }
            )
        }

        // Aviso flotante del escaneo: píldora limpia sobre el mostrador.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            AnimatedVisibility(
                visible = avisoEscaneoVisible != null,
                enter = fadeIn(animationSpec = tween(140)) +
                    slideInVertically(animationSpec = tween(140)) { -it / 3 },
                exit = fadeOut(animationSpec = tween(140)) +
                    slideOutVertically(animationSpec = tween(140)) { -it / 3 }
            ) {
                avisoEscaneoVisible?.let { aviso ->
                    AvisoFlotanteEscaneoPos(aviso = aviso)
                }
            }
            AnimatedVisibility(
                visible = avisoEscaneoVisible == null && uiState.mensajeExito != null,
                enter = fadeIn(animationSpec = tween(140)) +
                    slideInVertically(animationSpec = tween(140)) { -it / 3 },
                exit = fadeOut(animationSpec = tween(140)) +
                    slideOutVertically(animationSpec = tween(140)) { -it / 3 }
            ) {
                uiState.mensajeExito?.let { msg ->
                    Surface(
                        color = EstiloApple.fondoTarjeta,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(EstiloApple.verde, CircleShape)
                            )
                            Text(
                                text = msg,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = EstiloApple.textoTitulo,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
