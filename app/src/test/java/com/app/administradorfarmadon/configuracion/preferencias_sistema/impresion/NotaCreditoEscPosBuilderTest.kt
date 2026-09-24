package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion

import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.NotaCreditoEscPosBuilder
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.EmisorComprobante
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemDevolucion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotaCreditoEscPosBuilderTest {

    private val emisorEjemplo = EmisorComprobante(
        nombreFarmacia = "Farmacia San Juan",
        ruc = "20601234567",
        direccion = "Av. Los Sauces 456",
        sucursalNombre = "Sede Central"
    )

    private val devolucionEjemplo = DevolucionVenta(
        id = "dev_123",
        ventaId = "v_999",
        numeroVenta = "B001-000121",
        tipoDocumento = "NOTA_CREDITO",
        serie = "BC01",
        correlativo = 42L,
        numeroCompleto = "BC01-000042",
        items = listOf(
            ItemDevolucion(
                productoId = "p1",
                nombreProducto = "Amoxicilina 500mg",
                presentacionNombre = "Caja x 20",
                cantidad = 2,
                precioUnitario = 15.0,
                monto = 30.0,
                condicion = "APTA"
            )
        ),
        montoReembolso = 30.0,
        metodoReembolso = "EFECTIVO",
        motivo = "Cliente compro producto equivocado",
        usuarioNombre = "Juan Cajero",
        fechaMs = 1726500000000L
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
    fun `titulo, referencia, items, total y un solo corte`() {
        val cliente = ClienteDeVenta(
            tipoDocumento = "DNI",
            numeroDocumento = "12345678",
            nombre = "Maria Lopez"
        )
        val bytes = NotaCreditoEscPosBuilder.construir(
            devolucion = devolucionEjemplo,
            emisor = emisorEjemplo,
            cliente = cliente,
            copias = 1
        )
        val texto = String(bytes, Charsets.ISO_8859_1)

        // Encabezado
        assertTrue("Debe incluir nombre de la farmacia", texto.contains("FARMACIA SAN JUAN"))
        assertTrue("Debe incluir RUC", texto.contains("RUC: 20601234567"))
        assertTrue("Debe incluir Sede", texto.contains("Sede: Sede Central"))

        // Título y Referencia
        assertTrue("Debe incluir NOTA DE CREDITO con su numero", texto.contains("NOTA DE CREDITO: BC01-000042"))
        assertTrue("Debe incluir referencia a venta", texto.contains("Ref.:") && texto.contains("BOLETA B001-000121"))

        // Cliente
        assertTrue("Debe incluir nombre del cliente", texto.contains("Maria Lopez"))
        assertTrue("Debe incluir DNI", texto.contains("12345678"))

        // Ítems
        assertTrue("Debe incluir item y cantidad", texto.contains("2x Amoxicilina 500mg"))
        assertTrue("Debe incluir condicion del item", texto.contains("[APTA]"))

        // Total Devuelto
        assertTrue("Debe incluir TOTAL DEVUELTO", texto.contains("TOTAL DEVUELTO:"))
        assertTrue("Debe incluir monto 30.00", texto.contains("30.00"))

        // Forma y motivo
        assertTrue("Debe incluir Forma de reembolso", texto.contains("Forma:") && texto.contains("EFECTIVO"))
        assertTrue("Debe incluir Motivo", texto.contains("Motivo:") && texto.contains("equivocado"))

        // Un solo corte por copia
        assertEquals("Debe tener exactamente un corte para 1 copia", 1, contarCortes(bytes))
    }

    @Test
    fun `dos copias generan dos cortes`() {
        val bytes = NotaCreditoEscPosBuilder.construir(
            devolucion = devolucionEjemplo,
            emisor = emisorEjemplo,
            copias = 2
        )
        assertEquals("Debe tener exactamente dos cortes para 2 copias", 2, contarCortes(bytes))
    }

    @Test
    fun `factura genera referencia a FACTURA`() {
        val devFactura = devolucionEjemplo.copy(
            numeroVenta = "F001-000050",
            serie = "FC01",
            numeroCompleto = "FC01-000010"
        )
        val bytes = NotaCreditoEscPosBuilder.construir(
            devolucion = devFactura,
            emisor = emisorEjemplo
        )
        val texto = String(bytes, Charsets.ISO_8859_1)
        assertTrue("Debe referenciar a FACTURA", texto.contains("FACTURA F001-000050"))
    }
}
