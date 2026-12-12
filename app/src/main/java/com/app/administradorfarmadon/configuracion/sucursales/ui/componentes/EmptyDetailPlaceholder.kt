package com.app.administradorfarmadon.configuracion.sucursales.ui.componentes

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoVacioApple

/**
 * Estado vacío del panel derecho, con el aspecto de iOS.
 */
@Composable
fun EmptyDetailPlaceholder(
    modifier: Modifier = Modifier
) {
    EstadoVacioApple(
        icono = Icons.Default.Storefront,
        titulo = "Selecciona una sede",
        detalle = "Toca una sede de la lista para revisar su dirección y canales de cobro.",
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp)
    )
}
