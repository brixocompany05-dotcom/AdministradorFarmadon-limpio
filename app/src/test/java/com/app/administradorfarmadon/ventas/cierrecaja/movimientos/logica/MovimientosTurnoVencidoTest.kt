package com.app.administradorfarmadon.ventas.cierrecaja.movimientos.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * El turno vencido pero aún abierto se declara: ingreso y egreso entran
 * para conciliar. La caja ya cerrada sigue bloqueada.
 */
class MovimientosTurnoVencidoTest {

    private val gestor = GestorMovimientosCaja()

    private fun ayer(): Long {
        val cal = Calendar.getInstance(com.app.administradorfarmadon.ventas.compartido.logica.zonaLima())
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return cal.timeInMillis
    }

    private fun cajaVencida() = EstadoCaja(
        estado = CajaSesion.ESTADO_ABIERTA,
        sesionId = "sesion_ayer",
        aperturaMs = ayer()
    )

    @Test
    fun `ingreso en turno vencido se puede declarar`() {
        val res = gestor.validarMovimientoManual(
            cajaVencida(), MovimientoCaja.TIPO_INGRESO, 20.0,
            "Sencillo y billetes para dar vuelto", ""
        )
        assertTrue(res.isSuccess)
    }

    @Test
    fun `egreso en turno vencido se puede declarar`() {
        val res = gestor.validarMovimientoManual(
            cajaVencida(), MovimientoCaja.TIPO_RETIRO, 20.0,
            "Pago a proveedor", ""
        )
        assertTrue(res.isSuccess)
    }

    @Test
    fun `ingreso en caja ya cerrada sigue bloqueado`() {
        val cerrada = EstadoCaja(estado = CajaSesion.ESTADO_CERRADA, aperturaMs = ayer())
        val res = gestor.validarMovimientoManual(
            cerrada, MovimientoCaja.TIPO_INGRESO, 20.0,
            "Sencillo y billetes para dar vuelto", ""
        )
        assertFalse(res.isSuccess)
    }
}
