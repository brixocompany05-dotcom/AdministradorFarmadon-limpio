package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.compras.modelo.ItemPedidoCompra
import com.app.administradorfarmadon.compras.modelo.ItemRecepcionEntrega
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.modelo.RecepcionEntrega
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias puras para la lógica de búsqueda en el historial por comprobante y proveedor (R11, R18).
 * Sin Firebase ni emuladores: verificación determinista y aislada.
 */
class BusquedaHistorialLogicaTest {

    @Test
    fun `normalizarQueryProveedor capitaliza primera letra cuando viene en minusculas`() {
        assertEquals("Kia", normalizarQueryProveedor("kia"))
        assertEquals("Kia", normalizarQueryProveedor("Kia"))
        assertEquals("Drogueria", normalizarQueryProveedor("drogueria"))
        assertEquals("Droguería Los Andes", normalizarQueryProveedor("  droguería Los Andes  "))
        assertEquals("Bayer", normalizarQueryProveedor("Bayer"))
        assertEquals("", normalizarQueryProveedor("   "))
    }

    @Test
    fun `coincideBusquedaHistorialPorComprobanteYProveedor encuentra por orden, RUC, comprobante o proveedor`() {
        val pedido = PedidoCompra(
            id = "p1",
            numeroOrden = "ORD-2026-9999",
            proveedorNombre = "Farmacéutica del Sur",
            proveedorRuc = "20123456789",
            recepciones = listOf(
                RecepcionEntrega(
                    id = "r1",
                    numeroFactura = "F001-000456",
                    facturaId = "fac-uuid-1234"
                )
            )
        )

        // Coincide por numeroFactura (prefijo, mayúscula o minúscula)
        assertTrue(coincideBusquedaHistorialPorComprobanteYProveedor(pedido, "F001"))
        assertTrue(coincideBusquedaHistorialPorComprobanteYProveedor(pedido, "f001-000456"))
        assertTrue(coincideBusquedaHistorialPorComprobanteYProveedor(pedido, "000456"))

        // Coincide por facturaId
        assertTrue(coincideBusquedaHistorialPorComprobanteYProveedor(pedido, "fac-uuid"))
        assertTrue(coincideBusquedaHistorialPorComprobanteYProveedor(pedido, "1234"))

        // Coincide por proveedor, sin importar tildes ni orden de las palabras
        assertTrue(coincideBusquedaHistorialPorComprobanteYProveedor(pedido, "Farmacéutica"))
        assertTrue(coincideBusquedaHistorialPorComprobanteYProveedor(pedido, "farmaceutica"))
        assertTrue(coincideBusquedaHistorialPorComprobanteYProveedor(pedido, "del sur"))
        assertTrue(coincideBusquedaHistorialPorComprobanteYProveedor(pedido, "sur farmaceutica"))

        // Coincide por N° de orden (la tarjeta lo muestra como identificador principal)
        assertTrue(coincideBusquedaHistorialPorComprobanteYProveedor(pedido, "ORD-2026-9999"))
        assertTrue(coincideBusquedaHistorialPorComprobanteYProveedor(pedido, "ord-2026"))
        assertTrue(coincideBusquedaHistorialPorComprobanteYProveedor(pedido, "9999"))

        // Coincide por RUC
        assertTrue(coincideBusquedaHistorialPorComprobanteYProveedor(pedido, "20123456789"))
        assertTrue(coincideBusquedaHistorialPorComprobanteYProveedor(pedido, "201234"))

        // Consulta en blanco coincide siempre
        assertTrue(coincideBusquedaHistorialPorComprobanteYProveedor(pedido, ""))
        assertTrue(coincideBusquedaHistorialPorComprobanteYProveedor(pedido, "   "))

        // No coincide con texto ajeno
        assertFalse(coincideBusquedaHistorialPorComprobanteYProveedor(pedido, "Bayer"))
    }

