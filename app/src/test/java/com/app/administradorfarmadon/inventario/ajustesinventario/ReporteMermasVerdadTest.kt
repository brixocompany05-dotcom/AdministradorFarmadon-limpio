package com.app.administradorfarmadon.inventario.ajustesinventario

import com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes.construirReporteMermas
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reporte de pérdidas y ajustes con datos reales (R3): solo salidas de ajuste,
 * sucursal real, vencimiento real del lote, conteo honesto y separación por
 * subtipo (merma, pérdida y error de conteo no se mezclan).
 */
class ReporteMermasVerdadTest {

    private fun productoPrueba(): MoldeProductos =
        MoldeProductos().apply {
            indice = "prod-1"
            nombre = "Paracetamol 500mg"
            lotes = mapOf(
                "L1" to LoteProducto(numero = "L1", vencimiento = "12/2030", cantidad = 10.0)
            )
        }

    private fun mov(id: String, tipo: String, lote: String, cantidad: Double, costo: Double) =
        MovimientoInventario(
            id = id,
            tipo = tipo,
            loteNumero = lote,
            cantidadTotal = cantidad,
            costoTotal = costo,
            referencia = "Rotura",
            usuarioNombre = "Ana",
            fecha = "01/01/2026"
        )

    @Test
    fun filtraSalidasDeAjuste_ySeparaPorSubtipo() {
        val movs = listOf(
            mov("m1", "SALIDA_AJUSTE_MERMA", "L1", -2.0, 20.0),
            mov("m2", "INGRESO_COMPRA", "L1", 10.0, 100.0),
            mov("m3", "MERMA", "L9", -1.0, 5.0),
            mov("m4", "SALIDA_AJUSTE_PERDIDA", "L1", -3.0, 30.0),
            mov("m5", "SALIDA_AJUSTE_ERROR_INVENTARIO", "L1", -4.0, 40.0)
        )

        val reporte = construirReporteMermas(movs, productoPrueba(), "Sede Central")

        assertEquals(4, reporte.itemsMermas.size)
        assertEquals("12/2030", reporte.itemsMermas.first { it.id == "m1" }.fechaVencimientoLote)
        assertEquals("—", reporte.itemsMermas.first { it.id == "m3" }.fechaVencimientoLote)
        assertEquals(1, reporte.resumenSucursales.size)
        assertEquals("Sede Central", reporte.resumenSucursales[0].sucursalNombre)
        assertEquals(4, reporte.resumenSucursales[0].mermasConteo)
        assertTrue(reporte.periodoTexto.contains("4"))

        val merma = reporte.desgloseSubtipos.first { it.subtipo == "MERMA" }
        val perdida = reporte.desgloseSubtipos.first { it.subtipo == "PERDIDA" }
        val errorConteo = reporte.desgloseSubtipos.first { it.subtipo == "ERROR_INVENTARIO" }

        assertEquals(2, merma.conteo)
        assertEquals(3.0, merma.unidades, 0.001)
        assertEquals(25.0, merma.costo, 0.001)
        assertEquals(1, perdida.conteo)
        assertEquals(3.0, perdida.unidades, 0.001)
        assertEquals(30.0, perdida.costo, 0.001)
        assertEquals(1, errorConteo.conteo)
        assertEquals(4.0, errorConteo.unidades, 0.001)
        assertEquals(40.0, errorConteo.costo, 0.001)
    }

    @Test
    fun ventanaTruncada_seDeclaraParcial() {
        val completo = construirReporteMermas(
            listOf(mov("m1", "MERMA", "L1", -2.0, 20.0)),
            productoPrueba(),
            "Sede Central",
            ventanaTruncada = false
        )
        val parcial = construirReporteMermas(
            listOf(mov("m1", "MERMA", "L1", -2.0, 20.0)),
            productoPrueba(),
            "Sede Central",
            ventanaTruncada = true
        )

        // La base del reporte es el MES móvil, no la página del Kardex.
        assertTrue(completo.periodoTexto.contains("ÚLTIMOS 30 DÍAS ·"))
        assertFalse(completo.periodoTexto.contains("PARCIAL"))
        assertTrue(parcial.periodoTexto.contains("PARCIAL"))
    }

    @Test
    fun sinMermas_resumenVacio() {
        val reporte = construirReporteMermas(
            listOf(mov("m1", "INGRESO_COMPRA", "L1", 10.0, 100.0)),
            productoPrueba(),
            "Sede Central"
        )

        assertTrue(reporte.itemsMermas.isEmpty())
        assertTrue(reporte.resumenSucursales.isEmpty())
        assertTrue(reporte.desgloseSubtipos.isEmpty())
    }
}
