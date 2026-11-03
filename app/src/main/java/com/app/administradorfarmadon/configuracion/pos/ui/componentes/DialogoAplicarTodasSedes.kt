package com.app.administradorfarmadon.configuracion.pos.ui.componentes

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CopyAll
import androidx.compose.runtime.Composable
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AlertaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Diálogo de confirmación para replicar las reglas del POS a todas las sedes de
 * la farmacia, con el aspecto de iOS.
 *
 * @param onConfirmar Aviso al aplicar a todas las sedes.
 * @param onDescartar Aviso al cancelar.
 */
@Composable
fun DialogoAplicarTodasSedes(
    onConfirmar: () -> Unit,
    onDescartar: () -> Unit
) {
    AlertaApple(
        titulo = "¿Aplicar reglas a todas las sedes?",
        mensaje = "Las políticas de descuentos, retiro de dinero, caja a ciegas y comprobantes configuradas en esta pantalla se guardarán y activarán para todas las sedes de la farmacia.",
        detalle = "Esta acción no se puede deshacer sede por sede: revisa antes de continuar.",
        icono = Icons.Default.CopyAll,
        colorIcono = EstiloApple.acento,
        textoPrimario = "Aplicar a todas las sedes",
        onPrimario = onConfirmar,
        textoSecundario = "Cancelar",
        onSecundario = onDescartar
    )
}
