package com.app.administradorfarmadon.autenticacion.registro.paso2_plan.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.PlanSuscripcion
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaVidrioApple
import com.app.administradorfarmadon.organizacion.datos.CatalogoPaises
import java.util.Locale

/**
 * Tarjeta de plan con el aspecto de iOS 26: superficie de vidrio, reflejo de la
 * luz y una selección que **se anima** en vez de cambiar de golpe.
 *
 * Al elegir un plan: el borde de acento crece con muelle, la tarjeta se eleva
 * un pelo, el precio se tiñe de azul y un brillo diagonal la cruza una sola
 * vez. Nada de saltos.
 *
 * @param plan Plan real del catálogo.
 * @param selected true si es el plan elegido.
 * @param onClick Aviso al elegir este plan.
 * @param cargando true si hay un envío en curso.
 * @param esCorreccion true si el flujo es una corrección de expediente.
 * @param planSeleccionable false si este plan no se puede elegir ahora.
 * @param s Medidas adaptativas del tema.
 * @param modifier Modificador del contenedor.
 * @param compacto true en pantallas de poca altura.
 */
@Composable
fun PlanCard(
    plan: PlanSuscripcion,
    selected: Boolean,
    onClick: () -> Unit,
    cargando: Boolean,
    esCorreccion: Boolean,
    planSeleccionable: Boolean = true,
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier,
    compacto: Boolean = false
) {
    val priceFinal = plan.precioMensual
    val monedaPlan = CatalogoPaises.monedaDe(plan.paisIso)
    val precioTexto = if (plan.esGratuito) "Gratis" else "${monedaPlan.second} ${"%.2f".format(priceFinal)}"
    val precioUnidad = if (plan.esGratuito) {
        "/ ${plan.diasGratis.coerceAtLeast(1)} días"
    } else {
        "/mes · ${monedaPlan.first}"
    }
    val notaTrial = if (!plan.esGratuito && plan.diasPrueba > 0) {
        "Incluye ${plan.diasPrueba} días de prueba"
    } else {
        null
    }

    val esDestacado = plan.nombre.contains("Pro", ignoreCase = true) ||
        plan.nombre.contains("Premium", ignoreCase = true)

    // ── Animación de selección ──
    val grosorBorde by animateDpAsState(
        targetValue = if (selected) 2.dp else 0.5.dp,
        animationSpec = spring(
            stiffness = Spring.StiffnessMedium,
            dampingRatio = Spring.DampingRatioNoBouncy
        ),
        label = "grosorBordePlan"
    )
    val elevacion by animateDpAsState(
        targetValue = if (selected) 14.dp else if (esDestacado) 8.dp else 0.dp,
        animationSpec = spring(
            stiffness = Spring.StiffnessMedium,
            dampingRatio = Spring.DampingRatioNoBouncy
        ),
        label = "elevacionPlan"
    )
    val escala by animateFloatAsState(
        targetValue = if (selected) 1.02f else 1f,
        animationSpec = spring(
            stiffness = Spring.StiffnessMedium,
            dampingRatio = Spring.DampingRatioNoBouncy
        ),
        label = "escalaPlan"
    )
    val colorBorde by animateColorAsState(
        targetValue = when {
            selected -> EstiloApple.acento
            esDestacado -> EstiloApple.verde.copy(alpha = 0.55f)
            else -> FDColors.Border
        },
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "colorBordePlan"
    )
    val colorPrecio by animateColorAsState(
        targetValue = if (selected) EstiloApple.acento else FDColors.TextPrimary,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "colorPrecioPlan"
    )
    val colorSombra by animateColorAsState(
        targetValue = if (selected) {
            EstiloApple.acento.copy(alpha = 0.28f)
        } else {
            EstiloApple.sombraSuave
        },
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "colorSombraPlan"
    )

    // Brillo diagonal: cruza la tarjeta una sola vez al elegirla.
    val destello = remember { Animatable(0f) }
    LaunchedEffect(selected) {
        if (selected) {
            destello.snapTo(0f)
            destello.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing)
            )
        }
    }

    TarjetaVidrioApple(
        modifier = modifier
            .widthIn(min = 300.dp, max = 440.dp)
            .graphicsLayerScale(escala)
            .clickable(enabled = planSeleccionable) { onClick() },
        radio = EstiloApple.radioTarjeta,
        colorFondo = if (selected || esDestacado) {
            EstiloApple.fondoTarjeta
        } else {
            EstiloApple.fondoTarjeta.copy(alpha = 0.92f)
        },
        colorBorde = colorBorde,
        grosorBorde = grosorBorde,
        elevacion = elevacion,
        colorSombra = colorSombra
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            // Destello de la luz al seleccionar.
            if (destello.value > 0f && destello.value < 1f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .drawBehind {
                            val x = -size.width + destello.value * size.width * 2.4f
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.22f),
                                        Color.Transparent
                                    ),
                                    start = androidx.compose.ui.geometry.Offset(x, 0f),
                                    end = androidx.compose.ui.geometry.Offset(x + size.width * 0.5f, size.height)
                                )
                            )
                        }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Encabezado del plan
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = plan.nombre,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    AnimatedVisibility(
                        visible = selected,
                        enter = scaleIn(
                            initialScale = 0.7f,
                            animationSpec = spring(
                                stiffness = Spring.StiffnessMedium,
                                dampingRatio = Spring.DampingRatioNoBouncy
                            )
                        ) + fadeIn(tween(180, easing = FastOutSlowInEasing)),
                        exit = scaleOut(
                            targetScale = 0.7f,
                            animationSpec = tween(140)
                        ) + fadeOut(tween(140))
                    ) {
                        InsigniaCapsula(
                            texto = "Seleccionado",
                            color = EstiloApple.acento,
                            icono = Icons.Default.Check
                        )
                    }

                    if (!selected && esDestacado) {
                        InsigniaCapsula(
                            texto = "Popular",
                            color = EstiloApple.verde
                        )
                    }
                }

                if (plan.descripcion.isNotEmpty()) {
                    Text(
                        text = plan.descripcion,
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                }

                // Precio
                Column {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = precioTexto,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 34.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.8).sp
                            ),
                            color = colorPrecio
                        )
                        Text(
                            text = precioUnidad,
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextSecondary,
                            modifier = Modifier.padding(bottom = 6.dp, start = 6.dp)
                        )
                    }
                    if (notaTrial != null) {
                        InsigniaCapsula(
                            texto = notaTrial,
                            color = EstiloApple.acento,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }

                // Ventajas incluidas
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    plan.features
                        .map { it.trim() }
                        .filter { it.isNotEmpty() && it != plan.descripcion.trim() }
                        .forEach { feature ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .background(EstiloApple.verde.copy(alpha = 0.16f), RoundedCornerShape(50)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = EstiloApple.verde,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                Text(
                                    text = feature,
                                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                    color = FDColors.TextPrimary
                                )
                            }
                        }
                }

                Spacer(modifier = Modifier.height(4.dp))

                BotonPastilla(
                    texto = if (selected) "Plan seleccionado" else "Elegir este plan",
                    onClick = onClick,
                    principal = selected,
                    destacado = !selected,
                    habilitado = !cargando && planSeleccionable,
                    cargando = selected && cargando,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                )
            }
        }
    }
}

/**
 * Escala de la tarjeta al seleccionarse. Se separa del resto de modificadores
 * para que la animación de muelle no se mezcle con el layout.
 */
private fun Modifier.graphicsLayerScale(escala: Float): Modifier =
    this.then(
        Modifier.graphicsLayer {
            scaleX = escala
            scaleY = escala
        }
    )
