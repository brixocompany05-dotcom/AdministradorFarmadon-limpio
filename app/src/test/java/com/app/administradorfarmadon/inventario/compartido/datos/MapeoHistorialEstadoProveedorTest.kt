package com.app.administradorfarmadon.inventario.compartido.datos

import com.app.administradorfarmadon.inventario.compartido.modelo.EntradaHistorialEstadoProveedor
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Date

/**
 * Pruebas del mapeo canónico de entradas del historial de estados (F4, R3):
 * la fecha del servidor se normaliza, los campos ausentes quedan honestos y una
 * entrada que no describe ninguna acción no se cuela como si la describiera.
 */
class MapeoHistorialEstadoProveedorTest {

    @Test
    fun `entrada completa con Timestamp del servidor se mapea con fecha en milisegundos`() {
        val fecha = Timestamp(Date(1_700_000_000_000L))
        val entrada = mapearEntradaHistorialEstado(
            mapOf(
                "accion" to "ARCHIVADO",
                "usuarioEmail" to "ana@farmacia.pe",
                "fecha" to fecha,
                "modo" to "TRANSFERIR",
                "destinoId" to "prov_2"
            )
        )

        assertEquals("ARCHIVADO", entrada?.accion)
        assertEquals("ana@farmacia.pe", entrada?.usuarioEmail)
        assertEquals(1_700_000_000_000L, entrada?.fechaMs)
        assertEquals("TRANSFERIR", entrada?.modo)
        assertEquals("prov_2", entrada?.destinoId)
    }

    @Test
    fun `fecha numerica se acepta y los campos ausentes quedan con su valor honesto`() {
        val entrada = mapearEntradaHistorialEstado(mapOf("accion" to "REACTIVADO", "fecha" to 123L))

        assertEquals(123L, entrada?.fechaMs)
        assertEquals("", entrada?.usuarioEmail)
        assertEquals("", entrada?.modo)
        assertEquals("", entrada?.destinoId)
    }

    @Test
    fun `entrada sin accion no dice nada utilizable y se descarta`() {
        assertNull(mapearEntradaHistorialEstado(mapOf("fecha" to 123L)))
        assertNull(mapearEntradaHistorialEstado(emptyMap<String, Any?>()))
    }

    @Test
    fun `fecha inutilizable no inventa fecha y queda en cero`() {
        val entrada = mapearEntradaHistorialEstado(mapOf("accion" to "ARCHIVADO", "fecha" to "ayer"))

        assertEquals(0L, entrada?.fechaMs)
    }

    @Test
    fun `entrada completa conserva el tipo del modelo`() {
        val entrada = mapearEntradaHistorialEstado(mapOf("accion" to "ARCHIVADO"))

        assertEquals(EntradaHistorialEstadoProveedor(accion = "ARCHIVADO"), entrada)
    }
}
