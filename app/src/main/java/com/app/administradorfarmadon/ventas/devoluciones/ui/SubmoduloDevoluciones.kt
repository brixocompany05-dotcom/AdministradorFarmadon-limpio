package com.app.administradorfarmadon.ventas.devoluciones.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.TipoEstadoFarmadon
import com.app.administradorfarmadon.ventas.compartido.logica.descripcionTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.logica.esTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.compartido.ui.POSEstadoBar
import com.app.administradorfarmadon.ventas.compartido.ui.PanelCajaCerrada
import com.app.administradorfarmadon.ventas.devoluciones.busqueda.ui.PanelBusquedaDevolucion
import com.app.administradorfarmadon.ventas.devoluciones.cambio.ui.PanelQueSeLleva
import com.app.administradorfarmadon.ventas.devoluciones.logica.DevolucionesViewModel
import com.app.administradorfarmadon.ventas.devoluciones.reembolso.ui.PanelLiquidacionReembolso
import com.app.administradorfarmadon.ventas.devoluciones.seleccion.ui.PanelSeleccionItemsDevolucion
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * PANTALLA DE DEVOLUCIONES Y NOTAS DE CRÉDITO POS (R1/R3/R6/R8/R12/R14/R17).
 * Arquitectura de Paneles Especializados (Opción D confirmada):
 * - Sin venta seleccionada: Buscador a pantalla completa ([PanelBusquedaDevolucion]).
 * - Con venta seleccionada: Franja de cabecera con botón CAMBIAR VENTA + 3 columnas fijas:
 *   Col 1 (36%): Qué Devuelve ([PanelSeleccionItemsDevolucion])
 *   Col 2 (36%): Qué Se Lleva ([PanelQueSeLleva])
 *   Col 3 (28%): Resultado / Liquidación ([PanelLiquidacionReembolso])
 */
