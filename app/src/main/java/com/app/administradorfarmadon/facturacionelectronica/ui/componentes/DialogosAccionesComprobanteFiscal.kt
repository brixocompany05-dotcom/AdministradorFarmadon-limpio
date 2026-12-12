package com.app.administradorfarmadon.facturacionelectronica.ui.componentes

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.Download
import compose.icons.feathericons.ExternalLink
import compose.icons.feathericons.Eye
import compose.icons.feathericons.FileText
import compose.icons.feathericons.Mail
import compose.icons.feathericons.Send
import compose.icons.feathericons.Share2
import compose.icons.feathericons.X
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.facturacion.configuracion.datos.EmisorFiscal
import com.app.administradorfarmadon.facturacion.envio.datos.FacturacionPayloadBuilder
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DialogoHojaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SelectorSegmentadoApple
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.ventas.compartido.logica.CatalogoMotivosCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class CanalCompartirFiscal { WHATSAPP, EMAIL }

/**
 * Modal Apple HIG Dark Bento para generar, guardar en Descargas y previsualizar o abrir los
 * archivos del comprobante (PDF Ticket 80mm, PDF Formato A4, XML UBL 2.1 y CDR SUNAT).
 */
@Composable
fun DialogoDescargaDocumentosFiscales(
    context: Context,
    doc: FacturacionDocumento,
    venta: Venta?,
    emisor: EmisorFiscal?,
    desglose: FacturacionPayloadBuilder.DesgloseIgv,
    etiquetaImpuesto: String,
    nombreSede: String,
    onAbrirUrl: (String) -> Unit,
    onCerrar: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val numDoc = doc.numeroCompleto.ifBlank { "${doc.serie}-${doc.correlativo}" }

    var formatoGenerando by remember { mutableStateOf<FormatoPdfFiscal?>(null) }
    var pdfResultado by remember { mutableStateOf<ResultadoPdfFiscal?>(null) }
    var mostrarVisorPdf by remember { mutableStateOf(false) }
    var errorDescarga by remember { mutableStateOf<String?>(null) }

    fun lanzarPdf(formato: FormatoPdfFiscal, abrirInmediato: Boolean = false) {
        if (formatoGenerando != null) return
        formatoGenerando = formato
        errorDescarga = null
        scope.launch {
            val res = GeneradorPdfComprobanteFiscal.generarComprobantePdf(
                context = context,
                doc = doc,
                venta = venta,
                emisor = emisor,
                desglose = desglose,
                etiquetaImpuesto = etiquetaImpuesto,
                nombreSede = nombreSede,
                formato = formato,
                guardarEnDescargas = true
            )
            formatoGenerando = null
            res.fold(
                onSuccess = { resultado ->
                    pdfResultado = resultado
                    if (abrirInmediato) {
                        val abrioExterno = intentarAbrirPdfExterno(context, resultado.uriCompartir)
                        if (!abrioExterno) {
                            mostrarVisorPdf = true
                        }
                    } else {
                        mostrarVisorPdf = true
                    }
                },
                onFailure = { e ->
                    errorDescarga = "No se pudo generar el PDF: ${e.message ?: "error inesperado"}"
                }
            )
        }
    }

    DialogoHojaApple(
        onDismissRequest = onCerrar,
        anchoMaximo = if (mostrarVisorPdf) 680.dp else 560.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(EstiloApple.acento.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FeatherIcons.Download,
                        contentDescription = null,
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = "Descargar comprobante · $numDoc",
                        style = EstiloApple.tituloSeccion.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = EstiloApple.textoTitulo
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Genera PDF real en Descargas o abre constancias SUNAT",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp, color = EstiloApple.textoMuted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                onClick = onCerrar,
                shape = CircleShape,
                color = EstiloApple.fondoPista
            ) {
                Icon(
                    imageVector = FeatherIcons.X,
                    contentDescription = "Cerrar",
                    tint = EstiloApple.textoSecundario,
                    modifier = Modifier
                        .padding(6.dp)
                        .size(16.dp)
                )
            }
        }

        if (mostrarVisorPdf && pdfResultado != null) {
            VisorPdfIntegradoCard(
                resultado = pdfResultado!!,
                onAbrirAppExterna = {
                    if (!intentarAbrirPdfExterno(context, pdfResultado!!.uriCompartir)) {
                        Toast.makeText(context, "Visor integrado activo (no hay lector PDF externo instalado).", Toast.LENGTH_SHORT).show()
                    }
                },
                onVolverLista = { mostrarVisorPdf = false }
            )
        } else {
            pdfResultado?.let { ok ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EstiloApple.fondoSubbloque,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = FeatherIcons.CheckCircle,
                            contentDescription = null,
                            tint = EstiloApple.verde,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Guardado en Descargas/Viora",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EstiloApple.textoTitulo
                                )
                            )
                            Text(
                                text = "${ok.nombreArchivo} (${(ok.tamanoBytes / 1024L).coerceAtLeast(1)} KB)",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 11.sp,
                                    color = EstiloApple.textoSecundario
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            onClick = { mostrarVisorPdf = true },
                            shape = RoundedCornerShape(99.dp),
                            color = EstiloApple.acento.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "Ver PDF",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EstiloApple.acento
                                ),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            errorDescarga?.let { msgErr ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EstiloApple.fondoSubbloque,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(FeatherIcons.AlertCircle, null, tint = EstiloApple.rojo, modifier = Modifier.size(16.dp))
                        Text(
                            text = msgErr,
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp, color = EstiloApple.textoTitulo)
                        )
                    }
                }
            }

            FilaArchivoFiscalBento(
                titulo = "Representación Impresa · Ticket 80mm",
                subtitulo = "Genera el comprobante térmico PDF listo para imprimir o guardar",
                icono = FeatherIcons.FileText,
                acento = EstiloApple.acento,
                cargando = formatoGenerando == FormatoPdfFiscal.TICKET_80MM,
                etiquetaDerecha = "Generar",
                onClick = { lanzarPdf(FormatoPdfFiscal.TICKET_80MM) }
            )

            FilaArchivoFiscalBento(
                titulo = "Representación Impresa · Formato A4",
                subtitulo = "Hoja A4 oficial con recuadro RUC, desglose de IGV y QR SUNAT",
                icono = FeatherIcons.FileText,
                acento = EstiloApple.indigo,
                cargando = formatoGenerando == FormatoPdfFiscal.HOJA_A4,
                etiquetaDerecha = "Generar",
                onClick = { lanzarPdf(FormatoPdfFiscal.HOJA_A4) }
            )

            if (doc.pdfUrl.isNotBlank()) {
                FilaArchivoFiscalBento(
                    titulo = "PDF oficial en línea (OSE)",
                    subtitulo = "Abrir PDF alojado por el proveedor APISUNAT",
                    icono = FeatherIcons.ExternalLink,
                    acento = EstiloApple.verde,
                    cargando = false,
                    etiquetaDerecha = "Abrir",
                    onClick = { onAbrirUrl(doc.pdfUrl) }
                )
            }

            if (doc.xmlUrl.isNotBlank()) {
                FilaArchivoFiscalBento(
                    titulo = "Comprobante UBL 2.1 (.XML firmado)",
                    subtitulo = "Archivo XML oficial firmado con certificado digital",
                    icono = FeatherIcons.Download,
                    acento = EstiloApple.turquesa,
                    cargando = false,
                    etiquetaDerecha = "Descargar",
                    onClick = { onAbrirUrl(doc.xmlUrl) }
                )
            }

            if (doc.cdrUrl.isNotBlank()) {
                FilaArchivoFiscalBento(
                    titulo = "Constancia de Recepción SUNAT (.CDR)",
                    subtitulo = "ZIP/XML oficial validado por SUNAT (Código 0)",
                    icono = FeatherIcons.CheckCircle,
                    acento = EstiloApple.verde,
                    cargando = false,
                    etiquetaDerecha = "Descargar",
                    onClick = { onAbrirUrl(doc.cdrUrl) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            BotonPastilla(texto = "Cerrar", onClick = onCerrar)
        }
    }
}

