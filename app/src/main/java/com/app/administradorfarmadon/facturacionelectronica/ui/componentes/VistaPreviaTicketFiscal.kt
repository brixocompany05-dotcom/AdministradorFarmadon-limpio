package com.app.administradorfarmadon.facturacionelectronica.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.facturacion.configuracion.datos.EmisorFiscal
import com.app.administradorfarmadon.facturacion.envio.datos.FacturacionPayloadBuilder
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Vista previa en vivo del ticket térmico de 80 mm para el comprobante fiscal seleccionado.
 *
 * Sigue automáticamente el tema claro u oscuro de la aplicación ([FDColors.isDark] / [EstiloApple]),
 * manteniendo fidelidad de los montos en moneda congelada del comprobante (Freno F3), ítems reales
 * de la venta vinculada y representación visual del código QR SUNAT.
 *
 * @param doc Documento fiscal seleccionado.
 * @param emisor Datos vigentes del contribuyente emisor.
 * @param venta Venta física asociada con las líneas reales de producto (si ya cargó).
 * @param desglose Base gravada e impuesto ya calculados bajo la ficha fiscal aplicada.
 * @param etiquetaImpuesto Nombre legible del impuesto (ej. `"IGV (18%)"`).
 * @param modifier Modificador del contenedor.
 */
