package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas del padre único que traduce cajas, blísteres y tabletas.
 *
 * La regla de negocio: la persona captura unidades enteras de la presentación
 * que ve en el anaquel; el sistema convierte a la unidad canónica sin obligarla
 * a escribir fracciones de caja.
 */
class LenguajeProductoTest {

    private fun paracetamol(): MoldeProductos = MoldeProductos().apply {
        empaque = "Caja"
        contenido = "100"
        contenidoUnidad = "Tab"
        presentaciones = mutableListOf(
            PresentacionProducto(
                presentacionId = "CAJA",
                nombre = "Caja x 100 Tab",
                empaque = "Caja",
                cantidad = 100.0,
                unidadMedida = "Tab"
            ),
            PresentacionProducto(
                presentacionId = "BLISTER",
                nombre = "Blíster x10",
                empaque = "Blíster",
                cantidad = 10.0,
                unidadMedida = "Tab"
            )
        )
    }

    @Test
    fun `ofrece caja blister y tableta en orden fisico`() {
        val lenguaje = LenguajeProducto(paracetamol())

        assertEquals(
            listOf("Caja", "Blíster", "Tableta"),
            lenguaje.presentaciones.map { it.nombreCorto }
        )
    }

    @Test
    fun `una caja equivale a cien tabletas`() {
        val lenguaje = LenguajeProducto(paracetamol())
        val caja = lenguaje.presentaciones.first { it.nombreCorto == "Caja" }

        assertEquals(1.0, lenguaje.aCajas(1, caja), 0.0001)
    }

    @Test
    fun `ocho blisters equivalen a ochenta tabletas`() {
        val lenguaje = LenguajeProducto(paracetamol())
        val blister = lenguaje.presentaciones.first { it.nombreCorto == "Blíster" }
        val tableta = lenguaje.presentaciones.first { it.nombreCorto == "Tableta" }

        assertEquals(0.8, lenguaje.aCajas(8, blister), 0.0001)
        assertEquals(0.8, lenguaje.aCajas(80, tableta), 0.0001)
    }

    @Test
    fun `una tableta suelta equivale a una centesima de caja`() {
        val lenguaje = LenguajeProducto(paracetamol())
        val tableta = lenguaje.presentaciones.first { it.nombreCorto == "Tableta" }

        assertEquals(0.01, lenguaje.aCajas(1, tableta), 0.0001)
    }

    @Test
    fun `el maximo respeta unidades enteras de cada presentacion`() {
        val lenguaje = LenguajeProducto(paracetamol())
        val caja = lenguaje.presentaciones.first { it.nombreCorto == "Caja" }
        val blister = lenguaje.presentaciones.first { it.nombreCorto == "Blíster" }
        val tableta = lenguaje.presentaciones.first { it.nombreCorto == "Tableta" }

        assertEquals(4, lenguaje.maximoEntero(4.8, caja))
        assertEquals(48, lenguaje.maximoEntero(4.8, blister))
        assertEquals(480, lenguaje.maximoEntero(4.8, tableta))
    }

    @Test
    fun `el resto avisa que se puede contar en tabletas`() {
        val lenguaje = LenguajeProducto(paracetamol())
        val caja = lenguaje.presentaciones.first { it.nombreCorto == "Caja" }

        assertTrue(lenguaje.textoRestoEnUnidadBase(4.8, caja).contains("80 tabletas"))
    }

    @Test
    fun `formatea la existencia sin fraccion de caja`() {
        val lenguaje = LenguajeProducto(paracetamol())

        assertEquals("4 cajas + 8 blísteres", lenguaje.formatear(4.8))
    }

    @Test
    fun `formatea la captura en la presentacion elegida`() {
        val lenguaje = LenguajeProducto(paracetamol())
        val caja = lenguaje.presentaciones.first { it.nombreCorto == "Caja" }
        val blister = lenguaje.presentaciones.first { it.nombreCorto == "Blíster" }

        assertEquals("1 caja", lenguaje.formatearEn(1, caja))
        assertEquals("8 blísteres", lenguaje.formatearEn(8, blister))
    }

    @Test
    fun `un liquido no ofrece mililitros como pieza contable`() {
        val alcohol = MoldeProductos().apply {
            empaque = "Botella"
            contenido = "500"
            contenidoUnidad = "ml"
        }
        val lenguaje = LenguajeProducto(alcohol)

        assertEquals(listOf("Botella"), lenguaje.presentaciones.map { it.nombreCorto })
        assertEquals("1 botella + 250 ml", lenguaje.formatear(1.5))
    }
}
