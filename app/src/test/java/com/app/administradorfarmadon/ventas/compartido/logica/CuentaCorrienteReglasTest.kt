package com.app.administradorfarmadon.ventas.compartido.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorriente
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CuentaCorrienteReglasTest {

    private fun cuenta(
        permite: Boolean = true,
        limite: Long = 30_000L,
        saldo: Long = 0L
    ) = CuentaCorriente(
        clienteId = "cta_12345678",
        numeroDocumento = "12345678",
        nombreCliente = "Cliente Prueba",
        permiteFiado = permite,
        limiteCentimos = limite,
        plazoDias = 15,
        saldoCentimos = saldo
    )

    @Test
    fun `ctaId usa solo digitos del documento`() {
        assertEquals("cta_12345678", CuentaCorrienteReglas.ctaIdPorDocumento("1234-5678"))
        assertEquals("cta_20123456789", CuentaCorrienteReglas.ctaIdPorDocumento(" 20123456789 "))
    }

    @Test
    fun `conversion monto a centimos redondea al centimo`() {
        assertEquals(1230L, CuentaCorrienteReglas.centimosDesdeMonto(12.30))
        assertEquals(1L, CuentaCorrienteReglas.centimosDesdeMonto(0.01))
        assertEquals(0L, CuentaCorrienteReglas.centimosDesdeMonto(-5.0))
    }

    @Test
    fun `sin permiso no se fia aunque haya cupo`() {
        assertFalse(CuentaCorrienteReglas.puedeFiar(cuenta(permite = false), 1_000L))
    }

    @Test
    fun `con cupo exacto se fia y un centimo mas ya no`() {
        val c = cuenta(limite = 30_000L, saldo = 12_000L)
        assertTrue(CuentaCorrienteReglas.puedeFiar(c, 18_000L))
        assertFalse(CuentaCorrienteReglas.puedeFiar(c, 18_001L))
    }

    @Test
    fun `limite cero significa sin tope`() {
        val c = cuenta(limite = 0L, saldo = 999_999_999L)
        assertTrue(CuentaCorrienteReglas.puedeFiar(c, 50_000L))
        assertEquals(Long.MAX_VALUE, CuentaCorrienteReglas.disponibleTrasCargo(c, 50_000L))
    }

    @Test
    fun `saldos tras cargo y abono nunca bajan de cero`() {
        val c = cuenta(saldo = 5_000L)
        assertEquals(8_500L, CuentaCorrienteReglas.saldoTrasCargo(c, 3_500L))
        assertEquals(0L, CuentaCorrienteReglas.saldoTrasAbono(c, 9_999L))
    }

    @Test
    fun `vencimiento suma plazo en dias desde el cargo`() {
        val desde = 1_700_000_000_000L
        assertEquals(desde + 15L * 86_400_000L, CuentaCorrienteReglas.vencimientoDesde(desde, 15))
        assertEquals(desde + 86_400_000L, CuentaCorrienteReglas.vencimientoDesde(desde, 0))
    }

    @Test
    fun `vencida solo si hay deuda y el vencimiento ya paso`() {
        val ahora = 1_700_000_000_000L
        val conDeudaVencida = cuenta(saldo = 5_000L).copy(proximoVencimientoMs = ahora - 1L)
        val conDeudaAlDia = cuenta(saldo = 5_000L).copy(proximoVencimientoMs = ahora + 86_400_000L)
        val sinDeudaVencida = cuenta(saldo = 0L).copy(proximoVencimientoMs = ahora - 86_400_000L)
        assertTrue(CuentaCorrienteReglas.estaVencida(conDeudaVencida, ahora))
        assertFalse(CuentaCorrienteReglas.estaVencida(conDeudaAlDia, ahora))
        assertFalse(CuentaCorrienteReglas.estaVencida(sinDeudaVencida, ahora))
    }

    @Test
    fun `sin documento de cuenta rigen los defectos de la sede`() {
        val ef = CuentaCorrienteReglas.efectiva(
            cuenta = null,
            limiteDefectoCentimos = 30_000L,
            plazoDiasDefecto = 15,
            nombreCliente = "Cliente Prueba",
            numeroDocumento = "12345678"
        )
        assertTrue(ef.permiteFiado)
        assertEquals(30_000L, ef.limiteCentimos)
        assertEquals("cta_12345678", ef.clienteId)
    }

    @Test
    fun `con documento de cuenta manda lo configurado para ese cliente`() {
        val doc = cuenta(permite = false, limite = 10_000L, saldo = 2_000L)
        val ef = CuentaCorrienteReglas.efectiva(
            cuenta = doc,
            limiteDefectoCentimos = 30_000L,
            plazoDiasDefecto = 15,
            nombreCliente = "Otro Nombre",
            numeroDocumento = "87654321"
        )
        assertFalse(ef.permiteFiado)
        assertEquals(10_000L, ef.limiteCentimos)
        assertEquals(2_000L, ef.saldoCentimos)
    }
}
