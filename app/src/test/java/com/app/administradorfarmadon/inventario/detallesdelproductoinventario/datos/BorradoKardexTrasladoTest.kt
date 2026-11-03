package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Plan de traslado del historial durante el borrado (lote1, corrección 1).
 *
 * Regla que protege: si la confirmación final del borrado falla, nada se movió.
 * Hasta 200 movimientos viajan dentro de la confirmación; más que eso se traslada
 * después, en lotes atómicos. Si un lote falla, el mensaje dice los conteos exactos,
 * que nada se perdió y el siguiente paso.
 */
class BorradoKardexTrasladoTest {

    @Test
    fun `hasta 200 movimientos viajan dentro de la confirmacion`() {
        val plan = planificarTrasladoKardex(200)

        assertFalse(plan.trasladoDiferido)
        assertEquals(0, plan.totalLotesEscritura)
    }

    @Test
    fun `mas de 200 movimientos se trasladan despues en lotes`() {
        val plan = planificarTrasladoKardex(201)

        assertTrue(plan.trasladoDiferido)
        assertEquals(TAMANO_LOTE_TRASLADO_KARDEX, plan.tamanoLote)
        assertEquals(2, plan.totalLotesEscritura)
    }

    @Test
    fun `450 movimientos son 3 lotes`() {
        val plan = planificarTrasladoKardex(450)

        assertTrue(plan.trasladoDiferido)
        assertEquals(3, plan.totalLotesEscritura)
    }

    @Test
    fun `sin movimientos no hay traslado`() {
        val plan = planificarTrasladoKardex(0)

        assertFalse(plan.trasladoDiferido)
        assertEquals(0, plan.totalLotesEscritura)
    }

    @Test
    fun `traslado completo solo cuando llega al total`() {
        assertTrue(TrasladoKardexResultado(trasladados = 450, total = 450).completo)
        assertFalse(TrasladoKardexResultado(trasladados = 200, total = 450).completo)
    }

    @Test
    fun `mensaje a medias dice conteos que paso y siguiente paso`() {
        val mensaje = TrasladoKardexResultado(trasladados = 200, total = 450)
            .mensajeTrasladoIncompleto("UNAVAILABLE")

        assertTrue(mensaje.contains("200 de 450"))
        assertTrue(mensaje.contains("a medias"))
        assertTrue(mensaje.contains("sigue guardada"))
        assertTrue(mensaje.contains("reanudarse"))
        assertTrue(mensaje.contains("Nada se perdió"))
        assertTrue(mensaje.contains("UNAVAILABLE"))
        assertTrue(mensaje.contains("soporte"))
    }

    @Test
    fun `excepcion lleva mensaje honesto causa y conteos`() {
        val causa = RuntimeException("sin red")
        val error = TrasladoKardexIncompletoException(TrasladoKardexResultado(200, 450), causa)

        assertTrue(error.message!!.contains("200 de 450"))
        assertSame(causa, error.cause)
        assertEquals(200, error.resultado.trasladados)
        assertEquals(450, error.resultado.total)
    }
}
