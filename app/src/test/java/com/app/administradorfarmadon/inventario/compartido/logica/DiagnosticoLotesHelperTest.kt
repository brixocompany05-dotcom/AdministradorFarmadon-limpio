package com.app.administradorfarmadon.inventario.compartido.logica

import org.junit.Assert.*
import org.junit.Test

class DiagnosticoLotesHelperTest {

    @Test
    fun `lote solo de compra con costo positivo no requiere accion`() {
        val loteData = mapOf<String, Any?>(
            "numero" to "LOT-COMPRA-1",
            "costoUnitario" to 12.50,
            "costoCompra" to 125.0,
            "factura" to "F001-1234",
            "entradas" to listOf(
                mapOf(
                    "tipo" to "RECEPCION_PEDIDO",
                    "cantidad" to 10.0,
                    "costoUnitario" to 12.50,
                    "factura" to "F001-1234"
                )
            )
        )

        val diag = DiagnosticoLotesHelper.diagnosticarLote(loteData)
        assertEquals(DiagnosticoLotesHelper.ClasificacionLote.SOLO_COMPRADA, diag.clasificacion)
        assertEquals(DiagnosticoLotesHelper.ResolucionLote.SIN_ACCION_REQUERIDA, diag.resolucion)
        assertFalse(diag.muestraRedujoCostoACero)
        assertEquals(12.50, diag.costoActualUnitario, 0.001)
    }

    @Test
    fun `lote solo de muestra con costo cero es valido segun regla de negocio`() {
        val loteData = mapOf<String, Any?>(
            "numero" to "MUESTRA-01",
            "costoUnitario" to 0.0,
            "costoCompra" to 0.0,
            "origen" to "AJUSTE_MUESTRA",
            "entradas" to listOf(
                mapOf(
                    "tipo" to "AJUSTE_MUESTRA",
                    "cantidad" to 5.0,
                    "costoUnitario" to 0.0,
                    "factura" to "AJUSTE"
                )
            )
        )

        val diag = DiagnosticoLotesHelper.diagnosticarLote(loteData)
        assertEquals(DiagnosticoLotesHelper.ClasificacionLote.SOLO_NO_COMPRADA, diag.clasificacion)
        assertEquals(DiagnosticoLotesHelper.ResolucionLote.SIN_ACCION_REQUERIDA, diag.resolucion)
        assertFalse(diag.muestraRedujoCostoACero)
    }

    @Test
    fun `lote donde muestra redujo costo a cero en lote mezclado requiere confirmacion manual`() {
        // En el sistema anterior, una entrada AJUSTE_MUESTRA sobre un lote comercial ponía costoCompra=0 y costoUnitario=0
        val loteData = mapOf<String, Any?>(
            "numero" to "LOT-MIXTO",
            "costoUnitario" to 0.0,
            "costoCompra" to 0.0,
            "factura" to "F001-500",
            "entradas" to listOf(
                mapOf(
                    "tipo" to "RECEPCION_PEDIDO",
                    "cantidad" to 20.0,
                    "costoUnitario" to 15.0,
                    "factura" to "F001-500"
                ),
                mapOf(
                    "tipo" to "AJUSTE_MUESTRA",
                    "cantidad" to 2.0,
                    "costoUnitario" to 0.0,
                    "factura" to "AJUSTE"
                )
            )
        )

        val diag = DiagnosticoLotesHelper.diagnosticarLote(loteData)
        assertEquals(DiagnosticoLotesHelper.ClasificacionLote.MEZCLA_COMPRADA_Y_NO_COMPRADA, diag.clasificacion)
        assertTrue(diag.muestraRedujoCostoACero)
        // Regla: No modificar automáticamente lotes mezclados
        assertEquals(DiagnosticoLotesHelper.ResolucionLote.REQUIERE_CONFIRMACION_MANUAL, diag.resolucion)
        assertEquals(15.0, diag.costoRecuperableUnitario ?: 0.0, 0.001)
    }

    @Test
    fun `lote comprado con costo en cero y entradas comerciales es corregible automaticamente`() {
        val loteData = mapOf<String, Any?>(
            "numero" to "LOT-PURCHASE-LOST-COST",
            "costoUnitario" to 0.0,
            "costoCompra" to 0.0,
            "factura" to "F001-888",
            "entradas" to listOf(
                mapOf(
                    "tipo" to "RECEPCION_PEDIDO",
                    "cantidad" to 10.0,
                    "costoUnitario" to 8.25,
                    "factura" to "F001-888"
                )
            )
        )

        val diag = DiagnosticoLotesHelper.diagnosticarLote(loteData)
        assertEquals(DiagnosticoLotesHelper.ClasificacionLote.SOLO_COMPRADA, diag.clasificacion)
        assertEquals(DiagnosticoLotesHelper.ResolucionLote.CORREGIBLE_AUTOMATICO, diag.resolucion)
        assertEquals(8.25, diag.costoRecuperableUnitario ?: 0.0, 0.001)
    }

    @Test
    fun `lote con costo cero sin entradas tiene informacion insuficiente y no inventa costo`() {
        val loteData = mapOf<String, Any?>(
            "numero" to "LOT-UNKNOWN",
            "costoUnitario" to 0.0,
            "costoCompra" to 0.0,
            "factura" to "",
            "entradas" to emptyList<Map<String, Any?>>()
        )

        val diag = DiagnosticoLotesHelper.diagnosticarLote(loteData)
        assertEquals(DiagnosticoLotesHelper.ResolucionLote.INFORMACION_INSUFICIENTE, diag.resolucion)
        assertNull(diag.costoRecuperableUnitario)
    }

    @Test
    fun `resumen diagnostico clasifica correctamente lista de lotes`() {
        val lotes = mapOf(
            "lote1" to mapOf(
                "numero" to "L1",
                "costoUnitario" to 10.0,
                "factura" to "F1",
                "entradas" to listOf(mapOf("tipo" to "COMPRA", "costoUnitario" to 10.0, "factura" to "F1"))
            ),
            "lote2" to mapOf(
                "numero" to "L2",
                "costoUnitario" to 0.0,
                "factura" to "F2",
                "entradas" to listOf(
                    mapOf("tipo" to "COMPRA", "costoUnitario" to 5.0, "factura" to "F2"),
                    mapOf("tipo" to "AJUSTE_MUESTRA", "costoUnitario" to 0.0, "factura" to "AJUSTE")
                )
            ),
            "lote3" to mapOf(
                "numero" to "L3",
                "costoUnitario" to 0.0,
                "factura" to "F3",
                "entradas" to listOf(mapOf("tipo" to "COMPRA", "costoUnitario" to 7.0, "factura" to "F3"))
            ),
            "lote4" to mapOf(
                "numero" to "L4",
                "costoUnitario" to 0.0,
                "factura" to "",
                "entradas" to emptyList<Map<String, Any?>>()
            )
        )

        val resumen = DiagnosticoLotesHelper.diagnosticarLotes(lotes)
        assertEquals(4, resumen.totalLotes)
        assertEquals(1, resumen.lotesSinAccion.size)
        assertEquals(1, resumen.lotesRequierenConfirmacionManual.size)
        assertEquals(1, resumen.lotesCorregiblesAutomaticamente.size)
        assertEquals(1, resumen.lotesInformacionInsuficiente.size)
    }
}
