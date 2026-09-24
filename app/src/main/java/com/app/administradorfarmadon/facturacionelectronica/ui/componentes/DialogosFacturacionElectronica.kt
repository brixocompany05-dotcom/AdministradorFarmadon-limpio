package com.app.administradorfarmadon.facturacionelectronica.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDSpacing
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.facturacion.envio.datos.ReporteEnvioLote
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import java.util.Locale

@Composable
fun DialogoConfirmarEnvioIndividual(
    doc: FacturacionDocumento,
    enviando: Boolean,
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!enviando) onCancelar() },
        title = {
            Text(
                text = "Enviar ${doc.numeroCompleto.ifBlank { "${doc.serie}-${doc.correlativo}" }}",
                style = FDType.Heading2.copy(fontWeight = FontWeight.Bold),
                color = FDColors.TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FDSpacing.sm)) {
                HorizontalDivider(color = FDColors.Border)
                Text(
                    text = "Esto intentará subir el comprobante a SUNAT.",
                    style = FDType.Body.copy(fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = "• NO crea otra venta.\n• NO toca stock.\n• NO repite números.",
                    style = FDType.BodySmall,
                    color = FDColors.TextSecondary
                )
                if (doc.total > 0.0) {
                    Surface(
                        color = FDColors.PrimarySubtle.copy(alpha = 0.4f),
                        shape = FDShapes.Small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Total: S/ ${String.format(Locale.US, "%.2f", doc.total)} | Cliente: ${doc.clienteNombre}",
                            style = FDType.Caption.copy(fontWeight = FontWeight.Medium),
                            color = FDColors.Primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            FDBotonPrimario(
                texto = if (enviando) "Transmitiendo..." else "Enviar comprobante",
                onClick = onConfirmar,
                cargando = enviando,
                icono = Icons.Default.CloudUpload
            )
        },
        dismissButton = {
            OutlinedButton(
                onClick = onCancelar,
                enabled = !enviando,
                shape = FDShapes.Medium
            ) {
                Text("Cancelar", style = FDType.BodySmall.copy(fontWeight = FontWeight.SemiBold))
            }
        },
        containerColor = FDColors.Surface,
        shape = FDShapes.Large
    )
}

@Composable
fun DialogoConfirmarEnvioLote(
    totalPendientes: Int,
    enviando: Boolean,
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!enviando) onCancelar() },
        title = {
            Text(
                text = "Enviar $totalPendientes comprobantes en cola",
                style = FDType.Heading2.copy(fontWeight = FontWeight.Bold),
                color = FDColors.TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FDSpacing.sm)) {
                HorizontalDivider(color = FDColors.Border)
                Text(
                    text = "Se procesará la transmisión secuencial a SUNAT de los comprobantes pendientes.",
                    style = FDType.Body.copy(fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = "• NO modifica las ventas registradas en el POS.\n• NO repite numeración fiscal.\n• Los comprobantes con falla de red permanecerán en cola para reintento automático.",
                    style = FDType.BodySmall,
                    color = FDColors.TextSecondary
                )
            }
        },
        confirmButton = {
            FDBotonPrimario(
                texto = if (enviando) "Procesando lote..." else "Iniciar envío",
                onClick = onConfirmar,
                cargando = enviando,
                icono = Icons.Default.CloudUpload
            )
        },
        dismissButton = {
            OutlinedButton(
                onClick = onCancelar,
                enabled = !enviando,
                shape = FDShapes.Medium
            ) {
                Text("Cancelar", style = FDType.BodySmall.copy(fontWeight = FontWeight.SemiBold))
            }
        },
        containerColor = FDColors.Surface,
        shape = FDShapes.Large
    )
}

