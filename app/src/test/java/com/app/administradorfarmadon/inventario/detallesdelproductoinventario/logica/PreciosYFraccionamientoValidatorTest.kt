package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regresión del contrato de precios: una presentación nueva debe nacer con
 * forma coherente, sin datos vacíos ni combinaciones físicas duplicadas.
 */
class PreciosYFraccionamientoValidatorTest {

    private fun presentacion(
        empaque: String,
        unidad: String,
        cantidad: Double,
        precio: Double,
        id: String = "p1",
        nombre: String? = null
    ) = PresentacionProducto(
        presentacionId = id,
        nombre = nombre ?: "$empaque x $cantidad $unidad",
        empaque = empaque,
        cantidad = cantidad,
        unidadMedida = unidad,
        precioventa = precio
    )

    @Test
    fun `contenido menor a uno reparte el costo del envase completo`() {
        val metricas = PreciosYFraccionamientoValidator.calcularRentabilidad(
            costoBaseUnitario = 1.0,
            limiteContenidoMaestro = 0.5,
            cantidad = 0.5,
            precioVenta = 2.0
        )

        assertEquals(2.0, metricas.costoUnitarioFisico, 0.000001)
        assertEquals(1.0, metricas.costoProporcional, 0.000001)
        assertEquals(1.0, metricas.ganancia, 0.000001)
        assertEquals(50.0, metricas.margenPorcentual, 0.000001)
    }

    @Test
    fun `envase fuera de la forma bloquea un alta nueva`() {
        val resultado = PreciosYFraccionamientoValidator.validar(
            presentaciones = listOf(presentacion("Tubo", "Tab", 1.0, 5.0)),
            costoBaseUnitario = 1.0,
            limiteContenidoMaestro = 100.0,
            formaFarmaceutica = "TABLETA"
        )

        val error = resultado.erroresPorId["p1"]
            ?.firstOrNull { it.esBloqueante && it.mensaje.contains("no viene en Tubo") }

        assertFalse(resultado.esValidoParaGuardar)
        assertNotNull(error)
    }

    @Test
    fun `envase fuera de la forma solo avisa en una presentacion guardada`() {
        val resultado = PreciosYFraccionamientoValidator.validar(
            presentaciones = listOf(presentacion("Tubo", "Tab", 1.0, 5.0)),
            costoBaseUnitario = 1.0,
            limiteContenidoMaestro = 100.0,
            formaFarmaceutica = "TABLETA",
            idsPresentacionesGuardadas = setOf("p1")
        )

        val aviso = resultado.erroresPorId["p1"]
            ?.firstOrNull { !it.esBloqueante && it.mensaje.contains("no viene en Tubo") }

        assertTrue(resultado.esValidoParaGuardar)
        assertNotNull(aviso)
    }

    @Test
    fun `unidad fuera de la forma bloquea un alta nueva`() {
        val resultado = PreciosYFraccionamientoValidator.validar(
            presentaciones = listOf(presentacion("Caja", "ml", 1.0, 5.0)),
            costoBaseUnitario = 1.0,
            limiteContenidoMaestro = 100.0,
            formaFarmaceutica = "TABLETA"
        )

        val error = resultado.erroresPorId["p1"]
            ?.firstOrNull { it.esBloqueante && it.mensaje.contains("no combina Caja con ml") }

        assertFalse(resultado.esValidoParaGuardar)
        assertNotNull(error)
    }

    @Test
    fun `unidad fuera de la forma solo avisa en una presentacion guardada`() {
        val resultado = PreciosYFraccionamientoValidator.validar(
            presentaciones = listOf(presentacion("Caja", "ml", 1.0, 5.0)),
            costoBaseUnitario = 1.0,
            limiteContenidoMaestro = 100.0,
            formaFarmaceutica = "TABLETA",
            idsPresentacionesGuardadas = setOf("p1")
        )

        val aviso = resultado.erroresPorId["p1"]
            ?.firstOrNull { !it.esBloqueante && it.mensaje.contains("no combina Caja con ml") }

        assertTrue(resultado.esValidoParaGuardar)
        assertNotNull(aviso)
    }

