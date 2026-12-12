package com.app.administradorfarmadon.configuracion.metodospago.ui.componentes

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Payments
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoVacioApple

/**
 * Estado vacío cuando no hay ningún tipo de pago seleccionado, con el aspecto
 * de iOS.
 *
 * @param modifier Modificador del contenedor.
 */
@Composable
fun EmptyTipoPlaceholder(modifier: Modifier = Modifier) {
    EstadoVacioApple(
        icono = Icons.Default.Payments,
        titulo = "Selecciona un canal de pago",
        detalle = "Elige una opción del menú izquierdo para configurar sus datos de cobro.",
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 40.dp)
    )
}
