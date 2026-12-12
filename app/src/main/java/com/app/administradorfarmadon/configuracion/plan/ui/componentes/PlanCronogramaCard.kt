package com.app.administradorfarmadon.configuracion.plan.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.plan.datos.PlanFacturacionInfo
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.Calendar
import compose.icons.feathericons.Clock
import compose.icons.feathericons.Gift
import compose.icons.feathericons.Layers
import compose.icons.feathericons.Play

/**
 * Tarjeta Héroe luminosa estilo Apple/Stripe para la suscripción activa,
 * acompañada de las métricas de vigencia sin marcos dobles ni ruido visual.
 */
@Composable
fun PlanCronogramaCard(
    planInfo: PlanFacturacionInfo,
    onExplorarPlanes: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val badgeTexto = when {
        planInfo.estadoSuscripcion == "sin_suscripcion" -> "Sin suscripción"
        planInfo.estadoSuscripcion == "pausado" -> "En pausa comercial"
        planInfo.estadoSuscripcion == "suspendido" -> "Suspendido"
        planInfo.estadoSuscripcion == "vencida" -> "Vencida"
        planInfo.estadoSuscripcion == "por_vencer" -> "Por vencer"
        planInfo.tieneBeneficioCortesia -> "Cortesía (+${planInfo.diasCortesia}d)"
        planInfo.estadoSuscripcion == "prueba" -> "Período de prueba"
        else -> "Activa"
    }

    val gradienteHero = when (planInfo.estadoSuscripcion) {
        "vencida", "suspendido" -> listOf(Color(0xFFE11D48), Color(0xFFB91C1C))
        "por_vencer" -> listOf(Color(0xFFF59E0B), Color(0xFFEA580C))
        "pausado", "sin_suscripcion" -> listOf(Color(0xFF475569), Color(0xFF334155))
        else -> listOf(Color(0xFF4F46E5), Color(0xFF007AFF))
    }

    val tieneCicloReal = (planInfo.fechaInicioMs > 0L && planInfo.fechaFinMs > planInfo.fechaInicioMs) ||
        (planInfo.fechaInicio.isNotBlank() && planInfo.fechaFin.isNotBlank())
    val estaVencida = planInfo.estadoSuscripcion == "vencida"
    val sinCiclo = planInfo.estadoSuscripcion == "sin_suscripcion" || !tieneCicloReal
    val totalDiasCiclo = remember(planInfo.fechaInicioMs, planInfo.fechaFinMs) {
        if (planInfo.fechaInicioMs > 0L && planInfo.fechaFinMs > planInfo.fechaInicioMs) {
            ((planInfo.fechaFinMs - planInfo.fechaInicioMs) / (24 * 60 * 60 * 1000f)).coerceAtLeast(1f)
        } else {
            0f
        }
    }
    val diasConsumidos = if (totalDiasCiclo > 0f) {
        (totalDiasCiclo - planInfo.diasRestantesTotal).coerceIn(0f, totalDiasCiclo)
    } else {
        0f
    }
    val progresoCiclo = if (sinCiclo || estaVencida || totalDiasCiclo <= 0f) {
        0f
    } else {
        (diasConsumidos / totalDiasCiclo).coerceIn(0f, 1f)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ── TARJETA HÉROE DE PLAN CON DEGRADADO LUMINOSO ──
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(gradienteHero))
        ) {
            // Destellos ambientales suaves para profundidad premium
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 42.dp, y = (-38).dp)
                    .size(160.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = (-30).dp, y = 44.dp)
                    .size(120.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.07f))
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Fila superior: estado + acción principal de explorar planes
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f))
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                        Text(
                            text = if (!planInfo.sincronizadoServidor) "$badgeTexto · Sincronizando" else badgeTexto,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Surface(
                        onClick = onExplorarPlanes,
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.22f),
                        border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = FeatherIcons.Layers,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Explorar planes",
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Nombre del plan + Tarifa principal luminosa
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "TU SUSCRIPCIÓN ACTUAL",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = planInfo.planNombre.ifBlank { "Plan Viora" },
                            color = Color.White,
                            fontSize = 25.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "${planInfo.monedaSimbolo} ${"%.2f".format(planInfo.precioMensual)}",
                                color = Color.White,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.5).sp
                            )
                            Text(
                                text = " / ${planInfo.periodo}",
                                color = Color.White.copy(alpha = 0.80f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                        }
                        if (planInfo.precioProximaRenovacion != null &&
                            planInfo.precioProximaRenovacion > 0.0 &&
                            planInfo.precioProximaRenovacion != planInfo.precioMensual
                        ) {
                            Text(
                                text = "Próx. renovación ${planInfo.monedaSimbolo} ${"%.2f".format(planInfo.precioProximaRenovacion)}",
                                color = Color.White.copy(alpha = 0.82f),
                                fontSize = 11.5.sp
                            )
                        }
                    }
                }

                // Progreso del ciclo integrado dentro de la tarjeta héroe
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ciclo vigente",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = when {
                                planInfo.estadoSuscripcion == "sin_suscripcion" -> "Sin suscripción"
                                !tieneCicloReal -> "Sin ciclo activo"
                                planInfo.diasRestantesTotal == 1 -> "1 día restante"
                                else -> "${planInfo.diasRestantesTotal} días restantes"
                            },
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.24f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progresoCiclo)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Inicio ${planInfo.fechaInicio.ifBlank { "—" }}",
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 11.5.sp
                        )
                        Text(
                            text = "Corte ${planInfo.fechaFin.ifBlank { "—" }}",
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 11.5.sp
                        )
                    }
                }
            }
        }

        // ── MÉTRICAS BENTO DE VIGENCIA ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DatoVigenciaBento(
                label = "Fecha de alta",
                valor = planInfo.fechaInicio.ifBlank { "—" },
                icono = FeatherIcons.Play,
                colorAcento = EstiloApple.acento,
                modifier = Modifier.weight(1f)
            )
            DatoVigenciaBento(
                label = if (planInfo.tieneBeneficioCortesia) "Prórroga" else "Días prueba",
                valor = when {
                    planInfo.tieneBeneficioCortesia -> "+${planInfo.diasCortesia}d"
                    planInfo.diasPruebaContratados > 0 -> "${planInfo.diasPruebaContratados}d"
                    else -> "—"
                },
                icono = FeatherIcons.Gift,
                colorAcento = EstiloApple.verde,
                modifier = Modifier.weight(1f)
            )
            DatoVigenciaBento(
                label = "Próximo corte",
                valor = planInfo.fechaFin.ifBlank { "—" },
                icono = FeatherIcons.Calendar,
                colorAcento = EstiloApple.indigo,
                modifier = Modifier.weight(1f)
            )
        }

        if (planInfo.tieneBeneficioCortesia) {
            BloqueCortesiaRespetada(planInfo = planInfo)
        }
    }
}

@Composable
private fun BloqueCortesiaRespetada(
    planInfo: PlanFacturacionInfo,
    modifier: Modifier = Modifier
) {
    val motivo = planInfo.motivoCortesia.trim()
        .ifBlank { "Cortesía comercial autorizada por BRIXO" }
    val cuando = planInfo.fechaOtorgamientoCortesia.trim()
    val lineaMotivo = if (cuando.isNotBlank()) "$motivo · Otorgada el $cuando." else "$motivo."

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = EstiloApple.verde.copy(alpha = 0.10f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.6.dp, EstiloApple.verde.copy(alpha = 0.30f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(EstiloApple.verde.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = FeatherIcons.Gift,
                    contentDescription = null,
                    tint = EstiloApple.verde,
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Cortesía activa: $lineaMotivo",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextPrimary
                )
                if (planInfo.fechaFin.isNotBlank()) {
                    Text(
                        text = "Si pagas ahora, tu mes pago empieza el ${planInfo.fechaFin}.",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun DatoVigenciaBento(
    label: String,
    valor: String,
    icono: ImageVector,
    colorAcento: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(EstiloApple.fondoPista)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(colorAcento.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = colorAcento,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                color = FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold
            ),
            color = FDColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false
        )
    }
}
