package com.app.administradorfarmadon.analitica_reportes.comunes.ui.componentes

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.util.Locale

/**
 * Sección de liquidación financiera final de la venta:
 * totales netos, márgenes de ganancia, costos reales y botón de cierre.
 */
@Composable
fun LiquidacionFinancieraVenta(
    venta: Venta,
    simV: String,
    onCerrar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            if (venta.estado == Venta.ESTADO_ANULADA) {
                Text(
                    text = "Monto original emitido: ${simV} %.2f".format(Locale.US, venta.total),
                    style = FDType.Caption.copy(fontWeight = FontWeight.Medium),
                    color = FDColors.TextTertiary
                )
                Text(
                    text = "Total neto: ${simV} 0.00 (Anulada)",
                    style = FDType.Heading2.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.Error
                )
            } else {
                val costo = venta.costoTotalReal
                val totalCobrado = venta.total
                val devuelto = if (venta.totalDevueltoProrrateado > 0.0) venta.totalDevueltoProrrateado else venta.totalDevuelto
                val netoCobrado = (totalCobrado - devuelto).coerceAtLeast(0.0)

                if (devuelto > 0.0) {
                    Text(
                        text = "Original: ${simV} %.2f • Reembolsos: -${simV} %.2f".format(Locale.US, totalCobrado, devuelto),
                        style = FDType.Caption.copy(fontSize = 10.5.sp),
                        color = FDColors.TextSecondary
                    )
                } else if (costo > 0.0) {
                    val utilidad = netoCobrado - costo
                    val margenPct = if (netoCobrado > 0.0) (utilidad / netoCobrado) * 100.0 else 0.0
                    Text(
                        text = "Costo: ${simV} %.2f • Utilidad Bruta: ${simV} %.2f (%.1f%%)".format(Locale.US, costo, utilidad, margenPct),
                        style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Medium),
                        color = if (utilidad >= 0) FDColors.Success else FDColors.Error
                    )
                }
                Text(
                    text = "Total Venta: ${simV} %.2f".format(Locale.US, netoCobrado),
                    style = FDType.Heading2.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.Primary
                )
            }
        }
        Button(
            onClick = onCerrar,
            colors = ButtonDefaults.buttonColors(
                containerColor = FDColors.PrimarySubtle,
                contentColor = FDColors.Primary
            ),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text("Cerrar Auditoría", style = FDType.Caption.copy(fontWeight = FontWeight.Bold))
        }
    }
}
