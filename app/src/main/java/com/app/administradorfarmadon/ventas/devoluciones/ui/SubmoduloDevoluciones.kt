package com.app.administradorfarmadon.ventas.devoluciones.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.ventas.compartido.logica.CondicionDevolucion
import com.app.administradorfarmadon.ventas.compartido.logica.PosNavState
import com.app.administradorfarmadon.ventas.compartido.logica.descripcionTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.logica.esTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.compartido.ui.PanelCajaCerrada
import com.app.administradorfarmadon.ventas.devoluciones.busqueda.ui.PanelBusquedaDevolucion
import com.app.administradorfarmadon.ventas.devoluciones.logica.DevolucionesViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Modos de resolución de devolución dentro de la mesa de trabajo */
enum class ModoTramiteDevolucion {
    REEMBOLSO,
    CAMBIO
}

/**
 * PANTALLA DE DEVOLUCIONES Y CAMBIOS (R1, R3, R4, R18, R22).
 * Arquitectura Master-Detail acoplada estilo Apple / Linear:
 * - Panel Izquierdo (340dp): Historial de comprobantes y buscador directo.
 * - Panel Derecho: Mesa de resolución con selector segmentado de modo y acciones acopladas.
 * - Cero selectores de paso flotantes, cero textos decorativos y cero vacíos estirados.
 */
