package com.app.administradorfarmadon.ventas.nuevaventa.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.util.Locale

/**
 * Franja "Pulso del día" para Nueva Venta (POS).
 *
 * Muestra los comprobantes de hoy con su neto real (total − devuelto
 * prorrateado − anuladas) y navega a Ventas del Día al tocarla. Es un dato
 * vivo derivado de la escucha de ventas; no cobra, no suma caja y no es un
 * reporte legal: es el pulso de la jornada para la persona en mostrador.
 *
 * Apagable como preferencia personal por terminal (Configuración > UX >
 * Nueva Venta). No aparece si la escucha aún no entrega datos (nada de
 * ceros fingidos).
 *
 * @param tickets Comprobantes registrados hoy.
 * @param neto Neto real acumulado de hoy (ver [com.app.administradorfarmadon.ventas.compartido.modelo.Venta.totalNetoComprobante]).
 * @param simboloMoneda Símbolo congelado de la farmacia para pintar el dinero.
 * @param onClick Acción al tocar la franja (normalmente cambiar a Ventas del Día).
 */
@Composable
fun FranjaPulsoDia(
    tickets: Int,
    neto: Double,
    simboloMoneda: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Storefront,
                contentDescription = null,
                tint = EstiloApple.grafito,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Hoy: $tickets ${if (tickets == 1) "venta" else "ventas"} · $simboloMoneda ${String.format(Locale.US, "%,.2f", neto)}",
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary
            )
            Spacer(Modifier.weight(1f))
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = "Ver ventas del día",
                tint = FDColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
