package com.app.administradorfarmadon.suscripcion.nucleo

import org.junit.Assert.assertEquals
import org.junit.Test

class CalculadorCompensacionPausaTest {

    private val msPorDia = 1000L * 60 * 60 * 24

    @Test
    fun calcular_sinPausadoEn_retornaCeroDiasYFechaIntacta() {
        val fFinOriginal = 1_700_000_000_000L
        val res = CalculadorCompensacionPausa.calcular(
            pausadoEnMs = null,
            pausadoHastaMs = null,
            ahoraMs = 1_700_000_100_000L,
            fechaFinActualMs = fFinOriginal
        )
        assertEquals(0, res.diasCompensados)
        assertEquals(fFinOriginal, res.fechaFinEfectivaMs)
        assertEquals(0, res.diasPausaCompensadosTotal)
    }

    @Test
    fun calcular_pausaProgramada15Dias_calcula15DiasExactos() {
        val inicio = 1_000_000_000L
        val hasta = inicio + (15L * msPorDia)
        val fFin = inicio + (30L * msPorDia)

        val res = CalculadorCompensacionPausa.calcular(
            pausadoEnMs = inicio,
            pausadoHastaMs = hasta,
            ahoraMs = hasta, // Culmina exactamente el día 15
            fechaFinActualMs = fFin
        )
        assertEquals(15, res.diasCompensados)
        assertEquals(fFin + (15L * msPorDia), res.fechaFinEfectivaMs)
        assertEquals(15, res.diasPausaCompensadosTotal)
    }

    @Test
    fun calcular_pausaProgramadaExpiradaHaceDias_techoDeJusticiaCortaEnPausadoHasta() {
        val inicio = 1_000_000_000L
        val hasta = inicio + (10L * msPorDia)
        val ahora = hasta + (5L * msPorDia) // Pasaron 15 días en total, pero pactaron 10
        val fFin = inicio + (20L * msPorDia)

        val res = CalculadorCompensacionPausa.calcular(
            pausadoEnMs = inicio,
            pausadoHastaMs = hasta,
            ahoraMs = ahora,
            fechaFinActualMs = fFin
        )
        // Techo de justicia: solo compensa los 10 días programados
        assertEquals(10, res.diasCompensados)
        assertEquals(fFin + (10L * msPorDia), res.fechaFinEfectivaMs)
    }

    @Test
    fun calcular_conDiasCompensadosPrevios_acumulaAlHistorico() {
        val inicio = 1_000_000_000L
        val hasta = inicio + (7L * msPorDia)
        val fFin = inicio + (30L * msPorDia)

        val res = CalculadorCompensacionPausa.calcular(
            pausadoEnMs = inicio,
            pausadoHastaMs = hasta,
            ahoraMs = hasta,
            fechaFinActualMs = fFin,
            diasPausaCompensadosPrevios = 5 // ya tenía 5 días de una pausa anterior
        )
        assertEquals(7, res.diasCompensados)
        assertEquals(12, res.diasPausaCompensadosTotal)
        assertEquals(fFin + (7L * msPorDia), res.fechaFinEfectivaMs)
    }

    @Test
    fun calcular_casoUsuarioOctubre_pausaHastaEl6_abreEl8_consumeDiasDesdeEl6() {
        // Escenario del usuario:
        // Pausa del 1 al 6 de octubre (5 días de pausa acordados).
        // El cliente entra recién el 8 de octubre.
        // La pausa se debió quitar el 6: los días de servicio se consumen desde el 6, no desde el 8.
        val oct1 = 1_000_000_000L
        val oct6 = oct1 + (5L * msPorDia)
        val oct8 = oct1 + (7L * msPorDia)
        val vencimientoOriginal = oct1 + (20L * msPorDia) // Vencía el 21 de octubre

        val res = CalculadorCompensacionPausa.calcular(
            pausadoEnMs = oct1,
            pausadoHastaMs = oct6,
            ahoraMs = oct8, // Abre dos días después
            fechaFinActualMs = vencimientoOriginal,
            fechaFinOriginalMs = vencimientoOriginal
        )

        // Verificación 1: Techo de justicia limita a 5 días exactos (hasta el 6), NO a 7 días (hasta el 8)
        assertEquals(5, res.diasCompensados)
        assertEquals(5, res.diasPausaCompensadosTotal)

        // Verificación 2: El nuevo vencimiento es vencimientoOriginal + 5 días
        // Desde el 6 al 8 ya corrieron 2 días normales de consumo de servicio
        val nuevoVencimientoEsperado = vencimientoOriginal + (5L * msPorDia)
        assertEquals(nuevoVencimientoEsperado, res.fechaFinEfectivaMs)
        assertEquals(vencimientoOriginal, res.fechaFinOriginalFijadaMs)
    }

    @Test
    fun calcular_anclajeAFechaFinOriginal_evitaDerivaEnPausasSucesivas() {
        val fOriginal = 1_000_000_000L
        val fFinActualDerivada = fOriginal + (5L * msPorDia) // Ya tenía 5 días acumulados
        val inicioPausa2 = fOriginal + (10L * msPorDia)
        val finPausa2 = inicioPausa2 + (3L * msPorDia) // 3 días nuevos

        val res = CalculadorCompensacionPausa.calcular(
            pausadoEnMs = inicioPausa2,
            pausadoHastaMs = finPausa2,
            ahoraMs = finPausa2,
            fechaFinActualMs = fFinActualDerivada,
            fechaFinOriginalMs = fOriginal,
            diasPausaCompensadosPrevios = 5
        )

        assertEquals(3, res.diasCompensados)
        assertEquals(8, res.diasPausaCompensadosTotal)
        // Anclado a fOriginal + 8 días: cero deriva matemática
        assertEquals(fOriginal + (8L * msPorDia), res.fechaFinEfectivaMs)
        assertEquals(fOriginal, res.fechaFinOriginalFijadaMs)
    }
}
