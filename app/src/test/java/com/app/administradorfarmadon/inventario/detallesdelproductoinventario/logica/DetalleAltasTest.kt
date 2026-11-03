package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Altas de detalle: la cuarentena anuncia decimales honestos y el Kardex
 * muestra un responsable honesto que jamás inventa autor. Dueña de ambos
 * textos: [AyudasDetalleProducto].
 */
class DetalleAltasTest {

    @Test
    fun `cuarentena anuncia dos y medio sin recortar a dos`() {
        assertEquals("2.5 unidades en cuarentena", AyudasDetalleProducto.mensajeCuarentena(2.5, true))
        assertEquals("2.5 unidades liberadas", AyudasDetalleProducto.mensajeCuarentena(2.5, false))
    }

    @Test
    fun `cuarentena muestra entero sin decimales sobrantes`() {
        assertEquals("3 unidades en cuarentena", AyudasDetalleProducto.mensajeCuarentena(3.0, true))
        assertEquals("3 unidades liberadas", AyudasDetalleProducto.mensajeCuarentena(3.0, false))
    }

    @Test
    fun `formato limpia ruido de calculo sin truncar`() {
        assertEquals("0.3", AyudasDetalleProducto.formatearCantidadExacta(0.1 + 0.2))
        assertEquals("2.25", AyudasDetalleProducto.formatearCantidadExacta(2.25))
        assertEquals("3", AyudasDetalleProducto.formatearCantidadExacta(3.0))
    }

    @Test
    fun `responsable vacio muestra sin registrar y nunca inventa autor`() {
        assertEquals("Sin registrar", AyudasDetalleProducto.nombreResponsableKardex(""))
        assertEquals("Sin registrar", AyudasDetalleProducto.nombreResponsableKardex("   "))
        assertEquals("María", AyudasDetalleProducto.nombreResponsableKardex("María"))
    }
}
