package com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.modelo.InventarioAnalytics
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import java.util.Locale

@Composable
fun PanelMercaderiaInmovilizada(
    inventario: InventarioAnalytics,
    modifier: Modifier = Modifier
) {
    val sim = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.monedaSimbolo.ifBlank { "S/" }
    Surface(
        color = FDColors.Surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Capital Inmovilizado (Sin Rotación)",
                    style = FDType.Heading2.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary
                )
                Text(
                    "[ ${inventario.detalleInmovilizados.size} ]",
                    style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.Primary
                )
            }
            Text(
                "Dinero dormido en anaquel: S/ %.2f".format(Locale.US, inventario.capitalInmovilizado),
                style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextSecondary
            )
            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f))
            if (inventario.detalleInmovilizados.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("Excelente rotación: todos los productos tuvieron ventas", style = FDType.Caption, color = FDColors.Success)
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    inventario.detalleInmovilizados.forEach { item ->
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
                }
            }
        }
    }
}
