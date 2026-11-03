package com.app.administradorfarmadon.compras.datos

import com.app.administradorfarmadon.compras.logica.MaquinaEstadosPedido
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Transaction
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

/**
 * Pruebas del movimiento entre pedidosAbiertos y pedidosHistorial (§9.2).
 * Lógica pura con Firestore mockeado: ningún dato toca Firestore real (R11).
 */
class TransicionPedidoNodoTest {

    private val rutaAbierto = "farmacias/F/sucursales/S/pedidosAbiertos/P1"
    private val rutaHistorial = "farmacias/F/sucursales/S/pedidosHistorial/P1"

    private fun refs(): Pair<DocumentReference, DocumentReference> {
        val refAbierto = mockk<DocumentReference>(relaxed = true) {
            every { path } returns rutaAbierto
        }
        val refHistorial = mockk<DocumentReference>(relaxed = true) {
            every { path } returns rutaHistorial
        }
        return refAbierto to refHistorial
    }

    private fun snapEn(ref: DocumentReference, datos: Map<String, Any?> = mapOf("id" to "P1", "estado" to "ENVIADO")): DocumentSnapshot {
        return mockk(relaxed = true) {
            every { reference } returns ref
            every { exists() } returns true
            @Suppress("UNCHECKED_CAST")
            every { data } returns (datos as Map<String, Any>)
        }
    }

    @Test
    fun `1 ENVIADO a ENTREGA_PARCIAL se queda en abiertos`() {
        val (refAbierto, refHistorial) = refs()
        val tx = mockk<Transaction>(relaxed = true)
        val snap = snapEn(refAbierto)

        aplicarEstadoYUbicar(tx, refAbierto, refHistorial, snap, mapOf("estado" to "ENTREGA_PARCIAL"))

        verify { tx.update(refAbierto, any<Map<String, Any>>()) }
        verify(exactly = 0) { tx.set(any<DocumentReference>(), any<Any>()) }
        verify(exactly = 0) { tx.delete(any<DocumentReference>()) }
    }

    @Test
    fun `2 ENTREGA_PARCIAL a RECIBIDO se mueve a historial`() {
        val (refAbierto, refHistorial) = refs()
        val tx = mockk<Transaction>(relaxed = true)
        val snap = snapEn(refAbierto, mapOf("id" to "P1", "estado" to "ENTREGA_PARCIAL", "numeroOrden" to "O-1"))

        aplicarEstadoYUbicar(tx, refAbierto, refHistorial, snap, mapOf("estado" to "RECIBIDO"))

        val refCap = slot<DocumentReference>()
        verify { tx.set(capture(refCap), any<Map<String, Any>>()) }
        assertEquals(refHistorial, refCap.captured)
        verify { tx.delete(refAbierto) }
        verify(exactly = 0) { tx.update(any<DocumentReference>(), any<Map<String, Any>>()) }
    }

    @Test
    fun `3 ENVIADO a CANCELADO se mueve a historial`() {
        val (refAbierto, refHistorial) = refs()
        val tx = mockk<Transaction>(relaxed = true)
        val snap = snapEn(refAbierto)

        aplicarEstadoYUbicar(tx, refAbierto, refHistorial, snap, mapOf("estado" to "CANCELADO"))

        val refCap = slot<DocumentReference>()
        verify { tx.set(capture(refCap), any<Map<String, Any>>()) }
        assertEquals(refHistorial, refCap.captured)
        verify { tx.delete(refAbierto) }
    }

    @Test
    fun `4 ENTREGA_PARCIAL a COMPLETADA_AJUSTE se mueve a historial`() {
        val (refAbierto, refHistorial) = refs()
        val tx = mockk<Transaction>(relaxed = true)
        val snap = snapEn(refAbierto, mapOf("id" to "P1", "estado" to "ENTREGA_PARCIAL"))

        aplicarEstadoYUbicar(tx, refAbierto, refHistorial, snap, mapOf("estado" to "COMPLETADA_AJUSTE"))

        val refCap = slot<DocumentReference>()
        verify { tx.set(capture(refCap), any<Map<String, Any>>()) }
        assertEquals(refHistorial, refCap.captured)
        verify { tx.delete(refAbierto) }
    }

