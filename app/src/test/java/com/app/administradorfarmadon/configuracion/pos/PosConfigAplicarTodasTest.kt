package com.app.administradorfarmadon.configuracion.pos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.configuracion.pos.datos.PosConfigRepository
import com.app.administradorfarmadon.configuracion.pos.modelo.PosConfig
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.WriteBatch
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Aislamiento del guardado masivo "aplicar a todas las sedes" (R1 / F1).
 *
 * Regla que protege: la farmacia se fija UNA vez al iniciar y se usa para TODAS
 * las rutas del batch. No se vuelve a consultar la sesión dentro del bucle, así un
 * cambio de farmacia durante la espera de la lista de sedes NO mezcla contextos ni
 * escribe reglas de una farmacia en la ruta de otra.
 *
 * Aclaración honesta (R3/R9): este test prueba CÓMO se construye el batch (qué
 * farmacia usa cada ruta y que haya una escritura por sede). La atomicidad real
 * "todas o ninguna" la garantiza el WriteBatch de Firestore al hacer commit(); eso
 * no se ejerce con Firestore real en una prueba unitaria.
 */
class PosConfigAplicarTodasTest {

    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)

    // farmaciaId usados en cada llamada a farmacias().document(...) (lectura + rutas).
    private val farmaciaIdsUsados = mutableListOf<String>()
    // sucursalId usados en cada ruta del batch (sucursales().document(...)).
    private val sucursalesRuta = mutableListOf<String>()

    @Before
    fun setUp() {
        SessionManager.testClienteId = "F1"
        SessionManager.testSucursalId = "S1"

        val snapSucursales = mockk<QuerySnapshot>(relaxed = true) {
            every { documents } returns listOf(
                mockk<DocumentSnapshot>(relaxed = true) { every { id } returns "s1" },
                mockk<DocumentSnapshot>(relaxed = true) { every { id } returns "s2" },
                mockk<DocumentSnapshot>(relaxed = true) { every { id } returns "s3" }
            )
        }

        val catalogosCol = mockk<CollectionReference>(relaxed = true) {
            every { document("posConfig") } returns mockk<DocumentReference>(relaxed = true)
        }
        val sucursalDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("catalogos") } returns catalogosCol
        }
        val sucursalesCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any<String>()) } answers { sucursalesRuta.add(firstArg()); sucursalDoc }
            // Efecto colateral: la sesión CAMBIA de farmacia durante la "espera" de la lista.
            // Si el código masivo fijara mal la farmacia, las rutas caerían en "F2".
            every { get() } answers {
                SessionManager.testClienteId = "F2"
                Tasks.forResult(snapSucursales)
            }
        }
        val farmaciaDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("sucursales") } returns sucursalesCol
        }
        val farmaciasCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any<String>()) } answers { farmaciaIdsUsados.add(firstArg()); farmaciaDoc }
        }
        val appDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("farmacias") } returns farmaciasCol
        }
        val farmaciappCol = mockk<CollectionReference>(relaxed = true) {
            every { document("app") } returns appDoc
        }
        every { mockDb.collection("farmaciapp") } returns farmaciappCol

        val batch = mockk<WriteBatch>(relaxed = true)
        every { mockDb.batch() } returns batch
        // commit() debe completar para que el .await() no se cuelgue.
        every { batch.commit() } returns Tasks.forResult(null)
    }

    @After
    fun tearDown() {
        SessionManager.testClienteId = null
        SessionManager.testSucursalId = null
    }

    @Test
    fun `aplicar a todas fija la farmacia en la ruta aunque la sesion cambie durante la espera`() = runBlocking {
        val repo = PosConfigRepository(mockDb)

        val resultado = repo.aplicarATodasLasSedes(
            config = PosConfig(),
            usuarioId = "u1",
            usuarioNombre = "Ana",
            rolUsuario = "Dueño"
        )

        assertTrue("El guardado masivo no debe fallar: ${resultado.exceptionOrNull()?.message}", resultado.isSuccess)
        assertEquals(3, resultado.getOrNull())

        // Una escritura por sede en el batch (ni omitir ni duplicar).
        assertEquals(listOf("s1", "s2", "s3"), sucursalesRuta)

        // R1/F1: TODAS las rutas usan la farmacia "F1" fijada al inicio. La sesión cambió
        // a "F2" durante la espera, pero eso no debe filtrarse a ninguna ruta del batch.
        assertTrue(
            "Se usó la farmacia cambiada 'F2' en alguna ruta: $farmaciaIdsUsados",
            farmaciaIdsUsados.none { it == "F2" }
        )
        assertTrue(farmaciaIdsUsados.isNotEmpty())
        assertTrue(farmaciaIdsUsados.all { it == "F1" })
    }

    @Test
    fun `aplicar a todas exige rol de dueno`() = runBlocking {
        val repo = PosConfigRepository(mockDb)

        val resultado = repo.aplicarATodasLasSedes(
            config = PosConfig(),
            usuarioId = "u1",
            usuarioNombre = "Cajero",
            rolUsuario = "Cajero"
        )

        assertTrue(resultado.isFailure)
    }
}
