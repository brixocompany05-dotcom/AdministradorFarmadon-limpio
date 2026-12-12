package com.app.administradorfarmadon.configuracion.usuarios.ui.componentes

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoVacioApple

/**
 * Estado vacío del panel derecho, con el aspecto de iOS.
 */
@Composable
fun UsuarioEmptyPlaceholder(modifier: Modifier = Modifier) {
    EstadoVacioApple(
        titulo = "Expediente del colaborador",
        detalle = "Selecciona un colaborador de la lista para ver sus datos, rol y accesos.",
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp)
    )
}
