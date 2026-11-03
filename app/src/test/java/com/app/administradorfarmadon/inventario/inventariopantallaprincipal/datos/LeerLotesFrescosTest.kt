package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos

import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.`when`

class LeerLotesFrescosTest {

    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)
    private val mockProductoRef = mockk<DocumentReference>(relaxed = true)
    private val mockInventarioCol = mockk<CollectionReference>(relaxed = true)
    private val mockSucursalDoc = mockk<DocumentReference>(relaxed = true)
    private val mockSucursalesCol = mockk<CollectionReference>(relaxed = true)
    private val mockFarmaciaDoc = mockk<DocumentReference>(relaxed = true)
    private val mockFarmaciasCol = mockk<CollectionReference>(relaxed = true)
    private val mockAppDoc = mockk<DocumentReference>(relaxed = true)
    private val mockFarmaciappCol = mockk<CollectionReference>(relaxed = true)

    @Before
    fun setUp() {
        every { mockInventarioCol.document(any()) } returns mockProductoRef
        every { mockSucursalDoc.collection("inventario") } returns mockInventarioCol
        every { mockSucursalesCol.document(any()) } returns mockSucursalDoc
        every { mockFarmaciaDoc.collection("sucursales") } returns mockSucursalesCol
        every { mockFarmaciasCol.document(any()) } returns mockFarmaciaDoc
        every { mockAppDoc.collection("farmacias") } returns mockFarmaciasCol
        every { mockFarmaciappCol.document("app") } returns mockAppDoc
        every { mockDb.collection("farmaciapp") } returns mockFarmaciappCol
    }

    @Test
    fun `producto existente con lotes devuelve lotes`() = runBlocking {
        @Suppress("UNCHECKED_CAST")
        val lotesMap = mapOf("LOT-1" to mapOf("cantidad" to 10.0)) as Map<String, Any>
        val snap = org.mockito.Mockito.mock(DocumentSnapshot::class.java)
        `when`(snap.exists()).thenReturn(true)
        `when`(snap.get("lotes")).thenReturn(lotesMap)
        every { mockProductoRef.get() } returns Tasks.forResult(snap)

        val repo = InventarioFirestoreRepository(mockDb)
        val result = repo.leerLotesFrescos("FARM-1", "SUC-1", listOf("PROD-1"))

        assertTrue(result.isSuccess)
        val lotes = result.getOrThrow()
        assertTrue(lotes.containsKey("PROD-1"))
        assertEquals(10.0, (lotes["PROD-1"]?.get("LOT-1") as? Map<*, *>)?.get("cantidad"))
    }

    @Test
    fun `producto existente sin campo lotes devuelve mapa vacio`() = runBlocking {
        val snap = org.mockito.Mockito.mock(DocumentSnapshot::class.java)
        `when`(snap.exists()).thenReturn(true)
        `when`(snap.get("lotes")).thenReturn(emptyMap<String, Any>())
        every { mockProductoRef.get() } returns Tasks.forResult(snap)

        val repo = InventarioFirestoreRepository(mockDb)
        val result = repo.leerLotesFrescos("FARM-1", "SUC-1", listOf("PROD-1"))

        assertTrue(result.isSuccess)
        val lotes = result.getOrThrow()
        assertTrue(lotes.containsKey("PROD-1"))
        assertTrue(lotes["PROD-1"]?.isEmpty() == true)
    }

    @Test
    fun `producto inexistente se omite del resultado`() = runBlocking {
        val snap = org.mockito.Mockito.mock(DocumentSnapshot::class.java)
        `when`(snap.exists()).thenReturn(false)
        every { mockProductoRef.get() } returns Tasks.forResult(snap)

        val repo = InventarioFirestoreRepository(mockDb)
        val result = repo.leerLotesFrescos("FARM-1", "SUC-1", listOf("PROD-INEXISTENTE"))

        assertTrue(result.isSuccess)
        assertFalse(result.getOrThrow().containsKey("PROD-INEXISTENTE"))
    }

    @Test
    fun `error de lectura devuelve failure`() = runBlocking {
        every { mockProductoRef.get() } throws RuntimeException("Error de red")

        val repo = InventarioFirestoreRepository(mockDb)
        val result = repo.leerLotesFrescos("FARM-1", "SUC-1", listOf("PROD-1"))

        assertTrue(result.isFailure)
    }

    @Test
    fun `ids vacios devuelve mapa vacio sin consultar`() = runBlocking {
        val repo = InventarioFirestoreRepository(mockDb)
        val result = repo.leerLotesFrescos("FARM-1", "SUC-1", emptyList())

        assertTrue(result.isSuccess)
        assertTrue(result.getOrThrow().isEmpty())
    }

    @Test
    fun `varios productos en paralelo conservan cada lote en su producto`() = runBlocking {
        val refA = mockk<DocumentReference>(relaxed = true)
        val refB = mockk<DocumentReference>(relaxed = true)
        val lotesA: Map<String, Any> = mapOf("LOT-A" to mapOf("cantidad" to 1.0))
        val lotesB: Map<String, Any> = mapOf("LOT-B" to mapOf("cantidad" to 2.0))
        val snapA = org.mockito.Mockito.mock(DocumentSnapshot::class.java)
        `when`(snapA.exists()).thenReturn(true)
        `when`(snapA.get("lotes")).thenReturn(lotesA)
        val snapB = org.mockito.Mockito.mock(DocumentSnapshot::class.java)
        `when`(snapB.exists()).thenReturn(true)
        `when`(snapB.get("lotes")).thenReturn(lotesB)
        every { mockInventarioCol.document("PROD-A") } returns refA
        every { mockInventarioCol.document("PROD-B") } returns refB
        every { refA.get() } returns Tasks.forResult(snapA)
        every { refB.get() } returns Tasks.forResult(snapB)

        val repo = InventarioFirestoreRepository(mockDb)
        val result = repo.leerLotesFrescos("FARM-1", "SUC-1", listOf("PROD-A", "PROD-B"))

        assertTrue(result.isSuccess)
        val lotes = result.getOrThrow()
        assertEquals(2, lotes.size)
        assertTrue((lotes["PROD-A"] ?: emptyMap()).containsKey("LOT-A"))
        assertTrue((lotes["PROD-B"] ?: emptyMap()).containsKey("LOT-B"))
    }
}
