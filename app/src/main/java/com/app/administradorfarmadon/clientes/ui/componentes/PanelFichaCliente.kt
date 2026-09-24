package com.app.administradorfarmadon.clientes.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContactPage
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.clientes.logica.ClientesUiState
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.TipoEstadoFarmadon
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.compartido.ui.POSBadge
import com.app.administradorfarmadon.ventas.compartido.ui.POSSurfacePanel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Panel de Ficha del Cliente e Historial de Compras (45% de pantalla).
 */
@Composable
fun PanelFichaCliente(
    uiState: ClientesUiState,
    simboloMoneda: String,
    modifier: Modifier = Modifier
) {
    POSSurfacePanel(
        titulo = "Ficha del Cliente e Historial",
        modifier = modifier
    ) {
        val cliente = uiState.clienteSeleccionado
        if (cliente == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Default.ContactPage,
                    null,
                    modifier = Modifier.size(56.dp),
                    tint = FDColors.TextTertiary.copy(alpha = 0.3f)
                )
                Spacer(Modifier.height(12.dp))
                Text("Selecciona un Cliente", style = FDType.Heading3.copy(fontWeight = FontWeight.Black), color = FDColors.TextSecondary)
                Spacer(Modifier.height(4.dp))
                Text("Elige un cliente de la lista para ver su ficha completa, datos de contacto e historial de compras.", style = FDType.Body, color = FDColors.TextTertiary, textAlign = TextAlign.Center)
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Tarjeta Principal de Ficha
                Surface(
                    color = FDColors.InputBackground.copy(alpha = 0.5f),
                    shape = FDShapes.Small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cliente.nombre, style = FDType.Heading3.copy(fontWeight = FontWeight.Black, fontSize = 16.sp), color = FDColors.TextPrimary)
                                Text("${cliente.tipoDocumento}: ${cliente.numeroDocumento}", style = FDType.Caption.copy(fontSize = 11.5.sp), color = FDColors.TextSecondary)
                            }
                            Surface(
                                color = FDColors.PrimarySubtle,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "${cliente.tipoDocumento} REGISTRADO",
                                    style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = FDColors.Primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (cliente.telefono.isNotBlank() || cliente.direccion.isNotBlank()) {
                            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f))
                            if (cliente.telefono.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.Phone, null, modifier = Modifier.size(14.dp), tint = FDColors.TextTertiary)
                                    Text(cliente.telefono, style = FDType.Caption.copy(fontSize = 11.sp), color = FDColors.TextPrimary)
                                }
                            }
                            if (cliente.direccion.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.LocationOn, null, modifier = Modifier.size(14.dp), tint = FDColors.TextTertiary)
                                    Text(cliente.direccion, style = FDType.Caption.copy(fontSize = 11.sp), color = FDColors.TextPrimary)
                                }
                            }
                        }
                    }
                }

                // Métricas del Cliente (Verdad Financiera)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = FDColors.Surface,
                        shape = FDShapes.Small,
                        border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.5f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("TOTAL COMPRADO", style = FDType.Label.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary)
                            Text("$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.totalComprasCliente)}", style = FDType.Numeric.copy(fontSize = 15.sp, fontWeight = FontWeight.Black, color = FDColors.Primary))
                        }
                    }

                    Surface(
                        color = FDColors.Surface,
                        shape = FDShapes.Small,
                        border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.5f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("COMPROBANTES", style = FDType.Label.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary)
                            Text("${uiState.totalOperacionesCliente} compras", style = FDType.Numeric.copy(fontSize = 15.sp, fontWeight = FontWeight.Black))
                        }
                    }

                    Surface(
                        color = FDColors.Surface,
                        shape = FDShapes.Small,
                        border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.5f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("TICKET PROMEDIO", style = FDType.Label.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary)
                            Text("$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.ticketPromedioCliente)}", style = FDType.Numeric.copy(fontSize = 15.sp, fontWeight = FontWeight.Black, color = FDColors.TextPrimary))
                        }
                    }
                }

                // Historial de Compras en Vivo
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("HISTORIAL DE COMPRAS EN ESTA SUCURSAL", style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary)

                    if (uiState.cargandoHistorial) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = FDColors.Primary, strokeWidth = 2.dp)
                        }
                    } else if (uiState.historialVentas.isEmpty()) {
                        Surface(
                            color = FDColors.InputBackground.copy(alpha = 0.3f),
                            shape = FDShapes.Small,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(16.dp)) {
                                Text("Este cliente aún no registra compras en esta sucursal.", style = FDType.Caption, color = FDColors.TextTertiary, textAlign = TextAlign.Center)
                            }
                        }
                    } else {
                        val fmtFecha = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(uiState.historialVentas) { venta ->
                                val fecha = if (venta.fechaHoraMs > 0) fmtFecha.format(Date(venta.fechaHoraMs)) else "--"
                                val (tipoBadge, textoBadge) = when (venta.estado) {
                                    Venta.ESTADO_COMPLETADA -> TipoEstadoFarmadon.EXITO to "COMPLETADA"
                                    Venta.ESTADO_DEVOLUCION_PARCIAL -> TipoEstadoFarmadon.ALERTA to "DEV. PARCIAL"
                                    Venta.ESTADO_DEVOLUCION_TOTAL -> TipoEstadoFarmadon.PELIGRO to "DEV. TOTAL"
                                    Venta.ESTADO_ANULADA -> TipoEstadoFarmadon.PELIGRO to "ANULADA"
                                    else -> TipoEstadoFarmadon.NEUTRO to venta.estado
                                }

                                Surface(
                                    color = FDColors.Surface,
                                    shape = FDShapes.Small,
                                    border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.3f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(venta.numeroCompleto, style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp), color = FDColors.TextPrimary)
                                            Text(fecha, style = FDType.Caption.copy(fontSize = 10.sp), color = FDColors.TextTertiary)
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                "$simboloMoneda ${String.format(Locale.US, "%.2f", venta.total)}",
                                                style = FDType.Numeric.copy(
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = if (venta.estado == Venta.ESTADO_ANULADA) FDColors.TextTertiary else FDColors.TextPrimary
                                                )
                                            )
                                            POSBadge(texto = textoBadge, tipo = tipoBadge)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
