package com.app.administradorfarmadon.configuracion.sucursales.datos

import org.junit.Assert.assertEquals
import org.junit.Test

class ResumenSucursalesTest {

    @Test
    fun siguienteCodigoSede_maximoMasUno() {
        assertEquals("SEDE-02", siguienteCodigoSede(listOf("SEDE-01")))
        assertEquals("SEDE-04", siguienteCodigoSede(listOf("SEDE-01", "SEDE-03")))
        assertEquals("SEDE-011", siguienteCodigoSede(listOf("SEDE-010")))
    }

    @Test
    fun siguienteCodigoSede_sinCodigos_nuncaEsSEDE01() {
        assertEquals("SEDE-02", siguienteCodigoSede(emptyList()))
        assertEquals("SEDE-02", siguienteCodigoSede(listOf(null, "", "  ", "XX")))
    }

    @Test
    fun siguienteCodigoSede_ignoraVaciosYMalformados() {
        assertEquals("SEDE-03", siguienteCodigoSede(listOf("SEDE-02", null, "", "SEDE-XX")))
    }

    @Test
    fun mapaResumenParaFarmacia_llevaSeisLlavesOperativas() {
        val resumen = ContratosSucursalPadre.mapaResumenParaFarmacia(
            sucursalId = "abc",
            nombre = "  Sede Sur  ",
            direccion = "Av. Lima 1",
            activa = false,
            codigoInterno = " SEDE-02 ",
            esPrincipal = false
        )

        assertEquals(
            setOf("id", "nombre", "direccion", "activa", "codigoInterno", "esPrincipal"),
            resumen.keys
        )
        assertEquals("abc", resumen["id"])
        assertEquals("Sede Sur", resumen["nombre"])
        assertEquals(false, resumen["activa"])
        assertEquals("SEDE-02", resumen["codigoInterno"])
        assertEquals(false, resumen["esPrincipal"])
    }

    @Test
    fun mapaResumenParaFarmacia_principalQuedaMarcada() {
        val resumen = ContratosSucursalPadre.mapaResumenParaFarmacia(
            sucursalId = "principal",
            nombre = "Matriz",
            direccion = "Av. Principal 100",
            activa = true,
            codigoInterno = "SEDE-01",
            esPrincipal = true
        )

        assertEquals(true, resumen["esPrincipal"])
        assertEquals(true, resumen["activa"])
        assertEquals("SEDE-01", resumen["codigoInterno"])
    }
}
