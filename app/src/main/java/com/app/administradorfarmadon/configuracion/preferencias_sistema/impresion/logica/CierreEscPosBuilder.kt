package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica

import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.EmisorComprobante
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Generador puro en ESC/POS del Reporte de Cierre de Turno.
 * Compatible con impresoras térmicas de 58 mm (32 col) y 80 mm (48 col).
 * Puro Kotlin testeable: entra CajaSesion + EmisorComprobante, salen bytes con corte total.
 */
object CierreEscPosBuilder {

    private val ESC = 0x1B.toByte()
    private const val ANCHO_80 = 48
    private const val ANCHO_58 = 32

    fun construir(
        sesion: CajaSesion,
        emisor: EmisorComprobante,
        anchoMm: Int = 80,
        simboloMoneda: String = "S/"
    ): ByteArray {
        val columnas = if (anchoMm == 58) ANCHO_58 else ANCHO_80
        val sim = simboloMoneda.ifBlank { "S/" }
        val out = ByteArrayOutputStream()

        fun raw(vararg b: Byte) = out.write(b)
        fun texto(s: String) {
            // Latin-1 conserva ñ/tildes en térmicas estándar.
            out.write(s.toByteArray(Charsets.ISO_8859_1))
        }
        fun linea(s: String = "") = texto(s + "\n")
        fun centrada(s: String) {
            raw(ESC, 0x61, 0x01)
            linea(recortar(s, columnas))
            raw(ESC, 0x61, 0x00)
        }
        fun fila(izq: String, der: String) {
            val d = recortar(der, columnas)
            val espacio = (columnas - recortar(izq, columnas - d.length).length - d.length).coerceAtLeast(1)
            linea(recortar(izq, columnas - d.length - 1) + " ".repeat(espacio) + d)
        }
        fun separadorSimple() = linea("-".repeat(columnas))
        fun separadorDoble() = linea("=".repeat(columnas))
        fun soles(monto: Double) = "$sim " + String.format(Locale.US, "%.2f", monto)

        val fmtFecha = try {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).apply {
                timeZone = ZonaComercial.horaria()
            }
        } catch (_: Exception) {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        }

        // 1. INIT & WPC1252 latin-1
        raw(ESC, 0x40)
        raw(ESC, 0x74, 0x10)

        // 2. Cabecera Farmacia
        separadorDoble()
        centrada(emisor.nombreFarmacia.uppercase().ifBlank { "FARMACIA" })
        val partesFiscales = buildList {
            if (emisor.ruc.isNotBlank()) add("RUC: ${emisor.ruc}")
            if (emisor.sucursalNombre.isNotBlank()) add("Sede: ${emisor.sucursalNombre}")
        }
        if (partesFiscales.isNotEmpty()) {
            val lineaFiscal = partesFiscales.joinToString(" · ")
            if (lineaFiscal.length <= columnas) {
                centrada(lineaFiscal)
            } else {
                partesFiscales.forEach { centrada(it) }
            }
        }
        if (emisor.direccion.isNotBlank()) {
            centrada(recortar(emisor.direccion, columnas))
        }
        separadorDoble()

        // 3. Título del Reporte
        raw(ESC, 0x45, 0x01) // BOLD ON
        centrada("REPORTE DE CIERRE DE TURNO")
        raw(ESC, 0x45, 0x00) // BOLD OFF

        val cajeroNombre = sesion.cerradoPorNombre.ifBlank {
            sesion.abiertoPorNombre.ifBlank { "Cajero" }
        }
        fila("Cajero:", cajeroNombre)

        val fechaApertura = if (sesion.aperturaMs > 0L) {
            try { fmtFecha.format(Date(sesion.aperturaMs)) } catch (_: Exception) { sesion.aperturaLegible }
        } else {
            sesion.aperturaLegible.ifBlank { "--" }
        }
        fila("Apertura:", fechaApertura)

