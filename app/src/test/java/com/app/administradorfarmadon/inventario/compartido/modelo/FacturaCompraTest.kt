package com.app.administradorfarmadon.inventario.compartido.modelo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FacturaCompraTest {

    @Test
    fun `el total de la factura no se reduce por una entrega parcial`() {
        val factura = FacturaCompra(
            condicionPago = "Contado",
            montoTotal = 1000.0,
            montoAcumulado = 600.0,
            montoPagado = 0.0,
            items = listOf(ItemFacturaCompra(costoTotal = 600.0))
        )

        assertEquals(1000.0, factura.totalEfectivo, 0.001)
        assertEquals(1000.0, factura.saldoPendienteReal, 0.001)
        assertFalse(factura.esTotalmentePagada)
    }

    @Test
    fun `una factura contado solo queda pagada cuando existe pago real`() {
        val factura = FacturaCompra(
            condicionPago = "Contado",
            montoTotal = 1000.0,
            montoAcumulado = 600.0,
            montoPagado = 1000.0
        )

        assertEquals(0.0, factura.saldoPendienteReal, 0.001)
        assertTrue(factura.esTotalmentePagada)
    }

    @Test
    fun `al quitar el pago contado la factura vuelve a quedar pendiente`() {
        val facturaRevertida = FacturaCompra(
            condicionPago = "Contado",
            montoTotal = 1000.0,
            montoPagado = 0.0,
            estadoPago = "PENDIENTE"
        )

        assertEquals(1000.0, facturaRevertida.saldoPendienteReal, 0.001)
        assertFalse(facturaRevertida.esTotalmentePagada)
    }

    @Test
    fun `una nota de credito reduce la deuda viva y salda la factura`() {
        val factura = FacturaCompra(
            condicionPago = "Contado",
            montoTotal = 1200.0,
            montoAcumulado = 800.0,
            montoPagado = 800.0,
            ajustesFactura = listOf(
                AjusteFactura(
                    numeroDocumento = "NC-014",
                    monto = 400.0,
                    motivo = "Mercadería facturada que nunca llegó"
                )
            )
        )

        assertEquals(1200.0, factura.totalPapel, 0.001)
        assertEquals(400.0, factura.totalAjustes, 0.001)
        assertEquals(800.0, factura.totalEfectivo, 0.001)
        assertEquals(0.0, factura.saldoPendienteReal, 0.001)
        assertTrue(factura.esTotalmentePagada)
    }

    @Test
    fun `sin ajustes el total efectivo es el total del papel`() {
        val factura = FacturaCompra(
            montoTotal = 1200.0,
            montoAcumulado = 600.0
        )

        assertEquals(1200.0, factura.totalEfectivo, 0.001)
        assertEquals(0.0, factura.totalAjustes, 0.001)
        assertFalse(factura.esTotalmentePagada)
    }

    @Test
    fun `fecha de emision del papel se conserva independientemente de la fecha de registro`() {
        val factura = FacturaCompra(
            montoTotal = 500.0,
            fechaEmision = "05/08/2026",
            fechaRegistro = "03/09/2026"
        )

        assertEquals("05/08/2026", factura.fechaEmision)
        assertEquals("03/09/2026", factura.fechaRegistro)
    }

    @Test
    fun `factura sin fecha de emision de papel maneja string vacio sin fallar`() {
        val factura = FacturaCompra(
            montoTotal = 500.0,
            fechaEmision = "",
            fechaRegistro = "03/09/2026"
        )

        assertEquals("", factura.fechaEmision)
        assertEquals("03/09/2026", factura.fechaRegistro)
    }

    @Test
    fun `factura compra almacena creadoElTimestamp correctamente`() {
        val now = com.google.firebase.Timestamp.now()
        val factura = FacturaCompra(
            numeroFactura = "F-001",
            creadoElTimestamp = now
        )
        assertEquals(now, factura.creadoElTimestamp)
    }

    @Test
    fun `parsearFechaSegura ordena fechas cronologicamente y no lexicograficamente`() {
        val parser = com.app.administradorfarmadon.inventario.compartido.datos.FacturaCompraRepository.Companion::parsearFechaSegura
        val msEnero = parser("15/01/2026")
        val msDiciembre = parser("01/12/2025")

        // 15/01/2026 es posterior a 01/12/2025
        assertTrue(msEnero > msDiciembre)

        val fc1 = FacturaCompra(numeroFactura = "F1", fechaEmision = "15/01/2026")
        val fc2 = FacturaCompra(numeroFactura = "F2", fechaEmision = "01/12/2025")
        val lista = listOf(fc2, fc1).sortedByDescending { fc ->
            fc.creadoElTimestamp?.toDate()?.time
                ?: parser(fc.fechaEmision).takeIf { ms -> ms > 0L }
                ?: parser(fc.fechaRegistro)
        }
        assertEquals("F1", lista.first().numeroFactura)
        assertEquals("F2", lista.last().numeroFactura)
    }

    @Test
    fun `consolidarItemsFactura consolida entregas parciales del mismo producto y lote sumando cantidades y costos`() {
        val entrega1 = listOf(
            mapOf(
                "productoId" to "prod-ibu",
                "productoNombre" to "Ibuprofeno 400mg",
                "empaque" to "Caja x 20",
                "loteNumero" to "F-100",
                "vencimiento" to "12/2027",
                "cantidadTotal" to 40.0,
                "cantidadComprada" to 40.0,
                "bonificacionGratis" to 0.0,
                "costoTotal" to 400.0,
                "costoUnitario" to 10.0
            )
        )
        val entrega2 = listOf(
            mapOf(
                "productoId" to "prod-ibu",
                "productoNombre" to "Ibuprofeno 400mg",
                "empaque" to "Caja x 20",
                "loteNumero" to "F-100",
                "vencimiento" to "12/2027",
                "cantidadTotal" to 60.0,
                "cantidadComprada" to 60.0,
                "bonificacionGratis" to 0.0,
                "costoTotal" to 600.0,
                "costoUnitario" to 10.0
            )
        )

        val consolidado = com.app.administradorfarmadon.inventario.compartido.datos.IngresoMercaderiaRepository.consolidarItemsFactura(entrega1, entrega2)

        // Debe quedar 1 sola fila consolidada (no duplicar filas en Cuentas por Pagar)
        assertEquals(1, consolidado.size)
        val fila = consolidado.first()
        assertEquals(100.0, (fila["cantidadTotal"] as Number).toDouble(), 0.001)
        assertEquals(100.0, (fila["cantidadComprada"] as Number).toDouble(), 0.001)
        assertEquals(1000.0, (fila["costoTotal"] as Number).toDouble(), 0.001)
        assertEquals(10.0, (fila["costoUnitario"] as Number).toDouble(), 0.001)
    }

    @Test
    fun `consolidarItemsFactura mantiene filas separadas si el lote es diferente para preservar verdad de lotes`() {
        val entrega1 = listOf(
            mapOf(
                "productoId" to "prod-ibu",
                "productoNombre" to "Ibuprofeno 400mg",
                "loteNumero" to "LOTE-A",
                "vencimiento" to "12/2027",
                "cantidadTotal" to 40.0,
                "costoTotal" to 400.0,
                "costoUnitario" to 10.0
            )
        )
        val entrega2 = listOf(
            mapOf(
                "productoId" to "prod-ibu",
                "productoNombre" to "Ibuprofeno 400mg",
                "loteNumero" to "LOTE-B",
                "vencimiento" to "06/2028",
                "cantidadTotal" to 60.0,
                "costoTotal" to 600.0,
                "costoUnitario" to 10.0
            )
        )

        val consolidado = com.app.administradorfarmadon.inventario.compartido.datos.IngresoMercaderiaRepository.consolidarItemsFactura(entrega1, entrega2)

        // Dos lotes físicamente distintos deben ser dos filas legítimas
        assertEquals(2, consolidado.size)
        assertEquals("LOTE-A", consolidado[0]["loteNumero"])
        assertEquals(40.0, (consolidado[0]["cantidadTotal"] as Number).toDouble(), 0.001)
        assertEquals("LOTE-B", consolidado[1]["loteNumero"])
        assertEquals(60.0, (consolidado[1]["cantidadTotal"] as Number).toDouble(), 0.001)
    }
}
