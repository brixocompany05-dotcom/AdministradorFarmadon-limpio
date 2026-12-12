package com.app.administradorfarmadon.suscripcion.reportepago.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.suscripcion.reportepago.logica.ReportarPagoUiState

/**
 * Cabecera de la hoja de reporte con el aspecto de iOS: cuadro de icono de
 * color, título de la hoja, su línea de apoyo y la X de cierre.
 *
 * @param uiState estado actual del reporte.
 * @param onDismiss cierra la hoja.
 * @param modifier ajustes de posición y tamaño.
 */
@Composable
fun ReportarPagoCabecera(
    uiState: ReportarPagoUiState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            val esFormulario = !uiState.esEnRevision &&
                !uiState.estaObservada &&
                !uiState.confirmacionRecienteEnvio
            if (esFormulario) {
                Text(
                    text = "Pago de mensualidad",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary
                )
                Text(
                    text = uiState.planInfo.planNombre.ifBlank { "Plan contratado" },
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${MonedaHelper.formatearSimple(uiState.precioCalculado)} al mes",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = FDColors.TextSecondary
                )
            } else {
                Text(
                    text = when {
                        uiState.estaObservada -> "Corrige tu comprobante"
                        uiState.esEnRevision -> "Pago en revisión"
                        else -> "Pago de mensualidad"
                    },
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        uiState.confirmacionRecienteEnvio -> "Tu comprobante fue enviado. BRIXO lo está validando."
                        uiState.esSubsanada -> "BRIXO está validando la corrección."
                        uiState.esPendiente -> "BRIXO está validando tu constancia."
                        uiState.estaObservada -> "Revisa la observación y envía el número correcto."
                        else -> "Paga a la cuenta oficial y registra tu número de operación."
                    },
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = when {
                        uiState.confirmacionRecienteEnvio -> EstiloApple.verde
                        uiState.estaObservada -> EstiloApple.ambar
                        else -> FDColors.TextSecondary
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista)
                .clickable(enabled = !uiState.isLoading) { onDismiss() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Cerrar",
                tint = FDColors.TextSecondary,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}
