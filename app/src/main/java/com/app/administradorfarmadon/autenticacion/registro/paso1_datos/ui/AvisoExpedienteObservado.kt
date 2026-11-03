package com.app.administradorfarmadon.autenticacion.registro.paso1_datos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa

/** Lo que observó la central, con sus palabras, antes del formulario. */
@Composable
fun AvisoExpedienteObservado(
    motivoRechazo: String,
    camposACorregir: List<String>,
    s: MedidaAdaptativa
) {
    Surface(
        color = FDColors.WarningSubtle,
        border = androidx.compose.foundation.BorderStroke(1.dp, FDColors.Warning),
        shape = FDShapes.Medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(s.gapMedium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(s.gapMedium)
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = FDColors.Warning,
                modifier = Modifier.size(24.dp)
            )
            Column {
                Text(
                    text = "Solicitud observada por la central",
                    style = FDType.Label.copy(fontWeight = FontWeight.Bold),
                    color = FDColors.Warning
                )
                Text(
                    text = motivoRechazo,
                    style = FDType.BodySmall,
                    color = FDColors.TextSecondary
                )
                if (camposACorregir.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Solo los campos indicados están habilitados para edición.",
                        style = FDType.Label,
                        color = FDColors.TextTertiary
                    )
                }
            }
        }
    }
}