@Composable
private fun VisorPdfIntegradoCard(
    resultado: ResultadoPdfFiscal,
    onAbrirAppExterna: () -> Unit,
    onVolverLista: () -> Unit
) {
    var bitmapPagina by remember(resultado.fileCache.absolutePath) { mutableStateOf<Bitmap?>(null) }

    DisposableEffect(resultado.fileCache.absolutePath) {
        var renderer: PdfRenderer? = null
        var fd: ParcelFileDescriptor? = null
        var bmp: Bitmap? = null
        try {
            fd = ParcelFileDescriptor.open(resultado.fileCache, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(fd)
            if (renderer.pageCount > 0) {
                val page = renderer.openPage(0)
                val escala = 2
                bmp = Bitmap.createBitmap(
                    (page.width * escala).coerceAtLeast(1),
                    (page.height * escala).coerceAtLeast(1),
                    Bitmap.Config.ARGB_8888
                )
                bmp.eraseColor(android.graphics.Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()
                bitmapPagina = bmp
            }
        } catch (_: Exception) {
        }
        onDispose {
            try { renderer?.close() } catch (_: Exception) {}
            try { fd?.close() } catch (_: Exception) {}
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = EstiloApple.fondoSubbloque,
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(FeatherIcons.Eye, null, tint = EstiloApple.verde, modifier = Modifier.size(16.dp))
                    Text(
                        text = "${resultado.nombreArchivo} · Guardado en Descargas",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EstiloApple.verde
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BotonPastilla(texto = "Abrir app", onClick = onAbrirAppExterna)
                    BotonPastilla(texto = "Formatos", onClick = onVolverLista)
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = EstiloApple.fondoSubbloque,
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                val bmp = bitmapPagina
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Vista previa PDF ${resultado.nombreArchivo}",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth()
                    )
                } else {
                    CargaApple(size = 24.dp, strokeWidth = 2.5.dp)
                }
            }
        }
    }
}

