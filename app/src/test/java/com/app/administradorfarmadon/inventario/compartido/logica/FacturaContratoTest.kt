package com.app.administradorfarmadon.inventario.compartido.logica

import org.junit.Assert.*
import org.junit.Test

/**
 * Padre de factura: creación completa y retoque con la misma forma.
 */
class FacturaContratoTest {

    @Test
    fun `creacion trae sus 22 llaves`() {
        val factura = FacturaContrato.facturaCreacion(
            id = "f1",
            numeroFactura = "F001-1",
            tipoDoc = "FACTURA",
            serie = "F001",
            correlativo = "1",
            fechaEmision = "14/10/2026",
            fechaRecepcion = "14/10/2026",
            proveedorId = "p1",
            proveedorNombre = "Droguería X",
            rucProveedor = "123",
            pedidoId = "ped1",
            condicionPago = "Contado",
            fechaVencimientoPago = "",
            estadoPago = "PAGADA",
            montoTotal = 100.0,
            montoAcumulado = 100.0,
            montoPagado = 100.0,
            abonos = emptyList(),
            items = emptyList(),
            usuarioRegistroEmail = "a@f.pe"
        )
        assertEquals(FacturaContrato.LLAVES_CREACION, factura.keys.toList())
        assertEquals("F001-1", factura["numeroFactura"])
        assertEquals("PAGADA", factura["estadoPago"])
    }

    @Test
    fun `reuso solo toca deuda y respaldos`() {
        val retoque = FacturaContrato.facturaReuso(
            abonos = emptyList(),
            montoPagado = 50.0,
            estadoPago = "PARCIAL",
            items = emptyList(),
            montoAcumulado = 100.0
        )
        assertEquals(FacturaContrato.LLAVES_REUSO, retoque.keys.toList())
        assertEquals(50.0, retoque["montoPagado"])
        assertFalse(retoque.containsKey("proveedorNombre"))
    }

    @Test
    fun `itemFactura trae sus 10 llaves tipadas`() {
        val item = FacturaContrato.itemFactura(
            productoId = "prod-1",
            productoNombre = "Paracetamol 500mg",
            empaque = "Caja",
            loteNumero = "lote-123",
            vencimiento = "12/2028",
            cantidadTotal = 120.0,
            cantidadComprada = 100.0,
            bonificacionGratis = 20.0,
            costoTotal = 150.0,
            costoUnitario = 1.5
        )
        assertEquals(FacturaContrato.LLAVES_ITEM_FACTURA, item.keys.toList())
        assertEquals("LOTE-123", item["loteNumero"])
        assertEquals("12/2028", item["vencimiento"])
        assertEquals(120.0, item["cantidadTotal"])
    }

    @Test
    fun `ajusteFactura trae sus 15 llaves canónicas incluyendo usuarioEmail`() {
        val ajuste = FacturaContrato.ajusteFactura(
            id = "aj-1",
            tipo = "NOTA_CREDITO",
            numeroDocumento = "NC-001",
            monto = 50.0,
            motivo = "Devolución por mal estado",
            fechaLegible = "14/10/2026 12:00",
            fechaMs = 123456789L,
            usuarioNombre = "Operador Farmadon",
            usuarioEmail = "operador@farmadon.pe",
            facturaId = "fact-1",
            huella = "huella-xyz"
        )
        assertEquals(FacturaContrato.LLAVES_AJUSTE_FACTURA, ajuste.keys.toList())
        assertEquals("operador@farmadon.pe", ajuste["usuarioEmail"])
        assertEquals("NOTA_CREDITO", ajuste["tipo"])
    }
}