@Composable
fun TarjetaVistaPreviaTicket80mm(
    doc: FacturacionDocumento,
    emisor: EmisorFiscal?,
    venta: Venta?,
    desglose: FacturacionPayloadBuilder.DesgloseIgv,
    etiquetaImpuesto: String,
    modifier: Modifier = Modifier
) {
    val esOscuro = FDColors.isDark

    val papelBg = if (esOscuro) Color(0xFF13161D) else Color(0xFFFAFAFC)
    val papelBorde = if (esOscuro) Color(0xFF252A36) else Color(0xFFCBD5E1)
    val tintaPrincipal = EstiloApple.textoTitulo
    val tintaSecundaria = EstiloApple.textoSecundario
    val lineaPunteadaColor = if (esOscuro) Color(0xFF333947) else Color(0xFFCBD5E1)
    val cajaBorde = if (esOscuro) Color(0xFF374151) else Color(0xFF94A3B8)

    val simbolo = doc.monedaSimbolo.ifBlank { "S/" }
    val razonSocial = remember(emisor?.razonSocial) {
        (emisor?.razonSocial?.takeIf { it.isNotBlank() }
            ?: SessionManager.farmaciaNombre.ifBlank { "FARMACIA" }).uppercase(Locale.US)
    }
    val ruc = remember(emisor?.ruc) {
        emisor?.ruc?.takeIf { it.isNotBlank() } ?: SessionManager.farmaciaRuc.ifBlank { "—" }
    }
    val nombreSede = remember(emisor?.direccionFiscal, SessionManager.sucursalNombre) {
        SessionManager.sucursalNombre.ifBlank {
            if (doc.sucursalId.equals("principal", ignoreCase = true) || doc.sucursalId.isBlank()) {
                "Sede Principal"
            } else {
                doc.sucursalId
            }
        }
    }
    val direccion = remember(emisor?.direccionFiscal, nombreSede) {
        emisor?.direccionFiscal?.takeIf { it.isNotBlank() }?.let { dir ->
            "$nombreSede · $dir"
        } ?: nombreSede
    }
    val fechaTicket = remember(doc.fechaMs) {
        if (doc.fechaMs > 0L) {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date(doc.fechaMs))
        } else "—"
    }
    val numeroDoc = doc.numeroCompleto.ifBlank { "${doc.serie}-${doc.correlativo}" }
    val tituloUpper = remember(doc.tipo) { tituloTicketUpper(doc.tipo) }
    val tituloProsa = remember(doc.tipo) { tituloTicketProsa(doc.tipo) }

    val qrContenido = remember(doc.id, ruc, numeroDoc, desglose.igv, doc.total, doc.documentIdProveedor) {
        val tipoSunat = FacturacionPayloadBuilder.mapearTipoComprobanteSunat(doc.tipo)
        val fechaQr = if (doc.fechaMs > 0L) {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(doc.fechaMs))
        } else ""
        "$ruc|$tipoSunat|${doc.serie}|${doc.correlativo}|${MonedaHelper.formatearNumero(desglose.igv)}|${MonedaHelper.formatearNumero(doc.total)}|$fechaQr|${doc.clienteTipoDoc}|${doc.clienteNumeroDoc}|${doc.documentIdProveedor}|"
    }
    val hashCorto = remember(doc.documentIdProveedor, doc.id) {
        val base = doc.documentIdProveedor.ifBlank { doc.id }
        if (base.length <= 16) base else base.take(14)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "VISTA PREVIA · TICKET TÉRMICO 80 MM",
            style = EstiloApple.tituloGrupo.copy(
                fontSize = 11.sp,
                letterSpacing = 0.5.sp,
                color = EstiloApple.textoMuted
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        // Lienzo térmico 80mm plano de una sola capa (cero Card-inside-Card)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = papelBg,
            border = BorderStroke(0.5.dp, papelBorde),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                    // Cabecera del contribuyente
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = razonSocial,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = tintaPrincipal,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "RUC: $ruc",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = tintaSecundaria,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = direccion,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp,
                            color = tintaSecundaria,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Recuadro del comprobante
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, cajaBorde),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp, horizontal = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = tituloUpper,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = tintaPrincipal,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = numeroDoc,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = tintaPrincipal,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    TicketLineaPunteada(color = lineaPunteadaColor)

                    // Datos del cliente y fecha
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilaTicketMono(
                            etiqueta = "FECHA:",
                            valor = fechaTicket,
                            tintaLabel = tintaSecundaria,
                            tintaValor = tintaPrincipal
                        )
                        FilaTicketMono(
                            etiqueta = "CLIENTE:",
                            valor = doc.clienteNombre.ifBlank { "Consumidor Final" },
                            tintaLabel = tintaSecundaria,
                            tintaValor = tintaPrincipal
                        )
                        FilaTicketMono(
                            etiqueta = "DOC:",
                            valor = if (doc.clienteNumeroDoc.isBlank()) {
                                "DNI / Sin Documento"
                            } else {
                                "${doc.clienteTipoDoc} ${doc.clienteNumeroDoc}"
                            },
                            tintaLabel = tintaSecundaria,
                            tintaValor = tintaPrincipal
                        )
                        if (venta != null && venta.cajeroNombre.isNotBlank()) {
                            FilaTicketMono(
                                etiqueta = "CAJERO:",
                                valor = venta.cajeroNombre,
                                tintaLabel = tintaSecundaria,
                                tintaValor = tintaPrincipal
                            )
                        }
                    }

                    TicketLineaPunteada(color = lineaPunteadaColor)

                    // Líneas de producto
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val items = venta?.items.orEmpty()
                        if (items.isNotEmpty()) {
                            items.take(8).forEach { item ->
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${item.cantidad}x ${item.nombreProducto}",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = tintaPrincipal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 8.dp)
                                        )
                                        Text(
                                            text = "$simbolo ${MonedaHelper.formatearNumero(item.subtotal)}",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = tintaPrincipal
                                        )
                                    }
                                    val presentacion = item.presentacionNombre.ifBlank { item.empaque }
                                    if (presentacion.isNotBlank()) {
                                        Text(
                                            text = presentacion,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            color = tintaSecundaria,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (items.size > 8) {
                                Text(
                                    text = "+ ${items.size - 8} ítems adicionales",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    color = tintaSecundaria
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = doc.motivo.ifBlank { tituloProsa },
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = tintaPrincipal,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                )
                                Text(
                                    text = "$simbolo ${MonedaHelper.formatearNumero(doc.total)}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tintaPrincipal
                                )
                            }
                        }
                    }

                    TicketLineaPunteada(color = lineaPunteadaColor)

                    // Subtotales e importe final
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilaTicketMono(
                            etiqueta = "OP. GRAVADA",
                            valor = "$simbolo ${MonedaHelper.formatearNumero(desglose.baseGravada)}",
                            tintaLabel = tintaSecundaria,
                            tintaValor = tintaPrincipal
                        )
                        FilaTicketMono(
                            etiqueta = etiquetaImpuesto.uppercase(Locale.US),
                            valor = "$simbolo ${MonedaHelper.formatearNumero(desglose.igv)}",
                            tintaLabel = tintaSecundaria,
                            tintaValor = tintaPrincipal
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "TOTAL A PAGAR",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = tintaPrincipal
                            )
                            Text(
                                text = "$simbolo ${MonedaHelper.formatearNumero(doc.total)}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = tintaPrincipal
                            )
                        }
                    }

                    TicketLineaPunteada(color = lineaPunteadaColor)

                    Spacer(modifier = Modifier.height(2.dp))

                    // Código QR SUNAT determinístico adaptado al tema activo de la aplicación
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (esOscuro) Color(0xFF1A1E29) else Color.White,
                        border = BorderStroke(0.5.dp, papelBorde)
                    ) {
                        QrMatrizDeterministicView(
                            contenido = qrContenido,
                            colorModulo = tintaPrincipal,
                            modifier = Modifier
                                .padding(10.dp)
                                .size(92.dp)
                        )
                    }

                    Text(
                        text = if (hashCorto.isNotBlank()) "Hash: $hashCorto" else "Hash pendiente de firma",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.5.sp,
                        color = tintaSecundaria,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Representación impresa de la $tituloProsa.\nAutorizado mediante Resolución SUNAT.",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.5.sp,
                        lineHeight = 13.sp,
                        color = tintaSecundaria,
                        textAlign = TextAlign.Center
                    )
            }
        }
    }
}

