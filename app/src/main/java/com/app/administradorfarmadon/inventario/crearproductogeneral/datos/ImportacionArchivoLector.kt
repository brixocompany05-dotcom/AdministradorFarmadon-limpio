package com.app.administradorfarmadon.inventario.crearproductogeneral.datos

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

/**
 * Archivo del cliente ya leído en filas de celdas, tal como vino.
 *
 * @param nombreArchivo Nombre visible del archivo elegido.
 * @param filas Una fila por renglón del archivo; celdas en orden de columna.
 * @param truncado true si el archivo superó el tope de filas leídas y el
 *   resto NO entró (debe avisarse en pantalla, nunca perderse en silencio).
 * @param multiHoja true si el Excel trae más de una hoja (solo se leyó la
 *   primera; debe avisarse en pantalla).
 */
data class ArchivoImportacionLeido(
    val nombreArchivo: String,
    val filas: List<List<String>>,
    val truncado: Boolean = false,
    val multiHoja: Boolean = false
)

/**
 * Lee el archivo que el cliente ya usa — Excel `.xlsx` o CSV — sin pedirle
 * que lo convierta a nuestro formato. El `.xlsx` se lee directo de su
 * estructura interna (hojas y textos compartidos); el CSV por líneas con
 * comillas respetadas. Nada de esto decide productos: solo entrega las
 * celdas tal como están para que el mapeo de columnas haga su trabajo.
 */
object ImportacionArchivoLector {

    private const val MAX_ENTRADA_ZIP = 16 * 1024 * 1024
    private const val MAX_FILAS = 20_000
    private const val MAX_BYTES_ARCHIVO = 30 * 1024 * 1024

    /**
     * Lee el contenido de [uri] en este dispositivo.
     *
     * @param contexto Para abrir el archivo elegido del sistema.
     * @param uri Archivo elegido (Excel o CSV).
     * @return Filas del archivo, sin filas completamente vacías.
     * @throws IllegalArgumentException Si el archivo no es Excel ni CSV legible.
     */
    fun leer(contexto: Context, uri: Uri): ArchivoImportacionLeido {
        val nombre = nombreVisible(contexto, uri)
        val bytes = contexto.contentResolver.openInputStream(uri)?.readBytes()
            ?: throw IllegalArgumentException("No se pudo abrir el archivo elegido.")
        if (bytes.size > MAX_BYTES_ARCHIVO) {
            throw IllegalArgumentException(
                "Ese archivo es muy grande (más de 30 MB). Divide tu catálogo " +
                    "en archivos más pequeños e impórtalos uno por uno."
            )
        }
        val extension = nombre.substringAfterLast('.', "").lowercase()
        val (filas, truncado, multiHoja) = try {
            when {
                esZip(bytes) || extension == "xlsx" -> leerXlsx(bytes)
                extension == "csv" || extension == "txt" || extension == "" ->
                    leerCsv(bytes.decodeTexto())
                else -> throw IllegalArgumentException(
                    "Ese archivo no es Excel (.xlsx) ni CSV. Elige el Excel tal como lo usa tu cliente."
                )
            }
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Exception) {
            // XML corrupto, ZIP dañado o Excel protegido: mensaje humano,
            // jamás el error técnico crudo del parser.
            throw IllegalArgumentException(
                "El Excel está dañado o protegido y no se pudo leer. " +
                    "Pídele al cliente una copia sin contraseña."
            )
        }
        val utiles = filas.filter { fila -> fila.any { it.isNotBlank() } }
        if (utiles.isEmpty()) {
            throw IllegalArgumentException("El archivo no trajo filas con datos.")
        }
        return ArchivoImportacionLeido(
            nombreArchivo = nombre,
            filas = utiles,
            truncado = truncado,
            multiHoja = multiHoja
        )
    }