    @Test
    fun `coincideBusquedaHistorialPorComprobanteYProveedor ignora lotes de producto`() {
        val pedido = PedidoCompra(
            id = "p1",
            proveedorNombre = "Laboratorios Bagó",
            items = listOf(ItemPedidoCompra(productoId = "prod-1", productoNombre = "Ibuprofeno")),
            recepciones = listOf(
                RecepcionEntrega(
                    id = "r1",
                    numeroFactura = "FACT-001",
                    items = listOf(ItemRecepcionEntrega(productoId = "prod-1", loteNumero = "LOTE-XYZ-999"))
                )
            )
        )

        // Encuentra comprobante y proveedor
        assertTrue(coincideBusquedaHistorialPorComprobanteYProveedor(pedido, "FACT-001"))
        assertTrue(coincideBusquedaHistorialPorComprobanteYProveedor(pedido, "Bagó"))

        // Ignora lotes
        assertFalse(coincideBusquedaHistorialPorComprobanteYProveedor(pedido, "LOTE-XYZ-999"))
        assertFalse(coincideBusquedaHistorialPorComprobanteYProveedor(pedido, "XYZ"))
    }

    @Test
    fun `combinarResultadosBusquedaHistorial filtra y elimina duplicados por id`() {
        val p1 = PedidoCompra(
            id = "p1",
            proveedorNombre = "Droguería A",
            fechaEmisionMs = 1000L,
            recepciones = listOf(RecepcionEntrega(numeroFactura = "F-01"))
        )
        val p1Dup = PedidoCompra(
            id = "p1",
            proveedorNombre = "Droguería A",
            fechaEmisionMs = 1000L,
            recepciones = listOf(RecepcionEntrega(numeroFactura = "F-01"))
        )
        val p2 = PedidoCompra(
            id = "p2",
            proveedorNombre = "Distribuidora B",
            fechaEmisionMs = 2000L,
            recepciones = listOf(RecepcionEntrega(numeroFactura = "F-02"))
        )

        val resultado = combinarResultadosBusquedaHistorial(listOf(p1, p1Dup, p2), query = "F-0", limite = 50)
        assertEquals(2, resultado.size)
        assertEquals("p2", resultado[0].id)
        assertEquals("p1", resultado[1].id)
    }

    @Test
    fun `combinarResultadosBusquedaHistorial ordena por fecha descendente y desempata por id ascendente`() {
        val pA = PedidoCompra(id = "a", proveedorNombre = "Bayer", fechaEmisionMs = 5000L)
        val pB = PedidoCompra(id = "b", proveedorNombre = "Bayer", fechaEmisionMs = 5000L)
        val pC = PedidoCompra(id = "c", proveedorNombre = "Bayer", fechaEmisionMs = 8000L)

        val resultado = combinarResultadosBusquedaHistorial(listOf(pB, pA, pC), query = "Bayer", limite = 50)
        assertEquals(listOf("c", "a", "b"), resultado.map { it.id })
    }

    @Test
    fun `combinarResultadosBusquedaHistorial acota al limite pedido`() {
        val pedidos = (1..60).map {
            PedidoCompra(
                id = "p$it",
                proveedorNombre = "Proveedor Universal",
                fechaEmisionMs = it.toLong()
            )
        }
        val resultado = combinarResultadosBusquedaHistorial(pedidos, query = "Universal", limite = 50)
        assertEquals(50, resultado.size)
        assertEquals("p60", resultado.first().id)
    }

    @Test
    fun `combinarResultadosBusquedaHistorial con limite cero o negativo devuelve lista vacia`() {
        val p = PedidoCompra(id = "p1", proveedorNombre = "Bayer", fechaEmisionMs = 100L)
        assertTrue(combinarResultadosBusquedaHistorial(listOf(p), query = "Bayer", limite = 0).isEmpty())
        assertTrue(combinarResultadosBusquedaHistorial(listOf(p), query = "Bayer", limite = -5).isEmpty())
    }
}
