package com.app.administradorfarmadon.compras.datos

import com.app.administradorfarmadon.compras.modelo.ItemPedidoCompra
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.fail
import org.junit.Test

class PedidoCompraEnvioIdempotenciaTest {

    private fun crearMockSnap(
        estado: String = "ENVIADO",
        ticketsPrevios: List<String> = emptyList(),
        items: List<Map<String, Any>> = listOf(
            mapOf(
                "productoId" to "prod-1",
                "productoNombre" to "Paracetamol",
                "cantidad" to 5L,
                "cantidadRecibida" to 0L,
                "precioCompra" to 1.5
            )
        )
    ): DocumentSnapshot {
        val snap = mockk<DocumentSnapshot>(relaxed = true)
        every { snap.exists() } returns true
        every { snap.id } returns "ped-123"
        every { snap.getString("numeroOrden") } returns "ORD-0001"
        every { snap.getString("estado") } returns estado
        every { snap.getString("proveedorId") } returns "prov-1"
        every { snap.getString("proveedorNombre") } returns "Droguería Test"
        every { snap.getString("proveedorRuc") } returns "20100000001"
        every { snap.getString("proveedorTelefono") } returns "999888777"
        every { snap.getLong("fechaCreacion") } returns 1000L
        every { snap.getLong("fechaEnvio") } returns 1000L
        every { snap.getString("usuarioEmisor") } returns "Admin"
        every { snap.get("ticketsConsolidacion") } returns ticketsPrevios
        every { snap.get("items") } returns items
        every { snap.get("recepciones") } returns emptyList<Any>()
        every { snap.get("bitacora") } returns emptyList<Any>()
        return snap
    }

    @Test
    fun ticketYaProcesadoConPendientesLanzaExcepcionTipada() {
        val firestore = mockk<FirebaseFirestore>()
        val repo = PedidoCompraRepository(firestore)
        val tx = mockk<Transaction>(relaxed = true)
        val docRef = mockk<DocumentReference>()
        val snap = crearMockSnap(ticketsPrevios = listOf("ticket-abc-123"))

        val itemsNuevos = listOf(
            ItemPedidoCompra(
                productoId = "prod-1",
                productoNombre = "Paracetamol",
                cantidad = 3,
                precioCompra = 1.5
            )
        )

        try {
            repo.consolidarItemsEnTransaccion(
                tx = tx,
                docRef = docRef,
                snap = snap,
                nuevosItems = itemsNuevos,
                usuarioNombre = "Admin",
                ticketId = "ticket-abc-123"
            )
            fail("Debió lanzar TicketYaProcesadoConPendientesException")
        } catch (e: TicketYaProcesadoConPendientesException) {
            assertEquals("ticket-abc-123", e.ticketId)
            assertEquals("ORD-0001", e.numeroOrden)
            assertEquals(1, e.itemsPendientes)
        }
    }

    @Test
    fun ticketYaProcesadoConCarritoVacioEsIdempotenteExitoso() {
        val firestore = mockk<FirebaseFirestore>()
        val repo = PedidoCompraRepository(firestore)
        val tx = mockk<Transaction>(relaxed = true)
        val docRef = mockk<DocumentReference>()
        val snap = crearMockSnap(ticketsPrevios = listOf("ticket-abc-123"))

        val resultado = repo.consolidarItemsEnTransaccion(
            tx = tx,
            docRef = docRef,
            snap = snap,
            nuevosItems = emptyList(), // Carrito vacío en reintento
            usuarioNombre = "Admin",
            ticketId = "ticket-abc-123"
        )

        assertNotNull(resultado)
        assertEquals("ORD-0001", resultado.numeroOrden)
        assertEquals(1, resultado.items.size)
        assertEquals(5, resultado.items.first().cantidad)
    }

    @Test
    fun comprobarExisteCarritoSinSesionRetornaNoSePudoVerificar() = runBlocking {
        val firestore = mockk<FirebaseFirestore>()
        val repo = PedidoCompraRepository(firestore)

        val resultado = repo.comprobarExisteCarrito(
            proveedorNombre = "Proveedor Test",
            farmaciaIdParam = null,
            sucursalIdParam = null
        )

        // Sin sesión ni parámetros de sede, jamás debe retornar falso inventado
        assertEquals(ResultadoExisteCarrito.NO_SE_PUDO_VERIFICAR, resultado)
    }
}
