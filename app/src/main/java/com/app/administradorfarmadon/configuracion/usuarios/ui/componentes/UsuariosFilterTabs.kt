package com.app.administradorfarmadon.configuracion.usuarios.ui.componentes

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.configuracion.usuarios.datos.RolFarmacia
import com.app.administradorfarmadon.configuracion.usuarios.datos.UsuarioFarmacia
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PillSeleccion

/**
 * Filtro por rol con el aspecto de iOS: píldoras totalmente redondeadas que
 * se deslizan en horizontal si no caben.
 *
 * La fila es estable: las pestañas nunca se intercambian entre sí. "Dadas de
 * baja" es una hermana al final, no un modo que reemplace a las demás.
 *
 * @param selectedRol Rol elegido; null significa "todos".
 * @param roles Roles disponibles en la farmacia.
 * @param usuarios Colaboradores de la farmacia.
 * @param onRolSelected Aviso al elegir un rol (null = todos).
 * @param verDadasDeBaja true si se está viendo el listado de bajas.
 * @param totalDadasDeBaja Cuántos colaboradores están dados de baja.
 * @param onToggleDadasDeBaja Aviso al alternar el listado de bajas.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun UsuariosFilterTabs(
    selectedRol: String?,
    roles: List<RolFarmacia>,
    usuarios: List<UsuarioFarmacia>,
    onRolSelected: (String?) -> Unit,
    verDadasDeBaja: Boolean = false,
    totalDadasDeBaja: Int = 0,
    onToggleDadasDeBaja: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val listaActivos = usuarios.filter { !it.dadoDeBaja }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PillSeleccion(
            etiqueta = "Todos",
            conteo = listaActivos.size,
            seleccionado = !verDadasDeBaja && selectedRol == null,
            onClick = {
                // setFiltroRol ya apaga verDadasDeBaja sin cerrar el panel
                onRolSelected(null)
            }
        )

        roles.forEach { rol ->
            val isSelected = !verDadasDeBaja && selectedRol == rol.nombre
            val count = listaActivos.count {
                it.rolNombre.equals(rol.nombre, ignoreCase = true) || it.rolId == rol.id
            }
            PillSeleccion(
                etiqueta = rol.nombre,
                conteo = count,
                seleccionado = isSelected,
                onClick = {
                    // Solo filtra: no se toca verDadasDeBaja ni se cierra el panel
                    onRolSelected(rol.nombre)
                }
            )
        }

        PillSeleccion(
            etiqueta = "Dados de baja",
            conteo = totalDadasDeBaja,
            seleccionado = verDadasDeBaja,
            onClick = onToggleDadasDeBaja
        )
    }
}
