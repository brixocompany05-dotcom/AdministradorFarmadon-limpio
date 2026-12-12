package com.app.administradorfarmadon.navegacion.sidebar.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa

/**
 * Cabecera del menú lateral, con la marca y la sede activa.
 *
 * El estilo es el de iOS: un **monograma** redondeado con la inicial de la
 * farmacia y el nombre al lado, sin mayúsculas forzadas ni serifas, con
 * jerarquía limpia y aire entre los bloques. Al contraer el panel el
 * monograma **viaja hasta el centro** en vez de saltar de sitio, y el nombre
 * se desvanee.
 *
 * @param nombreFarmacia Nombre de la farmacia (esqueleto si está cargando o vacío).
 * @param sucursalNombre Sede visible en la tarjeta informativa.
 * @param sucursalIdActual Código de la sede actual (para marcar la activa).
 * @param isLoading Si aún está cargando la información (muestra esqueletos visuales).
 * @param esItinerante Si la persona rota entre sedes (habilita el selector de sede).
 * @param planPermiteMultiSede Si el plan activo permite más de una sede.
 * @param sucursales Sedes para el selector de cabecera.
 * @param isCollapsed Si el menú está contraído (solo iconos).
 * @param onCambiarSucursal Avisa la sede elegida (código, nombre).
 * @param modifier Modificador externo opcional.
 */
@Composable
fun SidebarHeader(
    nombreFarmacia: String,
    sucursalNombre: String,
    sucursalIdActual: String = "",
    isLoading: Boolean = false,
    esItinerante: Boolean = false,
    planPermiteMultiSede: Boolean = true,
    sucursales: List<Sucursal> = emptyList(),
    isCollapsed: Boolean = false,
    collapseProgress: Float = if (isCollapsed) 1f else 0f,
    collapseProgressState: androidx.compose.runtime.State<Float>? = null,
    onCambiarSucursal: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()

    val sedesParaSelector = remember(sucursales) {
        sucursales.sortedWith(
            compareByDescending<Sucursal> { it.esPrincipal }
                .thenBy { it.nombre.trim().lowercase() }
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = if (isCollapsed) 0.dp else (SidebarMetrics.insetPastilla + s.sm),
                end = if (isCollapsed) 0.dp else (SidebarMetrics.insetPastilla + s.xs),
                top = s.lg,
                bottom = s.md
            ),
        horizontalAlignment = if (isCollapsed) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(s.sm * 1.25f)
    ) {
        // ── Nombre de la farmacia ──
        // Sin avatar ni monograma: solo el nombre, como pidió la persona.
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = if (isCollapsed) Alignment.CenterHorizontally else Alignment.Start
        ) {
            if (isLoading || nombreFarmacia.isBlank()) {
                val infiniteTransition = rememberInfiniteTransition(label = "header_skeleton")
                val alphaEsqueleto by infiniteTransition.animateFloat(
                    initialValue = 0.3f,
                    targetValue = 0.6f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1000, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "alpha"
                )
                Box(
                    modifier = Modifier
                        .width((132f * s.scaleFactor).dp)
                        .height(s.md + s.sm)
                        .clip(RoundedCornerShape(s.xs))
                        .background(SidebarTheme.Border.copy(alpha = alphaEsqueleto))
                )
            } else {
                Text(
                    text = nombreFarmacia,
                    style = FDType.Heading2.copy(
                        color = SidebarTheme.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.5.sp,
                        lineHeight = 19.sp
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.graphicsLayer {
                        val p = (collapseProgressState?.value ?: collapseProgress).coerceIn(0f, 1f)
                        alpha = (1f - p * 1.7f).coerceIn(0f, 1f)
                        translationX = (-10).dp.toPx() * p
                    }
                )
            }
        }

        // ── Sede activa ──
        AnimatedVisibility(
            visible = !isCollapsed,
            enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                    expandVertically(tween(240, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(140)) + shrinkVertically(tween(160))
        ) {
            if (sucursalNombre.isNotBlank()) {
                // Una sola pieza para la sede: con varias, abre la lista de iOS
                // (principal distinguida y el resto numerado); con una sola,
                // solo muestra el dato, sin chevron ni caja gris.
                SelectorSedeApple(
                    sedes = sedesParaSelector,
                    sedeActualId = sucursalIdActual,
                    sedeActualNombre = sucursalNombre,
                    puedeCambiar = esItinerante &&
                        com.app.administradorfarmadon.compartido.logica.PuertaMultisede.hayOtrasSedesOperativas(
                            planPermiteMultiSede = planPermiteMultiSede,
                            cantidadSedesActivas = sedesParaSelector.count { it.activa }
                        ),
                    onSeleccionar = { sede -> onCambiarSucursal(sede.id, sede.nombre) }
                )
            }
        }
    }
}

