package com.app.administradorfarmadon.autenticacion.registro.contenedor.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.registro.contenedor.logica.RegistroFarmaciaUiState
import com.app.administradorfarmadon.autenticacion.registro.paso1_datos.ui.MiniMapaConfirmacion
import com.app.administradorfarmadon.autenticacion.registro.paso1_datos.ui.PasoDatosNegocioForm
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon

/** Paso 1: formulario + mapa lateral + continuar. La pantalla solo lo coloca. */
@Composable
fun SeccionPasoUnoRegistro(
    state: RegistroFarmaciaUiState,
    s: MedidaAdaptativa,
    scrollState: ScrollState,
    nestedScrollConnection: NestedScrollConnection,
    isProgrammaticScroll: MutableState<Boolean>,
    onFieldChanged: (String, String) -> Unit,
    onPaisSeleccionado: (String, String, String) -> Unit,
    onNextStep: () -> Unit,
    onMapClick: (String) -> Unit,
    onLocationManual: (Double, Double) -> Unit,
    onFocus: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .nestedScroll(nestedScrollConnection),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.esCorreccion) {
                    // Nota de contexto de la corrección: explica qué hacer arriba
                    // del formulario, no flotando como un título suelto.
                    Text(
                        text = "Modifica los campos señalados por la central para continuar con la aprobación.",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                }
                PasoDatosNegocioForm(
                    state = state.paso1,
                    esCorreccion = state.esCorreccion,
                    motivoRechazo = state.motivoRechazo,
                    camposACorregir = state.camposACorregir,
                    onFieldChanged = onFieldChanged,
                    onPaisSeleccionado = onPaisSeleccionado,
                    onNextStep = onNextStep,
                    s = s,
                    onMapClick = onMapClick,
                    onLocationManual = onLocationManual,
                    scrollState = scrollState,
                    isProgrammaticScroll = isProgrammaticScroll,
                    onFocus = onFocus
                )
            }
        }

        // Sin banda inferior: la acción principal vive en la barra de
        // navegación (texto azul, estilo iOS). Así el pie del formulario queda
        // libre y ningún control se superpone a los campos.
    }
}
