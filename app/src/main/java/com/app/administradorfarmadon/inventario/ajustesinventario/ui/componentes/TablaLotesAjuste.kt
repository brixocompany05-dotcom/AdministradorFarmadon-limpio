package com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.logica.EstadoVencimientoLote
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import java.util.Locale
import kotlin.math.abs

fun numeroLegible(v: Double): String =
    if (abs(v - v.toInt()) < 0.001) v.toInt().toString()
    else String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')

@Composable
fun TablaLotes(
    lotes: List<LoteProducto>,
    seleccionadoNumero: String?,
    onSeleccionar: (String) -> Unit,
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(FDShapes.Small)
            .background(FDColors.SurfaceElevated),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(FDColors.TextPrimary.copy(alpha = 0.05f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Lote", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = FDColors.TextSecondary, modifier = Modifier.weight(1.2f))
            Text("Vence", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = FDColors.TextSecondary, modifier = Modifier.weight(0.8f))
            Text("Hay", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = FDColors.TextSecondary, modifier = Modifier.weight(0.6f), textAlign = TextAlign.End)
            Spacer(Modifier.width(26.dp))
        }
        lotes.forEachIndexed { index, lote ->
            val seleccionado = lote.numero.equals(seleccionadoNumero, ignoreCase = true)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        when {
                            seleccionado -> FDColors.Primary.copy(alpha = 0.08f)
                            index % 2 == 0 -> Color.Transparent
                            else -> FDColors.TextPrimary.copy(alpha = 0.03f)
                        }
                    )
                    .clickable { onSeleccionar(lote.numero) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    lote.numero,
                    style = FDType.Body.copy(fontSize = 12.sp, fontWeight = if (seleccionado) FontWeight.Black else FontWeight.Medium),
                    color = if (seleccionado) FDColors.Primary else FDColors.TextPrimary,
                    modifier = Modifier.weight(1.2f),
                    maxLines = 1
                )
                val estadoLote1 = FechaVencimientoHelper.clasificarLote(lote.vencimiento)
                val colorVenc1 = when (estadoLote1) {
                    EstadoVencimientoLote.VENCIDO -> FDColors.Error
                    EstadoVencimientoLote.POR_VENCER -> FDColors.Warning
                    else -> FDColors.TextSecondary
                }
                Text(
                    lote.vencimiento.ifBlank { "—" },
                    style = FDType.BodySmall.copy(fontSize = 11.sp, fontWeight = if (estadoLote1 == EstadoVencimientoLote.VENCIDO || estadoLote1 == EstadoVencimientoLote.POR_VENCER) FontWeight.Bold else FontWeight.Normal),
                    color = colorVenc1,
                    modifier = Modifier.weight(0.8f)
                )
                Text(
                    numeroLegible(lote.cantidad),
                    style = FDType.Body.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary,
                    modifier = Modifier.weight(0.6f),
                    textAlign = TextAlign.End
                )
                if (seleccionado) {
                    Icon(Icons.Default.Check, null, tint = FDColors.Primary, modifier = Modifier.size(18.dp))
                } else {
                    Spacer(Modifier.width(18.dp))
                }
            }
            if (index < lotes.lastIndex) {
                HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f), thickness = 0.5.dp)
            }
        }
    }
}

@Composable
fun TablaLotesAnimada(
    lotes: List<LoteProducto>,
    seleccionadoNumero: String?,
    onSeleccionar: (String) -> Unit,
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(FDShapes.Small)
            .background(FDColors.SurfaceElevated),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(FDColors.TextPrimary.copy(alpha = 0.05f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("LOTE", style = FDType.Label.copy(fontSize = 9.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary, modifier = Modifier.weight(1.2f))
            Text("VENCE", style = FDType.Label.copy(fontSize = 9.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary, modifier = Modifier.weight(0.8f))
            Text("HAY", style = FDType.Label.copy(fontSize = 9.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary, modifier = Modifier.weight(0.6f), textAlign = TextAlign.End)
            Spacer(Modifier.width(26.dp))
        }
        HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f), thickness = 0.5.dp)
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            itemsIndexed(
                lotes,
                key = { _, lote -> "lote|${lote.loteId}|${lote.numero}|${lote.vencimiento}" }
            ) { index, lote ->
                val seleccionado = lote.numero.equals(seleccionadoNumero, ignoreCase = true)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .background(
                            when {
                                seleccionado -> FDColors.Primary.copy(alpha = 0.08f)
                                index % 2 == 0 -> Color.Transparent
                                else -> FDColors.TextPrimary.copy(alpha = 0.03f)
                            }
                        )
                        .clickable { onSeleccionar(lote.numero) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        lote.numero,
                        style = FDType.Body.copy(fontSize = 12.sp, fontWeight = if (seleccionado) FontWeight.Black else FontWeight.Medium),
                        color = if (seleccionado) FDColors.Primary else FDColors.TextPrimary,
                        modifier = Modifier.weight(1.2f),
                        maxLines = 1
                    )
                    val estadoLote2 = FechaVencimientoHelper.clasificarLote(lote.vencimiento)
                    val colorVenc2 = when (estadoLote2) {
                        EstadoVencimientoLote.VENCIDO -> FDColors.Error
                        EstadoVencimientoLote.POR_VENCER -> FDColors.Warning
                        else -> FDColors.TextSecondary
                    }
                    Text(
                        lote.vencimiento.ifBlank { "—" },
                        style = FDType.BodySmall.copy(fontSize = 11.sp, fontWeight = if (estadoLote2 == EstadoVencimientoLote.VENCIDO || estadoLote2 == EstadoVencimientoLote.POR_VENCER) FontWeight.Bold else FontWeight.Normal),
                        color = colorVenc2,
                        modifier = Modifier.weight(0.8f)
                    )
                    Text(
                        numeroLegible(lote.cantidad),
                        style = FDType.Body.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary,
                        modifier = Modifier.weight(0.6f),
                        textAlign = TextAlign.End
                    )
                    if (seleccionado) {
                        Icon(Icons.Default.Check, null, tint = FDColors.Primary, modifier = Modifier.size(18.dp))
                    } else {
                        Spacer(Modifier.width(18.dp))
                    }
                }
                if (index < lotes.lastIndex) {
                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f), thickness = 0.5.dp)
                }
            }
        }
    }
}
