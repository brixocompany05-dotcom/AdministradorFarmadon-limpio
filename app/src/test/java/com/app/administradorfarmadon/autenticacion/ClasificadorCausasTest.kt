package com.app.administradorfarmadon.autenticacion

import com.app.administradorfarmadon.autenticacion.login.logica.ClasificadorCausas
import com.google.firebase.firestore.FirebaseFirestoreException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * El clasificador es lógica pura: estas pruebas no necesitan Firebase,
 * mocks ni emulador.
 */
class ClasificadorCausasTest {

    @Test
    fun `permiso rechazado no es reintentable`() {
        val causa = ClasificadorCausas.clasificar(
            FirebaseFirestoreException("denegado", FirebaseFirestoreException.Code.PERMISSION_DENIED)
        )

        assertEquals("PERMISSION_DENIED", causa.codigo)
        assertFalse(causa.reintentable)
    }

    @Test
    fun `central sin respuesta es reintentable`() {
        val causa = ClasificadorCausas.clasificar(
            FirebaseFirestoreException("caído", FirebaseFirestoreException.Code.UNAVAILABLE)
        )

        assertEquals("UNAVAILABLE", causa.codigo)
        assertTrue(causa.reintentable)
    }

    @Test
    fun `sin error informa causa desconocida reintentable`() {
        val causa = ClasificadorCausas.clasificar(null)

        assertEquals("DESCONOCIDO", causa.codigo)
        assertTrue(causa.reintentable)
    }

    @Test
    fun `error generico conserva su nombre y detalle`() {
        val causa = ClasificadorCausas.clasificar(Exception("boom"))

        assertEquals("Exception", causa.codigo)
        assertTrue(causa.detalle.contains("boom"))
        assertTrue(causa.reintentable)
    }
}
