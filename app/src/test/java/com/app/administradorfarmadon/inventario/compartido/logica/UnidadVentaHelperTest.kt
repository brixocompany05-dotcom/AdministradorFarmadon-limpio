package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteInfo
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PrecioStock
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.ProductoBase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fija la regla de negocio del PROBLEMA 6 (blíster / unidad):
 * el inventario se cuenta en unidades físicas (caja/blíster = el factor completo),
 * y la venta de una unidad interna (cápsula/pastilla) descuenta SOLO su proporción.
 */
class UnidadVentaHelperTest {

    private fun cajaDe100(): List<PresentacionProducto> = listOf(
        PresentacionProducto("p1", "Caja de 100", "Caja", 100.0, "Cápsulas", 25.0, "")
    )

    @Test
    fun `factorContenido se deduce de la presentacion de mayor contenido`() {
        assertEquals(100.0, UnidadVentaHelper.factorContenido("", cajaDe100()), 0.000001)
        assertEquals(10.0, UnidadVentaHelper.factorContenido("", listOf(
            PresentacionProducto("b", "Blíster de 10", "Blíster", 10.0, "Cápsulas", 3.0, "")
        )), 0.000001)
    }

    @Test
    fun `factorContenido se deduce del texto cuando no hay presentaciones`() {
        assertEquals(100.0, UnidadVentaHelper.factorContenido("100 cápsulas", emptyList()), 0.000001)
        assertEquals(1.0, UnidadVentaHelper.factorContenido(null, emptyList()), 0.000001)
    }

    // ── UNIDADES MIXTAS: la venta no puede mezclar L con ml ni mg con g ──

    @Test
    fun `jarabe de litro y medio descuenta un envase no mil`() {
        val pres = listOf(
            PresentacionProducto("p1", "Frasco x 1.5", "Frasco", 1500.0, "ml", 10.0, "")
        )
        val factor = UnidadVentaHelper.factorContenido("1.5", pres, "L")
        assertEquals(1.5, factor, 0.000001)
        // Vender el frasco completo (1.5 L) descuenta exactamente un envase.
        assertEquals(1.0, UnidadVentaHelper.stockFisicoParaVender(1.5, factor), 0.000001)
        // Vender 150 ml descuenta una décima de envase.
        assertEquals(0.1, UnidadVentaHelper.stockFisicoParaVender(0.15, factor), 0.000001)
    }

    @Test
    fun `caja de quinientos miligramos descuenta un envase no quinientos`() {
        val pres = listOf(
            PresentacionProducto("p1", "Caja x 500", "Caja", 0.5, "g", 5.0, "")
        )
        val factor = UnidadVentaHelper.factorContenido("500", pres, "mg")
        assertEquals(500.0, factor, 0.000001)
        assertEquals(1.0, UnidadVentaHelper.stockFisicoParaVender(500.0, factor), 0.000001)
    }

    @Test
    fun `vender UNA capsula descuenta un centesimo de caja no una caja entera`() {
        val factor = UnidadVentaHelper.factorContenido("", cajaDe100())
        assertEquals(0.01, UnidadVentaHelper.stockFisicoParaVender(1.0, factor), 0.000001)
    }

    // ── INVERSO: lo que ENTRA al estante al recibir (el bug de la recepción) ──

    @Test
    fun `recibir 2 cajas entra 2 cajas al lote no 200`() {
        // El lote se cuenta en cajas (factor 100). Recibir 2 cajas → 2.0 al lote.
        val factor = UnidadVentaHelper.factorContenido("", cajaDe100())
        val fisico = UnidadVentaHelper.unidadesFisicasParaEstante(
            cantidad = 2.0,
            contenidoPresentacion = 100.0, // la caja trae 100
            factorContenidoInventario = factor
        )
        assertEquals(2.0, fisico, 0.000001)
    }

    @Test
    fun `recibir 5 blísteres de 10 entra media caja al lote`() {
        val factor = UnidadVentaHelper.factorContenido("", cajaDe100())
        val fisico = UnidadVentaHelper.unidadesFisicasParaEstante(
            cantidad = 5.0,
            contenidoPresentacion = 10.0, // blíster de 10
            factorContenidoInventario = factor
        )
        assertEquals(0.5, fisico, 0.000001)
    }

    @Test
    fun `producto suelto factor 1 entra tal cual`() {
        val fisico = UnidadVentaHelper.unidadesFisicasParaEstante(
            cantidad = 12.0,
            contenidoPresentacion = 1.0,
            factorContenidoInventario = 1.0
        )
        assertEquals(12.0, fisico, 0.000001)
    }

