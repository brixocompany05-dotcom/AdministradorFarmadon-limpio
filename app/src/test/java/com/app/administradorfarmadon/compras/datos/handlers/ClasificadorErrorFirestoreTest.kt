package com.app.administradorfarmadon.compras.datos.handlers

import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.google.firebase.firestore.FirebaseFirestoreException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class ClasificadorErrorFirestoreTest {

    @Test
    fun `UNAVAILABLE se clasifica como error reintentable`() {
        val ex = FirebaseFirestoreException("Servicio no disponible", FirebaseFirestoreException.Code.UNAVAILABLE)
        assertTrue(ClasificadorErrorFirestore.esErrorReintentable(ex))

        val res = ClasificadorErrorFirestore.clasificar(ex, "Fallback permanente")
        assertTrue(res is ResultadoOperacionFinanciera.ErrorReintentable)
    }

    @Test
    fun `DEADLINE_EXCEEDED se clasifica como error reintentable`() {
        val ex = FirebaseFirestoreException("Tiempo de espera agotado", FirebaseFirestoreException.Code.DEADLINE_EXCEEDED)
        assertTrue(ClasificadorErrorFirestore.esErrorReintentable(ex))

        val res = ClasificadorErrorFirestore.clasificar(ex, "Fallback permanente")
        assertTrue(res is ResultadoOperacionFinanciera.ErrorReintentable)
    }

    @Test
    fun `ABORTED se clasifica como error reintentable`() {
        val ex = FirebaseFirestoreException("Transacción abortada", FirebaseFirestoreException.Code.ABORTED)
        assertTrue(ClasificadorErrorFirestore.esErrorReintentable(ex))

        val res = ClasificadorErrorFirestore.clasificar(ex, "Fallback permanente")
        assertTrue(res is ResultadoOperacionFinanciera.ErrorReintentable)
    }

    @Test
    fun `RESOURCE_EXHAUSTED se clasifica como error reintentable`() {
        val ex = FirebaseFirestoreException("Cuota agotada", FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED)
        assertTrue(ClasificadorErrorFirestore.esErrorReintentable(ex))

        val res = ClasificadorErrorFirestore.clasificar(ex, "Fallback permanente")
        assertTrue(res is ResultadoOperacionFinanciera.ErrorReintentable)
    }

    @Test
    fun `FAILED_PRECONDITION se clasifica como error reintentable`() {
        val ex = FirebaseFirestoreException("Condición previa fallida en transacción", FirebaseFirestoreException.Code.FAILED_PRECONDITION)
        assertTrue(ClasificadorErrorFirestore.esErrorReintentable(ex))

        val res = ClasificadorErrorFirestore.clasificar(ex, "Fallback permanente")
        assertTrue(res is ResultadoOperacionFinanciera.ErrorReintentable)
    }

    @Test
    fun `excepciones de socket y red se clasifican como reintentables`() {
        val exTimeout = SocketTimeoutException("Read timed out")
        assertTrue(ClasificadorErrorFirestore.esErrorReintentable(exTimeout))

        val exHost = UnknownHostException("firestore.googleapis.com")
        assertTrue(ClasificadorErrorFirestore.esErrorReintentable(exHost))

        val exIo = IOException("Broken pipe")
        assertTrue(ClasificadorErrorFirestore.esErrorReintentable(exIo))
    }

    @Test
    fun `PERMISSION_DENIED o ALREADY_EXISTS se clasifican como error permanente`() {
        val ex = FirebaseFirestoreException("Permiso denegado", FirebaseFirestoreException.Code.PERMISSION_DENIED)
        assertFalse(ClasificadorErrorFirestore.esErrorReintentable(ex))

        val res = ClasificadorErrorFirestore.clasificar(ex, "Operación no autorizada")
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        assertEquals("Permiso denegado", (res as ResultadoOperacionFinanciera.ErrorPermanente).causa)
    }

    @Test
    fun `clasificacion por codigo funciona aunque el mensaje de texto no contenga palabras clave`() {
        // Mensaje sin palabras 'UNAVAILABLE', 'Network', 'timeout'
        val ex = FirebaseFirestoreException("Fallo interno en transporte HTTP2", FirebaseFirestoreException.Code.UNAVAILABLE)
        assertTrue(ClasificadorErrorFirestore.esErrorReintentable(ex))

        val exDeadline = FirebaseFirestoreException("El servidor tardó en responder", FirebaseFirestoreException.Code.DEADLINE_EXCEEDED)
        assertTrue(ClasificadorErrorFirestore.esErrorReintentable(exDeadline))

        val exAborted = FirebaseFirestoreException("Conflicto de concurrencia en candado", FirebaseFirestoreException.Code.ABORTED)
        assertTrue(ClasificadorErrorFirestore.esErrorReintentable(exAborted))
    }
}
