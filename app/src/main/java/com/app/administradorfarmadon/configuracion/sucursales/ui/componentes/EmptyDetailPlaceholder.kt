package com.app.administradorfarmadon.configuracion.sucursales.ui.componentes

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoVacioApple

/**
 * Estado vacío del panel derecho, con el aspecto de iOS.
 *
 * No es un error ni un bloqueo: es una espera tranquila. Dice qué hay que
 * hacer ("elige una sede") sin inventar datos ni fingir que hay algo roto.
 *
 * @param modifier Modificador del contenedor.
 */
@Composable
fun EmptyDetailPlaceholder(
    modifier: Modifier = Modifier
) {
    EstadoVacioApple(
        icono = Icons.Default.Storefront,
        titulo = "Configuración de la Sede",
        detalle = "Selecciona una sede de la lista para ver su dirección, series fiscales y datos de atención.",
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp)
    )
}
