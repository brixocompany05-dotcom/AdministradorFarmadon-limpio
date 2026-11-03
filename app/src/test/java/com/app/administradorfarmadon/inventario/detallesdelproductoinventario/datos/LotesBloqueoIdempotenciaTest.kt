package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Cuarentena y corrección de vencimiento con ticket único (R9).
 *
 * Repetir la misma operación con el mismo ticket (corte de red, doble
 * toque) no mueve el stock dos veces ni escribe kardex duplicado: el
 * segundo intento responde éxito sin tocar nada.
 */
class LotesBloqueoIdempotenciaTest {

    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)
    private val mockTx = mockk<Transaction>(relaxed = true)

    private val mockOpRef = mockk<DocumentReference>("opRef", relaxed = true)
    private val mockProductoRef = mockk<DocumentReference>("productoRef", relaxed = true)
    private val mockMovRef = mockk<DocumentReference>("movRef", relaxed = true)

    private var currentOpSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentProductoSnap: DocumentSnapshot = mockk(relaxed = true)

    @Before
    fun setUp() {
        SessionManager.testClienteId = "FARMACIA_TEST"
        SessionManager.testSucursalId = "SUCURSAL_CENTRAL"

        val mockOpCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockOpRef
        }
        val mockInventarioCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockProductoRef
        }
        val mockMovCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockMovRef
        }
        val mockSucursalDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("operaciones_compras") } returns mockOpCol
            every { collection("inventario") } returns mockInventarioCol
            every { collection("movimientos") } returns mockMovCol
        }
        val mockSucursalesCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockSucursalDoc
        }
        val mockFarmaciaDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("sucursales") } returns mockSucursalesCol
        }
        val mockFarmaciasCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockFarmaciaDoc
        }
        val mockAppDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("farmacias") } returns mockFarmaciasCol
        }
        val mockFarmaciappCol = mockk<CollectionReference>(relaxed = true) {
            every { document("app") } returns mockAppDoc
        }
        every { mockDb.collection("farmaciapp") } returns mockFarmaciappCol

        every { mockTx.get(mockOpRef) } answers { currentOpSnap }
        every { mockTx.get(mockProductoRef) } answers { currentProductoSnap }

        every { mockDb.runTransaction<Any>(any()) } answers {
            val func = firstArg<Transaction.Function<Any>>()
            try {
                Tasks.forResult(func.apply(mockTx))
            } catch (e: Exception) {
                Tasks.forException(e)
            }
        }
        currentOpSnap = mockk(relaxed = true) { every { exists() } returns false }
    }

    @After
    fun tearDown() {
        SessionManager.testClienteId = null
        SessionManager.testSucursalId = null
    }

    private fun fichaConLote(cantidad: Double, bloqueada: Double, vencimiento: String) {
        val snap = mockk<DocumentSnapshot>(relaxed = true)
        every { snap.exists() } returns true
        every { snap.getString("nombre") } returns "Amoxicilina"
        every { snap.getString("empaque") } returns "Caja"
        every { snap.getString("lotePrioritarioId") } returns ""
        every { snap.get("lotes") } returns mapOf(
            "LOT-10" to mapOf(
                "numero" to "LOT-10",
                "cantidad" to cantidad,
                "cantidadBloqueada" to bloqueada,
                "vencimiento" to vencimiento
            )
        )
        currentProductoSnap = snap
    }

    /** Lee la huella que el primer intento dejó en el journal. */
    private fun huellaDelJournal(): String {
        val captured = slot<Map<String, Any>>()
        verify { mockTx.set(mockOpRef, capture(captured)) }
        return captured.captured["huella"] as? String ?: ""
    }

    private fun journalYaAplicado(huella: String) {
        currentOpSnap = mockk(relaxed = true) {
            every { exists() } returns true
            every { getString("huella") } returns huella
        }
    }

    @Test
    fun cuarentena_repetidaConMismoTicket_mueveUnaSolaVez() = runBlocking {
        fichaConLote(cantidad = 10.0, bloqueada = 0.0, vencimiento = "12/2030")
        val repo = LotesBloqueoRepository(mockDb)
        val lote = LoteProducto(numero = "LOT-10")

        val primero = repo.cambiarBloqueoLote(
            clienteId = "FARMACIA_TEST",
            productId = "PROD-1",
            lote = lote,
            ponerEnCuarentena = true,
            cantidadAfectada = 5.0,
            motivo = "sospecha de humedad",
            usuarioEmail = "user@farmadon.pe",
            operacionId = "OP-BLOQ-1"
        )
        assertTrue(primero.isSuccess)

        journalYaAplicado(huellaDelJournal())
        val segundo = repo.cambiarBloqueoLote(
            clienteId = "FARMACIA_TEST",
            productId = "PROD-1",
            lote = lote,
            ponerEnCuarentena = true,
            cantidadAfectada = 5.0,
            motivo = "sospecha de humedad",
            usuarioEmail = "user@farmadon.pe",
            operacionId = "OP-BLOQ-1"
        )
        assertTrue(segundo.isSuccess)

        verify(exactly = 1) { mockTx.update(mockProductoRef, any()) }
        verify(exactly = 1) { mockTx.set(mockMovRef, any()) }
    }

    @Test
    fun correccion_repetidaConMismoTicket_respondeExitoSinDuplicar() = runBlocking {
        fichaConLote(cantidad = 10.0, bloqueada = 0.0, vencimiento = "12/2026")
        val repo = LotesBloqueoRepository(mockDb)
        val lote = LoteProducto(numero = "LOT-10")

        val primero = repo.corregirVencimientoLote(
            clienteId = "FARMACIA_TEST",
            productId = "PROD-1",
            lote = lote,
            nuevoVencimiento = "12/2027",
            motivo = "error de tipeo",
            usuarioEmail = "user@farmadon.pe",
            operacionId = "OP-VTO-1"
        )
        assertTrue(primero.isSuccess)

        journalYaAplicado(huellaDelJournal())
        val segundo = repo.corregirVencimientoLote(
            clienteId = "FARMACIA_TEST",
            productId = "PROD-1",
            lote = lote,
            nuevoVencimiento = "12/2027",
            motivo = "error de tipeo",
            usuarioEmail = "user@farmadon.pe",
            operacionId = "OP-VTO-1"
        )
        assertTrue(segundo.isSuccess)

        verify(exactly = 1) { mockTx.update(mockProductoRef, any()) }
        verify(exactly = 1) { mockTx.set(mockMovRef, any()) }
    }
}
