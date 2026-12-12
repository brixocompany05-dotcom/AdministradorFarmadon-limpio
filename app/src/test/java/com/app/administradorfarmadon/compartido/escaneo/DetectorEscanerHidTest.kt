package com.app.administradorfarmadon.compartido.escaneo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Detector de ráfaga de escáner HID contra escritura manual.
 *
 * La pistola entrega el código pegado y terminado en ENTER; la persona
 * escribe a velocidad humana. Esta prueba fija esa diferencia para que el
 * POS y la Recepción nunca confundan una cosa con la otra.
 */
class DetectorEscanerHidTest {

    @Test
    fun `la pistola entrega el codigo completo al terminador`() {
        val observador = ObservadorEscanerHid()

        "7751234".forEachIndexed { indice, c ->
            observador.caracter(c, 1_000L + indice * 10L)
        }

        assertTrue(observador.hayRafagaConfirmada)
        assertEquals("7751234", observador.terminador(1_200L))
    }

    @Test
    fun `la escritura humana no produce ningun codigo`() {
        val observador = ObservadorEscanerHid()

        "vitamina".forEachIndexed { indice, c ->
            observador.caracter(c, 1_000L + indice * 250L)
        }

        assertFalse(observador.hayRafagaConfirmada)
        assertNull("El Enter de la persona no debe consumirse como codigo", observador.terminador(4_000L))
    }

    @Test
    fun `una pausa reinicia el búfer para que el siguiente codigo no se mezcle`() {
        val observador = ObservadorEscanerHid()

        "77".forEachIndexed { indice, c -> observador.caracter(c, 1_000L + indice * 10L) }
        // Pausa larga: lo anterior era escritura humana.
        observador.caracter('v', 3_000L)
        // La pistola entra después: su ráfaga no debe mezclarse con lo tecleado.
        "9988".forEachIndexed { indice, c -> observador.caracter(c, 3_300L + indice * 10L) }

        assertEquals("9988", observador.terminador(3_400L))
    }

    @Test
    fun `un codigo demasiado corto no se entrega`() {
        val observador = ObservadorEscanerHid()

        "77".forEachIndexed { indice, c -> observador.caracter(c, 1_000L + indice * 10L) }

        assertNull(observador.terminador(1_100L))
    }

    @Test
    fun `un texto que no parece codigo de barras no se entrega como escaneo`() {
        val observador = ObservadorEscanerHid(
            esCodigoAceptado = ReglasEscanerHid::pareceCodigoDeBarras
        )

        "abc".forEachIndexed { indice, c -> observador.caracter(c, 1_000L + indice * 10L) }

        assertNull(
            "Tres letras tecleadas rapido no son un escaneo",
            observador.terminador(1_100L)
        )
    }

    @Test
    fun `el sufijo residual que deja la pistola se reconoce despues del codigo`() {
        val observador = ObservadorEscanerHid()

        "7751234".forEachIndexed { indice, c -> observador.caracter(c, 1_000L + indice * 10L) }
        observador.terminador(1_200L)

        assertTrue(observador.esSufijoResidual(1_300L))
        assertFalse(observador.esSufijoResidual(2_000L))
    }

    @Test
    fun `el tab de la persona no borra el búfer en curso`() {
        val observador = ObservadorEscanerHid()

        "vit".forEachIndexed { indice, c -> observador.caracter(c, 1_000L + indice * 250L) }
        val antesDelTab = observador.codigoEnCurso

        assertNull(observador.terminadorTab(1_900L))
        assertEquals("El Tab de la persona no borra el búfer", antesDelTab, observador.codigoEnCurso)
    }

    @Test
    fun `el campo retiene el primer caracter hasta saber si es pistola`() {
        val protector = ProtectorCampoEscanerHid()

        val decision = protector.caracter('7', 1_000L, "")

        assertTrue(decision is ProtectorCampoEscanerHid.Decision.Retener)
        assertEquals("", (decision as ProtectorCampoEscanerHid.Decision.Retener).valorBase)
    }

    @Test
    fun `una rafaga devuelve el campo al valor que tenia antes`() {
        val protector = ProtectorCampoEscanerHid()

        protector.caracter('7', 1_000L, "vit")
        val decision = protector.caracter('7', 1_010L, "vit")

        assertTrue(decision is ProtectorCampoEscanerHid.Decision.Rafaga)
        assertEquals("vit", (decision as ProtectorCampoEscanerHid.Decision.Rafaga).valorBase)
    }

