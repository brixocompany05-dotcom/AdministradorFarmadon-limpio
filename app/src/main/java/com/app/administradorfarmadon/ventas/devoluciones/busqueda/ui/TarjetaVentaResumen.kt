package com.app.administradorfarmadon.ventas.devoluciones.busqueda.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Tarjeta de venta compacta para el panel de historial Master-Detail (R18, R22).
 * Sin textos decorativos ni botones redundantes: diseño limpio de alta utilidad.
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
    val hora = if (venta.fechaHoraMs > 0) fmtHora.format(Date(venta.fechaHoraMs)) else "--:--"

    val metodoNombre = venta.pagos.firstOrNull()?.nombreMetodo?.lowercase(Locale.getDefault()) ?: "efectivo"
    val metodoCorto = when {
        metodoNombre.contains("yape") -> "Yape"
        metodoNombre.contains("tarjeta") || metodoNombre.contains("pos") -> "Tarjeta"
        metodoNombre.contains("plin") -> "Plin"
        else -> "Efectivo"
    }

    val clienteNombre = venta.cliente.nombre.ifBlank { "Consumidor Final" }
    val tipoComp = venta.tipoComprobante.uppercase().ifBlank { "BOLETA" }
    val numComp = venta.numeroCompleto.ifBlank { venta.id.takeLast(6) }

    Surface(
        onClick = onClick,
        enabled = habilitada,
        color = if (seleccionada) {
            if (FDColors.isDark) Color(0xFF1A2234) else Color(0xFFEFF6FF)
        } else {
            if (FDColors.isDark) Color(0xFF18181C) else Color.White
        },
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (seleccionada) 1.5.dp else 0.5.dp,
            color = if (seleccionada) Color(0xFF3B82F6) else (if (FDColors.isDark) Color(0xFF24242A) else Color(0xFFE2E2E7))
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "$tipoComp $numComp".trim(),
                    fontFamily = InterPremium,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (FDColors.isDark) Color.White else Color(0xFF111113),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$clienteNombre · $hora · $metodoCorto",
                    fontFamily = InterPremium,
                    fontSize = 11.5.sp,
                    color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (motivoBloqueo != null) {
                    Text(
                        text = motivoBloqueo,
                        fontFamily = InterPremium,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFEF4444),
                        maxLines = 1
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            Text(
                text = "$simbolo ${String.format(Locale.US, "%.2f", venta.total)}",
                fontFamily = InterPremium,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (FDColors.isDark) Color.White else Color(0xFF111113),
                maxLines = 1
            )
        }
    }
}
