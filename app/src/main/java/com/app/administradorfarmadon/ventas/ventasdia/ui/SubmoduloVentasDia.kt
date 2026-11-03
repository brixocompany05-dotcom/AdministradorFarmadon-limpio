package com.app.administradorfarmadon.ventas.ventasdia.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.app.administradorfarmadon.ventas.compartido.ui.POSEstadoBar
import com.app.administradorfarmadon.ventas.compartido.ui.POSSurfacePanel
import com.app.administradorfarmadon.ventas.compartido.ui.PanelCajaCerrada
import com.app.administradorfarmadon.ventas.ventasdia.anulacion.ui.DialogoConfirmarAnulacion
import com.app.administradorfarmadon.ventas.ventasdia.detalle.ui.DetalleVaciaState
import com.app.administradorfarmadon.ventas.ventasdia.detalle.ui.PanelDetalleVentaDia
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
    onDevolver: (Venta) -> Unit = {},
    onBuscarEnDevoluciones: (() -> Unit)? = null,
    onAbrirCaja: () -> Unit = {},
    viewModel: VentasDiaViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    // La escucha vive en el ViewModel; al entrar solo se reconecta si cambió el día Lima (R8).
    LaunchedEffect(Unit) {
        viewModel.reconectarSiCambioDia()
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val cajaAbierta = uiState.estadoCaja.estado == CajaSesion.ESTADO_ABIERTA
        if (uiState.cargando && !cajaAbierta) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = FDColors.Primary, strokeWidth = 3.dp)
            }
        } else if (!cajaAbierta) {
            PanelCajaCerrada(
                titulo = "Turno cerrado",
                descripcion = "No tienes un turno de caja abierto. Ábrelo para operar en el punto de venta.",
                textoBoton = "Abrir turno",
                onAbrirCaja = onAbrirCaja,
                modifier = Modifier.weight(1f)
            )
        } else if (uiState.estadoCaja.esTurnoVencido) {
            val descTurno = uiState.estadoCaja.descripcionTurnoVencido()
            val desc = if (descTurno.isNotBlank()) {
                "Tienes un turno pendiente de cierre $descTurno. Debes resolver el cierre antes de operar en el punto de venta."
            } else {
                "Tienes un turno de caja pendiente de cierre. Debes resolver el cierre antes de operar en el punto de venta."
            }
            PanelCajaCerrada(
                titulo = "Turno vencido",
                descripcion = desc,
                textoBoton = "Ir al cierre",
                icono = Icons.Default.LockClock,
                onAbrirCaja = onAbrirCaja,
                modifier = Modifier.weight(1f)
            )
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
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
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        onClick = { viewModel.seleccionarVenta(null) },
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
                                        color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                                    )
                                }
                                HorizontalDivider(thickness = 0.5.dp, color = if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA))
                                PanelDetalleVentaDia(
                                    venta = venta,
                                    simbolo = simboloMoneda,
                                    esDeTurnoCerrado = esTurnoCerrado,
                                    esTurnoVencido = uiState.estadoCaja.esTurnoVencido,
                                    imprimiendo = uiState.imprimiendoVentaId == venta.id,
                                    devolucionesDeVenta = devsVenta,
                                    onImprimir = { viewModel.imprimirTicket(context, venta) },
                                    onDevolver = { onDevolver(venta) },
                                    onAnular = { viewModel.abrirDialogoAnular(venta) },
                                    onImprimirConstanciaDevolucion = { dev -> viewModel.imprimirConstanciaDevolucion(context, venta, dev) }
                                )
                            }
                        }
                    } else {
                        // Vista iPadOS Master-Detail Split View (o móvil sin selección)
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // PANEL IZQUIERDO: LISTADO MASTER (44% en split, o 100% si es móvil sin selección)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                                border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA)),
                                modifier = Modifier
                                    .weight(if (esPantallaEstrecha) 1f else 0.44f)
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
                                                CircularProgressIndicator(
                                                    color = Color(0xFF0071E3),
                                                    strokeWidth = 2.5.dp,
                                                    modifier = Modifier.size(32.dp)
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

                            // PANEL DERECHO: DETALLE DEL COMPROBANTE DIGITAL (56% en split iPadOS)
                            if (!esPantallaEstrecha) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                                    border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA)),
                                    modifier = Modifier
                                        .weight(0.56f)
                                        .fillMaxHeight()
                                ) {
                                    if (haySeleccion && uiState.ventaSeleccionada != null) {
                                        val venta = uiState.ventaSeleccionada!!
                                        val esTurnoCerrado = uiState.ventaPerteneceATurnoCerrado(venta)
                                        val devsVenta = uiState.devolucionesDia.filter { it.ventaId == venta.id }

                                        Column(modifier = Modifier.fillMaxSize()) {
                                            // Cabecera Apple del Comprobante Digital con cápsula y botón cerrar
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = "🧾 Comprobante Digital",
                                                        fontFamily = InterPremium,
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                                                    )
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                                                        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA))
                                                    ) {
                                                        Text(
                                                            text = "${venta.tipoComprobante.uppercase()} ${venta.numeroCompleto}".trim(),
                                                            fontFamily = InterPremium,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }

                                                Surface(
                                                    onClick = { viewModel.seleccionarVenta(null) },
                                                    shape = CircleShape,
                                                    color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Default.Close,
                                                            contentDescription = "Cerrar comprobante",
                                                            modifier = Modifier.size(15.dp),
                                                            tint = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF86868B)
                                                        )
                                                    }
                                                }
                                            }

                                            HorizontalDivider(
                                                thickness = 0.5.dp,
                                                color = if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA)
                                            )

                                            PanelDetalleVentaDia(
                                                venta = venta,
                                                simbolo = simboloMoneda,
                                                esDeTurnoCerrado = esTurnoCerrado,
                                                esTurnoVencido = uiState.estadoCaja.esTurnoVencido,
                                                imprimiendo = uiState.imprimiendoVentaId == venta.id,
                                                devolucionesDeVenta = devsVenta,
                                                onImprimir = { viewModel.imprimirTicket(context, venta) },
                                                onDevolver = { onDevolver(venta) },
                                                onAnular = { viewModel.abrirDialogoAnular(venta) },
                                                onImprimirConstanciaDevolucion = { dev -> viewModel.imprimirConstanciaDevolucion(context, venta, dev) }
                                            )
                                        }
                                    } else {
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
    }

    // Modal de Confirmación de Anulación
    if (uiState.mostrarDialogoAnular && uiState.ventaAAnular != null) {
        val esDeTurnoCerrado = uiState.ventaPerteneceATurnoCerrado(uiState.ventaAAnular!!)
        DialogoConfirmarAnulacion(
            venta = uiState.ventaAAnular!!,
            simbolo = simboloMoneda,
            esDeTurnoCerrado = esDeTurnoCerrado,
            procesando = uiState.procesandoAnulacion,
            onDismiss = { viewModel.cerrarDialogoAnular() },
            onConfirmar = { motivo ->
                viewModel.anularVenta(uiState.ventaAAnular!!.id, motivo)
            }
        )
    }
}
