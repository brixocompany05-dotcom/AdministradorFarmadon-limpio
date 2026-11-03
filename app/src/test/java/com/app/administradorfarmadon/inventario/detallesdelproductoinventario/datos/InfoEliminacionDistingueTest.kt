package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Timestamp
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QueryDocumentSnapshot
import com.google.firebase.firestore.QuerySnapshot
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Date

/**
 * "Quién lo borró" distingue sin-ficha de sin-red (lote1, corrección 4).
 *
 * Regla que protege (R19/F6): no saber quién borró un producto porque nadie lo
 * registró no es lo mismo que no poder averiguarlo porque la red falló. Lo primero
 * es silencio válido; lo segundo debe avisar y ofrecer reintentar.
 */
class InfoEliminacionDistingueTest {

    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)
    private val consultaFinal = mockk<Query>(relaxed = true)

    @Before
    fun setUp() {
        SessionManager.testClienteId = "FARMACIA_TEST"
        SessionManager.testSucursalId = "SUCURSAL_CENTRAL"

        val consultaProducto = mockk<Query>(relaxed = true) {
            every { limit(5) } returns consultaFinal
        }
        val itemsCol = mockk<CollectionReference>(relaxed = true) {
            every { whereEqualTo("productoId", "P1") } returns consultaProducto
        }
        val listaDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("items") } returns itemsCol
        }
        val productosCol = mockk<CollectionReference>(relaxed = true) {
            every { document("listaeliminado") } returns listaDoc
        }
        val inventarioDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("productos") } returns productosCol
        }
        val auditoriasCol = mockk<CollectionReference>(relaxed = true) {
            every { document("inventario") } returns inventarioDoc
        }
        val sucursalDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("auditorias") } returns auditoriasCol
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
    }

    @After
    fun tearDown() {
        SessionManager.testClienteId = null
        SessionManager.testSucursalId = null
    }

    private fun fichaDoc(
        email: String? = "ana@farmacia.pe",
        uidRespaldo: String? = null,
        motivo: String? = "Producto de prueba duplicado",
        fecha: Timestamp? = Timestamp(Date(1700000000000L))
    ): QueryDocumentSnapshot = mockk(relaxed = true) {
        every { getString("usuarioEmail") } returns email
        every { getString("eliminadoPorUid") } returns uidRespaldo
        every { getString("motivo") } returns motivo
        every { getTimestamp("fecha") } returns fecha
    }

    private fun snapCon(vararg docs: QueryDocumentSnapshot): QuerySnapshot = mockk(relaxed = true) {
        every { documents } returns docs.toList()
    }

    @Test
    fun `red caida devuelve ErrorRed con la causa`() = runBlocking {
        every { consultaFinal.get() } returns Tasks.forException(RuntimeException("UNAVAILABLE: sin red"))

        val repo = ProductoDetalleLecturaRepository(mockDb)
        val resultado = repo.obtenerInfoEliminacionDetallada("FARMACIA_TEST", "P1")

        assertTrue(resultado is ResultadoInfoEliminacion.ErrorRed)
        assertTrue((resultado as ResultadoInfoEliminacion.ErrorRed).causa.message?.contains("UNAVAILABLE") == true)
    }

    @Test
    fun `sin ficha devuelve SinInfo y no error`() = runBlocking {
        every { consultaFinal.get() } returns Tasks.forResult(snapCon())

        val repo = ProductoDetalleLecturaRepository(mockDb)
        val resultado = repo.obtenerInfoEliminacionDetallada("FARMACIA_TEST", "P1")

        assertSame(ResultadoInfoEliminacion.SinInfo, resultado)
    }

    @Test
    fun `con ficha devuelve Encontrada con quien cuando y motivo`() = runBlocking {
        every { consultaFinal.get() } returns Tasks.forResult(snapCon(fichaDoc()))

        val repo = ProductoDetalleLecturaRepository(mockDb)
        val resultado = repo.obtenerInfoEliminacionDetallada("FARMACIA_TEST", "P1")

        assertTrue(resultado is ResultadoInfoEliminacion.Encontrada)
        val info = (resultado as ResultadoInfoEliminacion.Encontrada).info
        assertEquals("ana@farmacia.pe", info.email)
        assertEquals("Producto de prueba duplicado", info.motivo)
        assertTrue(info.fechaStr.contains("2023"))
    }

    @Test
    fun `usa uid de respaldo cuando falta el correo`() = runBlocking {
        every { consultaFinal.get() } returns Tasks.forResult(
            snapCon(fichaDoc(email = null, uidRespaldo = "uid-9", fecha = null))
        )

        val repo = ProductoDetalleLecturaRepository(mockDb)
        val resultado = repo.obtenerInfoEliminacionDetallada("FARMACIA_TEST", "P1")

        assertTrue(resultado is ResultadoInfoEliminacion.Encontrada)
        val info = (resultado as ResultadoInfoEliminacion.Encontrada).info
        assertEquals("uid-9", info.email)
        assertEquals("", info.fechaStr)
    }

    @Test
    fun `ids vacios devuelven SinInfo sin tocar la red`() = runBlocking {
        val repo = ProductoDetalleLecturaRepository(mockDb)
        val resultado = repo.obtenerInfoEliminacionDetallada("", "P1")

        assertSame(ResultadoInfoEliminacion.SinInfo, resultado)
        verify(exactly = 0) { mockDb.collection(any()) }
    }

    @Test
    fun `compatibilidad red caida devuelve null`() = runBlocking {
        every { consultaFinal.get() } returns Tasks.forException(RuntimeException("UNAVAILABLE: sin red"))

        val repo = ProductoDetalleLecturaRepository(mockDb)
        assertNull(repo.obtenerInfoEliminacion("FARMACIA_TEST", "P1"))
    }

    @Test
    fun `compatibilidad con ficha devuelve info`() = runBlocking {
        every { consultaFinal.get() } returns Tasks.forResult(snapCon(fichaDoc()))

        val repo = ProductoDetalleLecturaRepository(mockDb)
        val info = repo.obtenerInfoEliminacion("FARMACIA_TEST", "P1")

        assertEquals("ana@farmacia.pe", info?.email)
    }

    @Test
    fun `constructor puro arma ficha y tolera ausencias`() {
        val llena = construirInfoEliminacion("ana@farmacia.pe", "Duplicado", 1700000000000L)
        assertEquals("ana@farmacia.pe", llena.email)
        assertEquals("Duplicado", llena.motivo)
        assertTrue(llena.fechaStr.contains("2023"))

        val vacia = construirInfoEliminacion(null, null, null)
        assertEquals("", vacia.email)
        assertEquals("", vacia.motivo)
        assertEquals("", vacia.fechaStr)
    }
}
