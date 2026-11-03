package com.app.administradorfarmadon.configuracion.pos.ui.componentes

import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigUiState
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigViewModel
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoEtiquetaApple

/**
 * Sección para configurar plazo de validez para aceptar devoluciones en mostrador.
 */
@Composable
fun SeccionDevoluciones(
    state: PosConfigUiState,
    viewModel: PosConfigViewModel
) {
    TarjetaContenedorSeccion(
        icono = Icons.AutoMirrored.Filled.AssignmentReturn,
        titulo = "Devoluciones",
        descripcion = "Plazo permitido para realizar devoluciones o cambios tras la compra."
    ) {
        CampoEtiquetaApple(
            valor = state.plazoDevolucionDiasStr,
            onValorCambio = { viewModel.onPlazoDevolucionDiasChange(it) },
            etiqueta = "Plazo para aceptar devoluciones (días)",
            placeholder = "0",
            teclado = KeyboardType.Number,
            modifier = Modifier.width(320.dp),
            textoAyuda = "0 = sin límite · Ej.: 7 acepta solo los últimos 7 días"
        )
    }
}