    @Test
    fun `tableta en caja compatible no recibe aviso de forma`() {
        val resultado = PreciosYFraccionamientoValidator.validar(
            presentaciones = listOf(presentacion("Caja", "Tab", 100.0, 50.0)),
            costoBaseUnitario = 20.0,
            limiteContenidoMaestro = 100.0,
            formaFarmaceutica = "TABLETA"
        )

        assertTrue(resultado.esValidoParaGuardar)
        assertFalse(resultado.erroresPorId.containsKey("p1"))
    }

    @Test
    fun `una presentacion nueva sin envase ni unidad no puede guardarse`() {
        val resultado = PreciosYFraccionamientoValidator.validar(
            presentaciones = listOf(presentacion("", "", 1.0, 5.0)),
            costoBaseUnitario = 1.0,
            limiteContenidoMaestro = 100.0
        )

        val errores = resultado.erroresPorId["p1"].orEmpty()
        assertFalse(resultado.esValidoParaGuardar)
        assertTrue(errores.any { it.esBloqueante && it.mensaje.contains("envase") })
        assertTrue(errores.any { it.esBloqueante && it.mensaje.contains("unidad") })
    }

    @Test
    fun `dos presentaciones nuevas con el mismo envase contenido y unidad se bloquean`() {
        val resultado = PreciosYFraccionamientoValidator.validar(
            presentaciones = listOf(
                presentacion("Blíster", "Tab", 10.0, 1.5, id = "p1", nombre = "Blíster diez A"),
                presentacion("Blíster", "Tab", 10.0, 1.8, id = "p2", nombre = "Blíster diez B")
            ),
            costoBaseUnitario = 1.0,
            limiteContenidoMaestro = 100.0
        )

        val duplicado = resultado.erroresPorId["p2"]
            ?.firstOrNull { it.esBloqueante && it.mensaje.contains("mismo envase") }

        assertFalse(resultado.esValidoParaGuardar)
        assertNotNull(duplicado)
    }

    @Test
    fun `dos presentaciones guardadas con la misma combinacion solo se avisan`() {
        val resultado = PreciosYFraccionamientoValidator.validar(
            presentaciones = listOf(
                presentacion("Blíster", "Tab", 10.0, 1.5, id = "p1", nombre = "Blíster diez A"),
                presentacion("Blíster", "Tab", 10.0, 1.8, id = "p2", nombre = "Blíster diez B")
            ),
            costoBaseUnitario = 1.0,
            limiteContenidoMaestro = 100.0,
            idsPresentacionesGuardadas = setOf("p1", "p2")
        )

        val aviso = resultado.erroresPorId["p2"]
            ?.firstOrNull { !it.esBloqueante && it.mensaje.contains("mismo envase") }

        assertTrue(resultado.esValidoParaGuardar)
        assertNotNull(aviso)
    }

    @Test
    fun `botella de ml bloquea alta nueva en caja o con unidad Tab`() {
        val base = presentacion("Botella", "ml", 750.0, 12.5, id = "root")
        val cajaInvalida = presentacion("Caja", "ml", 100.0, 3.0, id = "new-caja")
        val tabInvalida = presentacion("Frasco", "Tab", 10.0, 2.0, id = "new-tab")

        val res = PreciosYFraccionamientoValidator.validar(
            presentaciones = listOf(base, cajaInvalida, tabInvalida),
            costoBaseUnitario = 10.0,
            limiteContenidoMaestro = 750.0,
            permiteFraccionar = true,
            idsPresentacionesGuardadas = setOf("root"),
            empaqueMaestro = "Botella",
            unidadMaestra = "ml",
            presentacionPrincipalId = "root"
        )

        assertFalse(res.esValidoParaGuardar)
        assertTrue(res.erroresPorId["new-caja"].orEmpty().any { it.esBloqueante && it.mensaje.contains("no puede contener") })
        assertTrue(res.erroresPorId["new-tab"].orEmpty().any { it.esBloqueante && it.mensaje.contains("no corresponde al producto base") })
    }

