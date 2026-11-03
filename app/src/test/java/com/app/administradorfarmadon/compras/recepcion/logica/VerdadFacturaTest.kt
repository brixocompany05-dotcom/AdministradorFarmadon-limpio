package com.app.administradorfarmadon.compras.recepcion.logica

import com.app.administradorfarmadon.compras.datos.PedidoCompra
import com.app.administradorfarmadon.compras.logica.ItemPedidoCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.ItemFacturaCompra
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fase 1: el cálculo único, probado sin mocks (aritmética pura).
 * La prueba 1 es la que cierra el defecto histórico: la pantalla y la puerta
 * ven el mismo número cuando la copia está en cero.
 */
class VerdadFacturaTest {

    @Test
    fun `la pantalla y la puerta ven el mismo numero cuando la copia esta en cero`() {
        // Factura con productos pero SIN montoAcumulado (el caso que las separaba).
        val items = listOf(
            ItemFacturaCompra(productoId = "p-1", productoNombre = "Producto real", costoTotal = 600.0)
        )
        val factura = FacturaCompra(
            id = "prov__F-100", numeroFactura = "F-100",
            montoTotal = 1000.0, montoAcumulado = 0.0,   // ← la copia recortada/vacía
            items = items
        )
        val pedido = PedidoCompra(
            id = "pedido-1",
            proveedorId = "prov",
            items = listOf(
                ItemPedidoCompra(productoId = "p-1", productoNombre = "Producto real", cantidad = 10, precioCompra = 100.0)
            )
        )

        val estado = RecepcionMercaderiaEstado(pedido = pedido, facturaExistente = factura)
        estado.items[0].cantidadRecibir = "5"
        estado.items[0].costoUnitario = "110.00"

        // Pantalla
        val vPantalla = estado.verdadFactura

        // Puerta: mismas tres fuentes, mismos datos
        val vPuerta = VerdadFactura.calcular(
            papel = factura.montoTotal.takeIf { it > 0.01 },
            recibidoPrevio = factura.items.sumOf { it.costoTotal },   // 600
            recibidoHoy = 550.0
        )

        assertEquals(vPuerta.recibido, vPantalla.recibido, 0.001)
        assertEquals(1150.0, vPantalla.recibido, 0.001)
        assertTrue(vPantalla.esAnomalo())     // 1150 > 1000
        assertEquals(-150.0, vPantalla.diferencia, 0.001)
    }

    @Test
    fun `pedido incompleto no es anomalo pero el exceso si`() {
        val incompleto = VerdadFactura.calcular(1000.0, 0.0, 300.0)
        assertEquals(700.0, incompleto.diferencia, 0.001)
        assertFalse("pedido incompleto no bloquea", incompleto.esAnomalo())

        val exceso = VerdadFactura.calcular(1000.0, 600.0, 550.0)
        assertEquals(-150.0, exceso.diferencia, 0.001)
        assertTrue(exceso.esAnomalo())

        val exacto = VerdadFactura.calcular(1000.0, 600.0, 400.0)
        assertFalse(exacto.esAnomalo())
    }

    @Test
    fun `sin papel no hay anomalia`() {
        val sinPapel = VerdadFactura.calcular(null, 0.0, 1150.0)
        assertFalse(sinPapel.hayPapel)
        assertFalse(sinPapel.esAnomalo())
        assertEquals(1150.0, sinPapel.recibido, 0.001)
    }

    @Test
    fun `factura vieja con copia recortada se lee bien desde los productos`() {
        // montoAcumulado quedó en el tope (1000) cuando entraron 1150.
        // Los productos SÍ tienen los 1150 y son la verdad.
        val v = VerdadFactura.calcular(
            papel = 1000.0,
            recibidoPrevio = 1150.0,   // viene de items, no de la copia
            recibidoHoy = 0.0
        )
        assertEquals(1150.0, v.recibido, 0.001)
        assertTrue(v.esAnomalo())
    }

    @Test
    fun `recibido previo sale de los productos y el acumulado es respaldo`() {
        // Productos mandan aunque la copia diga otra cosa.
        assertEquals(600.0, VerdadFactura.recibidoPrevio(listOf(600.0), 1000.0), 0.001)
        // Sin productos, el acumulado responde.
        assertEquals(600.0, VerdadFactura.recibidoPrevio(emptyList(), 600.0), 0.001)
        // Sin nada, cero (la tercera fuente la pone cada capa).
        assertEquals(0.0, VerdadFactura.recibidoPrevio(emptyList(), 0.0), 0.001)
        // Negativos no suman.
        assertEquals(600.0, VerdadFactura.recibidoPrevio(listOf(600.0, -50.0), 0.0), 0.001)
    }
}
