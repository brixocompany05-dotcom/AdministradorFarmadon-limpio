package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Dueño único de avisos humanos de la lista (R25): cada falla técnica sale
 * como causa en palabras simples + siguiente paso. Nada crudo en inglés
 * llega a la pantalla.
 */
class TraductorErroresHumanosTest {

    @Test
    fun conexionPerdida_daCausaSimple_yPideRevisarInternet() {
        listOf(
            Exception("UNAVAILABLE: The service is currently unavailable"),
            Exception("Client is offline"),
            Exception("Unable to resolve host \"firestore.googleapis.com\""),
            java.net.UnknownHostException("firestore.googleapis.com")
        ).forEach { error ->
            val aviso = TraductorErroresHumanos.traducir(error, "cargar tu inventario")

            assertEquals("Se perdió la conexión con la nube.", aviso.causa)
            assertEquals("Revisa tu internet y toca Reintentar.", aviso.siguientePaso)
        }
    }

    @Test
    fun permisoDenegado_pideAlAdministrador() {
        val aviso = TraductorErroresHumanos.traducir(
            Exception("PERMISSION_DENIED: Missing or insufficient permissions"),
            "buscar en tu inventario"
        )

        assertEquals("No tienes permiso para buscar en tu inventario.", aviso.causa)
        assertEquals("Pide a tu administrador que revise tu acceso.", aviso.siguientePaso)
    }

    @Test
    fun contiendaEntreTerminales_pideEsperarYVolverAIntentar() {
        listOf(Exception("ABORTED: Transaction aborted"), Exception("DEADLINE_EXCEEDED: Deadline")).forEach { error ->
            val aviso = TraductorErroresHumanos.traducir(error, "cargar más productos")

            assertEquals("Otra persona tocó lo mismo al mismo tiempo.", aviso.causa)
            assertEquals("Espera unos segundos y vuelve a intentarlo.", aviso.siguientePaso)
        }
    }

    @Test
    fun datoBorrado_pideVolverACargar() {
        val aviso = TraductorErroresHumanos.traducir(Exception("NOT_FOUND: Document missing"), "cargar tu inventario")

        assertEquals("Ese dato ya no existe en la nube.", aviso.causa)
        assertEquals("Vuelve a cargar la lista.", aviso.siguientePaso)
    }

    @Test
    fun nubeOcupada_pideEsperar() {
        val aviso = TraductorErroresHumanos.traducir(Exception("RESOURCE_EXHAUSTED: Quota exceeded"), "cargar tu inventario")

        assertEquals("La nube está ocupada en este momento.", aviso.causa)
        assertEquals("Espera un momento y vuelve a intentarlo.", aviso.siguientePaso)
    }

    @Test
    fun sesionNoValida_diceVolverAEntrar() {
        val aviso = TraductorErroresHumanos.sesionNoValida()

        assertEquals("Tu sesión se venció.", aviso.causa)
        assertEquals("Vuelve a entrar a la aplicación y toca Reintentar.", aviso.siguientePaso)
    }

    @Test
    fun autenticacionTecnica_caeASesion() {
        val aviso = TraductorErroresHumanos.traducir(Exception("UNAUTHENTICATED: Invalid token"), "cargar tu inventario")

        assertEquals(TraductorErroresHumanos.sesionNoValida(), aviso)
    }

    @Test
    fun errorDesconocido_nuncaDevuelveTextoCrudo() {
        val crudo = "INTERNAL: Panic in query engine shard 7 (code 0x3F2A)"
        val aviso = TraductorErroresHumanos.traducir(Exception(crudo), "cargar tu inventario")

        assertEquals("No se pudo cargar tu inventario.", aviso.causa)
        assertEquals("No fue tu conexión ni un dato tuyo: nada se perdió.", aviso.siguientePaso)
        assertFalse(aviso.texto().contains("shard"))
        assertFalse(aviso.texto().contains("0x3F2A"))
    }

