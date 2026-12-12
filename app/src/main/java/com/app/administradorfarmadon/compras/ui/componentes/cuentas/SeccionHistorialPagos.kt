package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.AbonoFactura
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.util.Locale

/**
 * Sección que detalla los pagos, abonos y notas de crédito aplicados a la factura.
 *
 * Diseñada bajo `12-cerebro-diseno` (§R31):
 * - Control segmentado iOS nativo (`Todo` · `Pagos` · `Notas`) visible únicamente cuando
 *   coexisten abonos y notas de crédito, evitando ruido visual cuando solo hay un tipo.
 * - Listado limpio de una sola capa con separadores finos (`0.5.dp`) y cifras tabulares (`tnum`).
 */
@Composable
fun SeccionHistorialPagos(
    factura: FacturaCompra,
    simboloMoneda: String,
    modifier: Modifier = Modifier,
    onAnularAbono: ((AbonoFactura) -> Unit)? = null
) {
    val esContado = factura.esContado
    val esPagada = factura.esTotalmentePagada
    val tienePagos = factura.abonos.isNotEmpty() || (esContado && esPagada) || factura.montoPagado > 0.01
    val tieneNotas = factura.ajustesFactura.isNotEmpty()

    val estadoFiltro = rememberSaveable(factura.id) { mutableIntStateOf(0) }
    val filtro = if (tienePagos && tieneNotas) estadoFiltro.intValue else 0

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        if (tienePagos && tieneNotas) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = EstiloApple.fondoPista,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        "Todo",
                        "Pagos (${factura.abonos.size.coerceAtLeast(1)})",
                        "Notas (${factura.ajustesFactura.size})"
                    ).forEachIndexed { indice, etiqueta ->
                        val activo = filtro == indice
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (activo) EstiloApple.segmentoActivo else Color.Transparent,
                            shadowElevation = if (activo) 1.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { estadoFiltro.intValue = indice }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = etiqueta,
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 12.sp,
                                        fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (activo) FDColors.TextPrimary else FDColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // ── HISTORIAL DE ABONOS ──
        if (filtro != 2) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Pagos y abonos",
                        style = EstiloApple.tituloGrupo.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextSecondary
                    )
                    if (factura.totalAbonadoReal > 0.009) {
                        Text(
                            text = "Abonado $simboloMoneda " + String.format(Locale.US, "%,.2f", factura.totalAbonadoReal),
                            style = EstiloApple.cifra.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextSecondary
                        )
                    }
                }

                if (factura.abonos.isNotEmpty()) {
                    val abonosOrdenados = factura.abonos.sortedByDescending { it.fechaMs }
                    Surface(
                        color = EstiloApple.fondoPista.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            abonosOrdenados.forEachIndexed { index, abono ->
                                FilaAbonoPago(
                                    abono = abono,
                                    simboloMoneda = simboloMoneda,
                                    onAnular = onAnularAbono?.let { callback -> { callback(abono) } }
                                )
                                if (index < abonosOrdenados.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        thickness = 0.5.dp,
                                        color = EstiloApple.separador.copy(alpha = 0.35f)
                                    )
                                }
                            }
                        }
                    }
                } else if (esContado && esPagada) {
                    Surface(
                        color = EstiloApple.fondoPista.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Default.Verified,
                                contentDescription = null,
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Liquidada al contado el ${factura.fechaRegistro} por el total del comprobante.",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                                color = FDColors.TextPrimary
                            )
                        }
                    }
                } else if (factura.montoPagado > 0.01) {
                    Surface(
                        color = EstiloApple.fondoPista.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Default.Verified,
                                contentDescription = null,
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Pago registrado por $simboloMoneda " +
                                    String.format(Locale.US, "%,.2f", factura.montoPagado) + ".",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 12.5.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = FDColors.TextPrimary
                            )
                        }
                    }
                } else {
                    Surface(
                        color = EstiloApple.fondoPista.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Sin abonos registrados todavía",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                                color = FDColors.TextTertiary
                            )
                        }
                    }
                }
            }
        }

        // ── NOTAS DE CRÉDITO Y AJUSTES ──
        if (filtro != 1 && tieneNotas) {
            val notas = factura.ajustesFactura.sortedBy { it.fechaMs }
            val posibleDuplicado = notas.groupBy {
                "${it.productoNombre.trim().lowercase()}|${it.loteNumero.trim().lowercase()}|${it.cantidad}"
            }.any { it.value.size > 1 }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Notas de crédito (${notas.size})",
                        style = EstiloApple.tituloGrupo.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FDColors.TextSecondary
                    )
                    Text(
                        text = "− $simboloMoneda " + String.format(Locale.US, "%,.2f", factura.totalAjustes),
                        style = EstiloApple.cifra.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextSecondary
                    )
                }

                if (posibleDuplicado) {
                    Surface(
                        color = EstiloApple.ambar.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Warning,
                                contentDescription = null,
                                tint = EstiloApple.ambar,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Dos notas coinciden en lote y cantidad. Verifica si una está repetida.",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = EstiloApple.ambar
                            )
                        }
                    }
                }

                Surface(
                    color = EstiloApple.fondoPista.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        notas.forEachIndexed { indice, ajuste ->
                            FilaNotaCreditoAjuste(
                                ajuste = ajuste,
                                simboloMoneda = simboloMoneda,
                                indice = indice,
                                total = notas.size
                            )
                            if (indice < notas.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    thickness = 0.5.dp,
                                    color = EstiloApple.separador.copy(alpha = 0.35f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
