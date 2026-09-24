package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.EmisorComprobante
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generador ESC/POS para impresión térmica de Nota de Crédito / Constancia de Devolución.
 * Puro Kotlin testeable: entra DevolucionVenta + Emisor, salen bytes cerrados con un solo corte.
 *
 * Subset universal: INIT, ALIGN, BOLD, FEED, CUT. Tildes en Latin-1.
 * Formatos de papel soportados: 58 mm (32 col) y 80 mm (48 col).
 */
object NotaCreditoEscPosBuilder {

    private val ESC = 0x1B.toByte()
    private const val ANCHO_80 = 48
    private const val ANCHO_58 = 32

    fun construir(
        devolucion: DevolucionVenta,
        emisor: EmisorComprobante,
        cliente: ClienteDeVenta = ClienteDeVenta(),
        anchoMm: Int = 80,
        copias: Int = 1,
        simboloMoneda: String = "S/",
        pie: String = ""
    ): ByteArray {
        val columnas = if (anchoMm == 58) ANCHO_58 else ANCHO_80
        val sim = simboloMoneda.ifBlank { "S/" }
        val out = ByteArrayOutputStream()

        fun raw(vararg b: Byte) = out.write(b)
        fun texto(s: String) {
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
        fun formatoDinero(monto: Double) = "$sim " + String.format(Locale.US, "%.2f", monto)

        val totalCopias = copias.coerceIn(1, 5)

        for (copia in 1..totalCopias) {
            raw(ESC, 0x40) // INIT
            raw(ESC, 0x74, 0x10) // WPC1252 latin-1

            // 1. Encabezado de la farmacia
            centrada(emisor.nombreFarmacia.uppercase().ifBlank { "FARMACIA" })
            if (emisor.ruc.isNotBlank()) centrada("RUC: ${emisor.ruc}")
            if (emisor.direccion.isNotBlank()) centrada(recortar(emisor.direccion, columnas))
            if (emisor.sucursalNombre.isNotBlank()) centrada("Sede: ${recortar(emisor.sucursalNombre, columnas)}")
            separador()

            // 2. Título de Nota de Crédito y Referencia
            raw(ESC, 0x45, 0x01) // Bold on
            val numNC = devolucion.numeroCompleto.ifBlank { "${devolucion.serie}-${devolucion.correlativo}" }
            centrada("NOTA DE CREDITO: $numNC")
            raw(ESC, 0x45, 0x00) // Bold off

            val refTexto = when {
                devolucion.numeroVenta.startsWith("B", ignoreCase = true) -> "BOLETA ${devolucion.numeroVenta}"
                devolucion.numeroVenta.startsWith("F", ignoreCase = true) -> "FACTURA ${devolucion.numeroVenta}"
                devolucion.serie.startsWith("FC", ignoreCase = true) -> "FACTURA ${devolucion.numeroVenta}"
                else -> "BOLETA ${devolucion.numeroVenta}"
            }
            fila("Ref.:", refTexto)

            val fecha = try {
                if (devolucion.fechaMs > 0L) {
                    SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(devolucion.fechaMs))
                } else ""
            } catch (_: Exception) { "" }
            if (fecha.isNotBlank()) fila("Fecha:", fecha)
            fila("Cajero:", devolucion.usuarioNombre.ifBlank { "Mostrador" })

            // Cliente
            if (cliente.tipoDocumento != "NINGUNO" && cliente.numeroDocumento.isNotBlank()) {
                fila("Cliente:", recortar(cliente.nombre.ifBlank { "Cliente General" }, 22))
                fila("${cliente.tipoDocumento}:", cliente.numeroDocumento)
            } else {
                val nom = cliente.nombre.trim()
                fila("Cliente:", if (nom.isNotBlank() && nom != "Consumidor Final") recortar(nom, 22) else "Consumidor Final")
            }
            separador()

            // 3. Ítems devueltos
            raw(ESC, 0x45, 0x01)
            fila("CANT/DESCRIPCION", "TOTAL")
            raw(ESC, 0x45, 0x00)

            for (item in devolucion.items) {
                val desc = recortar("${item.nombreProducto} (${item.presentacionNombre})", columnas - 10)
                fila("${item.cantidad}x $desc", String.format(Locale.US, "%.2f", item.monto))
                val cond = if (item.condicion.isNotBlank()) " [${item.condicion}]" else ""
                val detalle = "  P.U. ${String.format(Locale.US, "%.2f", item.precioUnitario)}$cond"
                linea(recortar(detalle, columnas))
            }
            separador()

            // 4. Total devuelto
            raw(ESC, 0x45, 0x01)
            fila("TOTAL DEVUELTO:", formatoDinero(devolucion.montoReembolso))
            raw(ESC, 0x45, 0x00)
            separador()

            // 5. Forma de reembolso y motivo
            fila("Forma:", devolucion.metodoReembolso)
            if (devolucion.motivo.isNotBlank()) {
                fila("Motivo:", recortar(devolucion.motivo, columnas - 8))
            }
            if (devolucion.esCambio) {
                fila("Cambio por:", devolucion.ventaNuevaNumero.ifBlank { "Venta nueva" })
            }
            separador()

            centrada("Comprobante interno de devolucion")
            if (pie.isNotBlank()) {
                pie.lines().forEach { l ->
                    if (l.isNotBlank()) centrada(l)
                }
            }

            linea()
            linea()
            raw(0x1D, 0x56, 0x00) // Un solo corte total por copia
        }

        return out.toByteArray()
    }

    private fun recortar(s: String, max: Int): String {
        val limpio = s.replace("\n", " ").trim()
        if (max <= 0) return ""
        return if (limpio.length <= max) limpio else limpio.take(max - 1) + "·"
    }
}
