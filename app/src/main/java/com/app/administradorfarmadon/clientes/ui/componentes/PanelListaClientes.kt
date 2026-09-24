package com.app.administradorfarmadon.clientes.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PeopleOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.clientes.logica.ClientesUiState
import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.TipoEstadoFarmadon
import com.app.administradorfarmadon.ventas.compartido.ui.POSBadge
import com.app.administradorfarmadon.ventas.compartido.ui.POSEmptyState
import com.app.administradorfarmadon.ventas.compartido.ui.POSSurfacePanel

/**
 * Panel de Lista del Directorio de Clientes (55% de pantalla).
 */
@Composable
fun PanelListaClientes(
    uiState: ClientesUiState,
    onSeleccionarCliente: (ClienteFarmacia) -> Unit,
    modifier: Modifier = Modifier
) {
    POSSurfacePanel(
        titulo = if (uiState.filtroTexto.isBlank()) {
            val total = if (uiState.totalClientesServidor > 0) uiState.totalClientesServidor else uiState.clientes.size
            "Clientes Registrados ($total)"
        } else {
            "Clientes Encontrados (${uiState.clientesFiltrados.size})"
        },
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (uiState.cargando && uiState.clientes.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = FDColors.Primary, strokeWidth = 2.dp)
                }
            } else if (uiState.clientesFiltrados.isEmpty()) {
                POSEmptyState(
                    icono = Icons.Default.PeopleOutline,
                    titulo = if (uiState.clientes.isEmpty()) "Directorio Vacío" else "Sin coincidencias",
                    subtitulo = if (uiState.clientes.isEmpty()) {
                        "Los clientes se registran automáticamente al identificarlos durante una venta en el Punto de Venta (POS)."
                    } else {
                        "Prueba con otro término de búsqueda."
                    }
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Encabezados
                    Surface(
                        color = FDColors.InputBackground.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("DOCUMENTO", style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary, modifier = Modifier.weight(1f))
                            Text("NOMBRE / RAZÓN SOCIAL", style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary, modifier = Modifier.weight(1.8f))
                            Text("TELÉFONO", style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary, modifier = Modifier.weight(1f))
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(uiState.clientesFiltrados) { cliente ->
                            val isSel = uiState.clienteSeleccionado?.id == cliente.id

                            Surface(
                                onClick = { onSeleccionarCliente(cliente) },
                                color = if (isSel) FDColors.Primary.copy(alpha = 0.08f) else FDColors.Surface,
                                shape = FDShapes.Small,
                                border = BorderStroke(1.dp, if (isSel) FDColors.Primary else FDColors.Border.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        POSBadge(
                                            texto = cliente.tipoDocumento,
                                            tipo = if (cliente.esDni) TipoEstadoFarmadon.EXITO else TipoEstadoFarmadon.ALERTA
                                        )
                                        Text(
                                            cliente.numeroDocumento,
                                            style = FDType.Numeric.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                            color = FDColors.TextPrimary
                                        )
                                    }

                                    Text(
                                        cliente.nombre,
                                        style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 12.5.sp),
                                        color = FDColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1.8f)
                                    )

                                    Text(
                                        cliente.telefono.ifBlank { "---" },
                                        style = FDType.Caption.copy(fontSize = 11.5.sp),
                                        color = FDColors.TextSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
