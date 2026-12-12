package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas del lenguaje único de cantidades de inventario.
 *
 * La regla de negocio es simple: una persona de mostrador debe entender la
 * existencia sin hacer cuentas. "5.80 cajas" no es una existencia física;
 * "5 cajas + 80 tabletas" sí.
 */
class FormatoCantidadInventarioTest {

    @Test
    fun cajaConTabletasSeParteEnCajasYTabletas() {
        assertEquals(
            "5 cajas + 80 tabletas",
            FormatoCantidadInventario.formatear(5.8, "Caja", 100.0, "Tab")
        )
    }

    @Test
    fun soloTabletasNoMuestraCeroCajas() {
        assertEquals(
            "80 tabletas",
            FormatoCantidadInventario.formatear(0.8, "Caja", 100.0, "Tab")
        )
    }

    @Test
    fun unaSolaTabletaSeEscribeEnSingular() {
        assertEquals(
            "1 tableta",
            FormatoCantidadInventario.formatear(0.01, "Caja", 100.0, "Tab")
        )
    }

    @Test
    fun cajaEnteraSeEscribeEnSingular() {
        assertEquals(
            "1 caja",
            FormatoCantidadInventario.formatear(1.0, "Caja", 100.0, "Tab")
        )
    }

    @Test
    fun variasCajasEnterasSeEscribenEnPlural() {
        assertEquals(
            "5 cajas",
            FormatoCantidadInventario.formatear(5.0, "Caja", 100.0, "Tab")
        )
    }

    @Test
    fun blisterSeEscribeEnPluralCorrecto() {
        assertEquals(
            "2 blísteres",
            FormatoCantidadInventario.formatear(2.0, "Blíster", 10.0, "Tab")
        )
    }

    @Test
    fun capsulasSeEscribenEnPluralCorrecto() {
        assertEquals(
            "2 cajas + 2 cápsulas",
            FormatoCantidadInventario.formatear(2.2, "Caja", 10.0, "Cáp")
        )
    }

    @Test
    fun cantidadCeroSeEscribeEnPlural() {
        assertEquals(
            "0 cajas",
            FormatoCantidadInventario.formatear(0.0, "Caja", 100.0, "Tab")
        )
    }

    @Test
    fun residuoQueCompletaUnEnvaseSeRedondeaHaciaArriba() {
        assertEquals(
            "6 cajas",
            FormatoCantidadInventario.formatear(5.999, "Caja", 100.0, "Tab")
        )
    }

    @Test
    fun liquidoConservaSuMedidaYNoInventaFraccionDeEnvase() {
        assertEquals(
            "1 botella + 250 ml",
            FormatoCantidadInventario.formatear(1.5, "Botella", 500.0, "ml")
        )
    }

    @Test
    fun medioEnvaseLiquidoSeExpresaEnMililitros() {
        assertEquals(
            "250 ml",
            FormatoCantidadInventario.formatear(0.5, "Botella", 500.0, "ml")
        )
    }

    @Test
    fun litrosPequenosSeConviertenAMililitros() {
        assertEquals(
            "750 ml",
            FormatoCantidadInventario.formatear(0.5, "Botella", 1.5, "L")
        )
    }

    @Test
    fun medidaSueltaConservaSuDecimal() {
        assertEquals(
            "1.5 L",
            FormatoCantidadInventario.formatear(1.5, "L", 1.0, "")
        )
    }

    @Test
    fun contenidoSinUnidadNoVuelveAMostrarFraccionDeCaja() {
        assertEquals(
            "5 cajas + 80 unidades",
            FormatoCantidadInventario.formatear(5.8, "Caja", 100.0, "")
        )
    }

    @Test
    fun cantidadNegativaSeFormateaSinSignoParaQueLaPantallaPongaElSuyo() {
        assertEquals(
            "2 cajas",
            FormatoCantidadInventario.formatear(-2.0, "Caja", 100.0, "Tab")
        )
    }

    @Test
    fun productoCompletoUsaSuContenidoReal() {
        val producto = MoldeProductos().apply {
            empaque = "Caja"
            contenido = "100"
            contenidoUnidad = "Tab"
        }

        assertEquals(
            "5 cajas + 80 tabletas",
            FormatoCantidadInventario.formatear(5.8, producto)
        )
    }

    @Test
    fun productoConContenidoEscritoConComaNoMuestraCajasDecimales() {
        val producto = MoldeProductos().apply {
            empaque = "Caja"
            contenido = "10,0"
            contenidoUnidad = "Tab"
        }

        assertEquals(
            "1 caja + 9 tabletas",
            FormatoCantidadInventario.formatear(1.9, producto)
        )
    }

