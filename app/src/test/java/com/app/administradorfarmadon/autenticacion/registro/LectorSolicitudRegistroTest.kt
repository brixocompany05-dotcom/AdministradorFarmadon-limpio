package com.app.administradorfarmadon.autenticacion.registro

import com.app.administradorfarmadon.autenticacion.registro.contenedor.datos.LectorSolicitudRegistro
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test

/**
 * Prueba la carga del expediente con reintentos: un parpadeo de red se cura
 * solo y solo un fallo largo llega a la persona. Si la central confirma que no
 * existe, se devuelve null sin inventar nada.
 */
class LectorSolicitudRegistroTest {

    private val db = mockk<FirebaseFirestore>()
    private val solicitudesCol = mockk<CollectionReference>()
    private val solicitudDocRef = mockk<DocumentReference>()

    @Before
    fun setup() {
        val rootFarmaciapp = mockk<CollectionReference>()
        val appDoc = mockk<DocumentReference>()
        every { db.collection("farmaciapp") } returns rootFarmaciapp
        every { rootFarmaciapp.document("app") } returns appDoc
        every { appDoc.collection("solicitudes") } returns solicitudesCol
        every { solicitudesCol.document(any()) } returns solicitudDocRef
    }

    @Test
    fun `un corte de red momentaneo se cura solo y devuelve el expediente`() = runTest {
        val solSnap = mockk<DocumentSnapshot>()
        every { solSnap.exists() } returns true
        // Primer intento: corte de conexión. Segundo intento: la central responde.
        every { solicitudDocRef.get(com.google.firebase.firestore.Source.SERVER) } returnsMany listOf(
            Tasks.forException(FirebaseNetworkException("Corte momentáneo")),
            Tasks.forResult(solSnap)
        )

        val resultado = LectorSolicitudRegistro.buscarPorRucOUid(db, "20123456789")

        assertSame(solSnap, resultado)
        verify(exactly = 2) { solicitudDocRef.get(com.google.firebase.firestore.Source.SERVER) }
    }

    @Test
    fun `si la central confirma que no existe se devuelve null sin inventar`() = runTest {
        val solSnap = mockk<DocumentSnapshot>()
        every { solSnap.exists() } returns false
        every { solicitudDocRef.get(com.google.firebase.firestore.Source.SERVER) } returns Tasks.forResult(solSnap)

        val consulta = mockk<Query>()
        val querySnap = mockk<QuerySnapshot>()
        every { querySnap.documents } returns emptyList()
        every { solicitudesCol.whereEqualTo("uid", "uid-ana") } returns consulta
        every { consulta.limit(1) } returns consulta
        every { consulta.get(com.google.firebase.firestore.Source.SERVER) } returns Tasks.forResult(querySnap)

        val resultado = LectorSolicitudRegistro.buscarPorRucOUid(db, "uid-ana")

        assertNull(resultado)
    }

    @Test
    fun `si el id no da con nada se busca por el uid`() = runTest {
        val porId = mockk<DocumentSnapshot>()
        every { porId.exists() } returns false
        every { solicitudDocRef.get(com.google.firebase.firestore.Source.SERVER) } returns Tasks.forResult(porId)

        val consulta = mockk<Query>()
        val querySnap = mockk<QuerySnapshot>()
        val porUid = mockk<DocumentSnapshot>()
        every { querySnap.documents } returns listOf(porUid)
        every { solicitudesCol.whereEqualTo("uid", "uid-ana") } returns consulta
        every { consulta.limit(1) } returns consulta
        every { consulta.get(com.google.firebase.firestore.Source.SERVER) } returns Tasks.forResult(querySnap)

        val resultado = LectorSolicitudRegistro.buscarPorRucOUid(db, "uid-ana")

        assertSame(porUid, resultado)
    }
}
