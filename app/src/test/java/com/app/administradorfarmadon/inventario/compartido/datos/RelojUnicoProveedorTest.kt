package com.app.administradorfarmadon.inventario.compartido.datos

import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.base_datos.AlertPersistenceManager
import com.google.firebase.Timestamp
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Transaction
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Un solo reloj (F2): las marcas de tiempo de proveedor y de alertas vistas
 * nacen del servidor, nunca del reloj crudo de la tablet.
 *
 * Las reservas usan el centinela del servidor (igual que la ficha); el
 * historial y las alertas —donde el centinela no cabe— usan la hora
 * corregida por el servidor (HoraServidor, dueña única).
 */
class RelojUnicoProveedorTest {

    private val repo = ProveedorRepository(mockk(relaxed = true))

    @Test
    fun `creacion reserva nombre y documento con hora del servidor`() {
        val tx = mockk<Transaction>(relaxed = true)
        val docRef = mockk<DocumentReference>()
        val nombreDocRef = mockk<DocumentReference>()
        val rucDocRef = mockk<DocumentReference>()

        val snapDoc = mockk<DocumentSnapshot>()
        every { snapDoc.exists() } returns false
        every { tx.get(docRef) } returns snapDoc

        val snapNombre = mockk<DocumentSnapshot>()
        every { snapNombre.exists() } returns false
        every { snapNombre.getString("proveedorId") } returns null
        every { tx.get(nombreDocRef) } returns snapNombre

        val snapRuc = mockk<DocumentSnapshot>()
        every { snapRuc.exists() } returns false
        every { tx.get(rucDocRef) } returns snapRuc

        val dataNueva = mapOf("id" to "prov-1", "nombre" to "Droguería Sanitas", "activo" to true)

        repo.aplicarCreacionProveedorEnTx(tx, docRef, nombreDocRef, rucDocRef, "prov-1", "Droguería Sanitas", dataNueva)

        val slotNombre = slot<Map<String, Any?>>()
        val slotRuc = slot<Map<String, Any?>>()
        verify {
            tx.set(nombreDocRef, capture(slotNombre))
            tx.set(rucDocRef, capture(slotRuc))
        }
        assertMarcaServidor(slotNombre.captured["creadoEl"])
        assertMarcaServidor(slotRuc.captured["creadoEl"])
    }

    @Test
    fun `edicion reserva nombre y documento nuevos con hora del servidor`() {
        val tx = mockk<Transaction>(relaxed = true)
        val docRef = mockk<DocumentReference>()
        val nombresCol = mockk<CollectionReference>(relaxed = true)
        val nombreDocRef = mockk<DocumentReference>()
        val rucCol = mockk<CollectionReference>(relaxed = true)
        val rucDocRef = mockk<DocumentReference>()
        val oldDocRef = mockk<DocumentReference>()
        val rucViejoRef = mockk<DocumentReference>()
        val oldKey = repo.llaveNombre("Droguería Antigua")
        val newKey = repo.llaveNombre("Droguería Nueva")

        every { nombresCol.document(oldKey) } returns oldDocRef
        every { rucCol.document("20100000001") } returns rucViejoRef

        val snapDoc = mockk<DocumentSnapshot>()
        every { snapDoc.exists() } returns true
        every { snapDoc.getString("nombre") } returns "Droguería Antigua"
        every { snapDoc.getString("nombreKey") } returns oldKey
        every { snapDoc.getString("idFiscal") } returns "20100000001"
        every { tx.get(docRef) } returns snapDoc

        val snapNuevo = mockk<DocumentSnapshot>()
        every { snapNuevo.exists() } returns false
        every { snapNuevo.getString("proveedorId") } returns null
        every { tx.get(nombreDocRef) } returns snapNuevo

        val snapRucNuevo = mockk<DocumentSnapshot>()
        every { snapRucNuevo.exists() } returns false
        every { tx.get(rucDocRef) } returns snapRucNuevo

        val snapRucViejo = mockk<DocumentSnapshot>()
        every { snapRucViejo.exists() } returns true
        every { snapRucViejo.getString("proveedorId") } returns "prov-1"
        every { tx.get(rucViejoRef) } returns snapRucViejo

        val data = mapOf(
            "id" to "prov-1",
            "nombre" to "Droguería Nueva",
            "nombreKey" to newKey,
            "idFiscal" to "20222222222"
        )

        repo.aplicarEdicionProveedorEnTx(
            tx, docRef, nombresCol, nombreDocRef, rucCol, rucDocRef,
            "prov-1", "Droguería Nueva", newKey, data
        )

        val slotNombre = slot<Map<String, Any?>>()
        val slotRuc = slot<Map<String, Any?>>()
        verify {
            tx.set(nombreDocRef, capture(slotNombre))
            tx.set(rucDocRef, capture(slotRuc))
        }
        assertMarcaServidor(slotNombre.captured["actualizadoEl"])
        assertMarcaServidor(slotRuc.captured["actualizadoEl"])
    }

