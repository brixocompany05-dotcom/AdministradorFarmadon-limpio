package com.app.administradorfarmadon.configuracion.plan.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.configuracion.plan.datos.HistorialPagoItem
import com.app.administradorfarmadon.configuracion.plan.logica.PlanFacturacionUiState
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Panel de detalle de la sección elegida, con el aspecto de iOS.
 *
 * Es una tarjeta blanca (negra carbón en modo oscuro) con borde de pelo que
 * flota sobre el fondo gris agrupado.
 *
 * @param seccionSeleccionada Índice de la sección visible.
 * @param uiState Estado canónico del módulo.
 * @param nombreFarmacia Nombre de la farmacia.
 * @param rucFarmacia RUC de la farmacia.
 * @param onExplorarPlanes Aviso al abrir el catálogo de planes.
 * @param onSeleccionarPago Aviso al abrir el detalle de un pago.
 * @param onAtenderGuia Aviso de que la guía ya se atendió.
 * @param onPosicionDetalle Aviso con la posición vertical del detalle.
 * @param rootY Origen vertical de la pantalla.
 * @param modifier Modificador del contenedor.
 * @param s Medidas adaptativas del tema.
 */
@Composable
fun PlanContenidoDetalle(
    seccionSeleccionada: Int,
    uiState: PlanFacturacionUiState,
    nombreFarmacia: String,
    rucFarmacia: String,
    onExplorarPlanes: () -> Unit,
    onSeleccionarPago: (HistorialPagoItem) -> Unit,
    onAtenderGuia: () -> Unit = {},
    onPosicionDetalle: (Float) -> Unit,
    rootY: Float,
    modifier: Modifier = Modifier,
    s: MedidaAdaptativa = recordarMedidaAdaptativa()
) {
    Surface(
        modifier = modifier
            .onGloballyPositioned {
                val topY = it.positionInRoot().y - rootY + s.padCard.value * 2.5f
                onPosicionDetalle(topY)
            },
        shape = RoundedCornerShape(18.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        if (uiState.cargando) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 56.dp),
                contentAlignment = Alignment.Center
            ) {
                com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple(
                    color = EstiloApple.acento,
                    size = 26.dp,
                    strokeWidth = 2.6.dp
                )
            }
        } else {
            when (seccionSeleccionada) {
                0 -> {
                    PlanMiPlanSeccion(
                        planInfo = uiState.planInfo,
                        ultimaSolicitudPago = uiState.ultimaSolicitudPago,
                        solicitudPagoError = uiState.solicitudPagoError,
                        canalesPago = uiState.canalesPago,
                        nombreFarmacia = nombreFarmacia,
                        rucFarmacia = rucFarmacia,
                        guiaAtendida = uiState.guiaAtendida,
                        guiaError = uiState.guiaError,
                        onAtenderGuia = onAtenderGuia,
                        onExplorarPlanes = onExplorarPlanes,
                        s = s
                    )
                }
                1 -> {
                    FacturacionAuditoriaPanel(
                        planInfo = uiState.planInfo,
                        historial = uiState.historialPagos,
                        onVerConstancia = onSeleccionarPago,
                        whatsappCobranzas = uiState.canalesPago.whatsappCobranzas,
                        mensajeAsesor = uiState.canalesPago.mensajePrellenado,
                        s = s
                    )
                }
                2 -> {
                    PlanComoPagarPanel(
                        planInfo = uiState.planInfo,
                        canalesPago = uiState.canalesPago,
                        canalesError = uiState.canalesError,
                        nombreFarmacia = nombreFarmacia,
                        rucFarmacia = rucFarmacia,
                        s = s
                    )
                }
            }
        }
    }
}
