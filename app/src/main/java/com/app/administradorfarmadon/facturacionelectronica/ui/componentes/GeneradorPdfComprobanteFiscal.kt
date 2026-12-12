package com.app.administradorfarmadon.facturacionelectronica.ui.componentes

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.facturacion.configuracion.datos.EmisorFiscal
import com.app.administradorfarmadon.facturacion.envio.datos.FacturacionPayloadBuilder
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Formatos soportados para la generación local de representación impresa en PDF.
 */
enum class FormatoPdfFiscal(val sufijo: String, val etiqueta: String) {
    TICKET_80MM("80mm", "Ticket 80 mm"),
    HOJA_A4("A4", "Formato A4 Oficial")
}

/**
 * Resultado del PDF fiscal generado y almacenado en caché compartible y Descargas del dispositivo.
 */
data class ResultadoPdfFiscal(
    val fileCache: File,
    val uriCompartir: Uri,
    val nombreArchivo: String,
    val uriDescargas: Uri?,
    val tamanoBytes: Long
)

/**
 * Generador nativo de representación impresa PDF (Ticket 80 mm y Hoja A4) para comprobantes
 * electrónicos de Farmadon mediante [PdfDocument].
 *
 * Garantiza que todo comprobante aceptado o emitido tenga un PDF real descargable y compartible
 * por WhatsApp o correo incluso cuando el OSE/APISUNAT devuelve únicamente enlaces XML y CDR.
 */
object GeneradorPdfComprobanteFiscal {

