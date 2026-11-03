package com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EventBusy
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
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import java.util.Locale

/**
 * Semáforo preventivo de vencimiento de lotes farmacéuticos y capital en riesgo (Enterprise SaaS 2026).
 *
 * @param inventario Métricas consolidadas del inventario.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 * @param modifier Modificador visual Compose.
 */
@Composable
fun SemaforoVencimientosSection(
    inventario: InventarioAnalytics,
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    val lotesVencidos = inventario.detalleVencidosYa
    val lotes30d = inventario.detalleVencimientos30d
    val lotes90d = inventario.detalleVencimientos90d
    val totalLotesRiesgo = lotesVencidos.size + lotes30d.size + lotes90d.size
    val sim = monedaSimbolo

    if (totalLotesRiesgo == 0) return

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(
            0.5.dp,
            if (lotesVencidos.isNotEmpty() || inventario.dineroEnRiesgoVencimiento30d > 0) {
                EstiloApple.rojo.copy(alpha = 0.35f)
            } else {
                EstiloApple.ambar.copy(alpha = 0.35f)
            }
        ),
        modifier = modifier.fillMaxWidth()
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
                    texto = "Semáforo de vencimientos",
                    icono = Icons.Default.EventBusy,
                    colorIcono = if (lotesVencidos.isNotEmpty() || inventario.dineroEnRiesgoVencimiento30d > 0) {
                        EstiloApple.rojo
                    } else {
                        EstiloApple.ambar
                    }
                )
                Text(
                    text = "$totalLotesRiesgo lotes alertados",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (lotesVencidos.isNotEmpty() || inventario.dineroEnRiesgoVencimiento30d > 0) {
                            EstiloApple.rojo
                        } else {
                            EstiloApple.ambar
                        }
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Resumen de dinero en riesgo cruzado con velocidad de venta real
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Tarjeta 1: Lotes Ya Vencidos (Retiro inmediato)
                if (lotesVencidos.isNotEmpty()) {
                    Surface(
                        color = FDColors.Error.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.5f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("⚫", fontSize = 10.sp)
                                Text("YA VENCIDOS (RETIRAR)", style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = FDColors.Error)
                            }
                            Text(
                                text = "${sim} %.2f perdidos".format(Locale.US, inventario.dineroPerdidoVencidos),
                                style = FDType.BodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.Error
                            )
                            Text(
                                text = "${lotesVencidos.size} lote(s) para retiro inmediato",
                                style = FDType.Caption.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Medium),
                                color = FDColors.Error
                            )
                        }
                    }
                }

                // Tarjeta 2: Crítica <= 30 días
                Surface(
                    color = FDColors.Error.copy(alpha = 0.05f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.3f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("🔴", fontSize = 10.sp)
                            Text("VENCEN EN ≤30 DÍAS", style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = FDColors.Error)
                        }
                        Text(
                            text = "${sim} %.2f en riesgo real".format(Locale.US, inventario.dineroEnRiesgoVencimiento30d),
                            style = FDType.BodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.Error
                        )
                        Text(
                            text = "${lotes30d.size} lote(s) en riesgo próximo",
                            style = FDType.Caption.copy(fontSize = 9.5.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }

                // Tarjeta 3: Mediano Plazo 31-90 días
                Surface(
                    color = FDColors.Warning.copy(alpha = 0.05f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.3f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("🟡", fontSize = 10.sp)
                            Text("VENCEN EN 31–90 DÍAS", style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = FDColors.Warning)
                        }
                        Text(
                            text = "${sim} %.2f en observación".format(Locale.US, inventario.dineroEnRiesgoVencimiento31a90d),
                            style = FDType.BodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary
                        )
                        Text(
                            text = "${lotes90d.size} lote(s) monitoreados",
                            style = FDType.Caption.copy(fontSize = 9.5.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }
            }

            // Lista detallada de Lotes Críticos cruzando fecha de vencimiento y velocidad de venta
            val lotesAMostrar = (lotesVencidos + lotes30d + lotes90d).take(8)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                lotesAMostrar.forEach { item ->
                    val esYaVencido = item.estaVencido
                    val esCritico = !esYaVencido && item.diasHastaVencer <= 30
                    val unidadPluralStr = item.unidadMedidaPlural.lowercase(Locale.US)
                    Surface(
                        color = if (esYaVencido) FDColors.Error.copy(alpha = 0.08f) else if (esCritico) FDColors.Error.copy(alpha = 0.03f) else FDColors.InputBackground.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(0.5.dp, if (esYaVencido || esCritico) FDColors.Error.copy(alpha = 0.3f) else FDColors.Border.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = item.productoNombre,
                                        style = FDType.BodySmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                        color = FDColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "· Lote: ${item.loteCodigo}",
                                        style = FDType.Caption.copy(fontSize = 9.5.sp),
                                        color = FDColors.TextSecondary
                                    )
                                }
                                val textoFecha = if (esYaVencido) {
                                    "Venció el: ${item.vencimientoStr} (hace ${-item.diasHastaVencer} días) · Stock en anaquel: %.0f %s a $monedaSimbolo %.2f c/u".format(
                                        Locale.US, item.stockLote, unidadPluralStr, item.costoUnitarioCompra
                                    )
                                } else {
                                    "Vence el: ${item.vencimientoStr} (${item.diasHastaVencer} días) · Stock: %.0f %s a $monedaSimbolo %.2f c/u".format(
                                        Locale.US, item.stockLote, unidadPluralStr, item.costoUnitarioCompra
                                    )
                                }
                                Text(
                                    text = textoFecha,
                                    style = FDType.Caption.copy(fontSize = 9.sp),
                                    color = if (esYaVencido) FDColors.Error else FDColors.TextTertiary
                                )
                                val velocidadTexto = if (esYaVencido) {
                                    "⚠️ LOTE VENCIDO: PROHIBIDA SU VENTA EN MOSTRADOR POR REGULACIÓN DIGEMID"
                                } else if (item.velocidadVentaDiaria > 0.0) {
                                    "Vendes %.1f %s/día → Estimado vender %.0f u antes de vencer".format(
                                        Locale.US, item.velocidadVentaDiaria, unidadPluralStr, item.unidadesEstimadasAVender
                                    )
                                } else {
                                    "Sin ventas registradas en los últimos 30 días → 0 u estimadas a vender"
                                }
                                Text(
                                    text = velocidadTexto,
                                    style = FDType.Caption.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Medium),
                                    color = if (esYaVencido) FDColors.Error else FDColors.TextSecondary
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                if (esYaVencido) {
                                    Text(
                                        text = "⚫ PERDIDO / RETIRAR",
                                        style = FDType.Caption.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                                        color = FDColors.Error
                                    )
                                    Text(
                                        text = "${sim} %.2f".format(Locale.US, item.valorLoteTotal),
                                        style = FDType.BodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                        color = FDColors.Error
                                    )
                                } else if (item.tieneRiesgoPerdida) {
                                    Text(
                                        text = "Pérdida en riesgo:",
                                        style = FDType.Caption.copy(fontSize = 8.5.sp),
                                        color = FDColors.Error
                                    )
                                    Text(
                                        text = "${sim} %.2f".format(Locale.US, item.dineroEnRiesgo),
                                        style = FDType.BodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                        color = FDColors.Error
                                    )
                                    Text(
                                        text = "Sobran %.0f %s".format(Locale.US, item.unidadesEnRiesgo, unidadPluralStr),
                                        style = FDType.Caption.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                                        color = FDColors.Error
                                    )
                                } else {
                                    Text(
                                        text = "🟢 Se vende a tiempo",
                                        style = FDType.Caption.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                                        color = FDColors.Success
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
