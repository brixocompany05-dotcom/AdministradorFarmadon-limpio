package com.app.administradorfarmadon.inventario.compartido.datos

import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductoParserFacturaLoteTest {

    @Test
    fun leerFacturaLote_priorizaFacturaSobreNroFactura() {
        val mapa = mapOf(
            "factura" to "F001-1234",
            "nroFactura" to "B002-5678"
        )
        assertEquals("F001-1234", ProductoParser.leerFacturaLote(mapa))
    }

    @Test
    fun leerFacturaLote_leeNroFacturaSiFacturaNoExiste() {
        val mapa = mapOf(
            "nroFactura" to "B002-5678"
        )
        assertEquals("B002-5678", ProductoParser.leerFacturaLote(mapa))
    }

    @Test
    fun leerFacturaLote_retornaVacioSiNingunoExiste() {
        val mapa = mapOf(
            "numero" to "LOT-01"
        )
        assertEquals("", ProductoParser.leerFacturaLote(mapa))
    }

    @Test
    fun esFacturaFormal_identificaCorrectamenteFacturasFormales() {
        assertTrue(ProductoParser.esFacturaFormal("F001-000123"))
        assertTrue(ProductoParser.esFacturaFormal("B002-000456"))
        assertTrue(ProductoParser.esFacturaFormal("001-000789"))
    }

    @Test
    fun esFacturaFormal_rechazaSinComprobanteYAjustes() {
        assertFalse(ProductoParser.esFacturaFormal(""))
        assertFalse(ProductoParser.esFacturaFormal("   "))
        assertFalse(ProductoParser.esFacturaFormal("S/C"))
        assertFalse(ProductoParser.esFacturaFormal("s/c"))
        assertFalse(ProductoParser.esFacturaFormal("S/C - Entrega rápida"))
        assertFalse(ProductoParser.esFacturaFormal("AJUSTE"))
    }

    @Test
    fun esLoteFormal_reconoceLotesFormalesVsInformales() {
        val loteFormal = mapOf(
            "numero" to "LOT-1",
            "factura" to "F001-123"
        )
        assertTrue(ProductoParser.esLoteFormal(loteFormal))

        val loteLegacy = mapOf(
            "numero" to "LOT-2",
            "nroFactura" to "B002-456"
        )
        assertTrue(ProductoParser.esLoteFormal(loteLegacy))

        val loteSinComprobante = mapOf(
            "numero" to "LOT-3",
            "factura" to "S/C"
        )
        assertFalse(ProductoParser.esLoteFormal(loteSinComprobante))

        val loteAjuste = mapOf(
            "numero" to "LOT-4",
            "factura" to "AJUSTE"
        )
        assertFalse(ProductoParser.esLoteFormal(loteAjuste))

        val loteVacio = mapOf(
            "numero" to "LOT-5"
        )
        assertFalse(ProductoParser.esLoteFormal(loteVacio))
    }
}
