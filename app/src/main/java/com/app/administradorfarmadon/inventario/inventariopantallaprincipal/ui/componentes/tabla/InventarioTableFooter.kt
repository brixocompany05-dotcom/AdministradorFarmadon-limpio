package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .background(EstiloApple.fondoCabeceraPanel.copy(alpha = 0.85f))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f), thickness = 0.5.dp)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Izquierda: Indicadores útiles de disponibilidad y vencimiento
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val disponibles = (totalSede - sinStockCount).coerceAtLeast(0)
                    if (metricasCompletas) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(EstiloApple.verde, CircleShape)
                            )
                            Text(
                                text = "$disponibles con stock",
                                style = EstiloApple.auxiliar.copy(
                                    color = EstiloApple.textoSecundario,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        }
                        if (porVencerCount > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .background(EstiloApple.ambar, CircleShape)
                                )
                                Text(
                                    text = "$porVencerCount por vencer/vencidos",
                                    style = EstiloApple.auxiliar.copy(
                                        color = EstiloApple.ambar,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    )
                                )
                            }
                        }
                    }
                }

                // Derecha: Valorización contable destacada con tipografía gruesa Apple
                if (errorMetricas != null && !metricasCompletas) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = errorMetricas.causa,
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val moneda = monedaSimbolo.ifBlank { MonedaHelper.simboloMoneda() }
                        val textoValor = if (metricasCompletas) {
                            "$moneda " + String.format(Locale.US, "%.2f", valorTotal)
                        } else {
                            "…"
                        }
                        Text(
                            text = "Valor",
                            style = EstiloApple.auxiliar.copy(
                                color = EstiloApple.textoSecundario,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.5.sp
                            )
                        )
                        Text(
                            text = textoValor,
                            style = EstiloApple.tituloSeccion.copy(
                                color = EstiloApple.textoTitulo,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }
                }
            }
        }
    }
}
