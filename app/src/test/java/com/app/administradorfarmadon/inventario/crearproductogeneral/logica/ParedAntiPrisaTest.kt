package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes.textoParedAntiPrisa
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pared anti-prisa: la espera de 3 segundos antes de guardar cuando la ayuda
 * puso la condición de venta o el principio activo.
 *
 * La regla es pura: se prueba sin Compose, sin reloj y sin red.
 */
class ParedAntiPrisaTest {

    /**
     * Ficha completa de medicamento: sin campos de la ayuda, la pared no aplica.
     */
    private fun fichaCompleta(
        camposDeIa: Set<String> = emptySet()
    ): CrearProductoUiState = CrearProductoUiState(
        nombre = "Azitromicina",
        categoriaNombre = "Antibióticos",
        principioActivo = "Azitromicina",
        concentracionFarmaceutica = "500 mg",
        formaFarmaceutica = "Tableta",
        laboratorio = "Genfar",
        registroSanitario = "EE-01234",
        empaque = "Caja",
        cantidadContenido = "10",
        unidadMedida = "Tab",
        clasificacionControl = "ANTIBIOTICO",
        condicionComercial = "GENERICO",
        requiereReceta = true,
        camposRellenadosIa = camposDeIa
    )

    @Test
    fun fichaIncompleta_noActivaLaPared() {
        val estado = ReglaParedAntiPrisa.evaluar(
            CrearProductoUiState(
                nombre = "Azitromicina",
                camposRellenadosIa = setOf(ReglaAplicacionIa.CAMPO_CLASIFICACION)
            )
        )
        assertFalse(estado.activa)
    }

    @Test
    fun condicionDeIa_activaLaParedSobreLaCondicionDeVenta() {
        val estado = ReglaParedAntiPrisa.evaluar(
            fichaCompleta(setOf(ReglaAplicacionIa.CAMPO_CLASIFICACION))
        )
        assertTrue(estado.activa)
        assertEquals(CampoParedAntiPrisa.CONDICION_VENTA, estado.campo)
    }

    @Test
    fun principioDeIa_activaLaParedSobreElPrincipioActivo() {
        val estado = ReglaParedAntiPrisa.evaluar(
            fichaCompleta(setOf(ReglaAplicacionIa.CAMPO_PRINCIPIO))
        )
        assertTrue(estado.activa)
        assertEquals(CampoParedAntiPrisa.PRINCIPIO_ACTIVO, estado.campo)
    }

    @Test
    fun sinCamposDeIa_noActivaLaPared() {
        val estado = ReglaParedAntiPrisa.evaluar(fichaCompleta())
        assertFalse(estado.activa)
    }

    @Test
    fun textoUnicoDeLaPared() {
        assertEquals(
            "Revisa la condición de venta (3)",
            textoParedAntiPrisa(CampoParedAntiPrisa.CONDICION_VENTA, 3)
        )
        assertEquals(
            "Revisa el principio activo (2)",
            textoParedAntiPrisa(CampoParedAntiPrisa.PRINCIPIO_ACTIVO, 2)
        )
    }
}
