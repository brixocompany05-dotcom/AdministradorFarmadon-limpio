package com.app.administradorfarmadon.inventario.ajustesinventario.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regla única del ajuste por conteo (R25).
 *
 * Protege la decisión que antes se hacía de memoria: si el estante tiene menos
 * que el sistema se descuenta, si tiene más se ingresa y si coincide no se
 * escribe nada. Un conteo inválido jamás se convierte en un ajuste de cero.
 */
class AjusteConteoReglaTest {

    @Test
    fun sistema12YEstante11_esUnFaltanteQueDescuenta() {
        val d = AjusteConteoRegla.diferencia(11.0, 12.0)!!

        assertEquals(-1.0, d.diferencia, 0.0001)
        assertEquals(1.0, d.faltante, 0.0001)
        assertEquals(0.0, d.sobrante, 0.0001)
        assertEquals(AccionAjusteConteo.DESCONTAR, d.accion)
    }

    @Test
    fun loContadoIgualAlSistema_cuadraSinEscribirNada() {
        val d = AjusteConteoRegla.diferencia(12.0, 12.0)!!

        assertTrue(d.cuadra)
        assertEquals(0.0, d.diferencia, 0.0001)
        assertEquals(AccionAjusteConteo.CUADRA, d.accion)
    }

    @Test
    fun hayMasEnElEstante_esUnSobranteQueIngresa() {
        val d = AjusteConteoRegla.diferencia(14.0, 12.0)!!

        assertEquals(2.0, d.sobrante, 0.0001)
        assertEquals(AccionAjusteConteo.INGRESAR, d.accion)
    }

    @Test
    fun sinConteoValido_noHayDecision() {
        assertNull(AjusteConteoRegla.diferencia(null, 12.0))
        assertNull(AjusteConteoRegla.diferencia(-1.0, 12.0))
        assertNull(AjusteConteoRegla.diferencia(Double.NaN, 12.0))
    }

    @Test
    fun unaMilesimaNoInventaAjustes() {
        val d = AjusteConteoRegla.diferencia(12.00005, 12.0)!!

        assertEquals(AccionAjusteConteo.CUADRA, d.accion)
    }

    @Test
    fun sistemaNegativoSeTrataComoCero() {
        val d = AjusteConteoRegla.diferencia(3.0, -5.0)!!

        assertEquals(0.0, d.sistema, 0.0001)
        assertEquals(3.0, d.sobrante, 0.0001)
        assertEquals(AccionAjusteConteo.INGRESAR, d.accion)
    }
}
