package com.app.administradorfarmadon.compartido.logica

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PuertaDuenoTest {

    @Test
    fun `sello esDueno manda aunque el nombre sea raro`() {
        assertTrue(PuertaDueno.esDueno(esDueno = true, rolNombre = "Cajero"))
    }

    @Test
    fun `nombre Dueno abre con o sin tilde y sin importar mayusculas`() {
        assertTrue(PuertaDueno.esDueno(rolNombre = "Dueño"))
        assertTrue(PuertaDueno.esDueno(rolNombre = "dueno"))
        assertTrue(PuertaDueno.esDueno(rolNombre = "  DUEÑO  "))
    }

    @Test
    fun `etiqueta sola no abre nada de dueno`() {
        assertFalse(PuertaDueno.esDueno(rolNombre = "Administrador"))
        assertFalse(PuertaDueno.esDueno(rolNombre = "Supervisor"))
        assertFalse(PuertaDueno.esDueno(rolNombre = "Cajero"))
    }

    @Test
    fun `identidad vacia o desconocida no tiene poder`() {
        assertFalse(PuertaDueno.esDueno())
        assertFalse(PuertaDueno.esDueno(rolNombre = ""))
        assertFalse(PuertaDueno.esDueno(rolNombre = "   "))
        assertFalse(PuertaDueno.puedeOperarDinero())
        assertFalse(PuertaDueno.puedeOperarDinero("Cajero"))
        assertFalse(PuertaDueno.puedeOperarDinero("Farmacéutico"))
    }

    @Test
    fun `dinero lo operan dueno y encargados nombrados por el`() {
        assertTrue(PuertaDueno.puedeOperarDinero("Dueño"))
        assertTrue(PuertaDueno.puedeOperarDinero("administrador"))
        assertTrue(PuertaDueno.puedeOperarDinero("Supervisor"))
    }
}