    @Test
    fun `la escritura humana vuelve al campo completa y en orden`() {
        val protector = ProtectorCampoEscanerHid()

        protector.caracter('v', 1_000L, "")
        val decision = protector.caracter('i', 1_200L, "")

        assertTrue(decision is ProtectorCampoEscanerHid.Decision.TextoHumano)
        assertEquals("vi", (decision as ProtectorCampoEscanerHid.Decision.TextoHumano).texto)
    }

    @Test
    fun `el caracter retenido vuelve solo cuando vence la espera`() {
        val protector = ProtectorCampoEscanerHid()

        protector.caracter('v', 1_000L, "")

        assertNull("Todavía no venció la espera", protector.expirar(1_050L))

        val decision = protector.expirar(1_200L)
        assertTrue(decision is ProtectorCampoEscanerHid.Decision.TextoHumano)
        assertEquals("v", (decision as ProtectorCampoEscanerHid.Decision.TextoHumano).texto)
    }

    @Test
    fun `el tecleo humano rapido pasa normal sin retener`() {
        val protector = ProtectorCampoEscanerHid()

        protector.caracter('v', 1_000L, "")
        protector.caracter('i', 1_200L, "")
        // Ya estamos en modo humano: el siguiente carácter llega pegado.
        val decision = protector.caracter('t', 1_230L, "vi")

        assertTrue(decision is ProtectorCampoEscanerHid.Decision.DejarPasar)
    }

    @Test
    fun `una rafaga en curso deja pasar la tecla lenta que la cierra`() {
        val protector = ProtectorCampoEscanerHid()

        protector.caracter('7', 1_000L, "")
        protector.caracter('7', 1_010L, "")
        // Llega una tecla lenta: la rafaga terminó y la persona sigue escribiendo.
        val decision = protector.caracter('a', 1_400L, "")

        assertTrue(decision is ProtectorCampoEscanerHid.Decision.DejarPasar)
    }

    @Test
    fun `tres letras tecleadas rapido no se pierden como si fueran un escaneo`() {
        val protector = ProtectorCampoEscanerHid(
            esCodigoAceptado = ReglasEscanerHid::pareceCodigoDeBarras
        )

        protector.caracter('a', 1_000L, "")
        protector.caracter('b', 1_010L, "")

        // No formaron código: cuando vence la espera vuelven al campo intactas.
        val decision = protector.expirar(1_200L)

        assertTrue(decision is ProtectorCampoEscanerHid.Decision.TextoHumano)
        assertEquals("ab", (decision as ProtectorCampoEscanerHid.Decision.TextoHumano).texto)
    }

    @Test
    fun `el enter de la pistola llega caliente y por eso se consume siempre`() {
        val observador = ObservadorEscanerHid()

        "7751234".forEachIndexed { indice, c ->
            observador.caracter(c, 1_000L + indice * 10L)
        }

        // El Enter llega pegado al código: está "caliente" y por eso se consume
        // aunque el código no fuera válido. Así nunca activa un botón con foco.
        assertTrue(observador.entradaCaliente(1_090L))
        assertFalse(observador.entradaCaliente(2_000L))
    }

    @Test
    fun `la entrada humana fria no se consume`() {
        val observador = ObservadorEscanerHid()

        observador.caracter('v', 1_000L)

        assertFalse(
            "Una tecla escrita hace tiempo no debe consumirse",
            observador.entradaCaliente(3_000L)
        )
    }

    @Test
    fun `una rafaga de pistola limpia el texto que la persona ya habia escrito`() {
        val protector = ProtectorCampoEscanerHid(
            esCodigoAceptado = ReglasEscanerHid::pareceCodigoDeBarras
        )

        // La persona escribe "vit" y luego dispara la pistola.
        protector.caracter('v', 1_000L, "")
        protector.caracter('i', 1_200L, "")
        protector.caracter('t', 1_400L, "")
        // La ráfaga llega pegada: el campo debe volver a "vit".
        var decision: ProtectorCampoEscanerHid.Decision? = null
        "7751234".forEachIndexed { indice, c ->
            decision = protector.caracter(c, 1_600L + indice * 10L, "vit")
        }

        assertTrue(decision is ProtectorCampoEscanerHid.Decision.Rafaga)
        assertEquals("vit", (decision as ProtectorCampoEscanerHid.Decision.Rafaga).valorBase)
    }
}
