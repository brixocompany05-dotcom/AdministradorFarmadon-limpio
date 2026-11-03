package com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Science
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
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.util.Locale

/**
 * Reporte de inventario agrupado por principio activo.
 *
 * Usa el nombre canónico del catálogo global y muestra cuántas fichas y
 * unidades aporta cada principio, con el capital valorizado. Es un reporte de
 * la farmacia: no comparte stock, solo el vocabulario del principio.
 *
 * @param inventario Métricas consolidadas del inventario.
 * @param monedaSimbolo Símbolo monetario canónico del contrato.
 * @param modifier Modificador visual Compose.
 */
@Composable
fun PanelPrincipiosInventario(
    inventario: InventarioAnalytics,
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.5.dp, FDColors.Border),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Science,
                    contentDescription = null,
                    tint = EstiloApple.purpura,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = "Inventario por principio activo",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary
                    )
                    Text(
                        text = "Capital y unidades reales agrupados por componente",
                        fontSize = 11.5.sp,
                        color = FDColors.TextTertiary
                    )
                }
            }

            if (inventario.porPrincipio.isEmpty()) {
                Text(
                    text = "Aún no hay stock por principio activo.",
                    fontSize = 12.sp,
                    color = FDColors.TextTertiary,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            } else {
                val visibles = inventario.porPrincipio.take(8)
                visibles.forEachIndexed { index, item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.nombre,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.productos} fichas · ${formatoUnidades(item.unidades)} u.",
                                fontSize = 11.5.sp,
                                color = FDColors.TextTertiary
                            )
                        }
                        Text(
                            text = formatoMoneda(item.valor, monedaSimbolo),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FDColors.TextPrimary
                        )
                    }
                    if (index < visibles.lastIndex) {
                        HorizontalDivider(thickness = 0.5.dp, color = FDColors.Border)
                    }
                }
                if (inventario.porPrincipio.size > visibles.size) {
                    Text(
                        text = "+${inventario.porPrincipio.size - visibles.size} principios más",
                        fontSize = 11.5.sp,
                        color = FDColors.TextTertiary
                    )
                }
            }
        }
    }
}

/** Dinero con el símbolo del contrato, sin inventar moneda. */
private fun formatoMoneda(valor: Double, simbolo: String): String =
    String.format(Locale.US, "%s %,.2f", simbolo, valor)

/** Unidades sin decimales cuando son enteras. */
private fun formatoUnidades(valor: Double): String =
    if (valor % 1.0 == 0.0) valor.toLong().toString() else String.format(Locale.US, "%,.2f", valor)
