package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.compras.ui.componentes.cuentas.rotuloYColorEstadoFactura
import com.app.administradorfarmadon.inventario.compartido.modelo.AjusteFactura
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class EstadoFacturaVisualTest {

    @Test
    fun `los estados canonicos devuelven exactamente su rotulo correspondiente`() {
        // 1. ANULADA
        val facAnulada = FacturaCompra(estadoPago = "ANULADA")
        assertEquals(EstadoFacturaVisual.ANULADA, clasificarEstadoVisualFactura(facAnulada))
        assertEquals("Anulada", rotuloYColorEstadoFactura(facAnulada).first)

        // 2. SIN MONTO (sin total de papel registrado)
        val facSinMonto = FacturaCompra(estadoPago = "PENDIENTE", montoTotal = 0.0)
        assertEquals(EstadoFacturaVisual.SIN_MONTO, clasificarEstadoVisualFactura(facSinMonto))
        assertEquals("Sin monto", rotuloYColorEstadoFactura(facSinMonto).first)

        // 3. CUBIERTA POR NC
        val facNc = FacturaCompra(estadoPago = "CUBIERTA POR NC", montoTotal = 100.0)
        assertEquals(EstadoFacturaVisual.CUBIERTA_POR_NC, clasificarEstadoVisualFactura(facNc))
        assertEquals("Cubierta por NC", rotuloYColorEstadoFactura(facNc).first)

        // 4. CUBIERTA POR CRÉDITO
        val facCredito = FacturaCompra(estadoPago = "CUBIERTA POR CRÉDITO", montoTotal = 100.0)
        assertEquals(EstadoFacturaVisual.CUBIERTA_POR_CREDITO, clasificarEstadoVisualFactura(facCredito))
        assertEquals("Cubierta por crédito", rotuloYColorEstadoFactura(facCredito).first)

        // 5. PAGADA
        val facPagada = FacturaCompra(estadoPago = "PAGADA", montoTotal = 100.0)
        assertEquals(EstadoFacturaVisual.PAGADA, clasificarEstadoVisualFactura(facPagada))
        assertEquals("Pagada", rotuloYColorEstadoFactura(facPagada).first)

        // 6. CONTADO VENCIDO (Contado no pagada)
        val facContado = FacturaCompra(estadoPago = "PENDIENTE", condicionPago = "Contado", montoTotal = 100.0)
        assertEquals(EstadoFacturaVisual.CONTADO_VENCIDO, clasificarEstadoVisualFactura(facContado))
        assertEquals("Contado vencido", rotuloYColorEstadoFactura(facContado).first)

        // 7. ABONO PARCIAL
        val facAbonoParcial = FacturaCompra(
            estadoPago = "ABONO PARCIAL",
            condicionPago = "Crédito",
            montoTotal = 100.0,
            montoPagado = 30.0
        )
        assertEquals(EstadoFacturaVisual.ABONO_PARCIAL, clasificarEstadoVisualFactura(facAbonoParcial))
        assertEquals("Abono parcial", rotuloYColorEstadoFactura(facAbonoParcial).first)

        // 7.1 AJUSTE PARCIAL: una nota de crédito no es un abono
        val facAjusteParcial = FacturaCompra(
            estadoPago = "ABONO PARCIAL",
            condicionPago = "Crédito",
            montoTotal = 10.0,
            montoPagado = 0.0,
            ajustesFactura = listOf(AjusteFactura(monto = 2.0))
        )
        assertEquals(EstadoFacturaVisual.AJUSTE_PARCIAL, clasificarEstadoVisualFactura(facAjusteParcial))
        assertEquals("Ajuste parcial", rotuloYColorEstadoFactura(facAjusteParcial).first)

        // 8. PENDIENTE (Crédito sin abonos)
        val facPendiente = FacturaCompra(
            estadoPago = "PENDIENTE",
            condicionPago = "Crédito",
            montoTotal = 100.0,
            montoPagado = 0.0
        )
        assertEquals(EstadoFacturaVisual.PENDIENTE, clasificarEstadoVisualFactura(facPendiente))
        assertEquals("Pendiente", rotuloYColorEstadoFactura(facPendiente).first)

        // 9. VENCIDA: crédito con saldo y fecha límite pasada
        val facVencida = FacturaCompra(
            estadoPago = "PENDIENTE",
            condicionPago = "Crédito",
            montoTotal = 100.0,
            montoPagado = 0.0,
            fechaVencimientoPago = "01/01/2020"
        )
        assertEquals(EstadoFacturaVisual.VENCIDA, clasificarEstadoVisualFactura(facVencida))
        assertEquals("Vencida", rotuloYColorEstadoFactura(facVencida).first)
    }

    @Test
    fun `una factura pagada o cubierta no se reporta como vencida`() {
        val pagada = FacturaCompra(
            estadoPago = "PAGADA",
            condicionPago = "Crédito",
            montoTotal = 100.0,
            montoPagado = 100.0,
            fechaVencimientoPago = "01/01/2020"
        )
        assertFalse(calcularVencimientoHumano(pagada).esVencido)
        assertEquals(EstadoFacturaVisual.PAGADA, clasificarEstadoVisualFactura(pagada))

        val cubiertaNc = FacturaCompra(
            estadoPago = "CUBIERTA POR NC",
            condicionPago = "Crédito",
            montoTotal = 100.0,
            fechaVencimientoPago = "01/01/2020",
            ajustesFactura = listOf(AjusteFactura(monto = 100.0, motivo = "nota de crédito total"))
        )
        assertFalse(calcularVencimientoHumano(cubiertaNc).esVencido)
        assertEquals(EstadoFacturaVisual.CUBIERTA_POR_NC, clasificarEstadoVisualFactura(cubiertaNc))
    }

    @Test
    fun `rotulos canonicos de EstadoFacturaVisual coinciden con el vocabulario unico`() {
        assertEquals("Pagada", EstadoFacturaVisual.PAGADA.rotulo)
        assertEquals("Abono parcial", EstadoFacturaVisual.ABONO_PARCIAL.rotulo)
        assertEquals("Ajuste parcial", EstadoFacturaVisual.AJUSTE_PARCIAL.rotulo)
        assertEquals("Cubierta por NC", EstadoFacturaVisual.CUBIERTA_POR_NC.rotulo)
        assertEquals("Cubierta por crédito", EstadoFacturaVisual.CUBIERTA_POR_CREDITO.rotulo)
        assertEquals("Pendiente", EstadoFacturaVisual.PENDIENTE.rotulo)
        assertEquals("Vencida", EstadoFacturaVisual.VENCIDA.rotulo)
        assertEquals("Contado vencido", EstadoFacturaVisual.CONTADO_VENCIDO.rotulo)
        assertEquals("Anulada", EstadoFacturaVisual.ANULADA.rotulo)
        assertEquals("Sin monto", EstadoFacturaVisual.SIN_MONTO.rotulo)
    }
}
