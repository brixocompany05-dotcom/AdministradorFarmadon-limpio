package com.app.administradorfarmadon.configuracion.usuarios.datos

import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Candados de unicidad de colaboradores: formato exacto de llaves, contenido
 * del candado y liberación que nunca toca lo ajeno.
 */
class UnicidadUsuariosTest {

    @Test
    fun llaveDni_formatoExacto() {
        assertEquals("dni_12345678", UnicidadUsuarios.llaveDni("12345678"))
    }

    @Test
    fun llaveDni_conBasura_limpiaSoloDigitos() {
        assertEquals("dni_12345678", UnicidadUsuarios.llaveDni("12-34 5678"))
    }

    @Test
    fun llaveDni_sobreSuPropiaSalida_noCambia() {
        val una = UnicidadUsuarios.llaveDni("12345678")
        assertEquals(una, UnicidadUsuarios.llaveDni(una))
    }

    @Test
    fun llaveTelefono_formatoExacto() {
        assertEquals("telefono_51999888777", UnicidadUsuarios.llaveTelefono("+51 999 888 777"))
    }

    @Test
    fun llaveTelefono_sobreSuPropiaSalida_noCambia() {
        val una = UnicidadUsuarios.llaveTelefono("999888777")
        assertEquals(una, UnicidadUsuarios.llaveTelefono(una))
    }

    @Test
    fun llaveEmail_formatoExacto() {
        assertEquals("email_ana@x.com", UnicidadUsuarios.llaveEmail("  Ana@X.com "))
    }

    @Test
    fun llaveEmail_mismoCorreoDistintoFormato_mismaLlave() {
        assertEquals(
            UnicidadUsuarios.llaveEmail("ana@x.com"),
            UnicidadUsuarios.llaveEmail("  ANA@X.COM ")
        )
    }

    @Test
    fun payloadCandado_contenidoExacto() {
        assertEquals(
            mapOf("uid" to "u1", "tipo" to "dni", "valor" to "12345678", "clienteId" to "f1"),
            UnicidadUsuarios.payloadCandado("u1", "dni", "12345678", "f1")
        )
    }

    @Test
    fun liberarSiEsMio_candadoMio_liberaYDevuelveTrue() {
        val (db, tx, docCandado) = armarTx(existe = true, uidEnCandado = "u1")
        val libero = UnicidadUsuarios.liberarSiEsMio(tx, db, "dni_12345678", "u1")
        assertTrue(libero)
        verify { tx.delete(docCandado) }
    }

    @Test
    fun liberarSiEsMio_candadoAjeno_noTocaYDevuelveFalse() {
        val (db, tx, docCandado) = armarTx(existe = true, uidEnCandado = "otro")
        val libero = UnicidadUsuarios.liberarSiEsMio(tx, db, "dni_12345678", "u1")
        assertFalse(libero)
        verify(exactly = 0) { tx.delete(docCandado) }
    }

    @Test
    fun liberarSiEsMio_sinCandado_devuelveFalseSinBorrar() {
        val (db, tx, docCandado) = armarTx(existe = false, uidEnCandado = null)
        val libero = UnicidadUsuarios.liberarSiEsMio(tx, db, "dni_12345678", "u1")
        assertFalse(libero)
        verify(exactly = 0) { tx.delete(docCandado) }
    }

    @Test
    fun liberarLoteSiSonMios_ambosMios_liberaLosDos() {
        val (db, tx, docs) = armarTxLote(
            mapOf(
                "dni_12345678" to ("u1" to true),
                "telefono_999888777" to ("u1" to true)
            )
        )
        val liberadas = UnicidadUsuarios.liberarLoteSiSonMios(
            tx, db, listOf("dni_12345678", "telefono_999888777"), "u1"
        )
        assertEquals(setOf("dni_12345678", "telefono_999888777"), liberadas)
        verify { tx.delete(docs.getValue("dni_12345678")) }
        verify { tx.delete(docs.getValue("telefono_999888777")) }
    }

