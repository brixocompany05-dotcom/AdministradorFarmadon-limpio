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
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border),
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
                    texto = "Capital inmovilizado (sin rotación)",
                    icono = Icons.Default.PauseCircle,
                    colorIcono = EstiloApple.acento
                )
                Text(
                    text = "${inventario.detalleInmovilizados.size}",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary
                )
            }
            Text(
                text = "Dinero dormido en anaquel: $monedaSimbolo %.2f".format(Locale.US, inventario.capitalInmovilizado),
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = FDColors.TextSecondary
                )
            )
            LineaFina()
            if (inventario.detalleInmovilizados.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("Excelente rotación: todos los productos tuvieron ventas", style = FDType.Caption, color = FDColors.Success)
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    inventario.detalleInmovilizados.take(MAXIMO_FILAS_ANALITICA).forEach { item ->
                        Surface(
                            color = FDColors.InputBackground.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        item.nombre,
                                        style = FDType.BodySmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                        color = FDColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (item.empaque.isNotBlank()) {
                                        Surface(
                                            color = FDColors.Surface,
                                            shape = RoundedCornerShape(3.dp),
                                            border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.3f))
                                        ) {
                                            Text(
                                                item.empaque,
                                                style = FDType.Caption.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Medium),
                                                color = FDColors.TextSecondary,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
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
                                        style = FDType.Caption.copy(fontSize = 9.sp),
                                        color = FDColors.TextSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Estancado:",
                                            style = FDType.Caption.copy(fontSize = 9.sp),
                                            color = FDColors.TextTertiary
                                        )
                                        Text(
                                            "${sim} %.2f".format(Locale.US, item.valorEstancado),
                                            style = FDType.BodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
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
