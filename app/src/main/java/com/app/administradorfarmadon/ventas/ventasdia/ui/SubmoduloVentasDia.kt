package com.app.administradorfarmadon.ventas.ventasdia.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Close
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.TipoEstadoFarmadon
import androidx.compose.material.icons.filled.LockClock
import com.app.administradorfarmadon.ventas.compartido.logica.descripcionTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.logica.esTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.compartido.ui.POSEmptyState
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.app.administradorfarmadon.ventas.compartido.ui.POSEstadoBar
import com.app.administradorfarmadon.ventas.compartido.ui.POSSurfacePanel
import com.app.administradorfarmadon.ventas.compartido.ui.PanelCajaCerrada
import com.app.administradorfarmadon.ventas.ventasdia.detalle.ui.BotonMenuAccionesComprobante
import com.app.administradorfarmadon.ventas.ventasdia.detalle.ui.DetalleVaciaState
import com.app.administradorfarmadon.ventas.ventasdia.detalle.ui.ModoInlineComprobante
import com.app.administradorfarmadon.ventas.ventasdia.detalle.ui.PanelDetalleVentaDia
import com.app.administradorfarmadon.ventas.ventasdia.detalle.ui.PantallaCambioMismoProductoApple
import com.app.administradorfarmadon.ventas.ventasdia.detalle.ui.PantallaCambioProductoDiferenteApple
import com.app.administradorfarmadon.ventas.ventasdia.detalle.ui.PantallaDecisionDevolucionApple
import com.app.administradorfarmadon.ventas.ventasdia.detalle.ui.ResumenVentasDiaStrip
import com.app.administradorfarmadon.ventas.ventasdia.listado.ui.BarraFiltrosVentasDia
import com.app.administradorfarmadon.ventas.ventasdia.listado.ui.FilaVentaDia
import com.app.administradorfarmadon.ventas.ventasdia.logica.VentasDiaViewModel
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * PANTALLA PRINCIPAL DE VENTAS DEL DÍA (R4, R6, R8, R14).
 * Modularizada y dividida en subdominios limpios:
 * - listado/ (filtrado en memoria y renderizado de filas)
 * - detalle/ (métricas ejecutivas, auditoría y panel continuo 35%)
 * - anulacion/ (validación de turnos y confirmación)
 */