    @Test
    fun liberarLoteSiSonMios_unoAjeno_soloLiberaElMio() {
        val (db, tx, docs) = armarTxLote(
            mapOf(
                "dni_12345678" to ("u1" to true),
                "telefono_999888777" to ("otro" to true)
            )
        )
        val liberadas = UnicidadUsuarios.liberarLoteSiSonMios(
            tx, db, listOf("dni_12345678", "telefono_999888777"), "u1"
        )
        assertEquals(setOf("dni_12345678"), liberadas)
        verify { tx.delete(docs.getValue("dni_12345678")) }
        verify(exactly = 0) { tx.delete(docs.getValue("telefono_999888777")) }
    }

    @Test
    fun liberarLoteSiSonMios_sinCandados_devuelveVacioSinBorrar() {
        val (db, tx, docs) = armarTxLote(
            mapOf("dni_12345678" to (null to false))
        )
        val liberadas = UnicidadUsuarios.liberarLoteSiSonMios(tx, db, listOf("dni_12345678"), "u1")
        assertTrue(liberadas.isEmpty())
        verify(exactly = 0) { tx.delete(docs.getValue("dni_12345678")) }
    }

    @Test
    fun liberarLoteSiSonMios_leeTodoAntesDeBorrar() {
        val (db, tx, docs) = armarTxLote(
            mapOf(
                "dni_12345678" to ("u1" to true),
                "telefono_999888777" to ("u1" to true)
            )
        )
        UnicidadUsuarios.liberarLoteSiSonMios(
            tx, db, listOf("dni_12345678", "telefono_999888777"), "u1"
        )
        verifyOrder {
            tx.get(docs.getValue("dni_12345678"))
            tx.get(docs.getValue("telefono_999888777"))
            tx.delete(docs.getValue("dni_12345678"))
            tx.delete(docs.getValue("telefono_999888777"))
        }
    }

    private fun armarTx(existe: Boolean, uidEnCandado: String?): Triple<FirebaseFirestore, Transaction, DocumentReference> {
        val db = mockk<FirebaseFirestore>()
        val colRaiz = mockk<CollectionReference>()
        val docEco = mockk<DocumentReference>()
        val colUni = mockk<CollectionReference>()
        val docCandado = mockk<DocumentReference>()
        every { db.collection("compartido") } returns colRaiz
        every { colRaiz.document("ecosistema") } returns docEco
        every { docEco.collection("unicidad_usuarios") } returns colUni
        every { colUni.document("dni_12345678") } returns docCandado
        val tx = mockk<Transaction>(relaxed = true)
        val snap = mockk<DocumentSnapshot>()
        every { tx.get(docCandado) } returns snap
        every { snap.exists() } returns existe
        every { snap.getString("uid") } returns uidEnCandado
        return Triple(db, tx, docCandado)
    }

    private fun armarTxLote(
        candados: Map<String, Pair<String?, Boolean>>
    ): Triple<FirebaseFirestore, Transaction, Map<String, DocumentReference>> {
        val db = mockk<FirebaseFirestore>()
        val colRaiz = mockk<CollectionReference>()
        val docEco = mockk<DocumentReference>()
        val colUni = mockk<CollectionReference>()
        every { db.collection("compartido") } returns colRaiz
        every { colRaiz.document("ecosistema") } returns docEco
        every { docEco.collection("unicidad_usuarios") } returns colUni
        val tx = mockk<Transaction>(relaxed = true)
        val docs = candados.mapValues { (llave, uidYExiste) ->
            val (uidEnCandado, existe) = uidYExiste
            val docCandado = mockk<DocumentReference>()
            every { colUni.document(llave) } returns docCandado
            val snap = mockk<DocumentSnapshot>()
            every { tx.get(docCandado) } returns snap
            every { snap.exists() } returns existe
            every { snap.getString("uid") } returns uidEnCandado
            docCandado
        }
        return Triple(db, tx, docs)
    }
}
