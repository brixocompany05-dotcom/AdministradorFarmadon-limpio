package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AlertaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Diálogo informativo cuando la emisión de una orden o un intento de envío
 * falla por conflicto, red o validación del servidor (R19, R23).
 *
 * Presenta la causa real y una única salida clara. No borra ni cierra el
 * trabajo que la persona tenía en pantalla.
 *
 * @param mensaje Causa honesta provista por el servidor o el coordinador.
 * @param onDismiss Cierra el aviso y devuelve el control al flujo.
 */
@Composable
fun DialogoErrorEnvioPedido(
    mensaje: String,
    onDismiss: () -> Unit
) {
    AlertaApple(
        titulo = "No se agregó este intento a la orden",
        mensaje = mensaje,
        textoPrimario = "Entendido",
        onPrimario = onDismiss,
        icono = Icons.Default.Warning,
        colorIcono = EstiloApple.rojo
    )
}
