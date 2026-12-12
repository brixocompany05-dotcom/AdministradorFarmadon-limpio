package com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.modelo.InventarioAnalytics
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.TituloPanelAnalytics
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.MAXIMO_FILAS_ANALITICA
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.PieListaAcotada
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import java.util.Locale

/**
 * Panel de visualización de productos sin rotación y capital inmovilizado (Enterprise SaaS 2026).
 *
 * @param inventario Datos analíticos de stock e inmovilizados.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 * @param modifier Modificador visual Compose.
 */
@Composable
fun PanelMercaderiaInmovilizada(
    inventario: InventarioAnalytics,
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    val sim = monedaSimbolo
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TituloPanelAnalytics(
                    modifier = Modifier.weight(1f),
                    texto = "Sin movimiento",
                    icono = Icons.Default.PauseCircle,
                    colorIcono = EstiloApple.textoSecundario
                )
                Text(
                    text = "${inventario.detalleInmovilizados.size}",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = EstiloApple.textoMuted
                )
            }
            Text(
                text = "Capital detenido: $monedaSimbolo %.2f".format(Locale.US, inventario.capitalInmovilizado),
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                    color = EstiloApple.textoSecundario
                )
            )
            LineaFina()
            if (inventario.detalleInmovilizados.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "Todo el catálogo tuvo movimiento en el período",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                        color = EstiloApple.textoMuted
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    inventario.detalleInmovilizados.take(MAXIMO_FILAS_ANALITICA).forEach { item ->
                        Surface(
                            color = FDColors.InputBackground.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        item.nombre,
                                        style = FDType.BodySmall.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                        color = FDColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (item.empaque.isNotBlank()) {
                                        Surface(
                                            color = FDColors.Surface,
                                            shape = RoundedCornerShape(6.dp),
                                            border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.35f))
                                        ) {
                                            Text(
                                                item.empaque,
                                                style = FDType.Caption.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                                                color = FDColors.TextSecondary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                val unidadPluralStr = item.unidadMedidaPlural.lowercase(Locale.US)
                                val detalleLotesStr = if (item.cantidadLotes > 1) "${item.cantidadLotes} lotes" else "1 lote"
                                val etiquetaCosto = if (item.esCostoPromedio) "Costo prom." else "Costo"

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "%.0f %s en stock (%s) · %s: ${sim} %.2f c/u".format(
                                            Locale.US,
                                            item.stockActual,
                                            unidadPluralStr,
                                            detalleLotesStr,
                                            etiquetaCosto,
                                            item.costoUnitarioCompra
                                        ),
                                        style = FDType.Caption.copy(fontSize = 11.5.sp, fontFeatureSettings = "tnum"),
                                        color = FDColors.TextSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Estancado:",
                                            style = FDType.Caption.copy(fontSize = 11.5.sp),
                                            color = FDColors.TextTertiary
                                        )
                                        Text(
                                            "${sim} %.2f".format(Locale.US, item.valorEstancado),
                                            style = FDType.BodySmall.copy(
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = FDColors.Warning
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (inventario.detalleInmovilizados.size > MAXIMO_FILAS_ANALITICA) {
                        PieListaAcotada("y ${inventario.detalleInmovilizados.size - MAXIMO_FILAS_ANALITICA} productos más sin rotación")
                    }
                }
            }
        }
    }
}
