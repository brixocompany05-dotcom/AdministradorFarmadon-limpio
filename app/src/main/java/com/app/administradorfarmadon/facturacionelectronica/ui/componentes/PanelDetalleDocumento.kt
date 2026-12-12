package com.app.administradorfarmadon.facturacionelectronica.ui.componentes

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.ImpresionTickets
import com.app.administradorfarmadon.facturacion.configuracion.logica.TraductorErroresSunat
import com.app.administradorfarmadon.facturacion.documentos.logica.FacturacionDocumentosUiState
import com.app.administradorfarmadon.facturacion.envio.datos.FacturacionPayloadBuilder
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoVacioApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.modelo.EmisorComprobante
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import compose.icons.FeatherIcons
import compose.icons.feathericons.ChevronLeft
import compose.icons.feathericons.Download
import compose.icons.feathericons.FileText
import compose.icons.feathericons.Printer
import compose.icons.feathericons.Send
import compose.icons.feathericons.Share2
import compose.icons.feathericons.Slash
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.round

/**
 * Inspector ejecutivo de un comprobante electrónico bajo estándar 2026+ (Apple HIG + M3E).
 *
 * Presenta en una hoja limpia sin tarjetas anidadas:
 * - Identidad del comprobante, estado con punto mínimo (`7.dp`) y cifras contables (`tnum`).
 * - Barra de acciones dedicada (`Enviar`, `Imprimir`, `PDF / XML`, `Compartir`, `Anular`).
 * - Diagnóstico claro si el envío fue observado o reemplazado.
 * - Vista previa térmica 80 mm en vivo.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PanelDetalleDocumento(
    doc: FacturacionDocumento?,
    state: FacturacionDocumentosUiState,
    isWide: Boolean = true,
    onEnviar: (FacturacionDocumento) -> Unit,
    onAnularComprobante: (
        doc: FacturacionDocumento,
        motivo: String,
        emitirNotaCredito: Boolean,
        onResultado: (Boolean, String) -> Unit
    ) -> Unit = { _, _, _, _ -> },
    onCerrar: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (doc == null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.padding(32.dp)
        ) {
            EstadoVacioApple(
                icono = FeatherIcons.FileText,
                titulo = "Selecciona un comprobante",
                detalle = "Toca una boleta, factura, nota de crédito o baja en la lista para revisar su detalle contable, descargar PDF/XML o imprimir el ticket."
            )
        }
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var imprimiendoTicket by remember { mutableStateOf(false) }
    var mostrarDescargaModal by remember { mutableStateOf(false) }
    var mostrarCompartirModal by remember { mutableStateOf(false) }
    var mostrarGuiaAnulacion by remember { mutableStateOf(false) }
    var errorAnulacionModal by remember(doc.id) { mutableStateOf<String?>(null) }

    val simbolo = doc.monedaSimbolo.ifBlank { "S/" }
    val venta = state.ventaVinculada
    val tasaRaw = venta?.impuestoTasa?.takeIf { it >= 0.0 }
        ?: SessionManager.impuestoTasa.takeIf { it >= 0.0 }
        ?: 18.0
    val tasaFiscal = if (tasaRaw > 0.0 && tasaRaw < 1.0) round(tasaRaw * 100.0) / 100.0 else tasaRaw
    val incluidoFiscal = venta?.impuestoIncluido ?: true
    val codigoImpuesto = venta?.impuestoCodigo?.ifBlank { SessionManager.impuestoCodigo } ?: "IGV"
    val etiquetaImpuesto = remember(codigoImpuesto, tasaFiscal) {
        FacturacionPayloadBuilder.etiquetaImpuesto(codigoImpuesto, tasaFiscal)
    }
    val desglose = remember(doc.total, tasaFiscal, incluidoFiscal) {
        FacturacionPayloadBuilder.calcularDesgloseIgv(doc.total, tasaFiscal, incluidoFiscal)
    }

    val fechaCorta = remember(doc.fechaMs) {
        if (doc.fechaMs > 0L) {
            SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale.US).format(Date(doc.fechaMs))
        } else "Fecha pendiente"
    }

    val estaEnviandoEste = state.enviandoDocId == doc.id
    val operacionEnCurso = state.enviandoDocId != null || state.enviandoLote
    val puedeEnviar = (doc.estadoEnvio == FacturacionDocumento.ESTADO_PENDIENTE ||
        doc.estadoEnvio == FacturacionDocumento.ESTADO_RECHAZADO) &&
        !doc.numeroQuemado &&
        doc.reemplazadoPorDocId.isBlank()
    val puedeMostrarAnular = doc.estadoEnvio != FacturacionDocumento.ESTADO_ANULADO &&
        doc.reemplazadoPorDocId.isBlank() &&
        !doc.tipo.equals("NOTA_CREDITO", ignoreCase = true) &&
        !doc.tipo.equals("COMUNICACION_BAJA", ignoreCase = true)

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Retroceso limpio únicamente en pantallas compactas
            if (!isWide) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        onClick = onCerrar,
                        shape = CircleShape,
                        color = EstiloApple.fondoTarjeta,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = FeatherIcons.ChevronLeft,
                                contentDescription = "Volver a comprobantes",
                                tint = EstiloApple.textoTitulo,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = "Detalle del comprobante",
                        style = EstiloApple.tituloSeccion.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EstiloApple.textoTitulo
                        )
                    )
                }
            }

            // Bloque superior de identidad contable + estado + acciones
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = nombreTipoComprobante(doc.tipo).uppercase(Locale.US),
                            style = EstiloApple.tituloGrupo.copy(
                                fontSize = 11.sp,
                                letterSpacing = 0.5.sp,
                                color = EstiloApple.textoMuted
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = doc.numeroCompleto.ifBlank { "${doc.serie}-${doc.correlativo}" },
                            style = EstiloApple.tituloGrande.copy(
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                                color = EstiloApple.textoTitulo
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val docClienteTexto = if (doc.clienteNumeroDoc.isNotBlank()) {
                            " · ${doc.clienteTipoDoc}: ${doc.clienteNumeroDoc}"
                        } else ""
                        Text(
                            text = "$fechaCorta · ${doc.clienteNombre.ifBlank { "Consumidor Final" }}$docClienteTexto",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.5.sp,
                                fontFeatureSettings = "tnum",
                                color = EstiloApple.textoSecundario
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    EstadoSunatIndicador(doc = doc)
                }

                // Tira contable de importe (Base · Impuesto · Total)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .clip(RoundedCornerShape(14.dp))
                        .background(EstiloApple.fondoSubbloque)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ColumnaCifraInspector(
                        etiqueta = "Base gravada",
                        valor = "$simbolo ${MonedaHelper.formatearNumero(desglose.baseGravada)}",
                        destacado = false,
                        modifier = Modifier.weight(1f)
                    )
                    VerticalDivider(
                        thickness = 0.5.dp,
                        color = EstiloApple.separador.copy(alpha = 0.45f),
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    ColumnaCifraInspector(
                        etiqueta = etiquetaImpuesto,
                        valor = "$simbolo ${MonedaHelper.formatearNumero(desglose.igv)}",
                        destacado = false,
                        modifier = Modifier.weight(1f)
                    )
                    VerticalDivider(
                        thickness = 0.5.dp,
                        color = EstiloApple.separador.copy(alpha = 0.45f),
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    ColumnaCifraInspector(
                        etiqueta = "Total",
                        valor = "$simbolo ${MonedaHelper.formatearNumero(doc.total)}",
                        destacado = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Barra dedicada de acciones del comprobante
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (puedeEnviar) {
                        BotonPastilla(
                            texto = when {
                                estaEnviandoEste -> "Transmitiendo…"
                                doc.estadoEnvio == FacturacionDocumento.ESTADO_RECHAZADO -> "Reintentar SUNAT"
                                else -> "Enviar a SUNAT"
                            },
                            onClick = { onEnviar(doc) },
                            icono = FeatherIcons.Send,
                            principal = true,
                            cargando = estaEnviandoEste,
                            habilitado = !operacionEnCurso
                        )
                    }

                    BotonAccionInspector(
                        texto = if (imprimiendoTicket) "Imprimiendo…" else "Imprimir",
                        icono = FeatherIcons.Printer,
                        primario = !puedeEnviar,
                        cargando = imprimiendoTicket,
                        habilitado = !imprimiendoTicket,
                        onClick = {
                            if (venta == null) {
                                Toast.makeText(
                                    context,
                                    "Este documento no tiene detalle de venta física cargado para imprimir ticket.",
                                    Toast.LENGTH_SHORT
                                ).show()
                                return@BotonAccionInspector
                            }
                            imprimiendoTicket = true
                            scope.launch {
                                val emisorTicket = EmisorComprobante(
                                    nombreFarmacia = state.emisor?.razonSocial?.ifBlank { SessionManager.farmaciaNombre }
                                        ?: SessionManager.farmaciaNombre,
                                    ruc = state.emisor?.ruc?.ifBlank { SessionManager.farmaciaRuc }
                                        ?: SessionManager.farmaciaRuc,
                                    direccion = state.emisor?.direccionFiscal.orEmpty(),
                                    sucursalNombre = state.sucursalActivaNombre
                                )
                                val res = withContext(Dispatchers.IO) {
                                    ImpresionTickets.imprimir(context, venta, emisorTicket)
                                }
                                imprimiendoTicket = false
                                res.onSuccess {
                                    Toast.makeText(context, "Ticket enviado a la impresora Bluetooth.", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        ImpresionTickets.mensajeSinPrefijo(err),
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        }
                    )

                    BotonAccionInspector(
                        texto = "PDF / XML",
                        icono = FeatherIcons.Download,
                        onClick = { mostrarDescargaModal = true }
                    )

                    BotonAccionInspector(
                        texto = "Compartir",
                        icono = FeatherIcons.Share2,
                        onClick = { mostrarCompartirModal = true }
                    )

                    if (puedeMostrarAnular) {
                        BotonAccionInspector(
                            texto = "Anular",
                            icono = FeatherIcons.Slash,
                            peligro = true,
                            onClick = {
                                errorAnulacionModal = null
                                mostrarGuiaAnulacion = true
                            }
                        )
                    }
                }
            }

            // Diagnóstico de reemplazo o error SUNAT (superficie neutra con punto de color)
            if (doc.reemplazadoPorDocId.isNotBlank()) {
                BloqueDiagnosticoNeutral(
                    colorPunto = EstiloApple.grafito,
                    titulo = "Reemplazado automáticamente por ${doc.reemplazadoPorNumero}",
                    causa = "SUNAT rechazó este correlativo y el sistema emitió ${doc.reemplazadoPorNumero} para la misma venta sin duplicar cobro ni stock.",
                    solucion = null,
                    pie = null
                )
            } else {
                val errorVisible = doc.ultimoError.trim().ifBlank {
                    if (doc.numeroQuemado || doc.estadoEnvio == FacturacionDocumento.ESTADO_RECHAZADO) {
                        doc.motivo.trim()
                    } else ""
                }
                if (doc.estadoEnvio != FacturacionDocumento.ESTADO_ACEPTADO && errorVisible.isNotBlank()) {
                    val esRechazo = doc.numeroQuemado || doc.estadoEnvio == FacturacionDocumento.ESTADO_RECHAZADO
                    val diagnostico = remember(errorVisible) {
                        TraductorErroresSunat.diagnosticar(errorVisible)
                    }
                    BloqueDiagnosticoNeutral(
                        colorPunto = if (esRechazo) EstiloApple.rojo else EstiloApple.ambar,
                        titulo = diagnostico.titulo,
                        causa = diagnostico.causa,
                        solucion = if (esRechazo) {
                            "SUNAT cerró este número y no permite reenviarlo. Emite un comprobante nuevo desde Ventas si el cliente lo necesita."
                        } else {
                            diagnostico.solucion
                        },
                        pie = when (doc.reintentos) {
                            0 -> null
                            1 -> "1 intento realizado"
                            else -> "${doc.reintentos} intentos realizados"
                        }
                    )
                }
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = EstiloApple.separador.copy(alpha = 0.45f)
            )

            // Vista previa del ticket térmico 80mm centrada
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                TarjetaVistaPreviaTicket80mm(
                    doc = doc,
                    emisor = state.emisor,
                    venta = venta,
                    desglose = desglose,
                    etiquetaImpuesto = etiquetaImpuesto,
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                )
            }
        }
    }

    if (mostrarDescargaModal) {
        DialogoDescargaDocumentosFiscales(
            context = context,
            doc = doc,
            venta = venta,
            emisor = state.emisor,
            desglose = desglose,
            etiquetaImpuesto = etiquetaImpuesto,
            nombreSede = state.sucursalActivaNombre,
            onAbrirUrl = { url ->
                mostrarDescargaModal = false
                abrirEnlaceExterno(context, url)
            },
            onCerrar = { mostrarDescargaModal = false }
        )
    }

    if (mostrarCompartirModal) {
        DialogoCompartirComprobanteApple(
            context = context,
            doc = doc,
            venta = venta,
            emisor = state.emisor,
            desglose = desglose,
            etiquetaImpuesto = etiquetaImpuesto,
            nombreSede = state.sucursalActivaNombre,
            simbolo = simbolo,
            onCerrar = { mostrarCompartirModal = false }
        )
    }

    if (mostrarGuiaAnulacion) {
        DialogoAnularNotaCreditoFiscal(
            doc = doc,
            simbolo = simbolo,
            procesando = state.anulandoDocId == doc.id,
            errorOperacion = errorAnulacionModal,
            onConfirmar = { motivo, emitirNotaCredito ->
                errorAnulacionModal = null
                onAnularComprobante(doc, motivo, emitirNotaCredito) { exito, mensaje ->
                    if (exito) {
                        mostrarGuiaAnulacion = false
                        Toast.makeText(context, mensaje, Toast.LENGTH_LONG).show()
                    } else {
                        errorAnulacionModal = mensaje
                    }
                }
            },
            onCerrar = {
                if (state.anulandoDocId != doc.id) {
                    errorAnulacionModal = null
                    mostrarGuiaAnulacion = false
                }
            }
        )
    }
}

@Composable
private fun ColumnaCifraInspector(
    etiqueta: String,
    valor: String,
    destacado: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 11.5.sp,
                color = EstiloApple.textoMuted
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = valor,
            style = EstiloApple.cifra.copy(
                fontSize = if (destacado) 17.5.sp else 15.5.sp,
                fontWeight = if (destacado) FontWeight.Bold else FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
                color = EstiloApple.textoTitulo
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EstadoSunatIndicador(doc: FacturacionDocumento) {
    val (colorPunto, texto) = when {
        doc.reemplazadoPorDocId.isNotBlank() ->
            EstiloApple.grafito to "Reemplazado · ${doc.reemplazadoPorNumero}"
        doc.numeroQuemado || doc.estadoEnvio == FacturacionDocumento.ESTADO_RECHAZADO ->
            EstiloApple.rojo to if (doc.numeroQuemado) "Rechazado (núm. cerrado)" else "Requiere atención"
        doc.estadoEnvio == FacturacionDocumento.ESTADO_ACEPTADO ->
            EstiloApple.verde to "Aceptado · CDR 0"
        doc.estadoEnvio == FacturacionDocumento.ESTADO_ENVIADO ->
            EstiloApple.acento to "En trámite SUNAT"
        doc.estadoEnvio == FacturacionDocumento.ESTADO_ANULADO ->
            EstiloApple.grafito to "Comprobante anulado"
        else ->
            EstiloApple.ambar to "En cola SUNAT"
    }

    Surface(
        shape = CircleShape,
        color = EstiloApple.fondoPista
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(colorPunto)
            )
            Text(
                text = texto,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = EstiloApple.textoTitulo
                ),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun BloqueDiagnosticoNeutral(
    colorPunto: Color,
    titulo: String,
    causa: String,
    solucion: String?,
    pie: String?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(EstiloApple.fondoSubbloque)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(colorPunto)
            )
            Text(
                text = titulo,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = EstiloApple.textoTitulo
                )
            )
        }
        Text(
            text = causa,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 12.5.sp,
                color = EstiloApple.textoSecundario
            )
        )
        if (!solucion.isNullOrBlank()) {
            Text(
                text = "Solución: $solucion",
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = EstiloApple.textoTitulo
                )
            )
        }
        if (!pie.isNullOrBlank()) {
            Text(
                text = pie,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 11.sp,
                    color = EstiloApple.textoMuted
                )
            )
        }
    }
}

@Composable
private fun BotonAccionInspector(
    texto: String,
    icono: ImageVector,
    primario: Boolean = false,
    peligro: Boolean = false,
    cargando: Boolean = false,
    habilitado: Boolean = true,
    onClick: () -> Unit
) {
    val fondo = when {
        primario -> EstiloApple.acento
        else -> EstiloApple.fondoPista
    }
    val colorContenido = when {
        primario -> Color.White
        peligro -> EstiloApple.rojo
        else -> EstiloApple.textoTitulo
    }

    Surface(
        onClick = { if (habilitado && !cargando) onClick() },
        shape = CircleShape,
        color = fondo,
        modifier = Modifier.height(36.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (cargando) {
                CargaApple(size = 13.dp, strokeWidth = 2.dp, color = colorContenido)
            } else {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = colorContenido,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = texto,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colorContenido
                ),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private fun abrirEnlaceExterno(context: Context, url: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "No se pudo abrir el enlace: ${e.message}", Toast.LENGTH_LONG).show()
    }
}

private fun nombreTipoComprobante(tipo: String): String = when (tipo.uppercase(Locale.US)) {
    "BOLETA" -> "Boleta de Venta Electrónica"
    "FACTURA" -> "Factura Electrónica"
    "NOTA_CREDITO" -> "Nota de Crédito Electrónica"
    "COMUNICACION_BAJA", "BAJA" -> "Comunicación de Baja"
    else -> "Comprobante Electrónico"
}
