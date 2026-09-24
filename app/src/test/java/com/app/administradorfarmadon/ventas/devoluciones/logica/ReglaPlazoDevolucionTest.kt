package com.app.administradorfarmadon.ventas.devoluciones.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class ReglaPlazoDevolucionTest {

    private val unDiaMs = TimeUnit.DAYS.toMillis(1L)
    private val ahora = 1726500000000L // Fecha fija de prueba

    @Test
    fun `sin limite - plazo cero siempre permite devolucion sin importar antiguedad`() {
        // Venta de hace 100 días
        val ventaAntigua = Venta(
            id = "v1",
            numeroCompleto = "B001-000010",
            fechaHoraMs = ahora - (100 * unDiaMs)
        )

        val eval = ReglaPlazoDevolucion.evaluar(ventaAntigua, plazoDias = 0, ahoraMs = ahora)
        assertTrue("Con plazo 0 debe estar dentro de plazo", eval.dentroDePlazo)
        assertNull("No debe haber mensaje de bloqueo", eval.mensajeBloqueo)
    }

    @Test
    fun `dentro de plazo - venta reciente dentro de los dias configurados`() {
        // Plazo 7 días, venta de hace 3 días
        val ventaReciente = Venta(
            id = "v2",
            numeroCompleto = "B001-000020",
            fechaHoraMs = ahora - (3 * unDiaMs)
        )

        val eval = ReglaPlazoDevolucion.evaluar(ventaReciente, plazoDias = 7, ahoraMs = ahora)
        assertTrue("Debe estar dentro de plazo", eval.dentroDePlazo)
        assertNull("No debe haber mensaje de bloqueo", eval.mensajeBloqueo)
    }

    @Test
    fun `dentro de plazo - borde exacto de dias configurados`() {
        // Plazo 7 días, venta de hace exactamente 7 días
        val ventaBorde = Venta(
            id = "v3",
            numeroCompleto = "B001-000030",
            fechaHoraMs = ahora - (7 * unDiaMs)
        )

        val eval = ReglaPlazoDevolucion.evaluar(ventaBorde, plazoDias = 7, ahoraMs = ahora)
        assertTrue("Borde exacto debe estar dentro de plazo", eval.dentroDePlazo)
        assertNull("No debe haber mensaje de bloqueo", eval.mensajeBloqueo)
    }

    @Test
    fun `fuera de plazo - venta supera dias configurados y mensaje coincide exactamente`() {
        // Plazo 7 días, venta de hace 10 días
        val fechaVenta = ahora - (10 * unDiaMs)
        val ventaExpirada = Venta(
            id = "v4",
            numeroCompleto = "B001-000040",
            fechaHoraMs = fechaVenta
        )

        val eval = ReglaPlazoDevolucion.evaluar(ventaExpirada, plazoDias = 7, ahoraMs = ahora)
        assertFalse("Debe estar fuera de plazo", eval.dentroDePlazo)

        val fechaStr = SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(fechaVenta))
        val mensajeEsperado = "Esta venta es del $fechaStr; las devoluciones se aceptan hasta 7 día(s) después de la compra."
        assertEquals("Mensaje debe tener el formato exacto requerido", mensajeEsperado, eval.mensajeBloqueo)
    }

    @Test
    fun `evaluar por defecto usa HoraServidor`() {
        val ventaHoy = Venta(
            id = "v5",
            numeroCompleto = "B001-000050",
            fechaHoraMs = com.app.administradorfarmadon.compartido.logica.HoraServidor.ahoraMs()
        )
        val eval = ReglaPlazoDevolucion.evaluar(ventaHoy, plazoDias = 1)
        assertTrue("Venta de hoy evaluada con HoraServidor por defecto debe estar dentro de plazo", eval.dentroDePlazo)
    }
}
