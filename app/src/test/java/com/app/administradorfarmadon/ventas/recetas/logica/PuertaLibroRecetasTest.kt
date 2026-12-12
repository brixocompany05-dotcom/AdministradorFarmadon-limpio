package com.app.administradorfarmadon.ventas.recetas.logica

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PuertaLibroRecetasTest {

    @Test
    fun `dueno con ventas lo ve, sin ventas asignadas no`() {
        assertTrue(
            PuertaLibroRecetas.puedeVer(
                esDueno = true,
                rolNombre = "Dueño",
                tieneModuloVentas = true,
                operarDinero = true,
                inicializado = true
            )
        )
        assertFalse(
            PuertaLibroRecetas.puedeVer(
                esDueno = true,
                rolNombre = "Dueño",
                tieneModuloVentas = false,
                operarDinero = true,
                inicializado = true
            )
        )
    }

    @Test
    fun `encargado que opera dinero lo ve`() {
        assertTrue(
            PuertaLibroRecetas.puedeVer(
                esDueno = false,
                rolNombre = "Supervisor",
                tieneModuloVentas = true,
                operarDinero = true,
                inicializado = true
            )
        )
    }

    @Test
    fun `farmaceutico lo ve por gestion tecnica aunque no opere dinero`() {
        assertTrue(
            PuertaLibroRecetas.puedeVer(
                esDueno = false,
                rolNombre = "Farmacéutico",
                tieneModuloVentas = true,
                operarDinero = false,
                inicializado = true
            )
        )
        assertTrue(
            PuertaLibroRecetas.puedeVer(
                esDueno = false,
                rolNombre = "Químico Farmacéutico",
                tieneModuloVentas = true,
                operarDinero = false,
                inicializado = true
            )
        )
        assertFalse(
            PuertaLibroRecetas.puedeVer(
                esDueno = false,
                rolNombre = "Farmacéutico",
                tieneModuloVentas = false,
                operarDinero = false,
                inicializado = true
            )
        )
    }

    @Test
    fun `cajero crea asientos al dispensar pero no navega el libro`() {
        assertFalse(
            PuertaLibroRecetas.puedeVer(
                esDueno = false,
                rolNombre = "Cajero",
                tieneModuloVentas = true,
                operarDinero = false,
                inicializado = true
            )
        )
    }

    @Test
    fun `sin sesion publicada nada se abre`() {
        assertFalse(
            PuertaLibroRecetas.puedeVer(
                esDueno = true,
                rolNombre = "Dueño",
                tieneModuloVentas = true,
                operarDinero = true,
                inicializado = false
            )
        )
    }
}
