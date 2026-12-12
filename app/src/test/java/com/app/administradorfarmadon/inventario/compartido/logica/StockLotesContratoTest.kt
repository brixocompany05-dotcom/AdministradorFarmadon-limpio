package com.app.administradorfarmadon.inventario.compartido.logica

import org.junit.Assert.*
import org.junit.Test

/**
 * Padre único del paquete de stock: mismas llaves y mismos totales siempre.
 */
class StockLotesContratoTest {

    @Test
    fun `paquete trae llaves totales y marca`() {
        val lotes = mapOf(
            "L1" to mapOf("cantidad" to 10.0, "cantidadBloqueada" to 2.0, "vencimiento" to "12/2030"),
            "L2" to mapOf("cantidad" to 5.0, "vencimiento" to "01/2029")
        )
        val paquete = StockLotesContrato.paqueteStock(lotes)
        assertEquals(StockLotesContrato.LLAVES.toSet(), paquete.keys)
        assertEquals(15.0, paquete["stock"])
        assertEquals(17.0, paquete["stockTotal"])
        assertEquals("01/2029", paquete["vencimientoMasCercano"])
        assertEquals(true, paquete[ActividadProductoHelper.CAMPO_TUVO_ACTIVIDAD])
        assertTrue(paquete.containsKey(ActividadProductoHelper.CAMPO_ULTIMA_ACTIVIDAD_EN))
    }

    /**
     * Candado del contrato Padre: los 3 caminos migrados (anulación de
     * factura, devolución a proveedor, corrección de ingreso directo)
     * dependen de que el paquete traiga ambos sellos y la marca de
     * actividad. Si alguien los quita del Padre, esta prueba avisa.
     */
    @Test
    fun `padre fija ambos sellos y marca de actividad`() {
        assertTrue(StockLotesContrato.LLAVES.contains("actualizadoEl"))
        assertTrue(StockLotesContrato.LLAVES.contains("actualizadoEn"))
        assertTrue(StockLotesContrato.LLAVES.contains(ActividadProductoHelper.CAMPO_TUVO_ACTIVIDAD))
        assertTrue(StockLotesContrato.LLAVES.contains(ActividadProductoHelper.CAMPO_ULTIMA_ACTIVIDAD_EN))
    }

    @Test
    fun `estante vacio da ceros`() {
        val paquete = StockLotesContrato.paqueteStock(emptyMap<String, Any>())
        assertEquals(0.0, paquete["stock"])
        assertEquals(0.0, paquete["stockTotal"])
        assertEquals("", paquete["vencimientoMasCercano"])
    }

    @Test
    fun `lote que llega a cero desaparece del paquete y el retenido se conserva`() {
        val lotes = mapOf(
            "L1" to mapOf("cantidad" to 0.0, "vencimiento" to "01/2029"),
            "L2" to mapOf("cantidad" to 0.0, "cantidadBloqueada" to 3.0, "vencimiento" to "02/2029"),
            "L3" to mapOf("cantidad" to 4.0, "vencimiento" to "03/2029")
        )
        val paquete = StockLotesContrato.paqueteStock(lotes)
        val guardados = paquete["lotes"] as Map<*, *>
        assertEquals(setOf("L2", "L3"), guardados.keys)
        assertEquals(4.0, paquete["stock"])
        assertEquals(7.0, paquete["stockTotal"])
        assertEquals("03/2029", paquete["vencimientoMasCercano"])
    }

    @Test
    fun `fijar prioridad escribe el trio entero`() {
        val updates = mutableMapOf<String, Any>(
            "lotePrioritarioId" to "VIEJO",
            "lotePrioritarioPor" to "otro@f.pe",
            "lotePrioritarioPorRol" to "ViejoRol"
        )
        StockLotesContrato.fijarLotePrincipal(updates, "L1", "ana@f.pe", "Admin")
        assertEquals("L1", updates["lotePrioritarioId"])
        assertEquals("ana@f.pe", updates["lotePrioritarioPor"])
        assertEquals("Admin", updates["lotePrioritarioPorRol"])
    }

    @Test
    fun `limpiar prioridad vacia el trio entero`() {
        val updates = mutableMapOf<String, Any>(
            "lotePrioritarioId" to "L1",
            "lotePrioritarioPor" to "ana@f.pe",
            "lotePrioritarioPorRol" to "Admin"
        )
        StockLotesContrato.limpiarLotePrincipal(updates)
        assertEquals("", updates["lotePrioritarioId"])
        assertEquals("", updates["lotePrioritarioPor"])
        assertEquals("", updates["lotePrioritarioPorRol"])
    }

    @Test
    fun `auditoria de prioridad con llaves fijas y antes ahora`() {
        val asiento = StockLotesContrato.auditoriaPrioridadLote(
            productoId = "p1",
            loteAnterior = "",
            loteNuevo = "L1",
            rol = "Admin",
            usuarioEmail = "ana@f.pe"
        )
        assertEquals(StockLotesContrato.LLAVES_AUDITORIA_PRIORIDAD, asiento.keys.toList())
        assertEquals("PRIORIDAD_CONSUMO_LOTE", asiento["evento"])
        assertEquals("p1", asiento["productoId"])
        assertEquals("", asiento["loteAnterior"])
        assertEquals("L1", asiento["loteNuevo"])
    }
}
