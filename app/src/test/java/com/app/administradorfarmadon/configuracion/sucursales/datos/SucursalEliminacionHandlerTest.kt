package com.app.administradorfarmadon.configuracion.sucursales.datos

import com.app.administradorfarmadon.compartido.datos.EcosistemaPaths
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QueryDocumentSnapshot
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Transaction
import io.mockk.*
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * El borrado toca y cuenta solo al personal que sigue activo DENTRO de la
 * transacción.
 *
 * Si entre la lectura previa y el borrado otra terminal le dio de baja a un
 * empleado, ese empleado ya no se toca (no se lo reubica ni se lo vuelve a dar
 * de baja) y la auditoría cuenta únicamente a los que realmente se movieron.
 */
class SucursalEliminacionHandlerTest {

    private val db: FirebaseFirestore = mockk()
    private val auth: FirebaseAuth = mockk(relaxed = true)
    private val handler = SucursalEliminacionHandler(db, auth)
    private val tx: Transaction = mockk(relaxed = true)
    private val auditSlot = slot<Any>()

    private lateinit var uRefAna: DocumentReference
    private lateinit var uRefPepe: DocumentReference
    private lateinit var docRefSede2: DocumentReference

    @Before
    fun setup() {
        mockkObject(SucursalesPaths)
        mockkObject(EcosistemaPaths)
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun bajaEntremedio_noSeTocaNiSeCuenta() = runTest {
        prepararEscena(pepeBajaFresca = true)

        handler.ejecutarEliminacion(
            clienteId = "farmacia-1",
            sucursalId = "sede-2",
            manejoPersonal = ManejoPersonalEliminacion.ReubicarTodos("principal", "Sede Principal")
        )

        verify(exactly = 1) { tx.update(uRefAna, any<Map<String, Any>>()) }
        verify(exactly = 0) { tx.update(uRefPepe, any<Map<String, Any>>()) }
        verify(exactly = 1) { tx.delete(docRefSede2) }
        @Suppress("UNCHECKED_CAST")
        val audit = auditSlot.captured as Map<String, Any?>
        assertEquals(1, audit["colaboradoresAfectados"])
        assertTrue((audit["motivo"] as String).contains("1 colaboradores reubicados"))
    }

    @Test
    fun todosActivos_cuentaALosModificados() = runTest {
        prepararEscena(pepeBajaFresca = false)

        handler.ejecutarEliminacion(
            clienteId = "farmacia-1",
            sucursalId = "sede-2",
            manejoPersonal = ManejoPersonalEliminacion.ReubicarTodos("principal", "Sede Principal")
        )

        verify(exactly = 1) { tx.update(uRefAna, any<Map<String, Any>>()) }
        verify(exactly = 1) { tx.update(uRefPepe, any<Map<String, Any>>()) }
        @Suppress("UNCHECKED_CAST")
        val audit = auditSlot.captured as Map<String, Any?>
        assertEquals(2, audit["colaboradoresAfectados"])
        assertTrue((audit["motivo"] as String).contains("2 colaboradores reubicados"))
    }

    /**
     * Escena: la lectura previa ve 2 activos en "sede-2" y solo queda la
     * principal como sede. Adentro de la transacción, Ana sigue activa y Pepe
     * sigue activo o cae en baja según [pepeBajaFresca].
     */
    private fun prepararEscena(pepeBajaFresca: Boolean) {
        val colUsuarios: CollectionReference = mockk()
        val colSedes: CollectionReference = mockk()
        val colGlobal: CollectionReference = mockk()
        val colAuditG: CollectionReference = mockk()
        val colAuditL: CollectionReference = mockk()
        val docRefFarmacia: DocumentReference = mockk()
        val docRefPrincipal: DocumentReference = mockk()
        docRefSede2 = mockk()
        uRefAna = mockk()
        uRefPepe = mockk()
        val gRefAna: DocumentReference = mockk()
        val gRefPepe: DocumentReference = mockk()
        val auditGRef: DocumentReference = mockk()
        val auditLRef: DocumentReference = mockk()

        every { SucursalesPaths.usuarios(db, "farmacia-1") } returns colUsuarios
        every { SucursalesPaths.sucursales(db, "farmacia-1") } returns colSedes
        every { SucursalesPaths.farmacia(db, "farmacia-1") } returns docRefFarmacia
        every { SucursalesPaths.usuariosFarmacia(db) } returns colGlobal
        every { SucursalesPaths.auditoriaLocal(db, "farmacia-1") } returns colAuditL
        every { EcosistemaPaths.auditoriaClientes(db) } returns colAuditG

        val snapUsuarios: QuerySnapshot = mockk()
        every { snapUsuarios.documents } returns listOf(
            docPreUsuario("ana", false),
            docPreUsuario("pepe", false)
        )
        val query: Query = mockk()
        every { query.get() } returns tareaCon(snapUsuarios)
        every { colUsuarios.whereEqualTo("sucursalId", "sede-2") } returns query

        val snapSedes: QuerySnapshot = mockk()
        every { snapSedes.documents } returns listOf(docPreSede("principal", docRefPrincipal))
        every { colSedes.get() } returns tareaCon(snapSedes)

        every { colSedes.document("sede-2") } returns docRefSede2
        every { colSedes.document("principal") } returns docRefPrincipal
        every { colUsuarios.document("ana") } returns uRefAna
        every { colUsuarios.document("pepe") } returns uRefPepe
        every { colGlobal.document("ana") } returns gRefAna
        every { colGlobal.document("pepe") } returns gRefPepe
        every { auditGRef.id } returns "aud-1"
        every { colAuditG.document() } returns auditGRef
        every { colAuditL.document("aud-1") } returns auditLRef

        val snapSede2: DocumentSnapshot = mockk()
        every { snapSede2.exists() } returns true
        every { snapSede2.getBoolean("esPrincipal") } returns false
        every { snapSede2.getString("nombre") } returns "Sucursal 2"
        every { snapSede2.getString("direccion") } returns "Av. 1"
        every { tx.get(docRefSede2) } returns snapSede2

        val farmaciaSnap: DocumentSnapshot = mockk()
        every { farmaciaSnap.exists() } returns true
        every { farmaciaSnap.get("sucursales") } returns emptyList<Map<String, Any?>>()
        every { tx.get(docRefFarmacia) } returns farmaciaSnap

        every { tx.get(uRefAna) } returns fichaFresca("ana", "sede-2", false)
        every { tx.get(uRefPepe) } returns fichaFresca("pepe", "sede-2", pepeBajaFresca)

        val frescaPrincipal: DocumentSnapshot = mockk()
        every { frescaPrincipal.id } returns "principal"
        every { frescaPrincipal.exists() } returns true
        every { frescaPrincipal.getBoolean("activa") } returns true
        every { frescaPrincipal.getString("nombre") } returns "Sede Principal"
        every { frescaPrincipal.getString("direccion") } returns ""
        every { frescaPrincipal.getString("codigoInterno") } returns "SEDE-01"
        every { frescaPrincipal.getBoolean("esPrincipal") } returns true
        every { tx.get(docRefPrincipal) } returns frescaPrincipal

        every { tx.set(eq(auditGRef), capture(auditSlot)) } returns tx

        val txTask: Task<Transaction> = tareaCon(tx)
        every { db.runTransaction(any<Transaction.Function<Transaction>>()) } answers {
            firstArg<Transaction.Function<Transaction>>().apply(tx)
            txTask
        }
    }

    private fun docPreUsuario(id: String, dadoDeBaja: Boolean): QueryDocumentSnapshot {
        val doc: QueryDocumentSnapshot = mockk()
        every { doc.id } returns id
        every { doc.getBoolean("dadoDeBaja") } returns dadoDeBaja
        every { doc.getBoolean("esDueno") } returns false
        every { doc.getString("rolNombre") } returns null
        every { doc.getString("rol") } returns null
        return doc
    }

    private fun docPreSede(id: String, ref: DocumentReference): QueryDocumentSnapshot {
        val doc: QueryDocumentSnapshot = mockk()
        every { doc.id } returns id
        every { doc.reference } returns ref
        return doc
    }

    private fun fichaFresca(id: String, sucursalId: String, dadoDeBaja: Boolean): DocumentSnapshot {
        val snap: DocumentSnapshot = mockk()
        every { snap.id } returns id
        every { snap.exists() } returns true
        every { snap.getString("sucursalId") } returns sucursalId
        every { snap.getBoolean("dadoDeBaja") } returns dadoDeBaja
        every { snap.getBoolean("esDueno") } returns false
        every { snap.getString("rolNombre") } returns null
        every { snap.getString("rol") } returns null
        return snap
    }

    private fun <T> tareaCon(resultado: T): Task<T> {
        val task: Task<T> = mockk()
        every { task.isComplete } returns true
        every { task.exception } returns null
        every { task.isCanceled } returns false
        every { task.result } returns resultado
        return task
    }
}
