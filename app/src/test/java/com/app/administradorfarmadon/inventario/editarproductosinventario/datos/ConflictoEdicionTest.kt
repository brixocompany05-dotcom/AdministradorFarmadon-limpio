package com.app.administradorfarmadon.inventario.editarproductosinventario.datos

import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.ProductoFichaSnapshot
import org.junit.Assert.*
import org.junit.Test

/**
 * Prueba durable del candado de concurrencia en edición (R9).
 *
 * Dos personas editando la misma ficha: la primera que guarda gana y la
 * segunda recibe el rechazo con la ficha vigente y la explicación, sin pisar
 * nada. La versión viaja con la carga y se compara dentro de la transacción.
 */
class ConflictoEdicionTest {

    private fun estado(nombre: String = "Paracetamol 500mg") = EstadoActualEdicion(
        fichaActual = ProductoFichaSnapshot(nombre = nombre),
        versionActual = 4L
    )

    @Test
    fun `lee la version guardada como numero`() {
        assertEquals(4L, versionFichaDe(4L))
        assertEquals(4L, versionFichaDe(4))
        assertEquals(4L, versionFichaDe(4.0))
    }

    @Test
    fun `ficha antigua sin version vale 0`() {
        assertEquals(0L, versionFichaDe(null))
        assertEquals(0L, versionFichaDe("no-numero"))
    }

    @Test
    fun `misma version no es conflicto`() {
        assertFalse(hayConflictoEdicion(versionEsperada = 4L, versionActual = 4L))
    }

    @Test
    fun `version distinta es conflicto`() {
        assertTrue(hayConflictoEdicion(versionEsperada = 3L, versionActual = 4L))
    }

    @Test
    fun `dos ceros no es conflicto porque nadie guardo en el medio`() {
        assertFalse(hayConflictoEdicion(versionEsperada = 0L, versionActual = 0L))
    }

    @Test
    fun `el aviso trae causa y siguiente paso`() {
        val aviso = avisoConflictoEdicion(estado())
        assertTrue(aviso.causa.isNotBlank())
        assertTrue(aviso.siguientePaso.isNotBlank())
        assertEquals("${aviso.causa} ${aviso.siguientePaso}", aviso.texto())
    }

    @Test
    fun `el aviso muestra el nombre vigente y aclara que no se guardo`() {
        val aviso = avisoConflictoEdicion(estado())
        assertTrue(aviso.texto().contains("Paracetamol 500mg"))
        assertTrue(aviso.texto().contains("no se guardaron"))
        assertTrue(aviso.siguientePaso.contains("Revisa la ficha actualizada"))
    }

    @Test
    fun `el aviso sin nombre no deja detalle colgado`() {
        val aviso = avisoConflictoEdicion(estado(nombre = ""))
        assertFalse(aviso.texto().contains("ahora dice"))
        assertTrue(aviso.texto().contains("no se guardaron"))
    }

    @Test
    fun `la excepcion lleva el estado vigente y el aviso como mensaje`() {
        val estado = estado()
        val conflicto = ConflictoEdicionException(estado)
        assertEquals(estado, conflicto.estadoActual)
        assertEquals(avisoConflictoEdicion(estado).texto(), conflicto.message)
    }
}