@Composable
fun SubmoduloDevoluciones(
    simboloMoneda: String = "S/",
    ventaInicial: Venta? = null,
    onVentaConsumida: () -> Unit = {},
    onAbrirCaja: () -> Unit = {},
    viewModel: DevolucionesViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    // Modo de resolución activo (Reembolso por defecto)
    var modoTramite by remember(uiState.ventaSeleccionada?.id) {
        mutableStateOf(if (uiState.cambioPendiente != null) ModoTramiteDevolucion.CAMBIO else ModoTramiteDevolucion.REEMBOLSO)
    }

    LaunchedEffect(Unit) {
        viewModel.reconectar()
    }

    // Consumo inmediato de venta precargada desde otro submódulo
    LaunchedEffect(ventaInicial) {
        if (ventaInicial != null) {
            viewModel.precargarVenta(ventaInicial)
            onVentaConsumida()
        }
    }

    // Limpieza de estado al salir del módulo para garantizar pantalla limpia al reingresar (R22)
    DisposableEffect(Unit) {
        onDispose {
            viewModel.limpiarSeleccionVenta()
            PosNavState.tecladoTactilVisible = false
        }
    }

    LaunchedEffect(modoTramite) {
        PosNavState.tecladoTactilVisible = false
    }

    val listaVentas = if (uiState.busquedaTexto.isNotBlank()) uiState.resultadosBusqueda else uiState.ventasDelDia

    // Limpieza de avisos de éxito tras 4 segundos (R3)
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
                CircularProgressIndicator(color = Color(0xFF2563EB), strokeWidth = 2.5.dp)
            }
        } else if (!uiState.cajaAbierta) {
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
            // ARQUITECTURA MASTER-DETAIL ACOPLADA
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // PANEL IZQUIERDO: HISTORIAL COMPACTO DE VENTAS (340dp)
                PanelBusquedaDevolucion(
                    uiState = uiState,
                    simboloMoneda = simboloMoneda,
                    ventaSeleccionadaId = uiState.ventaSeleccionada?.id,
                    onBusquedaChange = { viewModel.onBusquedaChange(it) },
                    onSeleccionarVenta = { venta ->
                        viewModel.seleccionarVenta(venta)
                        // Pre-selección única solo si la venta contiene un único ítem con cantidad devolvible igual a 1 (R22)
                        if (venta.items.size == 1 && venta.items.first().cantidadDevolvible == 1) {
                            val unicoItem = venta.items.first()
                            viewModel.toggleItem(unicoItem, true)
                            viewModel.setCondicionItem(unicoItem, CondicionDevolucion.APTA)
                        }
                        if (uiState.motivo.isBlank()) {
                            viewModel.setMotivo("Devolución en mostrador")
                        }
                    },
                    onDiaChange = { viewModel.onDiaChange(it) },
                    modifier = Modifier.width(340.dp)
                )

                // PANEL DERECHO: MESA DE TRABAJO Y RESOLUCIÓN
                val ventaActiva = uiState.ventaSeleccionada
                if (ventaActiva == null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (FDColors.isDark) Color(0xFF121215) else Color.White,
                        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF24242A) else Color(0xFFE2E2E7)),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Text(
                                    text = "🧾",
                                    fontSize = 32.sp
                                )
                                Text(
                                    text = "Selecciona un comprobante de la lista",
                                    fontFamily = InterPremium,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (FDColors.isDark) Color.White else Color(0xFF111113)
                                )
                                Text(
                                    text = "Elige una boleta del panel izquierdo para procesar su devolución o cambio.",
                                    fontFamily = InterPremium,
                                    fontSize = 12.sp,
                                    color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E)
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // CABECERA COMPACTA: COMPROBANTE + SELECTOR SEGMENTADO (DEVOLUCIÓN VS CAMBIO)
                        CabeceraResolucionDevolucion(
                            venta = ventaActiva,
                            modoTramite = modoTramite,
                            onModoChange = { nuevoModo -> modoTramite = nuevoModo }
                        )

                        // MESA DE TRABAJO SEGÚN MODO
                        if (modoTramite == ModoTramiteDevolucion.CAMBIO) {
                            PasoResolverCambioDevolucion(
                                uiState = uiState,
                                simboloMoneda = simboloMoneda,
                                onVolverElegirAccion = { modoTramite = ModoTramiteDevolucion.REEMBOLSO },
                                onBusquedaCambioChange = { viewModel.onBusquedaCambioChange(it) },
                                onTogglePresentaciones = { viewModel.togglePresentaciones(it) },
                                onAgregarItemNuevo = { prod, pres -> viewModel.agregarItemNuevo(prod, pres) },
                                onSetCantidadNuevo = { prodId, presId, cant -> viewModel.setCantidadNuevo(prodId, presId, cant) },
                                onQuitarItemNuevo = { prodId, presId -> viewModel.quitarItemNuevo(prodId, presId) },
                                onToggleRecetaNuevo = { prodId, presId, rec -> viewModel.toggleRecetaNuevo(prodId, presId, rec) },
                                onConfirmarCambio = { viewModel.solicitarRevision() },
                                onCancelar = {
                                    viewModel.limpiarSeleccionVenta()
                                },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            PasoResolverReembolsoDevolucion(
                                uiState = uiState,
                                simboloMoneda = simboloMoneda,
                                onVolverElegirAccion = { viewModel.limpiarSeleccionVenta() },
                                onToggleItem = { item, sel -> viewModel.toggleItem(item, sel) },
                                onCondicionItem = { item, cond -> viewModel.setCondicionItem(item, cond) },
                                onSumarCantidad = { item, cant -> viewModel.setCantidadItem(item, cant) },
                                onRestarCantidad = { item, cant -> viewModel.setCantidadItem(item, cant) },
                                onMetodoReembolsoChange = { id -> viewModel.setMetodoReembolso(id) },
                                onConfirmarReembolso = { viewModel.solicitarRevision() },
                                onCancelar = {
                                    viewModel.limpiarSeleccionVenta()
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Cabecera compacta que muestra los datos del comprobante y el selector segmentado de trámite.
 */
@Composable
private fun CabeceraResolucionDevolucion(
    venta: Venta,
    modoTramite: ModoTramiteDevolucion,
    onModoChange: (ModoTramiteDevolucion) -> Unit
) {
    val fmtHora = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val hora = if (venta.fechaHoraMs > 0) fmtHora.format(Date(venta.fechaHoraMs)) else "--:--"
    val cajero = venta.cajeroNombre.ifBlank { "Cajero" }
    val cliente = venta.cliente.nombre.ifBlank { "Consumidor Final" }
    val tipoComp = venta.tipoComprobante.uppercase().ifBlank { "BOLETA" }
    val numComp = venta.numeroCompleto.ifBlank { venta.id.takeLast(6) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (FDColors.isDark) Color(0xFF121215) else Color.White,
        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF24242A) else Color(0xFFE2E2E7)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Datos del comprobante sin texto decorativo
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "$tipoComp $numComp".trim(),
                    fontFamily = InterPremium,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (FDColors.isDark) Color.White else Color(0xFF111113)
                )
                Text(
                    text = "·",
                    color = if (FDColors.isDark) Color(0xFF5E5E66) else Color(0xFFA0A0AB)
                )
                Text(
                    text = "$cliente · $hora ($cajero)",
                    fontFamily = InterPremium,
                    fontSize = 12.5.sp,
                    color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E)
                )
            }

            // Selector segmentado limpio (Devolución vs Cambio)
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (FDColors.isDark) Color(0xFF222228) else Color(0xFFEAEAEF)
            ) {
                Row(modifier = Modifier.padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    val esReembolso = modoTramite == ModoTramiteDevolucion.REEMBOLSO
                    Surface(
                        onClick = { onModoChange(ModoTramiteDevolucion.REEMBOLSO) },
                        shape = RoundedCornerShape(6.dp),
                        color = if (esReembolso) (if (FDColors.isDark) Color(0xFF18181C) else Color.White) else Color.Transparent
                    ) {
                        Text(
                            text = "Devolución de Dinero",
                            fontFamily = InterPremium,
                            fontSize = 12.sp,
                            fontWeight = if (esReembolso) FontWeight.Bold else FontWeight.Medium,
                            color = if (esReembolso) (if (FDColors.isDark) Color.White else Color(0xFF111113)) else (if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E)),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    Surface(
                        onClick = { onModoChange(ModoTramiteDevolucion.CAMBIO) },
                        shape = RoundedCornerShape(6.dp),
                        color = if (!esReembolso) (if (FDColors.isDark) Color(0xFF18181C) else Color.White) else Color.Transparent
                    ) {
                        Text(
                            text = "Cambio por Producto",
                            fontFamily = InterPremium,
                            fontSize = 12.sp,
                            fontWeight = if (!esReembolso) FontWeight.Bold else FontWeight.Medium,
                            color = if (!esReembolso) (if (FDColors.isDark) Color.White else Color(0xFF111113)) else (if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E)),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}
