package com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaGrupo
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TituloGrupo
import com.app.administradorfarmadon.navegacion.sidebar.datos.SidebarPrefs
import compose.icons.FeatherIcons
import compose.icons.feathericons.Sidebar

/**
 * Sección de preferencias de interfaz y navegación de la terminal (R5, R25).
 *
 * Responsabilidad exclusiva: Permitir al usuario configurar si desea que el menú lateral
 * inicie contraído o expandido, sincronizando de forma atómica y reactiva con [SidebarPrefs].
 */
@Composable
fun SeccionInterfazTerminal(modifier: Modifier = Modifier) {
    val isCollapsed by SidebarPrefs.isCollapsedFlow.collectAsState()

    Column(modifier = modifier) {
        TituloGrupo("Interfaz y navegación")

        TarjetaGrupo {
            FilaInterruptorPreferencia(
                titulo = "Menú lateral contraído",
                descripcion = "Mantiene el menú lateral en modo compacto (solo iconos) al iniciar la aplicación",
                icono = FeatherIcons.Sidebar,
                colorIcono = EstiloApple.textoSecundario,
                checked = isCollapsed,
                onCheckedChange = { SidebarPrefs.isCollapsed = it }
            )
        }
    }
}
