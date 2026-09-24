package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion

import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.TicketEscPosBuilder
import com.app.administradorfarmadon.ventas.compartido.modelo.EmisorComprobante
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TicketEscPosBuilderTest {

    private val emisorEjemplo = EmisorComprobante(
        nombreFarmacia = "Farmacia Central",
        ruc = "20123456789",
        direccion = "Av. Principal 123",
        sucursalNombre = "Sede Norte"
    )

    private val ventaEjemplo = Venta(
        id = "v_12345",
        numeroCompleto = "B001-00000001",
        tipoComprobante = "BOLETA",
        serie = "B001",
        correlativo = 1L,
        total = 25.0,
        subtotal = 25.0,
        montoRecibido = 30.0,
        vuelto = 5.0,
        items = listOf(
            ItemVenta(
                productoId = "p1",
                nombreProducto = "Paracetamol 500mg",
                presentacionNombre = "Caja x 100",
                cantidad = 1,
                precioUnitario = 25.0,
                subtotal = 25.0
            )
        ),
        pagos = listOf(
            PagoVenta(
                tipoId = "EFECTIVO",
                nombreMetodo = "Efectivo",
                monto = 25.0
            )
        )
    )

    private fun contarCortes(bytes: ByteArray): Int {
        val cutCommand = byteArrayOf(0x1D.toByte(), 0x56.toByte(), 0x00.toByte())
        var count = 0
        for (i in 0..bytes.size - cutCommand.size) {
            if (bytes[i] == cutCommand[0] &&
                bytes[i + 1] == cutCommand[1] &&
                bytes[i + 2] == cutCommand[2]
            ) {
                count++
            }
        }
        return count
    }

    @Test
    fun `pie configurado se estampa en el ticket`() {
        val piePersonalizado = "Que tenga un bendecido dia"
        val bytes = TicketEscPosBuilder.construir(
            venta = ventaEjemplo,
            emisor = emisorEjemplo,
            copias = 1,
            pie = piePersonalizado
        )
        val contenido = String(bytes, Charsets.ISO_8859_1)
        assertTrue(contenido.contains(piePersonalizado))
        assertEquals(1, contarCortes(bytes))
    }

    @Test
    fun `pie vacio utiliza mensaje por defecto`() {
        val bytes = TicketEscPosBuilder.construir(
            venta = ventaEjemplo,
            emisor = emisorEjemplo,
            copias = 1,
            pie = ""
        )
        val contenido = String(bytes, Charsets.ISO_8859_1)
        assertTrue(contenido.contains("Gracias por su preferencia!"))
        assertEquals(1, contarCortes(bytes))
    }

    @Test
    fun `N copias repiten el bloque completo y el corte`() {
        val bytes3Copias = TicketEscPosBuilder.construir(
            venta = ventaEjemplo,
            emisor = emisorEjemplo,
            copias = 3,
            pie = "Vuelva pronto"
        )
        assertEquals(3, contarCortes(bytes3Copias))
    }

    @Test
    fun `copias se acotan entre 1 y 5`() {
        val bytesMenorQue1 = TicketEscPosBuilder.construir(
            venta = ventaEjemplo,
            emisor = emisorEjemplo,
            copias = 0
        )
        assertEquals(1, contarCortes(bytesMenorQue1))

        val bytesMayorQue5 = TicketEscPosBuilder.construir(
            venta = ventaEjemplo,
            emisor = emisorEjemplo,
            copias = 10
        )
        assertEquals(5, contarCortes(bytesMayorQue5))
    }

    private fun contarPulsosCajon(bytes: ByteArray): Int {
        val pulso = TicketEscPosBuilder.COMANDO_PULSO_CAJON
        var count = 0
        for (i in 0..bytes.size - pulso.size) {
            var coincide = true
            for (j in pulso.indices) {
                if (bytes[i + j] != pulso[j]) {
                    coincide = false
                    break
                }
            }
            if (coincide) count++
        }
        return count
    }

    @Test
    fun `ticket con pulso de cajon encendido incluye el comando una sola vez al final`() {
        val bytes = TicketEscPosBuilder.construir(
            venta = ventaEjemplo,
            emisor = emisorEjemplo,
            copias = 2,
            pulsoCajon = true
        )
        assertEquals(1, contarPulsosCajon(bytes))
        val pulso = TicketEscPosBuilder.COMANDO_PULSO_CAJON
        val finalBytes = bytes.takeLast(pulso.size).toByteArray()
        assertTrue(finalBytes.contentEquals(pulso))
    }

    @Test
    fun `ticket con pulso de cajon apagado no incluye el comando`() {
        val bytes = TicketEscPosBuilder.construir(
            venta = ventaEjemplo,
            emisor = emisorEjemplo,
            copias = 2,
            pulsoCajon = false
        )
        assertEquals(0, contarPulsosCajon(bytes))
    }

    @Test
    fun `ticket con redondeo negativo imprime linea REDONDEO con signo menos`() {
        val ventaConRedondeoNeg = ventaEjemplo.copy(
            subtotal = 12.34,
            redondeo = -0.04,
            total = 12.30
        )
        val bytes = TicketEscPosBuilder.construir(
            venta = ventaConRedondeoNeg,
            emisor = emisorEjemplo,
            copias = 1
        )
        val contenido = String(bytes, Charsets.ISO_8859_1)
        assertTrue(contenido.contains("REDONDEO:"))
        assertTrue(contenido.contains("- S/ 0.04"))
        assertTrue(contenido.contains("TOTAL:"))
        assertTrue(contenido.contains("S/ 12.30"))
    }

    @Test
    fun `ticket con redondeo positivo imprime linea REDONDEO con signo mas`() {
        val ventaConRedondeoPos = ventaEjemplo.copy(
            subtotal = 12.35,
            redondeo = 0.05,
            total = 12.40
        )
        val bytes = TicketEscPosBuilder.construir(
            venta = ventaConRedondeoPos,
            emisor = emisorEjemplo,
            copias = 1
        )
        val contenido = String(bytes, Charsets.ISO_8859_1)
        assertTrue(contenido.contains("REDONDEO:"))
        assertTrue(contenido.contains("+ S/ 0.05"))
        assertTrue(contenido.contains("TOTAL:"))
        assertTrue(contenido.contains("S/ 12.40"))
    }

    @Test
    fun `ticket sin redondeo no imprime linea REDONDEO`() {
        val bytes = TicketEscPosBuilder.construir(
            venta = ventaEjemplo.copy(redondeo = 0.0),
            emisor = emisorEjemplo,
            copias = 1
        )
        val contenido = String(bytes, Charsets.ISO_8859_1)
        org.junit.Assert.assertFalse(contenido.contains("REDONDEO:"))
    }
}
