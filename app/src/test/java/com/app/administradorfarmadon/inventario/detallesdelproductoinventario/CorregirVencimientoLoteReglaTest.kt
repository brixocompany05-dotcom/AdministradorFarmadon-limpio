package com.app.administradorfarmadon.inventario.detallesdelproductoinventario

import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class CorregirVencimientoLoteReglaTest {

    private fun validarTope60Meses(nuevoVencimiento: String, hoyMs: Long = System.currentTimeMillis()): Boolean {
        val vtoNorm = FechaVencimientoHelper.normalizar(nuevoVencimiento) ?: return false
        val parts = vtoNorm.split("/")
        if (parts.size != 2) return false
        val mes = parts[0].toIntOrNull() ?: return false
        val anio = parts[1].toIntOrNull() ?: return false
        val hoyYM = YearMonth.from(Instant.ofEpochMilli(hoyMs).atZone(ZoneId.systemDefault()))
        val targetYM = YearMonth.of(anio, mes)
        val mesesFuturo = ChronoUnit.MONTHS.between(hoyYM, targetYM)
        return mesesFuturo <= 60
    }

    @Test
    fun `fechaMenorOIgual60Meses_esValida`() {
        // Asumimos un instante donde hoy es 05/2026
        val hoyMs = LocalDate.of(2026, 5, 15).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

        assertTrue(validarTope60Meses("05/2028", hoyMs))
        assertTrue(validarTope60Meses("05/2031", hoyMs)) // exactamente 60 meses
    }

    @Test
    fun `fechaMayor60Meses_fallaValidacion`() {
        val hoyMs = LocalDate.of(2026, 5, 15).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

        assertFalse("61 meses supera el tope de 60 meses", validarTope60Meses("06/2031", hoyMs))
        assertFalse("2035 supera el tope", validarTope60Meses("01/2035", hoyMs))
    }

    @Test
    fun `avisoVendible_detectaTransicionAVendible`() {
        val vencActualPrevio = "01/2020" // vencido
        val vencNuevoNorm = "05/2028" // vendible

        val diasPrev = FechaVencimientoHelper.diasHastaVencer(vencActualPrevio)
        val diasNuevos = FechaVencimientoHelper.diasHastaVencer(vencNuevoNorm) ?: 0

        val generaAviso = (diasPrev == null || diasPrev <= 0) && diasNuevos > 0
        assertTrue("Devolver a vendible genera aviso explícito", generaAviso)
    }
}
