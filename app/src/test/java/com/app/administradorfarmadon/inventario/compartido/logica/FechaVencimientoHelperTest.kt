package com.app.administradorfarmadon.inventario.compartido.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FechaVencimientoHelperTest {

    @Test
    fun `formatos clasicos siguen convirtiendo igual`() {
        assertEquals("12/2027", FechaVencimientoHelper.normalizar("12/2027"))
        assertEquals("12/2027", FechaVencimientoHelper.normalizar("05/12/2027"))
        assertEquals("12/2027", FechaVencimientoHelper.normalizar("2027-12-05"))
        assertEquals("12/2027", FechaVencimientoHelper.normalizar("12-2027"))
        assertEquals("12/2027", FechaVencimientoHelper.normalizar("2027-12"))
        assertEquals("12/2027", FechaVencimientoHelper.normalizar("12/27"))
        assertEquals("12/2027", FechaVencimientoHelper.normalizar("5-12-27"))
        assertEquals("03/2028", FechaVencimientoHelper.normalizar("15-03-2028"))
    }

    @Test
    fun `cualquier formato conocido se convierte a mes y anio`() {
        // Serial de fecha de Excel (46827 = 15/03/2028), con hora y con .0.
        assertEquals("03/2028", FechaVencimientoHelper.normalizar("46827"))
        assertEquals("03/2028", FechaVencimientoHelper.normalizar("46827.0"))
        assertEquals("03/2028", FechaVencimientoHelper.normalizar("46827.75"))
        // Separadores y ordenes distintos.
        assertEquals("03/2028", FechaVencimientoHelper.normalizar("15.03.2028"))
        assertEquals("03/2028", FechaVencimientoHelper.normalizar("03-2028"))
        assertEquals("03/2028", FechaVencimientoHelper.normalizar("2028/03/15"))
        assertEquals("03/2028", FechaVencimientoHelper.normalizar("2028.03.15"))
        assertEquals("03/2028", FechaVencimientoHelper.normalizar("15/03/28"))
        assertEquals("03/2028", FechaVencimientoHelper.normalizar("03/28"))
        // Con hora pegada.
        assertEquals("03/2028", FechaVencimientoHelper.normalizar("2028-03-15T00:00:00"))
        assertEquals("03/2028", FechaVencimientoHelper.normalizar("15/03/2028 10:30"))
        // Mes/dia de EE. UU.: el 15 solo puede ser dia, la estricta lo ve sola.
        assertEquals("03/2028", FechaVencimientoHelper.normalizar("03/15/2028"))
        // Meses con nombre en espanol y en ingles.
        assertEquals("03/2028", FechaVencimientoHelper.normalizar("15 de marzo de 2028"))
        assertEquals("03/2028", FechaVencimientoHelper.normalizar("marzo 2028"))
        assertEquals("03/2028", FechaVencimientoHelper.normalizar("Mar-2028"))
        assertEquals("03/2028", FechaVencimientoHelper.normalizar("15 March 2028"))
        assertEquals("03/2028", FechaVencimientoHelper.normalizar("March 2028"))
    }

    @Test
    fun `fecha imposible o texto no se inventa`() {
        assertNull(FechaVencimientoHelper.normalizar("31/02/2028"))
        assertNull(FechaVencimientoHelper.normalizar("2028-13-01"))
        assertNull(FechaVencimientoHelper.normalizar("no es fecha"))
        assertNull(FechaVencimientoHelper.normalizar(""))
    }
}
