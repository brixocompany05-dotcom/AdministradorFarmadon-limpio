package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.compras.modelo.ItemRecepcionEntrega
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.modelo.RecepcionEntrega
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.ItemFacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.RevisionConciliacion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fase 3.1: la lista de pendientes es lógica pura sobre datos ya cargados.
 * Sin mocks, sin Firestore.
 */
class PendientesConciliacionTest {

    private fun factura(
        id: String = "PROV-1__F-001",
        numero: String = "F-001",
        proveedorId: String = "PROV-1",
        montoTotal: Double = 1000.0,
        items: List<ItemFacturaCompra> = listOf(
            ItemFacturaCompra(productoId = "p-1", costoTotal = 600.0),
            ItemFacturaCompra(productoId = "p-2", costoTotal = 600.0)
        ),
        montoAcumulado: Double = 0.0,
        estadoPago: String = "PENDIENTE",
        revision: RevisionConciliacion? = null
    ) = FacturaCompra(
        id = id,
        numeroFactura = numero,
        proveedorId = proveedorId,
        proveedorNombre = "Farmacity",
        montoTotal = montoTotal,
        montoAcumulado = montoAcumulado,
        items = items,
        estadoPago = estadoPago,
        revision = revision
    )

    private fun recepcion(
        facturaId: String = "PROV-1__F-001",
        numero: String = "F-001",
        causa: String = "COSTO_MAL_CAPTURADO",
        detalle: String = "Costo mal digitado",
        usuario: String = "Ana",
        fecha: String = "14/03/2026 09:12"
    ) = RecepcionEntrega(
        id = "rec-1",
        numeroFactura = numero,
        facturaId = facturaId,
        causaDiferencia = causa,
        detalleDiferencia = detalle,
        usuarioNombre = usuario,
        fechaLegible = fecha,
        fechaMs = 1L,
        items = listOf(ItemRecepcionEntrega(productoId = "p-1", costoTotalReal = 1200.0))
    )

    private fun pedido(
        id: String = "ped-1",
        proveedorId: String = "PROV-1",
        recepciones: List<RecepcionEntrega> = listOf(recepcion())
    ) = PedidoCompra(id = id, proveedorId = proveedorId, recepciones = recepciones)

    @Test
    fun `exceso con causa lista con cifras y atribucion`() {
        val rows = listarPendientesConciliacion(
            facturas = listOf(factura()),
            pedidos = listOf(pedido())
        )
        assertEquals(1, rows.size)
        val row = rows[0]
        assertEquals(1200.0, row.recibido, 0.001)
        assertEquals(200.0, row.exceso, 0.001)
        assertEquals(0.0, row.faltaPorRecibir, 0.001)
        assertFalse(row.sinTotalPapel)
        assertEquals("COSTO_MAL_CAPTURADO", row.causa)
        assertEquals("Ana", row.anotadoPor)
        assertEquals("14/03/2026 09:12", row.fechaAnotado)
    }

    @Test
    fun `falta por recibir lista sin causa`() {
        val rows = listarPendientesConciliacion(
            facturas = listOf(
                factura(items = listOf(ItemFacturaCompra(productoId = "p-1", costoTotal = 300.0)))
            ),
            pedidos = listOf(pedido(recepciones = emptyList()))
        )
        assertEquals(1, rows.size)
        assertEquals(700.0, rows[0].faltaPorRecibir, 0.001)
        assertEquals(0.0, rows[0].exceso, 0.001)
        assertEquals("", rows[0].causa)
    }

    @Test
    fun `lo que cuadra no lista`() {
        val rows = listarPendientesConciliacion(
            facturas = listOf(
                factura(items = listOf(ItemFacturaCompra(productoId = "p-1", costoTotal = 1000.0)))
            ),
            pedidos = listOf(pedido(recepciones = emptyList()))
        )
        assertTrue(rows.isEmpty())
    }

    @Test
    fun `sin total lista como pendiente sin descuadre medible`() {
        val rows = listarPendientesConciliacion(
            facturas = listOf(factura(montoTotal = 0.0)),
            pedidos = listOf(pedido(recepciones = emptyList()))
        )
        assertEquals(1, rows.size)
        assertTrue(rows[0].sinTotalPapel)
        assertEquals(0.0, rows[0].exceso, 0.001)
        assertEquals(0.0, rows[0].faltaPorRecibir, 0.001)
    }

    @Test
    fun `revisada y anulada no listan`() {
        val rows = listarPendientesConciliacion(
            facturas = listOf(
                factura(id = "r1", numero = "F-R1", revision = RevisionConciliacion(revisadoPorNombre = "Jefe")),
                factura(id = "r2", numero = "F-R2", estadoPago = "ANULADA")
            ),
            pedidos = emptyList()
        )
        assertTrue(rows.isEmpty())
    }

