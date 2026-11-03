package com.app.administradorfarmadon.ventas.devoluciones.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.ventas.devoluciones.cambio.logica.ReglaCambioPos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReglaCambioPosTest {

    private val presentacionValida = PresentacionProducto(
        presentacionId = "p1",
        nombre = "Caja",
        empaque = "Caja",
        cantidad = 1.0,
        unidadMedida = "Caja",
        precioventa = 10.0
    )

    @Test
    fun `producto con stock real 0 no se agrega aunque devuelvas el mismo`() {
        val prodSinStock = MoldeProductos(
            indice = "prod1",
            nombre = "Paracetamol 500mg",
            empaque = "Caja",
            contenidoUnidad = "Caja",
            activo = true,
            presentaciones = mutableListOf(presentacionValida),
            lotes = emptyMap()
        )

        val eval = ReglaCambioPos.evaluar(prodSinStock, presentacionValida)
        assertFalse(eval.sePuedeAgregar)
        assertEquals(0, eval.stockVendible)
        assertEquals("SIN STOCK", eval.motivoInsignia)
        assertTrue(eval.mensajeHumano?.contains("no cuenta con") == true)
    }

    @Test
    fun `producto con stock real si se agrega y el maximo es el stock real`() {
        val prodConStock = MoldeProductos(
            indice = "prod2",
            nombre = "Ibuprofeno 400mg",
            empaque = "Caja",
            contenidoUnidad = "Caja",
            activo = true,
            presentaciones = mutableListOf(presentacionValida),
            precioCompra = 5.0,
            lotes = mapOf(
                "L1" to LoteProducto(
                    numero = "L1",
                    vencimiento = "12/2028",
                    cantidad = 8.0,
                    costoCompraUnitario = 5.0
                )
            )
        )

        val eval = ReglaCambioPos.evaluar(prodConStock, presentacionValida)
        assertTrue(eval.sePuedeAgregar)
        assertEquals(8, eval.stockVendible)
        assertEquals(null, eval.motivoInsignia)
        assertEquals(null, eval.mensajeHumano)
    }

    @Test
    fun `producto desactivado no se agrega e informa DESACTIVADO`() {
        val prodDesactivado = MoldeProductos(
            indice = "prod3",
            nombre = "Amoxicilina",
            empaque = "Caja",
            contenidoUnidad = "Caja",
            activo = false,
            presentaciones = mutableListOf(presentacionValida),
            lotes = mapOf(
                "L1" to LoteProducto(
                    numero = "L1",
                    vencimiento = "12/2028",
                    cantidad = 5.0,
                    costoCompraUnitario = 4.0
                )
            )
        )

        val eval = ReglaCambioPos.evaluar(prodDesactivado, presentacionValida)
        assertFalse(eval.sePuedeAgregar)
        assertEquals("DESACTIVADO", eval.motivoInsignia)
        assertTrue(eval.mensajeHumano?.contains("desactivado") == true)
    }

    @Test
    fun `presentacion sin precio no se agrega e informa SIN PRECIO`() {
        val presSinPrecio = presentacionValida.copy(precioventa = 0.0)
        val prod = MoldeProductos(
            indice = "prod4",
            nombre = "Aspirina",
            empaque = "Caja",
            contenidoUnidad = "Caja",
            activo = true,
            presentaciones = mutableListOf(presSinPrecio),
            lotes = mapOf(
                "L1" to LoteProducto(
                    numero = "L1",
                    vencimiento = "12/2028",
                    cantidad = 5.0,
                    costoCompraUnitario = 2.0
                )
            )
        )

        val eval = ReglaCambioPos.evaluar(prod, presSinPrecio)
        assertFalse(eval.sePuedeAgregar)
        assertEquals("SIN PRECIO", eval.motivoInsignia)
        assertTrue(eval.mensajeHumano?.contains("precio") == true)
    }

    @Test
    fun `producto con lotes sin costo no se agrega e informa SIN COSTO`() {
        val prodSinCosto = MoldeProductos(
            indice = "prod5",
            nombre = "Omeprazol",
            empaque = "Caja",
            contenidoUnidad = "Caja",
            activo = true,
            precioCompra = 0.0,
            presentaciones = mutableListOf(presentacionValida),
            lotes = mapOf(
                "L1" to LoteProducto(
                    numero = "L1",
                    vencimiento = "12/2028",
                    cantidad = 10.0,
                    costoCompraUnitario = 0.0,
                    costoUltimoIngreso = 0.0,
                    noValorizado = false
                )
            )
        )

        val eval = ReglaCambioPos.evaluar(prodSinCosto, presentacionValida)
        assertFalse(eval.sePuedeAgregar)
        assertEquals("SIN COSTO", eval.motivoInsignia)
        assertTrue(eval.mensajeHumano?.contains("costo") == true)
    }

    @Test
    fun `producto con lotes vencidos no se agrega e informa VENCIDO`() {
        val prodVencido = MoldeProductos(
            indice = "prod6",
            nombre = "Loratadina",
            empaque = "Caja",
            contenidoUnidad = "Caja",
            activo = true,
            presentaciones = mutableListOf(presentacionValida),
            precioCompra = 3.0,
            lotes = mapOf(
                "L_VIEJO" to LoteProducto(
                    numero = "L_VIEJO",
                    vencimiento = "01/2020", // vencido
                    cantidad = 10.0,
                    costoCompraUnitario = 3.0
                )
            )
        )

        val eval = ReglaCambioPos.evaluar(prodVencido, presentacionValida)
        assertFalse(eval.sePuedeAgregar)
        assertTrue(eval.motivoInsignia == "VENCIDO" || eval.motivoInsignia == "SIN STOCK")
    }
}
