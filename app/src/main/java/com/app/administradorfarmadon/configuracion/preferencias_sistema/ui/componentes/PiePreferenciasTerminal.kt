package com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Pie de la hoja de Preferencias de la Terminal: recuerda que todo se guarda
 * solo y ofrece la única acción, "Listo", para cerrar.
 *
 * @param onCerrar Aviso al cerrar la hoja.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun PiePreferenciasTerminal(
    onCerrar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = EstiloApple.verde,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "Guardado automático instantáneo",
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary
            )
        }

        BotonPastilla(
            texto = "Listo",
            onClick = onCerrar,
            principal = true
        )
    }
}
