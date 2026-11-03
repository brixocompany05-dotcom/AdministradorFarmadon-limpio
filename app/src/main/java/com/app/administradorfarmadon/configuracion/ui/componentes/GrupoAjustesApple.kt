package com.app.administradorfarmadon.configuracion.ui.componentes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.app.administradorfarmadon.inventario.compartido.ui.apple.NotaGrupo
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaGrupo
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TituloGrupo

/**
 * Grupo de accesos con el aspecto de Ajustes de iOS: título en mayúsculas
 * grises, tarjeta blanca con borde de pelo donde viven las filas y, si hace
 * falta, una nota al pie que explica la regla sin gritar.
 *
 * @param titulo Nombre del grupo (se muestra en mayúsculas, como en iOS).
 * @param nota Explicación corta bajo la tarjeta (opcional).
 * @param contenido Filas del grupo.
 */
@Composable
fun GrupoAjustesApple(
    titulo: String,
    nota: String? = null,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        TituloGrupo(titulo)
        TarjetaGrupo(contenido)
        if (!nota.isNullOrBlank()) {
            NotaGrupo(nota)
        }
    }
}
