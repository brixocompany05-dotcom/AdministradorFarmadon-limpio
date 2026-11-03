package com.app.administradorfarmadon.navegacion.sidebar.modelo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contrato de la entrada fija de Configuración: a qué ruta apunta, cuándo se
 * marca seleccionada y que nunca salga duplicada si el plan la trajera.
 */
class ItemConfiguracionFijoTest {

    @Test
    fun itemFijo_apuntaALaRutaDelNavGraph() {
        assertEquals("configuracion", ItemConfiguracionFijo.modulo)
    }

    @Test
    fun itemFijo_nombreVisible() {
        assertEquals("Configuración", ItemConfiguracionFijo.nombre)
    }

    @Test
    fun modulosInternosConfiguracion_contienenConfiguracionYSucursales() {
        assertTrue("configuracion debe estar en modulos internos", ItemConfiguracionFijo.modulo in MODULOS_INTERNOS_CONFIGURACION)
        assertTrue("sucursales debe estar en modulos internos", "sucursales" in MODULOS_INTERNOS_CONFIGURACION)
    }

    @Test
    fun quitarGemeloConfiguracion_conGemelo_loQuitaSinTocarElResto() {
        val items = listOf(
            SidebarItemData(nombre = "Ventas", modulo = "ventas"),
            SidebarItemData(nombre = "Configuración", modulo = "configuracion"),
            SidebarItemData(nombre = "Caja", modulo = "caja")
        )
        assertEquals(
            listOf("ventas", "caja"),
            quitarGemeloConfiguracion(items).map { it.modulo }
        )
    }

    @Test
    fun quitarGemeloConfiguracion_sinGemelo_dejaIgual() {
        val items = listOf(
            SidebarItemData(nombre = "Ventas", modulo = "ventas"),
            SidebarItemData(nombre = "Caja", modulo = "caja")
        )
        assertEquals(items, quitarGemeloConfiguracion(items))
    }
}