    @Test
    fun `5 RECIBIDO en historial solo actualiza historial`() {
        val (refAbierto, refHistorial) = refs()
        val tx = mockk<Transaction>(relaxed = true)
        val snap = snapEn(refHistorial, mapOf("id" to "P1", "estado" to "RECIBIDO"))

        aplicarEstadoYUbicar(tx, refAbierto, refHistorial, snap, mapOf("estado" to "RECIBIDO", "montoFacturadoReal" to 10.0))

        verify { tx.update(refHistorial, any<Map<String, Any>>()) }
        verify(exactly = 0) { tx.delete(any<DocumentReference>()) }
        verify(exactly = 0) { tx.set(any<DocumentReference>(), any<Any>()) }
    }

    @Test
    fun `6 estado inventado lanza y no escribe nada`() {
        val (refAbierto, refHistorial) = refs()
        val tx = mockk<Transaction>(relaxed = true)
        val snap = snapEn(refAbierto)

        try {
            aplicarEstadoYUbicar(tx, refAbierto, refHistorial, snap, mapOf("estado" to "INVENTADO"))
            fail("Debió lanzar IllegalStateException")
        } catch (e: IllegalStateException) {
            // Esperado: falla cerrada.
        }

        verify(exactly = 0) { tx.update(any<DocumentReference>(), any<Map<String, Any>>()) }
        verify(exactly = 0) { tx.set(any<DocumentReference>(), any<Any>()) }
        verify(exactly = 0) { tx.delete(any<DocumentReference>()) }
    }

    @Test
    fun `7 estado ausente lanza y no escribe nada`() {
        val (refAbierto, refHistorial) = refs()
        val tx = mockk<Transaction>(relaxed = true)
        val snap = snapEn(refAbierto)

        try {
            aplicarEstadoYUbicar(tx, refAbierto, refHistorial, snap, emptyMap())
            fail("Debió lanzar IllegalStateException")
        } catch (e: IllegalStateException) {
            // Esperado: falla cerrada.
        }

        verify(exactly = 0) { tx.update(any<DocumentReference>(), any<Map<String, Any>>()) }
        verify(exactly = 0) { tx.set(any<DocumentReference>(), any<Any>()) }
        verify(exactly = 0) { tx.delete(any<DocumentReference>()) }
    }

    @Test
    fun `8 DESCONOCIDO nunca se escribe`() {
        val (refAbierto, refHistorial) = refs()
        val tx = mockk<Transaction>(relaxed = true)
        val snap = snapEn(refAbierto)

        try {
            aplicarEstadoYUbicar(tx, refAbierto, refHistorial, snap, mapOf("estado" to "DESCONOCIDO"))
            fail("Debió lanzar IllegalStateException")
        } catch (e: IllegalStateException) {
            // Decisión del dueño: no debe existir pedido desconocido.
        }

        verify(exactly = 0) { tx.update(any<DocumentReference>(), any<Map<String, Any>>()) }
        verify(exactly = 0) { tx.set(any<DocumentReference>(), any<Any>()) }
        verify(exactly = 0) { tx.delete(any<DocumentReference>()) }
    }

    @Test
    fun `leerPedidoEnTx devuelve el abierto cuando existe`() {
        val (refAbierto, refHistorial) = refs()
        val tx = mockk<Transaction>(relaxed = true)
        val snapAbierto = snapEn(refAbierto)
        every { tx.get(refAbierto) } returns snapAbierto

        val res = leerPedidoEnTx(tx, refAbierto, refHistorial)

        assertEquals(snapAbierto, res)
    }

