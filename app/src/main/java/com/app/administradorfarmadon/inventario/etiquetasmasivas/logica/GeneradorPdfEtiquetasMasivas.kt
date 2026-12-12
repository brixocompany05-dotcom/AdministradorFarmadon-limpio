package com.app.administradorfarmadon.inventario.etiquetasmasivas.logica

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.ImpresionEtiquetas
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.configuracion.Code128BarcodeGenerator
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generador de hoja A4 en PDF con etiquetas de código de barras Code 128 y precio
 * para impresión por sistema cuando no hay impresora térmica Bluetooth asignada.
 */
object GeneradorPdfEtiquetasMasivas {

    private const val ANCHO_A4 = 595
    private const val ALTO_A4 = 842
    private const val COLUMNAS = 3
    private const val FILAS = 8
    private const val ETIQUETAS_POR_PAGINA = COLUMNAS * FILAS

    /**
     * Genera el archivo PDF listo para enviar a [android.print.PrintManager].
     */
    fun generarPdf(
        context: Context,
        pedidos: List<ImpresionEtiquetas.Pedido>,
        incluirPrecio: Boolean,
        simboloMoneda: String = "S/",
        onProgreso: (Int, Int) -> Unit = { _, _ -> }
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "reportes").apply { if (!exists()) mkdirs() }
        val sello = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val archivo = File(dir, "Etiquetas_Viora_$sello.pdf")

        val doc = PdfDocument()
        // Medidas reales en puntos PostScript (1 mm = 2.8346 pt): etiqueta estándar 50 x 30 mm
        val anchoEtiqueta = 142f // ~50 mm
        val altoEtiqueta = 85f   // ~30 mm
        val gapX = 14f
        val gapY = 12f
        val anchoBloque = COLUMNAS * anchoEtiqueta + (COLUMNAS - 1) * gapX
        val altoBloque = FILAS * altoEtiqueta + (FILAS - 1) * gapY
        val margenX = ((ANCHO_A4 - anchoBloque) / 2f).coerceAtLeast(16f)
        val margenY = ((ALTO_A4 - altoBloque) / 2f).coerceAtLeast(20f)

        val paintBorde = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D1D5DB")
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        val paintTitulo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val paintCodigoTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#374151")
            textSize = 7.5f
            textAlign = Paint.Align.CENTER
        }
        val paintPrecio = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val paintBarra = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.FILL
        }

        val paginas = pedidos.chunked(ETIQUETAS_POR_PAGINA)
        var generadas = 0
        paginas.forEachIndexed { pageIndex, lotePagina ->
            val pageInfo = PdfDocument.PageInfo.Builder(ANCHO_A4, ALTO_A4, pageIndex + 1).create()
            val page = doc.startPage(pageInfo)
            val canvas: Canvas = page.canvas

            lotePagina.forEachIndexed { idx, pedido ->
                val col = idx % COLUMNAS
                val fila = idx / COLUMNAS
                val x = margenX + col * (anchoEtiqueta + gapX)
                val y = margenY + fila * (altoEtiqueta + gapY)

                canvas.drawRoundRect(x, y, x + anchoEtiqueta, y + altoEtiqueta, 6f, 6f, paintBorde)

                val pad = 8f
                val tituloCorto = recorteTexto(pedido.titulo, paintTitulo, anchoEtiqueta - 2f * pad)
                canvas.drawText(tituloCorto, x + pad, y + 15f, paintTitulo)

                val bits = Code128BarcodeGenerator.codificarCode128B(pedido.codigo)
                if (bits.isNotEmpty()) {
                    val barAreaX = x + pad
                    val barAreaW = anchoEtiqueta - 2f * pad
                    val barAreaY = y + 22f
                    val barAreaH = altoEtiqueta - 46f
                    val modW = barAreaW / bits.length.toFloat()
                    for (b in bits.indices) {
                        if (bits[b] == '1') {
                            val bx = barAreaX + b * modW
                            canvas.drawRect(bx, barAreaY, bx + modW + 0.35f, barAreaY + barAreaH, paintBarra)
                        }
                    }
                }

                val pieY = y + altoEtiqueta - 8f
                if (incluirPrecio && pedido.precioVenta > 0.0) {
                    val precioTxt = String.format(Locale.US, "%s %.2f", simboloMoneda, pedido.precioVenta)
                    canvas.drawText(precioTxt, x + anchoEtiqueta - pad, pieY, paintPrecio)
                    paintCodigoTxt.textAlign = Paint.Align.LEFT
                    canvas.drawText(pedido.codigo, x + pad, pieY, paintCodigoTxt)
                } else {
                    paintCodigoTxt.textAlign = Paint.Align.CENTER
                    canvas.drawText(pedido.codigo, x + anchoEtiqueta / 2f, pieY, paintCodigoTxt)
                }
            }
            doc.finishPage(page)
            generadas += lotePagina.size
            onProgreso(generadas, pedidos.size)
        }

        FileOutputStream(archivo).use { fos ->
            doc.writeTo(fos)
        }
        doc.close()
        archivo
    }

    private fun recorteTexto(texto: String, paint: Paint, maxAncho: Float): String {
        if (paint.measureText(texto) <= maxAncho) return texto
        var fin = texto.length
        while (fin > 1 && paint.measureText(texto.substring(0, fin) + "…") > maxAncho) {
            fin--
        }
        return texto.substring(0, fin) + "…"
    }
}
