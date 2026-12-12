package com.app.administradorfarmadon.ventas.recetas.logica

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.app.administradorfarmadon.ventas.recetas.modelo.RegistroRecetaMedica
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Exportador oficial del Libro de Control de Recetas a Excel (.xlsx) real:
 * hoja A4 horizontal con título y periodo, cabecera oscura, anchos por
 * columna, filtro, filas alternadas y encabezados congelados.
 *
 * Se escribe el paquete OOXML mínimo a mano (sin dependencias nuevas):
 * [Content_Types], relaciones, workbook, estilos y la hoja de datos.
 */
object ExportadorLibroRecetas {

    private val COLUMNAS = listOf(
        "FECHA Y HORA" to 18,
        "N° RECETA" to 15,
        "FECHA EMISIÓN" to 14,
        "COMPROBANTE" to 16,
        "MEDICAMENTO" to 30,
        "PRESENTACIÓN" to 20,
        "CANT." to 8,
        "LOTES Y VENCIMIENTO" to 27,
        "MÉDICO PRESCRIPTER" to 24,
        "PACIENTE" to 24,
        "CUSTODIA" to 16,
        "DISPENSADO POR" to 16
    )

    fun exportarAExcel(
        context: Context,
        mesNombre: String,
        registros: List<RegistroRecetaMedica>
    ): Result<File> {
        return try {
            val dir = File(context.cacheDir, "reportes")
            if (!dir.exists()) dir.mkdirs()

            val nombreLimpio = mesNombre.replace(" ", "_").lowercase(Locale.US)
            val archivo = File(dir, "Libro_Control_Recetas_${nombreLimpio}.xlsx")
            val generado = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date())
            val formatoFechaHora = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US)

