package com.app.administradorfarmadon.ventas.devoluciones.busqueda.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Tarjeta de venta compacta en la lista de búsqueda de devoluciones.
 */
@Composable
fun TarjetaVentaResumen(
    venta: Venta,
    seleccionada: Boolean,
    simbolo: String,
    habilitada: Boolean = true,
    motivoBloqueo: String? = null,
    onClick: () -> Unit
) {
    val fmtHora = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val hora = if (venta.fechaHoraMs > 0) fmtHora.format(Date(venta.fechaHoraMs)) else "--"

    Surface(
        onClick = onClick,
        enabled = habilitada,
        color = when {
            !habilitada -> FDColors.Background.copy(alpha = 0.5f)
            seleccionada -> FDColors.Primary.copy(alpha = 0.08f)
            else -> FDColors.Surface
        },
        shape = FDShapes.Small,
        border = BorderStroke(
            1.dp,
            when {
                !habilitada -> FDColors.Border.copy(alpha = 0.25f)
                seleccionada -> FDColors.Primary
                else -> FDColors.Border.copy(alpha = 0.35f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    venta.numeroCompleto,
                    style = FDType.Body.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    ),
                    color = if (habilitada) FDColors.TextPrimary else FDColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "$simbolo ${String.format(Locale.US, "%.2f", venta.total)}",
                    style = FDType.Numeric.copy(
                        fontWeight = FontWeight.Black,
                        fontSize = 12.5.sp,
                        color = if (habilitada) FDColors.Primary else FDColors.TextTertiary
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    venta.cliente.nombre.ifBlank { "Consumidor Final" },
                    style = FDType.Caption.copy(fontSize = 11.sp),
                    color = if (habilitada) FDColors.TextSecondary else FDColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(hora, style = FDType.Caption.copy(fontSize = 10.5.sp), color = FDColors.TextTertiary)
            }
            if (!habilitada && !motivoBloqueo.isNullOrBlank()) {
                Text(
                    motivoBloqueo,
                    style = FDType.Caption.copy(fontSize = 10.sp, color = FDColors.Error, fontWeight = FontWeight.SemiBold),
                    lineHeight = 13.sp
                )
            }
        }
    }
}
