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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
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
 * @param onToggleCollapse Avisa que se tocó el monograma para expandir el panel.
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
    onToggleCollapse: () -> Unit = {},
    onCambiarSucursal: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()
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

    val sedesActivas = remember(sucursales) { sucursales.filter { it.activa } }

    val tamanoMonograma = 36.dp
    val anchoCompacto = SidebarMetrics.anchoCompacto(s.scaleFactor)

    // El monograma se desliza hasta el centro: el panel se pliega y la marca
    // viaja con él, sin saltos.
    val desplazamientoMonograma by animateDpAsState(
        targetValue = if (isCollapsed) {
            (anchoCompacto - SidebarMetrics.insetPastilla * 2 - tamanoMonograma) / 2f
        } else {
            0.dp
        },
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "header_monograma_x"
    )

    val nombreAlpha by animateFloatAsState(
        targetValue = if (isCollapsed) 0f else 1f,
        animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
        label = "header_nombre_alpha"
    )

    val nombreDesplazamiento by animateDpAsState(
        targetValue = if (isCollapsed) (-12).dp else 0.dp,
        animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
        label = "header_nombre_x"
    )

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
        // ── Marca ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (isCollapsed) Arrangement.Center else Arrangement.Start
        ) {
            MonogramaFarmacia(
                inicial = nombreFarmacia.take(1).uppercase().ifBlank { "F" },
                tamano = tamanoMonograma,
                desplazamiento = 0.dp,
                onClick = if (isCollapsed) onToggleCollapse else null
            )

            Spacer(modifier = Modifier.width(s.sm * 1.5f))

            Column(modifier = Modifier.weight(1f)) {
                if (isLoading || nombreFarmacia.isBlank()) {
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
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.5.sp,
                            lineHeight = 19.sp
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .offset(x = nombreDesplazamiento)
                            .graphicsLayer { this.alpha = nombreAlpha }
                    )
                }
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
                    sedes = sedesActivas,
                    sedeActualId = sucursalIdActual,
                    sedeActualNombre = sucursalNombre,
                    puedeCambiar = esItinerante && planPermiteMultiSede && sedesActivas.size > 1,
                    onSeleccionar = { sede -> onCambiarSucursal(sede.id, sede.nombre) }
                )
            }
        }
    }
}

/**
 * Monograma de la farmacia: la inicial en una placa redondeada.
 *
 * @param inicial Letra mostrada.
 * @param tamano Lado de la placa.
 * @param desplazamiento Cuánto se separa del borde (para centrarlo al plregar).
 * @param onClick Acción al tocarlo (solo tiene sentido contraído).
 */
@Composable
private fun MonogramaFarmacia(
    inicial: String,
    tamano: androidx.compose.ui.unit.Dp,
    desplazamiento: androidx.compose.ui.unit.Dp,
    onClick: (() -> Unit)? = null
) {
    val forma = RoundedCornerShape(11.dp)
    Box(
        modifier = Modifier
            .offset(x = desplazamiento)
            .size(tamano)
            .clip(forma)
            .background(SidebarTheme.RellenoTenue)
            .focusProperties { canFocus = false }
            .then(
                if (onClick != null) {
                    Modifier.clickable { onClick() }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = inicial,
            style = FDType.Heading2.copy(
                color = SidebarTheme.acento,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        )
    }
}
