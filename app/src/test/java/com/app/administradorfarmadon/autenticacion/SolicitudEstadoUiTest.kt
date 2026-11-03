package com.app.administradorfarmadon.autenticacion

import com.app.administradorfarmadon.autenticacion.login.logica.SolicitudEstadoUi
import com.app.administradorfarmadon.autenticacion.login.logica.TonoEstadoSolicitud
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Prueba la única verdad del estado de solicitud: rótulo, mensaje y tono.
 * Un estado desconocido jamás se pinta como éxito ni se disfraza de trámite.
 */
class SolicitudEstadoUiTest {

    @Test
    fun `cada estado conocido tiene su rotulo real`() {
        assertEquals("APROBADA", SolicitudEstadoUi(estado = "aprobada").etiqueta)
        assertEquals("EN REVISIÓN", SolicitudEstadoUi(estado = "en_revision").etiqueta)
        assertEquals("RECHAZADA", SolicitudEstadoUi(estado = "rechazada").etiqueta)
        assertEquals("OBSERVADA", SolicitudEstadoUi(estado = "observada").etiqueta)
        assertEquals("PENDIENTE", SolicitudEstadoUi(estado = "pendiente").etiqueta)
        assertEquals(
            "CORRECCIÓN SOLICITADA",
            SolicitudEstadoUi(estado = "observada", correccionSolicitada = true).etiqueta
        )
        assertEquals(
            "CORRECCIÓN ENVIADA",
            SolicitudEstadoUi(estado = "observada", correccionSolicitada = true, fechaCorreccion = "hoy").etiqueta
        )
    }

    @Test
    fun `estado desconocido se dice tal cual y jamas se pinta de exito`() {
        val desconocido = SolicitudEstadoUi(estado = "algo_que_nadie_conoce")
        assertEquals("ESTADO DESCONOCIDO", desconocido.etiqueta)
        assertTrue(desconocido.mensaje.contains("No reconocemos"))
        assertFalse(desconocido.mensaje.contains("recibida"))
        assertEquals(TonoEstadoSolicitud.NEUTRO, desconocido.tono)
    }

    @Test
    fun `el mensaje de BRIXO manda sobre el mensaje por defecto`() {
        val estado = SolicitudEstadoUi(estado = "pendiente", mensajeBrixo = "Falta tu RUC legible.")
        assertEquals("Falta tu RUC legible.", estado.mensaje)
    }

    @Test
    fun `observada sin mensaje propio explica que hay observacion`() {
        val estado = SolicitudEstadoUi(estado = "observada")
        assertTrue(estado.mensaje.contains("observación"))
        assertEquals(TonoEstadoSolicitud.ALERTA, estado.tono)
    }

    @Test
    fun `el tono sigue el significado real del estado`() {
        assertEquals(TonoEstadoSolicitud.ERROR, SolicitudEstadoUi(estado = "rechazada").tono)
        assertEquals(TonoEstadoSolicitud.EXITO, SolicitudEstadoUi(estado = "aprobada").tono)
        assertEquals(TonoEstadoSolicitud.ALERTA, SolicitudEstadoUi(estado = "en_revision").tono)
        assertEquals(TonoEstadoSolicitud.ALERTA, SolicitudEstadoUi(estado = "pendiente", correccionSolicitada = true).tono)
        assertEquals(TonoEstadoSolicitud.NEUTRO, SolicitudEstadoUi(estado = "pendiente").tono)
    }
}
