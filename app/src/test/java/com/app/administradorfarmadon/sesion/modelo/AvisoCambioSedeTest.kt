package com.app.administradorfarmadon.sesion.modelo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas del aviso de cambio de sede (JVM puro).
 * Cada fábrica arma un diálogo Origen → Destino que espera el "Entendido".
 */
class AvisoCambioSedeTest {

    @Test
    fun `porReubicacion_nombraOrigenYDestino_yMencionaElBorrador`() {
        val aviso = AvisoCambioSede.porReubicacion("Sucursal Norte", "Sede Principal")

        assertEquals("Fuiste asignado a otra sede", aviso.titulo)
        assertTrue(aviso.mensaje.contains("Sucursal Norte"))
        assertTrue(aviso.mensaje.contains("Sede Principal"))
        assertTrue(aviso.mensaje.contains("borrador"))
        assertEquals("Entendido, operar en Sede Principal", aviso.textoBoton)
    }

    @Test
    fun `porSedeCaida_enMantenimiento_usaTonoDePausa`() {
        val aviso = AvisoCambioSede.porSedeCaida("Sucursal Norte", "Sede Principal", true)

        assertEquals("Tu sede dejó de estar disponible", aviso.titulo)
        assertTrue(aviso.mensaje.contains("mantenimiento temporal"))
        assertTrue(aviso.mensaje.contains("Sede Principal"))
    }

    @Test
    fun `porSedeCaida_cerrada_diceQueFueCerrada`() {
        val aviso = AvisoCambioSede.porSedeCaida("Sucursal Norte", "Sede Principal", false)

        assertTrue(aviso.mensaje.contains("fue cerrada"))
        assertTrue(aviso.mensaje.contains("Sede Principal"))
    }

    @Test
    fun `nombresVacios_noInventaNombres_usaTextoGenerico`() {
        val aviso = AvisoCambioSede.porReubicacion("", "")

        assertTrue(aviso.mensaje.contains("tu sede anterior"))
        assertTrue(aviso.mensaje.contains("tu nueva sede"))
    }

    @Test
    fun `alEntrar_conservaElMensajeDelResolvedor`() {
        val aviso = AvisoCambioSede.alEntrar("Tu sede asignada cambió a Sede Sur.")

        assertEquals("Cambio de sede", aviso.titulo)
        assertEquals("Tu sede asignada cambió a Sede Sur.", aviso.mensaje)
        assertEquals("Entendido", aviso.textoBoton)
    }
}
