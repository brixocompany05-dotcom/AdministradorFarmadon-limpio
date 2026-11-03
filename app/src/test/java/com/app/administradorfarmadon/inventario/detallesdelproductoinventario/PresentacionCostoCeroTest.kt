package com.app.administradorfarmadon.inventario.detallesdelproductoinventario

import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PresentacionCostoCeroTest {

    @Test
    fun `lote no valorizado o sin costo de compra devuelve 0 costo en CostoRealLote`() {
        val loteSinCosto = LoteProducto(
            numero = "MUESTRA-01",
            vencimiento = "12/2027",
            cantidad = 10.0,
            costoCompraUnitario = 0.0,
            costoUltimoIngreso = 0.0
        )
        val costo = CostoRealLote.costoUnitario(loteSinCosto)
        assertEquals(0.0, costo, 0.0001)

        val textoVisual = if (costo > 0.0) "S/ ${String.format(java.util.Locale.US, "%.2f", costo)}" else "Sin costo de compra"
        assertEquals("Sin costo de compra", textoVisual)
    }

    @Test
    fun `presentacion con costo cero no reporta 100 por ciento de margen sino sin costo`() {
        val precioVenta = 25.0
        val costo = 0.0
        val ganancia = precioVenta - costo
        val margen = if (precioVenta > 0 && costo > 0.0001 && ganancia > 0) (ganancia / precioVenta) * 100 else 0.0

        // El margen NO debe ser 100%
        assertEquals(0.0, margen, 0.0001)

        val textoMargen = if (costo <= 0.0001) "Sin costo de compra" else "${String.format(java.util.Locale.US, "%.1f", margen)}%"
        assertEquals("Sin costo de compra", textoMargen)

        val textoUtilidad = if (costo <= 0.0001) "Sin costo de compra" else "S/ ${String.format(java.util.Locale.US, "%.2f", ganancia)}"
        assertEquals("Sin costo de compra", textoUtilidad)
    }

    @Test
    fun `producto solo con muestras devuelve costo cero y no inventa precio de compra`() {
        val lotesMuestra = listOf(
            LoteProducto(
                numero = "M-1",
                vencimiento = "10/2026",
                cantidad = 15.0,
                costoCompraUnitario = 0.0,
                noValorizado = true
            )
        )
        val costoRef = CostoRealLote.calcularCostoReferenciaProducto(lotesMuestra)
        assertEquals(0.0, costoRef, 0.0001)
    }

    @Test
    fun `producto con lotes comprados y muestras pondera solo los comprados`() {
        val lotes = listOf(
            LoteProducto(
                numero = "COMPRA-1",
                vencimiento = "10/2026",
                cantidad = 10.0,
                costoCompraUnitario = 20.0,
                noValorizado = false
            ),
            LoteProducto(
                numero = "MUESTRA-1",
                vencimiento = "11/2026",
                cantidad = 50.0,
                costoCompraUnitario = 0.0,
                noValorizado = true
            )
        )
        // El costo de referencia debe ser 20.0 (solo del lote comprado), no diluido por las 50 muestras ni 0.0
        val costoRef = CostoRealLote.calcularCostoReferenciaProducto(lotes)
        assertEquals(20.0, costoRef, 0.0001)
    }

    @Test
    fun `calcularCostoReferenciaProductoDeLotesRaw ignora muestras sin costo`() {
        val lotesRaw = mapOf(
            "lote_m1" to mapOf(
                "numero" to "M-1",
                "cantidad" to 20.0,
                "costoUnitario" to 0.0,
                "noValorizado" to true
            ),
            "lote_c1" to mapOf(
                "numero" to "C-1",
                "cantidad" to 10.0,
                "cantidadBloqueada" to 2.0,
                "costoUnitario" to 15.0,
                "noValorizado" to false
            )
        )
        val costoRef = CostoRealLote.calcularCostoReferenciaProductoDeLotesRaw(lotesRaw)
        // 12 unidades a 15.0 = 15.0
        assertEquals(15.0, costoRef, 0.0001)
    }
}
