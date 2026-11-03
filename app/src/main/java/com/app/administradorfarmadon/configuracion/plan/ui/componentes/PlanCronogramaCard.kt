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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.plan.datos.PlanFacturacionInfo
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina

/**
 * Cronograma y vigencia del plan, con el aspecto de iOS.
 *
 * Tarjeta blanca con borde de pelo: el estado de la suscripción en una
 * cápsula, las tres fechas clave en cajas grises y la barra fina del consumo
 * del ciclo mensual.
 *
 * @param planInfo Información real del plan.
 * @param onExplorarPlanes Aviso al abrir el catálogo de planes.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun PlanCronogramaCard(
    planInfo: PlanFacturacionInfo,
    onExplorarPlanes: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()

    val badgeTexto = when {
        planInfo.estadoSuscripcion == "sin_suscripcion" -> "Sin suscripción"
        planInfo.estadoSuscripcion == "pausado" -> "En pausa comercial"
        planInfo.estadoSuscripcion == "suspendido" -> "Suspendido"
        planInfo.estadoSuscripcion == "vencida" -> "Vencida"
        planInfo.estadoSuscripcion == "por_vencer" -> "Por vencer"
        planInfo.tieneBeneficioCortesia -> "Cortesía (+${planInfo.diasCortesia} días)"
        planInfo.estadoSuscripcion == "prueba" -> "Período de prueba"
        else -> "Activa"
    }

    val colorEstado = when (planInfo.estadoSuscripcion) {
        "vencida", "suspendido" -> EstiloApple.rojo
        "por_vencer" -> EstiloApple.ambar
        "pausado" -> EstiloApple.grafito
        else -> EstiloApple.verde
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
    val colorBarra = if (estaVencida) EstiloApple.rojo else EstiloApple.acento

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
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconoAjusteApple(
                    icono = Icons.Default.CalendarMonth,
                    color = EstiloApple.indigo
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Cronograma y vigencia",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Control del ciclo de facturación y vigencia del servicio",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                if (!planInfo.sincronizadoServidor) {
                    InsigniaCapsula(
                        texto = "Sincronizando…",
                        color = EstiloApple.ambar
                    )
                }
                InsigniaCapsula(
                    texto = badgeTexto,
                    color = colorEstado
                )
            }

            LineaFina()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DatoVigenciaBloque(
                    label = "Fecha de alta",
                    valor = planInfo.fechaInicio.ifBlank { "—" },
                    icono = Icons.Default.PlayArrow,
                    modifier = Modifier.weight(1f)
                )
                DatoVigenciaBloque(
                    label = if (planInfo.tieneBeneficioCortesia) "Prórroga" else "Días prueba",
                    valor = if (planInfo.tieneBeneficioCortesia) {
                        "+${planInfo.diasCortesia}d"
                    } else if (planInfo.diasPruebaContratados > 0) {
                        "${planInfo.diasPruebaContratados}d"
                    } else {
                        "—"
                    },
                    icono = Icons.Default.CardGiftcard,
                    modifier = Modifier.weight(1f)
                )
                DatoVigenciaBloque(
                    label = "Próximo vencimiento",
                    valor = planInfo.fechaFin.ifBlank { "—" },
                    icono = Icons.Default.Event,
                    modifier = Modifier.weight(1f)
                )
            }

            // Consumo del ciclo mensual
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Consumo del ciclo mensual",
                        style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp)
                    )
                    Text(
                        text = when {
                            planInfo.estadoSuscripcion == "sin_suscripcion" -> "Sin suscripción"
                            !tieneCicloReal -> "Sin ciclo activo"
                            else -> "${planInfo.diasRestantesTotal} días restantes"
                        },
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (planInfo.diasRestantesTotal <= 2 &&
                            planInfo.estadoSuscripcion != "sin_suscripcion" &&
                            planInfo.estadoSuscripcion != "vencida"
                        ) {
                            EstiloApple.rojo
                        } else {
                            FDColors.TextPrimary
                        }
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(EstiloApple.separador)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progresoCiclo)
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(colorBarra)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Inicio: ${planInfo.fechaInicio.ifBlank { "—" }}",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextTertiary
                    )
                    Text(
                        text = "Corte: ${planInfo.fechaFin.ifBlank { "—" }}",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextTertiary
                    )
                }
            }

            if (planInfo.tieneBeneficioCortesia) {
                BloqueCortesiaRespetada(planInfo = planInfo)
            }

            BotonPastilla(
                texto = "Catálogo de planes y opciones de mejora",
                onClick = onExplorarPlanes,
                icono = Icons.Default.Layers,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Bloque informativo de cortesía activa y respeto del compromiso.
 *
 * Se muestra solo mientras la cortesía está vigente (dato calculado con la misma
 * regla de BRIXO, no etiqueta guardada). Explica el motivo, cuándo se otorgó y que
 * el mes pago empieza al terminar la cortesía. Solo lee datos existentes; jamás
 * escribe ni borra nada.
 *
 * @param planInfo información del plan con los datos de cortesía ya calculados.
 * @param modifier modificador externo opcional.
 */
@Composable
private fun BloqueCortesiaRespetada(
    planInfo: PlanFacturacionInfo,
    modifier: Modifier = Modifier
) {
    val motivo = planInfo.motivoCortesia.trim()
        .ifBlank { "Cortesía comercial autorizada por BRIXO" }
    val cuando = planInfo.fechaOtorgamientoCortesia.trim()
    val lineaMotivo = if (cuando.isNotBlank()) "$motivo. Otorgada el $cuando." else "$motivo."

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(EstiloApple.verde.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Default.CardGiftcard,
            contentDescription = null,
            tint = EstiloApple.verde,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = "Cortesía activa: $lineaMotivo",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = FDColors.TextPrimary
            )
            if (planInfo.fechaFin.isNotBlank()) {
                Text(
                    text = "Si pagas ahora, tu mes pago empieza el ${planInfo.fechaFin}.",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
            }
        }
    }
}

/**
 * Caja gris con un dato de vigencia: la etiqueta arriba y el valor abajo.
 *
 * @param label Nombre del dato.
 * @param valor Valor del dato.
 * @param icono Glifo del dato.
 * @param modifier Modificador del contenedor.
 */
@Composable
private fun DatoVigenciaBloque(
    label: String,
    valor: String,
    icono: ImageVector,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .heightIn(min = 72.dp)
            .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = EstiloApple.grisIcono,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = EstiloApple.tituloGrupo.copy(fontSize = 10.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = FDColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false
        )
    }
}
