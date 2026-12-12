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
    fun `neto cambio con nuevo mayor indica cobro adicional`() {
        val neto = NetoCambio(
            montoDevuelto = 45.0,
            metodoDevuelto = "EFECTIVO",
            montoNuevo = 65.0,
            metodoNuevo = "EFECTIVO",
            esNetoUnico = true,
            netoMismoMetodo = 20.0
        )
        assertTrue(neto.esNetoUnico)
        assertTrue(neto.esCobroAdicional)
        assertFalse(neto.esReembolso)
        assertEquals(20.0, neto.montoDiferencia, 0.0)
        assertEquals("A cobrar", neto.etiquetaNeto)
    }

    @Test
    fun `neto cambio parejo da diferencia cero`() {
        val neto = NetoCambio(
            montoDevuelto = 50.0,
            metodoDevuelto = "EFECTIVO",
            montoNuevo = 50.0,
            metodoNuevo = "EFECTIVO",
            esNetoUnico = true,
            netoMismoMetodo = 0.0
        )
        assertEquals(0.0, neto.montoDiferencia, 0.0)
        assertFalse(neto.esCobroAdicional)
        assertFalse(neto.esReembolso)
        assertEquals("Parejo", neto.etiquetaNeto)
    }

    @Test
    fun `neto cambio metodos distintos conserva cada pata por separado`() {
        val neto = NetoCambio(
            montoDevuelto = 50.0,
            metodoDevuelto = "YAPE",
            montoNuevo = 65.0,
            metodoNuevo = "EFECTIVO",
            esNetoUnico = false,
            netoMismoMetodo = 0.0
        )
        assertFalse(neto.esNetoUnico)
        assertEquals(0.0, neto.netoMismoMetodo, 0.0)
        assertEquals("YAPE", neto.metodoDevuelto)
        assertEquals("EFECTIVO", neto.metodoNuevo)
        assertEquals(15.0, neto.montoDiferencia, 0.0)
    }

    @Test
    fun `neto cambio menor indica reembolso`() {
        val neto = NetoCambio(
            montoDevuelto = 50.0,
            metodoDevuelto = "EFECTIVO",
            montoNuevo = 30.0,
            metodoNuevo = "EFECTIVO",
            esNetoUnico = true,
            netoMismoMetodo = -20.0
        )
        assertTrue(neto.esReembolso)
        assertFalse(neto.esCobroAdicional)
        assertEquals(-20.0, neto.montoDiferencia, 0.0)
        assertEquals("A devolver", neto.etiquetaNeto)
    }
}
