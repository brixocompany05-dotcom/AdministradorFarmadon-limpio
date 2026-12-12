package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas de la verdad contable de la pestaña Facturas / Cuentas por Pagar.
 * Sin Firebase ni Compose: solo las funciones puras que alimentan la pantalla.
 */
class CuentasPorPagarLogicaTest {

    private fun factura(
        id: String,
        numero: String = "F001-000$id",
        proveedor: String = "Droguería Los Andes",
        ruc: String = "20123456789",
        estado: String = "PENDIENTE",
        condicion: String = "Crédito",
        monto: Double = 100.0,
        pagado: Double = 0.0,
        vencimiento: String = "",
        orden: String = "ORD-2026-0001"
    ) = FacturaCompra(
        id = id,
        numeroFactura = numero,
        proveedorNombre = proveedor,
        rucProveedor = ruc,
        estadoPago = estado,
        condicionPago = condicion,
        montoTotal = monto,
        montoPagado = pagado,
        fechaVencimientoPago = vencimiento,
        pedidoNumeroOrden = orden,
        tipoDoc = "FACTURA",
        serie = "F001",
        correlativo = numero.substringAfter('-')
    )

    @Test
    fun `el resumen muestra el dinero del mes elegido`() {
        val vencida = factura("2", monto = 50.0, vencimiento = "01/01/2020")
        val pagada = factura("3", estado = "PAGADA", monto = 80.0, pagado = 80.0)
        val delPeriodo = listOf(vencida, pagada, factura("4", estado = "ANULADA", monto = 999.0))

        val r = calcularResumenFinanciero(delPeriodo)

        assertEquals(50.0, r.montoPendientePeriodo, 0.001)
        assertEquals(80.0, r.montoPagadoPeriodo, 0.001)
        assertEquals(50.0, r.montoVencidoPeriodo, 0.001)
        assertEquals(3, r.totalDelPeriodo)
        assertEquals(1, r.pendientesDelPeriodo)
        assertEquals(1, r.vencidasDelPeriodo)
        assertEquals(1, r.pagadasDelPeriodo)
    }

    @Test
    fun `una factura anulada no suma deuda ni pagos`() {
        val anulada = factura("9", estado = "ANULADA", monto = 500.0, pagado = 200.0)
        val r = calcularResumenFinanciero(listOf(anulada))
        assertEquals(0.0, r.montoPendientePeriodo, 0.001)
        assertEquals(0.0, r.montoPagadoPeriodo, 0.001)
        assertEquals(0.0, r.montoVencidoPeriodo, 0.001)
        assertEquals(1, r.totalDelPeriodo)
        assertEquals(0, r.pendientesDelPeriodo)
    }

    @Test
    fun `el mes de la factura se decide por la fecha de recepcion`() {
        val f = FacturaCompra(
            id = "mes-1",
            estadoPago = "PENDIENTE",
            montoTotal = 100.0,
            fechaRegistro = "15/10/2026"
        )
        assertTrue(perteneceAlMes(f, 2026, 9))
        assertFalse(perteneceAlMes(f, 2026, 8))
        assertFalse(perteneceAlMes(f.copy(fechaRegistro = ""), 2026, 9))
    }

    @Test
    fun `la busqueda encuentra solo por numero de comprobante`() {
        val f = factura("1", numero = "F001-000123")

        assertTrue(filtrarFacturasPorBusqueda(listOf(f), "F001-000123").isNotEmpty())
        assertTrue(filtrarFacturasPorBusqueda(listOf(f), "000123").isNotEmpty())
        // Decisión del dueño: el buscador de facturas no busca por proveedor,
        // RUC ni orden; solo por número de comprobante.
        assertTrue(filtrarFacturasPorBusqueda(listOf(f), "drogueria").isEmpty())
        assertTrue(filtrarFacturasPorBusqueda(listOf(f), "20123456789").isEmpty())
        assertTrue(filtrarFacturasPorBusqueda(listOf(f), "ORD-2026-0001").isEmpty())
        assertTrue(filtrarFacturasPorBusqueda(listOf(f), "Bayer").isEmpty())
    }

    @Test
    fun `las cantidades fraccionarias no se truncan`() {
        assertEquals("2", formatearCantidadFactura(2.0))
        assertEquals("1.50", formatearCantidadFactura(1.5))
        assertEquals("0.25", formatearCantidadFactura(0.25))
        assertEquals("0", formatearCantidadFactura(Double.NaN))
    }

    @Test
    fun `el filtro de vencidas incluye credito con fecha pasada y excluye pagadas`() {
        val vencida = factura("1", vencimiento = "01/01/2020")
        val pagada = factura("2", estado = "PAGADA", monto = 80.0, pagado = 80.0, vencimiento = "01/01/2020")
        val futura = factura("3", vencimiento = "31/12/2099")

        val filtradas = filtrarFacturasPorEstado(listOf(vencida, pagada, futura), FiltroEstadoFactura.VENCIDAS)
        assertEquals(listOf("1"), filtradas.map { it.id })
    }

    @Test
    fun `una factura no se declara saldada solo porque su estado diga pagada`() {
        val pagadaSinRespaldo = factura("10", estado = "PAGADA", monto = 100.0, pagado = 0.0)
        assertFalse(facturaSaldada(pagadaSinRespaldo))
        assertTrue(facturaConEstadoSinRespaldo(pagadaSinRespaldo))

        val pagadaConRespaldo = factura("11", estado = "PAGADA", monto = 100.0, pagado = 100.0)
        assertTrue(facturaSaldada(pagadaConRespaldo))
        assertFalse(facturaConEstadoSinRespaldo(pagadaConRespaldo))

        val cubiertaSinRespaldo = factura("12", estado = "CUBIERTA POR CRÉDITO", monto = 100.0)
        assertFalse(facturaSaldada(cubiertaSinRespaldo))
        assertTrue(facturaConEstadoSinRespaldo(cubiertaSinRespaldo))

        val pendienteConPago = factura("13", estado = "PENDIENTE", monto = 100.0, pagado = 100.0)
        assertTrue(facturaSaldada(pendienteConPago))
        assertFalse(facturaConEstadoSinRespaldo(pendienteConPago))
    }

    @Test
    fun `el resumen no cuenta como pagada una factura sin respaldo financiero`() {
        val pagadaSinRespaldo = factura("14", estado = "PAGADA", monto = 100.0, pagado = 0.0)
        val r = calcularResumenFinanciero(listOf(pagadaSinRespaldo))
        assertEquals(1, r.pendientesDelPeriodo)
        assertEquals(0, r.pagadasDelPeriodo)
        assertEquals(100.0, r.montoPendientePeriodo, 0.001)
    }

    @Test
    fun `el filtro de pagadas excluye una factura marcada pagada sin abonos`() {
        val sinRespaldo = factura("15", estado = "PAGADA", monto = 100.0, pagado = 0.0)
        val conRespaldo = factura("16", estado = "PAGADA", monto = 100.0, pagado = 100.0)
        val pagadas = filtrarFacturasPorEstado(listOf(sinRespaldo, conRespaldo), FiltroEstadoFactura.PAGADAS)
        assertEquals(listOf("16"), pagadas.map { it.id })
    }
}
