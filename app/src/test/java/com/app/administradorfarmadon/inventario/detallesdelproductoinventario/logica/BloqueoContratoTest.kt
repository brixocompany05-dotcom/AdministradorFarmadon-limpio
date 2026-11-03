package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.logica.StockLotesContrato
import org.junit.Assert.*
import org.junit.Test

/**
 * Padre de bloqueo: ficha y kardex nacen juntos con la misma forma.
 */
class BloqueoContratoTest {

    private fun paquete(cuarentena: Boolean) = BloqueoContrato.paqueteBloqueo(
        lotes = mapOf("L1" to mapOf("cantidad" to 8.0, "vencimiento" to "01/2029")),
        movimientoId = "m1",
        ponerEnCuarentena = cuarentena,
        productId = "p1",
        productoNombre = "Paracetamol",
        empaque = "Caja",
        loteNumero = "L1",
        cantOperar = 2.0,
        motivo = "Sospecha",
        restoDisp = 8.0,
        restoBloq = 2.0,
        usuarioEmail = "a@f.pe",
        usuarioNombre = "Ana",
        ahoraMs = 1L
    )

    @Test
    fun `cuarentena resta y ficha viaja completa`() {
        val p = paquete(true)
        assertEquals(StockLotesContrato.LLAVES.toSet(), p.ficha.keys)
        assertEquals(BloqueoContrato.LLAVES_KARDEX_BLOQUEO, p.kardex.keys.toList())
        assertEquals("BLOQUEO_CUARENTENA_LOTE", p.kardex["tipo"])
        assertEquals(-2.0, p.kardex["cantidad"])
        assertEquals("Cuarentena: Sospecha", p.kardex["notas"])
        assertTrue((p.kardex["motivo"] as String).contains("8.0 disp / 2.0 bloq"))
    }

    @Test
    fun `liberacion suma`() {
        val p = paquete(false)
        assertEquals("DESBLOQUEO_LOTE", p.kardex["tipo"])
        assertEquals(2.0, p.kardex["cantidad"])
        assertEquals("Liberado: Sospecha", p.kardex["notas"])
    }

    @Test
    fun `correccion no mueve cantidades y cuenta antes y despues`() {
        val k = BloqueoContrato.kardexCorreccionVencimiento(
            movimientoId = "m2",
            productId = "p1",
            productoNombre = "Paracetamol",
            empaque = "Caja",
            loteNumero = "L1",
            vencActual = "12/2026",
            vtoNorm = "12/2027",
            motivo = "Error de tipeo",
            avisoVendible = "",
            usuarioEmail = "a@f.pe",
            usuarioNombre = "Ana",
            ahoraMs = 1L
        )
        assertEquals(BloqueoContrato.LLAVES_KARDEX_CORRECCION, k.keys.toList())
        assertEquals("CORRECCION_VENCIMIENTO", k["tipo"])
        assertEquals(0.0, k["cantidad"])
        assertTrue((k["motivo"] as String).contains("12/2026 → 12/2027"))
    }
}
