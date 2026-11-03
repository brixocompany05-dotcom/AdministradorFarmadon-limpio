package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.MovimientoSaldoProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Redondeo único de dinero (R25/F1): todos calculan con la dueña.
 *
 * La fórmula rápida a mano miente en 2.675 (da 2.67); la dueña da 2.68.
 */
class RedondeoMonedaUnificadoTest {

    @Test
    fun puertaCompras_delegaALaDuena() {
        assertEquals(2.68, CalculoFinancieroFactura.redondear2(2.675), 0.0000001)
        assertEquals(-2.68, CalculoFinancieroFactura.redondear2(-2.675), 0.0000001)
        assertEquals(10.0, CalculoFinancieroFactura.redondear2(10.0), 0.0000001)
    }

    @Test
    fun facturaBaseEIgV_usanLaDuena() {
        val factura = FacturaCompra(montoTotal = 3.1565)
        val total = MonedaHelper.redondearMoneda(3.1565)
        val base = MonedaHelper.redondearMoneda(total / 1.18)
        assertEquals(base, factura.montoBaseCalculado, 0.0)
        assertEquals(MonedaHelper.redondearMoneda(total - base), factura.montoIgvCalculado, 0.0)
    }

    @Test
    fun proveedorCreditos_usanLaDuena() {
        val proveedor = Proveedor(
            id = "P1",
            nombre = "Lab",
            saldoAFavor = 100.0,
            historialSaldoAFavor = listOf(
                MovimientoSaldoProveedor(
                    id = "c1",
                    creditoId = "c1",
                    tipo = "SALDO_A_FAVOR_NOTA_CREDITO",
                    monto = 2.675
                )
            )
        )
        val creditos = proveedor.calcularCreditosDisponibles()
        assertEquals(1, creditos.size)
        assertEquals(2.68, creditos[0].montoDisponible, 0.0000001)
    }
}
