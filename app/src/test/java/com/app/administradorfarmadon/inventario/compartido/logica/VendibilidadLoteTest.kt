package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Pruebas de la regla única de venta de un lote.
 *
 * La caja, la ficha y la prioridad de lote comparten este criterio: una muestra
 * o un lote sin costo no se vende, aunque venza antes que los demás. Si la caja
 * rechaza un lote, la pantalla no puede anunciarlo como el que sale primero.
 */
class VendibilidadLoteTest {

    private val formato = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val hoy = LocalDate.now()

    private fun lote(
        numero: String,
        diasOffset: Long,
        cantidad: Double = 10.0,
        cantidadBloqueada: Double = 0.0,
        costo: Double = 5.0,
        noValorizado: Boolean = false
    ) = LoteProducto(
        loteId = numero,
        numero = numero,
        vencimiento = hoy.plusDays(diasOffset).format(formato),
        cantidad = cantidad,
        cantidadBloqueada = cantidadBloqueada,
        costoCompraUnitario = costo,
        costoUltimoIngreso = costo,
        noValorizado = noValorizado
    )

    @Test
    fun `una muestra con vencimiento cercano no se vende`() {
        val muestra = lote("MUESTRA", 5, costo = 0.0, noValorizado = true)

        assertFalse(VendibilidadLote.esVendible(muestra))
        assertEquals(VendibilidadLote.MOTIVO_MUESTRA, VendibilidadLote.motivoNoVendible(muestra))
    }

    @Test
    fun `un lote comercial con costo si se vende`() {
        val comercial = lote("COMERCIAL", 30)

        assertTrue(VendibilidadLote.esVendible(comercial))
        assertNull(VendibilidadLote.motivoNoVendible(comercial))
    }

    @Test
    fun `un lote sin costo propio se vende con el costo de referencia del producto`() {
        val sinCosto = lote("SIN-COSTO", 5, costo = 0.0)

        assertFalse("Sin referencia no hay forma de valorizar la salida", VendibilidadLote.esVendible(sinCosto))
        assertEquals(VendibilidadLote.MOTIVO_SIN_COSTO, VendibilidadLote.motivoNoVendible(sinCosto))
        assertTrue(
            "Con costo de referencia del producto la caja sí lo vende",
            VendibilidadLote.esVendible(sinCosto, precioCompraReferencia = 3.50)
        )
    }

    @Test
    fun `un lote vencido no se vende aunque tenga costo`() {
        val vencido = lote("VENCIDO", -10)

        assertFalse(VendibilidadLote.esVendible(vencido))
        assertEquals("Vencido", VendibilidadLote.motivoNoVendible(vencido))
    }

    @Test
    fun `un lote sin existencia no se vende`() {
        val vacio = lote("VACIO", 30, cantidad = 0.0)

        assertFalse(VendibilidadLote.esVendible(vacio))
        assertEquals("Sin stock", VendibilidadLote.motivoNoVendible(vacio))
    }

    @Test
    fun `un lote totalmente retenido se explica como cuarentena`() {
        val retenido = lote("RETENIDO", 30, cantidad = 0.0, cantidadBloqueada = 4.0)

        assertFalse(VendibilidadLote.esVendible(retenido))
        assertEquals("En cuarentena", VendibilidadLote.motivoNoVendible(retenido))
    }

    @Test
    fun `un lote lejano pero vigente sigue siendo vendible`() {
        val lejano = lote("LEJANO", 365)

        assertTrue(VendibilidadLote.estaVigente(lejano))
        assertTrue(VendibilidadLote.esVendible(lejano))
    }
}
