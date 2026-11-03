package com.app.administradorfarmadon.inventario.compartido.datos

import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bitácora de cierre de unir/renombrar categorías (CRÍTICA 6).
 *
 * El origen se borra solo cuando el servidor confirma que nadie lo usa y que
 * el destino existe: ante otra terminal tocando lo mismo, ningún producto ni
 * categoría queda huérfano. Toda falla sale con conteo real + causa en
 * palabras simples + siguiente paso.
 */
class MoverCategoriaJournalTest {

    @Test
    fun unir_sinVinculadosYDestinoExiste_borraOrigen() {
        val cierre = JournalMantenimientoCategoria.decidirCierreMover(
            vinculadosRestantes = 0,
            destinoExiste = true
        )

        assertEquals(
            JournalMantenimientoCategoria.CierreMover.BorrarOrigen,
            cierre
        )
    }

    @Test
    fun unir_conVinculados_noBorraYAvisaReintento() {
        val cierre = JournalMantenimientoCategoria.decidirCierreMover(
            vinculadosRestantes = 3,
            destinoExiste = true
        ) as JournalMantenimientoCategoria.CierreMover.QuedanVinculados

        assertEquals(3, cierre.restantes)
        val mensaje = JournalMantenimientoCategoria.mensajeQuedanVinculados(10, cierre.restantes)
        assertTrue(mensaje.contains("10"))
        assertTrue(mensaje.contains("3"))
        assertTrue(mensaje.contains("no se duplica"))
    }

    @Test
    fun unir_sinDestino_noBorraAunqueNoQuedeNadie() {
        val cierre = JournalMantenimientoCategoria.decidirCierreMover(
            vinculadosRestantes = 0,
            destinoExiste = false
        )

        assertEquals(
            JournalMantenimientoCategoria.CierreMover.DestinoDesaparecido,
            cierre
        )
        val mensaje = JournalMantenimientoCategoria.mensajeDestinoDesaparecido(7)
        assertTrue(mensaje.contains("7"))
        assertTrue(mensaje.contains("administrador"))
    }

    @Test
    fun unir_sinDestinoYConVinculados_mandaElDestino() {
        // Solo se aconseja reintentar cuando el reintento puede terminar.
        val cierre = JournalMantenimientoCategoria.decidirCierreMover(
            vinculadosRestantes = 5,
            destinoExiste = false
        )

        assertEquals(
            JournalMantenimientoCategoria.CierreMover.DestinoDesaparecido,
            cierre
        )
    }

    @Test
    fun renombrar_sinRezagados_quedaCompleto() {
        val cierre = JournalMantenimientoCategoria.decidirCierreRenombre(rezagados = 0)

        assertEquals(
            JournalMantenimientoCategoria.CierreRenombre.Completo,
            cierre
        )
    }

    @Test
    fun renombrar_conRezagados_pideReintentoConConteo() {
        val cierre = JournalMantenimientoCategoria.decidirCierreRenombre(rezagados = 2)
            as JournalMantenimientoCategoria.CierreRenombre.QuedanRezagados

        assertEquals(2, cierre.restantes)
        val mensaje = JournalMantenimientoCategoria.mensajeQuedanRezagados(8, cierre.restantes)
        assertTrue(mensaje.contains("8"))
        assertTrue(mensaje.contains("2"))
    }

    @Test
    fun fallaMover_conAvance_uneConteoCausaYPaso() {
        val aviso = TraductorErroresHumanos.AvisoHumano(
            causa = "Se perdió la conexión con la nube.",
            siguientePaso = "Revisa tu internet y toca Reintentar."
        )

        val mensaje = JournalMantenimientoCategoria.mensajeFallaMover(4, aviso)

        assertTrue(mensaje.contains("4"))
        assertTrue(mensaje.contains("Se perdió la conexión con la nube."))
        assertTrue(mensaje.contains("Revisa tu internet y toca Reintentar."))
        assertTrue(mensaje.contains("no se duplica"))
    }

    @Test
    fun fallaMover_sinAvance_diceQueNadaSeMovio() {
        val aviso = TraductorErroresHumanos.AvisoHumano(
            causa = "Se perdió la conexión con la nube.",
            siguientePaso = "Revisa tu internet y toca Reintentar."
        )

        val mensaje = JournalMantenimientoCategoria.mensajeFallaMover(0, aviso)

        assertTrue(mensaje.startsWith("No se movió nada."))
        assertTrue(mensaje.contains("Se perdió la conexión con la nube."))
    }

    @Test
    fun fallaRenombre_conAvance_uneConteoCausaYPaso() {
        val aviso = TraductorErroresHumanos.traducir(
            Exception("PERMISSION_DENIED: Missing or insufficient permissions"),
            "renombrar la categoría"
        )

        val mensaje = JournalMantenimientoCategoria.mensajeFallaRenombre(6, aviso)

        assertTrue(mensaje.contains("6"))
        assertTrue(mensaje.contains("No tienes permiso para renombrar la categoría."))
        assertTrue(mensaje.contains("Pide a tu administrador que revise tu acceso."))
    }

    @Test
    fun destinoAusente_diceQueNadaSeToco() {
        val aviso = TraductorErroresHumanos.traducir(
            Exception("NOT_FOUND: categoria destino"),
            "unir las categorías"
        )

        val mensaje = JournalMantenimientoCategoria.mensajeDestinoAusente(aviso)

        assertTrue(mensaje.startsWith("No se movió nada:"))
        assertTrue(mensaje.contains("Ese dato ya no existe en la nube."))
        assertTrue(mensaje.contains("Vuelve a cargar la lista."))
    }

    @Test
    fun categoriaOcupada_diceQueEspereYQueNoSeTocoNada() {
        val mensaje = JournalMantenimientoCategoria.mensajeCategoriaOcupada("Genéricos")

        assertTrue(mensaje.contains("Genéricos"))
        assertTrue(mensaje.contains("Otra terminal"))
        assertTrue(mensaje.contains("no se tocó nada"))
    }

    @Test
    fun destinoAlcanzado_seAceptaLoQueSePrometio() {
        assertTrue(JournalMantenimientoCategoria.decidirDestinoAlcanzado(alcanzadosEnDestino = 10, movidos = 10))
        assertTrue(JournalMantenimientoCategoria.decidirDestinoAlcanzado(alcanzadosEnDestino = 12, movidos = 10))
    }

    @Test
    fun destinoNoAlcanzado_noSeAceptaYSeAviConLosConteos() {
        assertFalse(JournalMantenimientoCategoria.decidirDestinoAlcanzado(alcanzadosEnDestino = 4, movidos = 10))

        val mensaje = JournalMantenimientoCategoria.mensajeDestinoNoAlcanzado(10, 4, "Medicamentos")

        assertTrue(mensaje.contains("10"))
        assertTrue(mensaje.contains("4"))
        assertTrue(mensaje.contains("Medicamentos"))
        assertTrue(mensaje.contains("Revisa el catálogo"))
    }
}