    @Test
    fun negocioDeArgumento_conservaLaCausa_yAgregaPaso() {
        val negocio = "El código '123' ya pertenece al producto 'Panadol'."
        val aviso = TraductorErroresHumanos.traducir(IllegalArgumentException(negocio), "guardar el producto")

        assertEquals(negocio, aviso.causa)
        assertTrue(aviso.siguientePaso.isNotBlank())
    }

    @Test
    fun negocioDeEstado_conservaLaCausa_yAgregaPaso() {
        val negocio = "Solo hay 5 disponibles en el lote L1 (2 en cuarentena)."
        val aviso = TraductorErroresHumanos.traducir(IllegalStateException(negocio), "cambiar la cuarentena del lote")

        assertEquals(negocio, aviso.causa)
        assertTrue(aviso.siguientePaso.isNotBlank())
    }

    @Test
    fun aislamientoSeguridad_conservaLaCausa_yAgregaPaso() {
        val negocio = "Aislamiento entre farmacias: el producto no pertenece a tu farmacia."
        val aviso = TraductorErroresHumanos.traducir(SecurityException(negocio), "guardar el producto")

        assertEquals(negocio, aviso.causa)
        assertTrue(aviso.siguientePaso.isNotBlank())
    }

    @Test
    fun errorNulo_daAvisoGenerico() {
        val aviso = TraductorErroresHumanos.traducir(null, "cargar más resultados")

        assertEquals("No se pudo cargar más resultados.", aviso.causa)
        assertTrue(aviso.siguientePaso.isNotBlank())
    }

    @Test
    fun todoAviso_traeSiguientePaso_visible() {
        // Cada aviso termina en un siguiente paso claro (con botón de reintento o sin él).
        val errores: List<Throwable?> = listOf(
            Exception("UNAVAILABLE: down"),
            Exception("PERMISSION_DENIED: no"),
            Exception("ABORTED: clash"),
            Exception("NOT_FOUND: gone"),
            Exception("RESOURCE_EXHAUSTED: busy"),
            Exception("UNAUTHENTICATED: bad token"),
            Exception("SOME_WEIRD_TECHNICAL_FAILURE 500"),
            null
        )

        errores.forEach { error ->
            val aviso = TraductorErroresHumanos.traducir(error, "cargar tu inventario")

            assertTrue(aviso.causa.isNotBlank())
            assertTrue(aviso.siguientePaso.isNotBlank())
            assertTrue(aviso.texto().contains(aviso.causa))
            assertTrue(aviso.texto().contains(aviso.siguientePaso))
        }
        val sesion = TraductorErroresHumanos.sesionNoValida()
        assertTrue(sesion.causa.isNotBlank())
        assertTrue(sesion.siguientePaso.isNotBlank())
    }

    @Test
    fun pendienteSinConfirmar_diceQueNoSeSabe_yPideReintentarSinDuplicar() {
        val aviso = TraductorErroresHumanos.pendienteSinConfirmar("", "el ajuste")

        assertEquals("No se pudo confirmar si se guardó el ajuste.", aviso.causa)
        assertTrue(aviso.siguientePaso.contains("Reintentar"))
        assertTrue(aviso.siguientePaso.contains("no se repetirá"))
        // Nunca se viste de éxito ni de fracaso definitivo.
        assertFalse(aviso.texto().contains("guardado con éxito", ignoreCase = true))
    }

    @Test
    fun pendienteSinConfirmar_conservaElMotivoDelServidor_yAgregaElPaso() {
        val aviso = TraductorErroresHumanos.pendienteSinConfirmar("La nube no respondió a tiempo.", "la devolución")

        assertEquals("La nube no respondió a tiempo.", aviso.causa)
        assertTrue(aviso.texto().contains("Reintentar"))
    }

    @Test
    fun pendienteSinConfirmar_uneCausaYPaso_enUnSoloTexto() {
        val aviso = TraductorErroresHumanos.pendienteSinConfirmar("  ", "el canje")

        assertTrue(aviso.causa.isNotBlank())
        assertTrue(aviso.siguientePaso.isNotBlank())
        assertTrue(aviso.texto().contains(aviso.causa))
        assertTrue(aviso.texto().contains(aviso.siguientePaso))
    }
}
