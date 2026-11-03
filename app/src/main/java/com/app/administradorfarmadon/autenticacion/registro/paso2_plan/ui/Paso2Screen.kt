package com.app.administradorfarmadon.autenticacion.registro.paso2_plan.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.PlanSuscripcion
import com.app.administradorfarmadon.autenticacion.registro.paso2_plan.datos.Paso2UiState
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon

@Composable
fun PasoSeleccionPlan(
    state: Paso2UiState,
    esCorreccion: Boolean,
    sugerirCambioPlan: Boolean,
    accionSugerida: String?,
    camposACorregir: List<String> = emptyList(),
    onPlanSelected: (PlanSuscripcion) -> Unit,
    onNextStep: () -> Unit,
    onRetryCargaPlanes: () -> Unit,
    onBackClick: () -> Unit,
    cargando: Boolean,
    resumenNombre: String,
    resumenRuc: String,
    resumenEmail: String,
    paisNombre: String = "",
    s: MedidaAdaptativa
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Sin título suelto: el título grande vive en la barra de navegación.

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val alturaDisponible = maxHeight
            val compacto = alturaDisponible < 700.dp
            val scrollState = rememberScrollState()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.Top,
                horizontalAlignment = Alignment.Start
            ) {
                val avisoTexto = state.aviso
                if (avisoTexto != null) {
                    BannerAvisoPlan(
                        avisoTexto = avisoTexto,
                        resumenRuc = resumenRuc,
                        planSeleccionadoId = state.planSeleccionado?.id,
                        onCorregir = onBackClick,
                        s = s
                    )
                }

                val pideCambioPlan = camposACorregir.any { it == "planId" || it == "plan" }
                if (esCorreccion && (pideCambioPlan || sugerirCambioPlan || accionSugerida == "cambiar_plan")) {
                    BannerSugerenciaCambioPlan(s)
                }

                ResumenPaso1(resumenNombre, resumenRuc, resumenEmail, s)

                Spacer(modifier = Modifier.height(s.gapXXLarge))

                val errorPlanes = state.errorPlanes
                when {
                    errorPlanes != null -> {
                        ErrorLecturaCatalogo(mensaje = errorPlanes, onReintentar = onRetryCargaPlanes, s = s)
                    }
                    !state.cargandoPlanes && state.planesDisponibles.isEmpty() -> {
                        CatalogoVacio(paisNombre = paisNombre, s = s)
                    }
                    // LECTURA SANA: skeletons mientras carga, tarjetas cuando llegan.
                    else -> {
                        val planEnCampos = camposACorregir.any { it == "planId" || it == "plan" }
                        RejillaPlanes(
                            planes = state.planesDisponibles,
                            planSeleccionadoId = state.planSeleccionado?.id,
                            cargandoLista = state.cargandoPlanes,
                            cargandoEnvio = cargando,
                            esCorreccion = esCorreccion,
                            puedeElegir = !esCorreccion || planEnCampos,
                            compacto = compacto,
                            onPlanSelected = onPlanSelected,
                            s = s
                        )
                    }
                }
                Spacer(modifier = Modifier.height(140.dp))
            }
        }

        // Sin banda inferior: la acción principal vive en la barra de
        // navegación (texto azul, estilo iOS) y el plan elegido con su
        // precio se ve en su propia tarjeta.
    }
}



