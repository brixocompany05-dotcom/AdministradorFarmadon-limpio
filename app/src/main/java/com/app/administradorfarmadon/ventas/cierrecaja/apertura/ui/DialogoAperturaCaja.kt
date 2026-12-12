package com.app.administradorfarmadon.ventas.cierrecaja.apertura.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora

/**
 * Diálogo modal para apertura de turno cuando se requiere invocación flotante (R18, R25, R29).
 * Delega directamente a la tarjeta canónica [PanelAperturaTurnoApple] para garantizar
 * una única fuente de verdad visual y funcional.
 */
@Composable
fun DialogoAperturaCaja(
    simboloMoneda: String,
    procesando: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirmar: (Double) -> Unit
) {
    Dialog(
        onDismissRequest = { if (!procesando) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !procesando,
            dismissOnClickOutside = !procesando
        )
    ) {
        ContenedorVentanaConTecladoViora {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.38f))
                    .clickable(enabled = !procesando, onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                AperturaTurnoConAviso(
                    simboloMoneda = simboloMoneda,
                    procesando = procesando,
                    error = error,
                    onConfirmar = onConfirmar
                )
            }
        }
    }
}