@Composable
fun SubmoduloDevoluciones(
    simboloMoneda: String = "S/",
    ventaInicial: Venta? = null,
    onVentaConsumida: () -> Unit = {},
    onAbrirCaja: () -> Unit = {},
    viewModel: DevolucionesViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val ocupado = uiState.procesandoDevolucion || uiState.procesandoCambio

    LaunchedEffect(Unit) {
        viewModel.reconectar()
    }
    // Consumo inmediato de venta precargada
    LaunchedEffect(ventaInicial) {
        if (ventaInicial != null) {
            viewModel.precargarVenta(ventaInicial)
            onVentaConsumida()
        }
    }

    // Solo el éxito se autolimpia; el error queda hasta cierre manual (R3).
    LaunchedEffect(uiState.mensajeExito) {
        if (uiState.mensajeExito != null) {
            delay(4000)
            viewModel.limpiarNotificaciones()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (uiState.cajaCargando) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = FDColors.Primary, strokeWidth = 3.dp)
            }
        } else if (!uiState.cajaAbierta) {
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
                // Alerta de Cambios pendientes de completar en servidor
                if (uiState.cambiosPendientesServidor.isNotEmpty()) {
                    Surface(
                        color = FDColors.Warning.copy(alpha = 0.08f),
                        shape = FDShapes.Small,
                        border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Cambios pendientes de completar (${uiState.cambiosPendientesServidor.size})",
                                style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black),
                                color = FDColors.Warning
                            )
                            uiState.cambiosPendientesServidor.take(3).forEach { dev ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "NC ${dev.numeroCompleto} · $simboloMoneda ${String.format(Locale.US, "%.2f", dev.montoReembolso)}",
                                        style = FDType.Body.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                        color = FDColors.TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = {
                                        viewModel.continuarCambioServidor(dev)
                                    }) {
                                        Text("COMPLETAR VENTA", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black), color = FDColors.Primary)
                                    }
                                }
                            }
                        }
                    }
                }

                val ventaActiva = uiState.ventaSeleccionada
                val tieneCambioPendiente = uiState.cambioPendiente != null

                if (ventaActiva == null && !tieneCambioPendiente) {
                    // Sin venta seleccionada: Buscador a pantalla completa (Opción D)
                    PanelBusquedaDevolucion(
                        uiState = uiState,
                        simboloMoneda = simboloMoneda,
                        onBusquedaChange = { viewModel.onBusquedaChange(it) },
                        onSeleccionarVenta = { viewModel.seleccionarVenta(it) },
                        onDiaChange = { viewModel.onDiaChange(it) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                } else {
                    // Con venta seleccionada: Cabecera con datos y botón CAMBIAR VENTA + 3 columnas (36% / 36% / 28%)
                    Surface(
                        color = FDColors.Surface,
                        shape = FDShapes.Small,
                        border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f, fill = false)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ReceiptLong,
                                    contentDescription = null,
                                    tint = FDColors.Primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                val textoVenta = if (ventaActiva != null) {
                                    "${ventaActiva.tipoComprobante} ${ventaActiva.numeroCompleto} · ${ventaActiva.cliente.nombre.ifBlank { "Cliente General" }} · $simboloMoneda ${String.format(Locale.US, "%.2f", ventaActiva.total)}"
                                } else {
                                    val cp = uiState.cambioPendiente!!
                                    "CAMBIO PENDIENTE NC ${cp.devolucion.numeroCompleto} · ${cp.cliente.nombre.ifBlank { "Cliente General" }} · $simboloMoneda ${String.format(Locale.US, "%.2f", cp.devolucion.montoReembolso)}"
                                }
                                Text(
                                    text = textoVenta,
                                    style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                                    color = FDColors.TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    if (tieneCambioPendiente) {
                                        viewModel.solicitarDescartePendiente()
                                    } else {
                                        viewModel.limpiarSeleccionVenta()
                                    }
                                },
                                enabled = !ocupado,
                                shape = FDShapes.Small,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(Icons.Default.SyncAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (tieneCambioPendiente) "DESCARTAR CAMBIO" else "CAMBIAR VENTA",
                                    style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black),
                                    color = FDColors.Primary
                                )
                            }
                        }
                    }

                    // 3 columnas fijas (36% / 36% / 28%)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Col 1: Qué Devuelve (36%)
                        PanelSeleccionItemsDevolucion(
                            uiState = uiState,
                            simboloMoneda = simboloMoneda,
                            onCondicionItem = { item, cond -> viewModel.setCondicionItem(item, cond) },
                            onToggleItem = { item, sel -> viewModel.toggleItem(item, sel) },
                            onSumarCantidad = { item, cant -> viewModel.setCantidadItem(item, cant) },
                            onRestarCantidad = { item, cant -> viewModel.setCantidadItem(item, cant) },
                            modifier = Modifier.weight(0.36f)
                        )

                        // Col 2: Qué Se Lleva (36%)
                        PanelQueSeLleva(
                            uiState = uiState,
                            simboloMoneda = simboloMoneda,
                            onBusquedaCambioChange = { viewModel.onBusquedaCambioChange(it) },
                            onTogglePresentaciones = { viewModel.togglePresentaciones(it) },
                            onAgregarItemNuevo = { prod, pres -> viewModel.agregarItemNuevo(prod, pres) },
                            onSetCantidadNuevo = { prodId, presId, cant -> viewModel.setCantidadNuevo(prodId, presId, cant) },
                            onQuitarItemNuevo = { prodId, presId -> viewModel.quitarItemNuevo(prodId, presId) },
                            onToggleRecetaNuevo = { prodId, presId, rec -> viewModel.toggleRecetaNuevo(prodId, presId, rec) },
                            modifier = Modifier.weight(0.36f)
                        )

                        // Col 3: Resumen y Liquidación (28%)
                        PanelLiquidacionReembolso(
                            uiState = uiState,
                            simboloMoneda = simboloMoneda,
                            onMotivoChange = { viewModel.setMotivo(it) },
                            onMetodoReembolsoChange = { viewModel.setMetodoReembolso(it) },
                            onMetodoNuevoChange = { viewModel.setMetodoNuevo(it) },
                            onConfirmarDevolucion = { viewModel.solicitarRevision() },
                            onConfirmarCambio = { viewModel.solicitarRevision() },
                            onCompletarVentaPendiente = { viewModel.solicitarRevision() },
                            onDescartarCambioPendiente = { viewModel.solicitarDescartePendiente() },
                            modifier = Modifier.weight(0.28f)
                        )
                    }
                }
            }
        }

        // Franja de Estado única: solo cuando el módulo está operable (caja abierta y turno no vencido)
        if (uiState.cajaAbierta && !uiState.estadoCaja.esTurnoVencido) {
            val cambioPend = uiState.cambioPendiente
            when {
                uiState.error != null -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.PELIGRO,
                        mensaje = uiState.error ?: "",
                        textoAccion = "REINTENTAR",
                        onAccion = { viewModel.reconectar() },
                        onCerrar = { viewModel.limpiarNotificaciones() }
                    )
                }
                uiState.avisoImpresion != null -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.ALERTA,
                        mensaje = uiState.avisoImpresion ?: "",
                        onCerrar = { viewModel.limpiarAvisoImpresion() }
                    )
                }
                cambioPend != null -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.ALERTA,
                        mensaje = "NC ${cambioPend.devolucion.numeroCompleto} emitida, venta pendiente: ${cambioPend.errorVenta}"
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

    // Diálogos de Confirmación y Seguridad

    // Hoja de revisión previa: el SÍ ejecuta, CANCELAR no toca nada.
    val resumenRevision = if (uiState.mostrarRevisionFinal) {
        com.app.administradorfarmadon.ventas.devoluciones.logica.ResumenRevisionPos.armar(uiState, simboloMoneda)
    } else null
    com.app.administradorfarmadon.ventas.devoluciones.reembolso.ui.HojaRevisionDevolucion(
        resumen = resumenRevision,
        ocupado = ocupado,
        onCancelar = { viewModel.cerrarRevision() },
        onConfirmar = {
            val modo = resumenRevision?.modo
            viewModel.cerrarRevision()
            when (modo) {
                com.app.administradorfarmadon.ventas.devoluciones.logica.ModoRevision.DESCARTE ->
                    viewModel.descartarCambioPendiente()
                com.app.administradorfarmadon.ventas.devoluciones.logica.ModoRevision.PENDIENTE ->
                    viewModel.completarVentaPendiente(context)
                com.app.administradorfarmadon.ventas.devoluciones.logica.ModoRevision.CAMBIO ->
                    viewModel.confirmarCambio(context)
                else -> viewModel.confirmarDevolucion(context)
            }
        }
    )
}
