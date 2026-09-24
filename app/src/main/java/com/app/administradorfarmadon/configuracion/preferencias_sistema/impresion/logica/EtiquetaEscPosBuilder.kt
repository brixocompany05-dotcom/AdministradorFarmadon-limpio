package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica

import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import java.io.ByteArrayOutputStream
import java.util.Locale

/**
 * Etiqueta ESTÁNDAR 50x30mm para pistola escáner (Code128-B nativo).
 *
 * Garantías físicas:
 * - Alto de barras 15mm (120 puntos a 203dpi) + zona blanca lateral.
 * - Ancho de punto 2 (angosta ≈ 0.35mm, legible por láser barato).
 * - Texto humano debajo + PVP. Una etiqueta = un trabajo con corte.
 */
object EtiquetaEscPosBuilder {

    private val ESC = 0x1B.toByte()
    private val GS = 0x1D.toByte()

    data class Etiqueta(
        val titulo: String,
        val codigo: String,
        val precioVenta: Double = 0.0,
        val lineaExtra: String = ""
    )

    fun construir(etiqueta: Etiqueta, simboloMoneda: String = "S/"): ByteArray {
        val out = ByteArrayOutputStream()
        fun raw(vararg b: Byte) = out.write(b)
        fun texto(s: String) = out.write(s.toByteArray(Charsets.ISO_8859_1))
        fun linea(s: String = "") = texto(s + "\n")

        // Una etiqueta SIN código real no se imprime jamás: imprimir un relleno
        // inventado ("SIN-CODIGO") deja papel inservible pegado al estante (R12).
        val codigo = etiqueta.codigo.replace(Regex("[^a-zA-Z0-9_-]"), "").uppercase()
        require(codigo.isNotBlank()) {
            "La etiqueta no tiene código de barras. Asigna un código al producto " +
                "o a esa presentación antes de imprimir."
        }
        // Longitud apta para el lector: jamás se corta en silencio. Un código
        // truncado imprimiría un código de barras que NO coincide con el guardado:
        // el lector lo leería y diría "no existe" (etiqueta muerta). Se rechaza.
        val problemaLongitud = CodigoBarraHelper.problemaDeLongitud(codigo)
        require(problemaLongitud == null) { problemaLongitud!! }
        val titulo = etiqueta.titulo.replace("\n", " ").trim().take(32)
        require(titulo.isNotBlank()) {
            "La etiqueta no tiene nombre de producto. Revisa la ficha antes de imprimir."
        }

        raw(ESC, 0x40)
        raw(ESC, 0x74, 0x10)
        raw(ESC, 0x61, 0x01) // centrado
        raw(ESC, 0x45, 0x01)
        linea(titulo)
        raw(ESC, 0x45, 0x00)
        if (etiqueta.lineaExtra.isNotBlank()) {
            linea(etiqueta.lineaExtra.replace("\n", " ").trim().take(32))
        }
        // Code128-B nativo: GS k 73 len datos (función B de la mayoría 58/80mm).
        raw(GS, 0x77, 0x02) // ancho punto 2
        raw(GS, 0x68, 120.toByte()) // alto 120px ≈ 15mm
        raw(GS, 0x48, 0x02) // HRI debajo
        raw(GS, 0x6B, 0x49, codigo.length.toByte())
        texto(codigo)
        linea()
        raw(ESC, 0x45, 0x01)
        // Símbolo de la farmacia dueña (multi-cliente): jamás formato de otro país.
        val sim = simboloMoneda.ifBlank { "S/" }
        linea("PVP: $sim " + String.format(Locale.US, "%.2f", etiqueta.precioVenta))
        raw(ESC, 0x45, 0x00)
        linea()
        linea()
        raw(GS, 0x56, 0x00) // corte (en rollo continuo separa la etiqueta)
        return out.toByteArray()
    }
}
