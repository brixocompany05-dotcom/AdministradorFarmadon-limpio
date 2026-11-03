package com.app.administradorfarmadon.compras.datos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.AggregateQuery
import com.google.firebase.firestore.AggregateQuerySnapshot
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tramos del historial bajo demanda (§6.1). Firestore mockeado:
 * ningún dato toca Firestore real (R11).
 */
class TramoHistorialTest {

    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)
    private val mockTramoCol = mockk<CollectionReference>(relaxed = true)
    private val mockQuery = mockk<Query>(relaxed = true)

    @Before
    fun setUp() {
        SessionManager.testClienteId = "FARMACIA_TEST"
        SessionManager.testSucursalId = "SUCURSAL_CENTRAL"

        val mockSucursalDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("pedidosHistorial") } returns mockTramoCol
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

        every { mockTramoCol.whereGreaterThanOrEqualTo(any<String>(), any()) } returns mockQuery
        every { mockQuery.whereLessThan(any<String>(), any()) } returns mockQuery
        every { mockQuery.orderBy(any<String>(), any()) } returns mockQuery
        every { mockQuery.whereLessThanOrEqualTo(any<String>(), any()) } returns mockQuery
        every { mockQuery.limit(any()) } returns mockQuery
    }

    @After
    fun tearDown() {
        SessionManager.testClienteId = null
        SessionManager.testSucursalId = null
    }

    private fun snapPedido(id: String, fechaMs: Long): DocumentSnapshot {
        val s = mockk<DocumentSnapshot>(relaxed = true)
        every { s.id } returns id
        // mapearPedido prefiere getString("id"): el relajado no devuelve null,
        // sin este stub todos los docs colapsarían a id "" y el cursor no filtra.
        every { s.getString("id") } returns id
        every { s.contains(any<String>()) } returns false
        every { s.getString("numeroOrden") } returns "OC-$id"
        every { s.getString("proveedorNombre") } returns "Prov Test"
        every { s.getString("proveedorId") } returns "prov-1"
        every { s.getString("estado") } returns "RECIBIDO"
        every { s.getLong("fechaEmisionMs") } returns fechaMs
        return s
    }

    private fun servirDocumentos(docs: List<DocumentSnapshot>) {
        val snap = mockk<QuerySnapshot>(relaxed = true)
        every { snap.documents } returns docs
        every { mockQuery.get() } returns Tasks.forResult(snap)
    }

    /** Mes simulado: fechaMs descendente desde base, N documentos. */
    private fun mes(base: Long, n: Int, prefijo: String = "p"): List<DocumentSnapshot> =
        (0 until n).map { i -> snapPedido("$prefijo${i + 1}", base - i * 1000L) }

    @Test
    fun `1 mes con 30 trae 30 sin mas`() = runBlocking {
        servirDocumentos(mes(1_000_000L, 30))
        val res = PedidoCompraRepository(firestore = mockDb).cargarTramoHistorial(2026, 2).getOrThrow()
        assertEquals(30, res.pedidos.size)
        assertFalse(res.hayMas)
        assertNull(res.cursorSiguiente)
    }

    @Test
    fun `2 mes con 137 trae 50 y avisa`() = runBlocking {
        servirDocumentos(mes(1_000_000L, 51))
        val res = PedidoCompraRepository(firestore = mockDb).cargarTramoHistorial(2026, 2).getOrThrow()
        assertEquals(50, res.pedidos.size)
        assertTrue(res.hayMas)
        assertTrue((res.cursorSiguiente?.fechaMs ?: 0L) > 0L)
    }

    @Test
    fun `3 mes con exactamente 50 no promete mas`() = runBlocking {
        servirDocumentos(mes(1_000_000L, 50))
        val res = PedidoCompraRepository(firestore = mockDb).cargarTramoHistorial(2026, 2).getOrThrow()
        assertEquals(50, res.pedidos.size)
        assertFalse(res.hayMas)
        assertNull(res.cursorSiguiente)
    }

    @Test
    fun `4 mes con exactamente 51 promete un tramo mas`() = runBlocking {
        servirDocumentos(mes(1_000_000L, 51))
        val res = PedidoCompraRepository(firestore = mockDb).cargarTramoHistorial(2026, 2).getOrThrow()
        assertEquals(50, res.pedidos.size)
        assertTrue(res.hayMas)
    }

    @Test
    fun `5 mes vacio trae 0 sin mas`() = runBlocking {
        servirDocumentos(emptyList())
        val res = PedidoCompraRepository(firestore = mockDb).cargarTramoHistorial(2026, 2).getOrThrow()
        assertTrue(res.pedidos.isEmpty())
        assertFalse(res.hayMas)
        assertNull(res.cursorSiguiente)
    }

    @Test
    fun `6 dos clics no repiten ninguno`() = runBlocking {
        val repo = PedidoCompraRepository(firestore = mockDb)
        servirDocumentos(mes(1_000_000L, 51))
        val primero = repo.cargarTramoHistorial(2026, 2).getOrThrow()
        assertTrue(primero.hayMas)
        val cursor = primero.cursorSiguiente!!

        // El servidor repite el borde real (p50, último de la página 1) + 5 nuevos.
        val bordeReal = listOf(snapPedido("p50", 1_000_000L - 49 * 1000L))
        val nuevos = (52..56).map { i -> snapPedido("p$i", 1_000_000L - (i - 1) * 1000L) }
        servirDocumentos(bordeReal + nuevos)
        val segundo = repo.cargarTramoHistorial(2026, 2, cursor).getOrThrow()

        val idsPrimero = primero.pedidos.map { it.id }.toSet()
        val idsSegundo = segundo.pedidos.map { it.id }
        assertTrue("el borde ya visto no vuelve", idsSegundo.none { it in idsPrimero })
        assertTrue("los nuevos sí llegan", (52..56).all { "p$it" in idsSegundo })
        assertEquals(idsSegundo.size, idsSegundo.toSet().size)
        assertFalse(segundo.hayMas)
    }

    @Test
    fun `7 empate de milisegundo no salta ni repite`() = runBlocking {
        val repo = PedidoCompraRepository(firestore = mockDb)
        // 49 con fecha única + 2 empatados en el borde (50 y 51 llegan, se muestran 50).
        val base = mes(1_000_000L, 49)
        val empatados = listOf(snapPedido("pe1", 951_000L), snapPedido("pe2", 951_000L))
        servirDocumentos(base + empatados.take(1) + empatados.takeLast(1))
        val primero = repo.cargarTramoHistorial(2026, 2).getOrThrow()
        assertEquals(50, primero.pedidos.size)
        assertTrue(primero.hayMas)
        val cursor = primero.cursorSiguiente!!
        assertTrue(cursor.idsVistosEnBorde.contains("pe1"))

        // Segundo tramo: el borde repetido (pe1 visto) + pe2 nuevo + resto.
        val resto = listOf(snapPedido("pe3", 950_000L))
        servirDocumentos(listOf(snapPedido("pe1", 951_000L)) + empatados.takeLast(1) + resto)
        val segundo = repo.cargarTramoHistorial(2026, 2, cursor).getOrThrow()

        val ids = segundo.pedidos.map { it.id }
        assertTrue("pe2 es nuevo y debe llegar", ids.contains("pe2"))
        assertFalse("pe1 ya se vio y no debe repetirse", ids.contains("pe1"))
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `contar trae solo el numero una vez`() = runBlocking {
        val mockAgg = mockk<AggregateQuery>(relaxed = true)
        val mockAggSnap = mockk<AggregateQuerySnapshot>(relaxed = true)
        every { mockAggSnap.count } returns 137L
        // count() se llama sobre el query filtrado, no sobre la colección.
        every { mockQuery.count() } returns mockAgg
        every { mockAgg.get(AggregateSource.SERVER) } returns Tasks.forResult(mockAggSnap)

        val total = PedidoCompraRepository(firestore = mockDb).contarHistorialDelMes(2026, 2).getOrThrow()
        assertEquals(137, total)
    }
}
