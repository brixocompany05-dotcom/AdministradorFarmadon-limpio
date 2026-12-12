package com.app.administradorfarmadon.inventario.ajustesinventario

import com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes.obtenerLoteComercialConflicto
import com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes.sugerirLoteNoComercialUnico
import com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes.buscarLotePorNumero
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reglas de negocio de la pantalla de ingreso de stock (fijadas para que el
 * rediseño no pueda romperlas).
 *
 * Son las dos reglas que protegen la contabilidad de la farmacia:
 * 1. Un ingreso físico NO puede usar el número de un lote que ya tiene una
 *    compra con factura (o costo comercial): se avisaría y se propondría otro.
 * 2. La sugerencia de lote no comercial debe existir de verdad: nunca puede
 *    devolver un número que ya está en el inventario.
 */
class ReglasIngresoStockTest {

    private fun lote(
        numero: String,
        nroFactura: String = "",
        costoCompra: Double = 0.0,
        costoUltimoIngreso: Double = 0.0
    ) = LoteProducto(
        loteId = "id-$numero",
        numero = numero,
        vencimiento = "12/2027",
        cantidad = 10.0,
        nroFactura = nroFactura,
        costoCompraUnitario = costoCompra,
        costoUltimoIngreso = costoUltimoIngreso
    )

    @Test
    fun `lote con factura comercial da conflicto`() {
        val existentes = mapOf("L-1" to lote("L-1", nroFactura = "F001-0001"))
        val conflicto = obtenerLoteComercialConflicto("L-1", existentes)
        assertNotNull("Un lote con factura debe avisar", conflicto)
        assertEquals("L-1", conflicto?.numero)
    }

    @Test
    fun `lote con costo comercial da conflicto aunque no tenga factura`() {
        val existentes = mapOf("L-2" to lote("L-2", costoCompra = 120.0))
        assertNotNull(obtenerLoteComercialConflicto("L-2", existentes))
        val conCostoIngreso = mapOf("L-3" to lote("L-3", costoUltimoIngreso = 80.0))
        assertNotNull(obtenerLoteComercialConflicto("L-3", conCostoIngreso))
    }

    @Test
    fun `lote fisico sin costo no da conflicto`() {
        val existentes = mapOf("L-4" to lote("L-4"))
        assertNull(
            "Un lote sin factura ni costo se puede ingresar fisicamente",
            obtenerLoteComercialConflicto("L-4", existentes)
        )
    }

    @Test
    fun `busqueda ignora mayusculas y espacios`() {
        val existentes = mapOf("L-5" to lote("L-5", nroFactura = "F005-0001"))
        assertNotNull(obtenerLoteComercialConflicto("  l-5 ", existentes))
    }

    @Test
    fun `lote vacio nunca da conflicto`() {
        assertNull(obtenerLoteComercialConflicto("", mapOf("L-6" to lote("L-6", nroFactura = "F-006"))))
    }

    @Test
    fun `la sugerencia de lote no existe en el inventario`() {
        val existentes = mapOf(
            "LOTE-MUESTRA" to lote("LOTE-MUESTRA"),
            "LOTE-M" to lote("LOTE-M"),
            "LOTE-M2" to lote("LOTE-M2")
        )
        val sugerida = sugerirLoteNoComercialUnico("LOTE", existentes)
        assertTrue(
            "La sugerencia no puede repetir un lote existente: $sugerida",
            existentes.keys.none { it.equals(sugerida, ignoreCase = true) }
        )
        assertTrue("La sugerencia debe conservar el prefijo", sugerida.startsWith("LOTE"))
    }

    @Test
    fun `la sugerencia respeta el prefijo escrito`() {
        val sugerida = sugerirLoteNoComercialUnico("ABC-2028", emptyMap())
        assertTrue("La sugerencia debe conservar el prefijo: $sugerida", sugerida.startsWith("ABC-2028"))
    }

    @Test
    fun `sin prefijo la sugerencia usa un nombre generico`() {
        val sugerida = sugerirLoteNoComercialUnico("", emptyMap())
        assertTrue("La sugerencia nunca va vacia: $sugerida", sugerida.isNotBlank())
    }

    @Test
    fun `el mismo lote se reconoce sin importar mayusculas ni espacios`() {
        val existentes = mapOf("L-7" to lote("LOT-7"))

        assertEquals("LOT-7", buscarLotePorNumero("  lot-7 ", existentes)?.numero)
    }

    @Test
    fun `un lote nuevo no coincide con ninguno`() {
        val existentes = mapOf("L-8" to lote("LOT-8"))

        assertNull(buscarLotePorNumero("LOT-9", existentes))
        assertNull(buscarLotePorNumero("", existentes))
    }
}
