package com.app.administradorfarmadon.inventario.editarproductosinventario.datos

import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import org.junit.Assert.*
import org.junit.Test

/**
 * Prueba durable de la sede honesta de sesión en edición (R1).
 *
 * La edición jamás inventa una sede: si falta la farmacia o la sede de la
 * sesión, la operación se detiene con el error honesto (causa + siguiente paso)
 * antes de tocar la nube. "principal" solo vale si la sesión la trae guardada.
 */
class SedeSesionEdicionTest {

    private val sesionCaida = TraductorErroresHumanos.sesionNoValida().texto()

    @Test
    fun `resuelve la sede guardada sin inventar nada`() {
        val sede = resolverSedeSesionEdicion(
            clienteId = "farmacia-a",
            clienteSesion = "farmacia-a",
            sucursalTest = null,
            sucursalGuardada = "sede-norte"
        ).getOrThrow()
        assertEquals("sede-norte", sede)
    }

    @Test
    fun `respeta principal guardada porque la sesion la trae`() {
        val sede = resolverSedeSesionEdicion(
            clienteId = "farmacia-a",
            clienteSesion = "farmacia-a",
            sucursalTest = null,
            sucursalGuardada = "principal"
        ).getOrThrow()
        assertEquals("principal", sede)
    }

    @Test
    fun `la sede de prueba manda sobre la guardada`() {
        val sede = resolverSedeSesionEdicion(
            clienteId = "farmacia-a",
            clienteSesion = "farmacia-a",
            sucursalTest = "sede-test",
            sucursalGuardada = "sede-norte"
        ).getOrThrow()
        assertEquals("sede-test", sede)
    }

    @Test
    fun `sin farmacia de sesion se detiene con error honesto`() {
        val fallo = resolverSedeSesionEdicion(
            clienteId = "farmacia-a",
            clienteSesion = "",
            sucursalTest = null,
            sucursalGuardada = "sede-norte"
        ).exceptionOrNull()
        assertNotNull(fallo)
        assertEquals(sesionCaida, fallo!!.message)
    }

    @Test
    fun `sin sede de sesion se detiene sin inventar principal`() {
        val fallo = resolverSedeSesionEdicion(
            clienteId = "farmacia-a",
            clienteSesion = "farmacia-a",
            sucursalTest = null,
            sucursalGuardada = ""
        ).exceptionOrNull()
        assertNotNull(fallo)
        assertEquals(sesionCaida, fallo!!.message)
    }

    @Test
    fun `sede de prueba en blanco tambien se detiene`() {
        val fallo = resolverSedeSesionEdicion(
            clienteId = "farmacia-a",
            clienteSesion = "farmacia-a",
            sucursalTest = "",
            sucursalGuardada = "sede-norte"
        ).exceptionOrNull()
        assertNotNull(fallo)
        assertEquals(sesionCaida, fallo!!.message)
    }

    @Test
    fun `farmacia distinta se detiene por aislamiento`() {
        val fallo = resolverSedeSesionEdicion(
            clienteId = "farmacia-b",
            clienteSesion = "farmacia-a",
            sucursalTest = null,
            sucursalGuardada = "sede-norte"
        ).exceptionOrNull()
        assertTrue(fallo is SecurityException)
        assertEquals("Aislamiento entre farmacias: el registro no pertenece a tu farmacia.", fallo!!.message)
    }

    @Test
    fun `el error honesto trae causa y siguiente paso`() {
        val aviso = TraductorErroresHumanos.sesionNoValida()
        assertTrue(aviso.causa.isNotBlank())
        assertTrue(aviso.siguientePaso.isNotBlank())
        assertEquals("${aviso.causa} ${aviso.siguientePaso}", sesionCaida)
    }
}
