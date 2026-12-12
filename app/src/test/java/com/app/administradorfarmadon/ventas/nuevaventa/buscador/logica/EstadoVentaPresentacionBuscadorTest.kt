package com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contrato JVM del estado de venta del buscador: las reglas que ven la fila
 * directa y la fila hija de un grupo deben ser exactamente las mismas.
 */
class EstadoVentaPresentacionBuscadorTest {

    private fun productoVendible() = MoldeProductos(
        indice = "prod_amoxi",
        nombre = "Amoxicilina 500 mg",
        empaque = "Caja",
        precioCompra = 2.0,
        laboratorio = "Genfar",
        categoriaNombre = "Antibióticos",
        presentaciones = mutableListOf(presentacionVendible()),
        lotes = mapOf(
            "L1" to LoteProducto(
                numero = "L1",
                vencimiento = "31/12/2099",
                cantidad = 30.0,
                costoCompraUnitario = 2.0
            )
        )
    )

    private fun presentacionVendible(precio: Double = 12.0) = PresentacionProducto(
        presentacionId = "P1",
        nombre = "Caja x 30 Tab",
        empaque = "Caja",
        cantidad = 1.0,
        unidadMedida = "Caja",
        precioventa = precio
    )

    @Test
    fun `producto sin presentaciones declaradas obtiene la principal sintetica`() {
        val producto = MoldeProductos(indice = "p1", nombre = "Paracetamol", empaque = "Frasco", unidadBase = "unidad")

        val presentaciones = presentacionesParaCajaDeProducto(producto)

        assertEquals(1, presentaciones.size)
        assertEquals("PRES_PRINCIPAL", presentaciones.first().presentacionId)
        assertEquals("Frasco", presentaciones.first().nombre)
        assertEquals("unidad", presentaciones.first().unidadMedida)
    }

    @Test
    fun `presentaciones de solo conteo no existen para la caja`() {
        val producto = MoldeProductos(
            indice = "p2",
            nombre = "Losartán",
            presentaciones = mutableListOf(
                PresentacionProducto(presentacionId = "CAJA", nombre = "Caja x 30", precioventa = 12.0),
                PresentacionProducto(
                    presentacionId = "BLIS_INTERNO",
                    nombre = "Blíster interno",
                    precioventa = 0.0,
                    esSoloConteo = true
                )
            )
        )

        val presentaciones = presentacionesParaCajaDeProducto(producto)

        assertEquals(listOf("CAJA"), presentaciones.map { it.presentacionId })
    }

    @Test
    fun `producto desactivado se bloquea con su mensaje`() {
        val producto = MoldeProductos(
            indice = "p3",
            nombre = "Ibuprofeno",
            activo = false,
            presentaciones = mutableListOf(presentacionVendible())
        )

        val estado = calcularEstadoVentaPresentacionBuscador(producto, presentacionVendible(), emptyList(), "S/")

        assertEquals(RazonBloqueoResultado.DESACTIVADO, estado.razonBloqueo)
        assertFalse(estado.habilitadoParaAgregar)
        assertTrue(estado.mensajeBloqueo!!.contains("desactivado"))
    }

    @Test
    fun `presentacion sin precio se bloquea antes de revisar stock`() {
        val estado = calcularEstadoVentaPresentacionBuscador(
            productoVendible(),
            presentacionVendible(precio = 0.0),
            emptyList(),
            "S/"
        )

        assertEquals(RazonBloqueoResultado.SIN_PRECIO, estado.razonBloqueo)
        assertTrue(estado.mensajeBloqueo!!.contains("S/"))
    }

    @Test
    fun `producto sin existencias se bloquea y compone su linea de identidad`() {
        val producto = MoldeProductos(
            indice = "p4",
            nombre = "Amoxicilina 500 mg",
            empaque = "Caja",
            precioCompra = 2.0,
            laboratorio = "Genfar",
            categoriaNombre = "Antibióticos",
            presentaciones = mutableListOf(presentacionVendible())
        )

        val estado = calcularEstadoVentaPresentacionBuscador(producto, presentacionVendible(), emptyList(), "S/")

        assertEquals(RazonBloqueoResultado.SIN_STOCK, estado.razonBloqueo)
        assertEquals("Sin stock", estado.stockTexto)
        assertEquals(NivelStockResultado.SIN_STOCK, estado.nivelStock)
        assertEquals("Caja x 30 Tab · Genfar · Antibióticos", estado.metaLinea)
    }

    @Test
    fun `presentacion con lote vigente y valorizado esta disponible`() {
        val estado = calcularEstadoVentaPresentacionBuscador(
            productoVendible(),
            presentacionVendible(),
            emptyList(),
            "S/"
        )

        assertTrue(estado.habilitadoParaAgregar)
        assertTrue(estado.puedeSumar)
        assertEquals(NivelStockResultado.DISPONIBLE, estado.nivelStock)
        assertTrue(estado.stockMaximo > 0)
        assertTrue(estado.stockTexto.endsWith("en farmacia"))
        assertTrue(estado.razonBloqueo == null && estado.mensajeBloqueo == null)
    }

    @Test
    fun `carrito cuenta por presentacion y respeta el tope de stock`() {
        val carrito = listOf(
            ItemVenta(productoId = "prod_amoxi", presentacionId = "P1", cantidad = 30),
            ItemVenta(productoId = "prod_amoxi", presentacionId = "OTRA_PRES", cantidad = 5),
            ItemVenta(productoId = "prod_otro", presentacionId = "P1", cantidad = 9)
        )

        val estado = calcularEstadoVentaPresentacionBuscador(productoVendible(), presentacionVendible(), carrito, "S/")

        assertEquals(30, estado.cantEnCarrito)
        assertFalse(estado.puedeSumar)
        assertTrue(estado.stockTexto.endsWith("(en canasta)"))
    }
}