@Composable
private fun FilaArchivoFiscalBento(
    titulo: String,
    subtitulo: String,
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    acento: Color,
    cargando: Boolean,
    etiquetaDerecha: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = { if (!cargando) onClick() },
        shape = RoundedCornerShape(14.dp),
        color = EstiloApple.fondoSubbloque,
        border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(acento.copy(alpha = 0.13f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icono, null, tint = acento, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titulo,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EstiloApple.textoTitulo
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitulo,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 11.5.sp,
                        color = EstiloApple.textoMuted
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (cargando) {
                CargaApple(size = 18.dp, strokeWidth = 2.dp)
            } else {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = acento.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = etiquetaDerecha,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = acento
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

/**
 * Modal Apple HIG Dark Bento para enviar comprobantes por WhatsApp o Correo Electrónico
 * con teclado táctil integrado (cero IME intrusivo) y adjunto PDF real.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DialogoCompartirComprobanteApple(
    context: Context,
    doc: FacturacionDocumento,
    venta: Venta?,
    emisor: EmisorFiscal?,
    desglose: FacturacionPayloadBuilder.DesgloseIgv,
    etiquetaImpuesto: String,
    nombreSede: String,
    simbolo: String,
    onCerrar: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val numDoc = doc.numeroCompleto.ifBlank { "${doc.serie}-${doc.correlativo}" }
    val razonSocial = emisor?.razonSocial?.takeIf { it.isNotBlank() } ?: SessionManager.farmaciaNombre
    val ruc = emisor?.ruc?.takeIf { it.isNotBlank() } ?: SessionManager.farmaciaRuc

    var canal by rememberSaveable { mutableStateOf(CanalCompartirFiscal.WHATSAPP) }
    var telefono by rememberSaveable(doc.id) { mutableStateOf("") }
    var correo by rememberSaveable(doc.id) { mutableStateOf("") }
    var formatoPdf by rememberSaveable { mutableStateOf(FormatoPdfFiscal.TICKET_80MM) }
    var generandoEnvio by remember { mutableStateOf(false) }
    var errorLocal by remember { mutableStateOf<String?>(null) }

    val resumenTexto = remember(doc.id, razonSocial, ruc, simbolo) {
        val fecha = if (doc.fechaMs > 0L) {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date(doc.fechaMs))
        } else "—"
        buildString {
            if (razonSocial.isNotBlank()) appendLine("*$razonSocial*")
            if (ruc.isNotBlank()) appendLine("RUC: $ruc")
            appendLine("${tituloTicketUpper(doc.tipo)} *$numDoc*")
            appendLine("Sede: $nombreSede")
            appendLine("Fecha: $fecha")
            appendLine("Cliente: ${doc.clienteNombre.ifBlank { "Consumidor Final" }}")
            appendLine("Total: $simbolo ${MonedaHelper.formatearNumero(doc.total)}")
            if (doc.xmlUrl.isNotBlank()) appendLine("XML SUNAT: ${doc.xmlUrl}")
            if (doc.cdrUrl.isNotBlank()) appendLine("CDR SUNAT: ${doc.cdrUrl}")
        }.trim()
    }

    DialogoHojaApple(
        onDismissRequest = onCerrar,
        anchoMaximo = 740.dp
    ) {
        // Cabecera
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(EstiloApple.verde.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FeatherIcons.Share2,
                        contentDescription = null,
                        tint = EstiloApple.verde,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = "Enviar comprobante al cliente",
                        style = EstiloApple.tituloSeccion.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = EstiloApple.textoTitulo
                        )
                    )
                    Text(
                        text = "$numDoc · $simbolo ${MonedaHelper.formatearNumero(doc.total)} · ${doc.clienteNombre.ifBlank { "Consumidor Final" }}",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp, color = EstiloApple.textoSecundario),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                onClick = onCerrar,
                shape = CircleShape,
                color = EstiloApple.fondoPista
            ) {
                Icon(
                    imageVector = FeatherIcons.X,
                    contentDescription = "Cerrar",
                    tint = EstiloApple.textoSecundario,
                    modifier = Modifier.padding(6.dp).size(16.dp)
                )
            }
        }

        SelectorSegmentadoApple(
            opciones = listOf(
                CanalCompartirFiscal.WHATSAPP to "WhatsApp",
                CanalCompartirFiscal.EMAIL to "Correo electrónico"
            ),
            seleccionado = canal,
            onSeleccionar = {
                canal = it
                errorLocal = null
            },
            modifier = Modifier.fillMaxWidth()
        )

        errorLocal?.let { msg ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = EstiloApple.fondoSubbloque,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(FeatherIcons.AlertCircle, null, tint = EstiloApple.rojo, modifier = Modifier.size(15.dp))
                    Text(
                        text = msg,
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp, color = EstiloApple.textoTitulo)
                    )
                }
            }
        }

        val tecladoEnPantalla by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()

        if (canal == CanalCompartirFiscal.WHATSAPP) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Izquierda: visor de número + mensaje + botones reales
                Column(
                    modifier = Modifier.weight(1.05f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = EstiloApple.fondoSubbloque,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "NÚMERO WHATSAPP DEL CLIENTE",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EstiloApple.textoMuted
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = EstiloApple.fondoPista
                                ) {
                                    Text(
                                        text = "+51",
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = EstiloApple.textoTitulo
                                        ),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                                BasicTextFieldAutoAjustable(
                                        value = telefono,
                                        onValueChange = { nuevo ->
                                            telefono = nuevo.filter { it.isDigit() }.take(11)
                                            errorLocal = null
                                        },
                                        singleLine = true,
                                        textStyle = EstiloApple.cuerpo.copy(
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                            color = EstiloApple.textoTitulo
                                        ),
                                        cursorBrush = SolidColor(EstiloApple.acento),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier
                                            .weight(1f)
                                            .vioraKeyboard(
                                                idCampo = "compartir_whatsapp_telefono",
                                                etiqueta = "Número WhatsApp",
                                                valorActual = telefono,
                                                modo = ModoTecladoViora.NUMERICO_ENTERO,
                                                alCambiarValor = { nuevo ->
                                                    telefono = nuevo.filter { it.isDigit() }.take(11)
                                                    errorLocal = null
                                                }
                                            ),
                                        decorationBox = { inner ->
                                            Box(contentAlignment = Alignment.CenterStart) {
                                                if (telefono.isBlank()) {
                                                    Text(
                                                        text = "Ingresa 9 dígitos…",
                                                        style = EstiloApple.cuerpo.copy(
                                                            fontSize = 19.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = EstiloApple.textoMuted
                                                        )
                                                    )
                                                }
                                                inner()
                                            }
                                        }
                                )
                            }
                        }
                    }

                    // Vista previa del mensaje
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = EstiloApple.fondoSubbloque,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = resumenTexto,
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.5.sp,
                                lineHeight = 14.sp,
                                color = EstiloApple.textoSecundario
                            ),
                            maxLines = 7,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(12.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Enviar chat directo por WhatsApp
                        Surface(
                            onClick = {
                                val limpio = telefono.filter { it.isDigit() }
                                if (limpio.length in 1..6) {
                                    errorLocal = "Ingresa un número celular válido (al menos 7 dígitos) o déjalo vacío para elegir contacto en WhatsApp."
                                    return@Surface
                                }
                                errorLocal = null
                                abrirWhatsAppMensaje(context, limpio, resumenTexto)
                            },
                            shape = RoundedCornerShape(99.dp),
                            color = EstiloApple.verde,
                            modifier = Modifier.weight(1f).height(42.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                            ) {
                                Icon(FeatherIcons.Send, null, tint = Color.White, modifier = Modifier.size(15.dp))
                                Text(
                                    text = "Enviar WhatsApp",
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        // Adjuntar PDF real por WhatsApp
                        Surface(
                            onClick = {
                                if (generandoEnvio) return@Surface
                                generandoEnvio = true
                                errorLocal = null
                                scope.launch {
                                    val res = GeneradorPdfComprobanteFiscal.generarComprobantePdf(
                                        context = context,
                                        doc = doc,
                                        venta = venta,
                                        emisor = emisor,
                                        desglose = desglose,
                                        etiquetaImpuesto = etiquetaImpuesto,
                                        nombreSede = nombreSede,
                                        formato = formatoPdf,
                                        guardarEnDescargas = false
                                    )
                                    generandoEnvio = false
                                    res.fold(
                                        onSuccess = { pdf ->
                                            compartirPdfEnWhatsApp(context, pdf.uriCompartir, resumenTexto)
                                        },
                                        onFailure = { e ->
                                            errorLocal = "No se pudo adjuntar el PDF: ${e.message}"
                                        }
                                    )
                                }
                            },
                            shape = RoundedCornerShape(99.dp),
                            color = EstiloApple.fondoPista,
                            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                            modifier = Modifier.height(42.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (generandoEnvio) {
                                    CargaApple(size = 14.dp, strokeWidth = 2.dp)
                                } else {
                                    Icon(FeatherIcons.FileText, null, tint = EstiloApple.acento, modifier = Modifier.size(15.dp))
                                }
                                Text(
                                    text = "Adjuntar PDF",
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = EstiloApple.textoTitulo
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

            }
        } else {
            // Modo Correo electrónico con teclado alfanumérico integrado y dominio en 1 toque
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EstiloApple.fondoSubbloque,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(FeatherIcons.Mail, null, tint = EstiloApple.acento, modifier = Modifier.size(18.dp))
                        BasicTextFieldAutoAjustable(
                                value = correo,
                                onValueChange = { nuevo ->
                                    correo = nuevo.filter { !it.isWhitespace() }
                                    errorLocal = null
                                },
                                singleLine = true,
                                textStyle = EstiloApple.cuerpo.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = EstiloApple.textoTitulo
                                ),
                                cursorBrush = SolidColor(EstiloApple.acento),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier
                                    .weight(1f)
                                    .vioraKeyboard(
                                        idCampo = "compartir_correo_destino",
                                        etiqueta = "Correo destino",
                                        valorActual = correo,
                                        modo = ModoTecladoViora.CREDENCIALES,
                                        alCambiarValor = { nuevo ->
                                            correo = nuevo.filter { !it.isWhitespace() }
                                            errorLocal = null
                                        }
                                    ),
                                decorationBox = { inner ->
                                    Box(contentAlignment = Alignment.CenterStart) {
                                        if (correo.isBlank()) {
                                            Text(
                                                text = "cliente@correo.com",
                                                style = EstiloApple.cuerpo.copy(
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = EstiloApple.textoMuted
                                                )
                                            )
                                        }
                                        inner()
                                    }
                                }
                        )
                        Text(
                            text = "CORREO DESTINO",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = EstiloApple.textoMuted
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("@gmail.com", "@hotmail.com", "@outlook.com", "@yahoo.com").forEach { dom ->
                            Surface(
                                onClick = {
                                    val prefijo = correo.substringBefore("@")
                                    correo = prefijo + dom
                                    errorLocal = null
                                },
                                shape = RoundedCornerShape(99.dp),
                                color = EstiloApple.fondoPista,
                                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                            ) {
                                Text(
                                    text = dom,
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = EstiloApple.acento
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.width(210.dp)) {
                        SelectorSegmentadoApple(
                            opciones = listOf(
                                FormatoPdfFiscal.TICKET_80MM to "PDF 80mm",
                                FormatoPdfFiscal.HOJA_A4 to "PDF A4"
                            ),
                            seleccionado = formatoPdf,
                            onSeleccionar = { formatoPdf = it }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BotonPastilla(
                        texto = if (generandoEnvio) "Preparando PDF…" else "Enviar correo con PDF adjunto",
                        icono = FeatherIcons.Mail,
                        principal = true,
                        cargando = generandoEnvio,
                        habilitado = !generandoEnvio,
                        onClick = {
                            val correoLimpio = correo.trim()
                            if (correoLimpio.isNotBlank() && (!correoLimpio.contains("@") || !correoLimpio.contains("."))) {
                                errorLocal = "El formato del correo electrónico no es válido."
                                return@BotonPastilla
                            }
                            generandoEnvio = true
                            scope.launch {
                                val res = GeneradorPdfComprobanteFiscal.generarComprobantePdf(
                                    context = context,
                                    doc = doc,
                                    venta = venta,
                                    emisor = emisor,
                                    desglose = desglose,
                                    etiquetaImpuesto = etiquetaImpuesto,
                                    nombreSede = nombreSede,
                                    formato = formatoPdf,
                                    guardarEnDescargas = false
                                )
                                generandoEnvio = false
                                res.fold(
                                    onSuccess = { pdf ->
                                        enviarPorCorreoConPdf(context, correoLimpio, "${tituloTicketUpper(doc.tipo)} $numDoc", resumenTexto, pdf.uriCompartir)
                                    },
                                    onFailure = { e -> errorLocal = "Error generando PDF: ${e.message}" }
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

/**
 * Modal Apple HIG Dark Bento para anular un comprobante o emitir Nota de Crédito Electrónica
 * en vivo desde Facturación Electrónica (con restitución de stock al lote y envío a SUNAT).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DialogoAnularNotaCreditoFiscal(
    doc: FacturacionDocumento,
    simbolo: String,
    procesando: Boolean,
    errorOperacion: String?,
    onConfirmar: (motivo: String, emitirNotaCredito: Boolean) -> Unit,
    onCerrar: () -> Unit
) {
    val num = doc.numeroCompleto.ifBlank { "${doc.serie}-${doc.correlativo}" }
    val esFactura = doc.tipo.equals("FACTURA", ignoreCase = true) || doc.serie.startsWith("F", ignoreCase = true)
    val evaluacionBaja = remember(doc.id, doc.estadoEnvio, doc.documentIdProveedor, doc.fechaMs) {
        com.app.administradorfarmadon.facturacion.datos.ReglaBajaSunatPeru.evaluarAnulacionBaja(
            doc = doc,
            ahoraMs = com.app.administradorfarmadon.compartido.logica.HoraServidor.ahoraMs()
        )
    }
    val soloNotaCredito = esFactura || !evaluacionBaja.bajaPermitida
    var emitirNotaCredito by rememberSaveable(doc.id, soloNotaCredito) { mutableStateOf(true) }
    val usarNotaCredito = emitirNotaCredito || soloNotaCredito
    var motivoSeleccionado by rememberSaveable(doc.id) {
        mutableStateOf(CatalogoMotivosCaja.MOTIVOS_ANULACION.first())
    }

    DialogoHojaApple(
        onDismissRequest = { if (!procesando) onCerrar() },
        anchoMaximo = 560.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(EstiloApple.rojo.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FeatherIcons.AlertTriangle,
                        contentDescription = null,
                        tint = EstiloApple.rojo,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column {
                    Text(
                        text = "Anular / Nota de Crédito",
                        style = EstiloApple.tituloSeccion.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = EstiloApple.textoTitulo
                        )
                    )
                    Text(
                        text = "$num · $simbolo ${MonedaHelper.formatearNumero(doc.total)} · ${doc.clienteNombre.ifBlank { "Consumidor Final" }}",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp, color = EstiloApple.textoSecundario),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!procesando) {
                Surface(
                    onClick = onCerrar,
                    shape = CircleShape,
                    color = EstiloApple.fondoPista
                ) {
                    Icon(
                        imageVector = FeatherIcons.X,
                        contentDescription = "Cerrar",
                        tint = EstiloApple.textoSecundario,
                        modifier = Modifier.padding(6.dp).size(16.dp)
                    )
                }
            }
        }

        if (!soloNotaCredito) {
            SelectorSegmentadoApple(
                opciones = listOf(
                    true to "Nota de Crédito Electrónica",
                    false to "Anulación / Baja SUNAT"
                ),
                seleccionado = emitirNotaCredito,
                onSeleccionar = { if (!procesando) emitirNotaCredito = it },
                habilitado = !procesando,
                modifier = Modifier.fillMaxWidth()
            )
        } else if (!esFactura && !evaluacionBaja.bajaPermitida) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EstiloApple.fondoSubbloque,
                border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = evaluacionBaja.mensajeBloqueo
                        ?: "Plazo SUNAT vencido (más de 7 días calendario). Solo procede Nota de Crédito Electrónica (07).",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = EstiloApple.textoTitulo
                    ),
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = EstiloApple.fondoSubbloque,
            border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
            modifier = Modifier.fillMaxWidth()
        ) {
            val textoImpacto = if (usarNotaCredito) {
                "Se emitirá una Nota de Crédito Electrónica (07) vinculada a $num ante SUNAT, retornando los productos al lote original si la venta sigue activa."
            } else {
                "Se registrará la anulación de $num y se enviará Comunicación de Baja ante SUNAT (si el turno sigue abierto, se ajusta caja y retorna el stock)."
            }
            Text(
                text = textoImpacto,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = EstiloApple.textoSecundario
                ),
                modifier = Modifier.padding(12.dp)
            )
        }

        Text(
            text = "MOTIVO TRIBUTARIO DE ANULACIÓN",
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = EstiloApple.textoMuted
            )
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            CatalogoMotivosCaja.MOTIVOS_ANULACION.forEach { motivo ->
                val seleccionado = motivo == motivoSeleccionado
                Surface(
                    onClick = { if (!procesando) motivoSeleccionado = motivo },
                    shape = RoundedCornerShape(99.dp),
                    color = if (seleccionado) EstiloApple.rojo.copy(alpha = 0.16f) else EstiloApple.fondoSubbloque,
                    border = BorderStroke(
                        width = if (seleccionado) 1.5.dp else 0.5.dp,
                        color = if (seleccionado) EstiloApple.rojo else EstiloApple.bordeSubbloque
                    )
                ) {
                    Text(
                        text = motivo,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.5.sp,
                            fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (seleccionado) EstiloApple.rojo else EstiloApple.textoSecundario
                        ),
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                    )
                }
            }
        }

        errorOperacion?.let { msg ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = EstiloApple.fondoSubbloque,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(FeatherIcons.AlertCircle, null, tint = EstiloApple.rojo, modifier = Modifier.size(16.dp))
                    Text(
                        text = msg,
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp, color = EstiloApple.textoTitulo)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BotonPastilla(
                texto = "Cancelar",
                habilitado = !procesando,
                onClick = onCerrar
            )
            Surface(
                onClick = {
                    if (!procesando) onConfirmar(motivoSeleccionado, usarNotaCredito)
                },
                shape = RoundedCornerShape(99.dp),
                color = if (procesando) EstiloApple.rojo.copy(alpha = 0.55f) else EstiloApple.rojo
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (procesando) {
                        CargaApple(size = 14.dp, strokeWidth = 2.dp)
                        Text(
                            text = "Procesando SUNAT…",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        )
                    } else {
                        Text(
                            text = if (usarNotaCredito) "Emitir Nota de Crédito" else "Confirmar Anulación",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        )
                    }
                }
            }
        }
    }
}

private fun intentarAbrirPdfExterno(context: Context, uri: Uri): Boolean {
    return try {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pm = context.packageManager
        if (intent.resolveActivity(pm) != null) {
            context.startActivity(intent)
            true
        } else {
            false
        }
    } catch (_: Exception) {
        false
    }
}

private fun abrirWhatsAppMensaje(context: Context, telefonoDigitos: String, texto: String) {
    try {
        if (telefonoDigitos.isNotBlank()) {
            val numeroIntl = if (telefonoDigitos.startsWith("51") && telefonoDigitos.length >= 11) {
                telefonoDigitos
            } else {
                "51$telefonoDigitos"
            }
            val encoded = URLEncoder.encode(texto, "UTF-8")
            val uri = Uri.parse("https://wa.me/$numeroIntl?text=$encoded")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return
        }

        val pm = context.packageManager
        val paqueteWa = listOf("com.whatsapp", "com.whatsapp.w4b")
            .firstOrNull { pm.getLaunchIntentForPackage(it) != null }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, texto)
            if (paqueteWa != null) `package` = paqueteWa
        }
        if (paqueteWa != null) {
            context.startActivity(shareIntent)
        } else {
            context.startActivity(Intent.createChooser(shareIntent, "Enviar por WhatsApp"))
        }
    } catch (e: Exception) {
        Toast.makeText(context, "No se pudo abrir WhatsApp: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

private fun compartirPdfEnWhatsApp(context: Context, pdfUri: Uri, texto: String) {
    try {
        val pm = context.packageManager
        val paqueteWa = listOf("com.whatsapp", "com.whatsapp.w4b")
            .firstOrNull { pm.getLaunchIntentForPackage(it) != null }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, pdfUri)
            putExtra(Intent.EXTRA_TEXT, texto)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (paqueteWa != null) `package` = paqueteWa
        }
        if (paqueteWa != null) {
            context.startActivity(intent)
        } else {
            context.startActivity(Intent.createChooser(intent, "Enviar comprobante PDF"))
        }
    } catch (e: Exception) {
        Toast.makeText(context, "No se pudo adjuntar el PDF: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

private fun enviarPorCorreoConPdf(
    context: Context,
    destinatario: String,
    asunto: String,
    cuerpo: String,
    pdfUri: Uri
) {
    try {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            if (destinatario.isNotBlank()) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(destinatario))
            }
            putExtra(Intent.EXTRA_SUBJECT, asunto)
            putExtra(Intent.EXTRA_TEXT, cuerpo)
            putExtra(Intent.EXTRA_STREAM, pdfUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Enviar comprobante por correo"))
    } catch (e: Exception) {
        Toast.makeText(context, "No hay aplicación de correo disponible: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

private fun formatearTelefonoVisual(digitos: String): String {
    return digitos.chunked(3).joinToString(" ")
}