    @Test
    fun `botella de ml fraccionable acepta subpresentacion en frasco de ml`() {
        val base = presentacion("Botella", "ml", 750.0, 12.5, id = "root")
        val frascoValido = presentacion("Frasco", "ml", 250.0, 5.0, id = "new-frasco")

        val res = PreciosYFraccionamientoValidator.validar(
            presentaciones = listOf(base, frascoValido),
            costoBaseUnitario = 10.0,
            limiteContenidoMaestro = 750.0,
            permiteFraccionar = true,
            idsPresentacionesGuardadas = setOf("root"),
            empaqueMaestro = "Botella",
            unidadMaestra = "ml",
            presentacionPrincipalId = "root"
        )

        assertTrue(res.esValidoParaGuardar)
    }

    private val envase600Ml = presentacion("Botella", "ml", 600.0, 10.0, id = "root")

    private fun validarSobreEnvase(
        contenidoMl: Double,
        unidadMaestra: String,
        presentaciones: List<PresentacionProducto>,
        permiteFraccionar: Boolean = true
    ) = PreciosYFraccionamientoValidator.validar(
        presentaciones = presentaciones,
        costoBaseUnitario = 6.0,
        limiteContenidoMaestro = contenidoMl,
        permiteFraccionar = permiteFraccionar,
        idsPresentacionesGuardadas = setOf("root"),
        empaqueMaestro = "Botella",
        unidadMaestra = unidadMaestra,
        presentacionPrincipalId = "root"
    )

    @Test
    fun `un litro sobre un envase de 600 ml bloquea el guardado`() {
        val res = validarSobreEnvase(
            contenidoMl = 600.0,
            unidadMaestra = "ml",
            presentaciones = listOf(
                envase600Ml,
                presentacion("Frasco", "L", 1.0, 15.0, id = "nuevo-litro", nombre = "Frasco x 1 L")
            )
        )

        val error = res.erroresPorId["nuevo-litro"]
            ?.firstOrNull { it.esBloqueante && it.mensaje.contains("no puede superar al envase") }

        assertFalse(res.esValidoParaGuardar)
        assertNotNull(error)
        assertTrue(error?.mensaje.orEmpty().contains("1000 ml"))
        assertTrue(error?.mensaje.orEmpty().contains("600 ml"))
    }

    @Test
    fun `mil ml sobre un envase de 600 ml se bloquean con su unidad`() {
        val res = validarSobreEnvase(
            contenidoMl = 600.0,
            unidadMaestra = "ml",
            presentaciones = listOf(
                envase600Ml,
                presentacion("Frasco", "ml", 1000.0, 15.0, id = "nuevo-1000", nombre = "Frasco x 1000 ml")
            )
        )

        val error = res.erroresPorId["nuevo-1000"]?.firstOrNull { it.esBloqueante }

        assertFalse(res.esValidoParaGuardar)
        assertNotNull(error?.mensaje?.contains("1000 ml"))
    }

    @Test
    fun `medio litro sobre un envase de 600 ml si cabe`() {
        val res = validarSobreEnvase(
            contenidoMl = 600.0,
            unidadMaestra = "ml",
            presentaciones = listOf(
                envase600Ml,
                presentacion("Frasco", "L", 0.5, 6.0, id = "nuevo-medio", nombre = "Frasco x 0.5 L")
            )
        )

        assertTrue(res.erroresPorId.toString(), res.esValidoParaGuardar)
    }

