package com.app.administradorfarmadon.configuracion.pos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.configuracion.pos.datos.PosConfigRepository
import app.cash.turbine.test
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.EventListener
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Verdad de la lectura de reglas del POS (R19 / F6).
 *
 * Regla que protege: un fallo REAL de lectura (red/permiso/servidor) NO puede
 * disfrazarse de "sede sin configuración". Cubre los DOS caminos que usan las
 * pantallas:
 * - Lectura PUNTUAL [obtener]: la usan venta/caja al mover dinero.
 * - Escucha EN VIVO [observar]: la usan las pantallas de Ventas y Devoluciones.
 * En ambos, un error debe propagarse con su causa real; un documento inexistente
 * es vacío real (borrador), que no es un error.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PosConfigLecturaTest {

    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)
    private val posConfigRef = mockk<DocumentReference>(relaxed = true)

    // Callback capturado de addSnapshotListener para disparar la escucha en vivo.
    private var listener: EventListener<DocumentSnapshot>? = null

    @Before
    fun setUp() {
        SessionManager.testClienteId = "FARMACIA_TEST"
        SessionManager.testSucursalId = "SUCURSAL_CENTRAL"

        val catalogosCol = mockk<CollectionReference>(relaxed = true) {
            every { document("posConfig") } returns posConfigRef
        }
        val sucursalDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("catalogos") } returns catalogosCol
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
        every { posConfigRef.addSnapshotListener(any<EventListener<DocumentSnapshot>>()) } answers {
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
    fun `documento inexistente es vacio real y devuelve borrador sin lanzar`() = runBlocking {
        val snapInexistente = mockk<DocumentSnapshot>(relaxed = true) {
            every { exists() } returns false
        }
        every { posConfigRef.get() } returns Tasks.forResult(snapInexistente)

        val repo = PosConfigRepository(mockDb)
        val cfg = repo.obtener("SUCURSAL_CENTRAL")

        // Vacío REAL: no es error, la sede simplemente no guardó reglas todavía.
        assertFalse(cfg.existeEnServidor)
        assertTrue(cfg.esBorrador)
        assertFalse(cfg.estaVigente)
    }

    @Test
    fun `documento existente se mapea como vigente`() = runBlocking {
        val snapExistente = mockk<DocumentSnapshot>(relaxed = true) {
            every { exists() } returns true
            every { data } returns mapOf(
                "esBorrador" to false,
                "descuento" to mapOf("maxPct" to 15.0, "maxMonto" to 80.0)
            )
        }
        every { posConfigRef.get() } returns Tasks.forResult(snapExistente)

        val repo = PosConfigRepository(mockDb)
        val cfg = repo.obtener("SUCURSAL_CENTRAL")

        assertTrue(cfg.existeEnServidor)
        assertFalse(cfg.esBorrador)
        assertTrue(cfg.estaVigente)
        assertTrue(cfg.descuento.maxPct == 15.0)
    }

    @Test
    fun `fallo real de lectura se propaga y no se disfraza de vacio`() {
        every { posConfigRef.get() } returns Tasks.forException(RuntimeException("UNAVAILABLE: sin red"))

        val repo = PosConfigRepository(mockDb)
        var sePropago = false
        try {
            runBlocking { repo.obtener("SUCURSAL_CENTRAL") }
        } catch (e: Exception) {
            sePropago = e.message?.contains("UNAVAILABLE") == true
        }
        // R19/F6: el error sube con su causa real; no se convierte en borrador ni éxito.
        assertTrue(sePropago)
    }

    // ───────────── Escucha EN VIVO (observar): la usan Ventas y Devoluciones ─────────────

    @Test
    fun `observar emite borrador cuando el documento no existe`() = runTest {
        val snapInexistente = mockk<DocumentSnapshot>(relaxed = true) {
            every { exists() } returns false
        }

        val repo = PosConfigRepository(mockDb)
        repo.observar("SUCURSAL_CENTRAL").test {
            // Al suscribirse, observar() ya llamó a addSnapshotListener: disparamos el
            // primer snapshot (documento inexistente = vacío real, NO es error).
            listener?.onEvent(snapInexistente, null)
            val cfg = awaitItem()
            assertFalse(cfg.existeEnServidor)
            assertTrue(cfg.esBorrador)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `observar propaga el error real del listener en vez de emitir vacio`() = runTest {
        val repo = PosConfigRepository(mockDb)
        repo.observar("SUCURSAL_CENTRAL").test {
            // Fallo real de red/permiso: el listener entrega el error. observar() hace
            // close(err), así que el Flow falla con esa causa (R19/F6): las pantallas lo
            // muestran con su Reintentar en vez de un "sin configuración" falso.
            val err = mockk<FirebaseFirestoreException>(relaxed = true) {
                every { message } returns "PERMISSION_DENIED"
            }
            listener?.onEvent(null, err)
            val error = awaitError()
            assertTrue(error is FirebaseFirestoreException)
            assertTrue((error as FirebaseFirestoreException).message?.contains("PERMISSION_DENIED") == true)
        }
    }
}