    @Test
    fun `entrada y salida son inversas`() {
        val factor = UnidadVentaHelper.factorContenido("", cajaDe100())
        // Entra 1 caja (100 de contenido) → 1.0 al lote
        val entra = UnidadVentaHelper.unidadesFisicasParaEstante(1.0, 100.0, factor)
        assertEquals(1.0, entra, 0.000001)
        // Se venden 100 cápsulas → sale 1.0 del lote
        val sale = UnidadVentaHelper.stockFisicoParaVender(100.0, factor)
        assertEquals(1.0, sale, 0.000001)
    }

    @Test
    fun `vender una caja completa descuenta exactamente una unidad fisica`() {
        val factor = UnidadVentaHelper.factorContenido("", cajaDe100())
        assertEquals(1.0, UnidadVentaHelper.stockFisicoParaVender(100.0, factor), 0.000001)
    }

    @Test
    fun `vender 30 capsulas descuenta 0 punto 3 de caja`() {
        val factor = UnidadVentaHelper.factorContenido("", cajaDe100())
        assertEquals(0.3, UnidadVentaHelper.stockFisicoParaVender(30.0, factor), 0.000001)
    }

    @Test
    fun `costo de una capsula es el costo de la caja dividido entre 100`() {
        val factor = UnidadVentaHelper.factorContenido("", cajaDe100())
        assertEquals(0.10, UnidadVentaHelper.costoPorUnidadInterna(10.0, factor), 0.000001)
    }

    @Test
    fun `producto sellado no puede venderse fraccionado pero si completo`() {
        val factor = 100.0
        assertFalse(UnidadVentaHelper.esFraccionCoherente(1.0, factor, permiteFraccionar = false))
        assertFalse(UnidadVentaHelper.esFraccionCoherente(99.0, factor, permiteFraccionar = false))
        assertTrue(UnidadVentaHelper.esFraccionCoherente(100.0, factor, permiteFraccionar = false))
        assertTrue(UnidadVentaHelper.esFraccionCoherente(1.0, factor, permiteFraccionar = true))
    }

    @Test
    fun `cantidad cero no es una venta valida`() {
        assertFalse(UnidadVentaHelper.esFraccionCoherente(0.0, 100.0, permiteFraccionar = true))
        assertEquals(0.0, UnidadVentaHelper.stockFisicoParaVender(0.0, 100.0), 0.000001)
    }

    @Test
    fun `botella 750 ml con presentacion Botella 1 ml equivale a 1 envase fisico y formatea en botellas`() {
        val presBotellaMl = PresentacionProducto("bot", "Botella", "Botella", 1.0, "ml", 12.0, "")
        val presBotellaEnvase = PresentacionProducto("bot2", "Botella", "Botella", 1.0, "Botella", 12.0, "")
        val producto = MoldeProductos(
            productoBase = ProductoBase(
                indice = "alc70",
                nombre = "Alcohol 70 Corregido",
                contenido = "750",
                contenidoUnidad = "ml"
            ),
            precioStock = PrecioStock(
                empaque = "Botella",
                unidadBase = "Botella",
                precioCompra = 8.0,
                presentaciones = mutableListOf(presBotellaMl)
            ),
            loteInfo = LoteInfo(
                lotes = mapOf(
                    "L1" to LoteProducto(
                        numero = "L1",
                        vencimiento = "12/2028",
                        cantidad = 10.0,
                        costoCompraUnitario = 8.0
                    )
                )
            )
        )

        assertEquals(1.0, UnidadVentaHelper.resolverFisicoPorUnidad(producto, presBotellaMl), 0.000001)
        assertEquals(1.0, UnidadVentaHelper.resolverFisicoPorUnidad(producto, presBotellaEnvase), 0.000001)

        val descuento = UnidadVentaHelper.calcularDescuentoFEFO(
            producto = producto,
            presentacion = presBotellaMl,
            cantidadUnidades = 6
        ).getOrThrow()
        assertEquals(6.0, descuento.sumOf { it.cantidadADescontar }, 0.000001)

        val textoStock = FormatoCantidadInventario.formatear(6.0, producto)
        assertTrue("Esperaba formato en botellas y obtuvo '$textoStock'", textoStock.contains("botella", ignoreCase = true))
        assertFalse("No debía formatearse en ml: '$textoStock'", textoStock.contains("ml", ignoreCase = true))
    }
}