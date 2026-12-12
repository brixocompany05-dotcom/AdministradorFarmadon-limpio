package com.app.administradorfarmadon.facturacionelectronica.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.facturacion.envio.datos.ReporteEnvioLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DialogoAccionApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DialogoDetalleApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaMetricaApple
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.Clock
import compose.icons.feathericons.Send
import java.util.Locale

/**
 * Diálogo de confirmación previa para la transmisión individual de un comprobante fiscal a SUNAT.
 */
@Composable
fun DialogoConfirmarEnvioIndividual(
    doc: FacturacionDocumento,
    enviando: Boolean,
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit
) {
    val simboloDoc = doc.monedaSimbolo.ifBlank { "S/" }
    val detalle = buildString {
        append("Esto intenta subir el comprobante a SUNAT. ")
        append("No crea otra venta, no toca el stock y no repite números.")
        if (doc.total > 0.0) {
            append("\n\nTotal: $simboloDoc ${String.format(Locale.US, "%.2f", doc.total)}")
            append(" · Cliente: ${doc.clienteNombre.ifBlank { "Cliente ocasional" }}")
        }
    }

    DialogoAccionApple(
        icono = FeatherIcons.Send,
        colorIcono = EstiloApple.acento,
        titulo = "Enviar ${doc.numeroCompleto.ifBlank { "${doc.serie}-${doc.correlativo}" }} a SUNAT",
        mensaje = detalle,
        onCerrar = { if (!enviando) onCancelar() },
        textoPrincipal = if (enviando) "Transmitiendo…" else "Enviar comprobante",
        onPrincipal = onConfirmar,
        textoSecundario = "Cancelar",
        onSecundario = onCancelar
    )
}

/**
 * Diálogo de confirmación para el envío masivo secuencial de comprobantes pendientes a SUNAT.
 */
@Composable
fun DialogoConfirmarEnvioLote(
    totalPendientes: Int,
    enviando: Boolean,
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit
) {
    DialogoAccionApple(
        icono = FeatherIcons.Send,
        colorIcono = EstiloApple.acento,
        titulo = "Enviar $totalPendientes comprobantes en cola",
        mensaje = "Se procesará el envío secuencial a SUNAT de los comprobantes pendientes.\n\nNo modifica las ventas registradas en el mostrador ni repite la numeración fiscal. Los que fallen por falta de conexión se quedan en cola para reintentarse solos.",
        onCerrar = { if (!enviando) onCancelar() },
        textoPrincipal = if (enviando) "Procesando…" else "Iniciar envío",
        onPrincipal = onConfirmar,
        textoSecundario = "Cancelar",
        onSecundario = onCancelar
    )
}

/**
 * Diálogo informativo que presenta el resultado consolidado tras la transmisión de un lote a SUNAT.
 */
@Composable
fun DialogoResultadoLote(
    reporte: ReporteEnvioLote,
    onCerrar: () -> Unit
) {
    val hayAtencion = reporte.requierenAtencion.isNotEmpty()

    DialogoDetalleApple(
        icono = if (hayAtencion) FeatherIcons.AlertTriangle else FeatherIcons.CheckCircle,
        colorIcono = if (hayAtencion) EstiloApple.ambar else EstiloApple.verde,
        titulo = "Resultado del envío a SUNAT",
        subtitulo = "${reporte.exitosos.size} aceptados · ${reporte.enTramite.size} en trámite · ${reporte.requierenAtencion.size} requieren atención",
        onCerrar = onCerrar
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TarjetaMetricaApple(
                titulo = "Aceptados",
                valor = reporte.exitosos.size.toString(),
                icono = FeatherIcons.CheckCircle,
                color = EstiloApple.verde,
                modifier = Modifier.weight(1f)
            )
            if (reporte.enTramite.isNotEmpty()) {
                TarjetaMetricaApple(
                    titulo = "En trámite",
                    valor = reporte.enTramite.size.toString(),
                    icono = FeatherIcons.Clock,
                    color = EstiloApple.acento,
                    modifier = Modifier.weight(1f)
                )
            }
            if (hayAtencion) {
                TarjetaMetricaApple(
                    titulo = "Requieren atención",
                    valor = reporte.requierenAtencion.size.toString(),
                    icono = FeatherIcons.AlertTriangle,
                    color = EstiloApple.ambar,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.heightIn(max = 260.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(reporte.exitosos) { item ->
                FilaResultadoLote(
                    numero = item.numeroCompleto,
                    detalle = item.motivo.ifBlank { "Aceptado por SUNAT con CDR" },
                    colorPunto = EstiloApple.verde
                )
            }

            items(reporte.enTramite) { item ->
                FilaResultadoLote(
                    numero = item.numeroCompleto,
                    detalle = "En trámite (esperando CDR)",
                    colorPunto = EstiloApple.acento
                )
            }

            items(reporte.requierenAtencion) { item ->
                val esErrorRed = item.estado == "FALLA_RED"
                FilaResultadoLote(
                    numero = item.numeroCompleto,
                    detalle = if (esErrorRed) {
                        "Pendiente de envío (se enviará automáticamente)"
                    } else {
                        "Requiere atención en datos del comprobante"
                    },
                    colorPunto = if (esErrorRed) EstiloApple.ambar else EstiloApple.rojo
                )
            }
        }
    }
}

@Composable
private fun FilaResultadoLote(
    numero: String,
    detalle: String,
    colorPunto: Color
) {
    Surface(
        color = EstiloApple.fondoPista,
        shape = RoundedCornerShape(EstiloApple.radioCampo),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(colorPunto)
            )
            Text(
                text = numero,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = FDColors.TextPrimary
            )
            Text(
                text = detalle,
                style = MaterialTheme.typography.bodySmall,
                color = FDColors.TextSecondary,
                maxLines = 2,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