    @Test
    fun `edicion sin cambios sella reservas del Padre con hora del servidor`() {
        val tx = mockk<Transaction>(relaxed = true)
        val docRef = mockk<DocumentReference>()
        val nombresCol = mockk<CollectionReference>(relaxed = true)
        val nombreDocRef = mockk<DocumentReference>()
        val rucCol = mockk<CollectionReference>(relaxed = true)
        val rucDocRef = mockk<DocumentReference>()
        val mismaKey = repo.llaveNombre("Droguería Sanitas")

        val snapDoc = mockk<DocumentSnapshot>()
        every { snapDoc.exists() } returns true
        every { snapDoc.getString("nombre") } returns "Droguería Sanitas"
        every { snapDoc.getString("nombreKey") } returns mismaKey
        every { snapDoc.getString("idFiscal") } returns "20100000001"
        every { tx.get(docRef) } returns snapDoc

        val snapRucNuevo = mockk<DocumentSnapshot>()
        every { snapRucNuevo.exists() } returns false
        every { tx.get(rucDocRef) } returns snapRucNuevo

        val data = mapOf(
            "id" to "prov-1",
            "nombre" to "Droguería Sanitas",
            "nombreKey" to mismaKey,
            "idFiscal" to "20100000001"
        )

        repo.aplicarEdicionProveedorEnTx(
            tx, docRef, nombresCol, nombreDocRef, rucCol, rucDocRef,
            "prov-1", "Droguería Sanitas", mismaKey, data
        )

        val slotNombre = slot<Map<String, Any?>>()
        val slotRuc = slot<Map<String, Any?>>()
        verify {
            tx.set(nombreDocRef, capture(slotNombre), any<com.google.firebase.firestore.SetOptions>())
            tx.set(rucDocRef, capture(slotRuc), any<com.google.firebase.firestore.SetOptions>())
        }
        assertMarcaServidor(slotNombre.captured["actualizadoEl"])
        assertMarcaServidor(slotRuc.captured["actualizadoEl"])
    }

    @Test
    fun `historial usa hora corregida por el servidor`() {
        val desvio = 3_600_000L
        HoraServidor.establecerOffset(desvio)
        try {
            val marca = repo.marcaHistorialServidor()
            val diferencia = marca.toDate().time - System.currentTimeMillis()
            assertTrue(
                "La marca debe seguir al servidor (desvío $diferencia)",
                diferencia in 3_540_000L..3_660_000L
            )
        } finally {
            HoraServidor.establecerOffset(0L)
        }
    }

    @Test
    fun `alerta vista usa hora corregida por el servidor`() {
        val desvio = 3_600_000L
        HoraServidor.establecerOffset(desvio)
        try {
            val marca = AlertPersistenceManager.marcaVistoServidorMs()
            val diferencia = marca - System.currentTimeMillis()
            assertTrue(
                "La marca debe seguir al servidor (desvío $diferencia)",
                diferencia in 3_540_000L..3_660_000L
            )
        } finally {
            HoraServidor.establecerOffset(0L)
        }
    }

    private fun assertMarcaServidor(valor: Any?) {
        assertNotNull(valor)
        assertFalse(
            "La marca debe nacer del servidor, no del reloj de la tablet",
            valor is Timestamp
        )
        assertTrue("La marca debe ser el centinela del servidor", valor is FieldValue)
    }
}
