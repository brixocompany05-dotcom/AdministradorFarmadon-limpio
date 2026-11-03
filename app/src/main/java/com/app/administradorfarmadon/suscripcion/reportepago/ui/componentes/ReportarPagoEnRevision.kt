package com.app.administradorfarmadon.suscripcion.reportepago.ui.componentes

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DatoFilaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.suscripcion.reportepago.logica.ReportarPagoUiState

/**
 * Estado "en revisión" dentro de la hoja de reporte, con el aspecto de iOS.
 *
 * @param uiState estado actual del reporte.
 * @param modifier ajustes de posición y tamaño.
 */
@Composable
fun ReportarPagoEnRevision(
    uiState: ReportarPagoUiState,
    modifier: Modifier = Modifier
) {
    val ultimaSolicitud = uiState.ultimaSolicitud
    val planInfo = uiState.planInfo

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Banner de estado. El color y el ícono NO cambian según si es "recién enviado" o
        // "ya estaba en revisión": para la persona es el mismo hecho (su pago esperando a
        // BRIXO). Que el cuadro cambie de color y de texto al entrar confundía, como si
        // reabrir el pago lo hubiera movido de estado. Solo el saludo inicial celebra el
        // envío recién hecho; el resto del tiempo es un estado tranquilo y estable.
        val esSaludoInicial = uiState.confirmacionRecienteEnvio
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(EstiloApple.verde.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconoAjusteApple(
                icono = if (esSaludoInicial) Icons.Default.CheckCircle else Icons.Default.HourglassTop,
                color = EstiloApple.verde
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        esSaludoInicial -> "¡Listo, tu comprobante fue enviado!"
                        uiState.esSubsanada -> "Tu constancia corregida está en revisión"
                        else -> "Tu comprobante está en revisión por BRIXO"
                    },
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = EstiloApple.verde
                )
                Text(
                    text = when {
                        esSaludoInicial -> "Tu pago quedó registrado. BRIXO lo validará en breve y tu suscripción se renovará sin interrupción. Ya podés cerrar y seguir con tu día."
                        uiState.esSubsanada -> "El equipo de BRIXO está evaluando la corrección enviada. Te avisaremos en cuanto el pago sea aprobado."
                        else -> "Tu comprobante ya está en manos de BRIXO. No hace falta que envíes otra constancia: te avisaremos apenas se confirme."
                    },
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextPrimary,
                    lineHeight = 18.sp
                )
            }
        }

        // Resumen financiero del reporte
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Plan contratado",
                    style = EstiloApple.tituloGrupo.copy(fontSize = 10.sp)
                )
                Text(
                    text = planInfo.planNombre.ifBlank { "Plan Estándar" },
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Monto reportado",
                    style = EstiloApple.tituloGrupo.copy(fontSize = 10.sp)
                )
                Text(
                    text = MonedaHelper.formatear(uiState.precioCalculado),
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = EstiloApple.verde
                )
            }
        }

        // Detalle de la constancia
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Datos de la constancia",
                style = EstiloApple.tituloGrupo
            )
            LineaFina()
            DatoFilaApple(
                etiqueta = "Banco utilizado",
                valor = ultimaSolicitud?.banco?.ifBlank { "No especificado" } ?: "No especificado"
            )
            DatoFilaApple(
                etiqueta = "Nº de operación",
                valor = ultimaSolicitud?.numeroOperacion?.ifBlank { "Sin número" } ?: "Sin número"
            )
            val fecha = ultimaSolicitud?.fechaReporte
            if (!fecha.isNullOrBlank()) {
                DatoFilaApple(etiqueta = "Fecha de reporte", valor = fecha)
            }
            val nota = ultimaSolicitud?.notaAclaratoriaCliente
            if (!nota.isNullOrBlank()) {
                DatoFilaApple(etiqueta = "Nota enviada", valor = nota)
            }
            val mensajeBrixo = ultimaSolicitud?.mensajeBrixo
            if (!mensajeBrixo.isNullOrBlank()) {
                DatoFilaApple(
                    etiqueta = "Observación previa de BRIXO",
                    valor = mensajeBrixo,
                    colorValor = EstiloApple.ambar
                )
            }
        }

        val urlComp = ultimaSolicitud?.comprobanteUrl
        if (!urlComp.isNullOrBlank()) {
            VisorComprobanteRemoto(
                url = urlComp,
                titulo = "Comprobante adjuntado"
            )
        }
    }
}
