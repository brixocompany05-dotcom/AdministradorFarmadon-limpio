package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regresión de «Precios y Presentaciones»: la forma farmacéutica filtra los
 * envases y los datos históricos siguen visibles para poder corregirlos.
 */
class OpcionesPresentacionPreciosTest {

    private fun presentacion(
        empaque: String,
        unidad: String,
        cantidad: Double = 1.0
    ) = PresentacionProducto(
        presentacionId = "$empaque-$unidad",
        nombre = "$empaque x $cantidad $unidad",
        empaque = empaque,
        cantidad = cantidad,
        unidadMedida = unidad,
        precioventa = 0.0
    )

    @Test
    fun `tableta filtra envases imposibles y conserva el envase historico`() {
        val opciones = OpcionesPresentacionPrecios.calcular(
            tipoProducto = "MEDICAMENTO",
            principioActivo = "Ibuprofeno",
            formaFarmaceutica = "TABLETA",
            empaqueBase = "Caja",
            unidadBase = "Tab",
            presentaciones = listOf(
                presentacion("Caja", "Tab", 100.0),
                presentacion("Tubo", "Tab", 1.0)
            )
        )

        assertTrue(opciones.empaques.any { it.equals("Unidad", ignoreCase = true) })
        assertTrue(opciones.empaques.any { it.equals("Caja", ignoreCase = true) })
        assertFalse(opciones.empaques.any { it.equals("Gotero", ignoreCase = true) })
        assertFalse(opciones.empaques.any { it.equals("Ampolla", ignoreCase = true) })
        assertTrue(opciones.empaques.any { it.equals("Tubo", ignoreCase = true) })
    }

    @Test
    fun `producto general conserva el catalogo completo`() {
        val opciones = OpcionesPresentacionPrecios.calcular(
            tipoProducto = "GENERAL",
            principioActivo = "",
            formaFarmaceutica = "",
            empaqueBase = "Caja",
            unidadBase = "Und",
            presentaciones = listOf(presentacion("Caja", "Und"))
        )

        assertTrue(opciones.empaques.any { it.equals("Gotero", ignoreCase = true) })
        assertTrue(opciones.empaques.any { it.equals("Tubo", ignoreCase = true) })
    }

    @Test
    fun `botella de ml bloquea caja blister y unidades ajenas como tab cap sob o dosis`() {
        val opciones = OpcionesPresentacionPrecios.calcular(
            tipoProducto = "GENERAL",
            principioActivo = "",
            formaFarmaceutica = "",
            empaqueBase = "Botella",
            unidadBase = "ml",
            presentaciones = listOf(presentacion("Botella", "ml", 750.0))
        )

        assertTrue(opciones.unidades.containsAll(listOf("ml", "L")))
        assertFalse(opciones.unidades.any { it in listOf("Tab", "Cáp", "Sob", "Und", "Par", "Dosis", "g", "kg", "mg", "Got") })

        assertTrue(opciones.empaques.containsAll(listOf("Botella", "Frasco", "Gotero", "Spray", "Unidad")))
        assertFalse(opciones.empaques.any { it in listOf("Caja", "Bolsa", "Paquete", "Blíster", "Tira", "Inhalador", "Tubo", "Lata", "Ampolla") })
    }

    @Test
    fun `caja de tabletas fija solo unidad Tab y excluye tira bolsa paquete tubo o liquidos`() {
        val opciones = OpcionesPresentacionPrecios.calcular(
            tipoProducto = "GENERAL",
            principioActivo = "",
            formaFarmaceutica = "",
            empaqueBase = "Caja",
            unidadBase = "Tab",
            presentaciones = listOf(presentacion("Caja", "Tab", 10.0))
        )

        assertTrue(opciones.unidades == listOf("Tab"))
        assertTrue(opciones.empaques == listOf("Caja", "Blíster", "Unidad"))
        assertFalse(opciones.empaques.any { it in listOf("Tira", "Paquete", "Bolsa", "Tubo", "Frasco", "Sobre", "Sachet", "Botella", "Ampolla", "Gotero", "Spray", "Inhalador") })
    }

    @Test
    fun `caja no admite ml ni gramos ni dosis en el catalogo`() {
        assertFalse(CatalogoEmpaques.combinaEnvaseYUnidad("Caja", "ml"))
        assertFalse(CatalogoEmpaques.combinaEnvaseYUnidad("Caja", "L"))
        assertFalse(CatalogoEmpaques.combinaEnvaseYUnidad("Caja", "g"))
        assertFalse(CatalogoEmpaques.combinaEnvaseYUnidad("Caja", "kg"))
        assertFalse(CatalogoEmpaques.combinaEnvaseYUnidad("Tira", "ml"))
        assertFalse(CatalogoEmpaques.combinaEnvaseYUnidad("Paquete", "Tab"))
        assertFalse(CatalogoEmpaques.combinaEnvaseYUnidad("Bolsa", "Tab"))
    }
}
