package com.app.administradorfarmadon.facturacionelectronica.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.facturacion.envio.datos.ReporteEnvioLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DialogoAccionApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DialogoDetalleApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaMetricaApple
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import java.util.Locale

/**
 * Diálogo de confirmación previa para la transmisión individual de un comprobante fiscal a SUNAT.
 *
 * Informa con claridad que la acción no duplica ventas ni altera stock, mostrando el monto
 * formateado según la moneda del contrato (Freno F3).
 *
 * @param doc Documento fiscal que se pretende enviar.
 * @param enviando Booleano que indica si la transmisión está en progreso.
 * @param onConfirmar Callback invocado al confirmar la transmisión.
 * @param onCancelar Callback invocado al descartar o cancelar el diálogo.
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
        icono = Icons.Default.CloudUpload,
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
 *
 * Explica las garantías del proceso: no modifica ventas del POS, respeta la correlatividad
 * y reintenta en cola ante fallos de conexión.
 *
 * @param totalPendientes Cantidad de comprobantes pendientes en cola listos para enviar.
 * @param enviando Booleano que indica si el proceso en lote está en ejecución.
 * @param onConfirmar Callback invocado para arrancar la transmisión por lotes.
 * @param onCancelar Callback invocado para cerrar el diálogo sin transmitir.
 */
@Composable
fun DialogoConfirmarEnvioLote(
    totalPendientes: Int,
    enviando: Boolean,
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit
) {
    DialogoAccionApple(
        icono = Icons.Default.CloudUpload,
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
 *
 * Discrimina entre comprobantes aceptados con CDR, comprobantes en trámite y aquellos
 * que requieren atención por rechazo o fallos de comunicación.
 *
 * @param reporte Objeto [ReporteEnvioLote] con el desglose de resultados de cada comprobante.
 * @param onCerrar Callback invocado al pulsar el botón de confirmación/cierre.
 */
@Composable
fun DialogoResultadoLote(
    reporte: ReporteEnvioLote,
    onCerrar: () -> Unit
) {
    val hayAtencion = reporte.requierenAtencion.isNotEmpty()

    DialogoDetalleApple(
        icono = if (hayAtencion) Icons.Default.WarningAmber else Icons.Default.CheckCircle,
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
                icono = Icons.Default.CheckCircle,
                color = EstiloApple.verde,
                modifier = Modifier.weight(1f)
            )
            if (reporte.enTramite.isNotEmpty()) {
                TarjetaMetricaApple(
                    titulo = "En trámite",
                    valor = reporte.enTramite.size.toString(),
                    icono = Icons.Default.HourglassTop,
                    color = EstiloApple.acento,
                    modifier = Modifier.weight(1f)
                )
            }
            if (hayAtencion) {
                TarjetaMetricaApple(
                    titulo = "Requieren atención",
                    valor = reporte.requierenAtencion.size.toString(),
                    icono = Icons.Default.WarningAmber,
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
                    icono = Icons.Default.CheckCircle,
                    color = EstiloApple.verde
                )
            }

            items(reporte.enTramite) { item ->
                FilaResultadoLote(
                    numero = item.numeroCompleto,
                    detalle = "En trámite (esperando CDR)",
                    icono = Icons.Default.HourglassTop,
                    color = EstiloApple.acento
                )
            }

            items(reporte.requierenAtencion) { item ->
                val esErrorRed = item.estado == "FALLA_RED"
                val color = if (esErrorRed) EstiloApple.ambar else EstiloApple.rojo
                FilaResultadoLote(
                    numero = item.numeroCompleto,
                    detalle = (if (esErrorRed) "En cola (reintento automático)" else "Requiere atención") +
                        (if (item.motivo.isNotBlank()) " · ${item.motivo}" else ""),
                    icono = if (esErrorRed) Icons.Default.HourglassEmpty else Icons.Default.WarningAmber,
                    color = color
                )
            }
        }
    }
}

/**
 * Fila del resultado del envío: el comprobante y su motivo, con el color del
 * estado.
 *
 * @param numero Número del comprobante.
 * @param detalle Motivo o estado.
 * @param icono Icono del estado.
 * @param color Color del estado.
 */
@Composable
private fun FilaResultadoLote(
    numero: String,
    detalle: String,
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    color: androidx.compose.ui.graphics.Color
) {
    Surface(
        color = EstiloApple.fondoPista,
        shape = RoundedCornerShape(EstiloApple.radioCampo),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = numero,
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary
            )
            Text(
                text = detalle,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = color,
                maxLines = 2,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
