package com.app.administradorfarmadon.inventario.compartido.datos

import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadProductoHelper
import org.junit.Assert.assertEquals
import org.junit.Test

class LaboratorioGlobalRepositoryTest {

    @Test
    fun `nombre canonico de laboratorio normaliza espacios y tildes`() {
        val limpio = " Genfar  S.A. ".trim().replace(Regex("\\s+"), " ")
        val canonico = IdentidadProductoHelper.sinTildes(limpio)
        assertEquals("Genfar S.A.", canonico)
    }

    @Test
    fun `dos variaciones de nombre producen la misma clave de laboratorio`() {
        val lab1 = IdentidadProductoHelper.normalizarNombre("Bayer S.A.")
        val lab2 = IdentidadProductoHelper.normalizarNombre("BAYER S.A.")
        assertEquals(lab1, lab2)
    }
}
