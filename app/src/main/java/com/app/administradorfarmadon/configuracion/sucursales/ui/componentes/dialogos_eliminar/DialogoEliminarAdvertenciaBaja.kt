package com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.dialogos_eliminar

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.runtime.Composable
import com.app.administradorfarmadon.configuracion.sucursales.logica.ColaboradorItem
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AlertaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Confirmación final de la baja de una sede y de su personal, con el aspecto
 * de iOS.
 *
 * Se dice sin rodeos a quién se le va a quitar el acceso y qué pasa después.
 * Quien toca "Eliminar sede y personal" es porque ya lo decidió: por eso la
 * acción destructiva es la principal y "Volver" queda al lado.
 *
 * @param nombreSucursal Nombre de la sede a eliminar.
 * @param colaboradores Personal fijo que perderá el acceso.
 * @param onVolverPaso Aviso al volver al paso anterior.
 * @param onConfirmarEliminar Aviso al confirmar la eliminación.
 */
@Composable
fun DialogoEliminarAdvertenciaBaja(
    nombreSucursal: String,
    colaboradores: List<ColaboradorItem>,
    onVolverPaso: () -> Unit,
    onConfirmarEliminar: () -> Unit
) {
    val lista = colaboradores.joinToString("\n") { "• ${it.nombre} (${it.rol})" }

    AlertaApple(
        titulo = "Confirmación de baja (2 de 2)",
        mensaje = "Vas a eliminar permanentemente los accesos de ${colaboradores.size} " +
            "colaborador${if (colaboradores.size > 1) "es" else ""} de \"$nombreSucursal\":\n\n$lista",
        detalle = "Estas personas ya no podrán iniciar sesión ni acceder a la app de la farmacia.",
        icono = Icons.Default.DeleteOutline,
        colorIcono = EstiloApple.rojo,
        textoPrimario = "Eliminar sede y personal",
        onPrimario = onConfirmarEliminar,
        destructiva = true,
        textoSecundario = "Volver",
        onSecundario = onVolverPaso
    )
}
