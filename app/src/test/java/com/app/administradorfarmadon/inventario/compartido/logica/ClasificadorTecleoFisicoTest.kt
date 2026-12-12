package com.app.administradorfarmadon.inventario.compartido.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas puras del clasificador de tecleo físico.
 *
 * No dependen de Android, de nombres de dispositivos ni de Bluetooth: solo
 * del flujo de teclas. Eso permite probar la pistola y el tecleo humano sin
 * una tablet conectada.
 */
class ClasificadorTecleoFisicoTest {

    @Test
    fun `un solo caracter humano se confirma al pasar el silencio`() {
        val clasificador = ClasificadorTecleoFisico()

        val tecla = clasificador.procesar(caracter('A', 1000))
        assertEquals(
            listOf(AccionTecleoFisico.Escribir("A", confirmadoHumano = false)),
            tecla.acciones
        )
        assertTrue(tecla.consumido)
        assertTrue(tecla.esperarSilencio)

        val silencio = clasificador.cerrarPorSilencio(1170)
        assertEquals(listOf(AccionTecleoFisico.ConfirmarHumano), silencio.acciones)
        assertTrue(silencio.consumido)
    }

    @Test
    fun `rafaga rapida de digitos con enter se convierte en escaneo`() {
        val clasificador = ClasificadorTecleoFisico()

        assertEquals(
            listOf(AccionTecleoFisico.Escribir("1", confirmadoHumano = false)),
            clasificador.procesar(caracter('1', 1000)).acciones
        )
        assertTrue(clasificador.procesar(caracter('2', 1010)).acciones.isEmpty())
        assertTrue(clasificador.procesar(caracter('3', 1020)).acciones.isEmpty())
        assertTrue(clasificador.procesar(caracter('4', 1030)).acciones.isEmpty())

        val enter = clasificador.procesar(tecla(TeclaFisica.ENTER, 1040))
        assertEquals(
            listOf(
                AccionTecleoFisico.Borrar,
                AccionTecleoFisico.Escanear("1234")
            ),
            enter.acciones
        )
        assertTrue(enter.consumido)
    }

    @Test
    fun `rafaga de digitos sin enter se cierra por silencio`() {
        val clasificador = ClasificadorTecleoFisico()

        listOf(1000L, 1010L, 1020L, 1030L, 1040L, 1050L).forEachIndexed { indice, tiempo ->
            clasificador.procesar(caracter(('1'.code + indice).toChar(), tiempo))
        }

        val silencio = clasificador.cerrarPorSilencio(1220)
        assertEquals(
            listOf(
                AccionTecleoFisico.Borrar,
                AccionTecleoFisico.Escanear("123456")
            ),
            silencio.acciones
        )
    }

    @Test
    fun `tecleo humano lento no se convierte en escaneo`() {
        val clasificador = ClasificadorTecleoFisico()

        clasificador.procesar(caracter('A', 1000))
        val segunda = clasificador.procesar(caracter('B', 1300))

        assertEquals(
            listOf(
                AccionTecleoFisico.ConfirmarHumano,
                AccionTecleoFisico.Escribir("B", confirmadoHumano = false)
            ),
            segunda.acciones
        )
        assertNoEscanear(segunda)

        val silencio = clasificador.cerrarPorSilencio(1470)
        assertEquals(listOf(AccionTecleoFisico.ConfirmarHumano), silencio.acciones)
        assertNoEscanear(silencio)
    }

    @Test
    fun `tecleo rapido de letras no se convierte en escaneo`() {
        val clasificador = ClasificadorTecleoFisico()

        clasificador.procesar(caracter('A', 1000))
        clasificador.procesar(caracter('B', 1060))
        clasificador.procesar(caracter('C', 1120))
        clasificador.procesar(caracter('D', 1180))

        val enter = clasificador.procesar(tecla(TeclaFisica.ENTER, 1240))
        assertEquals(
            listOf(
                AccionTecleoFisico.Escribir("BCD", confirmadoHumano = true),
                AccionTecleoFisico.Siguiente
            ),
            enter.acciones
        )
        assertNoEscanear(enter)
    }

