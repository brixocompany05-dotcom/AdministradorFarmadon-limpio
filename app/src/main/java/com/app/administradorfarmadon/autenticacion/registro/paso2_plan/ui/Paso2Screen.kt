package com.app.administradorfarmadon.autenticacion.registro.paso2_plan.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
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
    resumenRuc: String,
    paisNombre: String = "",
    s: MedidaAdaptativa
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Sin título suelto: el título grande vive en la barra de navegación.

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val alturaDisponible = maxHeight
            val compacto = alturaDisponible < 700.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 6.dp),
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

                val mostrarVacio = state.errorPlanes == null &&
                    !state.cargandoPlanes &&
                    state.planesDisponibles.isEmpty()

                val errorPlanes = state.errorPlanes
                when {
                    errorPlanes != null -> {
                        ErrorLecturaCatalogo(mensaje = errorPlanes, onReintentar = onRetryCargaPlanes, s = s)
                    }
                    mostrarVacio -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = alturaDisponible * 0.85f),
                            contentAlignment = Alignment.Center
                        ) {
                            CatalogoVacio(
                                paisNombre = paisNombre,
                                s = s
                            )
                        }
                    }
                    // LECTURA SANA: skeletons mientras carga, lista maestro-detalle cuando llegan.
                    else -> {
                        val planEnCampos = camposACorregir.any { it == "planId" || it == "plan" }
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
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
                }
            }
        }

        // Sin banda inferior: la acción principal vive en la barra de
        // navegación (texto azul, estilo iOS) y el plan elegido con su
        // precio se ve en su propia tarjeta.
    }
}



