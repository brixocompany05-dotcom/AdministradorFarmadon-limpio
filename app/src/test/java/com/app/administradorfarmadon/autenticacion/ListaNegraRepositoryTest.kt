package com.app.administradorfarmadon.autenticacion

import com.app.administradorfarmadon.autenticacion.login.datos.ErrorVerificacionListaNegra
import com.app.administradorfarmadon.autenticacion.login.datos.ListaNegraRepository
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListaNegraRepositoryTest {

    private val emailHash = "fe70a7498bfcb0ba26c628bc7a3c574ebb39df5941e5fa7497463f1880f7573b"

    private lateinit var db: FirebaseFirestore
    private lateinit var canonico: CollectionReference
    private lateinit var legado: CollectionReference

    private fun montarFuentes() {
        db = mockk()
        val rootBrixo = mockk<CollectionReference>()
        val docExistencia = mockk<DocumentReference>()
        val docLegado = mockk<DocumentReference>()
        canonico = mockk()
        legado = mockk()
        every { db.collection("brixo") } returns rootBrixo
        every { rootBrixo.document("existencia") } returns docExistencia
        every { rootBrixo.document("clientes_restringidos") } returns docLegado
        every { docExistencia.collection("restringidos") } returns canonico
        every { docLegado.collection("lista_negra") } returns legado
    }

    private fun snapshot(existe: Boolean, motivo: String? = null): DocumentSnapshot {
        val snap = mockk<DocumentSnapshot>()
        every { snap.exists() } returns existe
        every { snap.getString("motivo") } returns motivo
        return snap
    }

    private fun conDoc(coleccion: CollectionReference, clave: String, snap: DocumentSnapshot) {
        val ref = mockk<DocumentReference>()
        every { coleccion.document(clave) } returns ref
        every { ref.get(Source.SERVER) } returns Tasks.forResult(snap)
    }

    private fun conFallo(coleccion: CollectionReference, clave: String, error: Exception) {
        val ref = mockk<DocumentReference>()
        every { coleccion.document(clave) } returns ref
        every { ref.get(Source.SERVER) } throws error
    }

    private fun permisoDenegado(): FirebaseFirestoreException {
        val e = mockk<FirebaseFirestoreException>()
        every { e.code } returns FirebaseFirestoreException.Code.PERMISSION_DENIED
        return e
    }

    @Test
    fun `consultar devuelve el letrero canonico si el email esta restringido`() = runBlocking {
        montarFuentes()
        val marcador = snapshot(true, "Usuario Malicioso")
        conDoc(canonico, emailHash, marcador)

        val resultado = ListaNegraRepository.consultar(db, "", "baneado@test.com")

        assertEquals(marcador, resultado)
        verify { canonico.document(emailHash) }
        verify(exactly = 0) { legado.document(any()) }
    }

    @Test
    fun `consultar cae al respaldo legado cuando el letrero no existe`() = runBlocking {
        montarFuentes()
        conDoc(canonico, emailHash, snapshot(false))
        val legadoSnap = snapshot(true, "Motivo legado")
        conDoc(legado, emailHash, legadoSnap)

        val resultado = ListaNegraRepository.consultar(db, "", "baneado@test.com")

        assertEquals(legadoSnap, resultado)
    }

    @Test
    fun `consultar detecta RUC restringido en el letrero canonico`() = runBlocking {
        montarFuentes()
        conDoc(canonico, emailHash, snapshot(false))
        val rucSnap = snapshot(true, "RUC bloqueado")
        conDoc(canonico, "20123456789", rucSnap)

        val resultado = ListaNegraRepository.consultar(db, "20123456789", "baneado@test.com")

        assertEquals(rucSnap, resultado)
    }

    @Test
    fun `consultar devuelve null si nada esta restringido`() = runBlocking {
        montarFuentes()
        conDoc(canonico, emailHash, snapshot(false))
        conDoc(canonico, "20123456789", snapshot(false))
        conDoc(legado, emailHash, snapshot(false))
        conDoc(legado, "20123456789", snapshot(false))

        assertNull(ListaNegraRepository.consultar(db, "20123456789", "baneado@test.com"))
    }

    @Test(expected = ErrorVerificacionListaNegra::class)
    fun `consultar falla visible si ninguna fuente es legible`() = runBlocking {
        montarFuentes()
        conFallo(canonico, emailHash, permisoDenegado())
        conFallo(legado, emailHash, permisoDenegado())

        ListaNegraRepository.consultar(db, "", "baneado@test.com")
        Unit
    }

    @Test(expected = ErrorVerificacionListaNegra::class)
    fun `consultar relanza excepcion inesperada como ErrorVerificacionListaNegra`() = runBlocking {
        montarFuentes()
        conFallo(canonico, emailHash, Exception("Red fallida"))

        ListaNegraRepository.consultar(db, "", "email@test.com")
        Unit
    }
}
