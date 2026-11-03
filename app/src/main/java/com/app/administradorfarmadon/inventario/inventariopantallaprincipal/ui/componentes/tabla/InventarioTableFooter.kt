package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.util.Locale

/**
 * Pie de estado de la tabla de inventario — Diseño macOS / iPadOS Pro.
 *
 * Muestra el conteo de productos visibles, la valorización contable de la sede
 * y el estado operativo en una línea sutil al pie de la tabla, liberando el
 * 100% del área superior para el trabajo en pantalla (R18, R22).
 *
 * @param totalMostrados Cantidad de productos visibles según filtros actuales.
 * @param totalSede Total de productos registrados en la sucursal actual.
 * @param valorTotal Monto contable total del inventario en la sucursal.
 * @param metricasCompletas Si la foto de métricas terminó de cargar desde Firestore.
 * @param sinStockCount Número de productos con stock agotado (0).
 * @param porVencerCount Número de productos con lotes próximos a vencer o vencidos.
 * @param monedaSimbolo Símbolo monetario del negocio.
 * @param errorMetricas Falla de carga de métricas si existiera.
 * @param onReintentarMetricas Acción para reintentar la lectura de métricas.
 */
@Composable
fun InventarioTableFooter(
    totalMostrados: Int,
    totalSede: Int,
    valorTotal: Double,
    metricasCompletas: Boolean,
    sinStockCount: Int,
    porVencerCount: Int,
    modifier: Modifier = Modifier,
    monedaSimbolo: String = "",
    errorMetricas: TraductorErroresHumanos.AvisoHumano? = null,
    onReintentarMetricas: () -> Unit = {}
) {
    Surface(
        color = FDColors.SurfaceElevated,
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Izquierda: Conteo de productos visible
            Text(
                text = "Mostrando $totalMostrados de $totalSede productos en esta sede",
                style = EstiloApple.auxiliar.copy(
                    color = FDColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            )

            // Derecha: Métricas y valorización contable
            if (errorMetricas != null && !metricasCompletas) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "⚠️ ${errorMetricas.causa}",
                        style = EstiloApple.auxiliar.copy(
                            color = FDColors.Error,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = "Reintentar",
                        style = EstiloApple.auxiliar.copy(
                            color = EstiloApple.acento,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.clickable { onReintentarMetricas() }
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val moneda = monedaSimbolo.ifBlank { MonedaHelper.simboloMoneda() }
                    val textoValor = if (metricasCompletas) {
                        "$moneda " + String.format(Locale.US, "%.2f", valorTotal)
                    } else {
                        "…"
                    }
                    Text(
                        text = "Valor en stock: $textoValor",
                        style = EstiloApple.auxiliar.copy(
                            color = FDColors.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    )

                    if (sinStockCount > 0) {
                        Text(
                            text = "• $sinStockCount sin stock",
                            style = EstiloApple.auxiliar.copy(
                                color = FDColors.Error,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp
                            )
                        )
                    }

                    if (porVencerCount > 0) {
                        Text(
                            text = "• $porVencerCount por vencer",
                            style = EstiloApple.auxiliar.copy(
                                color = FDColors.Warning,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp
                            )
                        )
                    }

                    Text(
                        text = "• Sincronizado",
                        style = EstiloApple.auxiliar.copy(
                            color = FDColors.TextTertiary,
                            fontSize = 11.sp
                        )
                    )
                }
            }
        }
    }
}
