package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verdad final del kardex dentro del candado (CRÍTICA 5).
 *
 * Regla que protege: cada movimiento conocido se re-lee DENTRO de la confirmación
 * por referencia con tx.get y las ventas se re-verifican con la misma dueña pura
 * del aviso temprano; si un tipo cambió a venta en el medio, el borrado se rechaza
 * y nada se escribe. Los movimientos nuevos los atrapa el barrido con lecturas
 * frescas + diario PENDIENTE (cero huérfanos ante un cierre en el medio, reanudable).
 */
class BorradoKardexVerdadFinalTest {

    @Test
    fun `venta en mayusculas frena el borrado`() {
        assertTrue(movimientoEsVentaQueFrenaBorrado("VENTA"))
    }

    @Test
    fun `venta en minusculas frena el borrado`() {
        assertTrue(movimientoEsVentaQueFrenaBorrado("venta"))
        assertTrue(movimientoEsVentaQueFrenaBorrado("venta_mostrador"))
    }

    @Test
    fun `dispensacion frena el borrado`() {
        assertTrue(movimientoEsVentaQueFrenaBorrado("DISPENSACION"))
        assertTrue(movimientoEsVentaQueFrenaBorrado("dispensacion"))
    }

    @Test
    fun `ajuste de precios no es venta y no frena`() {
        assertFalse(movimientoEsVentaQueFrenaBorrado("AJUSTE_PRECIOS_PRESENTACIONES"))
        assertFalse(movimientoEsVentaQueFrenaBorrado("AJUSTE"))
        assertFalse(movimientoEsVentaQueFrenaBorrado("INGRESO"))
    }

    @Test
    fun `tipo vacio o nulo no frena`() {
        assertFalse(movimientoEsVentaQueFrenaBorrado(null))
        assertFalse(movimientoEsVentaQueFrenaBorrado(""))
    }

    @Test
    fun `kardex sin ventas no frena`() {
        assertFalse(kardexTieneVentasQueFrenanBorrado(emptyList()))
        assertFalse(kardexTieneVentasQueFrenanBorrado(listOf("AJUSTE", "INGRESO", null, "")))
    }

    @Test
    fun `kardex con una sola venta frena`() {
        assertTrue(kardexTieneVentasQueFrenanBorrado(listOf("AJUSTE", "INGRESO", "VENTA")))
        assertTrue(kardexTieneVentasQueFrenanBorrado(listOf("dispensacion")))
    }

    @Test
    fun `movimiento archivado conserva datos y marca origen`() {
        val mapa = mapaMovimientoArchivado(mapOf("tipo" to "AJUSTE", "cantidad" to 2.0), "sede/movimientos/m1")

        assertEquals("AJUSTE", mapa["tipo"])
        assertEquals(2.0, mapa["cantidad"])
        assertEquals("sede/movimientos/m1", mapa["archivadoDe"])
        assertTrue(mapa.containsKey("archivadoEn"))
    }

    @Test
    fun `movimiento archivado sin datos solo marca origen`() {
        val mapa = mapaMovimientoArchivado(null, "sede/movimientos/m9")

        assertEquals("sede/movimientos/m9", mapa["archivadoDe"])
        assertTrue(mapa.containsKey("archivadoEn"))
    }

    @Test
    fun `diario nace pendiente con total previo y cero trasladados`() {
        val diario = mapaJournalTrasladoKardex(
            productId = "P1",
            productoNombre = "Paracetamol",
            auditoriaId = "a1",
            totalMovimientos = 450,
            motivo = "Producto de prueba, 10+ caracteres",
            usuarioEmail = "admin@farmacia.pe",
            uid = "uid1"
        )

        assertEquals("P1", diario["productoId"])
        assertEquals("Paracetamol", diario["productoNombre"])
        assertEquals("a1", diario["auditoriaId"])
        assertEquals(450, diario["totalMovimientos"])
        assertEquals(0, diario["trasladados"])
        assertEquals(ESTADO_TRASLADO_PENDIENTE, diario["estado"])
        assertEquals("admin@farmacia.pe", diario["usuarioEmail"])
        assertEquals("uid1", diario["eliminadoPorUid"])
    }

    @Test
    fun `estados del diario son distintos`() {
        val estados = setOf(ESTADO_TRASLADO_PENDIENTE, ESTADO_TRASLADO_COMPLETO, ESTADO_TRASLADO_FALLIDO_VENTA)

        assertEquals(3, estados.size)
    }
}
