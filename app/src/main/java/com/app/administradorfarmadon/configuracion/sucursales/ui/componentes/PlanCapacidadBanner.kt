package com.app.administradorfarmadon.configuracion.sucursales.ui.componentes

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Banner de cupo del plan con el aspecto de iOS.
 *
 * Es una caja gris "inset" dentro de la tarjeta: el plan a la izquierda, la
 * cuenta de sedes a la derecha y una barra fina que muestra lo ocupado.
 * Cuando BRIXO no configuró el tope, se dice la verdad: no se inventa un
 * número ni se dibuja una barra engañosa.
 *
 * @param planNombre Nombre del plan contratado.
 * @param sedesOcupadas Cuántas sedes existen y ocupan cupo (incluye mantenimiento).
 * @param maxSucursales Cupo máximo del plan.
 * @param porcentaje Fracción del cupo ocupada (0f..1f).
 * @param puedeCrearMas true si todavía hay lugar para otra sede.
 * @param limiteNoConfigurado true si el plan no tiene tope configurado.
 * @param modifier Modificador del contenedor.
 * @param s Medidas adaptativas del tema.
 */
@Composable
fun PlanCapacidadBanner(
    planNombre: String,
    sedesOcupadas: Int,
    maxSucursales: Int,
    porcentaje: Float,
    puedeCrearMas: Boolean,
    limiteNoConfigurado: Boolean = false,
    planPermiteMultiSede: Boolean = true,
    modifier: Modifier = Modifier,
    s: MedidaAdaptativa = com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa()
) {
    val progreso by animateFloatAsState(
        targetValue = porcentaje.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 220),
        label = "capacidadProgress"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = EstiloApple.fondoPista
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Plan contratado",
                        style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = planNombre.ifBlank { "Plan Estándar" },
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                if (limiteNoConfigurado) {
                    // Cero cupo falso: se dice la verdad de lo que existe.
                    Text(
                        text = "Sin límite configurado",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = EstiloApple.ambar,
                        maxLines = 1
                    )
                } else if (!planPermiteMultiSede && maxSucursales <= 1 && sedesOcupadas <= 1) {
                    Text(
                        text = "1 sede incluida",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextSecondary,
                        maxLines = 1
                    )
                } else {
                    Text(
                        text = "$sedesOcupadas / $maxSucursales",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1
                    )
                }
            }

            if (!limiteNoConfigurado && (planPermiteMultiSede || maxSucursales > 1 || sedesOcupadas > 1)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(EstiloApple.separador)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progreso)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (puedeCrearMas) EstiloApple.acento else EstiloApple.ambar
                            )
                    )
                }
            }
        }
    }
}
