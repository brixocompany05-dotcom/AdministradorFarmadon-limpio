package com.app.administradorfarmadon.inventario.compartido.datos

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pruebas del tope de la escucha de facturas recientes (lote 8, datos pesados):
 * la escucha en vivo trae solo las últimas con orden del servidor, nunca todo
 * el historial.
 */
class ObservarFacturasRecientesTest {

    @Test
    fun `el tope de facturas recientes nunca baja de uno ni pasa de cien`() {
        assertEquals(100, FacturaCompraRepository.LIMITE_FACTURAS_RECIENTES)
        assertEquals(1, FacturaCompraRepository.normalizarLimiteFacturas(0))
        assertEquals(1, FacturaCompraRepository.normalizarLimiteFacturas(-10))
        assertEquals(50, FacturaCompraRepository.normalizarLimiteFacturas(50))
        assertEquals(100, FacturaCompraRepository.normalizarLimiteFacturas(100))
        assertEquals(100, FacturaCompraRepository.normalizarLimiteFacturas(9999))
    }
}