    @Test
    fun `leerPedidoEnTx cae a historial cuando el abierto no existe`() {
        val (refAbierto, refHistorial) = refs()
        val tx = mockk<Transaction>(relaxed = true)
        val snapVacio = mockk<DocumentSnapshot>(relaxed = true) {
            every { exists() } returns false
        }
        val snapHistorial = snapEn(refHistorial, mapOf("id" to "P1", "estado" to "RECIBIDO"))
        every { tx.get(refAbierto) } returns snapVacio
        every { tx.get(refHistorial) } returns snapHistorial

        val res = leerPedidoEnTx(tx, refAbierto, refHistorial)

        assertEquals(snapHistorial, res)
    }

    @Test
    fun `leerPedidoEnTx devuelve null cuando no existe en ningun nodo`() {
        val (refAbierto, refHistorial) = refs()
        val tx = mockk<Transaction>(relaxed = true)
        val snapVacio = mockk<DocumentSnapshot>(relaxed = true) {
            every { exists() } returns false
        }
        every { tx.get(refAbierto) } returns snapVacio
        every { tx.get(refHistorial) } returns snapVacio

        assertNull(leerPedidoEnTx(tx, refAbierto, refHistorial))
    }

    @Test
    fun `DESCONOCIDO solo pertenece al historial en lectura`() {
        assertEquals(false, MaquinaEstadosPedido.perteneceAEnCamino("DESCONOCIDO"))
        assertEquals(true, MaquinaEstadosPedido.perteneceAHistorial("DESCONOCIDO"))
    }

    @Test
    fun `cada estado operativo pertenece exactamente a un nodo`() {
        val abiertos = listOf("ENVIADO", "ENTREGA_PARCIAL")
        val historial = listOf("RECIBIDO", "CANCELADO", "COMPLETADA_AJUSTE")
        abiertos.forEach {
            assertEquals(true, MaquinaEstadosPedido.perteneceAEnCamino(it))
            assertEquals(false, MaquinaEstadosPedido.perteneceAHistorial(it))
        }
        historial.forEach {
            assertEquals(false, MaquinaEstadosPedido.perteneceAEnCamino(it))
            assertEquals(true, MaquinaEstadosPedido.perteneceAHistorial(it))
        }
        // BORRADOR no es documento de pedido: ningún nodo.
        assertEquals(false, MaquinaEstadosPedido.perteneceAEnCamino("BORRADOR"))
        assertEquals(false, MaquinaEstadosPedido.perteneceAHistorial("BORRADOR"))
    }

    @Test
    fun `versionIncrementada incrementa version existente o arranca en 1`() {
        val snapSinVersion = mockk<DocumentSnapshot> {
            every { getLong("version") } returns null
        }
        assertEquals(1L, versionIncrementada(snapSinVersion))

        val snapConVersion3 = mockk<DocumentSnapshot> {
            every { getLong("version") } returns 3L
        }
        assertEquals(4L, versionIncrementada(snapConVersion3))
    }

    @Test
    fun `aplicarEstadoYUbicar inyecta version incrementada y limpia presencia al mover a historial`() {
        val (refAbierto, refHistorial) = refs()
        val tx = mockk<Transaction>(relaxed = true)
        val snapAbierto = mockk<DocumentSnapshot>(relaxed = true) {
            every { reference } returns refAbierto
            every { exists() } returns true
            every { getLong("version") } returns 2L
            every { data } returns mapOf(
                "id" to "P1",
                "estado" to "ENTREGA_PARCIAL",
                "recepcionEditandoPor" to "Juan",
                "recepcionEditandoMs" to 123456L
            )
        }

        val slotSet = slot<Map<String, Any?>>()
        every { tx.set(refHistorial, capture(slotSet)) } returns tx

        aplicarEstadoYUbicar(tx, refAbierto, refHistorial, snapAbierto, mapOf("estado" to "RECIBIDO"))

        val dataFinal = slotSet.captured
        assertEquals(3L, dataFinal["version"])
        assertEquals("RECIBIDO", dataFinal["estado"])
        // Se borran las marcas de presencia viva al ir a historial
        assertNull(dataFinal["recepcionEditandoPor"])
        assertNull(dataFinal["recepcionEditandoMs"])
    }
}