@Composable
fun SubmoduloVentasDia(
    simboloMoneda: String = "S/",
    ventaInicial: Venta? = null,
    onVentaConsumida: () -> Unit = {},
    onBuscarEnDevoluciones: (() -> Unit)? = null,
    onDevolverEnDevoluciones: (Venta) -> Unit = {},
    onAbrirCaja: () -> Unit = {},
    esVisible: Boolean = true,
    viewModel: VentasDiaViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    // Devolver o anular mueve dinero y stock: solo supervisor, administrador
    // o dueño. El cajero ve su día y su cierre, pero no esas acciones.
    val puedeOperarDinero = PuertaDueno.puedeOperarDinero(SessionManager.rol)

    // La escucha vive en el ViewModel; visible se revisa cada minuto el día
    // Lima y el estado del observador: ningún dato visible queda del día
    // anterior ni de una escucha caída (R8).
    LaunchedEffect(esVisible) {
        if (!esVisible) return@LaunchedEffect
        while (true) {
            viewModel.reconectarSiCambioDia()
            delay(60_000L)
        }
    }

    // Consumo inmediato de venta para verla (VER VENTA desde Nueva Venta).
    LaunchedEffect(ventaInicial?.id) {
        if (ventaInicial != null) {
            viewModel.seleccionarVenta(ventaInicial)
            onVentaConsumida()
        }
    }

    // Solo el éxito se autolimpia; el error queda hasta que la persona lo cierre (R3).
    LaunchedEffect(uiState.mensajeExito) {
        if (uiState.mensajeExito != null) {
            delay(4000)
            viewModel.limpiarMensajes()
        }
    }

    val cajaAbierta = uiState.estadoCaja.estado == CajaSesion.ESTADO_ABIERTA
    val bloqueoTurnoCaja = !uiState.cargando && (!cajaAbierta || uiState.estadoCaja.esTurnoVencido)
    var ventaParaElegirDevolucion by remember { mutableStateOf<Venta?>(null) }
    var ventaParaCambioMismoProducto by remember { mutableStateOf<Venta?>(null) }
    var ventaParaCambioDiferente by remember { mutableStateOf<Venta?>(null) }
    var ventaParaReembolso by remember { mutableStateOf<Venta?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (uiState.cargando && !cajaAbierta) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CargaApple(color = FDColors.Primary, strokeWidth = 3.dp)
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .then(
                            if (bloqueoTurnoCaja) {
                                Modifier
                                    .blur(14.dp)
                                    .alpha(0.25f)
                            } else {
                                Modifier
                            }
                        ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                // 2. Tira Ejecutiva del Día (Neto, Brutas, Operaciones, Ticket Promedio, Descuentos, Reembolsos)
                ResumenVentasDiaStrip(
                    neto = uiState.totalVentasNeto,
                    brutas = uiState.totalVentasBrutas,
                    operaciones = uiState.totalOperaciones,
                    ticketPromedio = uiState.ticketPromedio,
                    descuentos = uiState.totalDescuentos,
                    reembolsos = uiState.totalDevoluciones,
                    notasConDevolucion = uiState.totalConDevolucion,
                    simboloMoneda = simboloMoneda
                )

                // 3. Master-Detail Split View estilo Apple iPadOS (44% Historial / 56% Comprobante Digital)
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val esPantallaEstrecha = maxWidth < 700.dp
                    val haySeleccion = uiState.ventaSeleccionada != null

                    if (esPantallaEstrecha && haySeleccion) {
                        // Vista móvil/estrecha: muestra detalle a pantalla completa con botón regresar
                        val venta = uiState.ventaSeleccionada!!
                        val esTurnoCerrado = uiState.ventaPerteneceATurnoCerrado(venta)
                        val devsVenta = uiState.devolucionesDia.filter { it.ventaId == venta.id }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                            border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA)),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            // Modo inline (devolver/anular) elevado aquí para que el botón
                            // atrás y el menú de opciones compartan el mismo estado.
                            var modoInlineDetalle by remember(venta.id) { mutableStateOf(ModoInlineComprobante.NINGUNO) }
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        onClick = {
                                            if (modoInlineDetalle != ModoInlineComprobante.NINGUNO) {
                                                modoInlineDetalle = ModoInlineComprobante.NINGUNO
                                            } else {
                                                viewModel.seleccionarVenta(null)
                                            }
                                        },
                                        shape = CircleShape,
                                        color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = "Volver al listado",
                                                modifier = Modifier.size(16.dp),
                                                tint = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Comprobante ${venta.numeroCompleto}",
                                        fontFamily = InterPremium,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                                        modifier = Modifier.weight(1f)
                                    )
                                    BotonMenuAccionesComprobante(
                                        esDeTurnoCerrado = esTurnoCerrado,
                                        esTurnoVencido = uiState.estadoCaja.esTurnoVencido,
                                        estadoVenta = venta.estado,
                                        anulacionActiva = modoInlineDetalle == ModoInlineComprobante.ANULAR,
                                        puedeDevolver = puedeOperarDinero && venta.items.any { it.cantidadDevolvible > 0 },
                                        puedeAnular = puedeOperarDinero,
                                        onDevolver = { ventaParaElegirDevolucion = venta },
                                        onAnular = {
                                            modoInlineDetalle = if (modoInlineDetalle == ModoInlineComprobante.ANULAR) {
                                                ModoInlineComprobante.NINGUNO
                                            } else {
                                                ModoInlineComprobante.ANULAR
                                            }
                                        },
                                        tamanoBoton = 36.dp,
                                        tamanoIcono = 18.dp
                                    )
                                }
                                HorizontalDivider(thickness = 0.5.dp, color = if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA))
                                PanelDetalleVentaDia(
                                    venta = venta,
                                    modoInline = modoInlineDetalle,
                                    onModoInline = { modoInlineDetalle = it },
                                    simbolo = simboloMoneda,
                                    esDeTurnoCerrado = esTurnoCerrado,
                                    esTurnoVencido = uiState.estadoCaja.esTurnoVencido,
                                    imprimiendo = uiState.imprimiendoVentaId == venta.id,
                                    procesandoAnulacion = uiState.procesandoAnulacion,
                                    errorAnulacion = uiState.error,
                                    devolucionesDeVenta = devsVenta,
                                    puedeDevolver = puedeOperarDinero && venta.items.any { it.cantidadDevolvible > 0 },
                                    puedeAnular = puedeOperarDinero,
                                    onDevolver = { ventaParaElegirDevolucion = venta },
                                    onImprimir = { viewModel.imprimirTicket(context, venta) },
                                    onConfirmarAnular = { motivo ->
                                        viewModel.anularVenta(venta.id, motivo)
                                    },
                                    onImprimirConstanciaDevolucion = { dev -> viewModel.imprimirConstanciaDevolucion(context, venta, dev) },
                                    eventoGloboImpresion = uiState.eventoGloboImpresion,
                                    onConsumirGloboImpresion = { viewModel.consumirGloboImpresion() }
                                )
                            }
                        }
                    } else {
                        // Vista iPadOS Master-Detail Split View (o móvil sin selección)
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // PANEL IZQUIERDO: LISTADO MASTER (42% en split, o 100% si es móvil sin selección)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                                border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA)),
                                modifier = Modifier
                                    .weight(if (esPantallaEstrecha) 1f else 0.42f)
                                    .fillMaxHeight()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Barra de Filtros Apple
                                    BarraFiltrosVentasDia(
                                        filtroTexto = uiState.filtroTexto,
                                        onTextoChange = { viewModel.setFiltroTexto(it) },
                                        filtroEstado = uiState.filtroEstado,
                                        conteosEstado = uiState.conteosEstado,
                                        onEstadoChange = { viewModel.setFiltroEstado(it) },
                                        filtroMetodo = uiState.filtroMetodo,
                                        metodosDisponibles = uiState.metodosDisponibles,
                                        onMetodoChange = { viewModel.setFiltroMetodo(it) },
                                        onBuscarEnDevoluciones = onBuscarEnDevoluciones
                                    )

                                    HorizontalDivider(
                                        thickness = 0.5.dp,
                                        color = if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA)
                                    )

                                    // Contenedor de la Lista de Ventas
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        if (uiState.cargando && uiState.ventas.isEmpty()) {
                                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                CargaApple(
                                                    color = Color(0xFF0071E3),
                                                    strokeWidth = 2.5.dp,
                                                    size = 32.dp
                                                )
                                            }
                                        } else if (uiState.ventasFiltradas.isEmpty()) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(24.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (FDColors.isDark) Color(0xFF242426) else Color(0xFFF5F5F7),
                                                    modifier = Modifier.size(52.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(26.dp),
                                                            tint = if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B)
                                                        )
                                                    }
                                                }
                                                Spacer(Modifier.height(10.dp))
                                                Text(
                                                    text = if (uiState.ventas.isEmpty()) "Sin ventas registradas hoy" else "Sin resultados",
                                                    fontFamily = InterPremium,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                                                )
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = if (uiState.ventas.isEmpty()) "Las ventas emitidas hoy aparecerán aquí en vivo." else "Prueba ajustando el texto o el filtro de estado.",
                                                    fontFamily = InterPremium,
                                                    fontSize = 12.sp,
                                                    color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73),
                                                    textAlign = TextAlign.Center
                                                )
                                                // R33: resolver sin reescribir nada — un toque limpia los tres filtros
                                                if (uiState.ventas.isNotEmpty()) {
                                                    Spacer(Modifier.height(12.dp))
                                                    Surface(
                                                        onClick = {
                                                            viewModel.setFiltroTexto("")
                                                            viewModel.setFiltroEstado("TODOS")
                                                            viewModel.setFiltroMetodo("TODOS")
                                                        },
                                                        shape = CircleShape,
                                                        color = Color.Transparent,
                                                        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFD2D2D7)),
                                                        modifier = Modifier.height(36.dp)
                                                    ) {
                                                        Box(
                                                            contentAlignment = Alignment.Center,
                                                            modifier = Modifier.padding(horizontal = 14.dp)
                                                        ) {
                                                            Text(
                                                                text = "Limpiar filtros",
                                                                fontFamily = InterPremium,
                                                                fontSize = 12.5.sp,
                                                                fontWeight = FontWeight.Medium,
                                                                color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            LazyColumn(
                                                modifier = Modifier.fillMaxSize(),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                contentPadding = PaddingValues(vertical = 2.dp)
                                            ) {
                                                items(uiState.ventasFiltradas, key = { it.id }) { venta ->
                                                    val isSel = uiState.ventaSeleccionada?.id == venta.id

                                                    FilaVentaDia(
                                                        venta = venta,
                                                        simboloMoneda = simboloMoneda,
                                                        estaSeleccionada = isSel,
                                                        onClick = {
                                                            if (isSel) {
                                                                viewModel.seleccionarVenta(null)
                                                            } else {
                                                                viewModel.seleccionarVenta(venta)
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // PANEL DERECHO: BOLETA MODERNA + BOTONES EXTERNOS (58% en split iPadOS)
                            if (!esPantallaEstrecha) {
                                if (haySeleccion && uiState.ventaSeleccionada != null) {
                                    val venta = uiState.ventaSeleccionada!!
                                    val esTurnoCerrado = uiState.ventaPerteneceATurnoCerrado(venta)
                                    val devsVenta = uiState.devolucionesDia.filter { it.ventaId == venta.id }

                                    // Modo inline (devolver/anular) elevado aquí para que la X
                                    // de la cabecera salga primero del modo y no cierre el panel.
                                    var modoInlineDetalle by remember(venta.id) { mutableStateOf(ModoInlineComprobante.NINGUNO) }

                                    Box(
                                        modifier = Modifier
                                            .weight(0.58f)
                                            .fillMaxHeight()
                                    ) {
                                        PanelDetalleVentaDia(
                                            venta = venta,
                                            modoInline = modoInlineDetalle,
                                            onModoInline = { modoInlineDetalle = it },
                                            simbolo = simboloMoneda,
                                            esDeTurnoCerrado = esTurnoCerrado,
                                            esTurnoVencido = uiState.estadoCaja.esTurnoVencido,
                                            imprimiendo = uiState.imprimiendoVentaId == venta.id,
                                            procesandoAnulacion = uiState.procesandoAnulacion,
                                            errorAnulacion = uiState.error,
                                            devolucionesDeVenta = devsVenta,
                                            puedeDevolver = puedeOperarDinero && venta.items.any { it.cantidadDevolvible > 0 },
                                            puedeAnular = puedeOperarDinero,
                                            onDevolver = { ventaParaElegirDevolucion = venta },
                                            onImprimir = { viewModel.imprimirTicket(context, venta) },
                                            onConfirmarAnular = { motivo ->
                                                viewModel.anularVenta(venta.id, motivo)
                                            },
                                            onImprimirConstanciaDevolucion = { dev -> viewModel.imprimirConstanciaDevolucion(context, venta, dev) },
                                            eventoGloboImpresion = uiState.eventoGloboImpresion,
                                            onConsumirGloboImpresion = { viewModel.consumirGloboImpresion() },
                                            accionesCabecera = {
                                                BotonMenuAccionesComprobante(
                                                    esDeTurnoCerrado = esTurnoCerrado,
                                                    esTurnoVencido = uiState.estadoCaja.esTurnoVencido,
                                                    estadoVenta = venta.estado,
                                                    anulacionActiva = modoInlineDetalle == ModoInlineComprobante.ANULAR,
                                                    puedeDevolver = puedeOperarDinero,
                                                    puedeAnular = puedeOperarDinero,
                                                    onDevolver = { ventaParaElegirDevolucion = venta },
                                                    onAnular = {
                                                        modoInlineDetalle = if (modoInlineDetalle == ModoInlineComprobante.ANULAR) {
                                                            ModoInlineComprobante.NINGUNO
                                                        } else {
                                                            ModoInlineComprobante.ANULAR
                                                        }
                                                    },
                                                    tamanoBoton = 36.dp,
                                                    tamanoIcono = 18.dp
                                                )

                                                Surface(
                                                    onClick = {
                                                        // En modo devolver/anular, la X primero sale del modo
                                                        if (modoInlineDetalle != ModoInlineComprobante.NINGUNO) {
                                                            modoInlineDetalle = ModoInlineComprobante.NINGUNO
                                                        } else {
                                                            viewModel.seleccionarVenta(null)
                                                        }
                                                    },
                                                    shape = CircleShape,
                                                    color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Default.Close,
                                                            contentDescription = if (modoInlineDetalle != ModoInlineComprobante.NINGUNO) "Salir del modo actual" else "Cerrar comprobante",
                                                            modifier = Modifier.size(18.dp),
                                                            tint = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF86868B)
                                                        )
                                                    }
                                                }
                                            }
                                        )
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                                        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA)),
                                        modifier = Modifier
                                            .weight(0.58f)
                                            .fillMaxHeight()
                                    ) {
                                        // Estado Vacío Elegante estilo Apple cuando no hay selección
                                        DetalleVaciaState()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Franja de Estado única: cuando el panel de bloqueo está visible, la franja no se muestra: una sola voz
        if (cajaAbierta && !uiState.estadoCaja.esTurnoVencido) {
            when {
                uiState.error != null -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.PELIGRO,
                        mensaje = uiState.error ?: "",
                        textoAccion = "Reintentar",
                        onAccion = { viewModel.reconectar() },
                        onCerrar = { viewModel.limpiarMensajes() }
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

        // ───────────────────────────── MODAL FLOTANTE APPLE IPADOS (BLOQUEO DE TURNO / CAJA) ─────────────────────────────
        if (bloqueoTurnoCaja) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (FDColors.isDark) Color.Black.copy(alpha = 0.45f) else Color.Transparent)
                    .clickable(enabled = false) {},
                contentAlignment = Alignment.Center
            ) {
                if (!cajaAbierta) {
                    PanelCajaCerrada(
                        titulo = "Caja sin turno activo",
                        descripcion = "Abre un turno para consultar y gestionar las operaciones del día.",
                        textoBoton = "Abrir turno de caja",
                        badgeTexto = "Ventas del Día",
                        onAbrirCaja = onAbrirCaja
                    )
                } else if (uiState.estadoCaja.esTurnoVencido) {
                    val descTurno = uiState.estadoCaja.descripcionTurnoVencido()
                    val desc = if (descTurno.isNotBlank()) {
                        "Existe un turno pendiente de cierre $descTurno. Para proteger el cuadre contable, finaliza el turno antes de consultar operaciones."
                    } else {
                        "Existe un turno de caja pendiente de cierre. Para proteger el cuadre contable, finaliza el turno antes de consultar operaciones."
                    }
                    PanelCajaCerrada(
                        titulo = "Turno previo por conciliar",
                        descripcion = desc,
                        textoBoton = "Resolver cierre de turno",
                        estadoCaja = uiState.estadoCaja,
                        badgeTexto = "Control de Caja",
                        simboloMoneda = simboloMoneda,
                        onAbrirCaja = onAbrirCaja
                    )
                }
            }
        }

        // ───────────────────────────── PANTALLA VISUAL DE DECISIÓN DE DEVOLUCIÓN ─────────────────────────────
        val ventaElegida = ventaParaElegirDevolucion
        if (ventaElegida != null) {
            LaunchedEffect(ventaElegida.id) {
                viewModel.precargarCatalogoCambioDiferente()
            }
            PantallaDecisionDevolucionApple(
                venta = ventaElegida,
                simboloMoneda = simboloMoneda,
                onElegirCambioMismoProducto = {
                    ventaParaElegirDevolucion = null
                    viewModel.cargarDisponibilidadCambioMismoProducto(ventaElegida)
                    ventaParaCambioMismoProducto = ventaElegida
                },
                onElegirCambioProductoDiferente = {
                    ventaParaElegirDevolucion = null
                    viewModel.precargarCatalogoCambioDiferente()
                    ventaParaCambioDiferente = ventaElegida
                },
                onElegirReembolso = {
                    ventaParaElegirDevolucion = null
                    ventaParaReembolso = ventaElegida
                },
                onVolver = { ventaParaElegirDevolucion = null }
            )
        }

        // ───────────────────────────── CAMBIO 1 A 1 POR EL MISMO PRODUCTO ─────────────────────────────
        val ventaCambioMismo = ventaParaCambioMismoProducto
        if (ventaCambioMismo != null) {
            PantallaCambioMismoProductoApple(
                venta = ventaCambioMismo,
                simboloMoneda = simboloMoneda,
                disponibilidadPorItem = uiState.disponibilidadCambioMismoProducto,
                cargandoDisponibilidad = uiState.cargandoDisponibilidadCambio,
                procesando = uiState.procesandoCambioMismoProducto,
                errorMensaje = uiState.errorCambioMismoProducto,
                loteSalidaExito = uiState.loteSalidaCambioMismoProducto,
                onConfirmar = { item, cantidad, condicion, motivo, opId ->
                    viewModel.confirmarCambioMismoProducto(
                        ventaId = ventaCambioMismo.id,
                        item = item,
                        cantidad = cantidad,
                        condicion = condicion,
                        motivo = motivo,
                        operationId = opId
                    )
                },
                onVolver = {
                    viewModel.limpiarEstadoCambioMismoProducto()
                    ventaParaCambioMismoProducto = null
                    ventaParaElegirDevolucion = ventaCambioMismo
                },
                onListo = {
                    viewModel.limpiarEstadoCambioMismoProducto()
                    ventaParaCambioMismoProducto = null
                }
            )
        }

        // ───────────────────────────── CAMBIO POR PRODUCTO DIFERENTE ─────────────────────────────
        val ventaCambioDif = ventaParaCambioDiferente
        if (ventaCambioDif != null) {
            PantallaCambioProductoDiferenteApple(
                venta = ventaCambioDif,
                simboloMoneda = simboloMoneda,
                catalogo = uiState.catalogoCambioDiferente,
                cargandoCatalogo = uiState.cargandoCatalogoCambioDiferente,
                permitirCambioMenorValor = uiState.permitirCambioMenorValorCambioDiferente,
                procesando = uiState.procesandoCambioDiferente,
                errorMensaje = uiState.errorCambioDiferente,
                diferenciaExito = uiState.diferenciaExitoCambioDiferente,
                onBuscarCatalogo = { viewModel.buscarCatalogoCambioDiferente(it) },
                onConfirmar = { itDev, cantDev, cond, mot, prodsNuevos, metDiff, opId ->
                    viewModel.confirmarCambioProductoDiferente(
                        ventaId = ventaCambioDif.id,
                        itemDevuelto = itDev,
                        cantidadDevuelta = cantDev,
                        condicionEntrada = cond,
                        motivo = mot,
                        productosNuevos = prodsNuevos.map { itemN ->
                            com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository.ProductoCambioNuevoParam(
                                productoId = itemN.producto.indice,
                                presentacionId = itemN.presentacion.presentacionId,
                                cantidad = itemN.cantidad,
                                recetaVerificada = itemN.recetaVerificada
                            )
                        },
                        metodoDiferencia = metDiff,
                        operationId = opId
                    )
                },
                onVolver = {
                    viewModel.limpiarEstadoCambioDiferente()
                    ventaParaCambioDiferente = null
                    ventaParaElegirDevolucion = ventaCambioDif
                },
                onListo = {
                    viewModel.limpiarEstadoCambioDiferente()
                    ventaParaCambioDiferente = null
                }
            )
        }

        // ───────────────────────────── DEVOLVER DINERO (REEMBOLSO) ─────────────────────────────
        val ventaReembolso = ventaParaReembolso
        if (ventaReembolso != null) {
            com.app.administradorfarmadon.ventas.ventasdia.detalle.ui.PantallaReembolsoApple(
                venta = ventaReembolso,
                simboloMoneda = simboloMoneda,
                procesando = uiState.procesandoReembolso,
                errorMensaje = uiState.errorReembolso,
                devolucionExito = uiState.devolucionExitoReembolso,
                onConfirmar = { itemsDev, motivo, metodo, opId ->
                    viewModel.confirmarReembolso(
                        ventaId = ventaReembolso.id,
                        itemsADevolver = itemsDev,
                        motivo = motivo,
                        metodoReembolso = metodo,
                        operationId = opId
                    )
                },
                onVolver = {
                    viewModel.limpiarEstadoReembolso()
                    ventaParaReembolso = null
                    ventaParaElegirDevolucion = ventaReembolso
                },
                onListo = {
                    viewModel.limpiarEstadoReembolso()
                    ventaParaReembolso = null
                }
            )
        }
    }
}
}
