package com.app.administradorfarmadon.facturacionelectronica.ui.componentes

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.facturacion.documentos.logica.FacturacionDocumentosUiState
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AvisoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoVacioApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaValorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.GrupoFichaApple
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Panel lateral de inspección y detalle legal de un comprobante electrónico seleccionado.
 *
 * Muestra el estado ante SUNAT, opciones de descarga de CDR y PDF oficial,
 * desglose de importes con símbolo monetario de contrato (Freno F3), ítems de la
 * venta de origen y la línea de tiempo completa de auditoría e intentos de
 * transmisión, con el aspecto de iOS: tarjetas agrupadas sobre fondo gris.
 *
 * @param doc Documento fiscal a inspeccionar o null si no hay selección activa.
 * @param state Estado global de la bandeja fiscal con información de venta vinculada y transmisiones.
 * @param onEnviar Callback para detonar la transmisión o consulta del estado ante SUNAT.
 * @param onCerrar Callback para cerrar el panel de detalle.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun PanelDetalleDocumento(
    doc: FacturacionDocumento?,
    state: FacturacionDocumentosUiState,
    onEnviar: (FacturacionDocumento) -> Unit,
    onCerrar: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (doc == null) {
        Box(contentAlignment = Alignment.Center, modifier = modifier.fillMaxSize()) {
            EstadoVacioApple(
                icono = Icons.Default.Info,
                titulo = "Ningún comprobante seleccionado",
                detalle = "Toca un comprobante de la lista para ver su detalle legal, los importes y la venta de origen."
            )
        }
        return
    }

    val context = LocalContext.current
    val scroll = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = doc.numeroCompleto.ifBlank { "${doc.serie}-${doc.correlativo}" },
                    style = EstiloApple.tituloSeccion.copy(fontSize = 19.sp),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Tipo: ${doc.tipo}",
                    style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary
                )
            }
            IconButton(onClick = onCerrar) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Cerrar",
                    tint = FDColors.TextSecondary
                )
            }
        }

        BadgeEstadoDoc(estado = doc.estadoEnvio, numeroQuemado = doc.numeroQuemado)

        // ── ACCIONES Y AVISOS DE LA MÁQUINA DE ESTADOS SUNAT (F4 / F5-E) ──
        if (doc.numeroQuemado || doc.estadoEnvio == FacturacionDocumento.ESTADO_RECHAZADO) {
            val motivoReal = doc.motivo.ifBlank { doc.ultimoError }
            AvisoApple(
                icono = Icons.Default.Cancel,
                colorIcono = EstiloApple.rojo,
                titulo = "Documento rechazado por SUNAT",
                texto = if (motivoReal.isNotBlank()) {
                    "Motivo: $motivoReal. Este número no se reutilizará automáticamente."
                } else {
                    "Este comprobante no fue aceptado. Revisa el motivo. El número no se reutilizará automáticamente."
                }
            )
        } else if (doc.estadoEnvio == FacturacionDocumento.ESTADO_PENDIENTE) {
            if (doc.ultimoError.isNotBlank()) {
                AvisoApple(
                    icono = Icons.Default.WarningAmber,
                    colorIcono = EstiloApple.ambar,
                    titulo = "En cola para reintento",
                    texto = doc.ultimoError
                )
            }
            BotonPastilla(
                texto = if (state.enviandoDocId == doc.id) "Enviando a SUNAT…" else "Enviar ahora a SUNAT",
                onClick = { onEnviar(doc) },
                icono = Icons.Default.CloudUpload,
                principal = true,
                cargando = state.enviandoDocId == doc.id,
                modifier = Modifier.fillMaxWidth()
            )
        } else if (doc.estadoEnvio == FacturacionDocumento.ESTADO_ENVIADO) {
            AvisoApple(
                icono = Icons.Default.HourglassTop,
                colorIcono = EstiloApple.acento,
                titulo = "Comprobante en trámite ante SUNAT",
                texto = "Ya fue recibido por la pasarela (ID: ${doc.documentIdProveedor.ifBlank { "Asignado" }}). Se está esperando la respuesta y el CDR oficial."
            )
            BotonPastilla(
                texto = if (state.enviandoDocId == doc.id) "Consultando en SUNAT…" else "Consultar estado en SUNAT",
                onClick = { onEnviar(doc) },
                icono = Icons.Default.Refresh,
                cargando = state.enviandoDocId == doc.id,
                modifier = Modifier.fillMaxWidth()
            )
        } else if (doc.estadoEnvio == FacturacionDocumento.ESTADO_ACEPTADO) {
            AvisoApple(
                icono = Icons.Default.CheckCircle,
                colorIcono = EstiloApple.verde,
                titulo = "Comprobante aceptado por SUNAT",
                texto = if (doc.pdfUrl.isNotBlank() || doc.cdrUrl.isNotBlank()) {
                    "Puedes descargar la constancia oficial firmado o el CDR (XML) del comprobante."
                } else {
                    "La constancia digital todavía no está disponible en el servidor."
                }
            )
            if (doc.pdfUrl.isNotBlank()) {
                BotonPastilla(
                    texto = "Descargar PDF oficial firmado",
                    onClick = {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(doc.pdfUrl))
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            android.widget.Toast.makeText(context, "No se pudo abrir el visor de PDF: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
                        }
                    },
                    icono = Icons.Default.PictureAsPdf,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (doc.cdrUrl.isNotBlank()) {
                BotonPastilla(
                    texto = "Descargar constancia CDR (XML)",
                    onClick = {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(doc.cdrUrl))
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            android.widget.Toast.makeText(context, "No se pudo descargar el CDR: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
                        }
                    },
                    icono = Icons.Default.Download,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Datos del receptor
        GrupoFichaApple(titulo = "Datos del receptor") {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                FilaValorApple(
                    etiqueta = "Razón / nombre",
                    valor = doc.clienteNombre.ifBlank { "Cliente ocasional" }
                )
                FilaValorApple(
                    etiqueta = "Documento",
                    valor = "${doc.clienteTipoDoc} ${doc.clienteNumeroDoc.ifBlank { "(sin documento)" }}"
                )
            }
        }

        // Datos fiscales
        GrupoFichaApple(titulo = "Datos fiscales") {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                FilaValorApple(etiqueta = "Serie", valor = doc.serie)
                FilaValorApple(etiqueta = "Correlativo", valor = doc.correlativo.toString())
                val simboloDoc = doc.monedaSimbolo.ifBlank { "S/" }
                FilaValorApple(
                    etiqueta = "Monto total",
                    valor = "$simboloDoc ${String.format(Locale.US, "%.2f", doc.total)}"
                )
                if (doc.documentIdProveedor.isNotBlank()) {
                    FilaValorApple(etiqueta = "ID APISUNAT", valor = doc.documentIdProveedor)
                }
                if (doc.responseTimeMs > 0L) {
                    FilaValorApple(etiqueta = "Tiempo de respuesta", valor = "${doc.responseTimeMs} ms")
                }
            }
        }

        // Venta vinculada
        if (doc.ventaId.isNotBlank()) {
            GrupoFichaApple(titulo = "Venta de origen (POS)") {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    if (state.cargandoVentaVinculada) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else if (state.ventaVinculada != null) {
                        val v = state.ventaVinculada
                        val simboloVenta = v.simbolo.ifBlank { doc.monedaSimbolo.ifBlank { "S/" } }
                        FilaValorApple(etiqueta = "Venta", valor = v.id)
                        FilaValorApple(etiqueta = "Cajero", valor = v.cajeroNombre.ifBlank { "Personal de farmacia" })
                        FilaValorApple(etiqueta = "Estado fiscal", valor = v.estadoFiscal)
                        if (v.items.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Ítems vendidos (${v.items.size})",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FDColors.TextTertiary
                                )
                            )
                            v.items.forEach { item ->
                                Text(
                                    text = "${item.cantidad}× ${item.nombreProducto} · $simboloVenta ${String.format(Locale.US, "%.2f", item.subtotal)}",
                                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                                    color = FDColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "No se pudo cargar la venta vinculada.",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                            color = FDColors.TextTertiary
                        )
                    }
                }
            }
        }

        // ── HISTORIAL Y TIMELINE DEL COMPROBANTE (F5-D) ──
        GrupoFichaApple(titulo = "Historial del documento") {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                // Evento 1: Venta registrada en POS
                val fechaVentaStr = if (doc.fechaMs > 0L) {
                    SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.US).format(Date(doc.fechaMs))
                } else "Fecha no registrada"
                val cajeroNombre = state.ventaVinculada?.cajeroNombre?.ifBlank { "Personal de farmacia" } ?: "Personal de farmacia"

                TimelineItem(
                    icono = Icons.Default.ShoppingCart,
                    color = EstiloApple.acento,
                    titulo = "Operación registrada en el POS",
                    subtitulo = "$fechaVentaStr · Cajero: $cajeroNombre"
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
                    color = EstiloApple.acento,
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
                            FacturacionDocumento.ESTADO_ACEPTADO -> Triple(EstiloApple.verde, "Aceptado por SUNAT", Icons.Default.CheckCircle)
                            FacturacionDocumento.ESTADO_RECHAZADO -> Triple(EstiloApple.rojo, "Rechazado por SUNAT", Icons.Default.Cancel)
                            FacturacionDocumento.ESTADO_ENVIADO -> Triple(EstiloApple.ambar, "Enviado (en validación)", Icons.Default.HourglassEmpty)
                            else -> Triple(EstiloApple.ambar, "En cola para reintento", Icons.Default.Sync)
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
                            titulo = "$horaStr · $labelIntento",
                            subtitulo = if (duracionMs > 0L) "$detalleIntento (${duracionMs} ms)" else detalleIntento
                        )
                    }
                } else if (doc.estadoEnvio == FacturacionDocumento.ESTADO_PENDIENTE) {
                    TimelineItem(
                        icono = Icons.Default.HourglassEmpty,
                        color = EstiloApple.ambar,
                        titulo = "En cola de envío",
                        subtitulo = if (doc.ultimoError.isNotBlank()) "Último reporte: ${doc.ultimoError}" else "Se reintentará automáticamente al tener conexión con SUNAT"
                    )
                } else if (doc.estadoEnvio == FacturacionDocumento.ESTADO_ACEPTADO) {
                    TimelineItem(
                        icono = Icons.Default.CheckCircle,
                        color = EstiloApple.verde,
                        titulo = "Aceptado por SUNAT",
                        subtitulo = if (doc.responseTimeMs > 0L) "Respuesta en ${doc.responseTimeMs} ms con constancia CDR" else "Constancia CDR generada"
                    )
                }
            }
        }
    }
}

/**
 * Componente atómico de línea de tiempo para eventos en el ciclo de vida del comprobante fiscal.
 *
 * @param icono Icono representativo del hito registrado.
 * @param color Color semántico asignado al evento.
 * @param titulo Título principal legible del hito.
 * @param subtitulo Descripción circunstancial o técnica del evento.
 */
@Composable
fun TimelineItem(
    icono: ImageVector,
    color: Color,
    titulo: String,
    subtitulo: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(14.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titulo,
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary
            )
            Text(
                text = subtitulo,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = FDColors.TextSecondary
            )
        }
    }
}
