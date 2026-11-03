package com.app.administradorfarmadon.ventas.compartido.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import org.junit.Assert.assertEquals
import org.junit.Test

class RepartoVueltoNetoTest {

    private fun pago(tipo: String, monto: Double) = PagoVenta(tipoId = tipo, monto = monto)

    @Test
    fun `sin vuelto el neto es el monto tal cual`() {
        val netos = repartirVueltoNeto(listOf(pago("EFECTIVO", 10.0), pago("YAPE", 5.0)), 0.0)
        assertEquals(listOf(10.0, 5.0), netos)
    }

    @Test
    fun `el vuelto se descuenta solo del efectivo`() {
        val netos = repartirVueltoNeto(listOf(pago("EFECTIVO", 12.0), pago("YAPE", 8.0)), 2.0)
        assertEquals(listOf(10.0, 8.0), netos)
    }

    @Test
    fun `el vuelto se reparte en orden entre varios efectivos`() {
        val netos = repartirVueltoNeto(listOf(pago("EFECTIVO", 3.0), pago("EFECTIVO", 10.0)), 5.0)
        assertEquals(listOf(0.0, 8.0), netos)
    }

    @Test
    fun `lo no efectivo nunca absorbe vuelto`() {
        val netos = repartirVueltoNeto(listOf(pago("YAPE", 20.0)), 5.0)
        assertEquals(listOf(20.0), netos)
    }
}