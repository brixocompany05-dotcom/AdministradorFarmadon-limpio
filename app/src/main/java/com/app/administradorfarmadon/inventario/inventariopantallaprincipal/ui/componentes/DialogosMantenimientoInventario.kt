package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes

import androidx.compose.runtime.Composable
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.EstadoReparacionIdentidad
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.DialogoMantenimientoCatalogo
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.DialogoReparacionIdentidad

/**
 * Contenedor desacoplado de diálogos administrativos del catálogo de inventario:
 * 1. Centro de mantenimiento del catálogo (organización de categorías y salud de fichas).
 * 2. Reparación única de identidad de productos.
 *
 * La pantalla de categorías vive aparte (es a pantalla completa, no un diálogo).
 *
 * @param estadoReparacion Estado de la verificación de identidad (dueño: el ViewModel).
 * @param onIniciarReparacion Lanza la verificación en el scope del ViewModel.
 */
@Composable
fun DialogosMantenimientoInventario(
    mostrarCatalogo: Boolean,
    onDismissCatalogo: () -> Unit,
    mostrarReparacionIdentidad: Boolean,
    onDismissReparacionIdentidad: () -> Unit,
    estadoReparacion: EstadoReparacionIdentidad = EstadoReparacionIdentidad(),
    onIniciarReparacion: () -> Unit = {},
    onAbrirCategorias: () -> Unit,
    onAbrirIdentidad: () -> Unit
) {
    if (mostrarCatalogo) {
        DialogoMantenimientoCatalogo(
            onDismiss = onDismissCatalogo,
            onAbrirCategorias = onAbrirCategorias,
            onAbrirIdentidad = onAbrirIdentidad
        )
    }

    if (mostrarReparacionIdentidad) {
        DialogoReparacionIdentidad(
            estado = estadoReparacion,
            onIniciar = onIniciarReparacion,
            onDismiss = onDismissReparacionIdentidad
        )
    }
}
