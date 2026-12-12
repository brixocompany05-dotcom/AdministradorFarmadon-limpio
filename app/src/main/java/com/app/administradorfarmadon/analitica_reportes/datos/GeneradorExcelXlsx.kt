package com.app.administradorfarmadon.analitica_reportes.datos

import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Representa una celda tipada dentro de una hoja Excel (.xlsx).
 */
sealed interface CeldaExcel {
    data class Texto(val valor: String, val esTotal: Boolean = false) : CeldaExcel
    data class Moneda(val valor: Double, val esTotal: Boolean = false) : CeldaExcel
    data class Entero(val valor: Int, val esTotal: Boolean = false) : CeldaExcel
}

/**
 * Definición de una hoja de cálculo independiente dentro del libro Excel (.xlsx).
 */
data class HojaExcel(
    val nombre: String,
    val titulo: String,
    val subtitulo: String,
    val encabezados: List<String>,
    val filas: List<List<CeldaExcel>>
)

/**
 * Generador puro en Kotlin de archivos Excel reales (.xlsx / OpenXML) sin dependencias externas.
 *
 * Cuida especialmente la lectura cómoda en tablet y escritorio:
 * - Título y subtítulo combinados (`mergeCells`) sobre todo el ancho de la tabla.
 * - Margen interno (`indent="1"`) en textos y números para que jamás se peguen al borde ni a la columna vecina.
 * - Anchos holgados (+10 caracteres), filas altas (24 pt) y zebra suave con bordes definidos.
 */
object GeneradorExcelXlsx {

    fun escribirLibro(archivoDestino: File, hojas: List<HojaExcel>) {
        val hojasValidas = hojas.mapIndexed { idx, h ->
            h.copy(nombre = sanitizarNombreHoja(h.nombre, idx + 1))
        }

        ZipOutputStream(FileOutputStream(archivoDestino)).use { zip ->
            escribirEntrada(zip, "[Content_Types].xml", construirContentTypes(hojasValidas.size))
            escribirEntrada(zip, "_rels/.rels", RELS_RAIZ)
            escribirEntrada(zip, "xl/workbook.xml", construirWorkbook(hojasValidas))
            escribirEntrada(zip, "xl/_rels/workbook.xml.rels", construirWorkbookRels(hojasValidas.size))
            escribirEntrada(zip, "xl/styles.xml", STYLES_XML)

            hojasValidas.forEachIndexed { index, hoja ->
                escribirEntrada(zip, "xl/worksheets/sheet${index + 1}.xml", construirHojaXml(hoja))
            }
        }
    }

