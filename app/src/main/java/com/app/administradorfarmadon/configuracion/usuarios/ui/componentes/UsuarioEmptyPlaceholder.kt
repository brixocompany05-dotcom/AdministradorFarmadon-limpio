package com.app.administradorfarmadon.configuracion.usuarios.ui.componentes

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoVacioApple

/**
 * Estado vacío del panel derecho, con el aspecto de iOS.
 *
 * Es una espera tranquila, no un error: dice qué hay que hacer sin inventar
 * datos ni fingir que algo se rompió.
 *
 * @param modifier Modificador del contenedor.
 */
@Composable
fun UsuarioEmptyPlaceholder(modifier: Modifier = Modifier) {
    EstadoVacioApple(
        icono = Icons.Default.Badge,
        titulo = "Expediente del colaborador",
        detalle = "Selecciona un colaborador de la lista para ver sus datos, rol y accesos.",
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp)
    )
}
