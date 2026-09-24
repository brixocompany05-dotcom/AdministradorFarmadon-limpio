package com.app.administradorfarmadon.ventas.compartido.modelo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.app.administradorfarmadon.ventas.compartido.logica.CatalogoMotivosCaja
import com.app.administradorfarmadon.ventas.compartido.logica.campoContable
import com.app.administradorfarmadon.ventas.compartido.logica.descripcionTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.logica.diaLimaDeFechaUtc
import com.app.administradorfarmadon.ventas.compartido.logica.esDeJornadaAnterior
import com.app.administradorfarmadon.ventas.compartido.logica.esTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.logica.inicioDiaLima
import com.app.administradorfarmadon.ventas.compartido.logica.montoFirmado
import java.util.Calendar
import java.util.TimeZone

/**
 * COHERENCIA DE NEGOCIO REAL: el día que el dueño describió, ejecutado.
 *
 * Apertura S/ 100 · Ventas efectivo S/ 850 · Ingreso S/ 20 · Egreso S/ 50
 * → Efectivo esperado S/ 920. El cajero cuenta S/ 915 → faltan S/ 5 →
 * declara ajuste de cierre (gasto olvidado) → cuadra en S/ 0.00.
 *
 * Cada número sale de las funciones reales que usan la pantalla, el
 * repositorio y los reportes. Si alguna fórmula se bifurca, esto se rompe.
 */
class CoherenciaDiaRealTest {

    private val fondo = 100.0
    private val ventasEfectivo = 850.0
    private val ingreso = 20.0
    private val egreso = 50.0

    private fun punteroVivo(ingresos: Double = ingreso, retiros: Double = egreso): EstadoCaja =
        EstadoCaja(
            estado = CajaSesion.ESTADO_ABIERTA,
            sesionId = "sesion_dia",
            fondoInicial = fondo,
            aperturaMs = System.currentTimeMillis(),
            abiertoPorNombre = "Cajera",
            abiertoPorId = "cajera_1",
            cajeroId = "cajera_1",
            ventasPorMetodo = mapOf("EFECTIVO" to ventasEfectivo),
            ingresos = ingresos,
            retiros = retiros
        )

    @Test
    fun `esperado es 920 con la unica formula`() {
        // La misma fórmula que EstadoCaja, CajaRepository y reportes.
        assertEquals(920.0, punteroVivo().efectivoEsperado, 0.0)
    }

    @Test
    fun `cada movimiento mueve su campo y su signo`() {
        val ing = MovimientoCaja(tipo = MovimientoCaja.TIPO_INGRESO)
        val egr = MovimientoCaja(tipo = MovimientoCaja.TIPO_RETIRO)
        val ajuSuma = MovimientoCaja(
            tipo = MovimientoCaja.TIPO_AJUSTE_CIERRE,
            direccion = MovimientoCaja.AJUSTE_SUMA
        )
        val ajuResta = MovimientoCaja(
            tipo = MovimientoCaja.TIPO_AJUSTE_CIERRE,
            direccion = MovimientoCaja.AJUSTE_RESTA
        )
        // Campos del puntero: ingresos = 20, retiros = 50.
        assertEquals("ingresos", ing.campoContable())
        assertEquals("retiros", egr.campoContable())
        assertEquals("ingresos", ajuSuma.campoContable())
        assertEquals("retiros", ajuResta.campoContable())
        // Signos guardados: salidas en negativo.
        assertEquals(20.0, ing.montoFirmado(20.0), 0.0)
        assertEquals(-50.0, egr.montoFirmado(50.0), 0.0)
        assertEquals(-5.0, ajuResta.montoFirmado(5.0), 0.0)
    }

    @Test
    fun `contado 915 deja faltante 5 y el ajuste lo cuadra`() {
        val esperado = punteroVivo().efectivoEsperado
        assertEquals(920.0, esperado, 0.0)

        val contado = 915.0
        val diferencia = Math.round((contado - esperado) * 100.0) / 100.0
        assertEquals(-5.0, diferencia, 0.0)

        // El cajero declara el gasto olvidado: retiros 50 → 55, esperado 915.
        val trasAjuste = punteroVivo(retiros = egreso + 5.0)
        assertEquals(915.0, trasAjuste.efectivoEsperado, 0.0)
        val diferenciaFinal = Math.round((contado - trasAjuste.efectivoEsperado) * 100.0) / 100.0
        assertEquals(0.0, diferenciaFinal, 0.0)
    }

