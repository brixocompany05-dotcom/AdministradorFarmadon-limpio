package com.app.administradorfarmadon.inventario.detallesdelproductoinventario

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnaliticaRotacionHelper
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pruebas unitarias para verificar que la proyección de dinero en riesgo al vencer
 * use [com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote]
 * y no dé 0.0 en lotes cuyo costo fue registrado por el total de la compra (R25, R28).
 */
class ProyeccionLotesCostoRealTest {

    @Test
    fun `proyectarLotesSecuencialFefo calcula dinero en riesgo con costo unitario real`() {
        // Lote vencido hace 5 días con 10 unidades.
        // Costo unitario directo = 0.0, pero costoUltimoIngreso = 50.0 (5.0 c/u)
        val loteConCostoTotal = LoteProducto(
            loteId = "lote-vencido-1",
            numero = "LOT-V1",
            vencimiento = "01/01/2020",
            cantidad = 10.0,
            cantidadBloqueada = 0.0,
            costoCompraUnitario = 0.0,
            costoUltimoIngreso = 50.0
        )

        val proyecciones = AnaliticaRotacionHelper.proyectarLotesSecuencialFefo(
            lotesActivos = listOf(loteConCostoTotal),
            diasAlertaVencimiento = 60,
            promedioDiario = 1.0,
            totalVendido30Dias = 30.0,
            ahoraMs = System.currentTimeMillis()
        )

        assertEquals(1, proyecciones.size)
        val proy = proyecciones[0]
        assertEquals("El costo unitario debe ser 5.0 (50 / 10)", 5.0, proy.costoUnitario, 0.001)
        assertEquals("El dinero en riesgo debe ser 50.0 (10 * 5.0)", 50.0, proy.dineroEnRiesgo, 0.001)
    }
}