            ZipOutputStream(FileOutputStream(archivo)).use { zip ->
                fun entrada(nombre: String, contenido: String) {
                    zip.putNextEntry(ZipEntry(nombre))
                    zip.write(contenido.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }

                entrada("[Content_Types].xml", CONTENIDO_TIPOS)
                entrada("_rels/.rels", RELACIONES_RAIZ)
                entrada("xl/workbook.xml", LIBRO)
                entrada("xl/_rels/workbook.xml.rels", RELACIONES_LIBRO)
                entrada("xl/styles.xml", ESTILOS)
                entrada(
                    "xl/worksheets/sheet1.xml",
                    hoja(
                        titulo = "LIBRO DE CONTROL DE RECETAS MÉDICAS",
                        subtitulo = "Periodo: $mesNombre · Generado: $generado · ${registros.size} asiento(s)",
                        filas = registros.map { r ->
                            val fechaStr = if (r.fechaMs > 0) {
                                formatoFechaHora.format(Date(r.fechaMs))
                            } else {
                                r.diaClave
                            }
                            listOf(
                                fechaStr,
                                r.numeroReceta,
                                r.fechaReceta,
                                r.numeroVenta,
                                r.productoNombre,
                                r.presentacionNombre,
                                r.cantidad.toString(),
                                r.lotesTexto,
                                r.medicoNombre,
                                r.pacienteNombre,
                                if (r.esRetenida) "Retenida" else "A la vista",
                                r.cajeroNombre
                            )
                        }
                    )
                )
            }

            Result.success(archivo)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun compartirArchivo(context: Context, archivo: File, titulo: String = "Compartir Libro de Recetas") {
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.provider",
                archivo
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = if (archivo.extension.equals("xlsx", ignoreCase = true)) {
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                } else {
                    "text/csv"
                }
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, archivo.nameWithoutExtension)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(intent, titulo).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            android.util.Log.e("ExportadorRecetas", "Error compartiendo archivo: ${e.message}", e)
        }
    }

    // ───────────────────────── OOXML mínimo ─────────────────────────

    private fun hoja(titulo: String, subtitulo: String, filas: List<List<String>>): String {
        val ultimaColumna = letraColumna(COLUMNAS.size)
        val ultimaFila = 4 + filas.size
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append(
            "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
        )
        sb.append("<sheetPr><pageSetUpPr fitToPage=\"1\"/></sheetPr>")
        sb.append("<dimension ref=\"A1:${ultimaColumna}${ultimaFila}\"/>")
        sb.append(
            "<sheetViews><sheetView workbookViewId=\"0\">" +
                "<pane ySplit=\"4\" topLeftCell=\"A5\" activePane=\"bottomLeft\" state=\"frozen\"/>" +
                "<selection pane=\"bottomLeft\" activeCell=\"A5\" sqref=\"A5\"/>" +
                "</sheetView></sheetViews>"
        )
        sb.append("<sheetFormatPr defaultRowHeight=\"15\"/>")
        sb.append("<cols>")
        COLUMNAS.forEachIndexed { idx, (_, ancho) ->
            sb.append(
                "<col min=\"${idx + 1}\" max=\"${idx + 1}\" width=\"$ancho\" customWidth=\"1\"/>"
            )
        }
        sb.append("</cols>")
        sb.append("<sheetData>")

        // Fila 1: título · Fila 2: periodo · Fila 3: aire · Fila 4: cabecera.
        sb.append(filaXml(1, 22.0, listOf(titulo to 1)))
        sb.append(filaXml(2, 16.0, listOf(subtitulo to 2)))
        sb.append("<row r=\"3\" ht=\"6\" customHeight=\"1\"/>")
        sb.append(
            filaXml(4, 32.0, COLUMNAS.map { (nombre, _) -> nombre to 3 })
        )

        filas.forEachIndexed { idx, fila ->
            val numeroFila = 5 + idx
            val zebra = idx % 2 == 1
            val celdas = fila.mapIndexed { colIdx, valor ->
                val estilo = when {
                    colIdx == 6 -> if (zebra) 7 else 5 // Cantidad: número centrado.
                    else -> if (zebra) 6 else 4
                }
                valor to estilo
            }
            sb.append(filaXml(numeroFila, 18.0, celdas, esDatos = true))
        }

        sb.append("</sheetData>")
        sb.append("<autoFilter ref=\"A4:${ultimaColumna}${ultimaFila}\"/>")
        sb.append(
            "<mergeCells count=\"2\">" +
                "<mergeCell ref=\"A1:${ultimaColumna}1\"/>" +
                "<mergeCell ref=\"A2:${ultimaColumna}2\"/>" +
                "</mergeCells>"
        )
        sb.append("<pageSetup orientation=\"landscape\" paperSize=\"9\" fitToWidth=\"1\" fitToHeight=\"0\"/>")
        sb.append("</worksheet>")
        return sb.toString()
    }

    private fun filaXml(
        numero: Int,
        altura: Double,
        celdas: List<Pair<String, Int>>,
        esDatos: Boolean = false
    ): String {
        val sb = StringBuilder()
        sb.append("<row r=\"$numero\" ht=\"$altura\" customHeight=\"1\">")
        celdas.forEachIndexed { idx, (valor, estilo) ->
            val ref = "${letraColumna(idx + 1)}$numero"
            if (esDatos && idx == 6) {
                val numeroValor = valor.toDoubleOrNull()
                if (numeroValor != null) {
                    sb.append("<c r=\"$ref\" s=\"$estilo\"><v>$numeroValor</v></c>")
                } else {
                    sb.append(celdaTexto(ref, estilo, valor))
                }
            } else {
                sb.append(celdaTexto(ref, estilo, valor))
            }
        }
        sb.append("</row>")
        return sb.toString()
    }

    private fun celdaTexto(ref: String, estilo: Int, valor: String): String =
        "<c r=\"$ref\" s=\"$estilo\" t=\"inlineStr\"><is><t xml:space=\"preserve\">${escaparXml(valor)}</t></is></c>"

    private fun letraColumna(numero: Int): String {
        var n = numero
        var letras = ""
        while (n > 0) {
            val resto = (n - 1) % 26
            letras = ('A' + resto) + letras
            n = (n - 1) / 26
        }
        return letras
    }

    private fun escaparXml(texto: String): String = texto
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private const val CONTENIDO_TIPOS =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
            "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
            "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
            "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
            "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
            "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
            "</Types>"

    private const val RELACIONES_RAIZ =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
            "</Relationships>"

    private const val LIBRO =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" " +
            "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">" +
            "<sheets><sheet name=\"Libro de Recetas\" sheetId=\"1\" r:id=\"rId1\"/></sheets>" +
            "</workbook>"

    private const val RELACIONES_LIBRO =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>" +
            "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>" +
            "</Relationships>"

    private const val ESTILOS =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
            "<fonts count=\"4\">" +
            "<font><sz val=\"11\"/><name val=\"Calibri\"/></font>" +
            "<font><b/><sz val=\"14\"/><color rgb=\"FF111827\"/><name val=\"Calibri\"/></font>" +
            "<font><sz val=\"10\"/><color rgb=\"FF595959\"/><name val=\"Calibri\"/></font>" +
            "<font><b/><sz val=\"11\"/><color rgb=\"FFFFFFFF\"/><name val=\"Calibri\"/></font>" +
            "</fonts>" +
            "<fills count=\"4\">" +
            "<fill><patternFill patternType=\"none\"/></fill>" +
            "<fill><patternFill patternType=\"gray125\"/></fill>" +
            "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF333333\"/><bgColor indexed=\"64\"/></patternFill></fill>" +
            "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFF2F2F2\"/><bgColor indexed=\"64\"/></patternFill></fill>" +
            "</fills>" +
            "<borders count=\"2\">" +
            "<border><left/><right/><top/><bottom/><diagonal/></border>" +
            "<border><left style=\"thin\"><color rgb=\"FFD9D9D9\"/></left>" +
            "<right style=\"thin\"><color rgb=\"FFD9D9D9\"/></right>" +
            "<top style=\"thin\"><color rgb=\"FFD9D9D9\"/></top>" +
            "<bottom style=\"thin\"><color rgb=\"FFD9D9D9\"/></bottom><diagonal/></border>" +
            "</borders>" +
            "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
            "<cellXfs count=\"8\">" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
            "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>" +
            "<xf numFmtId=\"0\" fontId=\"2\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>" +
            "<xf numFmtId=\"0\" fontId=\"3\" fillId=\"2\" borderId=\"1\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\" wrapText=\"1\"/></xf>" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyBorder=\"1\" applyAlignment=\"1\"><alignment vertical=\"center\"/></xf>" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyBorder=\"1\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\"/></xf>" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"3\" borderId=\"1\" xfId=\"0\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment vertical=\"center\"/></xf>" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"3\" borderId=\"1\" xfId=\"0\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\"/></xf>" +
            "</cellXfs>" +
            "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>" +
            "</styleSheet>"
}
