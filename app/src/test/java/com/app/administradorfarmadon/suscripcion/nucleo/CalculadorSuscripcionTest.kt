package com.app.administradorfarmadon.suscripcion.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

class CalculadorSuscripcionTest {

    private val timeZoneLima = TimeZone.getTimeZone("America/Lima")

    @Test
    fun parsearFecha_conFormatoYyyyMmDd_usaZonaHorariaLima() {
        val date = CalculadorSuscripcion.parsearFecha("2026-10-05")
        assertNotNull(date)

        val cal = Calendar.getInstance(timeZoneLima).apply { time = date!! }
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.OCTOBER, cal.get(Calendar.MONTH))
        assertEquals(5, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, cal.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    fun parsearFecha_conFormatoIsoUtc_seParseaCorrectamente() {
        val date = CalculadorSuscripcion.parsearFecha("2026-10-05T15:30:00.000Z")
        assertNotNull(date)

        val calUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { time = date!! }
        assertEquals(15, calUtc.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, calUtc.get(Calendar.MINUTE))
    }

    @Test
    fun parsearFecha_nulosYVacios_retornanNull() {
        assertNull(CalculadorSuscripcion.parsearFecha(null))
        assertNull(CalculadorSuscripcion.parsearFecha(""))
        assertNull(CalculadorSuscripcion.parsearFecha("   "))
    }

    @Test
    fun calcular_planPagadoVigente_calculaDiasRestantesCorrectos() {
        val cal = Calendar.getInstance(timeZoneLima)
        cal.set(2026, Calendar.OCTOBER, 1, 0, 0, 0)
        val inicio = cal.time

        cal.set(2026, Calendar.OCTOBER, 10, 0, 0, 0)
        val fin = cal.time

        // Supongamos que ahora es 5 de octubre a las 00:00:00 (quedan 5 días)
        cal.set(2026, Calendar.OCTOBER, 5, 0, 0, 0)
        val ahoraMs = cal.timeInMillis

        val resultado = CalculadorSuscripcion.calcular(
            fechaInicio = inicio,
            fechaFin = fin,
            fechaFinOriginal = null,
            esPrueba = false,
            diasPruebaContratados = 0,
            periodo = "mensual",
            beneficioTipo = "",
            beneficioValor = 0,
            ahoraMs = ahoraMs
        )

        assertEquals("por_vencer", resultado.estado)
        assertEquals(5, resultado.diasRestantes)
        assertFalse(resultado.esPrueba)
        assertFalse(resultado.esCortesia)
    }

    @Test
    fun calcular_planVencido_retornaEstadoVencidaYDiasCero() {
        val cal = Calendar.getInstance(timeZoneLima)
        cal.set(2026, Calendar.OCTOBER, 1, 0, 0, 0)
        val inicio = cal.time

        cal.set(2026, Calendar.OCTOBER, 4, 0, 0, 0)
        val fin = cal.time

        // Ahora es 5 de octubre (vencido ayer)
        cal.set(2026, Calendar.OCTOBER, 5, 0, 0, 0)
        val ahoraMs = cal.timeInMillis

        val resultado = CalculadorSuscripcion.calcular(
            fechaInicio = inicio,
            fechaFin = fin,
            fechaFinOriginal = null,
            esPrueba = false,
            diasPruebaContratados = 0,
            periodo = "mensual",
            beneficioTipo = "",
            beneficioValor = 0,
            ahoraMs = ahoraMs
        )

        assertEquals("vencida", resultado.estado)
        assertEquals(0, resultado.diasRestantes)
    }

    @Test
    fun calcular_sinFechas_retornaSinSuscripcion() {
        val resultado = CalculadorSuscripcion.calcular(
            fechaInicio = null,
            fechaFin = null,
            fechaFinOriginal = null,
            esPrueba = false,
            diasPruebaContratados = 0,
            periodo = "mensual",
            beneficioTipo = "",
            beneficioValor = 0,
            ahoraMs = System.currentTimeMillis()
        )

        assertEquals("sin_suscripcion", resultado.estado)
        assertEquals(0, resultado.diasRestantes)
    }

    // ── Ventana de aviso preventivo: bordes del predicado ──

    @Test
    fun avisoPreventivo_faltanMasDe7Dias_noAvisa() {
        val ahora = 1_000_000_000_000L
        val fin = ahora + 8L * 24 * 60 * 60 * 1000
        assertFalse(CalculadorSuscripcion.enVentanaAvisoPreventivo(fin, ahora))
    }

    @Test
    fun avisoPreventivo_faltanExactamente7Dias_avisa() {
        val ahora = 1_000_000_000_000L
        val fin = ahora + 7L * 24 * 60 * 60 * 1000
        assertTrue(CalculadorSuscripcion.enVentanaAvisoPreventivo(fin, ahora))
    }

    @Test
    fun avisoPreventivo_ultimoDiaCon23Horas_avisa() {
        // Antes esto daba diasRestantes = 0 y el aviso desaparecía el día final.
        val ahora = 1_000_000_000_000L
        val fin = ahora + 23L * 60 * 60 * 1000
        assertTrue(CalculadorSuscripcion.enVentanaAvisoPreventivo(fin, ahora))
    }

    @Test
    fun avisoPreventivo_ultimoSegundo_avisa() {
        val ahora = 1_000_000_000_000L
        assertTrue(CalculadorSuscripcion.enVentanaAvisoPreventivo(ahora + 1_000L, ahora))
    }

    @Test
    fun avisoPreventivo_vencidoOEnElInstanteExacto_noAvisa() {
        val ahora = 1_000_000_000_000L
        assertFalse(CalculadorSuscripcion.enVentanaAvisoPreventivo(ahora, ahora))
        assertFalse(CalculadorSuscripcion.enVentanaAvisoPreventivo(ahora - 1L, ahora))
    }

    @Test
    fun avisoPreventivo_fechaCero_noAvisa() {
        // Un contrato sin fecha legible no puede generar un aviso: 0 no está en el futuro.
        assertFalse(CalculadorSuscripcion.enVentanaAvisoPreventivo(0L, 1_000_000_000_000L))
    }

    // ── Ventana de pago: bordes del predicado que decide si BRIXO acepta el comprobante ──

    @Test
    fun ventanaPago_faltan7DiasExactos_acepta() {
        val ahora = 1_000_000_000_000L
        val fin = ahora + 7L * 24 * 60 * 60 * 1000
        assertTrue(CalculadorSuscripcion.enVentanaPago(fin, ahora))
    }

    @Test
    fun ventanaPago_faltanMasDe7Dias_noAcepta() {
        val ahora = 1_000_000_000_000L
        val fin = ahora + 8L * 24 * 60 * 60 * 1000
        assertFalse(CalculadorSuscripcion.enVentanaPago(fin, ahora))
    }

    @Test
    fun ventanaPago_unMilisegundoAntesDeLos8Dias_acepta() {
        val ahora = 1_000_000_000_000L
        val fin = ahora + 8L * 24 * 60 * 60 * 1000 - 1L
        assertTrue(CalculadorSuscripcion.enVentanaPago(fin, ahora))
    }

    @Test
    fun ventanaPago_faltan5Dias_acepta() {
        val ahora = 1_000_000_000_000L
        val fin = ahora + 5L * 24 * 60 * 60 * 1000
        assertTrue(CalculadorSuscripcion.enVentanaPago(fin, ahora))
    }

    @Test
    fun ventanaPago_ultimaHora_acepta() {
        val ahora = 1_000_000_000_000L
        assertTrue(CalculadorSuscripcion.enVentanaPago(ahora + 60L * 60 * 1000, ahora))
    }

    @Test
    fun ventanaPago_enElInstanteDeVencimiento_acepta() {
        val ahora = 1_000_000_000_000L
        assertTrue(CalculadorSuscripcion.enVentanaPago(ahora, ahora))
    }

    @Test
    fun ventanaPago_yaVencida_acepta() {
        // Un contrato vencido siempre puede reportar su pago para reactivar el servicio.
        val ahora = 1_000_000_000_000L
        assertTrue(CalculadorSuscripcion.enVentanaPago(ahora - 30L * 24 * 60 * 60 * 1000, ahora))
    }

    @Test
    fun ventanaPago_fechaCero_noAcepta() {
        // Sin fecha legible no hay ventana que ofrecer: no se inventa una.
        assertFalse(CalculadorSuscripcion.enVentanaPago(0L, 1_000_000_000_000L))
    }

    // ── Espera hasta la ventana: el reloj que reevalúa con la tablet abierta ──

    @Test
    fun msParaInicioVentana_faltan10Dias_devuelve3DiasEnMs() {
        val ahora = 1_000_000_000_000L
        val fin = ahora + 10L * 24 * 60 * 60 * 1000
        assertEquals(
            3L * 24 * 60 * 60 * 1000,
            CalculadorSuscripcion.msParaInicioVentana(fin, ahora)
        )
    }

    @Test
    fun msParaInicioVentana_yEnVentana_devuelveMenosUno() {
        val ahora = 1_000_000_000_000L
        val fin = ahora + 5L * 24 * 60 * 60 * 1000
        assertEquals(-1L, CalculadorSuscripcion.msParaInicioVentana(fin, ahora))
    }

    @Test
    fun msParaInicioVentana_vencidaOSinFecha_devuelveMenosUno() {
        val ahora = 1_000_000_000_000L
        assertEquals(-1L, CalculadorSuscripcion.msParaInicioVentana(ahora - 1L, ahora))
        assertEquals(-1L, CalculadorSuscripcion.msParaInicioVentana(0L, ahora))
    }

    // ── Bordes R20: 1 unidad / 1 ms que voltea el predicado ──

    @Test
    fun calcular_bordeExactoFinIgualAhora_noVence() {
        val inicio = Date(1_000_000_000_000L)
        val fin = Date(1_000_000_100_000L)
        val ahoraMs = 1_000_000_100_000L // exactamente fin

        val res = CalculadorSuscripcion.calcular(
            fechaInicio = inicio,
            fechaFin = fin,
            fechaFinOriginal = null,
            esPrueba = false,
            diasPruebaContratados = 0,
            periodo = "mensual",
            beneficioTipo = "",
            beneficioValor = 0,
            ahoraMs = ahoraMs
        )
        // En el instante exacto ahoraMs <= finMs sigue activo
        assertEquals("por_vencer", res.estado)
    }

    @Test
    fun calcular_bordeMasUnMilisegundo_vence() {
        val inicio = Date(1_000_000_000_000L)
        val fin = Date(1_000_000_100_000L)
        val ahoraMs = 1_000_000_100_001L // fin + 1 ms

        val res = CalculadorSuscripcion.calcular(
            fechaInicio = inicio,
            fechaFin = fin,
            fechaFinOriginal = null,
            esPrueba = false,
            diasPruebaContratados = 0,
            periodo = "mensual",
            beneficioTipo = "",
            beneficioValor = 0,
            ahoraMs = ahoraMs
        )
        assertEquals("vencida", res.estado)
    }

    @Test
    fun parsearFecha_umbral100MilMillones_diferenciaSegundosDeMilisegundos() {
        // Número en segundos (ej. 1_700_000_000L): <= 100_000_000_000L se interpreta como segundos y multiplica * 1000
        val segNum = 1_700_000_000L
        val fechaDesdeSeg = CalculadorSuscripcion.parsearFecha(segNum)
        assertNotNull(fechaDesdeSeg)
        assertEquals(1_700_000_000_000L, fechaDesdeSeg!!.time)

        // Número en milisegundos (> 100_000_000_000L): se toma directamente
        val msNum = 1_700_000_000_000L
        val fechaDesdeMs = CalculadorSuscripcion.parsearFecha(msNum)
        assertNotNull(fechaDesdeMs)
        assertEquals(1_700_000_000_000L, fechaDesdeMs!!.time)
    }

    @Test
    fun parsearFecha_tiposNoSoportadosYValoresCero_retornanNull() {
        assertNull(CalculadorSuscripcion.parsearFecha(0L))
        assertNull(CalculadorSuscripcion.parsearFecha(-500L))
        assertNull(CalculadorSuscripcion.parsearFecha(mapOf("dia" to 1)))
        assertNull(CalculadorSuscripcion.parsearFecha("texto_invalido"))
    }
}
