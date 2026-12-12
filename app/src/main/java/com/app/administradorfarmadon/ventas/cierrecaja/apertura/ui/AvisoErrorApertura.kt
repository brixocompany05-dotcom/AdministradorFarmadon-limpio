package com.app.administradorfarmadon.ventas.cierrecaja.apertura.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType

/**
 * Tarjeta flotante con la causa real de un fallo al abrir el turno.
 *
 * Vive fuera del panel de apertura para que el formulario de fondo inicial
 * conserve su composición centrada y el aviso no empuje ni aplaste el botón
 * "Abrir Turno". Fondo rojo claro, borde y texto rojos: informa el hecho sin
 * instrucciones que nadie pidió (R19, R31).
 *
 * @param mensaje Causa real del fallo, o nulo cuando no hay error que mostrar.
 * @param modifier Posición del aviso en el contenedor que lo aloja.
 */
@Composable
fun AvisoErrorApertura(
    mensaje: String?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = mensaje != null,
        enter = fadeIn() + slideInHorizontally { it / 3 },
        exit = fadeOut(),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = FDColors.ErrorSubtle,
            border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.35f)),
            shadowElevation = 10.dp,
            modifier = Modifier.widthIn(max = 340.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = FDColors.Error,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = mensaje.orEmpty(),
                    style = FDType.Label.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    color = FDColors.Error
                )
            }
        }
    }
}
