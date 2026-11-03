package com.app.administradorfarmadon.ventas.devoluciones.busqueda.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.compartido.ui.SelectorFechaVentasPadre
import com.app.administradorfarmadon.ventas.devoluciones.logica.DevolucionesUiState
import com.app.administradorfarmadon.ventas.devoluciones.logica.ReglaPlazoDevolucion
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Panel Maestro izquierdo para el historial de ventas del turno (R18, R22).
 * Formato compacto (340dp), sin frases decorativas ni espacios vacíos estirados.
 */
@Composable
fun PanelBusquedaDevolucion(
    uiState: DevolucionesUiState,
    simboloMoneda: String,
    ventaSeleccionadaId: String?,
    onBusquedaChange: (String) -> Unit,
    onSeleccionarVenta: (Venta) -> Unit,
    onDiaChange: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ocupado = uiState.procesandoDevolucion || uiState.procesandoCambio

    val hoyDiaClave = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(HoraServidor.ahoraMs())) }
    val diaActual = uiState.diaSeleccionado.ifBlank { hoyDiaClave }
    val esHoy = diaActual == hoyDiaClave

    val textoFechaBoton = remember(diaActual, esHoy) {
        try {
            val partes = diaActual.split("-")
            if (partes.size == 3) {
                val fechaFmt = "${partes[2]}/${partes[1]}"
                if (esHoy) "Hoy · $fechaFmt" else fechaFmt
            } else diaActual
        } catch (_: Exception) {
            diaActual
        }
    }

    val listaVentas = if (uiState.busquedaTexto.isNotBlank()) uiState.resultadosBusqueda else uiState.ventasDelDia

    Surface(
        color = if (FDColors.isDark) Color(0xFF121215) else Color.White,
        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF24242A) else Color(0xFFE2E2E7)),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // CABECERA COMPACTA: TÍTULO + FECHA
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HISTORIAL DE TURNO",
                    fontFamily = InterPremium,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E),
                    letterSpacing = 0.5.sp
                )

                SelectorFechaVentasPadre(
                    texto = textoFechaBoton,
                    esFiltrado = !esHoy,
                    fechaActualIso = diaActual,
                    habilitado = !ocupado,
                    soloPasadasOHoy = true,
                    alinearAlFinal = true,
                    onFechaConfirmada = { _, _, _, _, fechaIso, _ ->
                        onDiaChange(fechaIso)
                    }
                )
            }

            // BUSCADOR COMPACTO DE ALTA PRECISIÓN
            Surface(
                color = if (FDColors.isDark) Color(0xFF1C1C21) else Color(0xFFF0F0F3),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF24242A) else Color(0xFFE2E2E7)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("🔍", fontSize = 12.sp)
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (uiState.busquedaTexto.isEmpty()) {
                            Text(
                                text = "Buscar por N° de boleta...",
                                fontFamily = InterPremium,
                                fontSize = 12.5.sp,
                                color = if (FDColors.isDark) Color(0xFF5E5E66) else Color(0xFFA0A0AB)
                            )
                        }
                        BasicTextField(
                            value = uiState.busquedaTexto,
                            onValueChange = onBusquedaChange,
                            enabled = !ocupado,
                            textStyle = TextStyle(
                                fontFamily = InterPremium,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (FDColors.isDark) Color.White else Color(0xFF111113)
                            ),
                            singleLine = true,
                            cursorBrush = SolidColor(Color(0xFF2563EB)),
                            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (uiState.busquedaTexto.isNotEmpty()) {
                        Surface(
                            onClick = { onBusquedaChange("") },
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = if (FDColors.isDark) Color(0xFF2C2C34) else Color(0xFFE2E2E7),
                            modifier = Modifier.size(20.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "✕",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E)
                                )
                            }
                        }
                    }
                }
            }

            // LISTA DE VENTAS COMPACTA
            if (uiState.buscando) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = Color(0xFF3B82F6),
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else if (listaVentas.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (uiState.busquedaTexto.isNotBlank()) "Sin coincidencias" else "No hay ventas en este turno",
                        fontFamily = InterPremium,
                        fontSize = 12.sp,
                        color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(listaVentas, key = { it.id }) { venta ->
                        val evalPlazo = remember(venta.fechaHoraMs, uiState.plazoDiasDevolucion) {
                            ReglaPlazoDevolucion.evaluar(venta.fechaHoraMs, uiState.plazoDiasDevolucion)
                        }
                        val esVencido = !evalPlazo.dentroDePlazo
                        val motivoBloqueo = if (esVencido) evalPlazo.mensajeBloqueo else null
                        val estaSeleccionada = venta.id == ventaSeleccionadaId

                        TarjetaVentaResumen(
                            venta = venta,
                            seleccionada = estaSeleccionada,
                            simbolo = simboloMoneda,
                            habilitada = !ocupado && !esVencido,
                            motivoBloqueo = motivoBloqueo,
                            onClick = { onSeleccionarVenta(venta) }
                        )
                    }
                }
            }
        }
    }
}
