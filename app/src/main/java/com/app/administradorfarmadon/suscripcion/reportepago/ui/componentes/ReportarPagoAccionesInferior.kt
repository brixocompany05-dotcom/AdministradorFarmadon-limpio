package com.app.administradorfarmadon.suscripcion.reportepago.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.suscripcion.reportepago.logica.ReportarPagoUiState

/**
 * Botones inferiores de la hoja de reporte, con el aspecto de iOS.
 *
 * En revisión muestra mensaje y cierre; en formulario muestra nota de estado,
 * cancelar y enviar. Celebrando la aprobación no hay nada que enviar: el botón
 * de envío se oculta y solo queda cerrar.
 *
 * @param uiState estado actual del reporte.
 * @param onDismiss cierra la hoja.
 * @param onEnviar envía la constancia a BRIXO.
 * @param modifier ajustes de posición y tamaño.
 */
@Composable
fun ReportarPagoAccionesInferior(
    uiState: ReportarPagoUiState,
    onDismiss: () -> Unit,
    onEnviar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (uiState.esEnRevision) {
            Text(
                text = if (uiState.confirmacionRecienteEnvio) {
                    "Listo, tu pago quedó en revisión. Ya podés cerrar."
                } else {
                    "Tu constancia está en revisión por BRIXO."
                },
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            )
            BotonPastilla(
                texto = "Entendido",
                onClick = onDismiss,
                principal = true
            )
        } else {
            val notaEnvio = when {
                !uiState.hayBancosPublicados ->
                    uiState.errorCanales ?: "BRIXO no ha creado cuentas para elegir. Contacta a BRIXO."
                uiState.errorSolicitud != null ->
                    "No pudimos verificar tu último comprobante. Toca Reintentar."
                !uiState.estadoSolicitudVerificado ->
                    "Verificando tu último comprobante…"
                else -> null
            }
            if (notaEnvio != null) {
                Text(
                    text = notaEnvio,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = EstiloApple.ambar,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            Row(
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BotonTexto(
                    texto = "Cancelar",
                    onClick = onDismiss,
                    color = FDColors.TextSecondary
                )

                // Celebrando la aprobación no hay nada que enviar: solo queda cerrar.
                if (!uiState.mostrarExitoAprobacion) {
                    Spacer(modifier = Modifier.width(12.dp))

                    BotonPastilla(
                        texto = if (uiState.estaObservada) {
                            "Reenviar subsanación a BRIXO"
                        } else {
                            "Enviar constancia a BRIXO"
                        },
                        onClick = onEnviar,
                        principal = true,
                        colorFondo = if (uiState.estaObservada) EstiloApple.ambar else null,
                        habilitado = !uiState.isLoading && uiState.hayBancosPublicados &&
                            uiState.estadoSolicitudVerificado && uiState.errorSolicitud == null,
                        cargando = uiState.isLoading
                    )
                }
            }
        }
    }
}
