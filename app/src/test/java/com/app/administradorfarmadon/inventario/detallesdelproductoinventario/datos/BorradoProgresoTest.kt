package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Avance honesto del borrado (lote1, corrección 2).
 *
 * Regla que protege: mientras se borra, la persona ve el avance real
 * ("Revisando N de M") con un total fijo que nunca se mueve a mitad de camino.
 */
class BorradoProgresoTest {

    @Test
    fun `el borrado tiene 9 pasos fijos`() {
        assertEquals(9, TOTAL_PASOS_BORRADO_PRODUCTO)
        assertEquals(TOTAL_PASOS_BORRADO_PRODUCTO, PASOS_BORRADO_PRODUCTO.size)
    }

    @Test
    fun `texto en palabras de farmacia revisando N de M`() {
        val texto = ProgresoBorrado(paso = 3, detalle = PASOS_BORRADO_PRODUCTO[2]).textoPersona()

        assertEquals("Revisando 3 de 9: pedidos pendientes", texto)
    }

    @Test
    fun `primer y ultimo paso`() {
        assertEquals("ventas del producto", PASOS_BORRADO_PRODUCTO.first())
        assertEquals("traslado del historial", PASOS_BORRADO_PRODUCTO.last())
    }

    @Test
    fun `detalle propio para el traslado por lotes`() {
        val texto = ProgresoBorrado(
            paso = 9,
            detalle = "traslado del historial (200 de 450 movimientos)"
        ).textoPersona()

        assertEquals("Revisando 9 de 9: traslado del historial (200 de 450 movimientos)", texto)
    }
}
