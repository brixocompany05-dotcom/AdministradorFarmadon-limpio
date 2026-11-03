package com.app.administradorfarmadon.configuracion.plan.datos

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * Filtro del historial por mes: se compara desde el milisegundo real, no
 * partiendo el texto bonito de la fecha (que no trae barras y dejaba el
 * historial siempre vacío).
 */
class PlanFacturacionMapperTest {

    private fun ms(dia: Int, mesBase0: Int, ano: Int): Long {
        val cal = Calendar.getInstance()
        cal.set(ano, mesBase0, dia, 12, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    @Test
    fun enMesPeriodo_movimientoDelMes_coincide() {
        assertTrue(PlanFacturacionMapper.enMesPeriodo(ms(16, Calendar.OCTOBER, 2026), Calendar.OCTOBER, 2026))
    }

    @Test
    fun enMesPeriodo_otroMes_noCoincide() {
        assertFalse(PlanFacturacionMapper.enMesPeriodo(ms(16, Calendar.OCTOBER, 2026), Calendar.SEPTEMBER, 2026))
    }

    @Test
    fun enMesPeriodo_otroAno_noCoincide() {
        assertFalse(PlanFacturacionMapper.enMesPeriodo(ms(16, Calendar.OCTOBER, 2026), Calendar.OCTOBER, 2025))
    }

    @Test
    fun enMesPeriodo_sinFecha_noCoincide() {
        assertFalse(PlanFacturacionMapper.enMesPeriodo(0L, Calendar.OCTOBER, 2026))
    }
}
