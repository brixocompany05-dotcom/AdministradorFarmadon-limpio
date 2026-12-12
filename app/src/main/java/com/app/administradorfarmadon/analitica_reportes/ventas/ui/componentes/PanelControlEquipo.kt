package com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.TarjetaPanelAnalytics
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.util.Locale

/**
 * Panel de control y auditoría del equipo: descuentos otorgados, recetas verificadas y devoluciones (Enterprise SaaS 2026).
 *
 * @param ventas Lista de comprobantes del período.
 * @param devoluciones Lista de notas de crédito y devoluciones.
 * @param periodo Etiqueta legible del período.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 */
@Composable
fun PanelControlEquipo(
    ventas: List<Venta>,
    devoluciones: List<DevolucionVenta>,
    periodo: String,
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    val ventasVigentes = remember(ventas) { ventas.filter { it.estado != Venta.ESTADO_ANULADA } }
    // Filas de venta: moneda congelada de cada comprobante; agregados y
    // devoluciones: vigente de la farmacia (misma sede que mira).
    val sim = monedaSimbolo

    val conDescuento = remember(ventasVigentes) {
        ventasVigentes.filter { it.descuento > 0.0 }.sortedByDescending { it.descuento }
    }
    val totalDescuentos = remember(conDescuento) {
        kotlin.math.round(conDescuento.sumOf { it.descuento } * 100.0) / 100.0
    }

    val conReceta = remember(ventasVigentes) {
        ventasVigentes.filter { v ->
            v.recetaVerificada || v.items.any { it.requiereReceta }
        }.sortedByDescending { it.fechaHoraMs }
    }

    val devsOrdenadas = remember(devoluciones) { devoluciones.sortedByDescending { it.fechaMs } }
    val totalReembolsos = remember(devsOrdenadas) {
        kotlin.math.round(devsOrdenadas.sumOf { it.montoReembolso } * 100.0) / 100.0
    }

    if (conDescuento.isEmpty() && conReceta.isEmpty() && devsOrdenadas.isEmpty()) return

    TarjetaPanelAnalytics(modifier = modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Control del equipo · quién hizo qué",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary
                    )
                )
                Text(
                    text = "Descuentos, recetas y devoluciones del período con responsable ($periodo).",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Columna 1: Descuentos con responsable
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "DESCUENTOS · $sim ${"%.2f".format(Locale.US, totalDescuentos)} (${conDescuento.size})",
                        style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp)
                    )
                    if (conDescuento.isEmpty()) {
                        Text(
                            text = "Sin descuentos.",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextTertiary
                        )
                    } else {
                        conDescuento.take(5).forEach { v ->
                            val pct = if (v.subtotal > 0.0) (v.descuento / v.subtotal) * 100.0 else 0.0
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = v.numeroCompleto.ifBlank { v.id },
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = FDColors.TextPrimary
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = v.cajeroNombre.ifBlank { "Sin cajero" },
                                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                                        color = FDColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "-${v.simbolo} ${"%.2f".format(Locale.US, v.descuento)} (${"%.0f".format(Locale.US, pct)}%)",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = EstiloApple.ambar
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                        if (conDescuento.size > 5) {
                            Text(
                                text = "+${conDescuento.size - 5} más en el libro diario.",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                                color = FDColors.TextTertiary
                            )
                        }
                    }
                }

                // Columna 2: Recetas verificadas con responsable
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "RECETAS · ${conReceta.size} comprobante${if (conReceta.size == 1) "" else "s"}",
                        style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp)
                    )
                    if (conReceta.isEmpty()) {
                        Text(
                            text = "Sin recetas en el período.",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextTertiary
                        )
                    } else {
                        conReceta.take(5).forEach { v ->
                            val itemsReceta = v.items.count { it.requiereReceta }
                            val verificador = v.recetaVerificadaPor.ifBlank { v.cajeroNombre.ifBlank { "Sin registro" } }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = v.numeroCompleto.ifBlank { v.id },
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = FDColors.TextPrimary
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (v.recetaVerificada) "Verificó: $verificador" else "Sin rastro (venta antigua)",
                                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                                        color = if (v.recetaVerificada) EstiloApple.verde else FDColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "$itemsReceta ítem${if (itemsReceta == 1) "" else "s"}",
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FDColors.TextSecondary
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                        if (conReceta.size > 5) {
                            Text(
                                text = "+${conReceta.size - 5} más en el libro diario.",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                                color = FDColors.TextTertiary
                            )
                        }
                    }
                }

                // Columna 3: Devoluciones con motivo y origen
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "DEVOLUCIONES · $sim ${"%.2f".format(Locale.US, totalReembolsos)} (${devsOrdenadas.size})",
                        style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp)
                    )
                    if (devsOrdenadas.isEmpty()) {
                        Text(
                            text = "Sin devoluciones.",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextTertiary
                        )
                    } else {
                        devsOrdenadas.take(5).forEach { d ->
                            val otroTurno = d.ventaCajeroId.isNotBlank() && d.usuarioId.isNotBlank() && d.ventaCajeroId != d.usuarioId
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = d.numeroCompleto.ifBlank { d.id },
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = FDColors.TextPrimary
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "→ ${d.numeroVenta.ifBlank { "venta" }} · ${d.usuarioNombre.ifBlank { "Sin cajero" }}${if (otroTurno) " · OTRO TURNO (${d.ventaCajeroNombre.ifBlank { "origen" }})" else ""}",
                                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                                        color = if (otroTurno) EstiloApple.ambar else FDColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (d.motivo.isNotBlank()) {
                                        Text(
                                            text = d.motivo,
                                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                                            color = FDColors.TextTertiary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "-$sim ${"%.2f".format(Locale.US, d.montoReembolso)}",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = EstiloApple.rojo
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                        if (devsOrdenadas.size > 5) {
                            Text(
                                text = "+${devsOrdenadas.size - 5} más en el libro diario.",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                                color = FDColors.TextTertiary
                            )
                        }
                    }
                }
            }

            if (conReceta.any { !it.recetaVerificada }) {
                Text(
                    text = "“Sin rastro” = ventas con receta de antes de activar la huella. Desde hoy toda receta queda con quién y cuándo.",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                    color = FDColors.TextTertiary
                )
            }
    }
}
