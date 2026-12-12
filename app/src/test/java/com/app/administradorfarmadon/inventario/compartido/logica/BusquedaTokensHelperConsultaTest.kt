package com.app.administradorfarmadon.inventario.compartido.logica

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * El mostrador debe encontrar la misma ficha escribiendo el nombre en
 * minúsculas o con la primera letra en mayúscula, sin importar con qué caja se
 * haya indexado el producto.
 */
class BusquedaTokensHelperConsultaTest {

    @Test
    fun `minúscula y primera mayúscula comparten variantes de consulta`() {
        val minuscula = BusquedaTokensHelper.variantesDeConsulta("amoxicilina")
        val capitalizada = BusquedaTokensHelper.variantesDeConsulta("Amoxicilina")

        assertTrue(minuscula.contains("amoxicilina"))
        assertTrue(minuscula.contains("Amoxicilina"))
        assertTrue(minuscula.contains("AMOXICILINA"))
        assertTrue(minuscula == capitalizada)
    }

    @Test
    fun `las variantes conservan la forma sin tildes y con tilde`() {
        val variantes = BusquedaTokensHelper.variantesDeConsulta("Ácido")

        assertTrue(variantes.contains("ácido"))
        assertTrue(variantes.contains("acido"))
        assertTrue(variantes.contains("Ácido"))
        assertTrue(variantes.contains("ACIDO"))
    }

    @Test
    fun `texto vacío no genera variantes`() {
        assertTrue(BusquedaTokensHelper.variantesDeConsulta("   ").isEmpty())
    }
}
