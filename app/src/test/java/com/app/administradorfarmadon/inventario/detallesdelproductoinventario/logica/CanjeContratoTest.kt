package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.logica.StockLotesContrato
import org.junit.Assert.*
import org.junit.Test

/**
 * Padre del canje: ficha, asientos, expediente y diario con los mismos valores.
 */
class CanjeContratoTest {

    private fun paquete() = CanjeContrato.paqueteCanje(
        lotes = mapOf("L2" to mapOf("cantidad" to 5.0, "vencimiento" to "01/2029")),
        movimientoSalidaId = "ms",
        movimientoEntradaId = "me",
        canjeId = "c1",
        clienteId = "f1",
        sucursalId = "s1",
        productId = "p1",
        productoNombre = "Paracetamol",
        empaque = "Caja",
        loteOrigenNumero = "L1",
        nuevoLoteNumero = "l2",
        nuevoVencimiento = "01/2029",
        cantidadCanjeada = 5.0,
        costoUnitarioHistorico = 2.0,
        proveedorNombre = "Droguería X",
        facturaOrigen = "F-1",
        guiaCanje = "g-9",
        motivo = "Falla de fábrica",
        usuarioEmail = "a@f.pe",
        usuarioNombre = "Ana",
        operacionId = "op-1",
        huella = "h1",
        fechaLegible = "14/10/2026",
        ahoraMs = 1L
    )

    @Test
    fun `cinco ramas con valores coherentes`() {
        val p = paquete()
        assertEquals(StockLotesContrato.LLAVES.toSet(), p.ficha.keys)
        assertEquals("SALIDA_CANJE_PROVEEDOR", p.kardexSalida["tipo"])
        assertEquals(-5.0, p.kardexSalida["cantidad"])
        assertEquals(10.0, p.kardexSalida["costoTotal"])
        assertEquals("ENTRADA_CANJE_PROVEEDOR", p.kardexEntrada["tipo"])
        assertEquals(5.0, p.kardexEntrada["cantidad"])
        assertEquals("L2", p.kardexEntrada["loteNumero"])
        assertEquals(2.0, p.kardexEntrada["costoUnitario"])
        assertEquals("CANJE_COMPLETADO_MANO_A_MANO", p.canje["estado"])
        assertEquals("CANJE_PRODUCTO", p.journal["tipo"])
        assertEquals("op-1", p.journal["id"])
        // La guía se normaliza igual en las cuatro ramas que la llevan.
        listOf(p.kardexSalida, p.kardexEntrada, p.canje, p.journal).forEach {
            assertEquals("G-9", it["guiaCanje"])
        }
    }
}
