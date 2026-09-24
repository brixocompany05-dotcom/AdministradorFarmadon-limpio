package com.app.administradorfarmadon.ventas.compartido.modelo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.app.administradorfarmadon.ventas.compartido.logica.CatalogoMotivosCaja
import com.app.administradorfarmadon.ventas.compartido.logica.CondicionDevolucion
import com.app.administradorfarmadon.ventas.compartido.logica.campoContable
import com.app.administradorfarmadon.ventas.compartido.logica.esAjusteCierre
import com.app.administradorfarmadon.ventas.compartido.logica.esEgresoContable
import com.app.administradorfarmadon.ventas.compartido.logica.esIngresoContable
import com.app.administradorfarmadon.ventas.compartido.logica.montoFirmado
import com.app.administradorfarmadon.ventas.devoluciones.cambio.logica.calcularNetoCambio

/**
 * Doctrina de caja: motivos de catálogo y ajuste de cierre marcado.
 * El ajuste suma/resta igual que un ingreso/retiro (cuadra el esperado),
 * pero jamás se confunde con ellos.
 */
class DoctrinaCajaTest {

    @Test
    fun `cada tipo manual tiene su catalogo de motivos`() {
        assertTrue(CatalogoMotivosCaja.motivosPara(MovimientoCaja.TIPO_INGRESO).isNotEmpty())
        assertTrue(CatalogoMotivosCaja.motivosPara(MovimientoCaja.TIPO_RETIRO).isNotEmpty())
        assertTrue(CatalogoMotivosCaja.motivosPara(MovimientoCaja.TIPO_AJUSTE_CIERRE).isNotEmpty())
        assertTrue(CatalogoMotivosCaja.motivosPara(MovimientoCaja.TIPO_VENTA).isEmpty())
    }

    @Test
    fun `solo el motivo exacto del catalogo es valido`() {
        val motivo = CatalogoMotivosCaja.MOTIVOS_INGRESO.first()
        assertTrue(CatalogoMotivosCaja.esMotivoValido(MovimientoCaja.TIPO_INGRESO, motivo))
        assertFalse(CatalogoMotivosCaja.esMotivoValido(MovimientoCaja.TIPO_INGRESO, "  "))
        assertFalse(CatalogoMotivosCaja.esMotivoValido(MovimientoCaja.TIPO_INGRESO, "texto libre inventado"))
        // El motivo de un tipo no sirve para otro.
        assertFalse(CatalogoMotivosCaja.esMotivoValido(MovimientoCaja.TIPO_RETIRO, motivo))
    }

    @Test
    fun `ajuste suma y resta por direccion sin confundirse con ingreso-retiro`() {
        val suma = MovimientoCaja(
            tipo = MovimientoCaja.TIPO_AJUSTE_CIERRE,
            direccion = MovimientoCaja.AJUSTE_SUMA
        )
        val resta = MovimientoCaja(
            tipo = MovimientoCaja.TIPO_AJUSTE_CIERRE,
            direccion = MovimientoCaja.AJUSTE_RESTA
        )
        assertTrue(suma.esAjusteCierre())
        assertTrue(suma.esIngresoContable())
        assertFalse(suma.esEgresoContable())
        assertEquals("ingresos", suma.campoContable())
        assertEquals(50.0, suma.montoFirmado(50.0), 0.0)

        assertTrue(resta.esAjusteCierre())
        assertTrue(resta.esEgresoContable())
        assertFalse(resta.esIngresoContable())
        assertEquals("retiros", resta.campoContable())
        assertEquals(-50.0, resta.montoFirmado(50.0), 0.0)
    }

    @Test
    fun `ingreso y retiro clasicos no cambian`() {
        val ing = MovimientoCaja(tipo = MovimientoCaja.TIPO_INGRESO)
        val ret = MovimientoCaja(tipo = MovimientoCaja.TIPO_RETIRO)
        val vta = MovimientoCaja(tipo = MovimientoCaja.TIPO_VENTA)
        assertFalse(ing.esAjusteCierre())
        assertTrue(ing.esIngresoContable())
        assertEquals("ingresos", ing.campoContable())
        assertTrue(ret.esEgresoContable())
        assertEquals("retiros", ret.campoContable())
        assertEquals(-50.0, ret.montoFirmado(50.0), 0.0)
        assertFalse(vta.esIngresoContable())
        assertFalse(vta.esEgresoContable())
        assertNull(vta.campoContable())
    }

    @Test
    fun `condicion fisica obligada solo apto vuelve al lote`() {
        assertTrue(CondicionDevolucion.esValida(CondicionDevolucion.APTA))
        assertTrue(CondicionDevolucion.esValida(CondicionDevolucion.ABIERTA))
        assertTrue(CondicionDevolucion.esValida(CondicionDevolucion.DANADA))
        assertTrue(CondicionDevolucion.esValida(CondicionDevolucion.VENCIDA))
        assertFalse(CondicionDevolucion.esValida(""))
        assertFalse(CondicionDevolucion.esValida("cualquiera"))
        assertTrue(CondicionDevolucion.esAptaParaReventa(CondicionDevolucion.APTA))
        assertFalse(CondicionDevolucion.esAptaParaReventa(CondicionDevolucion.ABIERTA))
        assertFalse(CondicionDevolucion.esAptaParaReventa(CondicionDevolucion.DANADA))
        assertFalse(CondicionDevolucion.esAptaParaReventa(CondicionDevolucion.VENCIDA))
        assertEquals(4, CondicionDevolucion.etiquetas().size)
    }

    @Test
    fun `cambio mismo metodo da neto unico a cobrar`() {
        val neto = calcularNetoCambio(45.0, "EFECTIVO", 65.0, "EFECTIVO")
        assertTrue(neto.esNetoUnico)
        assertEquals(20.0, neto.netoMismoMetodo, 0.0)
        assertEquals(45.0, neto.montoDevuelto, 0.0)
        assertEquals(65.0, neto.montoNuevo, 0.0)
    }

    @Test
    fun `cambio mismo producto mismo precio da neto cero`() {
        val neto = calcularNetoCambio(50.0, "EFECTIVO", 50.0, "EFECTIVO")
        assertTrue(neto.esNetoUnico)
        assertEquals(0.0, neto.netoMismoMetodo, 0.0)
    }

    @Test
    fun `cambio metodos distintos no inventa neto unico`() {
        val neto = calcularNetoCambio(50.0, "YAPE", 65.0, "EFECTIVO")
        assertFalse(neto.esNetoUnico)
        assertEquals(0.0, neto.netoMismoMetodo, 0.0)
        assertEquals(50.0, neto.montoDevuelto, 0.0)
        assertEquals("YAPE", neto.metodoDevuelto)
        assertEquals(65.0, neto.montoNuevo, 0.0)
        assertEquals("EFECTIVO", neto.metodoNuevo)
    }

    @Test
    fun `cambio mas barato da neto a devolver`() {
        val neto = calcularNetoCambio(50.0, "EFECTIVO", 30.0, "EFECTIVO")
        assertTrue(neto.esNetoUnico)
        assertEquals(-20.0, neto.netoMismoMetodo, 0.0)
    }
}
