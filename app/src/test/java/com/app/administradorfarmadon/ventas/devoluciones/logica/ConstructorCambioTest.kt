package com.app.administradorfarmadon.ventas.devoluciones.logica

import com.app.administradorfarmadon.ventas.compartido.logica.CondicionDevolucion
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemCambioNuevo
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.devoluciones.cambio.logica.ConstructorCambio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * El constructor arma parámetros sin saber de red ni UI: misma entrada,
 * misma salida, siempre. El repositorio solo transacciona.
 */
class ConstructorCambioTest {

    private fun ventaConItems(): Venta {
        val item = com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta(
            productoId = "p1",
            nombreProducto = "Paracetamol",
            presentacionId = "pres1",
            presentacionNombre = "Blíster x10",
            cantidad = 2,
            precioUnitario = 25.0,
            subtotal = 50.0
        )
        return Venta(id = "v1", items = item.let { listOf(it) })
    }

    @Test
    fun `params llevan condicion de cada linea`() {
        val params = ConstructorCambio.paramsDevolucion(
            venta = ventaConItems(),
            seleccionados = mapOf("p1_pres1" to 1),
            condiciones = mapOf("p1_pres1" to CondicionDevolucion.DANADA)
        )
        assertEquals(1, params.size)
        assertEquals("p1", params[0].productoId)
        assertEquals(1, params[0].cantidad)
        assertEquals(CondicionDevolucion.DANADA, params[0].condicion)
    }

    @Test
    fun `lineas no elegidas no generan params`() {
        val params = ConstructorCambio.paramsDevolucion(
            venta = ventaConItems(),
            seleccionados = emptyMap(),
            condiciones = emptyMap()
        )
        assertTrue(params.isEmpty())
    }

    @Test
    fun `items nuevos conservan precio vivo y receta`() {
        val nuevos = listOf(
            ItemCambioNuevo(
                productoId = "p2",
                nombreProducto = "Ibuprofeno",
                presentacionId = "pres2",
                presentacionNombre = "Caja",
                cantidad = 1,
                precioUnitario = 65.0,
                requiereReceta = true,
                recetaVerificada = true
            )
        )
        val items = ConstructorCambio.itemsVentaNuevos(nuevos)
        assertEquals(1, items.size)
        assertEquals(65.0, items[0].precioUnitario, 0.0)
        assertEquals(65.0, items[0].subtotal, 0.0)
        assertTrue(items[0].recetaVerificada)
    }

    @Test
    fun `items nuevos propagan unidadesPorPresentacion cuando es mayor a 0`() {
        val nuevos = listOf(
            ItemCambioNuevo(
                productoId = "p3",
                nombreProducto = "Amoxicilina",
                presentacionId = "pres3",
                presentacionNombre = "Blíster",
                cantidad = 2,
                precioUnitario = 15.0,
                unidadesPorPresentacion = 0.1
            )
        )
        val items = ConstructorCambio.itemsVentaNuevos(nuevos)
        assertEquals(1, items.size)
        assertEquals(0.1, items[0].unidadesPorPresentacion, 0.0001)
    }

    @Test
    fun `items nuevos legado sin factor usan default 1`() {
        val nuevos = listOf(
            ItemCambioNuevo(
                productoId = "p4",
                nombreProducto = "Paracetamol",
                presentacionId = "pres4",
                presentacionNombre = "Caja",
                cantidad = 1,
                precioUnitario = 10.0,
                unidadesPorPresentacion = 0.0 // legado sin factor
            )
        )
        val items = ConstructorCambio.itemsVentaNuevos(nuevos)
        assertEquals(1, items.size)
        assertEquals(1.0, items[0].unidadesPorPresentacion, 0.0001)
    }

    @Test
    fun `sin metodo no hay pagos`() {
        assertTrue(ConstructorCambio.pagosNuevos(null, 65.0).isEmpty())
    }

    @Test
    fun `precio nuevo mayor resulta en cobro adicional`() {
        val neto = ConstructorCambio.calcularNeto(
            montoDevuelto = 40.0,
            metodoDevuelto = "Efectivo",
            montoNuevo = 60.0,
            metodoNuevo = "Efectivo"
        )
        assertEquals(20.0, neto.montoDiferencia, 0.001)
        assertTrue(neto.esCobroAdicional)
        assertFalse(neto.esReembolso)
        assertEquals("A cobrar", neto.etiquetaNeto)
    }

    @Test
    fun `precio nuevo menor resulta en reembolso`() {
        val neto = ConstructorCambio.calcularNeto(
            montoDevuelto = 50.0,
            metodoDevuelto = "Efectivo",
            montoNuevo = 30.0,
            metodoNuevo = "Efectivo"
        )
        assertEquals(-20.0, neto.montoDiferencia, 0.001)
        assertFalse(neto.esCobroAdicional)
        assertTrue(neto.esReembolso)
        assertEquals("A devolver", neto.etiquetaNeto)
    }

    @Test
    fun `precio nuevo igual resulta en cambio parejo sin dinero`() {
        val neto = ConstructorCambio.calcularNeto(
            montoDevuelto = 50.0,
            metodoDevuelto = "Efectivo",
            montoNuevo = 50.0,
            metodoNuevo = "Efectivo"
        )
        assertEquals(0.0, neto.montoDiferencia, 0.001)
        assertFalse(neto.esCobroAdicional)
        assertFalse(neto.esReembolso)
        assertEquals("Parejo", neto.etiquetaNeto)
    }

    @Test
    fun `mismo metodo marca esNetoUnico verdadero`() {
        val neto = ConstructorCambio.calcularNeto(
            montoDevuelto = 40.0,
            metodoDevuelto = "Efectivo",
            montoNuevo = 55.0,
            metodoNuevo = "Efectivo"
        )
        assertTrue(neto.esNetoUnico)
        assertEquals(15.0, neto.netoMismoMetodo, 0.001)
    }

    @Test
    fun `metodos distintos marca esNetoUnico falso e informa ambos`() {
        val neto = ConstructorCambio.calcularNeto(
            montoDevuelto = 40.0,
            metodoDevuelto = "Efectivo",
            montoNuevo = 55.0,
            metodoNuevo = "Yape"
        )
        assertFalse(neto.esNetoUnico)
        assertEquals("Efectivo", neto.metodoDevuelto)
        assertEquals("Yape", neto.metodoNuevo)
        assertEquals(15.0, neto.montoDiferencia, 0.001)
    }
}
