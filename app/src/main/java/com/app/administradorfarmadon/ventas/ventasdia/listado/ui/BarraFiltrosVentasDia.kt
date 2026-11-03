package com.app.administradorfarmadon.ventas.ventasdia.listado.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.ventas.compartido.ui.FDSearchField

/**
 * Barra de filtros de Ventas del Día con diseño Apple iPadOS (R18, R22).
 * Unifica:
 * - Buscador rápido estilo Spotlight
 * - Control segmentado de estados en cápsula Apple (CircleShape)
 * - Selector desplegable de método de pago en pastilla sobria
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
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Fila 1: Buscador Spotlight + Selector de Método
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FDSearchField(
                busqueda = filtroTexto,
                onBusquedaChange = onTextoChange,
                placeholder = "Buscar por boleta, cliente o producto...",
                modifier = Modifier.weight(1f)
            )

            if (metodosDisponibles.isNotEmpty()) {
                SelectorMetodoPagoApple(
                    filtroMetodo = filtroMetodo,
                    metodosDisponibles = metodosDisponibles,
                    onMetodoChange = onMetodoChange
                )
            }
        }

        // Fila 2: Control Segmentado de Estados en Cápsula Apple
        SegmentedControlEstadosVentaApple(
            filtroEstado = filtroEstado,
            conteosEstado = conteosEstado,
            onEstadoChange = onEstadoChange,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Control segmentado en cápsula continua estilo Apple iOS / iPadOS
 */
@Composable
private fun SegmentedControlEstadosVentaApple(
    filtroEstado: String,
    conteosEstado: Map<String, Int>,
    onEstadoChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val estados = remember(conteosEstado) {
        listOf(
            Triple("TODOS", "Todos", conteosEstado["TODOS"] ?: 0),
            Triple("COMPLETADA", "Completas", conteosEstado["COMPLETADA"] ?: 0),
            Triple("DEVOLUCIONES", "Devueltas", conteosEstado["DEVOLUCIONES"] ?: 0),
            Triple("ANULADA", "Anuladas", conteosEstado["ANULADA"] ?: 0)
        )
    }

    Surface(
        color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA),
        shape = CircleShape,
        modifier = modifier.height(34.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            estados.forEach { (clave, label, conteo) ->
                val isSel = filtroEstado == clave

                Surface(
                    onClick = { onEstadoChange(clave) },
                    color = if (isSel) (if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White) else Color.Transparent,
                    shape = CircleShape,
                    border = if (isSel) BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFD2D2D7)) else null,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = label,
                            fontFamily = InterPremium,
                            fontSize = 11.5.sp,
                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSel) (if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)) else (if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)),
                            maxLines = 1
                        )

                        Spacer(Modifier.width(4.dp))

                        Surface(
                            shape = CircleShape,
                            color = if (isSel) (if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF0F0F3)) else Color.Transparent
                        ) {
                            Text(
                                text = "$conteo",
                                fontFamily = InterPremium,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSel) (if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)) else (if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B)),
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Selector desplegable de método de pago estilo pastilla Apple
 */
@Composable
private fun SelectorMetodoPagoApple(
    filtroMetodo: String,
    metodosDisponibles: List<String>,
    onMetodoChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpandido by remember { mutableStateOf(false) }
    val esFiltrado = filtroMetodo != "TODOS"
    val nombreMetodoActual = when (filtroMetodo) {
        "TODOS" -> "Método"
        "EFECTIVO" -> "Efectivo"
        "YAPE" -> "Yape"
        "PLIN" -> "Plin"
        "TARJETA_POS" -> "Tarjeta"
        "TRANSFERENCIA" -> "Transferencia"
        "CHEQUE" -> "Cheque"
        else -> filtroMetodo
    }

    Box(modifier = modifier) {
        Surface(
            onClick = { menuExpandido = true },
            color = if (esFiltrado) (if (FDColors.isDark) Color(0xFF14243B) else Color(0xFFEBF5FF)) else (if (FDColors.isDark) Color(0xFF242426) else Color(0xFFF5F5F7)),
            shape = CircleShape,
            border = BorderStroke(
                0.5.dp,
                if (esFiltrado) Color(0xFF0071E3) else (if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA))
            ),
            modifier = Modifier.height(38.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = if (esFiltrado) Color(0xFF0071E3) else (if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73))
                )
                Text(
                    text = nombreMetodoActual,
                    fontFamily = InterPremium,
                    fontSize = 12.sp,
                    fontWeight = if (esFiltrado) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (esFiltrado) Color(0xFF0071E3) else (if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F))
                )
                if (esFiltrado) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Limpiar filtro",
                        modifier = Modifier
                            .size(13.dp)
                            .clickable { onMetodoChange("TODOS") },
                        tint = Color(0xFF0071E3)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B)
                    )
                }
            }
        }

        DropdownMenu(
            expanded = menuExpandido,
            onDismissRequest = { menuExpandido = false }
        ) {
            val opciones = listOf("TODOS") + metodosDisponibles
            opciones.forEach { metodo ->
                val isSel = filtroMetodo == metodo
                val label = when (metodo) {
                    "TODOS" -> "Todos los métodos"
                    "EFECTIVO" -> "Efectivo"
                    "YAPE" -> "Yape"
                    "PLIN" -> "Plin"
                    "TARJETA_POS" -> "Tarjeta"
                    "TRANSFERENCIA" -> "Transferencia"
                    "CHEQUE" -> "Cheque"
                    else -> metodo
                }
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isSel) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = Color(0xFF0071E3)
                                )
                            } else {
                                Spacer(Modifier.width(15.dp))
                            }
                            Text(
                                text = label,
                                fontFamily = InterPremium,
                                fontSize = 12.5.sp,
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSel) Color(0xFF0071E3) else (if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F))
                            )
                        }
                    },
                    onClick = {
                        menuExpandido = false
                        onMetodoChange(metodo)
                    }
                )
            }
        }
    }
}
