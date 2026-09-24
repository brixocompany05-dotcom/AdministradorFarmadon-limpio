package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.EmisorComprobante
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Arma el ticket/boleta en ESC/POS estándar (Xprinter/Epson/Bixolon).
 * Puro Kotlin testeable: entra Venta+Emisor, salen bytes cerrados con corte.
 *
 * Subset universal: INIT, ALIGN, BOLD, FEED, CUT. Tildes en Latin-1.
 */
object TicketEscPosBuilder {

    private val ESC = 0x1B.toByte()
    val COMANDO_PULSO_CAJON = byteArrayOf(0x1B.toByte(), 0x70.toByte(), 0x00.toByte(), 0x19.toByte(), 0xFA.toByte())
    private const val ANCHO_80 = 48
    private const val ANCHO_58 = 32

    fun construir(
        venta: Venta,
        emisor: EmisorComprobante,
        anchoMm: Int = 80,
        copias: Int = 1,
        pie: String = "",
        pulsoCajon: Boolean = false
    ): ByteArray {
        val columnas = if (anchoMm == 58) ANCHO_58 else ANCHO_80
        // Moneda congelada de ESTA venta (multi-cliente): jamás "S/" quemado.
        val sim = venta.simbolo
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
        fun separador() = linea("-".repeat(columnas))
        fun soles(monto: Double) = "$sim " + String.format(Locale.US, "%.2f", monto)

        val totalCopias = copias.coerceIn(1, 5)
        val pieTexto = pie.trim().ifBlank { "Gracias por su preferencia!" }

        for (copia in 1..totalCopias) {
            raw(ESC, 0x40) // INIT
            raw(ESC, 0x74, 0x10) // WPC1252 latin-1

            centrada(emisor.nombreFarmacia.uppercase().ifBlank { "FARMACIA" })
            if (emisor.ruc.isNotBlank()) centrada("RUC: ${emisor.ruc}")
            if (emisor.direccion.isNotBlank()) centrada(recortar(emisor.direccion, columnas))
            if (emisor.sucursalNombre.isNotBlank()) centrada("Sede: ${recortar(emisor.sucursalNombre, columnas)}")
            separador()

            raw(ESC, 0x45, 0x01) // bold on
            centrada("${venta.tipoComprobante}: ${venta.numeroCompleto}")
            raw(ESC, 0x45, 0x00)
            val fecha = try {
                SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(venta.fechaHoraMs))
            } catch (_: Exception) { "" }
            fila("Fecha:", fecha)
            fila("Cajero:", venta.cajeroNombre.ifBlank { "Mostrador" })
            if (venta.cliente.tipoDocumento != "NINGUNO" && venta.cliente.numeroDocumento.isNotBlank()) {
                fila("Cliente:", recortar(venta.cliente.nombre, 22))
                fila("${venta.cliente.tipoDocumento}:", venta.cliente.numeroDocumento)
            } else {
                fila("Cliente:", "Consumidor Final")
            }
            separador()

            raw(ESC, 0x45, 0x01)
            fila("CANT/DESCRIPCION", "TOTAL")
            raw(ESC, 0x45, 0x00)
            for (item in venta.items) {
                val desc = recortar("${item.nombreProducto} (${item.presentacionNombre})", columnas - 10)
                fila("${item.cantidad}x $desc", String.format(Locale.US, "%.2f", item.subtotal))
                val lote = when {
                    item.lotesConsumidos.isNotEmpty() ->
                        item.lotesConsumidos.joinToString(",") { "L:${it.loteNumero}" }
                    item.loteSugerido.isNotBlank() -> "L:${item.loteSugerido}"
                    else -> ""
                }
                val detalle = if (lote.isNotBlank()) {
                    "  P.U. ${String.format(Locale.US, "%.2f", item.precioUnitario)} $lote"
                } else {
                    "  P.U. ${String.format(Locale.US, "%.2f", item.precioUnitario)}"
                }
                linea(recortar(detalle, columnas))
            }
            separador()
            fila("SUBTOTAL:", soles(venta.subtotal))
            if (venta.descuento > 0.0) fila("DESCUENTO:", "- " + soles(venta.descuento))
            if (venta.redondeo != 0.0) {
                val signo = if (venta.redondeo > 0.0) "+ " else "- "
                fila("REDONDEO:", signo + soles(kotlin.math.abs(venta.redondeo)))
            }
            raw(ESC, 0x45, 0x01)
            fila("TOTAL:", soles(venta.total))
            raw(ESC, 0x45, 0x00)
            separador()
            for (p in venta.pagos) {
                val op = if (p.numeroOperacion.isNotBlank()) " (Op:${p.numeroOperacion})" else ""
                fila(recortar("${p.nombreMetodo}$op", 26), soles(p.monto))
            }
            fila("Recibido:", soles(venta.montoRecibido))
            fila("Vuelto:", soles(venta.vuelto))
            separador()
            centrada("Comprobante interno")
            pieTexto.lines().forEach { l ->
                if (l.isNotBlank()) centrada(l)
            }
            linea()
            linea()
            raw(0x1D, 0x56, 0x00) // corte total
        }
        if (pulsoCajon) {
            raw(*COMANDO_PULSO_CAJON)
        }
        return out.toByteArray()
    }

    private fun recortar(s: String, max: Int): String {
        val limpio = s.replace("\n", " ").trim()
        if (max <= 0) return ""
        return if (limpio.length <= max) limpio else limpio.take(max - 1) + "·"
    }
}
