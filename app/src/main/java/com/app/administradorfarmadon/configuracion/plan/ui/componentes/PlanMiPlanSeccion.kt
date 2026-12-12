package com.app.administradorfarmadon.configuracion.plan.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.plan.datos.BrixoCanalesPagoInfo
import com.app.administradorfarmadon.configuracion.plan.datos.PlanFacturacionInfo
import com.app.administradorfarmadon.configuracion.plan.datos.SolicitudPagoInfo
import com.app.administradorfarmadon.configuracion.plan.logica.GuiaRenovacionEstado
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.suscripcion.reportepago.logica.ReportarPagoManager
import com.app.administradorfarmadon.suscripcion.reportepago.modelo.EstadoSolicitudPago
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.ChevronRight

/**
 * Sección principal "Mi plan" del Centro Financiero con arquitectura Bento
 * luminosa y sin tarjetas anidadas pesadas.
 */
@Composable
fun PlanMiPlanSeccion(
    planInfo: PlanFacturacionInfo,
    ultimaSolicitudPago: SolicitudPagoInfo? = null,
    solicitudPagoError: String? = null,
    canalesPago: BrixoCanalesPagoInfo = BrixoCanalesPagoInfo(),
    nombreFarmacia: String = "",
    rucFarmacia: String = "",
    guiaAtendida: Boolean = false,
    guiaError: String? = null,
    onAtenderGuia: () -> Unit = {},
    onExplorarPlanes: () -> Unit,
    modifier: Modifier = Modifier,
    s: MedidaAdaptativa = recordarMedidaAdaptativa()
) {
    val estadoPago = ultimaSolicitudPago?.estado.orEmpty()
    val mostrarGuiaRenovacion = GuiaRenovacionEstado.debeMostrarse(
        estadoSuscripcion = planInfo.estadoSuscripcion,
        hayPagoEnRevision = EstadoSolicitudPago.esEnRevision(estadoPago),
        yaAtendidaEnCiclo = guiaAtendida
    )
    val esObservado = EstadoSolicitudPago.esObservada(estadoPago)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        if (!solicitudPagoError.isNullOrBlank()) {
            AvisoErrorPlan(mensaje = solicitudPagoError, s = s)
        }

        if (!guiaError.isNullOrBlank()) {
            AvisoErrorPlan(mensaje = guiaError, s = s)
        }

        if (esObservado) {
            Surface(
                onClick = { ReportarPagoManager.abrirDialogoManual() },
                color = EstiloApple.ambar.copy(alpha = 0.12f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(0.8.dp, EstiloApple.ambar.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(EstiloApple.ambar.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = FeatherIcons.AlertTriangle,
                            contentDescription = null,
                            tint = EstiloApple.ambar,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Comprobante observado",
                            style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.TextPrimary
                        )
                        val mensaje = ultimaSolicitudPago?.mensajeBrixo?.ifBlank { null }
                            ?: "BRIXO solicitó una corrección en tu constancia de pago."
                        Text(
                            text = mensaje,
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = FeatherIcons.ChevronRight,
                        contentDescription = null,
                        tint = EstiloApple.ambar,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        if (mostrarGuiaRenovacion) {
            PlanGuiaRenovacion(
                planInfo = planInfo,
                canalesPago = canalesPago,
                nombreFarmacia = nombreFarmacia,
                rucFarmacia = rucFarmacia,
                onSubirConstancia = {
                    onAtenderGuia()
                    ReportarPagoManager.abrirDialogoManual()
                }
            )
        }

        PlanCronogramaCard(
            planInfo = planInfo,
            onExplorarPlanes = onExplorarPlanes
        )

        PlanCapacidadesCard(
            planInfo = planInfo
        )
    }
}