    private fun escribirEntrada(zip: ZipOutputStream, ruta: String, contenido: String) {
        zip.putNextEntry(ZipEntry(ruta))
        zip.write(contenido.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun construirContentTypes(totalHojas: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..totalHojas) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("""</Types>""")
    }

    private fun construirWorkbook(hojas: List<HojaExcel>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("""<sheets>""")
        hojas.forEachIndexed { idx, hoja ->
            val id = idx + 1
            append("""<sheet name="${escXml(hoja.nombre)}" sheetId="$id" r:id="rId$id"/>""")
        }
        append("""</sheets>""")
        append("""</workbook>""")
    }

    private fun construirWorkbookRels(totalHojas: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..totalHojas) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        val styleId = totalHojas + 1
        append("""<Relationship Id="rId$styleId" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("""</Relationships>""")
    }

    private fun construirHojaXml(hoja: HojaExcel): String {
        val numCols = hoja.encabezados.size.coerceAtLeast(1)
        val ultimaColLetra = letraCol(numCols - 1)
        val anchos = DoubleArray(numCols) { col ->
            val headerLen = hoja.encabezados.getOrNull(col)?.length ?: 10
            val maxCellLen = hoja.filas.maxOfOrNull { fila ->
                when (val c = fila.getOrNull(col)) {
                    is CeldaExcel.Texto -> c.valor.length
                    is CeldaExcel.Moneda -> String.format(Locale.US, "%,.2f", c.valor).length + 4
                    is CeldaExcel.Entero -> c.valor.toString().length + 4
                    null -> 0
                }
            } ?: 0
            (maxOf(headerLen, maxCellLen) + 10).coerceIn(16, 54).toDouble()
        }

        return buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
            append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="4" topLeftCell="A5" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
            append("""<sheetFormatPr defaultRowHeight="24" customHeight="1"/>""")

            append("""<cols>""")
            anchos.forEachIndexed { idx, w ->
                val colNum = idx + 1
                append("""<col min="$colNum" max="$colNum" width="${String.format(Locale.US, "%.1f", w)}" customWidth="1"/>""")
            }
            append("""</cols>""")

            append("""<sheetData>""")
            // Fila 1: Título del reporte
            append("""<row r="1" ht="30" customHeight="1">""")
            append(celdaTexto("A1", hoja.titulo, estilo = 1))
            append("""</row>""")

            // Fila 2: Subtítulo (Sede + Período)
            append("""<row r="2" ht="22" customHeight="1">""")
            append(celdaTexto("A2", hoja.subtitulo, estilo = 2))
            append("""</row>""")

            // Fila 3: Separador limpio
            append("""<row r="3" ht="10" customHeight="1"/>""")

            // Fila 4: Encabezados de tabla
            append("""<row r="4" ht="28" customHeight="1">""")
            hoja.encabezados.forEachIndexed { colIdx, tituloCol ->
                val esNumHeader = hoja.filas.firstOrNull()?.getOrNull(colIdx) is CeldaExcel.Moneda
                val estiloHdr = if (esNumHeader) 9 else 3
                append(celdaTexto("${letraCol(colIdx)}4", tituloCol, estilo = estiloHdr))
            }
            append("""</row>""")

            // Filas de datos desde fila 5 (con zebra suave en filas pares)
            hoja.filas.forEachIndexed { rowIdx, fila ->
                val filaNum = rowIdx + 5
                val esPar = rowIdx % 2 == 1
                append("""<row r="$filaNum" ht="24" customHeight="1">""")
                for (colIdx in 0 until numCols) {
                    val ref = "${letraCol(colIdx)}$filaNum"
                    when (val celda = fila.getOrNull(colIdx)) {
                        is CeldaExcel.Texto -> {
                            val st = when {
                                celda.esTotal -> 7
                                esPar -> 10
                                else -> 4
                            }
                            append(celdaTexto(ref, celda.valor, estilo = st))
                        }
                        is CeldaExcel.Moneda -> {
                            val st = when {
                                celda.esTotal -> 8
                                esPar -> 11
                                else -> 5
                            }
                            append(celdaNumero(ref, celda.valor, estilo = st, esEntero = false))
                        }
                        is CeldaExcel.Entero -> {
                            val st = when {
                                celda.esTotal -> 7
                                esPar -> 12
                                else -> 6
                            }
                            append(celdaNumero(ref, celda.valor.toDouble(), estilo = st, esEntero = true))
                        }
                        null -> append(celdaTexto(ref, "", estilo = if (esPar) 10 else 4))
                    }
                }
                append("""</row>""")
            }

            append("""</sheetData>""")
            if (numCols > 1) {
                append("""<mergeCells count="2">""")
                append("""<mergeCell ref="A1:${ultimaColLetra}1"/>""")
                append("""<mergeCell ref="A2:${ultimaColLetra}2"/>""")
                append("""</mergeCells>""")
            }
            append("""</worksheet>""")
        }
    }

    private fun celdaTexto(ref: String, valor: String, estilo: Int): String {
        val limpio = valor.replace('\r', ' ').replace('\n', ' ').trim()
        return """<c r="$ref" s="$estilo" t="inlineStr"><is><t xml:space="preserve">${escXml(limpio)}</t></is></c>"""
    }

    private fun celdaNumero(ref: String, valor: Double, estilo: Int, esEntero: Boolean): String {
        val numStr = if (esEntero) {
            valor.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", valor)
        }
        return """<c r="$ref" s="$estilo"><v>$numStr</v></c>"""
    }

    private fun letraCol(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.toString()
    }

    private fun sanitizarNombreHoja(nombre: String, fallbackIdx: Int): String {
        val limpio = nombre
            .replace(Regex("[\\\\/?*\\[\\]:]"), " ")
            .trim()
            .take(31)
        return limpio.ifBlank { "Hoja $fallbackIdx" }
    }

    private fun escXml(texto: String): String = buildString(texto.length) {
        for (ch in texto) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> if (ch.code >= 0x20 || ch == '\t') append(ch)
            }
        }
    }

    private const val RELS_RAIZ =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>"""

    // Estilos:
    //  0: Normal            |  1: Título           |  2: Subtítulo
    //  3: Encabezado izq    |  4: Texto blanco     |  5: Moneda blanco
    //  6: Entero blanco     |  7: Total texto      |  8: Total moneda
    //  9: Encabezado der    | 10: Texto zebra      | 11: Moneda zebra | 12: Entero zebra
    private val STYLES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="2">
    <numFmt numFmtId="164" formatCode="#,##0.00"/>
    <numFmt numFmtId="165" formatCode="#,##0"/>
  </numFmts>
  <fonts count="5">
    <font><sz val="11"/><color rgb="FF1E293B"/><name val="Calibri"/></font>
    <font><b/><sz val="15"/><color rgb="FF0F172A"/><name val="Calibri"/></font>
    <font><sz val="10"/><color rgb="FF64748B"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF0F172A"/><name val="Calibri"/></font>
  </fonts>
  <fills count="5">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF1E3A5F"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFE2E8F0"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF8FAFC"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left style="thin"><color rgb="FFCBD5E1"/></left>
      <right style="thin"><color rgb="FFCBD5E1"/></right>
      <top style="thin"><color rgb="FFCBD5E1"/></top>
      <bottom style="thin"><color rgb="FFCBD5E1"/></bottom>
      <diagonal/>
    </border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="13">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"><alignment vertical="center"/></xf>
    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
    <xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
    <xf numFmtId="0" fontId="3" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center" indent="1"/></xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center" indent="1"/></xf>
    <xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center" indent="1"/></xf>
    <xf numFmtId="165" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="4" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center" indent="1"/></xf>
    <xf numFmtId="164" fontId="4" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center" indent="1"/></xf>
    <xf numFmtId="0" fontId="3" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center" indent="1"/></xf>
    <xf numFmtId="0" fontId="0" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center" indent="1"/></xf>
    <xf numFmtId="164" fontId="0" fillId="4" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center" indent="1"/></xf>
    <xf numFmtId="165" fontId="0" fillId="4" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
  </cellXfs>
</styleSheet>"""
}
