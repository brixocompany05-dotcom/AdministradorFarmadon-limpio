package com.app.administradorfarmadon.ventas.ventasdia.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
                titulo = "TURNO CERRADO",
                descripcion = "No tienes un turno de caja abierto. Ábrelo para operar en el punto de venta.",
                textoBoton = "ABRIR TURNO",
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
                titulo = "TURNO VENCIDO",
                descripcion = desc,
                textoBoton = "IR AL CIERRE",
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

                // 3. Layout Dividido: Historial de Ventas (65%) | Detalle de Operación (35%)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // PANEL IZQUIERDO: LISTADO (65%)
                    POSSurfacePanel(
                        titulo = "Historial de Ventas del Día",
                        modifier = Modifier.weight(0.65f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Barra de Filtros (Buscador, Estados y Métodos)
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

                            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f))

                            // Contenedor de la Tabla Viva
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                if (uiState.cargando && uiState.ventas.isEmpty()) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = FDColors.Primary, strokeWidth = 2.5.dp)
                                    }
                                } else if (uiState.ventasFiltradas.isEmpty()) {
                                    POSEmptyState(
                                        icono = Icons.AutoMirrored.Filled.ReceiptLong,
                                        titulo = if (uiState.ventas.isEmpty()) "Sin ventas registradas hoy" else "Sin resultados para el filtro",
                                        subtitulo = if (uiState.ventas.isEmpty()) "Las ventas efectuadas hoy aparecerán aquí en vivo." else "Intenta ajustando el texto de búsqueda o el filtro de estado."
                                    )
                                } else {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        // Encabezados de Tabla
                                        Surface(
                                            color = FDColors.InputBackground.copy(alpha = 0.5f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("HORA", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary, modifier = Modifier.weight(0.7f))
                                                Text("COMPROBANTE", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary, modifier = Modifier.weight(1.3f))
                                                Text("CLIENTE", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary, modifier = Modifier.weight(1.6f))
                                                Text("CAJERO", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary, modifier = Modifier.weight(1f))
                                                Text("TOTAL", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                                                Text("ESTADO", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary, modifier = Modifier.weight(1.1f), textAlign = TextAlign.Center)
                                            }
                                        }

                                        LazyColumn(
                                            modifier = Modifier.weight(1f).fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                            contentPadding = PaddingValues(vertical = 4.dp)
                                        ) {
                                            items(uiState.ventasFiltradas, key = { it.id }) { venta ->
                                                val isSel = uiState.ventaSeleccionada?.id == venta.id

                                                FilaVentaDia(
                                                    venta = venta,
                                                    simboloMoneda = simboloMoneda,
                                                    estaSeleccionada = isSel,
                                                    onClick = { viewModel.seleccionarVenta(venta) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // PANEL DERECHO: DETALLE DE OPERACIÓN (35%)
                    POSSurfacePanel(
                        titulo = "Detalle de Operación",
                        modifier = Modifier.weight(0.35f)
                    ) {
                        val venta = uiState.ventaSeleccionada
                        if (venta == null) {
                            DetalleVaciaState()
                        } else {
                            val esTurnoCerrado = uiState.ventaPerteneceATurnoCerrado(venta)
                            val devsVenta = uiState.devolucionesDia.filter { it.ventaId == venta.id }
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
                        textoAccion = "REINTENTAR",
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
