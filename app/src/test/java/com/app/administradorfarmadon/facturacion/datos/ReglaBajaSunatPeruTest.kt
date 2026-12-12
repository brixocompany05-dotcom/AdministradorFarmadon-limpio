package com.app.administradorfarmadon.facturacion.datos

import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ReglaBajaSunatPeruTest {

    private val zonaLima: TimeZone = TimeZone.getTimeZone("America/Lima")

    private fun limaMs(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance(zonaLima).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `documento no aceptado aun en SUNAT siempre permite baja local`() {
        val emision = limaMs(2026, Calendar.NOVEMBER, 1, 10, 0)
        val evaluacion = ReglaBajaSunatPeru.evaluarAnulacionBaja(
            estadoEnvio = FacturacionDocumento.ESTADO_PENDIENTE,
            documentIdProveedor = "",
            fechaEmisionMs = emision,
            ahoraMs = limaMs(2026, Calendar.NOVEMBER, 25, 10, 0),
            zona = zonaLima
        )

        assertTrue(evaluacion.bajaPermitida)
        assertFalse(evaluacion.emitidoEnSunat)
    }

    @Test
    fun `comprobante emitido el dia 7 calendario sigue permitiendo baja`() {
        val emision = limaMs(2026, Calendar.NOVEMBER, 10, 23, 50)
        val dia7 = limaMs(2026, Calendar.NOVEMBER, 17, 23, 59)

        val evaluacion = ReglaBajaSunatPeru.evaluarAnulacionBaja(
            estadoEnvio = FacturacionDocumento.ESTADO_ACEPTADO,
            documentIdProveedor = "apisunat-doc-1",
            fechaEmisionMs = emision,
            ahoraMs = dia7,
            zona = zonaLima
        )

        assertEquals(7L, evaluacion.diasTranscurridos)
        assertTrue(evaluacion.bajaPermitida)
    }

    @Test
    fun `comprobante al dia 8 calendario bloquea baja y exige Nota de Credito`() {
        val emision = limaMs(2026, Calendar.NOVEMBER, 10, 23, 55)
        val dia8 = limaMs(2026, Calendar.NOVEMBER, 18, 0, 5)

        val evaluacion = ReglaBajaSunatPeru.evaluarAnulacionBaja(
            estadoEnvio = FacturacionDocumento.ESTADO_ACEPTADO,
            documentIdProveedor = "apisunat-doc-2",
            fechaEmisionMs = emision,
            ahoraMs = dia8,
            zona = zonaLima
        )

        assertEquals(8L, evaluacion.diasTranscurridos)
        assertFalse(evaluacion.bajaPermitida)
        assertTrue(evaluacion.emitidoEnSunat)
        assertTrue(evaluacion.mensajeBloqueo.orEmpty().contains("Nota de Crédito"))
    }
}
