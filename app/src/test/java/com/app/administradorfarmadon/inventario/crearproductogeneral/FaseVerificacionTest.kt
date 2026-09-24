package com.app.administradorfarmadon.inventario.crearproductogeneral

import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.EstadoFilaVerificacion
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.FaseVerificacion
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.filasResultado
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.filasVerificacion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * El checklist de guardado solo enciende lo que ocurrió de verdad:
 * nada se marca completado antes de tiempo y nada se inventa.
 */
class FaseVerificacionTest {

    @Test
    fun `sin actividad no hay filas`() {
        assertTrue(filasVerificacion(emptyList(), null).isEmpty())
    }

    @Test
    fun `fase inicial muestra el resto pendiente`() {
        val filas = filasVerificacion(emptyList(), FaseVerificacion.FICHA)
        assertEquals(FaseVerificacion.entries.size, filas.size)
        assertEquals(EstadoFilaVerificacion.EN_CURSO, filas.first().estado)
        assertTrue(filas.drop(1).all { it.estado == EstadoFilaVerificacion.PENDIENTE })
    }

    @Test
    fun `las completadas se marcan y la actual gira`() {
        val filas = filasVerificacion(
            fasesCompletadas = listOf(FaseVerificacion.FICHA, FaseVerificacion.SIN_DUPLICADOS),
            faseActual = FaseVerificacion.CATEGORIA
        )
        assertEquals(EstadoFilaVerificacion.COMPLETADA, filas[0].estado)
        assertEquals(EstadoFilaVerificacion.COMPLETADA, filas[1].estado)
        assertEquals(EstadoFilaVerificacion.EN_CURSO, filas[2].estado)
        assertEquals(EstadoFilaVerificacion.PENDIENTE, filas[3].estado)
    }

    @Test
    fun `al terminar todas quedan completadas sin ninguna en curso`() {
        val filas = filasVerificacion(
            fasesCompletadas = FaseVerificacion.entries.toList(),
            faseActual = null
        )
        assertEquals(FaseVerificacion.entries.size, filas.size)
        assertTrue(filas.all { it.estado == EstadoFilaVerificacion.COMPLETADA })
    }

    @Test
    fun `el orden visible es el orden real del guardado`() {
        val filas = filasVerificacion(listOf(FaseVerificacion.FICHA), FaseVerificacion.SIN_DUPLICADOS)
        assertEquals(
            listOf(
                FaseVerificacion.FICHA,
                FaseVerificacion.SIN_DUPLICADOS,
                FaseVerificacion.CATEGORIA,
                FaseVerificacion.GUARDANDO
            ),
            filas.map { it.fase }
        )
    }

    // ── Resultado de un intento fallido (sin huecos) ────────────────

    @Test
    fun `sin actividad fallida no hay resultado`() {
        assertTrue(filasResultado(emptyList(), null).isEmpty())
    }

    @Test
    fun `el paso que falló se marca fallido y el resto queda claro`() {
        val filas = filasResultado(
            fasesCompletadas = listOf(FaseVerificacion.FICHA),
            faseFallida = FaseVerificacion.SIN_DUPLICADOS
        )
        assertEquals(EstadoFilaVerificacion.COMPLETADA, filas[0].estado)
        assertEquals(EstadoFilaVerificacion.FALLIDA, filas[1].estado)
        assertEquals(EstadoFilaVerificacion.PENDIENTE, filas[2].estado)
        assertEquals(EstadoFilaVerificacion.PENDIENTE, filas[3].estado)
    }

    @Test
    fun `una falla nunca marca pasos como logrados`() {
        val filas = filasResultado(
            fasesCompletadas = emptyList(),
            faseFallida = FaseVerificacion.FICHA
        )
        assertEquals(EstadoFilaVerificacion.FALLIDA, filas[0].estado)
        assertTrue(filas.drop(1).all { it.estado == EstadoFilaVerificacion.PENDIENTE })
    }
}