    @Test
    fun `envase completo declarado en litros no supera a su propio envase maestro`() {
        val envaseDeLitroYMedio = presentacion("Botella", "L", 1.5, 12.0, id = "root", nombre = "Botella x 1.5 L")

        val res = validarSobreEnvase(
            contenidoMl = 1500.0,
            unidadMaestra = "L",
            presentaciones = listOf(
                envaseDeLitroYMedio,
                presentacion("Frasco", "L", 1.0, 9.0, id = "nuevo-litro", nombre = "Frasco x 1 L")
            )
        )

        assertTrue(res.erroresPorId.toString(), res.esValidoParaGuardar)
    }

    @Test
    fun `producto sellado declarado en litros acepta el envase completo`() {
        val envaseDeUnLitro = presentacion("Botella", "L", 1.0, 12.0, id = "root", nombre = "Botella x 1 L")

        val res = validarSobreEnvase(
            contenidoMl = 1000.0,
            unidadMaestra = "L",
            presentaciones = listOf(envaseDeUnLitro),
            permiteFraccionar = false
        )

        assertTrue(res.erroresPorId.toString(), res.esValidoParaGuardar)
    }

    @Test
    fun `producto sellado declarado en litros bloquea una fraccion menor`() {
        val envaseDeUnLitro = presentacion("Botella", "L", 1.0, 12.0, id = "root", nombre = "Botella x 1 L")

        val res = validarSobreEnvase(
            contenidoMl = 1000.0,
            unidadMaestra = "L",
            presentaciones = listOf(
                envaseDeUnLitro,
                presentacion("Frasco", "L", 0.5, 8.0, id = "nueva-fraccion", nombre = "Frasco x 0.5 L")
            ),
            permiteFraccionar = false
        )

        val error = res.erroresPorId["nueva-fraccion"]
            ?.firstOrNull { it.esBloqueante && it.mensaje.contains("no se puede vender fraccionado") }

        assertFalse(res.esValidoParaGuardar)
        assertNotNull(error)
    }

    @Test
    fun `el aviso de promocion compara litros y mililitros en la misma unidad`() {
        val res = validarSobreEnvase(
            contenidoMl = 2000.0,
            unidadMaestra = "L",
            presentaciones = listOf(
                presentacion("Botella", "ml", 2000.0, 20.0, id = "root"),
                presentacion("Frasco", "L", 1.5, 15.0, id = "litro-y-medio", nombre = "Frasco x 1.5 L"),
                presentacion("Frasco", "ml", 500.0, 18.0, id = "medio-litro", nombre = "Frasco x 500 ml")
            )
        )

        val aviso = res.erroresPorId["litro-y-medio"]
            ?.firstOrNull { !it.esBloqueante && it.mensaje.contains("revisa promoción") }

        assertTrue(res.erroresPorId.toString(), res.esValidoParaGuardar)
        assertNotNull(aviso)
    }

    @Test
    fun `la rentabilidad reparte el costo con la cantidad en la unidad del envase`() {
        val metricas = PreciosYFraccionamientoValidator.calcularRentabilidad(
            costoBaseUnitario = 12.0,
            limiteContenidoMaestro = 1200.0,
            cantidad = 1.0,
            precioVenta = 10.0,
            unidadCantidad = "L",
            unidadMaestra = "ml"
        )

        assertEquals(10.0, metricas.costoProporcional, 0.000001)
        assertEquals(0.0, metricas.ganancia, 0.000001)
    }

    @Test
    fun `sin unidad maestra las cantidades se comparan tal cual`() {
        val res = PreciosYFraccionamientoValidator.validar(
            presentaciones = listOf(
                envase600Ml,
                presentacion("Frasco", "L", 1.0, 15.0, id = "nuevo-litro")
            ),
            costoBaseUnitario = 6.0,
            limiteContenidoMaestro = 600.0
        )

        assertTrue(res.erroresPorId.toString(), res.esValidoParaGuardar)
    }
}
