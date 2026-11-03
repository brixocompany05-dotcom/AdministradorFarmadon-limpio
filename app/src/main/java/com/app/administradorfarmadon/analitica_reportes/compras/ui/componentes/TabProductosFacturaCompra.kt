package com.app.administradorfarmadon.analitica_reportes.compras.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import java.util.Locale

/**
 * Pestaña de lista de productos / ítems facturados en el detalle de compra (Enterprise SaaS 2026).
 *
 * @param factura Factura de compra inspeccionada.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 * @param modifier Modificador visual Compose.
 */
@Composable
fun TabProductosFacturaCompra(
    factura: FacturaCompra,
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    val sim = monedaSimbolo
    if (factura.items.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "No hay líneas de productos registradas para este comprobante.",
                style = FDType.BodySmall,
                color = FDColors.TextTertiary
            )
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Cabecera de la tabla
        Surface(
            color = FDColors.SurfaceElevated,
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("PRODUCTO / DESCRIPCIÓN", style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold), color = FDColors.TextSecondary, modifier = Modifier.weight(2.6f))
                Text("EMPAQUE", style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold), color = FDColors.TextSecondary, modifier = Modifier.weight(1.1f))
                Text("LOTE / VENC.", style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold), color = FDColors.TextSecondary, modifier = Modifier.weight(1.4f))
                Text("CANTIDAD", style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold), color = FDColors.TextSecondary, textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
                Text("COSTO UNIT.", style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold), color = FDColors.TextSecondary, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
                Text("SUBTOTAL", style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold), color = FDColors.TextSecondary, textAlign = TextAlign.End, modifier = Modifier.weight(1.2f))
            }
        }

        // Filas de productos
        factura.items.forEachIndexed { index, item ->
            Surface(
                color = if (index % 2 == 0) FDColors.InputBackground.copy(alpha = 0.35f) else FDColors.Surface,
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(2.6f)) {
                        Text(
                            text = item.productoNombre,
                            style = FDType.BodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.bonificacionGratis > 0) {
                            Text(
                                text = "Incluye ${item.bonificacionGratis.toInt()} un. bonificación gratis",
                                style = FDType.Caption.copy(fontSize = 9.5.sp),
                                color = FDColors.Success
                            )
                        }
                    }
                    Text(
                        text = item.empaque.ifBlank { "Unidad" },
                        style = FDType.BodySmall.copy(fontSize = 11.sp),
                        color = FDColors.TextSecondary,
                        modifier = Modifier.weight(1.1f)
                    )
                    Column(modifier = Modifier.weight(1.4f)) {
                        Text(
                            text = "Lote: ${item.loteNumero.ifBlank { "S/L" }}",
                            style = FDType.BodySmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                            color = FDColors.TextPrimary
                        )
                        Text(
                            text = "Venc: ${item.vencimiento.ifBlank { "—" }}",
                            style = FDType.Caption.copy(fontSize = 9.5.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                    Text(
                        text = "${item.cantidadComprada.toInt()}",
                        style = FDType.Numeric.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                        color = FDColors.TextPrimary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.9f)
                    )
                    Text(
                        text = "${sim} %.2f".format(Locale.US, item.costoUnitario),
                        style = FDType.Numeric.copy(fontSize = 11.5.sp),
                        color = FDColors.TextSecondary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1.1f)
                    )
                    Text(
                        text = "${sim} %.2f".format(Locale.US, item.costoTotal),
                        style = FDType.Numeric.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1.2f)
                    )
                }
            }
        }

        // Pie de totales de productos
        Surface(
            color = FDColors.Primary.copy(alpha = 0.05f),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "LÍNEAS FACTURADAS: ${factura.items.size}   ·   TOTAL UNIDADES: ${factura.items.sumOf { it.cantidadTotal }.toInt()}",
                    style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.Primary
                )
                Text(
                    text = "SUMA PRODUCTOS: ${sim} %.2f".format(Locale.US, factura.items.sumOf { it.costoTotal }),
                    style = FDType.Numeric.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Black),
                    color = FDColors.Primary
                )
            }
        }
    }
}
