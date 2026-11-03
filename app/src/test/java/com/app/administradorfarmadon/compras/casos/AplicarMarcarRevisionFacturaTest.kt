package com.app.administradorfarmadon.compras.casos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AplicarMarcarRevisionFacturaTest {

    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)
    private val mockTx = mockk<Transaction>(relaxed = true)

    private val mockOpRef = mockk<DocumentReference>("opRef", relaxed = true)
    private val mockFacturaRef = mockk<DocumentReference>("facturaRef", relaxed = true)

    private var currentOpSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentFacturaSnap: DocumentSnapshot = mockk(relaxed = true)

    @Before
    fun setUp() {
        SessionManager.testClienteId = "FARMACIA_TEST"
        SessionManager.testSucursalId = "SUCURSAL_CENTRAL"
        SessionManager.testRol = "Administrador"

        val mockOpCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockOpRef
        }
        val mockFacturasCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockFacturaRef
        }

        val mockSucursalDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("operaciones_compras") } returns mockOpCol
            every { collection("compras_facturas") } returns mockFacturasCol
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
        every { mockTx.get(mockFacturaRef) } answers { currentFacturaSnap }

        every { mockDb.runTransaction<Any>(any()) } answers {
            val func = firstArg<Transaction.Function<Any>>()
            try {
                val res = func.apply(mockTx)
                Tasks.forResult(res)
            } catch (e: Exception) {
                Tasks.forException(e)
            }
        }

        val snapOp = mockk<DocumentSnapshot>(relaxed = true)
        every { snapOp.exists() } returns false
        currentOpSnap = snapOp
        configurarFacturaBase()
    }

    @After
    fun tearDown() {
        SessionManager.testClienteId = null
        SessionManager.testSucursalId = null
        SessionManager.testRol = null
    }

    private fun configurarFacturaBase(estadoPago: String = "PENDIENTE") {
        val snap = mockk<DocumentSnapshot>(relaxed = true)
        every { snap.exists() } returns true
        every { snap.id } returns "FACT-001"
        every { snap.getString("numeroFactura") } returns "F001-1234"
        every { snap.getString("estadoPago") } returns estadoPago
        every { snap.getString("condicionPago") } returns "Crédito"
        every { snap.getDouble("montoTotal") } returns 1000.0
        every { snap.getDouble("montoPagado") } returns 0.0
        every { snap.getDouble("montoAcumulado") } returns 600.0
        every { snap.get("abonos") } returns emptyList<Map<String, Any>>()
        every { snap.get("items") } returns emptyList<Map<String, Any>>()
        currentFacturaSnap = snap
    }

    private fun comandoBase(operacionId: String = "OP-REV-001") =
        ComandoOperacionCompras.MarcarRevisionFactura(
            operacionId = operacionId,
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            facturaId = "FACT-001"
        )

    @Test
    fun test_marcar_revision_aplicada_escribe_revision_y_journal() = runBlocking {
        val res = AplicarMarcarRevisionFactura(mockDb).ejecutar(comandoBase())
        assertTrue("Marcar revisión debe ser Aplicada", res is ResultadoOperacionFinanciera.Aplicada)
        verify { mockTx.update(eq(mockFacturaRef), match<Map<String, Any>> { it.containsKey("revision") }) }
        verify { mockTx.set(eq(mockOpRef), any<Map<String, Any>>()) }
    }

    @Test
    fun test_factura_inexistente_es_rechazada() = runBlocking {
        val snap = mockk<DocumentSnapshot>(relaxed = true)
        every { snap.exists() } returns false
        currentFacturaSnap = snap

        val res = AplicarMarcarRevisionFactura(mockDb).ejecutar(comandoBase())
        assertTrue("Factura inexistente debe ser ErrorPermanente", res is ResultadoOperacionFinanciera.ErrorPermanente)
    }

    @Test
    fun test_factura_anulada_es_rechazada() = runBlocking {
        configurarFacturaBase(estadoPago = "ANULADA")

        val res = AplicarMarcarRevisionFactura(mockDb).ejecutar(comandoBase())
        assertTrue("Factura anulada debe ser ErrorPermanente", res is ResultadoOperacionFinanciera.ErrorPermanente)
    }

    @Test
    fun test_idempotencia_misma_huella_y_conflicto_distinta() = runBlocking {
        val cmd = comandoBase("OP-REV-002")
        val snapOp = mockk<DocumentSnapshot>(relaxed = true)
        every { snapOp.exists() } returns true
        every { snapOp.getString("huella") } returns cmd.calcularHuella()
        currentOpSnap = snapOp

        assertTrue(
            "Misma huella debe ser YaAplicada",
            AplicarMarcarRevisionFactura(mockDb).ejecutar(cmd) is ResultadoOperacionFinanciera.YaAplicada
        )

        val snapOpConflicto = mockk<DocumentSnapshot>(relaxed = true)
        every { snapOpConflicto.exists() } returns true
        every { snapOpConflicto.getString("huella") } returns "HUELLA_DISTINTA"
        currentOpSnap = snapOpConflicto

        assertTrue(
            "Distinta huella debe ser Conflicto",
            AplicarMarcarRevisionFactura(mockDb).ejecutar(cmd) is ResultadoOperacionFinanciera.Conflicto
        )
    }

    @Test
    fun test_sin_autorizacion_es_rechazada() = runBlocking {
        SessionManager.testRol = "Cajero"

        val res = AplicarMarcarRevisionFactura(mockDb).ejecutar(comandoBase())
        assertTrue("Sin autorización debe ser ErrorPermanente", res is ResultadoOperacionFinanciera.ErrorPermanente)
    }

    @Test
    fun test_contexto_otra_farmacia_es_rechazado() = runBlocking {
        val cmd = comandoBase().copy(farmaciaId = "OTRA_FARMACIA")

        val res = AplicarMarcarRevisionFactura(mockDb).ejecutar(cmd)
        assertTrue("Contexto ajeno debe ser ErrorPermanente", res is ResultadoOperacionFinanciera.ErrorPermanente)
    }
}
