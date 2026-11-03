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
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Ventana de 30 días del Kardex (R3).
 *
 * La Analítica de demanda y el reporte de Mermas no pueden mirar "las últimas
 * 200 filas": un producto estrella llena esa página en cinco días y las tres
 * semanas anteriores salían en cero. La consulta tiene que cortar por FECHA.
 */
class VentanaKardexTest {

    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)

    // Callback capturado de addSnapshotListener para disparar la escucha en vivo.
    private var listener: EventListener<QuerySnapshot>? = null
    private lateinit var consultaVentana: Query

    /** Inicio de la ventana que el ViewModel pide (treinta días atrás). */
    private val desdeMs = 1_700_000_000_000L

    @Before
    fun setUp() {
        SessionManager.testClienteId = "FARMACIA_TEST"
        SessionManager.testSucursalId = "SUCURSAL_CENTRAL"

        val consultaFinal = mockk<Query>(relaxed = true)
        val consultaOrdenada = mockk<Query>(relaxed = true) {
            every { limit(ProductoDetalleLecturaRepository.TOPE_VENTANA_MOVIMIENTOS) } returns consultaFinal
        }
        consultaVentana = mockk(relaxed = true) {
            every { orderBy("fechaMs", Query.Direction.DESCENDING) } returns consultaOrdenada
        }
        val consultaProducto = mockk<Query>(relaxed = true) {
            every { whereGreaterThanOrEqualTo("fechaMs", desdeMs) } returns consultaVentana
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
    fun laConsultaCortaPorFechaYNoPorCantidadDeFilas() = runTest {
        val repo = ProductoDetalleLecturaRepository(mockDb)

        repo.observarMovimientosVentana("FARMACIA_TEST", "P1", desdeMs).test {
            // El corazón del arreglo: el filtro es fecha >= inicio del mes.
            verify { consultaVentana.orderBy("fechaMs", Query.Direction.DESCENDING) }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun snapshotValidoEmiteLasFilasDelMes() = runTest {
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
        repo.observarMovimientosVentana("FARMACIA_TEST", "P1", desdeMs).test {
            listener?.onEvent(snap, null)
            val lista = awaitItem()
            assertEquals(1, lista.size)
            assertEquals("VENTA", lista.first().tipo)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun redCaida_esperaYNoPintaUnMesVacio() = runTest {
        val doc = mockk<QueryDocumentSnapshot>(relaxed = true) {
            every { id } returns "m1"
            every { getString("tipo") } returns "VENTA"
            every { getDouble("cantidad") } returns 1.0
            every { getDouble("cantidadTotal") } returns 1.0
        }
        val snap = mockk<QuerySnapshot>(relaxed = true) {
            every { documents } returns listOf(doc)
        }

        val repo = ProductoDetalleLecturaRepository(mockDb)
        repo.observarMovimientosVentana("FARMACIA_TEST", "P1", desdeMs).test {
            listener?.onEvent(
                null,
                FirebaseFirestoreException("UNAVAILABLE: sin red", FirebaseFirestoreException.Code.UNAVAILABLE)
            )
            // No se emite nada: el mes no se declara vacío por un corte de red (F11/R10).
            expectNoEvents()

            // Cuando vuelve la red, el mes llega completo.
            listener?.onEvent(snap, null)
            assertEquals(1, awaitItem().size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun errorRealCierraConSuCausa() = runTest {
        val repo = ProductoDetalleLecturaRepository(mockDb)
        repo.observarMovimientosVentana("FARMACIA_TEST", "P1", desdeMs).test {
            listener?.onEvent(
                null,
                FirebaseFirestoreException("PERMISSION_DENIED: no autorizado", FirebaseFirestoreException.Code.PERMISSION_DENIED)
            )
            val error = awaitError()
            assertTrue(error is FirebaseFirestoreException)
            assertTrue(error.message?.contains("PERMISSION_DENIED") == true)
        }
    }
}
