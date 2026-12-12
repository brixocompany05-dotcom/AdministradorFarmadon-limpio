package com.app.administradorfarmadon.configuracion.metodospago.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TipoPagoFijo
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InterruptorApple

/**
 * Panel para canales únicos como Efectivo o Tarjeta POS, con el aspecto de iOS.
 *
 * @param tipo Canal de pago único.
 * @param activo true si está habilitado en esta sede.
 * @param procesando true si hay una operación en curso.
 * @param onToggle Aviso al activar o desactivar.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun PanelTipoUnico(
    tipo: TipoPagoFijo,
    activo: Boolean,
    procesando: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .background(EstiloApple.fondoPista, RoundedCornerShape(14.dp))
            .clickable(enabled = !procesando) { onToggle(!activo) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = if (activo) "Disponible en mostrador" else "Desactivado en esta sede",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (activo) EstiloApple.verde else FDColors.TextPrimary
            )
            Text(
                text = if (activo) {
                    "Aparece como opción de cobro en Punto de Venta."
                } else {
                    "Actívalo para poder cobrar con ${tipo.nombre} en caja."
                },
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                color = FDColors.TextSecondary
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        InterruptorApple(
            activo = activo,
            enabled = !procesando
        ) { onToggle(!activo) }
    }
}
