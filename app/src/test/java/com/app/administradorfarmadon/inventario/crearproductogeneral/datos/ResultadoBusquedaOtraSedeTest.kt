package com.app.administradorfarmadon.inventario.crearproductogeneral.datos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultadoBusquedaOtraSedeTest {

    @Test
    fun `resultado encontrada contiene la ficha`() {
        val ficha = FichaHeredable(productoId = "p1", nombre = "Paracetamol", sucursalId = "s2", sucursalNombre = "Sede Norte")
        val res = ResultadoBusquedaOtraSede.Encontrada(ficha)
        assertTrue(res is ResultadoBusquedaOtraSede.Encontrada)
        assertEquals("Paracetamol", res.ficha.nombre)
    }

    @Test
    fun `resultado no existe representa ausencia`() {
        val res: ResultadoBusquedaOtraSede = ResultadoBusquedaOtraSede.NoExiste
        assertTrue(res is ResultadoBusquedaOtraSede.NoExiste)
    }

    @Test
    fun `resultado fallo representa error de red`() {
        val res = ResultadoBusquedaOtraSede.Fallo("No pudimos buscar en otras sedes: revisa la conexión")
        assertTrue(res is ResultadoBusquedaOtraSede.Fallo)
        assertEquals("No pudimos buscar en otras sedes: revisa la conexión", res.causa)
    }
}
