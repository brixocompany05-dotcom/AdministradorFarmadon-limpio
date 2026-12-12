package com.app.administradorfarmadon.configuracion.usuarios.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.usuarios.datos.RolFarmacia
import com.app.administradorfarmadon.configuracion.usuarios.datos.UsuarioFarmacia
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.MenuOpcionesConClave

/**
 * Filtro compacto del directorio de personal.
 *
 * En vez de una fila de píldoras que ocupa media pantalla, muestra una sola
 * línea con el filtro vigente y abre un menú estilo iOS con los roles y las
 * fichas dadas de baja. La persona ve el estado de un vistazo y cambia con un
 * toque, sin perder espacio del directorio.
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
    var menuExpandido by remember { mutableStateOf(false) }
    val listaActivos = usuarios.filter { !it.dadoDeBaja }

    val etiquetaActual = when {
        verDadasDeBaja -> "Dados de baja"
        selectedRol != null -> selectedRol
        else -> "Todos"
    }

    val opciones = buildList {
        add("" to "Todos (${listaActivos.size})")
        roles.forEach { rol ->
            val conteo = listaActivos.count {
                it.rolNombre.equals(rol.nombre, ignoreCase = true) || it.rolId == rol.id
            }
            add(rol.id to "${rol.nombre} ($conteo)")
        }
        add("__bajas__" to "Dados de baja ($totalDadasDeBaja)")
    }

    val seleccionado = when {
        verDadasDeBaja -> "__bajas__"
        selectedRol == null -> ""
        else -> roles.firstOrNull { it.nombre.equals(selectedRol, ignoreCase = true) }?.id ?: ""
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(EstiloApple.fondoPista)
                .clickable { menuExpandido = true }
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Mostrar: $etiquetaActual",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Cambiar",
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = EstiloApple.acento
            )
        }

        MenuOpcionesConClave(
            expanded = menuExpandido,
            onDismissRequest = { menuExpandido = false },
            opciones = opciones,
            seleccionado = seleccionado,
            onSeleccion = { clave ->
                menuExpandido = false
                when (clave) {
                    "__bajas__" -> if (!verDadasDeBaja) onToggleDadasDeBaja()
                    "" -> onRolSelected(null)
                    else -> {
                        val rol = roles.firstOrNull { it.id == clave }
                        if (rol != null) onRolSelected(rol.nombre)
                    }
                }
            }
        )
    }
}
