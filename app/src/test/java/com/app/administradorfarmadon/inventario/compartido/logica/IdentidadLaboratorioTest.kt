package com.app.administradorfarmadon.inventario.compartido.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IdentidadLaboratorioTest {

    private val catalogo = listOf("Genfar", "Bayer", "Medifarma")

    @Test
    fun marcaSocietariaYTildesNoCreanOtroLaboratorio() {
        val r = IdentidadLaboratorio.resolver("  laboratorios GENFAR S.A. ", catalogo)
        assertEquals(IdentidadLaboratorio.Resolucion.Existente("Genfar"), r)
    }

    @Test
    fun unaLetraDeDiferenciaPideConfirmar() {
        val r = IdentidadLaboratorio.resolver("Genfarr", catalogo)
        assertEquals(IdentidadLaboratorio.Resolucion.Similar("Genfar"), r)
    }

    @Test
    fun nombreCortoNoGeneraFalsosParecidos() {
        val r = IdentidadLaboratorio.resolver("Baye", listOf("Bayer"))
        assertTrue(r is IdentidadLaboratorio.Resolucion.Nuevo)
    }

    @Test
    fun laboratorioNuevoSeGuardaLimpio() {
        val r = IdentidadLaboratorio.resolver("  Hersil   S.A.  ", catalogo)
        assertEquals(IdentidadLaboratorio.Resolucion.Nuevo("Hersil S.A."), r)
    }

    @Test
    fun restoDeTeclasNoEsLaboratorio() {
        assertTrue(IdentidadLaboratorio.resolver("..", catalogo) is IdentidadLaboratorio.Resolucion.Invalido)
        assertTrue(IdentidadLaboratorio.resolver("A", catalogo) is IdentidadLaboratorio.Resolucion.Invalido)
        assertFalse(IdentidadLaboratorio.esNombreValido(" "))
    }
}
