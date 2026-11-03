package com.app.administradorfarmadon.configuracion.plan.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

/**
 * Sección "Mi plan" del Centro Financiero, con el aspecto de iOS.
 *
 * @param planInfo Información real del plan.
 * @param ultimaSolicitudPago Último pago reportado.
 * @param solicitudPagoError Error al pedir el pago, si lo hubo.
 * @param canalesPago Canales oficiales de pago BRIXO.
 * @param nombreFarmacia Nombre de la farmacia.
 * @param rucFarmacia RUC de la farmacia.
 * @param guiaAtendida true si la guía ya se leyó en este ciclo.
 * @param guiaError Error al verificar la guía, si lo hubo.
 * @param onAtenderGuia Aviso de que la guía ya se atendió.
 * @param onExplorarPlanes Aviso al abrir el catálogo de planes.
 * @param modifier Modificador del contenedor.
 * @param s Medidas adaptativas del tema.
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
    // La guía de renovación aparece solo cuando la regla lo indica: dentro de la ventana de
    // renovación, sin un pago ya en revisión (no se pide dos veces lo mismo) y todavía no
    // atendida en este ciclo (se ve una vez, como una notificación que se lee y se retira).
    // "En revisión" y "observado" los decide la regla de estados del pago, no esta pantalla.
    val estadoPago = ultimaSolicitudPago?.estado.orEmpty()
    val mostrarGuiaRenovacion = GuiaRenovacionEstado.debeMostrarse(
        estadoSuscripcion = planInfo.estadoSuscripcion,
        hayPagoEnRevision = EstadoSolicitudPago.esEnRevision(estadoPago),
        yaAtendidaEnCiclo = guiaAtendida
    )

    val esObservado = EstadoSolicitudPago.esObservada(estadoPago)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!solicitudPagoError.isNullOrBlank()) {
            AvisoErrorPlan(mensaje = solicitudPagoError, s = s)
        }

        // Si no se pudo verificar el acuse de la guía, se ve la causa real (R19): no se
        // disfraza de "no atendida" ni se oculta. Reutiliza el mismo aviso honesto.
        if (!guiaError.isNullOrBlank()) {
            AvisoErrorPlan(mensaje = guiaError, s = s)
        }

        if (esObservado) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        EstiloApple.ambar.copy(alpha = 0.12f),
                        RoundedCornerShape(12.dp)
                    )
                    .clickable { ReportarPagoManager.abrirDialogoManual() }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = EstiloApple.ambar,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Tienes un comprobante observado",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary
                    )
                    val mensaje = ultimaSolicitudPago?.mensajeBrixo?.ifBlank { null }
                        ?: "BRIXO solicitó una corrección en tu constancia de pago."
                    Text(
                        text = mensaje,
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = EstiloApple.ambar,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Cuando la regla lo indica, la guía de renovación reúne en UN solo lugar y EN ORDEN:
        // cuánto queda del mes, a dónde pagar y subir la constancia. Al subir la constancia
        // se marca como atendida: desaparece para todos y no vuelve hasta el próximo ciclo.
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