    private fun nombreVisible(contexto: Context, uri: Uri): String {
        var nombre: String? = null
        runCatching {
            contexto.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val indice = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (indice >= 0) nombre = cursor.getString(indice)
                    }
                }
        }
        return nombre?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "Archivo de productos"
    }

    private fun esZip(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()

    /**
     * Decodifica el CSV: primero UTF-8 estricto; si viene roto (típico
     * Latin-1 de software Windows con «á/é/í/ó/ú/ñ»), cae a ISO-8859-1
     * para que los nombres y categorías no lleguen con caracteres rotos.
     */
    private fun ByteArray.decodeTexto(): String {
        val sinBom = if (size >= 3 && this[0] == 0xEF.toByte() &&
            this[1] == 0xBB.toByte() && this[2] == 0xBF.toByte()
        ) {
            copyOfRange(3, size)
        } else {
            this
        }
        return try {
            java.nio.charset.Charset.forName("UTF-8").newDecoder()
                .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                .decode(java.nio.ByteBuffer.wrap(sinBom))
                .toString()
        } catch (e: java.nio.charset.CharacterCodingException) {
            sinBom.toString(Charsets.ISO_8859_1)
        }.trimStart('\uFEFF')
    }

    // ── CSV ────────────────────────────────────────────────────────────────

    private fun leerCsv(texto: String): Triple<List<List<String>>, Boolean, Boolean> {
        val lineas = texto.lineSequence().toList()
        val primeraUtil = lineas.firstOrNull { it.isNotBlank() }.orEmpty()
        val separador = listOf(';', '\t', '|', ',')
            .maxByOrNull { separador -> primeraUtil.count { it == separador } }
            ?: ','
        val truncado = lineas.size > MAX_FILAS
        return Triple(
            lineas.take(MAX_FILAS).map { partirCsv(it, separador) },
            truncado,
            false
        )
    }

    /** Parte una línea CSV respetando comillas dobles («12,50» no se parte). */
    private fun partirCsv(linea: String, separador: Char): List<String> {
        val campos = mutableListOf<String>()
        val actual = StringBuilder()
        var enComillas = false
        var i = 0
        while (i < linea.length) {
            val c = linea[i]
            when {
                c == '"' && enComillas && i + 1 < linea.length && linea[i + 1] == '"' -> {
                    actual.append('"')
                    i += 2
                }
                c == '"' -> {
                    enComillas = !enComillas
                    i++
                }
                c == separador && !enComillas -> {
                    campos += actual.toString()
                    actual.setLength(0)
                    i++
                }
                else -> {
                    actual.append(c)
                    i++
                }
            }
        }
        campos += actual.toString()
        return campos
    }

    // ── XLSX ───────────────────────────────────────────────────────────────

    private fun leerXlsx(bytes: ByteArray): Triple<List<List<String>>, Boolean, Boolean> {
        val entradas = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entrada = zip.nextEntry
            while (entrada != null && entradas.size < 256) {
                if (!entrada.isDirectory && entrada.size <= MAX_ENTRADA_ZIP) {
                    entradas[entrada.name] = zip.readBytes()
                }
                entrada = zip.nextEntry
            }
        }
        if (entradas.isEmpty()) {
            throw IllegalArgumentException("El Excel no se pudo leer. Puede estar dañado o protegido.")
        }
        val textosCompartidos = entradas["xl/sharedStrings.xml"]
            ?.let { leerTextosCompartidos(it) }
            .orEmpty()
        val rutaHoja = rutaPrimeraHoja(entradas)
            ?: throw IllegalArgumentException("El Excel no trajo ninguna hoja.")
        val hoja = entradas[rutaHoja]
            ?: throw IllegalArgumentException("El Excel no trajo ninguna hoja legible.")
        val filas = leerHoja(hoja, textosCompartidos)
        val truncado = filas.size > MAX_FILAS
        val hojasEnElLibro = entradas["xl/workbook.xml"]?.let { contarHojas(it) } ?: 1
        val multiHoja = hojasEnElLibro > 1 ||
            entradas.keys.count { it.startsWith("xl/worksheets/") && it.endsWith(".xml") } > 1
        return Triple(filas.take(MAX_FILAS), truncado, multiHoja)
    }

    /** Cuántas hojas declara el libro (para avisar si solo se leyó la primera). */
    private fun contarHojas(workbookXml: ByteArray): Int {
        var cantidad = 0
        val parser = parserDe(workbookXml)
        var evento = parser.next()
        while (evento != XmlPullParser.END_DOCUMENT) {
            if (evento == XmlPullParser.START_TAG && nombreLocal(parser) == "sheet") {
                cantidad++
            }
            evento = parser.next()
        }
        return cantidad
    }

    private fun rutaPrimeraHoja(entradas: Map<String, ByteArray>): String? {
        val libro = entradas["xl/workbook.xml"]
        val relaciones = entradas["xl/_rels/workbook.xml.rels"]
        if (libro != null && relaciones != null) {
            val idPrimeraHoja = primerAtributo(libro, "sheet", "id")
            val destino = relacionesPorId(relaciones)[idPrimeraHoja]
            if (destino != null) {
                val ruta = when {
                    destino.startsWith("/") -> destino.trimStart('/')
                    destino.startsWith("xl/") -> destino
                    else -> "xl/$destino"
                }.replace("../", "")
                if (ruta in entradas) return ruta
            }
        }
        return entradas.keys.firstOrNull { it.startsWith("xl/worksheets/") && it.endsWith(".xml") }
    }

    private fun relacionesPorId(xml: ByteArray): Map<String, String> {
        val mapa = mutableMapOf<String, String>()
        val parser = parserDe(xml)
        var evento = parser.next()
        while (evento != XmlPullParser.END_DOCUMENT) {
            if (evento == XmlPullParser.START_TAG && nombreLocal(parser) == "Relationship") {
                val id = atributo(parser, "Id")
                val destino = atributo(parser, "Target")
                if (id != null && destino != null) mapa[id] = destino
            }
            evento = parser.next()
        }
        return mapa
    }

    /** Primer valor del atributo [atributo] en la primera etiqueta [etiqueta]. */
    private fun primerAtributo(xml: ByteArray, etiqueta: String, atributo: String): String? {
        val parser = parserDe(xml)
        var evento = parser.next()
        while (evento != XmlPullParser.END_DOCUMENT) {
            if (evento == XmlPullParser.START_TAG && nombreLocal(parser) == etiqueta) {
                return atributo(parser, atributo)
            }
            evento = parser.next()
        }
        return null
    }

    private fun leerTextosCompartidos(xml: ByteArray): List<String> {
        val textos = mutableListOf<String>()
        val parser = parserDe(xml)
        var actual: StringBuilder? = null
        var evento = parser.next()
        while (evento != XmlPullParser.END_DOCUMENT) {
            when {
                evento == XmlPullParser.START_TAG && nombreLocal(parser) == "si" ->
                    actual = StringBuilder()
                evento == XmlPullParser.TEXT -> actual?.append(parser.text)
                evento == XmlPullParser.END_TAG && nombreLocal(parser) == "si" -> {
                    textos += actual?.toString().orEmpty()
                    actual = null
                }
            }
            evento = parser.next()
        }
        return textos
    }

    private fun leerHoja(xml: ByteArray, textosCompartidos: List<String>): List<List<String>> {
        val filas = mutableListOf<List<String>>()
        val parser = parserDe(xml)
        var filaActual = mutableListOf<String>()
        var celdaTipo: String? = null
        var celdaColumna = -1
        var textoCelda: StringBuilder? = null
        var evento = parser.next()
        while (evento != XmlPullParser.END_DOCUMENT && filas.size <= MAX_FILAS) {
            when {
                evento == XmlPullParser.START_TAG && nombreLocal(parser) == "row" -> {
                    filaActual = mutableListOf()
                }
                evento == XmlPullParser.START_TAG && nombreLocal(parser) == "c" -> {
                    celdaTipo = atributo(parser, "t")
                    celdaColumna = columnaDeReferencia(atributo(parser, "r"))
                    textoCelda = StringBuilder()
                }
                evento == XmlPullParser.TEXT -> textoCelda?.append(parser.text)
                evento == XmlPullParser.END_TAG && nombreLocal(parser) == "c" -> {
                    val crudo = textoCelda?.toString().orEmpty()
                    val valor = if (celdaTipo == "s") {
                        crudo.trim().toIntOrNull()?.let { textosCompartidos.getOrElse(it) { _ -> "" } }.orEmpty()
                    } else {
                        normalizarNumero(crudo.trim())
                    }
                    if (celdaColumna >= 0) {
                        while (filaActual.size <= celdaColumna) filaActual += ""
                        filaActual[celdaColumna] = valor
                    } else {
                        filaActual += valor
                    }
                    celdaTipo = null
                    celdaColumna = -1
                    textoCelda = null
                }
                evento == XmlPullParser.END_TAG && nombreLocal(parser) == "row" -> {
                    filas += filaActual
                    filaActual = mutableListOf()
                }
            }
            evento = parser.next()
        }
        return filas
    }

    /**
     * Otros software guardan códigos y precios como número («990782.0» o en
     * notación científica): se devuelven en dígitos planos, sin inventar
     * decimales que el archivo no traía.
     */
    private fun normalizarNumero(crudo: String): String {
        if (crudo.isEmpty()) return crudo
        val enteroConCeros = Regex("^-?\\d+\\.0+$")
        if (enteroConCeros.matches(crudo)) return crudo.substringBefore('.')
        if ('E' in crudo || 'e' in crudo) {
            runCatching {
                return java.math.BigDecimal(crudo).stripTrailingZeros().toPlainString()
            }
        }
        return crudo
    }

    /** «B12» → 1 (columna B). Sin referencia válida, -1 (se anexa al final). */
    private fun columnaDeReferencia(referencia: String?): Int {
        if (referencia.isNullOrBlank()) return -1
        var columna = 0
        var letras = 0
        for (c in referencia) {
            if (!c.isLetter()) break
            columna = columna * 26 + (c.uppercaseChar() - 'A' + 1)
            letras++
        }
        return if (letras > 0) columna - 1 else -1
    }

    private fun parserDe(xml: ByteArray): XmlPullParser =
        Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            // Los .xlsx se escriben en UTF-8: se fija explícito para que una
            // declaración rara de otro software no rompa la lectura.
            setInput(ByteArrayInputStream(xml), "UTF-8")
        }

    private fun nombreLocal(parser: XmlPullParser): String =
        parser.name.substringAfter(':')

    private fun atributo(parser: XmlPullParser, nombre: String): String? {
        for (i in 0 until parser.attributeCount) {
            if (parser.getAttributeName(i).substringAfter(':') == nombre) {
                return parser.getAttributeValue(i)
            }
        }
        return null
    }
}
