package com.app.administradorfarmadon.autenticacion.registro.paso2_plan.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
 * Fila seleccionable de plan con estética Apple / Stripe 2026:
 * jerarquía tipográfica neutra con números tabulares, indicador circular único
 * de selección y cero botones compitiendo con la acción principal de la barra.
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
    val monedaPlan = CatalogoPaises.monedaDe(plan.paisIso)
    val precioTexto = if (plan.esGratuito) {
        "Gratis"
    } else {
        "${monedaPlan.second} ${"%.2f".format(plan.precioMensual)}"
    }
    val precioUnidad = if (plan.esGratuito) {
        "/ ${plan.diasGratis.coerceAtLeast(1)} días"
    } else {
        "/mes · ${monedaPlan.first}"
    }
    val esPopular = plan.nombre.contains("Pro", ignoreCase = true) ||
        plan.nombre.contains("Premium", ignoreCase = true)

    val escala by animateFloatAsState(
        targetValue = if (selected) 1.01f else 1f,
        animationSpec = AnimacionesM3E.fastSpatial(),
        label = "escalaPlan"
    )
    val grosorBorde by animateDpAsState(
        targetValue = if (selected) 1.5.dp else 1.dp,
        animationSpec = AnimacionesM3E.fastSpatial(),
        label = "bordePlan"
    )
    val colorBorde by animateColorAsState(
        targetValue = if (selected) EstiloApple.acento else EstiloApple.bordeTarjeta,
        animationSpec = AnimacionesM3E.fastEffects(),
        label = "colorBordePlan"
    )
    val colorFondo by animateColorAsState(
        targetValue = if (selected) {
            EstiloApple.acento.copy(alpha = 0.08f)
        } else {
            EstiloApple.fondoTarjeta
        },
        animationSpec = AnimacionesM3E.fastEffects(),
        label = "colorFondoPlan"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = escala
                scaleY = escala
            }
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = planSeleccionable && !cargando) { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = colorFondo,
        border = BorderStroke(grosorBorde, colorBorde)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = if (compacto) 14.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Indicador circular único de selección
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (selected) EstiloApple.acento else Color.Transparent)
                    .border(
                        width = if (selected) 0.dp else 1.5.dp,
                        color = if (selected) EstiloApple.acento else FDColors.TextTertiary.copy(alpha = 0.6f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Seleccionado",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            // Nombre y metadato breve
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = plan.nombre.replaceFirstChar { it.uppercase() },
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.2).sp
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (esPopular) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(EstiloApple.verde.copy(alpha = 0.14f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Popular",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = EstiloApple.verde,
                                maxLines = 1
                            )
                        }
                    }
                }

                val subtitulo = when {
                    !plan.esGratuito && plan.diasPrueba > 0 -> "Incluye ${plan.diasPrueba} días de prueba"
                    plan.descripcion.isNotBlank() && plan.descripcion.trim().length > 2 -> plan.descripcion.trim()
                    else -> "${plan.features.count { it.isNotBlank() }} módulos incluidos"
                }
                Text(
                    text = subtitulo,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Precio neutro con números tabulares (sin repetir azul)
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = precioTexto,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1
                )
                Text(
                    text = precioUnidad,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 11.5.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = FDColors.TextTertiary,
                    maxLines = 1
                )
            }
        }
    }
}
