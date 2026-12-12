package com.app.administradorfarmadon.navegacion.sidebar.modelo

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias de reglas de pantalla completa para subpantallas de Configuración y detección de POS.
 */
class SidebarRutasPantallaCompletaTest {

    @Test
    fun `solo las subpantallas al entrar a configurar algo se muestran en pantalla completa`() {
        val rutasDetalleConfig = listOf(
            "config_metodos_pago",
            "config_pos",
            "reglas_negocio",
            "hardware",
            "config_sucursales",
            "sucursales",
            "config_usuarios",
            "usuarios",
            "config_plan",
            "plan",
            "config_facturacion",
            "facturacion_config",
            "facturacion_emisor"
        )

        rutasDetalleConfig.forEach { ruta ->
            assertTrue("Se esperaba pantalla completa para $ruta", esRutaConfiguracionPantallaCompleta(ruta))
        }
    }

    @Test
    fun `la raiz de configuracion y las pantallas operativas mantienen el sidebar visible`() {
        val rutasConSidebar = listOf(
            "configuracion",
            "config_farmacia",
            "marca_blanca",
            "inventario",
            "ventas",
            "pos",
            "compras",
            "clientes",
            "facturacion",
            "soporte",
            "analitica"
        )

        rutasConSidebar.forEach { ruta ->
            assertFalse("No debía ocultar sidebar en $ruta", esRutaConfiguracionPantallaCompleta(ruta))
        }
    }

    @Test
    fun `detecta correctamente las rutas del mostrador donde vive el boton cobrar`() {
        assertTrue(esRutaPuntoVentaPos("ventas"))
        assertTrue(esRutaPuntoVentaPos("ventas_nueva"))
        assertTrue(esRutaPuntoVentaPos("pos"))
        assertFalse(esRutaPuntoVentaPos("inventario"))
        assertFalse(esRutaPuntoVentaPos("config_metodos_pago"))
        assertFalse(esRutaPuntoVentaPos("facturacion"))
    }
}