@Composable
fun DialogoResultadoLote(
    reporte: ReporteEnvioLote,
    onCerrar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCerrar,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (reporte.requierenAtencion.isEmpty()) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = if (reporte.requierenAtencion.isEmpty()) FDColors.Success else FDColors.Warning
                )
                Text(
                    text = "Resultado del envío a SUNAT",
                    style = FDType.Heading2.copy(fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(FDSpacing.md)
            ) {
                HorizontalDivider(color = FDColors.Border)

                // Resumen superior
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FDSpacing.sm)
                ) {
                    Surface(
                        color = FDColors.Success.copy(alpha = 0.12f),
                        shape = FDShapes.Medium,
                        border = BorderStroke(1.dp, FDColors.Success),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(FDSpacing.sm)) {
                            Text("✓ Aceptados", style = FDType.Label.copy(fontWeight = FontWeight.Bold), color = FDColors.Success)
                            Text("${reporte.exitosos.size}", style = FDType.Heading1.copy(fontWeight = FontWeight.Black), color = FDColors.Success)
                        }
                    }

                    if (reporte.enTramite.isNotEmpty()) {
                        Surface(
                            color = FDColors.Info.copy(alpha = 0.12f),
                            shape = FDShapes.Medium,
                            border = BorderStroke(1.dp, FDColors.Info),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(FDSpacing.sm)) {
                                Text("⏳ En trámite", style = FDType.Label.copy(fontWeight = FontWeight.Bold), color = FDColors.Info)
                                Text("${reporte.enTramite.size}", style = FDType.Heading1.copy(fontWeight = FontWeight.Black), color = FDColors.Info)
                            }
                        }
                    }

                    if (reporte.requierenAtencion.isNotEmpty()) {
                        Surface(
                            color = FDColors.Warning.copy(alpha = 0.12f),
                            shape = FDShapes.Medium,
                            border = BorderStroke(1.dp, FDColors.Warning),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(FDSpacing.sm)) {
                                Text("⚠ Requieren atención", style = FDType.Label.copy(fontWeight = FontWeight.Bold), color = FDColors.Warning)
                                Text("${reporte.requierenAtencion.size}", style = FDType.Heading1.copy(fontWeight = FontWeight.Black), color = FDColors.Warning)
                            }
                        }
                    }
                }

                // Lista detallada
                Text("DETALLE POR COMPROBANTE:", style = FDType.Label.copy(fontWeight = FontWeight.Bold), color = FDColors.TextTertiary)

                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(FDSpacing.xs)
                ) {
                    items(reporte.exitosos) { item ->
                        Surface(
                            color = FDColors.Background,
                            shape = FDShapes.Small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.CheckCircle, null, tint = FDColors.Success, modifier = Modifier.size(16.dp))
                                    Text(item.numeroCompleto, style = FDType.BodySmall.copy(fontWeight = FontWeight.Bold))
                                }
                                Text(item.motivo.ifBlank { "Aceptado por SUNAT con CDR" }, style = FDType.Caption, color = FDColors.Success)
                            }
                        }
                    }

                    items(reporte.enTramite) { item ->
                        Surface(
                            color = FDColors.Info.copy(alpha = 0.08f),
                            shape = FDShapes.Small,
                            border = BorderStroke(1.dp, FDColors.Info.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.HourglassTop, null, tint = FDColors.Info, modifier = Modifier.size(16.dp))
                                    Text(item.numeroCompleto, style = FDType.BodySmall.copy(fontWeight = FontWeight.Bold))
                                }
                                Text("En trámite (esperando CDR)", style = FDType.Caption, color = FDColors.Info)
                            }
                        }
                    }

                    items(reporte.requierenAtencion) { item ->
                        val esErrorRed = item.estado == "FALLA_RED"
                        val colorItem = if (esErrorRed) FDColors.Warning else FDColors.Error
                        Surface(
                            color = colorItem.copy(alpha = 0.08f),
                            shape = FDShapes.Small,
                            border = BorderStroke(1.dp, colorItem.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            if (esErrorRed) Icons.Default.HourglassEmpty else Icons.Default.WarningAmber,
                                            null,
                                            tint = colorItem,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(item.numeroCompleto, style = FDType.BodySmall.copy(fontWeight = FontWeight.Bold))
                                    }
                                    Text(
                                        text = if (esErrorRed) "En cola (reintento auto)" else "Requiere atención",
                                        style = FDType.Caption.copy(fontWeight = FontWeight.Bold),
                                        color = colorItem
                                    )
                                }
                                Text(
                                    text = item.motivo,
                                    style = FDType.Caption.copy(fontSize = 11.sp),
                                    color = FDColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            FDBotonPrimario(
                texto = "Entendido",
                onClick = onCerrar
            )
        },
        containerColor = FDColors.Surface,
        shape = FDShapes.Large
    )
}
