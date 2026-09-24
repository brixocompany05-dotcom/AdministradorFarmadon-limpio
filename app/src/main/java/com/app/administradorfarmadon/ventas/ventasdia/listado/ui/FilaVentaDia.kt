package com.app.administradorfarmadon.ventas.ventasdia.listado.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBadgeEstado
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.TipoEstadoFarmadon
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Fila interactiva para la tabla de Ventas del Día.
 */
@Composable
fun FilaVentaDia(
    venta: Venta,
    estaSeleccionada: Boolean,
    simboloMoneda: String,
    onClick: () -> Unit
) {
    val fmtHora = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val hora = if (venta.fechaHoraMs > 0) fmtHora.format(Date(venta.fechaHoraMs)) else "--:--"

    val (tipoBadge, textoBadge) = when (venta.estado) {
        Venta.ESTADO_COMPLETADA -> TipoEstadoFarmadon.EXITO to "COMPLETADA"
        Venta.ESTADO_DEVOLUCION_PARCIAL -> TipoEstadoFarmadon.ALERTA to "DEV. PARCIAL"
        Venta.ESTADO_DEVOLUCION_TOTAL -> TipoEstadoFarmadon.PELIGRO to "DEV. TOTAL"
        Venta.ESTADO_ANULADA -> TipoEstadoFarmadon.PELIGRO to "ANULADA"
        else -> TipoEstadoFarmadon.NEUTRO to venta.estado
    }

    Surface(
        onClick = onClick,
        color = if (estaSeleccionada) FDColors.Primary.copy(alpha = 0.08f) else FDColors.Surface,
        shape = FDShapes.Small,
        border = BorderStroke(1.dp, if (estaSeleccionada) FDColors.Primary else FDColors.Border.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(hora, style = FDType.Caption.copy(fontSize = 11.sp), color = FDColors.TextSecondary, modifier = Modifier.weight(0.7f))
            Column(modifier = Modifier.weight(1.3f)) {
                Text(
                    venta.numeroCompleto,
                    style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                    color = FDColors.TextPrimary
                )
            }
            Text(
                venta.cliente.nombre.ifBlank { "Consumidor Final" },
                style = FDType.Body.copy(fontSize = 12.sp),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1.6f)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    venta.cajeroNombre.ifBlank { "Mostrador" },
                    style = FDType.Caption.copy(fontSize = 11.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                "$simboloMoneda ${String.format(Locale.US, "%.2f", venta.total)}",
                style = FDType.Numeric.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp,
                    color = if (venta.estado == Venta.ESTADO_ANULADA) FDColors.TextTertiary else FDColors.TextPrimary
                ),
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.End
            )
            Box(modifier = Modifier.weight(1.1f), contentAlignment = Alignment.Center) {
                FDBadgeEstado(texto = textoBadge, tipo = tipoBadge)
            }
        }
    }
}
