package com.app.administradorfarmadon.configuracion.plan.ui.componentes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.plan.datos.BrixoCanalesPagoInfo
import com.app.administradorfarmadon.configuracion.plan.datos.PlanFacturacionInfo
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.suscripcion.nucleo.CalculadorSuscripcion
import com.app.administradorfarmadon.suscripcion.reportepago.logica.ReportarPagoManager
import compose.icons.FeatherIcons
import compose.icons.feathericons.Shield

/**
 * Sección "Cómo pagar" del Centro Financiero, compacta y serena.
 */
@Composable
fun PlanComoPagarPanel(
    planInfo: PlanFacturacionInfo,
    canalesPago: BrixoCanalesPagoInfo,
    canalesError: String?,
    nombreFarmacia: String,
    rucFarmacia: String,
    modifier: Modifier = Modifier,
    s: MedidaAdaptativa = recordarMedidaAdaptativa()
) {
    val estadoSus = planInfo.estadoSuscripcion
    val ventanaAbierta = estadoSus == "por_vencer" || estadoSus == "vencida"

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp)
    ) {
        AnimatedContent(
            targetState = ventanaAbierta,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "VentanaPago"
        ) { abierta ->
            if (abierta) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    BrixoCanalesPagoCard(
                        canalesPago = canalesPago,
                        nombreFarmacia = nombreFarmacia,
                        rucFarmacia = rucFarmacia,
                        error = canalesError,
                        onIniciarAsentamiento = {
                            ReportarPagoManager.abrirDialogoManual()
                        }
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(EstiloApple.verde.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = FeatherIcons.Shield,
                            contentDescription = null,
                            tint = EstiloApple.verde,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Text(
                        text = when (estadoSus) {
                            "prueba" -> "Estás en tu período de prueba"
                            "sin_suscripcion" -> "Aún no tienes un contrato activo"
                            else -> "Tu suscripción está al día"
                        },
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = when (estadoSus) {
                            "prueba" -> "Disfruta tu prueba: no requiere pago.\nLa ventana para reportar pagos abrirá al concluirla."
                            else -> "Vence el ${planInfo.fechaFin.ifBlank { "—" }}.\n" +
                                "Podrás subir tu voucher en los últimos ${CalculadorSuscripcion.DIAS_VENTANA_PAGO} días o al vencer."
                        },
                        style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary,
                        lineHeight = 19.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
