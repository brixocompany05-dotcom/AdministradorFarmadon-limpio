package com.app.administradorfarmadon.ventas.cierrecaja.apertura.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Compone la apertura de turno centrada con su aviso de error al costado.
 *
 * El panel ocupa el centro exacto porque los dos carriles laterales pesan
 * igual. El aviso vive en el carril derecho, con separación del panel y del
 * borde de la pantalla: nunca lo encima ni lo empuja (R18, R31).
 *
 * @param simboloMoneda Símbolo de la moneda del negocio.
 * @param procesando Verdadero mientras se guarda la apertura.
 * @param error Causa real del fallo, o nulo si no hay aviso.
 * @param onConfirmar Entrega el fondo inicial digitado.
 * @param modifier Modificador del contenedor completo.
 */
@Composable
fun AperturaTurnoConAviso(
    simboloMoneda: String,
    procesando: Boolean,
    error: String?,
    onConfirmar: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(Modifier.weight(1f))

        PanelAperturaTurnoApple(
            simboloMoneda = simboloMoneda,
            procesando = procesando,
            onConfirmar = onConfirmar
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentAlignment = Alignment.TopEnd
        ) {
            AvisoErrorApertura(
                mensaje = error,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(top = 20.dp, start = 16.dp, end = 24.dp)
            )
        }
    }
}
