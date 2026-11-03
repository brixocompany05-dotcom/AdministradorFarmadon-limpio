package com.app.administradorfarmadon.configuracion.plan.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * AVISO HONESTO DE ERROR (R19) con el aspecto de iOS.
 *
 * Un solo lugar para mostrar "algo no se pudo". Muestra la causa tal cual llegó, sin
 * convertirla en vacío, en cero ni en éxito, y sin inventar un motivo. Se reutiliza en todos
 * los avisos de la pantalla de plan para que el error nunca quede escondido ni se dibuje
 * distinto en cada sección.
 *
 * @param mensaje Causa real que se muestra a la persona.
 * @param modifier Modificador externo opcional.
 * @param s Medidas adaptativas de la app.
 */
@Composable
fun AvisoErrorPlan(
    mensaje: String,
    modifier: Modifier = Modifier,
    s: MedidaAdaptativa = com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa()
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(EstiloApple.ambar.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Default.WarningAmber,
            contentDescription = null,
            tint = EstiloApple.ambar,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = mensaje,
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
            color = FDColors.TextPrimary
        )
    }
}
