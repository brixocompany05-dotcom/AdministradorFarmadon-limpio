package com.app.administradorfarmadon.inventario.editarproductosinventario.ui.componentes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.EditarProductoUiState

/**
 * Botón principal de "Guardar cambios" de la ficha en edición.
 *
 * Dueño único de la acción: lo usan el panel de resumen (tablet ancha) y la
 * barra inferior (tablet chica), siempre con el mismo texto y el mismo
 * comportamiento. Solo se habilita cuando hay cambios reales y la ficha está
 * completa.
 *
 * @param state Estado único de la pantalla de edición.
 * @param onSave Aviso al guardar.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun BotonGuardarProductoEditarApple(
    state: EditarProductoUiState,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isChanged = state.isAnyFieldChanged
    val listoParaGuardar = state.listoParaGuardar

    val botonTexto = when {
        !isChanged -> "Sin cambios pendientes"
        state.productoExistenteDuplicado != null -> "Código de barras duplicado"
        state.avisoCategoriaParecida != null -> "Guardar otra vez: crear categoría nueva"
        state.contenidoMenorQuePresentacion -> "Contenido menor a presentación (${state.maxPresentacionSecundaria})"
        !state.envaseYUnidadCombinan -> "Envase y unidad no combinan"
        listoParaGuardar -> "Guardar cambios"
        else -> "Completa los campos requeridos (*)"
    }

    Column(modifier = modifier) {
        BotonPastilla(
            texto = botonTexto,
            onClick = onSave,
            icono = if (listoParaGuardar) Icons.Filled.Check else Icons.Filled.Lock,
            principal = listoParaGuardar,
            habilitado = listoParaGuardar,
            modifier = Modifier
                .fillMaxWidth()
                .bounceClick()
        )
    }
}
