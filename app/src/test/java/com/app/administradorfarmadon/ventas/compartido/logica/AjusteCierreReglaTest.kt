package com.app.administradorfarmadon.ventas.compartido.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * El ajuste de cierre es acto del cierre, no del mostrador: se permite con
 * turno vigente O vencido (solo en Cierre de Caja, del propio cajero).
 * El movimiento manual clásico sigue bloqueado con turno vencido.
 */
class AjusteCierreReglaTest {

    private fun haceDias(n: Int): Long {
        val cal = Calendar.getInstance(zonaLima())
        cal.add(Calendar.DAY_OF_YEAR, -n)
        return cal.timeInMillis
    }

    private fun caja(estado: String, aperturaMs: Long, cajeroId: String = "cajero_A"): EstadoCaja =
        EstadoCaja(
            estado = estado,
            sesionId = "sesion_x",
            aperturaMs = aperturaMs,
            cajeroId = cajeroId,
            abiertoPorId = cajeroId,
            abiertoPorNombre = "Cajero A"
        )

    private fun validarAjuste(estado: EstadoCaja, cajero: String) =
        ReglaBloqueoTurnoCaja.validarOperacionMutante(
            estado, "registrar ajustes de cierre", cajero, permiteVencido = true
        )

    private fun validarMovimiento(estado: EstadoCaja, cajero: String) =
        ReglaBloqueoTurnoCaja.validarOperacionMutante(
            estado, "registrar ingresos o retiros de caja", cajero
        )

    @Test
    fun `ajuste permitido con turno vigente`() {
        val estado = caja(CajaSesion.ESTADO_ABIERTA, System.currentTimeMillis())
        assertTrue(validarAjuste(estado, "cajero_A").isSuccess)
    }

    @Test
    fun `ajuste permitido con turno vencido para declarar lo olvidado`() {
        val estado = caja(CajaSesion.ESTADO_ABIERTA, haceDias(2))
        assertTrue(validarAjuste(estado, "cajero_A").isSuccess)
        // ...pero el movimiento manual clásico sigue bloqueado ahí mismo.
        assertTrue(validarMovimiento(estado, "cajero_A").isFailure)
    }

    @Test
    fun `ajuste bloqueado con caja cerrada`() {
        val estado = caja(CajaSesion.ESTADO_CERRADA, 0L)
        assertTrue(validarAjuste(estado, "cajero_A").isFailure)
    }

    @Test
    fun `ajuste bloqueado en caja de otro cajero`() {
        val estado = caja(CajaSesion.ESTADO_ABIERTA, System.currentTimeMillis(), cajeroId = "cajero_B")
        val res = validarAjuste(estado, "cajero_A")
        assertTrue(res.isFailure)
        assertTrue(res.exceptionOrNull()?.message?.contains("AISLAMIENTO") == true)
    }
}
