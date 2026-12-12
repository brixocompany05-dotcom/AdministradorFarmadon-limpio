package com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.ResolvedProductPresentation
import com.app.administradorfarmadon.inventario.compartido.modelo.resolverPresentacionPorCodigo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * La caja no vende niveles que solo existen para contar el estante.
 */
class GestorCarritoPosTest {

    @Test
    fun `una presentacion de solo conteo no entra a la caja`() {
        val soloConteo = PresentacionProducto(
            presentacionId = "BLISTER",
            nombre = "Blíster x 5 Tab",
            empaque = "Blíster",
            cantidad = 5.0,
            unidadMedida = "Tab",
            precioventa = 0.0,
            esSoloConteo = true
        )
        val producto = MoldeProductos().apply {
            indice = "P1"
            nombre = "Prueba Atomica"
            activo = true
            presentaciones = mutableListOf(soloConteo)
        }
        val resuelta = ResolvedProductPresentation(
            presentacionId = "BLISTER",
            nombrePresentacion = "Blíster x 5 Tab",
            cantidadUnidades = 5,
            precioVenta = 0.0
        )

        val resultado = GestorCarritoPos.agregarItem(
            carritoActual = emptyList(),
            producto = producto,
            res = resuelta,
            cantidadInicial = 1,
            maxDisponible = 10
        )

        assertTrue(resultado is ResultadoCarrito.Error)
        assertTrue(
            (resultado as ResultadoCarrito.Error).mensaje.contains("solo sirve para contar el estante")
        )
    }

    @Test
    fun `cambiar presentacion en carrito rechaza nivel de solo conteo`() {
        val caja = PresentacionProducto(
            presentacionId = "CAJA",
            nombre = "Caja x 10 Tab",
            empaque = "Caja",
            cantidad = 10.0,
            unidadMedida = "Tab",
            precioventa = 15.0
        )
        val blisterSoloConteo = PresentacionProducto(
            presentacionId = "BLISTER",
            nombre = "Blíster x 5 Tab",
            empaque = "Blíster",
            cantidad = 5.0,
            unidadMedida = "Tab",
            precioventa = 0.0,
            esSoloConteo = true
        )
        val producto = MoldeProductos().apply {
            indice = "P1"
            nombre = "Prueba Atomica"
            activo = true
            presentaciones = mutableListOf(caja, blisterSoloConteo)
        }
        val agregada = GestorCarritoPos.agregarItem(
            carritoActual = emptyList(),
            producto = producto,
            res = ResolvedProductPresentation("CAJA", "Caja x 10 Tab", 10, 15.0),
            cantidadInicial = 1,
            maxDisponible = 5
        ) as ResultadoCarrito.Exito

        val cambio = GestorCarritoPos.cambiarPresentacion(
            carritoActual = agregada.nuevoCarrito,
            producto = producto,
            presentacionIdActual = "CAJA",
            nuevaPresentacionId = "BLISTER",
            maxDisponible = 10
        )

        assertTrue(cambio is ResultadoCarrito.Error)
        assertTrue(
            (cambio as ResultadoCarrito.Error).mensaje.contains("solo sirve para contar el estante")
        )
    }

    @Test
    fun `escaner por codigo directo alias o fraccion B5 nunca devuelve presentacion solo conteo`() {
        val caja = PresentacionProducto(
            presentacionId = "CAJA",
            nombre = "Caja x 10 Tab",
            empaque = "Caja",
            cantidad = 10.0,
            unidadMedida = "Tab",
            precioventa = 15.0,
            codigoBarras = "7750001001"
        )
        val blisterConteoConEtiqueta = PresentacionProducto(
            presentacionId = "BLISTER_CONTEO",
            nombre = "Blíster x 5 Tab",
            empaque = "Blíster",
            cantidad = 5.0,
            unidadMedida = "Tab",
            precioventa = 0.0,
            codigoBarras = "7750001002",
            codigosAnteriores = listOf("7750001999", "7750001001-B5"),
            esSoloConteo = true
        )
        val paqueteVendibleEquivalente = PresentacionProducto(
            presentacionId = "PAQ_5",
            nombre = "Paquete x 5 Tab",
            empaque = "Paquete",
            cantidad = 5.0,
            unidadMedida = "Tab",
            precioventa = 8.0,
            codigoBarras = "7750001003"
        )
        val productoConEquivalente = MoldeProductos().apply {
            indice = "P1"
            nombre = "Prueba Atomica"
            permiteFraccionar = true
            presentaciones = mutableListOf(caja, blisterConteoConEtiqueta, paqueteVendibleEquivalente)
        }

        val resDirecto = productoConEquivalente.resolverPresentacionPorCodigo("7750001002")
        val resAlias = productoConEquivalente.resolverPresentacionPorCodigo("7750001999")
        val resFraccion = productoConEquivalente.resolverPresentacionPorCodigo("7750001001-B5")

        assertEquals("PAQ_5", resDirecto.presentacionId)
        assertEquals(8.0, resDirecto.precioVenta, 0.001)
        assertFalse(resDirecto.esDescontinuada)

        assertEquals("PAQ_5", resAlias.presentacionId)
        assertEquals(8.0, resAlias.precioVenta, 0.001)

        assertEquals("PAQ_5", resFraccion.presentacionId)
        assertEquals(8.0, resFraccion.precioVenta, 0.001)

        // Sin vendible equivalente y producto sellado: cae a la principal vendible, nunca a BLISTER_CONTEO.
        val productoSellado = MoldeProductos().apply {
            indice = "P2"
            nombre = "Sellado"
            permiteFraccionar = false
            presentaciones = mutableListOf(caja, blisterConteoConEtiqueta)
        }
        val resSelladoAlias = productoSellado.resolverPresentacionPorCodigo("7750001999")
        val resSelladoB5 = productoSellado.resolverPresentacionPorCodigo("7750001-B5")

        assertEquals("CAJA", resSelladoAlias.presentacionId)
        assertTrue(resSelladoAlias.esDescontinuada)
        assertEquals("CAJA", resSelladoB5.presentacionId)
        assertTrue(resSelladoB5.esDescontinuada)
    }
}
