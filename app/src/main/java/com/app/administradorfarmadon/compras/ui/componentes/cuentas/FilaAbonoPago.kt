package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.logica.CatalogoMotivosNotaCredito
import com.app.administradorfarmadon.compras.pagos.logica.EtiquetaMetodoPago
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.AbonoFactura
import com.app.administradorfarmadon.inventario.compartido.modelo.AjusteFactura
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.util.Locale

/**
 * Fila visual limpia estilo Apple iPadOS que detalla un abono registrado a una factura,
 * incluyendo desglose compacto de pagos mixtos y estado de anulación.
 */
@Composable
fun FilaAbonoPago(
    abono: AbonoFactura,
    simboloMoneda: String,
    modifier: Modifier = Modifier,
    onAnular: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoTarjeta.copy(alpha = 0.0f))
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(EstiloApple.fondoPista),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Payments,
                        contentDescription = null,
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val metodoNombre = EtiquetaMetodoPago.nombreCorto(abono.metodoPago).ifBlank { "Pago registrado" }
                    val operacionTexto = if (abono.numeroOperacion.isNotBlank()) " · Op. ${abono.numeroOperacion}" else ""
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "$metodoNombre$operacionTexto",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextPrimary
                        )
                        if (abono.anulado) {
                            Surface(
                                color = EstiloApple.rojo.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "Anulado",
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = EstiloApple.rojo,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    val responsable = abono.usuarioNombre.ifBlank { abono.usuarioEmail }
                    val meta = buildString {
                        append(abono.fechaLegible.ifBlank { "Fecha registrada" })
                        if (responsable.isNotBlank()) {
                            append(" · ")
                            append(responsable)
                        }
                    }
                    Text(
                        text = meta,
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.5.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (abono.notas.isNotBlank()) {
                        Text(
                            text = abono.notas,
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                            color = FDColors.TextTertiary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "$simboloMoneda " + String.format(Locale.US, "%,.2f", abono.monto),
                    style = EstiloApple.cifra.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        textDecoration = if (abono.anulado) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = FDColors.TextPrimary
                )
                if (!abono.anulado && onAnular != null) {
                    Text(
                        text = "Anular",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = EstiloApple.rojo,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onAnular)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }
        }

        if (abono.anulado && (abono.motivoAnulacion.isNotBlank() || abono.anuladoPorNombre.isNotBlank())) {
            val detalleAnulacion = buildString {
                if (abono.motivoAnulacion.isNotBlank()) append(abono.motivoAnulacion)
                if (abono.anuladoPorNombre.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append("Por ${abono.anuladoPorNombre}")
                }
            }
            Text(
                text = detalleAnulacion,
                style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                color = FDColors.TextSecondary,
                modifier = Modifier.padding(start = 46.dp)
            )
        }

        // Desglose de Pago Mixto en píldoras limpias
        if (abono.pagos.size > 1) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 46.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                abono.pagos.forEach { pago ->
                    val metodoSub = EtiquetaMetodoPago.nombreCorto(pago.metodoPago).ifBlank { "Medio" }
                    val opSub = if (pago.numeroOperacion.isNotBlank()) " · Op. ${pago.numeroOperacion}" else ""
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$metodoSub$opSub",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextSecondary
                        )
                        Text(
                            text = "$simboloMoneda " + String.format(Locale.US, "%,.2f", pago.monto),
                            style = EstiloApple.cifra.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Fila limpia estilo Apple iPadOS para mostrar una nota de crédito o ajuste sobre la factura.
 */
@Composable
fun FilaNotaCreditoAjuste(
    ajuste: AjusteFactura,
    simboloMoneda: String,
    indice: Int = 0,
    total: Int = 1,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(EstiloApple.fondoPista),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = (indice + 1).toString(),
                style = EstiloApple.cifra.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = FDColors.TextSecondary
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = ajuste.numeroDocumento.ifBlank { "Nota de crédito" },
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FDColors.TextPrimary
                    )
                    if (ajuste.cantidadTexto.isNotBlank()) {
                        Surface(
                            color = EstiloApple.fondoPista,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = ajuste.cantidadTexto,
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextSecondary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "− $simboloMoneda " + String.format(Locale.US, "%,.2f", ajuste.monto),
                    style = EstiloApple.cifra.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = FDColors.TextPrimary
                )
            }

            val lineasAjuste = com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
                .lineasDeAjuste(ajuste)
                .filter { it.productoId.isNotBlank() || it.productoNombre.isNotBlank() || it.cantidad > 0.0 }
            if (lineasAjuste.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    lineasAjuste.forEach { linea ->
                        val cantidad = if (linea.cantidad > 0.0) {
                            val entera = linea.cantidad % 1.0 == 0.0
                            val numero = if (entera) linea.cantidad.toInt().toString() else linea.cantidad.toString()
                            val unidadVisible = com.app.administradorfarmadon.compras.logica
                                .CalculoFinancieroFactura.nombrePresentacionVisible(
                                    linea.presentacion.ifBlank { linea.empaque }
                                )
                            " · $numero ${unidadVisible.ifBlank { "und" }}"
                        } else {
                            ""
                        }
                        val lote = if (linea.loteNumero.isNotBlank()) " · Lote ${linea.loteNumero}" else ""
                        Text(
                            text = "${linea.productoNombre.ifBlank { "Ítem facturado" }}$cantidad$lote",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextPrimary
                        )
                    }
                }
            }

            val motivoLimpio = CatalogoMotivosNotaCredito.etiquetaHumana(ajuste.motivo)
            val motivoEsRuido = motivoLimpio.contains(
                ajuste.numeroDocumento.ifBlank { "sin número" },
                ignoreCase = true
            ) || motivoLimpio.equals("Nota de crédito", ignoreCase = true) ||
                motivoLimpio.isBlank()

            val usuarioTexto = if (ajuste.usuarioNombre.isNotBlank()) " · ${ajuste.usuarioNombre}" else ""
            val fechaYUsuario = (ajuste.fechaLegible.ifBlank { "—" }) + usuarioTexto
            val subLinea = if (!motivoEsRuido) "$motivoLimpio · $fechaYUsuario" else fechaYUsuario

            Text(
                text = subLinea,
                style = EstiloApple.auxiliar.copy(
                    fontSize = 11.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = FDColors.TextSecondary
            )
        }
    }
}
