package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos

import app.cash.turbine.test
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.EventListener
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QueryDocumentSnapshot
import com.google.firebase.firestore.QuerySnapshot
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Error honesto del historial en vivo (lote1, corrección 3).
 *
 * Regla que protege (R19/F6, igual que sus pantallas hermanas): un fallo real de
 * red al escuchar el kardex cierra con el error, jamás se pinta como lista vacía.
 */
class KardexErrorHonestoTest {

    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)

    // Callback capturado de addSnapshotListener para disparar la escucha en vivo.
    private var listener: EventListener<QuerySnapshot>? = null

    @Before
    fun setUp() {
        SessionManager.testClienteId = "FARMACIA_TEST"
        SessionManager.testSucursalId = "SUCURSAL_CENTRAL"

        val consultaFinal = mockk<Query>(relaxed = true)
        val consultaOrdenada = mockk<Query>(relaxed = true) {
            every { limit(200) } returns consultaFinal
        }
        val consultaProducto = mockk<Query>(relaxed = true) {
            every { orderBy("fechaMs", Query.Direction.DESCENDING) } returns consultaOrdenada
        }
        val movimientosCol = mockk<CollectionReference>(relaxed = true) {
            every { whereEqualTo("productoId", "P1") } returns consultaProducto
        }
        val sucursalDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("movimientos") } returns movimientosCol
        }
        val sucursalesCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns sucursalDoc
        }
        val farmaciaDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("sucursales") } returns sucursalesCol
        }
        val farmaciasCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns farmaciaDoc
        }
        val appDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("farmacias") } returns farmaciasCol
        }
        val farmaciappCol = mockk<CollectionReference>(relaxed = true) {
            every { document("app") } returns appDoc
        }
        every { mockDb.collection("farmaciapp") } returns farmaciappCol

        // La escucha en vivo registra un listener: lo capturamos para dispararlo.
        every { consultaFinal.addSnapshotListener(any<EventListener<QuerySnapshot>>()) } answers {
            listener = firstArg()
            mockk<ListenerRegistration>(relaxed = true)
        }
    }

    @After
    fun tearDown() {
        SessionManager.testClienteId = null
        SessionManager.testSucursalId = null
        listener = null
    }

    @Test
    fun `error de red cierra con error y no emite lista vacia`() = runTest {
        val repo = ProductoDetalleLecturaRepository(mockDb)
        repo.observarMovimientosProducto("FARMACIA_TEST", "P1").test {
            // Fallo fatal: el listener entrega el error. observarMovimientosProducto
            // hace close(error), así que el Flow falla con esa causa (R19/F6): la pantalla
            // lo muestra con su Reintentar en vez de un kardex "VACÍO" falso.
            listener?.onEvent(
                null,
                FirebaseFirestoreException("PERMISSION_DENIED: no autorizado", FirebaseFirestoreException.Code.PERMISSION_DENIED)
            )
            val error = awaitError()
            assertTrue(error is FirebaseFirestoreException)
            assertTrue(error.message?.contains("PERMISSION_DENIED") == true)
        }
    }

    @Test
    fun `snapshot valido emite movimientos mapeados`() = runTest {
        val doc = mockk<QueryDocumentSnapshot>(relaxed = true) {
            every { id } returns "m1"
            every { getString("tipo") } returns "VENTA"
            every { getDouble("cantidad") } returns 2.0
            every { getDouble("cantidadTotal") } returns 2.0
        }
        val snap = mockk<QuerySnapshot>(relaxed = true) {
            every { documents } returns listOf(doc)
        }

        val repo = ProductoDetalleLecturaRepository(mockDb)
        repo.observarMovimientosProducto("FARMACIA_TEST", "P1").test {
            listener?.onEvent(snap, null)
            val lista = awaitItem()
            assertEquals(1, lista.size)
            assertEquals("VENTA", lista.first().tipo)
            assertEquals(2.0, lista.first().cantidad, 0.0)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `ids vacios emiten vacio y cierran`() = runTest {
        val repo = ProductoDetalleLecturaRepository(mockDb)
        repo.observarMovimientosProducto("", "P1").test {
            assertTrue(awaitItem().isEmpty())
            awaitComplete()
        }
    }
}
