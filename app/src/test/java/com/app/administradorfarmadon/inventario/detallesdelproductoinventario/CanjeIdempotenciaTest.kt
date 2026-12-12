package com.app.administradorfarmadon.inventario.detallesdelproductoinventario

import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.LotesDevolucionCanjeRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * El canje no se duplica al reintentar: la identidad es estable y un corte
 * de red o tiempo agotado queda pendiente de confirmar, nunca permanente.
 */
class CanjeIdempotenciaTest {

    private val repo = LotesDevolucionCanjeRepository(mockk(relaxed = true))

    @Test
    fun `identidad conserva la operacionId que trae la operacion`() {
        assertEquals("op-123", repo.resolverIdentidadCanje("  op-123  ", "huella-abc"))
    }

    @Test
    fun `identidad sin operacionId usa la huella y es estable entre intentos`() {
        val primerIntento = repo.resolverIdentidadCanje("", "huella-estable-9f")
        val segundoIntento = repo.resolverIdentidadCanje("   ", "huella-estable-9f")

        assertEquals("huella-estable-9f", primerIntento)
        assertEquals(primerIntento, segundoIntento)
    }

    @Test
    fun `identidad sin operacionId ni huella genera una nueva no vacia`() {
        val identidad = repo.resolverIdentidadCanje("", "")

        assertTrue(identidad.isNotBlank())
        assertNotEquals(identidad, repo.resolverIdentidadCanje("", ""))
    }

    @Test
    fun `timeout de red queda desconocido con siguiente paso, nunca permanente`() {
        listOf(
            SocketTimeoutException("Read timed out"),
            UnknownHostException("firestore.googleapis.com"),
            Exception("DEADLINE_EXCEEDED: Deadline expired before operation could complete")
        ).forEach { error ->
            val res = repo.clasificarFallaCanje(error)

            assertTrue("Se esperaba Desconocido para $error", res is ResultadoOperacionFinanciera.Desconocido)
            val motivo = (res as ResultadoOperacionFinanciera.Desconocido).motivo
            assertTrue(
                "El aviso debe dar un siguiente paso para $error: $motivo",
                motivo.contains("intent", ignoreCase = true)
            )
        }
    }

    @Test
    fun `falla de la nube por codigo queda desconocida aunque el texto no avise`() {
        val res = repo.clasificarFallaCanje(
            FirebaseFirestoreException("El servidor tardó en responder", FirebaseFirestoreException.Code.UNAVAILABLE)
        )

        assertTrue(res is ResultadoOperacionFinanciera.Desconocido)
    }

    @Test
    fun `falla que no es de red sigue siendo permanente`() {
        val res = repo.clasificarFallaCanje(IllegalStateException("El lote origen ya no está disponible."))

        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        assertEquals(
            "El lote origen ya no está disponible.",
            (res as ResultadoOperacionFinanciera.ErrorPermanente).causa
        )
    }
}