        val fechaCierre = if (sesion.cierreMs > 0L) {
            try { fmtFecha.format(Date(sesion.cierreMs)) } catch (_: Exception) { sesion.cierreLegible }
        } else {
            sesion.cierreLegible.ifBlank { "--" }
        }
        fila("Cierre:", fechaCierre)
        separadorSimple()

        // 4. Fondo inicial
        fila("FONDO INICIAL:", soles(sesion.fondoInicial))

        // 5. Ventas por medio
        if (sesion.ventasPorMetodo.isNotEmpty()) {
            linea("VENTAS POR MEDIO:")
            sesion.ventasPorMetodo.forEach { (metodo, monto) ->
                val nombreMetodo = "  " + metodo.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
                fila(nombreMetodo, soles(monto))
            }
        }

        // 6. Total ventas y desglose conteo
        raw(ESC, 0x45, 0x01) // BOLD ON
        fila("TOTAL VENTAS:", soles(sesion.totalVentas))
        raw(ESC, 0x45, 0x00) // BOLD OFF
        if (sesion.cantidadVentas > 0 || sesion.cantidadDevoluciones > 0) {
            val subVentas = "  (${sesion.cantidadVentas} ventas · ${sesion.cantidadDevoluciones} devoluciones)"
            linea(recortar(subVentas, columnas))
        }

        // 7. Ingresos y Retiros
        if (sesion.ingresos > 0.0) {
            fila("Ingresos de caja:", soles(sesion.ingresos))
        }
        if (sesion.retiros > 0.0) {
            fila("Retiros de caja:", "- " + soles(sesion.retiros))
        }
        if (sesion.devolucionesEfectivo > 0.0) {
            fila("Devoluciones efec.:", "- " + soles(sesion.devolucionesEfectivo))
        }
        separadorSimple()

        // 8. Arqueo y Diferencia
        fila("ESPERADO EN CAJA:", soles(sesion.efectivoEsperado))
        fila("CONTADO FÍSICO:", soles(sesion.efectivoContado))
        val dif = sesion.diferenciaEfectivo
        val difTexto = when {
            dif > 0.009 -> "+ " + soles(dif)
            dif < -0.009 -> "- " + soles(abs(dif))
            else -> soles(0.0)
        }
        raw(ESC, 0x45, 0x01) // BOLD ON
        fila("DIFERENCIA:", difTexto)
        raw(ESC, 0x45, 0x00) // BOLD OFF
        separadorSimple()

        // 9. Desglose de gaveta
        val tokensGaveta = sesion.conteoDenominaciones
            .filter { it.value > 0 }
            .entries
            .sortedByDescending { it.key.toDoubleOrNull() ?: 0.0 }
            .map { (denom, cant) -> "${denom}x$cant" }
        if (tokensGaveta.isNotEmpty()) {
            linea("DESGLOSE DE GAVETA:")
            var lineaActual = "  "
            for (tok in tokensGaveta) {
                if (lineaActual.length + tok.length + 2 > columnas) {
                    linea(lineaActual.trimEnd())
                    lineaActual = "  $tok  "
                } else {
                    lineaActual += "$tok  "
                }
            }
            if (lineaActual.isNotBlank()) {
                linea(lineaActual.trimEnd())
            }
            separadorSimple()
        }

        // 10. Observaciones
        if (sesion.observaciones.isNotBlank()) {
            linea("Observaciones:")
            sesion.observaciones.trim().lines().forEach { obsLinea ->
                linea("  " + recortar(obsLinea, columnas - 2))
            }
            separadorDoble()
        } else {
            separadorDoble()
        }

        // 11. Firma y corte de papel
        linea("Firma: __________________________")
        linea()
        linea()
        raw(0x1D, 0x56, 0x00) // corte total

        return out.toByteArray()
    }

    private fun recortar(s: String, max: Int): String {
        val limpio = s.replace("\n", " ").trim()
        if (max <= 0) return ""
        return if (limpio.length <= max) limpio else limpio.take(max - 1) + "·"
    }
}
