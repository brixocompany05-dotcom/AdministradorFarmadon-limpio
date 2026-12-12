package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.MenuOpcionesConClave
import compose.icons.FeatherIcons
import compose.icons.feathericons.Truck

/** Clave del aviso "leyendo proveedores": no es un proveedor elegible. */
private const val CLAVE_LEYENDO = "__LEYENDO__"

/** Clave del aviso "no hay proveedores activos": no es un proveedor elegible. */
private const val CLAVE_SIN_PROVEEDORES = "__SIN_PROVEEDORES__"

/**
 * Acción directa para asignar el proveedor habitual sin salir de la ficha.
 *
 * Antes la analítica solo escribía "ve a Compras > Proveedores": la persona
 * tenía que abandonar el producto, buscar el proveedor, buscar el producto otra
 * vez y volver. Aquí el vínculo se resuelve en el mismo lugar donde se ve el
 * problema, con la misma puerta de escritura (R5.1) y sin duplicar pasos.
 *
 * @param proveedores Proveedores activos disponibles.
 * @param cargando true mientras se leen los proveedores.
 * @param asignando true mientras el vínculo se está guardando (bloquea doble toque).
 * @param onAbrir Aviso para pedir la lista la primera vez que se abre el menú.
 * @param onElegir Aviso con el proveedor elegido.
 * @param modifier Modificador del ancla del menú.
 */
@Composable
fun AsignarProveedorRapido(
    proveedores: List<Proveedor>,
    cargando: Boolean,
    asignando: Boolean,
    onAbrir: () -> Unit,
    onElegir: (Proveedor) -> Unit,
    modifier: Modifier = Modifier,
    textoBoton: String = "Asignar proveedor"
) {
    var menuAbierto by remember { mutableStateOf(false) }

    val opciones = remember(proveedores, cargando) {
        when {
            cargando -> listOf(CLAVE_LEYENDO to "Leyendo proveedores…")
            proveedores.isEmpty() ->
                listOf(CLAVE_SIN_PROVEEDORES to "No hay proveedores activos. Créalos en Compras > Proveedores.")
            else -> proveedores.map { it.id to it.nombre }
        }
    }

    Box(modifier = modifier) {
        BotonPastilla(
            texto = if (asignando) "Asignando…" else textoBoton,
            icono = FeatherIcons.Truck,
            onClick = {
                if (asignando) return@BotonPastilla
                onAbrir()
                menuAbierto = true
            },
            habilitado = !asignando,
            cargando = asignando,
            destacado = true
        )

        MenuOpcionesConClave(
            expanded = menuAbierto,
            onDismissRequest = { menuAbierto = false },
            opciones = opciones,
            seleccionado = "",
            onSeleccion = { clave ->
                menuAbierto = false
                if (clave != CLAVE_LEYENDO && clave != CLAVE_SIN_PROVEEDORES) {
                    proveedores.firstOrNull { it.id == clave }?.let(onElegir)
                }
            }
        )
    }
}
