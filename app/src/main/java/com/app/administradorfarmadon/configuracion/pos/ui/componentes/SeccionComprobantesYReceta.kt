package com.app.administradorfarmadon.configuracion.pos.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import compose.icons.FeatherIcons
import compose.icons.feathericons.FileText
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigUiState
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigViewModel
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoEtiquetaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Opciones prácticas de tickets, gaveta y confirmación de receta médica.
 * La exigencia de DNI/RUC por monto legal opera automáticamente según la ley.
 */
@Composable
fun SeccionComprobantesYReceta(
    state: PosConfigUiState,
    viewModel: PosConfigViewModel
) {
    val copiasActual = (state.copiasTicketStr.toIntOrNull() ?: 1).coerceIn(1, 5)
    val controllerViora = LocalVioraKeyboardController.current
    val focusManager = LocalFocusManager.current

    TarjetaContenedorSeccion(
        icono = FeatherIcons.FileText,
        titulo = "Tickets y recetas",
        descripcion = "Cómo salen los comprobantes y cuándo pedir receta en mostrador."
    ) {
        CapsulaStepperPos(
            etiqueta = "Copias al imprimir una venta",
            subtitulo = "Por defecto basta 1 copia para el cliente",
            valorTexto = if (copiasActual == 1) "1 copia" else "$copiasActual copias",
            puedeRestar = copiasActual > 1,
            puedeSumar = copiasActual < 5,
            onRestar = { viewModel.ajustarCopiasTicket(-1) },
            onSumar = { viewModel.ajustarCopiasTicket(+1) }
        )

        TarjetaSwitchInteractiva(
            titulo = "Abrir cajón de dinero al cobrar en efectivo",
            descripcion = "Se abre automático solo cuando entra efectivo real.",
            checked = state.abrirCajonConEfectivo,
            onCheckedChange = { viewModel.onAbrirCajonConEfectivoChange(it) }
        )

        TarjetaSwitchInteractiva(
            titulo = "Pedir confirmación en productos con receta",
            descripcion = "Avisa en caja antes de cobrar medicamentos controlados.",
            checked = state.exigirConfirmacionReceta,
            onCheckedChange = { viewModel.onExigirConfirmacionRecetaChange(it) }
        )

        CampoEtiquetaApple(
            valor = state.pieTicket,
            onValorCambio = { viewModel.onPieTicketChange(it) },
            etiqueta = "Mensaje al final del ticket",
            placeholder = "Gracias por su compra",
            accionTeclado = ImeAction.Done,
            alListo = {
                controllerViora?.cerrar()
                focusManager.clearFocus(force = true)
            },
            mostrarLimpiar = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.VerifiedUser,
                contentDescription = null,
                tint = EstiloApple.acento,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "DNI o RUC obligatorio por ley: Automático (se pide en ventas desde el monto legal, ej. S/ 700 en Perú).",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                color = FDColors.TextSecondary
            )
        }
    }
}
