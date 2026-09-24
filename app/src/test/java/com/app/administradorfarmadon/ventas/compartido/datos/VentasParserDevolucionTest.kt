package com.app.administradorfarmadon.ventas.compartido.datos

import com.app.administradorfarmadon.ventas.compartido.logica.CondicionDevolucion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class VentasParserDevolucionTest {

    @Test
    fun parseDevolucion_conDatosCompletos_parseaPresentacionIdYDemasCampos() {
        val rawData = mapOf<String, Any>(
            "ventaId" to "v123",
            "numeroVenta" to "V-001",
            "tipoDocumento" to "NOTA_CREDITO",
            "serie" to "NC01",
            "correlativo" to 5L,
            "numeroCompleto" to "NC01-00000005",
            "estadoFiscal" to "EMITIDO",
            "montoReembolso" to 45.50,
            "metodoReembolso" to "EFECTIVO",
            "motivo" to "Producto defectuoso",
            "usuarioId" to "u1",
            "usuarioNombre" to "Juan Perez",
            "cajaSesionId" to "cs1",
            "cajaId" to "c1",
            "fechaMs" to 1700000000000L,
            "diaClave" to "2026-09-17",
            "costoTotalDevuelto" to 30.00,
            "items" to listOf(
                mapOf(
                    "productoId" to "p1",
                    "nombreProducto" to "Paracetamol 500mg",
                    "presentacionId" to "pres_caja",
                    "presentacionNombre" to "Caja x 100",
                    "cantidad" to 2,
                    "precioUnitario" to 22.75,
                    "monto" to 45.50,
                    "costoUnitarioReal" to 15.00,
                    "montoCosto" to 30.00,
                    "condicion" to CondicionDevolucion.APTA
                )
            )
        )

        val dev = VentasParser.parseDevolucion("dev_doc_1", rawData)

        assertNotNull(dev)
        assertEquals("dev_doc_1", dev?.id)
        assertEquals("v123", dev?.ventaId)
        assertEquals("V-001", dev?.numeroVenta)
        assertEquals("NC01-00000005", dev?.numeroCompleto)
        assertEquals(45.50, dev?.montoReembolso ?: 0.0, 0.001)
        assertEquals(1, dev?.items?.size)

        val item = dev?.items?.first()
        assertNotNull(item)
        assertEquals("p1", item?.productoId)
        assertEquals("Paracetamol 500mg", item?.nombreProducto)
        assertEquals("pres_caja", item?.presentacionId)
        assertEquals("Caja x 100", item?.presentacionNombre)
        assertEquals(2, item?.cantidad)
        assertEquals(22.75, item?.precioUnitario ?: 0.0, 0.001)
        assertEquals(45.50, item?.monto ?: 0.0, 0.001)
    }

    @Test
    fun parseDevolucion_conDataNull_retornaNull() {
        val dev = VentasParser.parseDevolucion("dev_null", null)
        assertNull(dev)
    }
}
