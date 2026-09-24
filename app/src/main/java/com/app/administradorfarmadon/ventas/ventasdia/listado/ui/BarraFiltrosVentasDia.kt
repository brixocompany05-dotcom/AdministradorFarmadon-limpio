package com.app.administradorfarmadon.ventas.ventasdia.listado.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.ui.FDSearchField

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton

/**
 * Barra completa de filtros (Buscador, selector de estado y selector de medio de pago).
 */
@Composable
fun BarraFiltrosVentasDia(
    filtroTexto: String,
    filtroEstado: String,
    filtroMetodo: String,
    conteosEstado: Map<String, Int>,
    metodosDisponibles: List<String>,
    onTextoChange: (String) -> Unit,
    onEstadoChange: (String) -> Unit,
    onMetodoChange: (String) -> Unit,
    onBuscarEnDevoluciones: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Fila 1: Buscador (Izquierda) + Filtros de Estado (Derecha)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Buscador
            FDSearchField(
                busqueda = filtroTexto,
                onBusquedaChange = onTextoChange,
                placeholder = "Buscar por comprobante, cliente o cajero...",
                modifier = Modifier.weight(1f)
            )

            if (onBuscarEnDevoluciones != null) {
                OutlinedButton(
                    onClick = onBuscarEnDevoluciones,
                    shape = FDShapes.Small,
                    border = BorderStroke(1.dp, FDColors.Primary),
                    modifier = Modifier.height(44.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, null, modifier = Modifier.size(16.dp), tint = FDColors.Primary)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "TICKET DE OTRO TURNO O DÍA · BUSCAR EN DEVOLUCIONES",
                        style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.Primary
                    )
                }
            }

            // Filtros de estado con conteos [ n ]
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val estados = listOf(
                    Triple("TODOS", "Todos", conteosEstado["TODOS"] ?: 0),
                    Triple("COMPLETADA", "Completas", conteosEstado["COMPLETADA"] ?: 0),
                    Triple("DEVOLUCIONES", "Devueltas", conteosEstado["DEVOLUCIONES"] ?: 0),
                    Triple("ANULADA", "Anuladas", conteosEstado["ANULADA"] ?: 0)
                )
                estados.forEach { (clave, label, conteo) ->
                    val isSel = filtroEstado == clave
                    Surface(
                        onClick = { onEstadoChange(clave) },
                        color = if (isSel) FDColors.Primary else FDColors.InputBackground,
                        shape = FDShapes.Small,
                        modifier = Modifier.height(34.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 9.dp)
                        ) {
                            Text(
                                label,
                                style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = if (isSel) FontWeight.Black else FontWeight.Bold),
                                color = if (isSel) FDColors.PrimaryText else FDColors.TextSecondary
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "[$conteo]",
                                style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = if (isSel) FDColors.PrimaryText.copy(alpha = 0.8f) else FDColors.TextTertiary
                            )
                        }
                    }
                }
            }
        }

        // Filtro por método de pago (Fila secundaria si aplica)
        if (metodosDisponibles.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val opcionesMetodo = listOf("TODOS") + metodosDisponibles
                items(opcionesMetodo) { metodo ->
                    val isSel = filtroMetodo == metodo
                    val nombre = when (metodo) {
                        "TODOS" -> "Todos los métodos"
                        "EFECTIVO" -> "Efectivo"
                        "YAPE" -> "Yape"
                        "PLIN" -> "Plin"
                        "TARJETA_POS" -> "Tarjeta"
                        "TRANSFERENCIA" -> "Transferencia"
                        "CHEQUE" -> "Cheque"
                        "SIN_ESPECIFICAR" -> "Sin especificar"
                        else -> metodo
                    }
                    Surface(
                        onClick = { onMetodoChange(metodo) },
                        color = if (isSel) FDColors.Primary.copy(alpha = 0.12f) else FDColors.InputBackground,
                        shape = FDShapes.Small,
                        border = BorderStroke(1.dp, if (isSel) FDColors.Primary else FDColors.Border.copy(alpha = 0.4f)),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                            Text(
                                nombre,
                                style = FDType.Label.copy(fontSize = 10.sp, fontWeight = if (isSel) FontWeight.Black else FontWeight.Bold),
                                color = if (isSel) FDColors.Primary else FDColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
