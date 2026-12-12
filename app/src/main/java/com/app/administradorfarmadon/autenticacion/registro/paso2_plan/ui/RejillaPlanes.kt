package com.app.administradorfarmadon.autenticacion.registro.paso2_plan.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.compartido.ui.AnimacionesM3E
import com.app.administradorfarmadon.base_datos.PlanSuscripcion
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.organizacion.datos.CatalogoPaises

/**
 * Selector de planes en layout Maestro-Detalle (Apple HIG + Stripe 2026):
 * - Izquierda: lista perezosa (`LazyColumn`) de planes escalable a 1, 3, 5 o más planes.
 * - Derecha: panel limpio con el resumen de precio y beneficios en dos columnas del plan activo.
 */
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
    if (cargandoLista) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(78.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(EstiloApple.fondoTarjeta.copy(alpha = 0.65f))
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1.05f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .background(EstiloApple.fondoTarjeta.copy(alpha = 0.55f))
            )
        }
        return
    }

    val planEnDetalle = planes.firstOrNull { it.id == planSeleccionadoId } ?: planes.firstOrNull()
    val haySeleccion = !planSeleccionadoId.isNullOrBlank()

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // ── Izquierda: Lista perezosa de todos los planes disponibles ──
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            items(items = planes, key = { it.id }) { plan ->
                val esElegido = planSeleccionadoId == plan.id
                val atenuado = if (haySeleccion && !esElegido) 0.72f else 1f
                PlanCard(
                    plan = plan,
                    selected = esElegido,
                    onClick = { if (puedeElegir) onPlanSelected(plan) },
                    cargando = cargandoEnvio,
                    esCorreccion = esCorreccion,
                    planSeleccionable = puedeElegir,
                    s = s,
                    compacto = compacto,
                    modifier = Modifier.alpha(atenuado)
                )
            }
        }

        // ── Derecha: Detalle limpio del plan ──
        if (planEnDetalle != null) {
            PanelDetallePlan(
                plan = planEnDetalle,
                seleccionado = planSeleccionadoId == planEnDetalle.id,
                modifier = Modifier
                    .weight(1.05f)
                    .fillMaxHeight()
            )
        }
    }
}

/**
 * Panel derecho de detalle del plan: muestra el precio tabular y sus funcionalidades
 * en dos columnas compactas para evitar tarjetas altas o scroll innecesario.
 */
@Composable
private fun PanelDetallePlan(
    plan: PlanSuscripcion,
    seleccionado: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta)
    ) {
        AnimatedContent(
            targetState = plan,
            transitionSpec = {
                fadeIn(AnimacionesM3E.defaultEffects())
                    .togetherWith(fadeOut(AnimacionesM3E.fastEffects()))
            },
            label = "detallePlanTransition"
        ) { planActual ->
            val moneda = CatalogoPaises.monedaDe(planActual.paisIso)
            val precioTexto = if (planActual.esGratuito) {
                "Gratis"
            } else {
                "${moneda.second} ${"%.2f".format(planActual.precioMensual)}"
            }
            val precioUnidad = if (planActual.esGratuito) {
                "/ ${planActual.diasGratis.coerceAtLeast(1)} días"
            } else {
                "/mes · ${moneda.first}"
            }
            val caracteristicas = planActual.features
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != planActual.descripcion.trim() }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (seleccionado) "PLAN SELECCIONADO" else "VISTA PREVIA DEL PLAN",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.1.sp
                        ),
                        color = if (seleccionado) EstiloApple.acento else FDColors.TextTertiary
                    )
                    if (!planActual.esGratuito && planActual.diasPrueba > 0) {
                        Text(
                            text = "${planActual.diasPrueba} días de prueba",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = EstiloApple.verde
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = planActual.nombre.replaceFirstChar { it.uppercase() },
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (planActual.descripcion.isNotBlank() && planActual.descripcion.trim().length > 2) {
                        Text(
                            text = planActual.descripcion.trim(),
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.5.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = precioTexto,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.8).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        text = precioUnidad,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FDColors.TextSecondary,
                        modifier = Modifier.padding(start = 6.dp, bottom = 6.dp)
                    )
                }

                HorizontalDivider(thickness = 1.dp, color = EstiloApple.separador)

                Text(
                    text = "QUÉ INCLUYE",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.1.sp
                    ),
                    color = FDColors.TextTertiary
                )

                // Dos columnas compactas de beneficios incluidos
                val pares = caracteristicas.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    pares.forEach { fila ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            fila.forEach { item ->
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = EstiloApple.verde,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = item,
                                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.5.sp),
                                        color = FDColors.TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (fila.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}