@Composable
private fun FilaTicketMono(
    etiqueta: String,
    valor: String,
    tintaLabel: Color,
    tintaValor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = etiqueta,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.5.sp,
            color = tintaLabel
        )
        Text(
            text = valor,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.5.sp,
            color = tintaValor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}

@Composable
private fun TicketLineaPunteada(color: Color) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.dp)
    ) {
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
        )
    }
}

/**
 * Renderiza una matriz visual tipo QR de 21x21 módulos con patrones buscadores reglamentarios
 * y relleno determinístico derivado por SHA-256 de la cadena fiscal SUNAT.
 */
@Composable
private fun QrMatrizDeterministicView(
    contenido: String,
    colorModulo: Color = Color(0xFF0F172A),
    modifier: Modifier = Modifier
) {
    val grid = remember(contenido) { generarMatrizQrDeterministic(contenido) }
    Canvas(modifier = modifier) {
        val dim = grid.size
        val cell = size.minDimension / dim.toFloat()
        for (r in 0 until dim) {
            for (c in 0 until dim) {
                if (grid[r][c]) {
                    drawRect(
                        color = colorModulo,
                        topLeft = Offset(c * cell, r * cell),
                        size = Size(cell + 0.35f, cell + 0.35f)
                    )
                }
            }
        }
    }
}

internal fun generarMatrizQrDeterministic(contenido: String): Array<BooleanArray> {
    val dim = 21
    val grid = Array(dim) { BooleanArray(dim) }
    val reservado = Array(dim) { BooleanArray(dim) }

    fun dibujarBuscador(top: Int, left: Int) {
        for (r in -1..7) {
            for (c in -1..7) {
                val rr = top + r
                val cc = left + c
                if (rr in 0 until dim && cc in 0 until dim) {
                    reservado[rr][cc] = true
                    val esBordeExterior = (r in 0..6 && c in 0..6) && (r == 0 || r == 6 || c == 0 || c == 6)
                    val esCentro = (r in 2..4 && c in 2..4)
                    grid[rr][cc] = esBordeExterior || esCentro
                }
            }
        }
    }

    dibujarBuscador(0, 0)
    dibujarBuscador(0, dim - 7)
    dibujarBuscador(dim - 7, 0)

    for (i in 8 until dim - 8) {
        reservado[6][i] = true
        reservado[i][6] = true
        val bit = i % 2 == 0
        grid[6][i] = bit
        grid[i][6] = bit
    }

    val hashBytes = try {
        MessageDigest.getInstance("SHA-256").digest(contenido.toByteArray(Charsets.UTF_8))
    } catch (_: Exception) {
        contenido.toByteArray(Charsets.UTF_8)
    }

    var bitIndex = 0
    for (r in 0 until dim) {
        for (c in 0 until dim) {
            if (!reservado[r][c]) {
                val byteIdx = (bitIndex / 8) % hashBytes.size
                val bitOffset = bitIndex % 8
                val rawBit = ((hashBytes[byteIdx].toInt() shr bitOffset) and 1) == 1
                grid[r][c] = if ((r + c) % 7 == 0) !rawBit else rawBit
                bitIndex++
            }
        }
    }
    return grid
}

internal fun tituloTicketUpper(tipo: String): String = when (tipo.uppercase(Locale.US)) {
    "BOLETA" -> "BOLETA DE VENTA ELECTRÓNICA"
    "FACTURA" -> "FACTURA ELECTRÓNICA"
    "NOTA_CREDITO" -> "NOTA DE CRÉDITO ELECTRÓNICA"
    "COMUNICACION_BAJA", "BAJA" -> "COMUNICACIÓN DE BAJA"
    else -> "COMPROBANTE ELECTRÓNICO"
}

private fun tituloTicketProsa(tipo: String): String = when (tipo.uppercase(Locale.US)) {
    "BOLETA" -> "Boleta de Venta Electrónica"
    "FACTURA" -> "Factura Electrónica"
    "NOTA_CREDITO" -> "Nota de Crédito Electrónica"
    "COMUNICACION_BAJA", "BAJA" -> "Comunicación de Baja Electrónica"
    else -> "Comprobante Electrónico"
}
