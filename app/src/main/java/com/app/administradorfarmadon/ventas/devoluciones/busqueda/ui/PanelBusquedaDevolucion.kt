package com.app.administradorfarmadon.ventas.devoluciones.busqueda.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.logica.diaLimaDeFechaUtc
import com.app.administradorfarmadon.ventas.compartido.logica.zonaLima
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.compartido.ui.FDSearchField
import com.app.administradorfarmadon.ventas.compartido.ui.POSEmptyState
import com.app.administradorfarmadon.ventas.compartido.ui.POSSurfacePanel
import com.app.administradorfarmadon.ventas.devoluciones.logica.DevolucionesUiState
import com.app.administradorfarmadon.ventas.devoluciones.logica.ReglaPlazoDevolucion
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Panel de búsqueda de tickets y ventas elegibles para devolución (Panel 1).
 * Soporta búsqueda por número flexible y selector de día contable (R1, R8, R12).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanelBusquedaDevolucion(
    uiState: DevolucionesUiState,
    simboloMoneda: String,
    onBusquedaChange: (String) -> Unit,
    onSeleccionarVenta: (Venta) -> Unit,
    onDiaChange: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ocupado = uiState.procesandoDevolucion || uiState.procesandoCambio
    var mostrarDatePicker by remember { mutableStateOf(false) }

    val hoyDiaClave = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(HoraServidor.ahoraMs())) }
    val diaActual = uiState.diaSeleccionado.ifBlank { hoyDiaClave }
    val esHoy = diaActual == hoyDiaClave

    val textoFechaBoton = remember(diaActual, esHoy) {
        try {
            val partes = diaActual.split("-")
            if (partes.size == 3) {
                val fechaFmt = "${partes[2]}/${partes[1]}/${partes[0]}"
                if (esHoy) "Hoy ($fechaFmt)" else fechaFmt
            } else diaActual
        } catch (_: Exception) {
            diaActual
        }
    }

    POSSurfacePanel(
        titulo = "Buscar Venta / Ticket",
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FDSearchField(
                    busqueda = uiState.busquedaTexto,
                    onBusquedaChange = onBusquedaChange,
                    placeholder = "N° ticket, DNI o RUC...",
                    enabled = !ocupado,
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    onClick = { mostrarDatePicker = true },
                    enabled = !ocupado,
                    color = if (!esHoy) FDColors.Primary.copy(alpha = 0.12f) else FDColors.InputBackground,
                    shape = FDShapes.Small,
                    border = BorderStroke(
                        1.dp,
                        if (!esHoy) FDColors.Primary else FDColors.Border.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier.height(44.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = if (!esHoy) FDColors.Primary else FDColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = textoFechaBoton,
                            style = FDType.Label.copy(
                                fontSize = 12.sp,
                                fontWeight = if (!esHoy) FontWeight.Black else FontWeight.SemiBold
                            ),
                            color = if (!esHoy) FDColors.Primary else FDColors.TextSecondary
                        )
                    }
                }

                if (!esHoy) {
                    OutlinedButton(
                        onClick = { onDiaChange(hoyDiaClave) },
                        enabled = !ocupado,
                        shape = FDShapes.Small,
                        modifier = Modifier.height(44.dp)
                    ) {
                        Text(
                            "HOY",
                            style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.Primary
                        )
                    }
                }
            }

            Text(
                "También puedes devolver o cambiar ventas de otros turnos o de días anteriores.",
                style = FDType.Caption.copy(fontSize = 10.5.sp),
                color = FDColors.TextTertiary,
                modifier = Modifier.padding(horizontal = 2.dp)
            )

            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f))

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (uiState.buscando) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = FDColors.Primary, strokeWidth = 2.dp)
                    }
                } else {
                    val listaAMostrar = if (uiState.busquedaTexto.isNotBlank()) {
                        uiState.resultadosBusqueda
                    } else {
                        uiState.ventasDelDia
                    }

                    if (listaAMostrar.isEmpty()) {
                        val tituloVacio = if (uiState.busquedaTexto.isNotBlank()) {
                            "Venta no encontrada"
                        } else if (esHoy) {
                            "Sin ventas con stock devolvible"
                        } else {
                            "Sin ventas en esta fecha"
                        }

                        val subtituloVacio = if (uiState.busquedaTexto.isNotBlank()) {
                            "Verifica el número de comprobante, DNI o RUC."
                        } else if (esHoy) {
                            "Las ventas del día aparecerán aquí"
                        } else {
                            "No se registraron ventas con stock devolvible el $textoFechaBoton"
                        }

                        POSEmptyState(
                            icono = Icons.AutoMirrored.Filled.ReceiptLong,
                            titulo = tituloVacio,
                            subtitulo = subtituloVacio
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            items(listaAMostrar, key = { it.id }) { venta ->
                                val isSel = uiState.ventaSeleccionada?.id == venta.id
                                val evalPlazo = remember(venta.id, venta.fechaHoraMs, uiState.plazoDiasDevolucion) {
                                    ReglaPlazoDevolucion.evaluar(venta, uiState.plazoDiasDevolucion)
                                }
                                TarjetaVentaResumen(
                                    venta = venta,
                                    seleccionada = isSel,
                                    simbolo = simboloMoneda,
                                    habilitada = evalPlazo.dentroDePlazo,
                                    motivoBloqueo = evalPlazo.mensajeBloqueo,
                                    onClick = { if (evalPlazo.dentroDePlazo) onSeleccionarVenta(venta) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (mostrarDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { mostrarDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { msUtc ->
                        val msLima = diaLimaDeFechaUtc(msUtc)
                        val nuevoDia = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                            timeZone = zonaLima()
                        }.format(Date(msLima))
                        onDiaChange(nuevoDia)
                    }
                    mostrarDatePicker = false
                }) {
                    Text("SELECCIONAR", style = FDType.Label.copy(fontWeight = FontWeight.Bold), color = FDColors.Primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDatePicker = false }) {
                    Text("CANCELAR", color = FDColors.TextSecondary)
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = FDColors.Surface,
                    titleContentColor = FDColors.TextPrimary,
                    headlineContentColor = FDColors.Primary,
                    weekdayContentColor = FDColors.TextSecondary,
                    subheadContentColor = FDColors.TextSecondary,
                    yearContentColor = FDColors.TextPrimary,
                    currentYearContentColor = FDColors.Primary,
                    selectedYearContentColor = FDColors.PrimaryText,
                    selectedYearContainerColor = FDColors.Primary,
                    dayContentColor = FDColors.TextPrimary,
                    selectedDayContentColor = FDColors.PrimaryText,
                    selectedDayContainerColor = FDColors.Primary
                )
            )
        }
    }
}
