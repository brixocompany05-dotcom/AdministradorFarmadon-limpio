package com.app.administradorfarmadon.autenticacion.registro

import com.app.administradorfarmadon.autenticacion.registro.contenedor.datos.PlanNoDisponibleException
import com.app.administradorfarmadon.autenticacion.registro.paso1_datos.datos.Paso1UiState
import com.app.administradorfarmadon.autenticacion.registro.paso1_datos.logica.EnviarCorreccionUseCaseImpl
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Prueba el guardado de la corrección de plan: el precio ofrecido se renueva
 * con el plan nuevo y un plan muerto se rechaza — nunca un precio viejo pegado
 * a un plan nuevo.
 */
class EnviarCorreccionUseCaseTest {

    private val db = mockk<FirebaseFirestore>()
    private val tx = mockk<Transaction>(relaxed = true)

    private val solicitudesCol = mockk<CollectionReference>()
    private val solicitudDocRef = mockk<DocumentReference>()
    private val planesCol = mockk<CollectionReference>()
    private val planDocRef = mockk<DocumentReference>()

    private val useCase = EnviarCorreccionUseCaseImpl(db)

    private val state = Paso1UiState(
        nombreFarmacia = "Farmacia San José",
        dueno = "Ana",
        email = "ana@test.com",
        telefono = "999888777",
        ruc = "20123456789",
        direccion = "Av. Central 123",
        paisIso = "PE",
        monedaIso = "PEN",
        monedaSimbolo = "S/"
    )

    @Before
    fun setup() {
        // farmaciapp/app/solicitudes/{RUC} — el expediente que se corrige
        val rootFarmaciapp = mockk<CollectionReference>()
        val appDoc = mockk<DocumentReference>()
        every { db.collection("farmaciapp") } returns rootFarmaciapp
        every { rootFarmaciapp.document("app") } returns appDoc
        every { appDoc.collection("solicitudes") } returns solicitudesCol
        every { solicitudesCol.document(any()) } returns solicitudDocRef

        // compartido/ecosistema/planes/{id} — el plan elegido en la corrección
        val rootCompartido = mockk<CollectionReference>()
        val ecosistemaDoc = mockk<DocumentReference>()
        every { db.collection("compartido") } returns rootCompartido
        every { rootCompartido.document("ecosistema") } returns ecosistemaDoc
        every { ecosistemaDoc.collection("planes") } returns planesCol
        every { planesCol.document(any()) } returns planDocRef

        // La transacción corre de verdad sobre el doble de Transaction
        every { db.runTransaction(any<Transaction.Function<Transaction>>()) } answers {
            val funcion = firstArg<Transaction.Function<Transaction>>()
            funcion.apply(tx)
            Tasks.forResult(tx)
        }
    }

    /** Expediente base tal como lo tiene la central antes de la corrección. */
    private fun prepararExpediente() {
        val solSnap = mockk<DocumentSnapshot>()
        every { solSnap.exists() } returns true
        every { solSnap.getLong("version") } returns 1L
        every { solSnap.getString("uid") } returns "uid-ana"
        every { solSnap.getString("planId") } returns "p1"
        every { solSnap.getString("pais") } returns "PE"
        every { tx.get(solicitudDocRef) } returns solSnap
    }

    /** Plan tal como lo publica BrixoPanel: con su precio y su nombre reales. */
    private fun prepararPlan(activo: Boolean, eliminado: Boolean, precio: Double?) {
        val planSnap = mockk<DocumentSnapshot>()
        every { planSnap.exists() } returns true
        every { planSnap.getBoolean("activo") } returns activo
        every { planSnap.getBoolean("eliminado") } returns eliminado
        every { planSnap.getDouble("precioMensual") } returns precio
        every { planSnap.getString("nombre") } returns "Premium"
        every { tx.get(planDocRef) } returns planSnap
    }

    @Test
    fun `cambiar de plan guarda el precio y el nombre del plan nuevo`() = runTest {
        prepararExpediente()
        prepararPlan(activo = true, eliminado = false, precio = 80.0)

        useCase.ejecutar(
            uid = "uid-ana",
            state = state,
            requestId = "req-1",
            versionOriginal = 1L,
            originalRuc = "20123456789",
            nuevoPlanId = "p2"
        )

        verify {
            tx.update(
                solicitudDocRef,
                match<Map<String, Any>> {
                    it["planId"] == "p2" &&
                        it["planNombre"] == "Premium" &&
                        it["precioOfrecido"] == 80.0
                }
            )
        }
    }

    @Test
    fun `cambiar a un plan eliminado no guarda nada`() = runTest {
        prepararExpediente()
        prepararPlan(activo = true, eliminado = true, precio = 80.0)

        var fallo: Exception? = null
        try {
            useCase.ejecutar(
                uid = "uid-ana",
                state = state,
                requestId = "req-1",
                versionOriginal = 1L,
                originalRuc = "20123456789",
                nuevoPlanId = "p2"
            )
        } catch (e: PlanNoDisponibleException) {
            fallo = e
        }

        assertTrue("Debía rechazar el plan eliminado y no escribir", fallo is PlanNoDisponibleException)
        verify(exactly = 0) { tx.update(any(), any<Map<String, Any>>()) }
    }

    @Test
    fun `sin cambio de plan el precio ofrecido no se toca`() = runTest {
        prepararExpediente()

        useCase.ejecutar(
            uid = "uid-ana",
            state = state,
            requestId = "req-1",
            versionOriginal = 1L,
            originalRuc = "20123456789",
            nuevoPlanId = ""
        )

        verify {
            tx.update(
                solicitudDocRef,
                match<Map<String, Any>> {
                    "precioOfrecido" !in it && "planId" !in it
                }
            )
        }
    }
}
