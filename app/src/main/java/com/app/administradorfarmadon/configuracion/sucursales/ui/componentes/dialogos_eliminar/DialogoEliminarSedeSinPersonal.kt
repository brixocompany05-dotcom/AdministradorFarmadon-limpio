package com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.dialogos_eliminar

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.runtime.Composable
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AlertaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Aviso de eliminación de una sede que no tiene personal asignado, con el
 * aspecto de iOS.
 *
 * @param nombreSucursal Nombre de la sede a eliminar.
 * @param onConfirmarEliminar Aviso al confirmar la eliminación.
 * @param onDismiss Aviso al cancelar.
 */
@Composable
fun DialogoEliminarSedeSinPersonal(
    nombreSucursal: String,
    onConfirmarEliminar: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertaApple(
        titulo = "¿Eliminar sede?",
        mensaje = "¿Confirmas que deseas eliminar la sede \"$nombreSucursal\"? Esta acción liberará un cupo de tu plan.",
        icono = Icons.Default.DeleteOutline,
        colorIcono = EstiloApple.rojo,
        textoPrimario = "Eliminar sede",
        onPrimario = onConfirmarEliminar,
        destructiva = true,
        textoSecundario = "Cancelar",
        onSecundario = onDismiss
    )
}
