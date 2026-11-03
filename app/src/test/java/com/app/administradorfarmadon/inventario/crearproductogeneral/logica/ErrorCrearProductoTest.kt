package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.compartido.logica.ErrorNube
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Puerta ErrorNube hacia el dueño único (R25). Nota de archivo: nació como
 * ErrorCrearProductoTest; al delegar la voz a TraductorErroresHumanos, los
 * casos fijan que la puerta repite exactamente la voz del dueño.
 */
class ErrorNubeTest {

    @Test
    fun permisoDenegado_pideAlAdministradorConAccion() {
        assertEquals(
            "No tienes permiso para guardar el producto. Pide a tu administrador que revise tu acceso.",
            ErrorNube.mensaje(Exception("PERMISSION_DENIED: Missing or insufficient permissions."), "guardar el producto")
        )
        assertEquals(
            "No tienes permiso para cargar la ficha. Pide a tu administrador que revise tu acceso.",
            ErrorNube.mensaje(Exception("PERMISSION_DENIED: Missing or insufficient permissions."), "cargar la ficha")
        )
    }

    @Test
    fun sinConexion_repiteLaVozDelDueno() {
        assertEquals(
            "Se perdió la conexión con la nube. Revisa tu internet y toca Reintentar.",
            ErrorNube.mensaje(Exception("UNAVAILABLE: The service is currently unavailable."), "guardar el producto")
        )
    }

    @Test
    fun fueraDeLinea_repiteLaVozDelDueno() {
        assertEquals(
            "Se perdió la conexión con la nube. Revisa tu internet y toca Reintentar.",
            ErrorNube.mensaje(Exception("Failed to get document because the client is offline."), "cargar la ficha")
        )
    }

    @Test
    fun contiendaEntreTerminales_repiteLaVozDelDueno() {
        assertEquals(
            "Otra persona tocó lo mismo al mismo tiempo. Espera unos segundos y vuelve a intentarlo.",
            ErrorNube.mensaje(Exception("ABORTED: Transaction aborted."), "guardar los cambios")
        )
    }

    @Test
    fun mensajeDeNegocio_conservaLaCausa_yAgregaPaso() {
        val negocio = "El código '123' ya pertenece al producto 'Panadol'."
        assertEquals(
            "$negocio Revisa el dato e inténtalo de nuevo.",
            ErrorNube.mensaje(IllegalArgumentException(negocio), "guardar el producto")
        )
    }

    @Test
    fun fallaTecnicaDesconocida_noPasaCrudaTraduceConAccion() {
        assertEquals(
            "No se pudo guardar el producto. No fue tu conexión ni un dato tuyo: nada se perdió.",
            ErrorNube.mensaje(Exception("INTERNAL: stream terminated by RST_STREAM"), "guardar el producto")
        )
    }

    @Test
    fun mensajeVacio_caeAlGenericoDelDueno() {
        assertEquals(
            "No se pudo cargar la ficha. No fue tu conexión ni un dato tuyo: nada se perdió.",
            ErrorNube.mensaje(Exception(), "cargar la ficha")
        )
    }
}
