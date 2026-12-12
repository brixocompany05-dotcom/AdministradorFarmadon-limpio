package com.app.administradorfarmadon.configuracion.sucursales.datos

import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * El personal de una sede para el borrado: solo gente activa.
 *
 * Las fichas con dadoDeBaja == true (ex-empleados sin acceso) no aparecen
 * como colaboradores a reubicar; las fichas sin ese campo (antiguas) sí
 * cuentan como activas.
 */
class ColaboradoresSucursalTest {

    private val db: FirebaseFirestore = mockk()
    private val auth: FirebaseAuth = mockk(relaxed = true)
    private val repository = SucursalesRepository(db, auth)

    @Before
    fun setup() {
        mockkObject(FarmadonPaths)
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    private fun docFicha(
        id: String,
        nombre: String? = null,
        usuario: String? = null,
        rol: String? = null,
        dadoDeBaja: Boolean? = null
    ): DocumentSnapshot {
        val doc: DocumentSnapshot = mockk()
        every { doc.id } returns id
        every { doc.getString("nombre") } returns nombre
        every { doc.getString("usuario") } returns usuario
        every { doc.getString("rol") } returns rol
        every { doc.getString("rolNombre") } returns null
        every { doc.getBoolean("esDueno") } returns false
        every { doc.getBoolean("dadoDeBaja") } returns dadoDeBaja
        return doc
    }

    private fun respondeUsuarios(vararg docs: DocumentSnapshot) {
        val colRef: CollectionReference = mockk()
        val query: Query = mockk()
        val snap: QuerySnapshot = mockk()
        val task: Task<QuerySnapshot> = mockk()
        every { FarmadonPaths.usuarios(db, "farmacia-1") } returns colRef
        every { colRef.whereEqualTo("sucursalId", "sede-1") } returns query
        every { query.get() } returns task
        every { task.isComplete } returns true
        every { task.exception } returns null
        every { task.isCanceled } returns false
        every { task.result } returns snap
        every { snap.documents } returns docs.toList()
    }

    @Test
    fun personal_excluyeDadosDeBaja() = runTest {
        respondeUsuarios(
            docFicha("ana", nombre = "Ana", rol = "Cajero", dadoDeBaja = false),
            docFicha("pepe", nombre = "Pepe", rol = "Cajero", dadoDeBaja = true),
            docFicha("luz", nombre = "Luz", rol = "Vendedor")
        )
        val lista = repository.obtenerColaboradoresDeSucursal("farmacia-1", "sede-1")
        assertEquals(listOf("ana", "luz"), lista.map { it.id })
    }

    @Test
    fun idsEnBlanco_devuelveVacioSinTocarRed() = runTest {
        assertTrue(repository.obtenerColaboradoresDeSucursal("", "sede-1").isEmpty())
        assertTrue(repository.obtenerColaboradoresDeSucursal("farmacia-1", "").isEmpty())
    }

    @Test
    fun mapeo_usaRespaldosDeNombreYRol() = runTest {
        respondeUsuarios(
            docFicha("u1", usuario = "cajero1", dadoDeBaja = false),
            docFicha("u2", dadoDeBaja = false)
        )
        val lista = repository.obtenerColaboradoresDeSucursal("farmacia-1", "sede-1")
        assertEquals("cajero1", lista.first { it.id == "u1" }.nombre)
        assertEquals("Colaborador", lista.first { it.id == "u2" }.nombre)
        assertEquals("Personal", lista.first { it.id == "u2" }.rol)
    }
}
