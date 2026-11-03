package com.app.administradorfarmadon.autenticacion.registro.paso2_plan.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.base_datos.PlanSuscripcion
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import kotlinx.coroutines.delay

/** LECTURA SANA: skeletons mientras carga, tarjetas cuando llegan. */
@Composable
fun RejillaPlanes(
    planes: List<PlanSuscripcion>,
    planSeleccionadoId: String?,
    cargandoLista: Boolean,
    cargandoEnvio: Boolean,
    esCorreccion: Boolean,
    puedeElegir: Boolean,
    compacto: Boolean,
    onPlanSelected: (PlanSuscripcion) -> Unit,
    s: MedidaAdaptativa
) {
    val planesMostrados = planes.take(3)
    val maxCardsWidth = if (planesMostrados.size == 1) 400.dp else 900.dp
    val haySeleccion = !planSeleccionadoId.isNullOrBlank()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = maxCardsWidth),
        horizontalArrangement = Arrangement.Center,
    ) {
        if (cargandoLista) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(if (compacto) 200.dp else 240.dp)
                        .padding(horizontal = s.gapSmall)
                        .clip(RoundedCornerShape(EstiloApple.radioTarjeta))
                        .background(EstiloApple.fondoTarjeta.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = EstiloApple.acento, strokeWidth = 2.dp)
                }
            }
        } else {
            planesMostrados.forEachIndexed { index, plan ->
                val visible = remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    delay(index * 120L)
                    visible.value = true
                }

                val esElegido = planSeleccionadoId == plan.id
                // Los planes que no son el elegido se atenúan: el elegido
                // queda en primer plano, sin que nadie desaparezca de la vista.
                val atenuado by animateFloatAsState(
                    targetValue = if (haySeleccion && !esElegido) 0.45f else 1f,
                    animationSpec = tween(200, easing = FastOutSlowInEasing),
                    label = "atenuadoPlan"
                )

                AnimatedVisibility(
                    visible = visible.value,
                    enter = slideInVertically { 20 } + fadeIn(
                        animationSpec = tween(260, easing = FastOutSlowInEasing)
                    ),
                    modifier = if (planesMostrados.size > 1) {
                        Modifier.weight(1f).padding(horizontal = s.gapSmall)
                    } else {
                        Modifier.widthIn(max = 400.dp)
                    }
                ) {
                    PlanCard(
                        plan = plan,
                        selected = esElegido,
                        onClick = {
                            if (puedeElegir) onPlanSelected(plan)
                        },
                        cargando = cargandoEnvio,
                        esCorreccion = esCorreccion,
                        planSeleccionable = puedeElegir,
                        s = s,
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(atenuado),
                        compacto = compacto
                    )
                }
            }
        }
    }
}
