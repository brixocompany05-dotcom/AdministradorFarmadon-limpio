package com.app.administradorfarmadon.ventas.compartido.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.TipoEstadoFarmadon

/**
 * FRANJA DE ESTADO ÚNICA DEL POS (Fase 11 — Sistema Único de Estados).
 *
 * Regla maestra: cada situación se comunica en un único lugar. Esta franja,
 * fija al pie de cada submódulo, es el único aviso persistente del POS:
 * informa lo que acaba de ocurrir y ofrece UNA sola acción cuando corresponde
 * (VER VENTA, REINTENTAR, CERRAR, IR AL CIERRE).
 *
 * - ÉXITO: lo que salió bien; se autolimpia (lo decide la pantalla).
 * - ALERTA: lo que exige atención sin frenar (papel pendiente, cambio pendiente).
 * - PELIGRO: error o bloqueo; espera a que la persona lo cierre (o salir por su puerta).
 * - NEUTRO: estado normal en reposo ("Sistema listo").
 *
 * No conoce el negocio: recibe tipo, mensaje y acciones. Los ViewModels
 * siguen siendo dueños del texto, del reintento y de la decisión.
 * No sustituye al error pegado al campo ni al estado inline del producto.
 */
@Composable
fun POSEstadoBar(
    tipo: TipoEstadoFarmadon = TipoEstadoFarmadon.NEUTRO,
    mensaje: String,
    icono: ImageVector? = null,
    textoAccion: String? = null,
    onAccion: (() -> Unit)? = null,
    onCerrar: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (mensaje.isBlank()) return
    val (fondo, texto) = when (tipo) {
        TipoEstadoFarmadon.EXITO -> FDColors.SuccessSubtle to FDColors.Success
        TipoEstadoFarmadon.ALERTA -> FDColors.WarningSubtle to FDColors.Warning
        TipoEstadoFarmadon.PELIGRO -> FDColors.ErrorSubtle to FDColors.Error
        TipoEstadoFarmadon.NEUTRO -> FDColors.InputBackground to FDColors.TextSecondary
    }
    val iconoFinal = icono ?: when (tipo) {
        TipoEstadoFarmadon.EXITO -> Icons.Default.CheckCircle
        TipoEstadoFarmadon.ALERTA -> Icons.Default.WarningAmber
        TipoEstadoFarmadon.PELIGRO -> Icons.Default.ErrorOutline
        TipoEstadoFarmadon.NEUTRO -> Icons.Default.Info
    }
    Surface(
        color = fondo,
        shape = FDShapes.Small,
        border = BorderStroke(1.dp, texto.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(iconoFinal, null, modifier = Modifier.size(17.dp), tint = texto)
            Text(
                text = mensaje,
                style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                color = texto,
                modifier = Modifier.weight(1f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (textoAccion != null && onAccion != null) {
                TextButton(onClick = onAccion) {
                    Text(
                        textoAccion,
                        style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black),
                        color = texto
                    )
                }
            }
            if (onCerrar != null) {
                Icon(
                    Icons.Default.Close,
                    null,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { onCerrar() },
                    tint = FDColors.TextSecondary
                )
            }
        }
    }
}
