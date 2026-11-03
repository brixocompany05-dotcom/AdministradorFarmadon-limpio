package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors

/**
 * Menú flotante de iOS **anclado al control que lo abrió**.
 *
 * A diferencia de un menú que se abre pegado a una esquina de la pantalla,
 * este baja justo debajo del botón: la persona ve de dónde salió, sin
 * buscarlo. Es la misma receta visual del resto de menús de la app (tarjeta
 * blanca, borde de pelo, sombra suave), pero anclada de verdad.
 *
 * Dueño único de esta pieza: la usan el chat de Soporte y la cabecera de
 * Analítica, así que viven aquí y no duplicadas en cada módulo.
 *
 * @param abierto true si el menú se está mostrando.
 * @param onCerrar Aviso al cerrarlo sin elegir nada.
 * @param ancho Ancho del menú.
 * @param offset Posición del ancla en la ventana (la entrega [anclaMenu]). Sin
 *   ella el menú se dibuja en la esquina superior izquierda, lejos del botón
 *   que lo abrió.
 * @param contenido Filas del menú.
 */
@Composable
fun PopoverAncladoApple(
    abierto: Boolean,
    onCerrar: () -> Unit,
    ancho: Dp = 230.dp,
    offset: IntOffset = IntOffset.Zero,
    contenido: @Composable ColumnScope.() -> Unit
) {
    if (abierto) {
        Popup(
            alignment = androidx.compose.ui.Alignment.TopStart,
            offset = offset,
            onDismissRequest = onCerrar,
            properties = PopupProperties(
                focusable = true,
                dismissOnBackPress = true,
                dismissOnClickOutside = true
            )
        ) {
            Surface(
                modifier = Modifier
                    .width(ancho)
                    .heightIn(max = 320.dp),
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(0.5.dp, FDColors.Border),
                shadowElevation = 12.dp
            ) {
                Column(content = contenido)
            }
        }
    }
}

/**
 * Modificador que recuerda dónde está el control para anclarle un menú.
 *
 * @param onAnclaje Aviso con la posición del control en la ventana.
 */
fun Modifier.anclaMenu(onAnclaje: (IntOffset) -> Unit): Modifier = onGloballyPositioned {
    val posicion = it.positionInWindow()
    onAnclaje(IntOffset(posicion.x.toInt(), posicion.y.toInt() + it.size.height))
}
