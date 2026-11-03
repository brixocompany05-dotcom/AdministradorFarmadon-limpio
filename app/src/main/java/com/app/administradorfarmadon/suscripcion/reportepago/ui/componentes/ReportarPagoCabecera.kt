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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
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
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconoAjusteApple(
                icono = when {
                    uiState.confirmacionRecienteEnvio -> Icons.Default.CheckCircle
                    uiState.esEnRevision -> Icons.Default.HourglassTop
                    uiState.estaObservada -> Icons.Default.WarningAmber
                    else -> Icons.Default.Payments
                },
                color = when {
                    uiState.confirmacionRecienteEnvio -> EstiloApple.verde
                    uiState.estaObservada -> EstiloApple.ambar
                    else -> EstiloApple.acento
                }
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        uiState.estaObservada -> "Subsanar comprobante observado por BRIXO"
                        uiState.esEnRevision -> "Comprobante en revisión"
                        else -> "Reportar pago de mensualidad a BRIXO"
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
                        uiState.confirmacionRecienteEnvio -> "¡Listo! Tu comprobante ya está con BRIXO"
                        uiState.esSubsanada -> "Tu constancia corregida está en revisión por BRIXO"
                        uiState.esPendiente -> "Tu comprobante fue enviado y está pendiente de validación"
                        uiState.estaObservada -> "Revisa la observación del agente y reenvía tu constancia corregida"
                        else -> "Envío oficial de constancia de servicio"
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
