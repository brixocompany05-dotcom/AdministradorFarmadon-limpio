package com.app.administradorfarmadon.ventas.devoluciones.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemCambioNuevo
import com.app.administradorfarmadon.ventas.devoluciones.cambio.ui.FilaItemNuevo
import com.app.administradorfarmadon.ventas.devoluciones.cambio.ui.SeccionQueSeLleva
import com.app.administradorfarmadon.ventas.devoluciones.logica.DevolucionesUiState
import java.util.Locale
import kotlin.math.abs

/**
 * Mesa de trabajo de Cambio por Producto estilo Apple SaaS (R18, R22).
 * Formato acoplado en 2 subpaneles (Catálogo a la izquierda y Canasta a la derecha), con barra de acción inferior.
 */
@Composable
fun PasoResolverCambioDevolucion(
    uiState: DevolucionesUiState,
    simboloMoneda: String,
    onVolverElegirAccion: () -> Unit,
    onBusquedaCambioChange: (String) -> Unit,
    onTogglePresentaciones: (String) -> Unit,
    onAgregarItemNuevo: (MoldeProductos, PresentacionProducto) -> Unit,
    onSetCantidadNuevo: (String, String, Int) -> Unit,
    onQuitarItemNuevo: (String, String) -> Unit,
    onToggleRecetaNuevo: (String, String, Boolean) -> Unit,
    onConfirmarCambio: () -> Unit,
    onCancelar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val venta = uiState.ventaSeleccionada ?: return
    val ocupado = uiState.procesandoDevolucion || uiState.procesandoCambio

    val totalDevuelto = uiState.montoReembolsoCalculado
    val totalNuevos = uiState.totalNuevos
    val diferencia = totalNuevos - totalDevuelto
    val puedeConfirmar = uiState.itemsNuevos.isNotEmpty() && !ocupado

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ÁREA DE 2 SUBPANELES: CATÁLOGO Y CANASTA DE REEMPLAZO
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // SUBPANEL IZQUIERDO: CATÁLOGO DE REEMPLAZO (50% de ancho)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (FDColors.isDark) Color(0xFF121215) else Color.White,
                border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF24242A) else Color(0xFFE2E2E7)),
                modifier = Modifier
                    .weight(0.5f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CATÁLOGO DE REEMPLAZO",
                            fontFamily = InterPremium,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E),
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            text = "Toca + Llevar",
                            fontFamily = InterPremium,
                            fontSize = 11.sp,
                            color = Color(0xFF3B82F6)
                        )
                    }

                    SeccionQueSeLleva(
                        uiState = uiState,
                        simbolo = simboloMoneda,
                        onBusquedaCambioChange = onBusquedaCambioChange,
                        onTogglePresentaciones = onTogglePresentaciones,
                        onAgregarItemNuevo = onAgregarItemNuevo,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // SUBPANEL DERECHO: PRODUCTOS SELECCIONADOS (50% de ancho)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (FDColors.isDark) Color(0xFF121215) else Color.White,
                border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF24242A) else Color(0xFFE2E2E7)),
                modifier = Modifier
                    .weight(0.5f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PRODUCTOS SELECCIONADOS (${uiState.itemsNuevos.size})",
                            fontFamily = InterPremium,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E),
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            text = "Crédito: $simboloMoneda ${String.format(Locale.US, "%.2f", totalDevuelto)}",
                            fontFamily = InterPremium,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (FDColors.isDark) Color.White else Color(0xFF111113)
                        )
                    }

                    if (uiState.itemsNuevos.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Canasta de reemplazo vacía",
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
                            items(uiState.itemsNuevos, key = { "${it.productoId}_${it.presentacionId}" }) { nuevo ->
                                FilaItemNuevo(
                                    item = nuevo,
                                    simbolo = simboloMoneda,
                                    bloqueado = ocupado,
                                    onSumar = { onSetCantidadNuevo(nuevo.productoId, nuevo.presentacionId, nuevo.cantidad + 1) },
                                    onRestar = { onSetCantidadNuevo(nuevo.productoId, nuevo.presentacionId, nuevo.cantidad - 1) },
                                    onQuitar = { onQuitarItemNuevo(nuevo.productoId, nuevo.presentacionId) },
                                    onReceta = { onToggleRecetaNuevo(nuevo.productoId, nuevo.presentacionId, it) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // BARRA INFERIOR INTEGRADA DE LIQUIDACIÓN
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (FDColors.isDark) Color(0xFF121215) else Color.White,
            border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF24242A) else Color(0xFFE2E2E7)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Etiqueta de saldo
                val (etiquetaSaldo, montoTexto) = when {
                    diferencia > 0.009 -> "Diferencia a Cobrar" to "+ $simboloMoneda ${String.format(Locale.US, "%.2f", diferencia)}"
                    diferencia < -0.009 -> "Vuelto a Entregar" to "- $simboloMoneda ${String.format(Locale.US, "%.2f", abs(diferencia))}"
                    else -> "Balance Exacto" to "$simboloMoneda 0.00"
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Total reemplazo: $simboloMoneda ${String.format(Locale.US, "%.2f", totalNuevos)}",
                        fontFamily = InterPremium,
                        fontSize = 12.sp,
                        color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = etiquetaSaldo.uppercase(),
                            fontFamily = InterPremium,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E),
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            text = montoTexto,
                            fontFamily = InterPremium,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (FDColors.isDark) Color.White else Color(0xFF111113)
                        )
                    }

                    Surface(
                        onClick = onCancelar,
                        shape = RoundedCornerShape(7.dp),
                        color = if (FDColors.isDark) Color(0xFF222228) else Color(0xFFEAEAEF)
                    ) {
                        Text(
                            text = "Cancelar",
                            fontFamily = InterPremium,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (FDColors.isDark) Color.White else Color(0xFF111113),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }

                    Surface(
                        onClick = onConfirmarCambio,
                        enabled = puedeConfirmar,
                        shape = RoundedCornerShape(7.dp),
                        color = if (puedeConfirmar) Color(0xFF2563EB) else Color(0xFF3F3F46)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (ocupado) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(13.dp))
                            }
                            Text(
                                text = when {
                                    diferencia > 0.009 -> "Cobrar y Finalizar"
                                    diferencia < -0.009 -> "Vuelto y Finalizar"
                                    else -> "Confirmar Cambio"
                                },
                                fontFamily = InterPremium,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}
