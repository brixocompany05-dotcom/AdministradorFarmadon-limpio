package com.app.administradorfarmadon.configuracion.plan.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.plan.datos.PlanFacturacionInfo
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina

/**
 * Capacidades y cobertura del plan, con el aspecto de iOS.
 *
 * Tarjeta blanca con borde de pelo: la tarifa pactada y el cupo de locales en
 * dos cajas grises, y las herramientas incluidas en cápsulas.
 *
 * @param planInfo Información real del plan.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun PlanCapacidadesCard(
    planInfo: PlanFacturacionInfo,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconoAjusteApple(
                    icono = Icons.Default.Diamond,
                    color = EstiloApple.purpura
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Capacidades y cobertura",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Tarifa pactada y cupo de locales habilitados",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            LineaFina()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 84.dp)
                        .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Tarifa comercial",
                        style = EstiloApple.tituloGrupo.copy(fontSize = 10.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (planInfo.precioProximaRenovacion != null &&
                        planInfo.precioProximaRenovacion > 0.0 &&
                        planInfo.precioProximaRenovacion != planInfo.precioMensual
                    ) {
                        Text(
                            text = "Próx. ${planInfo.monedaSimbolo} ${"%.2f".format(planInfo.precioProximaRenovacion)}",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = "${planInfo.monedaSimbolo} ${"%.2f".format(planInfo.precioMensual)} / ${planInfo.periodo}",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 84.dp)
                        .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Cupo de locales",
                        style = EstiloApple.tituloGrupo.copy(fontSize = 10.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (planInfo.sucursalesActivas >= planInfo.maxSucursales && planInfo.sucursalesActivas > 0) {
                        Text(
                            text = "Cupo cubierto",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = "${planInfo.sucursalesActivas} de ${planInfo.maxSucursales} ${if (planInfo.maxSucursales == 1) "sede" else "sedes"}",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false
                    )
                }
            }

            if (planInfo.features.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Herramientas incluidas",
                        style = EstiloApple.tituloGrupo
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        planInfo.features.forEach { feature ->
                            Row(
                                modifier = Modifier
                                    .background(EstiloApple.fondoPista, RoundedCornerShape(50))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = EstiloApple.verde,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = feature.uppercase(),
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = FDColors.TextPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
