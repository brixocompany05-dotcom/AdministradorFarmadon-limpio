package com.app.administradorfarmadon.suscripcion.reportepago.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Celebración de pago aprobado dentro de la hoja de reporte, con el aspecto
 * de iOS.
 *
 * Aparece una sola vez cuando BRIXO aprueba la constancia mientras la persona
 * miraba, en vez de dejarle el formulario como si tuviera que enviar de nuevo.
 * Un solo botón la cierra y vuelve al formulario fresco.
 *
 * @param onEntendido confirma que la persona vio la aprobación.
 * @param modifier ajustes de posición y tamaño.
 */
@Composable
fun ReportarPagoAprobado(
    onEntendido: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(EstiloApple.verde.copy(alpha = 0.16f), RoundedCornerShape(50)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = EstiloApple.verde,
                modifier = Modifier.size(34.dp)
            )
        }
        Text(
            text = "¡BRIXO aprobó tu pago!",
            style = EstiloApple.cuerpo.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Tu constancia quedó validada y tu suscripción sigue vigente. ¡Gracias!",
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 14.sp),
            color = FDColors.TextSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 19.sp
        )
        Spacer(modifier = Modifier.size(4.dp))
        BotonTexto(
            texto = "Entendido",
            onClick = onEntendido,
            color = EstiloApple.verde
        )
    }
}
