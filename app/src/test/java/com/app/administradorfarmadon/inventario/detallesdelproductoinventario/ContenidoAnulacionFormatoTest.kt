package com.app.administradorfarmadon.inventario.detallesdelproductoinventario

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.cantidadTotalAnulacion
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.formatearCantidadAnulacion
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.mensajeConfirmacionAnulacion
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.mensajeLoteConFactura
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.motivoInicialInline
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.tituloLoteConFactura
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Textos de la pantalla de anulación: cantidad exacta, confirmación con
 * lote y aviso de factura sin frases repetidas.
 */
class ContenidoAnulacionFormatoTest {

    @Test
    fun `total suma disponible mas retenido sin recortar decimales`() {
        val lote = LoteProducto(numero = "L7", cantidad = 2.5, cantidadBloqueada = 1.25)

        assertEquals(3.75, cantidadTotalAnulacion(lote), 0.001)
    }

    @Test
    fun `formato muestra exacto entero sin decimales y decimal con decimales`() {
        assertEquals("3", formatearCantidadAnulacion(3.0))
        assertEquals("2.5", formatearCantidadAnulacion(2.5))
        assertEquals("2.25", formatearCantidadAnulacion(2.25))
    }

    @Test
    fun `formato limpia ruido de calculo sin truncar`() {
        assertEquals("0.3", formatearCantidadAnulacion(0.1 + 0.2))
    }

    @Test
    fun `confirmacion nombra cantidad y lote`() {
        val aviso = mensajeConfirmacionAnulacion("L7", "2.5", "cajas")

        assertTrue(aviso.contains("2.5"))
        assertTrue(aviso.contains("L7"))
        assertTrue(aviso.contains("No se puede deshacer"))
    }

    @Test
    fun `aviso de factura dice titulo y mensaje una sola vez`() {
        val titulo = tituloLoteConFactura()
        val mensaje = mensajeLoteConFactura()

        assertTrue(titulo.isNotBlank())
        assertTrue(mensaje.isNotBlank())
        assertFalse("El mensaje no repite el título", mensaje.contains(titulo))
        assertFalse("Sin la frase vieja duplicada", mensaje.contains("Este lote pertenece a una factura"))
    }

    @Test
    fun `motivo inicial vacio sin nada pre-marcado`() {
        assertEquals("", motivoInicialInline())
    }
}
