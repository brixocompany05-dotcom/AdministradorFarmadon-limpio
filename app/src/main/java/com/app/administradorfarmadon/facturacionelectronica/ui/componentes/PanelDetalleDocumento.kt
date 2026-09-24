package com.app.administradorfarmadon.facturacionelectronica.ui.componentes

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDSpacing
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.facturacion.documentos.logica.FacturacionDocumentosUiState
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PanelDetalleDocumento(
    doc: FacturacionDocumento?,
    state: FacturacionDocumentosUiState,
    onEnviar: (FacturacionDocumento) -> Unit,
    onCerrar: () -> Unit
) {
    if (doc == null) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(FDSpacing.xl)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(FDSpacing.sm)) {
                Icon(Icons.Default.Info, null, tint = FDColors.TextTertiary, modifier = Modifier.size(36.dp))
                Text("Selecciona un documento para ver el detalle legal y la venta vinculada", style = FDType.BodySmall, color = FDColors.TextTertiary)
            }
        }
        return
    }

    val context = LocalContext.current
    val scroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(FDSpacing.xl)
            .verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(FDSpacing.md)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = doc.numeroCompleto.ifBlank { "${doc.serie}-${doc.correlativo}" },
                    style = FDType.Heading2.copy(fontWeight = FontWeight.Black),
                    color = FDColors.TextPrimary
                )
                Text(text = "Tipo: ${doc.tipo}", style = FDType.BodySmall, color = FDColors.TextSecondary)
            }
            IconButton(onClick = onCerrar) {
                Icon(Icons.Default.Close, contentDescription = "Cerrar")
            }
        }

        BadgeEstadoDoc(estado = doc.estadoEnvio, numeroQuemado = doc.numeroQuemado)

        // ── ACCIONES Y AVISOS DE LA MÁQUINA DE ESTADOS SUNAT (F4 / F5-E) ──
        if (doc.numeroQuemado || doc.estadoEnvio == FacturacionDocumento.ESTADO_RECHAZADO) {
            Surface(
                color = FDColors.Error.copy(alpha = 0.1f),
                shape = FDShapes.Medium,
                border = BorderStroke(1.dp, FDColors.Error),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(FDSpacing.md), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Cancel, null, tint = FDColors.Error, modifier = Modifier.size(18.dp))
                        Text("DOCUMENTO RECHAZADO", style = FDType.Label.copy(fontWeight = FontWeight.Bold), color = FDColors.Error)
                    }
                    Text(
                        text = "Este comprobante no fue aceptado. Revisa el motivo.\nNo se reutilizará automáticamente este número.",
                        style = FDType.Caption,
                        color = FDColors.TextPrimary
                    )
                    val motivoReal = doc.motivo.ifBlank { doc.ultimoError }
                    if (motivoReal.isNotBlank()) {
                        Text("Motivo: $motivoReal", style = FDType.Caption.copy(fontWeight = FontWeight.SemiBold), color = FDColors.Error)
                    }
                }
            }
        } else if (doc.estadoEnvio == FacturacionDocumento.ESTADO_PENDIENTE) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (doc.ultimoError.isNotBlank()) {
                    Surface(
                        color = FDColors.Warning.copy(alpha = 0.1f),
                        shape = FDShapes.Medium,
                        border = BorderStroke(1.dp, FDColors.Warning),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(FDSpacing.sm), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("En cola para reintento: ${doc.ultimoError}", style = FDType.Caption, color = FDColors.Warning)
                        }
                    }
                }

                FDBotonPrimario(
                    texto = if (state.enviandoDocId == doc.id) "Enviando a SUNAT..." else "ENVIAR AHORA A SUNAT",
                    onClick = { onEnviar(doc) },
                    cargando = state.enviandoDocId == doc.id,
                    icono = Icons.Default.CloudUpload,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else if (doc.estadoEnvio == FacturacionDocumento.ESTADO_ENVIADO) {
            Surface(
                color = FDColors.Info.copy(alpha = 0.1f),
                shape = FDShapes.Medium,
                border = BorderStroke(1.dp, FDColors.Info),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(FDSpacing.md), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.HourglassTop, null, tint = FDColors.Info, modifier = Modifier.size(18.dp))
                        Text("COMPROBANTE EN TRÁMITE ANTE SUNAT", style = FDType.Label.copy(fontWeight = FontWeight.Bold), color = FDColors.Info)
                    }
                    Text(
                        text = "El comprobante ya fue recibido por la pasarela (ID: ${doc.documentIdProveedor.ifBlank { "Asignado" }}). Esperando respuesta y CDR oficial.",
                        style = FDType.Caption,
                        color = FDColors.TextPrimary
                    )
                    FDBotonPrimario(
                        texto = if (state.enviandoDocId == doc.id) "Consultando en SUNAT..." else "CONSULTAR ESTADO EN SUNAT",
                        onClick = { onEnviar(doc) },
                        cargando = state.enviandoDocId == doc.id,
                        icono = Icons.Default.Refresh,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else if (doc.estadoEnvio == FacturacionDocumento.ESTADO_ACEPTADO) {
            Surface(
                color = FDColors.Success.copy(alpha = 0.1f),
                shape = FDShapes.Medium,
                border = BorderStroke(1.dp, FDColors.Success),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(FDSpacing.md), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.CheckCircle, null, tint = FDColors.Success, modifier = Modifier.size(18.dp))
                        Text("COMPROBANTE ACEPTADO POR SUNAT", style = FDType.Label.copy(fontWeight = FontWeight.Bold), color = FDColors.Success)
                    }
                    if (doc.pdfUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(doc.pdfUrl))
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    android.widget.Toast.makeText(context, "No se pudo abrir el visor de PDF: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
                                }
                            },
                            shape = FDShapes.Medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PictureAsPdf, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Descargar PDF Oficial Firmado")
                        }
                    }
                    if (doc.cdrUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(doc.cdrUrl))
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    android.widget.Toast.makeText(context, "No se pudo descargar el CDR: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
                                }
                            },
                            shape = FDShapes.Medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Download, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Descargar Constancia CDR (XML)")
                        }
                    }
                    if (doc.pdfUrl.isBlank() && doc.cdrUrl.isBlank()) {
                        Text(
                            text = "⚠️ Constancia digital no disponible en el servidor (falta CDR/PDF).",
                            style = FDType.Caption.copy(fontWeight = FontWeight.SemiBold),
                            color = FDColors.Warning
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = FDColors.Border)

        // Datos del receptor
        Text("DATOS DEL RECEPTOR", style = FDType.Label.copy(fontWeight = FontWeight.Bold), color = FDColors.TextTertiary)
        Surface(color = FDColors.Background, shape = FDShapes.Medium, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(FDSpacing.md), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Razón / Nombre: ${doc.clienteNombre}", style = FDType.BodySmall.copy(fontWeight = FontWeight.SemiBold))
                Text("Documento: ${doc.clienteTipoDoc} ${doc.clienteNumeroDoc.ifBlank { "(Sin documento)" }}", style = FDType.Caption, color = FDColors.TextSecondary)
            }
        }

        // Datos fiscales
        Text("DATOS FISCALES", style = FDType.Label.copy(fontWeight = FontWeight.Bold), color = FDColors.TextTertiary)
        Surface(color = FDColors.Background, shape = FDShapes.Medium, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(FDSpacing.md), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Serie: ${doc.serie}", style = FDType.Caption)
                Text("Correlativo: ${doc.correlativo}", style = FDType.Caption)
                Text("Monto Total: S/ ${String.format(Locale.US, "%.2f", doc.total)}", style = FDType.Body.copy(fontWeight = FontWeight.Bold))
                if (doc.documentIdProveedor.isNotBlank()) {
                    Text("APISUNAT ID: ${doc.documentIdProveedor}", style = FDType.Caption.copy(fontSize = 11.sp), color = FDColors.TextTertiary)
                }
                if (doc.responseTimeMs > 0L) {
                    Text("Tiempo de respuesta: ${doc.responseTimeMs} ms", style = FDType.Caption.copy(fontSize = 10.sp), color = FDColors.TextTertiary)
                }
            }
        }

        // Venta vinculada
        if (doc.ventaId.isNotBlank()) {
            Text("VENTA DE ORIGEN (POS)", style = FDType.Label.copy(fontWeight = FontWeight.Bold), color = FDColors.TextTertiary)
            if (state.cargandoVentaVinculada) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            } else if (state.ventaVinculada != null) {
                val v = state.ventaVinculada
                Surface(color = FDColors.Background, shape = FDShapes.Medium, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(FDSpacing.md), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Venta ID: ${v.id}", style = FDType.Caption.copy(fontWeight = FontWeight.Bold))
                        Text("Cajero: ${v.cajeroNombre}", style = FDType.Caption)
                        Text("Estado Fiscal en Venta: ${v.estadoFiscal}", style = FDType.Caption.copy(fontWeight = FontWeight.Bold))
                        Text("Ítems vendidos (${v.items.size}):", style = FDType.Caption.copy(fontWeight = FontWeight.SemiBold))
                        v.items.forEach { item ->
                            Text("• ${item.cantidad}x ${item.nombreProducto} (S/ ${String.format(Locale.US, "%.2f", item.subtotal)})", style = FDType.Caption)
                        }
                    }
                }
            } else {
                Text("No se pudo cargar la venta vinculada.", style = FDType.Caption, color = FDColors.TextTertiary)
            }
        }

        // ── HISTORIAL Y TIMELINE DEL COMPROBANTE (F5-D) ──
        Text("HISTORIAL DEL DOCUMENTO", style = FDType.Label.copy(fontWeight = FontWeight.Bold), color = FDColors.TextTertiary)
        Surface(color = FDColors.Background, shape = FDShapes.Medium, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(FDSpacing.md), verticalArrangement = Arrangement.spacedBy(FDSpacing.md)) {
                // Evento 1: Venta registrada en POS
                val fechaVentaStr = if (doc.fechaMs > 0L) {
                    SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.US).format(Date(doc.fechaMs))
                } else "Fecha no registrada"
                val cajeroNombre = state.ventaVinculada?.cajeroNombre?.ifBlank { "Personal de farmacia" } ?: "Personal de farmacia"

                TimelineItem(
                    icono = Icons.Default.ShoppingCart,
                    color = FDColors.Primary,
                    titulo = "Operación registrada en el POS",
                    subtitulo = "$fechaVentaStr • Cajero: $cajeroNombre"
                )

                // Evento 2: Stock y Caja (verdad física y contable según tipo de documento)
                val (tituloStockCaja, subtituloStockCaja) = when (doc.tipo.uppercase()) {
                    "NOTA_CREDITO" -> Pair(
                        "Stock reintegrado al inventario",
                        "Ingreso kardex por devolución y reembolso registrado"
                    )
                    "COMUNICACION_BAJA" -> Pair(
                        "Venta anulada en el sistema",
                        "Stock y cobro en caja revertidos"
                    )
                    else -> Pair(
                        "Stock descontado del inventario",
                        "Salida kardex confirmada y cobro registrado en caja"
                    )
                }

                TimelineItem(
                    icono = Icons.Default.Inventory2,
                    color = FDColors.Primary,
                    titulo = tituloStockCaja,
                    subtitulo = subtituloStockCaja
                )

                // Evento 3: Intentos de transmisión fiscal a SUNAT
                if (doc.historialIntentos.isNotEmpty()) {
                    doc.historialIntentos.forEachIndexed { idx, intento ->
                        val estado = intento["estado"] as? String ?: "PENDIENTE"
                        val error = intento["error"] as? String ?: ""
                        val motivo = intento["motivo"] as? String ?: ""
                        val duracionMs = (intento["duracionMs"] as? Number)?.toLong() ?: 0L
                        val fechaIntentoMs = (intento["fechaMs"] as? Number)?.toLong() ?: 0L
                        val horaStr = if (fechaIntentoMs > 0L) {
                            SimpleDateFormat("dd/MM HH:mm:ss", Locale.US).format(Date(fechaIntentoMs))
                        } else "Intento ${idx + 1}"

                        val (colorIntento, labelIntento, iconoIntento) = when (estado) {
                            FacturacionDocumento.ESTADO_ACEPTADO -> Triple(FDColors.Success, "Aceptado por SUNAT", Icons.Default.CheckCircle)
                            FacturacionDocumento.ESTADO_RECHAZADO -> Triple(FDColors.Error, "Rechazado por SUNAT", Icons.Default.Cancel)
                            FacturacionDocumento.ESTADO_ENVIADO -> Triple(FDColors.Warning, "Enviado (en validación)", Icons.Default.HourglassEmpty)
                            else -> Triple(FDColors.Warning, "En cola para reintento", Icons.Default.Sync)
                        }

                        val detalleIntento = when {
                            motivo.isNotBlank() -> motivo
                            error.isNotBlank() -> error
                            duracionMs > 0L -> "Respuesta en ${duracionMs} ms"
                            else -> "Trámite fiscal ejecutado"
                        }

                        TimelineItem(
                            icono = iconoIntento,
                            color = colorIntento,
                            titulo = "$horaStr • $labelIntento",
                            subtitulo = if (duracionMs > 0L) "$detalleIntento (${duracionMs} ms)" else detalleIntento
                        )
                    }
                } else if (doc.estadoEnvio == FacturacionDocumento.ESTADO_PENDIENTE) {
                    TimelineItem(
                        icono = Icons.Default.HourglassEmpty,
                        color = FDColors.Warning,
                        titulo = "En cola de envío",
                        subtitulo = if (doc.ultimoError.isNotBlank()) "Último reporte: ${doc.ultimoError}" else "Se reintentará automáticamente al tener conexión con SUNAT"
                    )
                } else if (doc.estadoEnvio == FacturacionDocumento.ESTADO_ACEPTADO) {
                    TimelineItem(
                        icono = Icons.Default.CheckCircle,
                        color = FDColors.Success,
                        titulo = "Aceptado por SUNAT",
                        subtitulo = if (doc.responseTimeMs > 0L) "Respuesta en ${doc.responseTimeMs} ms con constancia CDR" else "Constancia CDR generada"
                    )
                }
            }
        }
    }
}

@Composable
fun TimelineItem(
    icono: ImageVector,
    color: Color,
    titulo: String,
    subtitulo: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FDSpacing.sm),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(24.dp)
                .background(color.copy(alpha = 0.12f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icono, null, tint = color, modifier = Modifier.size(14.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(titulo, style = FDType.Caption.copy(fontWeight = FontWeight.Bold), color = FDColors.TextPrimary)
            Text(subtitulo, style = FDType.Caption.copy(fontSize = 11.sp), color = FDColors.TextSecondary)
        }
    }
}