    @Test
    fun unProductoConBlisterSeExpresaEnBlisteresYTabletas() {
        val paracetamol = MoldeProductos().apply {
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
                    nombre = "Blíster x 10 Tab",
                    empaque = "Blíster",
                    cantidad = 10.0,
                    unidadMedida = "Tab"
                )
            )
        }

        assertEquals("1 caja + 2 blísteres + 3 tabletas", FormatoCantidadInventario.formatear(1.23, paracetamol))
        assertEquals("2 blísteres + 3 tabletas", FormatoCantidadInventario.formatear(0.23, paracetamol))
        assertEquals("1 blíster", FormatoCantidadInventario.formatear(0.1, paracetamol))
        assertEquals("3 tabletas", FormatoCantidadInventario.formatear(0.03, paracetamol))
    }

    @Test
    fun elRedondeoNoDejaUnaCajaCasiLlenaEnFraccion() {
        val paracetamol = MoldeProductos().apply {
            empaque = "Caja"
            contenido = "100"
            contenidoUnidad = "Tab"
            presentaciones = mutableListOf(
                PresentacionProducto(
                    presentacionId = "BLISTER",
                    nombre = "Blíster x 10 Tab",
                    empaque = "Blíster",
                    cantidad = 10.0,
                    unidadMedida = "Tab"
                )
            )
        }

        assertEquals("6 cajas", FormatoCantidadInventario.formatear(5.999, paracetamol))
    }

    @Test
    fun unLiquidoConFrascoDeclaradoUsaElFrascoYLosMililitros() {
        val alcohol = MoldeProductos().apply {
            empaque = "Botella"
            contenido = "500"
            contenidoUnidad = "ml"
            presentaciones = mutableListOf(
                PresentacionProducto(
                    presentacionId = "FRASCO",
                    nombre = "Frasco x 100 ml",
                    empaque = "Frasco",
                    cantidad = 100.0,
                    unidadMedida = "ml"
                )
            )
        }

        assertEquals(
            "1 botella + 2 frascos + 50 ml",
            FormatoCantidadInventario.formatear(1.5, alcohol)
        )
    }

    @Test
    fun pluralizaUnidadesConocidas() {
        assertEquals("Cajas", FormatoCantidadInventario.pluralizarUnidad("Caja"))
        assertEquals("Blísteres", FormatoCantidadInventario.pluralizarUnidad("Blíster"))
        assertEquals("Unidades", FormatoCantidadInventario.pluralizarUnidad("Und"))
        assertEquals("Pares", FormatoCantidadInventario.pluralizarUnidad("Par"))
    }

    /**
     * Producto base con caja de 100 y blíster de 10, reutilizado por las
     * pruebas de descomposición.
     */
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
                nombre = "Blíster x 10 Tab",
                empaque = "Blíster",
                cantidad = 10.0,
                unidadMedida = "Tab"
            )
        )
    }

    @Test
    fun unaTabletaSeDescomponeComoFormatoTabletaYNoComoCaja() {
        val partes = FormatoCantidadInventario.descomponer(0.01, paracetamol())

        assertEquals(1, partes.size)
        assertEquals("Tableta", partes.first().formato)
        assertEquals(1, partes.first().unidades)
        assertEquals("1 tableta", partes.first().texto)
    }

    @Test
    fun unBlisterSeDescomponeComoFormatoBlister() {
        val partes = FormatoCantidadInventario.descomponer(0.1, paracetamol())

        assertEquals(1, partes.size)
        assertEquals("Blíster", partes.first().formato)
        assertEquals("1 blíster", partes.first().texto)
    }

    @Test
    fun unaCajaConBlisteresProduceLosTresFormatosReales() {
        val formatos = FormatoCantidadInventario.descomponer(1.23, paracetamol())
            .map { it.formato }

        assertEquals(listOf("Caja", "Blíster", "Tableta"), formatos)
    }

    @Test
    fun unaUnidadSoloEsSingularCuandoHayUnaPiezaDeUnFormato() {
        val p = paracetamol()

        assertTrue(FormatoCantidadInventario.esUnaUnidad(0.01, p))
        assertFalse(FormatoCantidadInventario.esUnaUnidad(0.02, p))
        assertFalse(FormatoCantidadInventario.esUnaUnidad(0.11, p))
    }
}
