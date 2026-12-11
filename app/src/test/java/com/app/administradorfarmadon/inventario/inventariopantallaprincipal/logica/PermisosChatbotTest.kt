package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermisosChatbotTest {

    @Test
    fun `sin sesion publicada nada se abre`() {
        assertFalse(
            PermisosChatbot.puedeVerModulo(
                permisos = mapOf("inventario" to true),
                esDueno = true,
                inicializado = false,
                codigo = "inventario"
            )
        )
    }

    @Test
    fun `dueno y mapa vacio ven todo, con asignacion solo lo marcado`() {
        assertTrue(
            PermisosChatbot.puedeVerModulo(
                permisos = mapOf("compras" to false),
                esDueno = true,
                inicializado = true,
                codigo = "compras"
            )
        )
        // Ficha migrada sin asignacion: ve todo su plan (regla del menu).
        assertTrue(
            PermisosChatbot.puedeVerModulo(
                permisos = emptyMap(),
                esDueno = false,
                inicializado = true,
                codigo = "compras"
            )
        )
        val asignacion = mapOf("inventario" to true, "compras" to false)
        assertTrue(
            PermisosChatbot.puedeVerModulo(asignacion, false, true, "inventario")
        )
        assertFalse(
            PermisosChatbot.puedeVerModulo(asignacion, false, true, "compras")
        )
        assertFalse(
            PermisosChatbot.puedeVerModulo(asignacion, false, true, "facturacion")
        )
    }

    @Test
    fun `sin el modulo en el plan nadie lo abre ni el dueno`() {
        val asignado = mapOf("compras" to true)
        // Plan sin compras: cerrado aunque la ficha lo marque y sea dueño.
        assertFalse(
            PermisosChatbot.puedeVerModulo(
                permisos = asignado,
                esDueno = true,
                inicializado = true,
                codigo = "compras",
                featuresPlan = setOf("ventas", "inventario")
            )
        )
        // El plan puede nombrar la herramienta (planes antiguos).
        assertTrue(
            PermisosChatbot.puedeVerModulo(
                permisos = asignado,
                esDueno = false,
                inicializado = true,
                codigo = "compras",
                featuresPlan = setOf("Compras y proveedores")
            )
        )
        // Apagado por el cliente (override) también cierra, por nombre.
        assertFalse(
            PermisosChatbot.puedeVerModulo(
                permisos = asignado,
                esDueno = true,
                inicializado = true,
                codigo = "compras",
                featuresPlan = setOf("compras"),
                overrides = mapOf("Compras y proveedores" to false)
            )
        )
        // Plan aún no publicado (null): manda solo la asignación.
        assertTrue(
            PermisosChatbot.puedeVerModulo(
                permisos = asignado,
                esDueno = false,
                inicializado = true,
                codigo = "compras",
                featuresPlan = null
            )
        )
    }

    @Test
    fun `pedido y proveedores son de compras`() {
        assertEquals(
            CapacidadChatbot.COMPRAS,
            PermisosChatbot.capacidadParaAccion(TipoAccionChatbot.ARMAR_PEDIDO)
        )
        assertEquals(
            CapacidadChatbot.COMPRAS,
            PermisosChatbot.capacidadParaAccion(TipoAccionChatbot.CREAR_PROVEEDOR)
        )
        assertEquals(
            CapacidadChatbot.COMPRAS,
            PermisosChatbot.capacidadParaAccion(TipoAccionChatbot.DEVOLVER_LOTE_PROVEEDOR)
        )
    }

    @Test
    fun `costos y ajustes piden operar dinero`() {
        assertEquals(
            CapacidadChatbot.COSTOS,
            PermisosChatbot.capacidadParaAccion(TipoAccionChatbot.AJUSTAR_STOCK)
        )
        assertEquals(
            CapacidadChatbot.COSTOS,
            PermisosChatbot.capacidadParaAccion(TipoAccionChatbot.ACTUALIZAR_PRECIO)
        )
        assertEquals(
            CapacidadChatbot.COSTOS,
            PermisosChatbot.capacidadParaAccion(TipoAccionChatbot.SACAR_STOCK)
        )
    }

    @Test
    fun `navegar y reportar solo piden inventario`() {
        assertEquals(
            CapacidadChatbot.INVENTARIO,
            PermisosChatbot.capacidadParaAccion(TipoAccionChatbot.ABRIR_PRODUCTO)
        )
        assertEquals(
            CapacidadChatbot.INVENTARIO,
            PermisosChatbot.capacidadParaAccion(TipoAccionChatbot.NINGUNA)
        )
    }

    @Test
    fun `cajero con inventario sin costos ni compras queda cortado`() {
        // Cajero tipico: inventario si, operar_dinero no, compras no.
        assertTrue(
            PermisosChatbot.tieneCapacidad(
                TipoAccionChatbot.ABRIR_PRODUCTO,
                verInventario = true,
                puedeCostos = false,
                verCompras = false
            )
        )
        assertFalse(
            PermisosChatbot.tieneCapacidad(
                TipoAccionChatbot.AJUSTAR_STOCK,
                verInventario = true,
                puedeCostos = false,
                verCompras = false
            )
        )
        assertFalse(
            PermisosChatbot.tieneCapacidad(
                TipoAccionChatbot.ARMAR_PEDIDO,
                verInventario = true,
                puedeCostos = false,
                verCompras = false
            )
        )
    }
}
