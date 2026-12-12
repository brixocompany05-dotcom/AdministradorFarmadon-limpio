package com.app.administradorfarmadon.suscripcion.reportepago.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.suscripcion.reportepago.logica.ReportarPagoUiState

/**
 * Acción inferior de la hoja de pago: un solo botón a todo el ancho.
 *
 * El cierre vive en la X de la cabecera. En revisión, el único botón es
 * "Entendido"; en el formulario, "Enviar". No hay acciones secundarias
 * compitiendo con la principal.
 *
 * @param uiState Estado actual del reporte.
 * @param onDismiss Cierra la hoja.
 * @param onEnviar Envía la constancia a BRIXO.
 * @param modifier Ajustes de posición y tamaño.
 */
@Composable
fun ReportarPagoAccionesInferior(
    uiState: ReportarPagoUiState,
    onDismiss: () -> Unit,
    onEnviar: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (uiState.esEnRevision) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (uiState.confirmacionRecienteEnvio) {
                    "Listo, tu pago quedó en revisión. Ya puedes cerrar."
                } else {
                    "Tu constancia está en revisión por BRIXO."
                },
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary
            )
            BotonPastilla(
                texto = "Entendido",
                onClick = onDismiss,
                principal = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        return
    }

    val puedeEnviar = !uiState.isLoading &&
        uiState.hayBancosPublicados &&
        uiState.estadoSolicitudVerificado &&
        uiState.errorSolicitud == null &&
        uiState.bancoSeleccionado.isNotBlank() &&
        uiState.numeroOperacion.isNotBlank()

    val notaEnvio = when {
        !uiState.hayBancosPublicados ->
            uiState.errorCanales ?: "BRIXO no ha creado cuentas para elegir. Contacta a BRIXO."
        uiState.errorSolicitud != null ->
            "No pudimos verificar tu último comprobante. Toca Reintentar."
        !uiState.estadoSolicitudVerificado ->
            "Verificando tu último comprobante…"
        else -> null
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (notaEnvio != null) {
            Text(
                text = notaEnvio,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = EstiloApple.ambar
            )
        }

        BotonPastilla(
            texto = if (uiState.estaObservada) "Reenviar" else "Enviar",
            onClick = onEnviar,
            principal = true,
            colorFondo = if (uiState.estaObservada) EstiloApple.ambar else null,
            habilitado = puedeEnviar,
            cargando = uiState.isLoading,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
