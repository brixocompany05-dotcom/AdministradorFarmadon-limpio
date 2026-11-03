package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos

import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadProductoHelper
import org.junit.Assert.*
import org.junit.Test

/**
 * Huella de identidad por ficha en la reparación paginada (ALTA reparación).
 *
 * Regla que protege: cada ficha leída por páginas calcula su huella con la
 * misma dueña pura —sin nombre no hay huella y la ficha se omite— y el conteo
 * total es exacto porque ninguna página se salta.
 */
class ReparacionIdentidadHuellaTest {

    @Test
    fun `ficha sin nombre no tiene huella y se omite`() {
        assertNull(
            ReparacionIdentidadRepository.huellaFichaReparacion(
                nombre = "  ",
                empaque = "Caja",
                contenido = "10",
                unidad = "Tab",
                medida = "",
                identidadClaveActual = null,
                fuzzyYaTiene = false
            )
        )
    }

    @Test
    fun `huella usa la clave canonica y trae red difusa`() {
        val huella = ReparacionIdentidadRepository.huellaFichaReparacion(
            nombre = "Paracetamol",
            empaque = "Caja",
            contenido = "10",
            unidad = "Tab",
            medida = "",
            identidadClaveActual = null,
            fuzzyYaTiene = false
        )

        assertNotNull(huella)
        assertEquals(
            IdentidadProductoHelper.claveIdentidad("Paracetamol", "Caja", "10", "Tab", ""),
            huella!!.clave
        )
        assertTrue(huella.fuzzy.isNotEmpty())
        assertFalse(huella.camposOk)
    }

    @Test
    fun `camposOk solo cuando trae la misma clave y la red`() {
        val clave = IdentidadProductoHelper.claveIdentidad("Ibuprofeno", "Blíster", "10", "Cap", "")

        val bien = ReparacionIdentidadRepository.huellaFichaReparacion(
            "Ibuprofeno", "Blíster", "10", "Cap", "", clave, true
        )
        val claveVieja = ReparacionIdentidadRepository.huellaFichaReparacion(
            "Ibuprofeno", "Blíster", "10", "Cap", "", "otra|clave", true
        )
        val sinRed = ReparacionIdentidadRepository.huellaFichaReparacion(
            "Ibuprofeno", "Blíster", "10", "Cap", "", clave, false
        )

        assertNotNull(bien)
        assertTrue(bien!!.camposOk)
        assertNotNull(claveVieja)
        assertFalse(claveVieja!!.camposOk)
        assertNotNull(sinRed)
        assertFalse(sinRed!!.camposOk)
    }

    @Test
    fun `dos paginas acumulan total y omitidos exactos`() {
        val pagina1 = listOf("Amoxicilina", "  ")
        val pagina2 = listOf("Omeprazol")
        val paginas = listOf(pagina1, pagina2)

        var total = 0
        var omitidos = 0
        var fichas = 0
        paginas.forEach { pagina ->
            total += pagina.size
            pagina.forEach { nombre ->
                val huella = ReparacionIdentidadRepository.huellaFichaReparacion(
                    nombre, "Caja", "10", "Tab", "", null, false
                )
                if (huella == null) omitidos++ else fichas++
            }
        }

        assertEquals(3, total)
        assertEquals(1, omitidos)
        assertEquals(2, fichas)
    }
}
