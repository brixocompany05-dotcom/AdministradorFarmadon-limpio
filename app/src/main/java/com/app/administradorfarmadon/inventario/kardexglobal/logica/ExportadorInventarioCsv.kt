package com.app.administradorfarmadon.inventario.kardexglobal.logica

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.kardexglobal.modelo.MovimientoKardexGlobal
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Exportador de Kardex global e inventario actual a formato CSV compatible con Excel (BOM UTF-8).
 */
object ExportadorInventarioCsv {

    /**
     * Genera el archivo CSV del Kardex global filtrado listo para abrir en Excel.
     */
    fun exportarKardexCsv(
        context: Context,
        sucursalNombre: String,
        movimientos: List<MovimientoKardexGlobal>
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "reportes").apply { if (!exists()) mkdirs() }
        val sello = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val sedeLimpia = sucursalNombre.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "Sede" }
        val archivo = File(dir, "Kardex_${sedeLimpia}_$sello.csv")

        FileOutputStream(archivo).use { fos ->
            OutputStreamWriter(fos, StandardCharsets.UTF_8).use { writer ->
                writer.write("\uFEFF")
                writer.write(
                    listOf(
                        "FECHA Y HORA",
                        "PRODUCTO",
                        "CODIGO",
                        "MOVIMIENTO",
                        "CANTIDAD",
                        "EMPAQUE",
                        "SALDO ANTERIOR",
                        "SALDO FINAL",
                        "LOTE",
                        "VENCIMIENTO",
                        "REFERENCIA",
                        "MOTIVO",
                        "RESPONSABLE"
                    ).joinToString(";") { escaparCsv(it) } + "\n"
                )
                for (m in movimientos) {
                    val fila = listOf(
                        m.fechaTexto,
                        m.productoNombre,
                        m.codigoProducto,
                        m.etiquetaTipo,
                        formatearNumero(
                            if (m.esEgreso) -kotlin.math.abs(m.cantidad) else kotlin.math.abs(m.cantidad)
                        ),
                        m.empaque,
                        m.stockAnterior?.let { formatearNumero(it) } ?: "",
                        m.stockResultante?.let { formatearNumero(it) } ?: "",
                        m.loteNumero,
                        m.vencimiento,
                        m.referencia,
                        m.motivo,
                        m.usuarioNombre
                    )
                    writer.write(fila.joinToString(";") { escaparCsv(it) } + "\n")
                }
            }
        }
        archivo
    }

    /**
     * Genera el archivo CSV del estado actual del inventario de la sucursal.
     */
    fun exportarInventarioCsv(
        context: Context,
        sucursalNombre: String,
        productos: List<PharmProduct>
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "reportes").apply { if (!exists()) mkdirs() }
        val sello = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val sedeLimpia = sucursalNombre.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "Sede" }
        val archivo = File(dir, "Inventario_${sedeLimpia}_$sello.csv")

        FileOutputStream(archivo).use { fos ->
            OutputStreamWriter(fos, StandardCharsets.UTF_8).use { writer ->
                writer.write("\uFEFF")
                writer.write(
                    listOf(
                        "PRODUCTO",
                        "CODIGO",
                        "CATEGORIA",
                        "EMPAQUE",
                        "STOCK ACTUAL",
                        "STOCK MINIMO",
                        "PROXIMO VENCIMIENTO",
                        "PRECIO VENTA",
                        "VALORIZACION",
                        "ESTADO"
                    ).joinToString(";") { escaparCsv(it) } + "\n"
                )
                for (p in productos.sortedBy { it.name.lowercase(Locale.getDefault()) }) {
                    val stockActual = if (p.stockFisico > 0.0) p.stockFisico else p.stock.toDouble()
                    val valorTotal = stockActual * p.salePrice
                    val estado = if (p.activo) "Activo" else "Pausado"
                    val fila = listOf(
                        p.name,
                        p.code,
                        p.category,
                        p.empaque,
                        formatearNumero(stockActual),
                        p.minStock.toString(),
                        p.expiryDate.takeIf { it.isNotBlank() && it != "—" } ?: "",
                        String.format(Locale.US, "%.2f", p.salePrice),
                        String.format(Locale.US, "%.2f", valorTotal),
                        estado
                    )
                    writer.write(fila.joinToString(";") { escaparCsv(it) } + "\n")
                }
            }
        }
        archivo
    }

    /**
     * Abre el selector del sistema para compartir o guardar el archivo CSV generado.
     */
    fun compartirArchivo(context: Context, archivo: File, titulo: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.provider",
            archivo
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, archivo.nameWithoutExtension)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, titulo).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun formatearNumero(valor: Double): String {
        return if (valor % 1.0 == 0.0) valor.toLong().toString()
        else String.format(Locale.US, "%.2f", valor)
    }

    private fun escaparCsv(campo: String): String {
        val limpio = campo.replace("\r\n", " ").replace("\n", " ").trim()
        return if (limpio.contains(";") || limpio.contains("\"") || limpio.contains(",")) {
            "\"${limpio.replace("\"", "\"\"")}\""
        } else {
            limpio
        }
    }
}
