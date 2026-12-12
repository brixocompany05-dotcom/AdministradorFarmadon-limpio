package com.app.administradorfarmadon.ventas.cierrecaja.arqueo.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.cierrecaja.logica.CierreCajaUiState
import com.app.administradorfarmadon.ventas.compartido.ui.POSEmptyState
import java.util.Locale

/**
 * Panel de desglose de ventas por método de pago (Efectivo, Yape, Plin, Tarjeta, etc.).
 */
@Composable
fun PanelVentasMetodo(
    uiState: CierreCajaUiState,
    simboloMoneda: String
) {
    fun formatearMoneda(monto: Double) = String.format(Locale.US, "%s %.2f", simboloMoneda, monto)

    fun nombreMetodoResuelto(metodo: String): String = when (metodo) {
        "EFECTIVO" -> "Efectivo"
        "YAPE" -> "Yape"
        "PLIN" -> "Plin"
        "TARJETA_POS" -> "Tarjeta POS"
        "TRANSFERENCIA" -> "Transferencia"
        "CHEQUE" -> "Cheque"
        "CUENTA_CORRIENTE" -> "Fiar a cuenta (por cobrar)"
        else -> metodo
    }

    val ventasMap = uiState.estadoCaja.ventasPorMetodo
    val totalVentasTodas = ventasMap.values.sum()
    val ventasVisibles = ventasMap

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column {
            Text(
                "Ventas por Método de Pago",
                style = FDType.Heading2.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextPrimary
            )
            Text(
                "Ventas de hoy según forma de cobro. Lo fiado se muestra aparte: es por cobrar, no recaudado.",
                style = FDType.Caption.copy(fontSize = 11.5.sp),
                color = FDColors.TextSecondary
            )
        }

        Surface(
            color = EstiloApple.fondoPista,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Método de pago",
                    style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black),
                    color = FDColors.TextTertiary
                )
                Text(
                    "Total cobrado",
                    style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black),
                    color = FDColors.TextTertiary
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (ventasVisibles.isEmpty()) {
                item {
                    POSEmptyState(
                        icono = Icons.Default.PointOfSale,
                        titulo = "Sin ventas registradas",
                        subtitulo = "Las ventas cobradas por efectivo, Yape, Plin o tarjetas aparecerán aquí."
                    )
                }
            } else {
                items(ventasVisibles.entries.toList()) { (metodo, total) ->
                    val nombreMetodo = nombreMetodoResuelto(metodo)
                    Surface(
                        color = EstiloApple.fondoTarjeta,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                nombreMetodo,
                                style = FDType.Body.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                formatearMoneda(total),
                                style = FDType.Numeric.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = FDColors.TextPrimary
                            )
                        }
                    }
                }
            }
        }

        val abonosMap = uiState.estadoCaja.abonosPorMetodo
        if (abonosMap.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Abonos de fiados cobrados en este turno",
                    style = FDType.Heading3.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary
                )
                Text(
                    "Ya entró a caja hoy: el efectivo suma al esperado de arqueo y lo digital a su método. No son ventas nuevas.",
                    style = FDType.Caption.copy(fontSize = 11.5.sp),
                    color = FDColors.TextSecondary
                )
                abonosMap.entries.sortedByDescending { it.value }.forEach { (metodo, total) ->
                    Surface(
                        color = EstiloApple.fondoTarjeta,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Abono · ${nombreMetodoResuelto(metodo)}",
                                style = FDType.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                formatearMoneda(total),
                                style = FDType.Numeric.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.TextPrimary
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f), thickness = 0.5.dp)

        Surface(
            color = EstiloApple.fondoCampo,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Total vendido hoy",
                    style = FDType.Label.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        color = FDColors.TextSecondary
                    )
                )
                Text(
                    formatearMoneda(totalVentasTodas),
                    style = FDType.Numeric.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        color = FDColors.Primary
                    )
                )
            }
        }
    }
}
