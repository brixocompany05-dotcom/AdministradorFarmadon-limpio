package com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.TituloPanelAnalytics
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.MAXIMO_FILAS_ANALITICA
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.PieListaAcotada
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import java.util.Locale

/**
 * Panel de auditoría de quiebres de stock y desabastecimiento (Enterprise SaaS 2026).
 *
 * @param inventario Métricas consolidadas del inventario de la farmacia.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 * @param modifier Modificador visual Compose.
 */
@Composable
fun PanelQuiebresStock(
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
                    texto = "Por reponer",
                    icono = Icons.Default.TrendingDown,
                    colorIcono = EstiloApple.textoSecundario
                )
                Text(
                    text = "${inventario.detalleQuiebres.size}",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        color = if (inventario.cantidadQuiebresStock > 0) EstiloApple.rojo else EstiloApple.textoMuted
                    )
                )
            }

            // Resumen contable de reposición: Reponer lo que falta vs Mínimo completo
            Surface(
                color = FDColors.InputBackground.copy(alpha = 0.5f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Para reponer lo que falta",
                            style = FDType.Caption.copy(fontSize = 11.5.sp),
                            color = FDColors.TextSecondary
                        )
                        Text(
                            "${sim} %.2f".format(Locale.US, inventario.capitalRiesgoQuiebre),
                            style = FDType.BodySmall.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (inventario.capitalRiesgoQuiebre > 0.0) FDColors.Error else FDColors.TextPrimary
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            "Si pides el mínimo completo",
                            style = FDType.Caption.copy(fontSize = 11.5.sp),
                            color = FDColors.TextSecondary
                        )
                        Text(
                            "${sim} %.2f".format(Locale.US, inventario.capitalPedidoMinimoCompleto),
                            style = FDType.BodySmall.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextPrimary
                        )
                    }
                }
            }

            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f))

            if (inventario.detalleQuiebres.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "Stock cubierto · sin productos por reponer",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                        color = EstiloApple.textoMuted
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    inventario.detalleQuiebres.take(MAXIMO_FILAS_ANALITICA).forEach { item ->
                        Surface(
                            color = FDColors.Error.copy(alpha = 0.03f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.5.dp, FDColors.Error.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                // Fila 1: Nombre y Empaque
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

                                // Fila 2: Stock, Mínimo y Costo Unitario de Compra con Unidad Física Real
                                val unidadPluralStr = item.unidadMedidaPlural.lowercase(Locale.US)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Stock %.0f · Mín %.0f".format(Locale.US, item.stockActual, item.stockMinimo),
                                            style = FDType.Caption.copy(fontSize = 12.sp, fontFeatureSettings = "tnum"),
                                            color = FDColors.TextSecondary
                                        )
                                        Text(
                                            "· Faltan %.0f %s".format(Locale.US, item.unidadesFaltantes, unidadPluralStr),
                                            style = FDType.Caption.copy(
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = FDColors.Error
                                        )
                                    }
                                    Text(
                                        "Costo: $monedaSimbolo %.2f c/u".format(Locale.US, item.costoUnitarioCompra),
                                        style = FDType.Caption.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = FDColors.TextSecondary
                                    )
                                }

                                // Fila 3: Origen y trazabilidad del costo (Factura, Lote o Catálogo + Proveedor)
                                if (item.origenCosto.isNotBlank() || item.proveedorNombre.isNotBlank()) {
                                    val textoOrigen = buildString {
                                        if (item.origenCosto.isNotBlank()) append(item.origenCosto)
                                        if (item.proveedorNombre.isNotBlank()) {
                                            if (isNotEmpty()) append(" · ")
                                            append(item.proveedorNombre)
                                        }
                                    }
                                    Text(
                                        text = "Ref. compra: $textoOrigen",
                                        style = FDType.Caption.copy(fontSize = 11.5.sp),
                                        color = FDColors.TextTertiary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                // Fila 4: Comparativa clara Nivelar vs Lote Completo
                                Surface(
                                    color = FDColors.Surface,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "Faltante (%.0f %s):".format(Locale.US, item.unidadesFaltantes, unidadPluralStr),
                                                style = FDType.Caption.copy(fontSize = 11.5.sp),
                                                color = FDColors.TextSecondary
                                            )
                                            Text(
                                                "${sim} %.2f".format(Locale.US, item.costoReposicionFaltante),
                                                style = FDType.Caption.copy(
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = FDColors.Error
                                            )
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "Mínimo (%.0f %s):".format(Locale.US, item.stockMinimo, unidadPluralStr),
                                                style = FDType.Caption.copy(fontSize = 11.5.sp),
                                                color = FDColors.TextTertiary
                                            )
                                            Text(
                                                "${sim} %.2f".format(Locale.US, item.costoPedidoMinimoCompleto),
                                                style = FDType.Caption.copy(
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = FDColors.TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (inventario.detalleQuiebres.size > MAXIMO_FILAS_ANALITICA) {
                        PieListaAcotada("y ${inventario.detalleQuiebres.size - MAXIMO_FILAS_ANALITICA} productos más en quiebre")
                    }
                }
            }
        }
    }
}