    @Test
    fun `motivos del dia existen en catalogo`() {
        assertTrue(
            CatalogoMotivosCaja.esMotivoValido(
                MovimientoCaja.TIPO_INGRESO, "Aporte de caja del encargado"
            )
        )
        assertTrue(
            CatalogoMotivosCaja.esMotivoValido(
                MovimientoCaja.TIPO_RETIRO, "Pago a proveedor"
            )
        )
        assertTrue(
            CatalogoMotivosCaja.esMotivoValido(
                MovimientoCaja.TIPO_AJUSTE_CIERRE, "Gasto olvidado"
            )
        )
    }

    @Test
    fun `turno en curso se sintetiza vivo y lo no declarado queda sin afirmar`() {
        val viva = CajaSesion.sintetizarTurnoEnCurso(punteroVivo())
        assertNotNull(viva)
        assertEquals(CajaSesion.ESTADO_ABIERTA, viva!!.estado)
        assertEquals(850.0, viva.totalVentas, 0.0)
        assertEquals(20.0, viva.ingresos, 0.0)
        assertEquals(50.0, viva.retiros, 0.0)
        assertEquals(920.0, viva.efectivoEsperado, 0.0)
        // Lo no declarado viaja en cero para que la UI lo pinte
        // "En curso"/"—" y jamás como un cero afirmado.
        assertEquals(0.0, viva.efectivoContado, 0.0)
        assertEquals(0.0, viva.diferenciaEfectivo, 0.0)
    }

    @Test
    fun `caja cerrada no sintetiza turno en curso`() {
        val cerrada = EstadoCaja(estado = CajaSesion.ESTADO_CERRADA)
        assertNull(CajaSesion.sintetizarTurnoEnCurso(cerrada))
    }

    @Test
    fun `jornada anterior marca pendiente y hoy no`() {        val tz = TimeZone.getTimeZone("America/Lima")
        val ayer = Calendar.getInstance(tz).apply { add(Calendar.DAY_OF_YEAR, -1) }.timeInMillis
        val turnoAyer = CajaSesion(
            id = "s1", estado = CajaSesion.ESTADO_ABIERTA, aperturaMs = ayer
        )
        val turnoHoy = CajaSesion(
            id = "s2", estado = CajaSesion.ESTADO_ABIERTA,
            aperturaMs = System.currentTimeMillis()
        )
        val turnoCerradoAyer = turnoAyer.copy(estado = CajaSesion.ESTADO_CERRADA)
        assertTrue(turnoAyer.esDeJornadaAnterior())
        assertFalse(turnoHoy.esDeJornadaAnterior())
        assertFalse(turnoCerradoAyer.esDeJornadaAnterior())
        // El mensaje humano acompaña al estado.
        val estadoAyer = punteroVivo().copy(aperturaMs = ayer)
        assertTrue(estadoAyer.esTurnoVencido)
        assertTrue(estadoAyer.descripcionTurnoVencido().startsWith("de ayer ("))
    }

    @Test
    fun `elegir 29 de agosto filtra el 29 y no el 28`() {
        // El DatePicker entrega medianoche UTC del día visto en pantalla.
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2026, Calendar.AUGUST, 29, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diaElegido = diaLimaDeFechaUtc(utc.timeInMillis)

        // El día elegido es el 29 en Lima, no el 28.
        val fmt = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.US).apply {
            timeZone = TimeZone.getTimeZone("America/Lima")
        }
        assertEquals("29/08/2026", fmt.format(java.util.Date(diaElegido)))

        // Turno abierto el 29 a las 8pm de Lima aparece; el del 28 no.
        fun aperturaLima(dia: Int, hora: Int): Long {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("America/Lima")).apply {
                clear()
                set(2026, Calendar.AUGUST, dia, hora, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }
        assertEquals(diaElegido, inicioDiaLima(aperturaLima(29, 20)))
        assertFalse(inicioDiaLima(aperturaLima(28, 10)) == diaElegido)
    }
}
