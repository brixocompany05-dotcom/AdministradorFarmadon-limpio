package com.app.administradorfarmadon.navegacion.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.sesion.modelo.AvisoCambioSede

/**
 * Diálogo de cambio de sede que espera a la persona (R18, R22).
 *
 * Se muestra cuando a alguien le cambia la sucursal —reubicación en vivo,
 * caída de su sede con pase automático, o cambio ocurrido mientras estaba
 * desconectada— y se queda quieto hasta que toca "Entendido": nunca se
 * esconde solo por tiempo mientras atiende en mostrador. El botón de atrás
 * del sistema también confirma (no atrapa a la persona).
 *
 * @param aviso título, mensaje Origen → Destino y texto del botón.
 * @param onEntendido confirma la lectura y retira el diálogo.
 */
@Composable
fun DialogoCambioSede(
    aviso: AvisoCambioSede,
    onEntendido: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onEntendido,
        title = {
            Text(
                text = aviso.titulo,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = FDColors.TextPrimary
            )
        },
        text = {
            Text(
                text = aviso.mensaje,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = FDColors.TextSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onEntendido,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FDColors.Primary,
                    contentColor = FDColors.PrimaryText
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = aviso.textoBoton,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        containerColor = FDColors.Surface
    )
}
