package com.app.administradorfarmadon.analitica_reportes.rentabilidad.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.app.administradorfarmadon.analitica_reportes.modelo.MargenProductoItem
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import java.util.Locale

/**
 * Fila de auditoría de costos y margen de un producto vendido.
 * Muestra nombre/presentación, unidades netas y devueltas,
 * ventas netas, costo real, ganancia y porcentaje de margen con código de color.
 */
@Composable
fun FilaMargenProducto(
    indice: Int,
    producto: MargenProductoItem,
    sim: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (indice % 2 == 1) FDColors.Background else FDColors.Surface,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Nombre y Presentación
            Column(modifier = Modifier.weight(2.4f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = producto.nombre,
                        style = FDType.BodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (producto.presentacion.isNotBlank() && !producto.nombre.contains(producto.presentacion, ignoreCase = true)) {
                        Surface(
                            color = FDColors.InputBackground,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(0.5.dp, FDColors.Border)
                        ) {
                            Text(
                                text = producto.presentacion,
                                style = FDType.Caption.copy(fontSize = 9.sp, fontWeight = FontWeight.Medium),
                                color = FDColors.TextSecondary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                if (producto.esEstimado) {
                    Text(
                        text = "Costo histórico no registrado (Venta anterior)",
                        style = FDType.Caption.copy(fontSize = 8.5.sp),
                        color = FDColors.Warning
                    )
                }
            }

            // 2. Unidades
            Column(modifier = Modifier.weight(0.9f), horizontalAlignment = Alignment.End) {
                Text(
                    text = "${producto.unidadesEfectivas} uds",
                    style = FDType.BodySmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                    color = FDColors.TextPrimary
                )
                if (producto.unidadesDevueltas > 0) {
                    Text(
                        text = "-${producto.unidadesDevueltas} dev.",
                        style = FDType.Caption.copy(fontSize = 8.5.sp),
                        color = FDColors.Error
                    )
                }
            }

            // 3. Ventas Netas
            Text(
                text = "${sim} %.2f".format(Locale.US, producto.ventasNetas),
                style = FDType.BodySmall.copy(fontSize = 11.sp, textAlign = TextAlign.End),
                color = FDColors.TextPrimary,
                modifier = Modifier.weight(1.1f)
            )

            // 4. Costo Real
            Text(
                text = "${sim} %.2f".format(Locale.US, producto.costoNeto),
                style = FDType.BodySmall.copy(fontSize = 11.sp, textAlign = TextAlign.End),
                color = FDColors.TextSecondary,
                modifier = Modifier.weight(1.1f)
            )

            // 5. Ganancia (S/)
            Text(
                text = (if (producto.utilidad >= 0.0) "+${sim} %.2f" else "${sim} %.2f").format(Locale.US, producto.utilidad),
                style = FDType.BodySmall.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End
                ),
                color = if (producto.utilidad >= 0.0) FDColors.Success else FDColors.Error,
                modifier = Modifier.weight(1.1f)
            )

            // 6. Margen %
            Text(
                text = "%.1f%%".format(Locale.US, producto.margenPorcentaje),
                style = FDType.BodySmall.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End
                ),
                color = when {
                    producto.esPerdida -> FDColors.Error
                    producto.margenPorcentaje >= 35.0 -> FDColors.Success
                    producto.margenPorcentaje >= 15.0 -> FDColors.TextPrimary
                    else -> FDColors.Warning
                },
                modifier = Modifier.weight(0.9f)
            )
        }
    }
}
