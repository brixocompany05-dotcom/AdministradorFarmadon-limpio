package com.app.administradorfarmadon.configuracion.plan.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.plan.datos.BrixoCanalesPagoInfo
import com.app.administradorfarmadon.configuracion.plan.datos.PlanFacturacionInfo
import com.app.administradorfarmadon.configuracion.plan.logica.GuiaRenovacionTextos
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina

/**
 * GUÍA DE RENOVACIÓN EN UN SOLO LUGAR (R5, R14) con el aspecto de iOS.
 *
 * Cuando el ciclo está por vencer o vencido, esta tarjeta reúne EN ORDEN y SIN SACAR A LA
 * PERSONA de su pantalla todo lo que necesita para renovar:
 *   1. su cronograma y cuánto le queda del mes;
 *   2. a dónde pagar (cuentas oficiales BRIXO);
 *   3. subir la constancia del pago ya hecho.
 *
 * Reutiliza las piezas que ya existen (canales de pago): no duplica la regla ni inventa un
 * canal nuevo. Es la respuesta honesta a "no quiero ir de un lado a otro": aquí se ve todo
 * junto, se decide con calma, y solo al final se confirma.
 *
 * @param planInfo Información real del plan.
 * @param canalesPago Canales oficiales de pago BRIXO.
 * @param nombreFarmacia Nombre de la farmacia.
 * @param rucFarmacia RUC de la farmacia.
 * @param onSubirConstancia Aviso al abrir el envío de la constancia.
 * @param modifier Modificador del contenedor.
 * @param s Medidas adaptativas del tema.
 */
@Composable
fun PlanGuiaRenovacion(
    planInfo: PlanFacturacionInfo,
    canalesPago: BrixoCanalesPagoInfo,
    nombreFarmacia: String,
    rucFarmacia: String,
    onSubirConstancia: () -> Unit,
    modifier: Modifier = Modifier,
    s: MedidaAdaptativa = recordarMedidaAdaptativa()
) {
    val textos = GuiaRenovacionTextos.contenido(
        estadoSuscripcion = planInfo.estadoSuscripcion,
        fechaFin = planInfo.fechaFin,
        diasRestantes = planInfo.diasRestantesTotal
    )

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
            // 1. Qué pasa y cuánto queda del mes, en palabras tranquilas.
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = textos.titulo,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = textos.detalle,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary
                )
            }

            LineaFina()

            // 2. A dónde pagar (las cuentas oficiales BRIXO que ya existen).
            BrixoCanalesPagoCard(
                canalesPago = canalesPago,
                nombreFarmacia = nombreFarmacia,
                rucFarmacia = rucFarmacia,
                error = null,
                onIniciarAsentamiento = onSubirConstancia
            )
        }
    }
}
