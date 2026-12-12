package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.base_datos.MonedaHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ResultadoPdfInventario(
    val uri: Uri,
    val nombreArchivo: String,
    val totalFilas: Int
)

/**
 * Generador nativo de reportes PDF reales de Inventario (PdfDocument + FileProvider).
 * Solo usa datos vivos de la sede actual.
 *
 * El valor a costo solo se imprime para quien tiene permiso de costos
 * (`operar_dinero`, la misma puerta de la ficha): quien no lo trae recibe
 * el mismo reporte sin ese monto, nunca con el total filtrado.
 */
object GeneradorReporteInventarioPdf {

    private const val ANCHO_A4 = 595
    private const val ALTO_A4 = 842
    private const val MARGEN_X = 36f
    private const val FILAS_POR_PAGINA = 24

    suspend fun generar(
        context: Context,
        titulo: String,
        productos: List<PharmProduct>
    ): Result<ResultadoPdfInventario> = withContext(Dispatchers.IO) {
        try {
            val doc = PdfDocument()
            val simbolo = MonedaHelper.simboloMoneda()
            val fechaTxt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
            val sedeTxt = SessionManager.sucursalNombre.ifBlank { "Inventario" }

            val pTitulo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#111827")
                textSize = 16f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val pSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#6B7280")
                textSize = 10f
            }
            val pHeaderTabla = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#374151")
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val pCelda = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1F2937")
                textSize = 9.5f
            }
            val pLinea = Paint().apply {
                color = Color.parseColor("#E5E7EB")
                strokeWidth = 0.8f
            }

            val bloques = if (productos.isEmpty()) listOf(emptyList()) else productos.chunked(FILAS_POR_PAGINA)
            bloques.forEachIndexed { idxPagina, filaLista ->
                val pageInfo = PdfDocument.PageInfo.Builder(ANCHO_A4, ALTO_A4, idxPagina + 1).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas

                var y = 44f
                canvas.drawText(titulo.ifBlank { "Reporte de inventario" }, MARGEN_X, y, pTitulo)
                y += 16f
                val segValorCosto = if (PermisosChatbot.puedeCostos()) {
                    val valorTotal = productos.sumOf { (it.stockFisico * it.purchasePrice).coerceAtLeast(0.0) }
                    " · Valor costo aprox: $simbolo${String.format(Locale.US, "%.2f", valorTotal)}"
                } else {
                    ""
                }
                canvas.drawText(
                    "$sedeTxt · $fechaTxt · ${productos.size} producto(s)$segValorCosto",
                    MARGEN_X,
                    y,
                    pSub
                )
                y += 18f
                canvas.drawLine(MARGEN_X, y, ANCHO_A4 - MARGEN_X, y, pLinea)
                y += 18f

                // Cabecera de columnas
                canvas.drawText("PRODUCTO", MARGEN_X, y, pHeaderTabla)
                canvas.drawText("CATEGORÍA", 250f, y, pHeaderTabla)
                canvas.drawText("STOCK", 375f, y, pHeaderTabla)
                canvas.drawText("P. VENTA", 455f, y, pHeaderTabla)
                canvas.drawText("VENCE", 518f, y, pHeaderTabla)
                y += 8f
                canvas.drawLine(MARGEN_X, y, ANCHO_A4 - MARGEN_X, y, pLinea)
                y += 16f

                filaLista.forEach { prod ->
                    val nombre = prod.name.take(34)
                    val cat = prod.category.ifBlank { "-" }.take(18)
                    val stock = prod.stockHumanReadable.ifBlank { "${prod.stock} u." }.take(13)
                    val precio = if (prod.salePrice > 0.0) "$simbolo${String.format(Locale.US, "%.2f", prod.salePrice)}" else "-"
                    val vence = prod.expiryDate.ifBlank { "-" }.take(10)

                    canvas.drawText(nombre, MARGEN_X, y, pCelda)
                    canvas.drawText(cat, 250f, y, pCelda)
                    canvas.drawText(stock, 375f, y, pCelda)
                    canvas.drawText(precio, 455f, y, pCelda)
                    canvas.drawText(vence, 518f, y, pCelda)
                    y += 22f
                }

                canvas.drawText(
                    "Página ${idxPagina + 1} de ${bloques.size}",
                    MARGEN_X,
                    ALTO_A4 - 24f,
                    pSub
                )
                doc.finishPage(page)
            }

            val dir = File(context.cacheDir, "reportes_inventario").apply { mkdirs() }
            val nombreArchivo = "reporte_inventario_${System.currentTimeMillis()}.pdf"
            val archivo = File(dir, nombreArchivo)
            FileOutputStream(archivo).use { out -> doc.writeTo(out) }
            doc.close()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", archivo)
            Result.success(ResultadoPdfInventario(uri = uri, nombreArchivo = nombreArchivo, totalFilas = productos.size))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun abrirPdf(context: Context, uri: Uri): Boolean {
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(Intent.createChooser(viewIntent, "Abrir reporte PDF"))
            true
        }.getOrElse {
            compartirPdf(context, uri, "Reporte de inventario", soloWhatsApp = false)
        }
    }

    fun compartirPdf(
        context: Context,
        uri: Uri,
        titulo: String,
        soloWhatsApp: Boolean
    ): Boolean {
        val base = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, titulo)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (soloWhatsApp) {
            for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
                val wa = Intent(base).setPackage(pkg)
                if (wa.resolveActivity(context.packageManager) != null) {
                    context.startActivity(wa)
                    return true
                }
            }
        }
        return runCatching {
            context.startActivity(Intent.createChooser(base, "Compartir reporte PDF"))
            true
        }.getOrDefault(false)
    }

    fun enviarTextoPorWhatsApp(context: Context, texto: String): Boolean {
        val base = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, texto)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            val wa = Intent(base).setPackage(pkg)
            if (wa.resolveActivity(context.packageManager) != null) {
                context.startActivity(wa)
                return true
            }
        }
        return runCatching {
            context.startActivity(Intent.createChooser(base, "Enviar por WhatsApp o compartir"))
            true
        }.getOrDefault(false)
    }
}
