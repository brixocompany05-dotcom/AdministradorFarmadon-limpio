package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * Captura dinámica por presentación real del producto.
 *
 * Fija los perfiles que la pantalla nueva debe manejar sin inventar unidades:
 * caja + tableta, caja + blíster + tableta, botella sola, frasco declarado,
 * unidad sola y ficha legada sin contenido.
 *
 * Regla explícita: una medida (ml, g, L) NO se ofrece como fila suelta. La
 * botella se cuenta como botella; si está abierta, su fracción se escribe
 * sobre la botella (2.5), nunca como "ml sueltos".
 */
class CapturaPresentacionesTest {

    private fun producto(
        empaque: String,
        contenido: String,
        unidad: String,
        presentaciones: List<PresentacionProducto> = emptyList()
    ): MoldeProductos = MoldeProductos().apply {
        this.empaque = empaque
        this.contenido = contenido
        this.contenidoUnidad = unidad
        this.presentaciones = presentaciones.toMutableList()
    }

    private fun ibuprofeno(): MoldeProductos =
        producto("Caja", "10", "Tab")

    private fun paracetamol(): MoldeProductos = producto(
        empaque = "Caja",
        contenido = "100",
        unidad = "Tab",
        presentaciones = listOf(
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
    )

    private fun alcohol(): MoldeProductos =
        producto("Botella", "500", "ml")

    private fun alcoholConFrasco(): MoldeProductos = producto(
        empaque = "Botella",
        contenido = "500",
        unidad = "ml",
        presentaciones = listOf(
            PresentacionProducto(
                presentacionId = "FRASCO_100",
                nombre = "Frasco x 100 ml",
                empaque = "Frasco",
                cantidad = 100.0,
                unidadMedida = "ml"
            )
        )
    )

    @Test
    fun `caja y tableta usan el perfil real`() {
        val captura = CapturaPresentaciones.de(ibuprofeno())

        assertEquals(listOf("Caja", "Tableta"), captura.filas.map { it.etiqueta })
        assertEquals("10 tabletas", captura.filas.first().detalle)

        val llena = captura.conCantidad(0, 1.0).conCantidad(1, 9.0)
        assertEquals(1.9, llena.totalCajas, 0.0001)
        assertEquals("1 caja + 9 tabletas", llena.textoCaptura())
    }

    @Test
    fun `caja blister y tableta conviven sin perder el blister`() {
        val captura = CapturaPresentaciones.de(paracetamol())

        assertEquals(
            listOf("Caja", "Blíster", "Tableta"),
            captura.filas.map { it.etiqueta }
        )

        val llena = captura
            .conCantidad(0, 1.0)
            .conCantidad(1, 2.0)
            .conCantidad(2, 3.0)

        assertEquals(1.23, llena.totalCajas, 0.0001)
        assertEquals("1 caja + 2 blísteres + 3 tabletas", llena.textoCaptura())
    }

    @Test
    fun `una salida reparte todo el lote en sus presentaciones`() {
        val captura = CapturaPresentaciones.de(paracetamol(), maximoCajas = 1.23)

        val llena = captura.capturarTodo()

        assertEquals(1.23, llena.totalCajas, 0.0001)
        assertEquals("1 caja + 2 blísteres + 3 tabletas", llena.textoCaptura())
    }

    @Test
    fun `una salida nunca supera el disponible del lote`() {
        val captura = CapturaPresentaciones.de(paracetamol(), maximoCajas = 1.0)

        val conCaja = captura.conCantidad(0, 1.0)
        val conTabletas = conCaja.conCantidad(2, 5.0)

        assertEquals(1.0, conTabletas.totalCajas, 0.0001)
        assertFalse(conTabletas.excedeMaximo)
        assertEquals(0.0, conTabletas.filas[2].cantidad, 0.0001)
    }

    @Test
    fun `un liquido se cuenta solo en su botella y nunca en ml sueltos`() {
        val captura = CapturaPresentaciones.de(alcohol())

        assertEquals(listOf("Botella"), captura.filas.map { it.etiqueta })
        assertEquals("500 ml", captura.filas.first().detalle)

        val dosBotellas = captura.conCantidad(0, 2.0)
        assertEquals(2.0, dosBotellas.totalCajas, 0.0001)
        assertEquals("2 botellas", dosBotellas.textoCaptura())
    }

    @Test
    fun `una botella abierta se escribe como fraccion de botella`() {
        val captura = CapturaPresentaciones.de(alcohol())

        val mediaBotella = captura.conCantidad(0, 2.5)

        assertEquals(2.5, mediaBotella.totalCajas, 0.0001)
        assertEquals("2.5 botellas", mediaBotella.textoCaptura())
        assertEquals("2.5", mediaBotella.textoValor(0))
    }

    @Test
    fun `una presentacion declarada de liquido si se puede contar`() {
        val captura = CapturaPresentaciones.de(alcoholConFrasco())

        assertEquals(listOf("Botella", "Frasco"), captura.filas.map { it.etiqueta })

        val frascos = captura.conCantidad(1, 2.0)
        assertEquals(0.4, frascos.totalCajas, 0.0001)
        assertEquals("2 frascos", frascos.textoCaptura())
    }

    @Test
    fun `todo lo que cabe de un liquido usa la fraccion real del envase`() {
        val captura = CapturaPresentaciones.de(alcohol(), maximoCajas = 2.5)

        val llena = captura.capturarTodo()

        assertEquals("2.5 botellas", llena.textoCaptura())
        assertEquals(2.5, llena.totalCajas, 0.0001)
    }

    @Test
    fun `una fraccion de botella nunca supera el disponible`() {
        val captura = CapturaPresentaciones.de(alcohol(), maximoCajas = 2.0)

        val intento = captura.conCantidad(0, 2.5)

        assertEquals(2.0, intento.totalCajas, 0.0001)
        assertFalse(intento.excedeMaximo)
    }

    @Test
    fun `una ampolla de una sola dosis no se parte a la mitad`() {
        val captura = CapturaPresentaciones.de(producto("Ampolla", "5", "ml"))

        assertFalse(captura.filas.first().permiteDecimales)
        assertEquals(1.0, captura.conCantidad(0, 1.5).totalCajas, 0.0001)
        assertEquals("1 ampolla", captura.conCantidad(0, 1.5).textoCaptura())
    }

    @Test
    fun `un tubo de crema abierto si admite fraccion`() {
        val captura = CapturaPresentaciones.de(producto("Tubo", "30", "g"))

        assertEquals(true, captura.filas.first().permiteDecimales)
        assertEquals(0.5, captura.conCantidad(0, 0.5).totalCajas, 0.0001)
    }

    @Test
    fun `solo los envases de contenido continuo admiten fraccion`() {
        assertEquals(true, LenguajeProducto(alcohol()).admiteFraccionDeEnvase)
        assertEquals(true, LenguajeProducto(producto("Tubo", "30", "g")).admiteFraccionDeEnvase)
        assertEquals(false, LenguajeProducto(producto("Ampolla", "5", "ml")).admiteFraccionDeEnvase)
        assertEquals(false, LenguajeProducto(producto("Caja", "500", "ml")).admiteFraccionDeEnvase)
        assertEquals(false, LenguajeProducto(ibuprofeno()).admiteFraccionDeEnvase)
    }

    @Test
    fun `cualquier envase del catalogo conserva la forma con que se creo`() {
        CatalogoEmpaques.EMPAQUES_VALIDOS.forEach { empaque ->
            val unidad = CatalogoEmpaques.obtenerUnidadesPorEmpaque(empaque).firstOrNull() ?: "Und"
            val lenguaje = LenguajeProducto(producto(empaque, "10", unidad))

            assertEquals(
                "El envase maestro debe conservar su nombre para $empaque",
                empaque,
                lenguaje.presentacionMaster.nombreCorto
            )

            if (FormatoCantidadInventario.esUnidadDeMedida(unidad)) {
                assertEquals(
                    "Una medida no puede generar una fila suelta para $empaque",
                    listOf(empaque),
                    lenguaje.presentaciones.map { it.nombreCorto }
                )
            }
        }
    }

    @Test
    fun `una unidad sola no inventa subunidades`() {
        val captura = CapturaPresentaciones.de(producto("Unidad", "1", "Und"))

        assertEquals(listOf("Unidad"), captura.filas.map { it.etiqueta })

        val llena = captura.conCantidad(0, 3.0)
        assertEquals(3.0, llena.totalCajas, 0.0001)
        assertEquals("3 unidades", llena.textoCaptura())
    }

    @Test
    fun `una ficha legada sin contenido solo permite contar su envase`() {
        val captura = CapturaPresentaciones.de(producto("Caja", "", ""))

        assertEquals(listOf("Caja"), captura.filas.map { it.etiqueta })
        assertEquals(null, captura.filas.first().detalle)

        val llena = captura.conCantidad(0, 2.0)
        assertEquals(2.0, llena.totalCajas, 0.0001)
        assertEquals("2 cajas", llena.textoCaptura())
    }

    @Test
    fun `una salida por blister o tableta suma solo su factor`() {
        val captura = CapturaPresentaciones.de(paracetamol())

        assertEquals(0.1, captura.conCantidad(1, 1.0).totalCajas, 0.0001)
        assertEquals(0.01, captura.conCantidad(2, 1.0).totalCajas, 0.0001)
        assertEquals("1 blíster", captura.conCantidad(1, 1.0).textoCaptura())
        assertEquals("1 tableta", captura.conCantidad(2, 1.0).textoCaptura())
    }

    @Test
    fun `ajustar precarga el sistema en sus presentaciones y deja sumar`() {
        val captura = CapturaPresentaciones.de(paracetamol()).precargar(1.23)

        assertEquals(1.0, captura.filas[0].cantidad, 0.0001)
        assertEquals(2.0, captura.filas[1].cantidad, 0.0001)
        assertEquals(3.0, captura.filas[2].cantidad, 0.0001)
        assertEquals(1.23, captura.totalCajas, 0.0001)

        val conUnBlisterMas = captura.conCantidad(1, 3.0)
        assertEquals(1.33, conUnBlisterMas.totalCajas, 0.0001)
        assertEquals("1 caja + 3 blísteres + 3 tabletas", conUnBlisterMas.textoCaptura())
    }

    @Test
    fun `si el lote baja se recorta solo lo necesario`() {
        val captura = CapturaPresentaciones.de(ibuprofeno(), maximoCajas = 2.0)
            .conCantidad(0, 1.0)
            .conCantidad(1, 9.0)

        val sinCambios = captura.limitarA(1.95)
        assertEquals(1.9, sinCambios.totalCajas, 0.0001)

        val recortada = captura.limitarA(1.85)
        assertEquals(1.8, recortada.totalCajas, 0.0001)
        assertEquals(1.0, recortada.filas[0].cantidad, 0.0001)
        assertEquals(8.0, recortada.filas[1].cantidad, 0.0001)

        val masRecortada = recortada.limitarA(1.5)
        assertEquals(1.5, masRecortada.totalCajas, 0.0001)
        assertEquals(5.0, masRecortada.filas[1].cantidad, 0.0001)
    }
}