    @Test
    fun `tecla mantenida no se confunde con pistola`() {
        val clasificador = ClasificadorTecleoFisico()

        clasificador.procesar(caracter('5', 1000))
        val primeraRepeticion = clasificador.procesar(caracter('5', 1050, repetida = true))
        val segundaRepeticion = clasificador.procesar(caracter('5', 1100, repetida = true))

        assertEquals(
            listOf(
                AccionTecleoFisico.ConfirmarHumano,
                AccionTecleoFisico.Escribir("5", confirmadoHumano = true)
            ),
            primeraRepeticion.acciones
        )
        assertEquals(
            listOf(AccionTecleoFisico.Escribir("5", confirmadoHumano = true)),
            segundaRepeticion.acciones
        )
        assertNoEscanear(primeraRepeticion)
        assertNoEscanear(segundaRepeticion)
    }

    @Test
    fun `el enter residual de la pistola se ignora`() {
        val clasificador = ClasificadorTecleoFisico()
        escanearRapido(clasificador, "1234", inicio = 1000)

        val sufijo = clasificador.procesar(tecla(TeclaFisica.ENTER, 1100))

        assertTrue(sufijo.acciones.isEmpty())
        assertTrue(sufijo.consumido)
    }

    @Test
    fun `escape después de una tanda escribe lo pendiente y cierra el selector`() {
        val clasificador = ClasificadorTecleoFisico()

        clasificador.procesar(caracter('A', 1000))
        clasificador.procesar(caracter('B', 1010))

        val escape = clasificador.procesar(tecla(TeclaFisica.ESCAPE, 1020))
        assertEquals(
            listOf(
                AccionTecleoFisico.Escribir("B", confirmadoHumano = true),
                AccionTecleoFisico.CerrarSelector
            ),
            escape.acciones
        )
    }

    @Test
    fun `retroceso dentro de la tanda borra el último carácter pendiente`() {
        val clasificador = ClasificadorTecleoFisico()

        clasificador.procesar(caracter('1', 1000))
        clasificador.procesar(caracter('2', 1010))

        val retroceso = clasificador.procesar(tecla(TeclaFisica.BACKSPACE, 1020))
        assertTrue(retroceso.acciones.isEmpty())
        assertTrue(retroceso.consumido)
        assertTrue(retroceso.esperarSilencio)

        val silencio = clasificador.cerrarPorSilencio(1190)
        assertEquals(listOf(AccionTecleoFisico.ConfirmarHumano), silencio.acciones)
        assertNoEscanear(silencio)
    }

    @Test
    fun `enter con un solo carácter pasa al siguiente sin escanear`() {
        val clasificador = ClasificadorTecleoFisico()

        clasificador.procesar(caracter('A', 1000))
        val enter = clasificador.procesar(tecla(TeclaFisica.ENTER, 1100))

        assertEquals(
            listOf(
                AccionTecleoFisico.ConfirmarHumano,
                AccionTecleoFisico.Siguiente
            ),
            enter.acciones
        )
        assertNoEscanear(enter)
    }

    @Test
    fun `un código lento de seis dígitos se reconoce sin enter`() {
        val clasificador = ClasificadorTecleoFisico()

        listOf(1000L, 1100L, 1200L, 1300L, 1400L, 1500L).forEachIndexed { indice, tiempo ->
            clasificador.procesar(caracter(('1'.code + indice).toChar(), tiempo))
        }

        val silencio = clasificador.cerrarPorSilencio(1670)
        assertEquals(
            listOf(
                AccionTecleoFisico.Borrar,
                AccionTecleoFisico.Escanear("123456")
            ),
            silencio.acciones
        )
    }

    private fun escanearRapido(
        clasificador: ClasificadorTecleoFisico,
        codigo: String,
        inicio: Long
    ) {
        codigo.forEachIndexed { indice, caracter ->
            clasificador.procesar(caracter(caracter, inicio + indice * 10L))
        }
        clasificador.procesar(tecla(TeclaFisica.ENTER, inicio + codigo.length * 10L))
    }

    private fun caracter(
        valor: Char,
        tiempoMs: Long,
        repetida: Boolean = false
    ) = EventoTeclaFisica(
        tecla = TeclaFisica.CARACTER,
        caracter = valor,
        tiempoMs = tiempoMs,
        repetida = repetida
    )

    private fun tecla(tipo: TeclaFisica, tiempoMs: Long) = EventoTeclaFisica(
        tecla = tipo,
        tiempoMs = tiempoMs
    )

    private fun assertNoEscanear(resultado: ResultadoTecleoFisico) {
        assertFalse(resultado.acciones.any { it is AccionTecleoFisico.Escanear })
    }
}