    /**
     * Genera el archivo PDF en [formato], lo guarda en `cacheDir` expuesto por [FileProvider] y,
     * si [guardarEnDescargas] es verdadero, copia una copia persistente en `Descargas/Farmadon`.
     */
    suspend fun generarComprobantePdf(
        context: Context,
        doc: FacturacionDocumento,
        venta: Venta?,
        emisor: EmisorFiscal?,
        desglose: FacturacionPayloadBuilder.DesgloseIgv,
        etiquetaImpuesto: String,
        nombreSede: String,
        formato: FormatoPdfFiscal,
        guardarEnDescargas: Boolean = true
    ): Result<ResultadoPdfFiscal> = withContext(Dispatchers.IO) {
        val pdfDocument = PdfDocument()
        try {
            val numeroDoc = doc.numeroCompleto.ifBlank {
                "${doc.serie}-${doc.correlativo.toString().padStart(8, '0')}"
            }
            val nombreSeguro = numeroDoc.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val nombreArchivo = "Comprobante_${nombreSeguro}_${formato.sufijo}.pdf"

            val ruc = emisor?.ruc?.takeIf { it.isNotBlank() }
                ?: SessionManager.farmaciaRuc.ifBlank { "—" }
            val razonSocial = (emisor?.razonSocial?.takeIf { it.isNotBlank() }
                ?: SessionManager.farmaciaNombre.ifBlank { "FARMACIA" }).uppercase(Locale.US)
            val direccionSede = emisor?.direccionFiscal?.takeIf { it.isNotBlank() }
                ?.let { dir -> if (nombreSede.isNotBlank()) "$nombreSede · $dir" else dir }
                ?: nombreSede.ifBlank { "Sede activa" }

            when (formato) {
                FormatoPdfFiscal.TICKET_80MM -> dibujarTicket80mm(
                    pdf = pdfDocument,
                    doc = doc,
                    venta = venta,
                    desglose = desglose,
                    etiquetaImpuesto = etiquetaImpuesto,
                    ruc = ruc,
                    razonSocial = razonSocial,
                    direccion = direccionSede,
                    numeroDoc = numeroDoc
                )
                FormatoPdfFiscal.HOJA_A4 -> dibujarHojaA4(
                    pdf = pdfDocument,
                    doc = doc,
                    venta = venta,
                    desglose = desglose,
                    etiquetaImpuesto = etiquetaImpuesto,
                    ruc = ruc,
                    razonSocial = razonSocial,
                    direccion = direccionSede,
                    numeroDoc = numeroDoc
                )
            }

            val archivoCache = File(context.cacheDir, nombreArchivo)
            FileOutputStream(archivoCache).use { out ->
                pdfDocument.writeTo(out)
                out.flush()
            }

            val uriCompartir = FileProvider.getUriForFile(
                context,
                "${context.packageName}.provider",
                archivoCache
            )

            val uriDescargas = if (guardarEnDescargas) {
                copiarADescargas(context, archivoCache, nombreArchivo)
            } else {
                null
            }

            Result.success(
                ResultadoPdfFiscal(
                    fileCache = archivoCache,
                    uriCompartir = uriCompartir,
                    nombreArchivo = nombreArchivo,
                    uriDescargas = uriDescargas,
                    tamanoBytes = archivoCache.length()
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try {
                pdfDocument.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun dibujarTicket80mm(
        pdf: PdfDocument,
        doc: FacturacionDocumento,
        venta: Venta?,
        desglose: FacturacionPayloadBuilder.DesgloseIgv,
        etiquetaImpuesto: String,
        ruc: String,
        razonSocial: String,
        direccion: String,
        numeroDoc: String
    ) {
        val pageWidth = 226
        val items = venta?.items.orEmpty()
        val extraAltoItems = if (items.isNotEmpty()) items.size * 24 else 30
        val pageHeight = (430 + extraAltoItems).coerceAtLeast(460)

        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        val negro = Color.BLACK
        val gris = Color.BLACK
        val lineaColor = Color.BLACK
        val bordeColor = Color.BLACK

        val paintTitulo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = negro
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = 9.5f
            textAlign = Paint.Align.CENTER
        }
        val paintCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gris
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textSize = 7.5f
            textAlign = Paint.Align.CENTER
        }
        val paintLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = negro
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textSize = 7.5f
            textAlign = Paint.Align.LEFT
        }
        val paintLeftBold = Paint(paintLeft).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val paintRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = negro
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textSize = 7.5f
            textAlign = Paint.Align.RIGHT
        }
        val paintRightBold = Paint(paintRight).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = 9f
        }
        val paintDash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lineaColor
            strokeWidth = 0.8f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(3f, 2f), 0f)
        }

        val mx = 12f
        val cx = pageWidth / 2f
        val rightX = pageWidth - mx
        var y = 20f

        canvas.drawColor(Color.WHITE)

        // Cabecera empresa
        for (linea in dividirTexto(razonSocial, paintTitulo, pageWidth - 24f)) {
            canvas.drawText(linea, cx, y, paintTitulo)
            y += 11f
        }
        canvas.drawText("RUC: $ruc", cx, y, paintCenter)
        y += 10f
        for (linea in dividirTexto(direccion, paintCenter, pageWidth - 24f)) {
            canvas.drawText(linea, cx, y, paintCenter)
            y += 9f
        }
        y += 4f

        // Caja del comprobante
        val cajaRect = RectF(mx, y, rightX, y + 32f)
        val cajaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bordeColor
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }
        canvas.drawRoundRect(cajaRect, 4f, 4f, cajaPaint)
        canvas.drawText(tituloTicketUpper(doc.tipo), cx, y + 12f, paintTitulo.apply { textSize = 8f })
        canvas.drawText(numeroDoc, cx, y + 24f, paintTitulo.apply { textSize = 9.5f })
        y += 42f

        // Metadatos
        val fechaStr = formatearFecha(doc.fechaMs)
        val clienteDoc = if (doc.clienteNumeroDoc.isBlank()) {
            "DNI / Sin Documento"
        } else {
            "${doc.clienteTipoDoc} ${doc.clienteNumeroDoc}"
        }
        canvas.drawText("FECHA: $fechaStr", mx, y, paintLeft)
        y += 10f
        for (linea in dividirTexto("CLIENTE: ${doc.clienteNombre.ifBlank { "Consumidor Final" }}", paintLeft, pageWidth - 24f)) {
            canvas.drawText(linea, mx, y, paintLeft)
            y += 9.5f
        }
        canvas.drawText("DOC: $clienteDoc", mx, y, paintLeft)
        y += 10f
        if (venta != null && venta.cajeroNombre.isNotBlank()) {
            canvas.drawText("CAJERO: ${venta.cajeroNombre}", mx, y, paintLeft)
            y += 10f
        }

        y += 2f
        canvas.drawLine(mx, y, rightX, y, paintDash)
        y += 12f

        val simbolo = doc.monedaSimbolo.ifBlank { "S/" }
        if (items.isNotEmpty()) {
            items.forEach { item: ItemVenta ->
                val desc = "${item.cantidad}x ${item.nombreProducto}"
                val precioStr = "$simbolo ${MonedaHelper.formatearNumero(item.subtotal)}"
                canvas.drawText(precioStr, rightX, y, paintRight)
                val maxW = rightX - mx - paintRight.measureText(precioStr) - 6f
                val lineasItem = dividirTexto(desc, paintLeftBold, maxW)
                lineasItem.take(2).forEachIndexed { idx, l ->
                    canvas.drawText(l, mx, y + (idx * 9f), paintLeftBold)
                }
                y += (lineasItem.take(2).size * 9.5f)
                val pres = item.presentacionNombre.ifBlank { item.empaque }
                if (pres.isNotBlank()) {
                    canvas.drawText(pres.take(28), mx, y, paintLeft.apply { color = gris; textSize = 6.8f })
                    paintLeft.color = negro
                    paintLeft.textSize = 7.5f
                    y += 9f
                }
                y += 3f
            }
        } else {
            val descDoc = doc.motivo.ifBlank { tituloTicketUpper(doc.tipo) }
            canvas.drawText("$simbolo ${MonedaHelper.formatearNumero(doc.total)}", rightX, y, paintRight)
            for (l in dividirTexto(descDoc, paintLeft, rightX - mx - 48f).take(2)) {
                canvas.drawText(l, mx, y, paintLeft)
                y += 10f
            }
            y += 4f
        }

        canvas.drawLine(mx, y, rightX, y, paintDash)
        y += 12f

        // Totales
        canvas.drawText("OP. GRAVADA", mx, y, paintLeft)
        canvas.drawText("$simbolo ${MonedaHelper.formatearNumero(desglose.baseGravada)}", rightX, y, paintRight)
        y += 11f
        canvas.drawText(etiquetaImpuesto.uppercase(Locale.US), mx, y, paintLeft)
        canvas.drawText("$simbolo ${MonedaHelper.formatearNumero(desglose.igv)}", rightX, y, paintRight)
        y += 14f
        canvas.drawText("TOTAL A PAGAR", mx, y, paintLeftBold.apply { textSize = 9f })
        canvas.drawText("$simbolo ${MonedaHelper.formatearNumero(doc.total)}", rightX, y, paintRightBold)
        paintLeftBold.textSize = 7.5f
        y += 12f

        canvas.drawLine(mx, y, rightX, y, paintDash)
        y += 12f

        // QR SUNAT
        val qrSize = 64f
        val qrX = cx - (qrSize / 2f)
        val contenidoQr = construirCadenaQr(doc, ruc, desglose)
        dibujarQrEnCanvas(canvas, contenidoQr, qrX, y, qrSize)
        y += qrSize + 11f

        val hashCorto = doc.documentIdProveedor.ifBlank { doc.id }.take(20)
        canvas.drawText("Hash: $hashCorto", cx, y, paintCenter.apply { textSize = 6.8f })
        y += 10f
        canvas.drawText("Representación Impresa del Comprobante Electrónico", cx, y, paintCenter.apply { textSize = 6.5f })
        y += 9f
        canvas.drawText("Autorizado mediante Resolución SUNAT · Viora", cx, y, paintCenter)

        pdf.finishPage(page)
    }

    private fun dibujarHojaA4(
        pdf: PdfDocument,
        doc: FacturacionDocumento,
        venta: Venta?,
        desglose: FacturacionPayloadBuilder.DesgloseIgv,
        etiquetaImpuesto: String,
        ruc: String,
        razonSocial: String,
        direccion: String,
        numeroDoc: String
    ) {
        val pageWidth = 595
        val pageHeight = 842
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        // Impresión estrictamente en blanco y negro (tinta negra sobre papel blanco)
        val negro = Color.BLACK
        val papelBlanco = Color.WHITE

        val m = 36f
        val rightEdge = pageWidth - m

        val paintBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = negro
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 15f
        }
        val paintNormal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = negro
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 9.5f
        }
        val paintGris = Paint(paintNormal).apply {
            color = negro
            textSize = 9f
        }
        val paintBorde = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = negro
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        // Cabecera izquierda
        var yLeft = 50f
        for (l in dividirTexto(razonSocial, paintBold, 300f)) {
            canvas.drawText(l, m, yLeft, paintBold)
            yLeft += 18f
        }
        for (l in dividirTexto(direccion, paintGris, 300f)) {
            canvas.drawText(l, m, yLeft, paintGris)
            yLeft += 13f
        }
        canvas.drawText("Estado SUNAT: ${doc.estadoEnvio}", m, yLeft + 4f, paintGris)

        // Recuadro RUC SUNAT derecha (B/N puro: marco y divisores negros sobre blanco)
        val rucBoxLeft = 365f
        val rucBoxRect = RectF(rucBoxLeft, 36f, rightEdge, 118f)
        canvas.drawRoundRect(rucBoxRect, 8f, 8f, Paint(paintBorde).apply {
            color = negro
            strokeWidth = 1.4f
        })
        val paintCenterA4 = Paint(paintBold).apply {
            textAlign = Paint.Align.CENTER
            textSize = 11f
        }
        val boxCx = (rucBoxLeft + rightEdge) / 2f
        canvas.drawText("R.U.C. $ruc", boxCx, 56f, paintCenterA4)
        canvas.drawLine(rucBoxLeft, 64f, rightEdge, 64f, paintBorde)
        canvas.drawText(
            tituloTicketUpper(doc.tipo),
            boxCx,
            80f,
            Paint(paintCenterA4).apply { color = negro; textSize = 8.5f }
        )
        canvas.drawLine(rucBoxLeft, 88f, rightEdge, 88f, paintBorde)
        canvas.drawText(numeroDoc, boxCx, 107f, Paint(paintCenterA4).apply { textSize = 12f; color = negro })

        // Ficha Cliente
        var y = 138f
        val clienteRect = RectF(m, y, rightEdge, y + 66f)
        canvas.drawRoundRect(clienteRect, 6f, 6f, Paint().apply { color = papelBlanco })
        canvas.drawRoundRect(clienteRect, 6f, 6f, paintBorde)

        val fechaStr = formatearFecha(doc.fechaMs)
        val docCliente = if (doc.clienteNumeroDoc.isBlank()) "DNI / Sin Documento" else "${doc.clienteTipoDoc} ${doc.clienteNumeroDoc}"
        canvas.drawText("Señor(es):", m + 12f, y + 20f, paintGris)
        canvas.drawText(doc.clienteNombre.ifBlank { "Consumidor Final" }, m + 75f, y + 20f, Paint(paintNormal).apply { typeface = Typeface.DEFAULT_BOLD })
        canvas.drawText("Documento:", m + 12f, y + 38f, paintGris)
        canvas.drawText(docCliente, m + 75f, y + 38f, paintNormal)
        canvas.drawText("Fecha:", m + 330f, y + 20f, paintGris)
        canvas.drawText(fechaStr, m + 385f, y + 20f, paintNormal)
        canvas.drawText("Moneda:", m + 330f, y + 38f, paintGris)
        canvas.drawText("${doc.monedaCodigo.ifBlank { "PEN" }} (${doc.monedaSimbolo.ifBlank { "S/" }})", m + 385f, y + 38f, paintNormal)
        if (venta != null && venta.cajeroNombre.isNotBlank()) {
            canvas.drawText("Atendido por:", m + 12f, y + 54f, paintGris)
            canvas.drawText(venta.cajeroNombre, m + 75f, y + 54f, paintNormal)
        }
        y += 84f

        // Cabecera Tabla de Ítems (fondo blanco, borde negro y texto negro en negrita)
        val colX = floatArrayOf(m, m + 28f, m + 320f, m + 390f, m + 460f, rightEdge)
        val headRect = RectF(m, y, rightEdge, y + 24f)
        canvas.drawRoundRect(headRect, 4f, 4f, Paint().apply { color = papelBlanco })
        canvas.drawRoundRect(headRect, 4f, 4f, paintBorde)
        val pHead = Paint(paintNormal).apply {
            color = negro
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 8.5f
        }
        canvas.drawText("#", colX[0] + 8f, y + 16f, pHead)
        canvas.drawText("DESCRIPCIÓN / PRESENTACIÓN", colX[1] + 6f, y + 16f, pHead)
        canvas.drawText("CANT.", colX[2] + 6f, y + 16f, pHead)
        canvas.drawText("P. UNIT.", colX[3] + 6f, y + 16f, pHead)
        canvas.drawText("IMPORTE", colX[5] - 8f, y + 16f, Paint(pHead).apply { textAlign = Paint.Align.RIGHT })
        y += 26f

        val simbolo = doc.monedaSimbolo.ifBlank { "S/" }
        val items = venta?.items.orEmpty()
        val pRight = Paint(paintNormal).apply { textAlign = Paint.Align.RIGHT }

        if (items.isNotEmpty()) {
            items.take(18).forEachIndexed { idx, item ->
                val rowBottom = y + 26f
                canvas.drawText((idx + 1).toString(), colX[0] + 8f, y + 16f, paintNormal)
                val titulo = item.nombreProducto.ifBlank { "Producto" }.take(46)
                val sub = item.presentacionNombre.ifBlank { item.empaque }
                canvas.drawText(titulo, colX[1] + 6f, y + 12f, Paint(paintNormal).apply { typeface = Typeface.DEFAULT_BOLD })
                if (sub.isNotBlank()) {
                    canvas.drawText(sub.take(48), colX[1] + 6f, y + 22f, Paint(paintGris).apply { textSize = 7.8f })
                }
                canvas.drawText(item.cantidad.toString(), colX[2] + 16f, y + 16f, paintNormal)
                canvas.drawText("$simbolo ${MonedaHelper.formatearNumero(item.precioUnitario)}", colX[4] - 6f, y + 16f, pRight)
                canvas.drawText("$simbolo ${MonedaHelper.formatearNumero(item.subtotal)}", colX[5] - 8f, y + 16f, Paint(pRight).apply { typeface = Typeface.DEFAULT_BOLD })
                canvas.drawLine(m, rowBottom, rightEdge, rowBottom, paintBorde)
                y = rowBottom
            }
        } else {
            val rowBottom = y + 28f
            canvas.drawText("1", colX[0] + 8f, y + 17f, paintNormal)
            canvas.drawText(doc.motivo.ifBlank { tituloTicketUpper(doc.tipo) }.take(52), colX[1] + 6f, y + 17f, paintNormal)
            canvas.drawText("1", colX[2] + 16f, y + 17f, paintNormal)
            canvas.drawText("$simbolo ${MonedaHelper.formatearNumero(doc.total)}", colX[4] - 6f, y + 17f, pRight)
            canvas.drawText("$simbolo ${MonedaHelper.formatearNumero(doc.total)}", colX[5] - 8f, y + 17f, pRight)
            canvas.drawLine(m, rowBottom, rightEdge, rowBottom, paintBorde)
            y = rowBottom
        }

        // Sección inferior: QR a la izquierda, Totales a la derecha
        val footerTop = maxOf(y + 24f, 650f)
        val contenidoQr = construirCadenaQr(doc, ruc, desglose)
        dibujarQrEnCanvas(canvas, contenidoQr, m, footerTop, 82f)

        val hashStr = doc.documentIdProveedor.ifBlank { doc.id }
        canvas.drawText("Hash CPE: $hashStr", m + 96f, footerTop + 22f, paintGris)
        canvas.drawText(
            "Representación Impresa del Comprobante de Pago Electrónico.",
            m + 96f,
            footerTop + 38f,
            paintGris
        )
        canvas.drawText(
            "Consulte la validez de este comprobante en el portal de SUNAT.",
            m + 96f,
            footerTop + 52f,
            paintGris
        )

        val totLeft = 365f
        val totRect = RectF(totLeft, footerTop, rightEdge, footerTop + 82f)
        canvas.drawRoundRect(totRect, 6f, 6f, Paint().apply { color = papelBlanco })
        canvas.drawRoundRect(totRect, 6f, 6f, paintBorde)

        canvas.drawText("OP. GRAVADA", totLeft + 12f, footerTop + 22f, paintGris)
        canvas.drawText("$simbolo ${MonedaHelper.formatearNumero(desglose.baseGravada)}", rightEdge - 12f, footerTop + 22f, pRight)
        canvas.drawText(etiquetaImpuesto.uppercase(Locale.US), totLeft + 12f, footerTop + 42f, paintGris)
        canvas.drawText("$simbolo ${MonedaHelper.formatearNumero(desglose.igv)}", rightEdge - 12f, footerTop + 42f, pRight)
        canvas.drawLine(totLeft + 10f, footerTop + 52f, rightEdge - 10f, footerTop + 52f, paintBorde)
        canvas.drawText("TOTAL", totLeft + 12f, footerTop + 70f, Paint(paintBold).apply { textSize = 11f })
        canvas.drawText(
            "$simbolo ${MonedaHelper.formatearNumero(doc.total)}",
            rightEdge - 12f,
            footerTop + 70f,
            Paint(paintBold).apply { textAlign = Paint.Align.RIGHT; textSize = 12.5f; color = negro }
        )

        pdf.finishPage(page)
    }

    private fun dibujarQrEnCanvas(
        canvas: Canvas,
        contenido: String,
        left: Float,
        top: Float,
        tamano: Float
    ) {
        val grid = generarMatrizQrDeterministic(contenido)
        val dim = grid.size
        val cell = tamano / dim.toFloat()
        val paintModulo = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.FILL
        }
        val paintMarco = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        canvas.drawRect(left - 3f, top - 3f, left + tamano + 3f, top + tamano + 3f, paintMarco)
        for (r in 0 until dim) {
            for (c in 0 until dim) {
                if (grid[r][c]) {
                    val x = left + c * cell
                    val y = top + r * cell
                    canvas.drawRect(x, y, x + cell + 0.25f, y + cell + 0.25f, paintModulo)
                }
            }
        }
    }

    private fun construirCadenaQr(
        doc: FacturacionDocumento,
        ruc: String,
        desglose: FacturacionPayloadBuilder.DesgloseIgv
    ): String {
        val tipoSunat = FacturacionPayloadBuilder.mapearTipoComprobanteSunat(doc.tipo)
        val fechaQr = if (doc.fechaMs > 0L) {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(doc.fechaMs))
        } else ""
        return "$ruc|$tipoSunat|${doc.serie}|${doc.correlativo}|${MonedaHelper.formatearNumero(desglose.igv)}|${MonedaHelper.formatearNumero(doc.total)}|$fechaQr|${doc.clienteTipoDoc}|${doc.clienteNumeroDoc}|${doc.documentIdProveedor}|"
    }

    private fun formatearFecha(fechaMs: Long): String {
        if (fechaMs <= 0L) return "—"
        return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date(fechaMs))
    }

    private fun dividirTexto(texto: String, paint: Paint, maxAncho: Float): List<String> {
        if (texto.isBlank()) return emptyList()
        val palabras = texto.trim().split(Regex("\\s+"))
        val lineas = mutableListOf<String>()
        var actual = StringBuilder()
        for (palabra in palabras) {
            val candidato = if (actual.isEmpty()) palabra else "$actual $palabra"
            if (paint.measureText(candidato) <= maxAncho) {
                actual.clear()
                actual.append(candidato)
            } else {
                if (actual.isNotEmpty()) {
                    lineas.add(actual.toString())
                    actual = StringBuilder(palabra)
                } else {
                    lineas.add(palabra)
                }
            }
        }
        if (actual.isNotEmpty()) lineas.add(actual.toString())
        return lineas
    }

    private fun copiarADescargas(context: Context, archivoOrigen: File, nombreArchivo: String): Uri? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, nombreArchivo)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Viora")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (itemUri != null) {
                    resolver.openOutputStream(itemUri)?.use { out ->
                        archivoOrigen.inputStream().use { input -> input.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(itemUri, values, null, null)
                }
                itemUri
            } else {
                @Suppress("DEPRECATION")
                val carpeta = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "Viora"
                )
                if (!carpeta.exists()) carpeta.mkdirs()
                val destino = File(carpeta, nombreArchivo)
                archivoOrigen.copyTo(destino, overwrite = true)
                Uri.fromFile(destino)
            }
        } catch (_: Exception) {
            null
        }
    }
}