    @Test
    fun `exceso legacy sin recepciones lista sin causa`() {
        val rows = listarPendientesConciliacion(
            facturas = listOf(
                factura(items = listOf(ItemFacturaCompra(productoId = "p-1", costoTotal = 1150.0)))
            ),
            pedidos = emptyList()
        )
        assertEquals(1, rows.size)
        assertEquals(150.0, rows[0].exceso, 0.001)
        assertEquals("", rows[0].causa)
    }

    @Test
    fun `join por numero y proveedor cuando no hay facturaId`() {
        val rows = listarPendientesConciliacion(
            facturas = listOf(
                factura(id = "PROV-2__F-045", numero = "F-045", proveedorId = "PROV-2")
            ),
            pedidos = listOf(
                pedido(
                    id = "ped-2",
                    proveedorId = "PROV-2",
                    recepciones = listOf(recepcion(facturaId = "", numero = "F-045", usuario = "Luis"))
                )
            )
        )
        assertEquals(1, rows.size)
        assertEquals("Luis", rows[0].anotadoPor)
    }

    @Test
    fun `orden exceso falta sintotal`() {
        val rows = listarPendientesConciliacion(
            facturas = listOf(
                factura(id = "s", numero = "F-S", montoTotal = 0.0),
                factura(id = "f", numero = "F-F", items = listOf(ItemFacturaCompra(productoId = "p-1", costoTotal = 300.0))),
                factura(id = "e", numero = "F-E")
            ),
            pedidos = emptyList()
        )
        assertEquals(listOf("F-E", "F-F", "F-S"), rows.map { it.factura.numeroFactura })
    }

    @Test
    fun `diferencia nueva despues de revisar vuelve a la lista`() {
        // Papel 1000, recibido 1150 (600 viejos + 550 que entraron hoy).
        // Revisada hace tiempo: la diferencia es nueva y vuelve a la lista.
        val facturaConRevisionVieja = factura(
            id = "prov__F-1", numero = "F-1", proveedorId = "prov",
            items = listOf(ItemFacturaCompra(productoId = "p-1", costoTotal = 1150.0)),
            revision = RevisionConciliacion(
                revisadoPorNombre = "Ana", revisadoPorEmail = "ana@x.com",
                fechaLegible = "01/03/2026 10:00", fechaMs = 1_000_000L
            )
        )
        val pedidoConEntregaNueva = pedido(
            id = "ped-9", proveedorId = "prov",
            recepciones = listOf(
                recepcion(
                    facturaId = "prov__F-1", numero = "F-1", causa = "",
                    usuario = "Luis", fecha = "08/03/2026 09:00"
                ).copy(fechaMs = 2_000_000L)
            )
        )
        val lista = listarPendientesConciliacion(
            facturas = listOf(facturaConRevisionVieja),
            pedidos = listOf(pedidoConEntregaNueva)
        )
        assertTrue("La diferencia nueva debe volver a la lista", lista.isNotEmpty())
        assertEquals(150.0, lista[0].exceso, 0.001)
    }

    @Test
    fun `revision posterior a la entrega saca de la lista`() {
        // Misma diferencia, pero revisada DESPUÉS de la última entrega:
        // alguien ya miró esto y no se lista.
        val facturaRevisadaHoy = factura(
            id = "prov__F-1", numero = "F-1", proveedorId = "prov",
            items = listOf(ItemFacturaCompra(productoId = "p-1", costoTotal = 1150.0)),
            revision = RevisionConciliacion(
                revisadoPorNombre = "Ana", revisadoPorEmail = "ana@x.com",
                fechaLegible = "08/03/2026 18:00", fechaMs = 3_000_000L
            )
        )
        val pedidoConEntregaVieja = pedido(
            id = "ped-9", proveedorId = "prov",
            recepciones = listOf(
                recepcion(
                    facturaId = "prov__F-1", numero = "F-1", causa = "",
                    usuario = "Luis", fecha = "08/03/2026 09:00"
                ).copy(fechaMs = 2_000_000L)
            )
        )
        val lista = listarPendientesConciliacion(
            facturas = listOf(facturaRevisadaHoy),
            pedidos = listOf(pedidoConEntregaVieja)
        )
        assertTrue("Lo ya revisado no se lista", lista.isEmpty())
    }

    @Test
    fun `revision sin entregas sigue valiendo`() {
        // Exceso legacy solo en el documento, sin entregas cargadas:
        // no hay fecha con qué comparar y la revisión vale.
        val rows = listarPendientesConciliacion(
            facturas = listOf(
                factura(
                    items = listOf(ItemFacturaCompra(productoId = "p-1", costoTotal = 1150.0)),
                    revision = RevisionConciliacion(revisadoPorNombre = "Jefe")
                )
            ),
            pedidos = emptyList()
        )
        assertTrue(rows.isEmpty())
    }
}
