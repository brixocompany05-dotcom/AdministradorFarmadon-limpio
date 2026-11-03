package com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias puras de [DetectorTecladoFisico].
 */
class DetectorTecladoFisicoTest {

    @Test
    fun `detecta teclado fisico real y oculta automaticamente el teclado en pantalla`() {
        val logitech = DispositivoEntradaInfo(
            id = 10,
            nombre = "Logitech K380 Keyboard",
            esVirtual = false,
            tieneFuenteTeclado = true,
            esAlfabetico = true,
            tieneTeclasEscrituraCompleta = true
        )

        val estado = DetectorTecladoFisico.evaluar(listOf(logitech))

        assertTrue(estado.tecladoFisicoConectado)
        assertEquals("Logitech K380 Keyboard", estado.nombreTecladoFisico)
        assertFalse(estado.escanerConectado)
        assertTrue(DetectorTecladoFisico.debeOcultarTecladoEnPantalla(estado))
    }

    @Test
    fun `el teclado en pantalla permanece siempre bloqueado independientemente de los perifericos`() {
        val estadoSinDispositivos = DetectorTecladoFisico.evaluar(emptyList())

        assertFalse(estadoSinDispositivos.tecladoFisicoConectado)
        assertTrue(DetectorTecladoFisico.debeOcultarTecladoEnPantalla(estadoSinDispositivos))
    }

    @Test
    fun `distingue pistola lectora de codigo de barras para diagnostico manteniendo el bloqueo activo`() {
        val pistola = DispositivoEntradaInfo(
            id = 11,
            nombre = "Honeywell Barcode Scanner HID",
            esVirtual = false,
            tieneFuenteTeclado = true,
            esAlfabetico = true,
            tieneTeclasEscrituraCompleta = true
        )

        val estado = DetectorTecladoFisico.evaluar(listOf(pistola))

        assertFalse(estado.tecladoFisicoConectado)
        assertTrue(estado.escanerConectado)
        assertEquals("Honeywell Barcode Scanner HID", estado.nombreEscaner)
        assertTrue(DetectorTecladoFisico.debeOcultarTecladoEnPantalla(estado))
    }

    @Test
    fun `distingue TMS HIDKeyBoard como pistola manteniendo el bloqueo activo`() {
        val pistola = DispositivoEntradaInfo(
            id = 12,
            nombre = "TMS HIDKeyBoard",
            esVirtual = false,
            tieneFuenteTeclado = true,
            esAlfabetico = true,
            tieneTeclasEscrituraCompleta = true
        )

        val estado = DetectorTecladoFisico.evaluar(listOf(pistola))

        assertFalse(estado.tecladoFisicoConectado)
        assertTrue(estado.escanerConectado)
        assertEquals("TMS HIDKeyBoard", estado.nombreEscaner)
        assertTrue(DetectorTecladoFisico.debeOcultarTecladoEnPantalla(estado))
    }

    @Test
    fun `si hay pistola lectora y teclado fisico conectados a la vez mantiene el bloqueo activo`() {
        val pistola = DispositivoEntradaInfo(
            id = 11,
            nombre = "Honeywell Barcode Scanner HID",
            esVirtual = false,
            tieneFuenteTeclado = true,
            esAlfabetico = true,
            tieneTeclasEscrituraCompleta = true
        )
        val teclado = DispositivoEntradaInfo(
            id = 12,
            nombre = "USB Keyboard",
            esVirtual = false,
            tieneFuenteTeclado = true,
            esAlfabetico = true,
            tieneTeclasEscrituraCompleta = true
        )

        val estado = DetectorTecladoFisico.evaluar(listOf(pistola, teclado))

        assertTrue(estado.tecladoFisicoConectado)
        assertTrue(estado.escanerConectado)
        assertTrue(DetectorTecladoFisico.debeOcultarTecladoEnPantalla(estado))
    }

    @Test
    fun `ignora botoneras internas del sistema y mantiene el bloqueo activo`() {
        val internos = listOf(
            DispositivoEntradaInfo(
                id = 1,
                nombre = "Virtual",
                esVirtual = true,
                tieneFuenteTeclado = true,
                esAlfabetico = true,
                tieneTeclasEscrituraCompleta = true
            ),
            DispositivoEntradaInfo(
                id = 2,
                nombre = "gpio-keys",
                esVirtual = false,
                tieneFuenteTeclado = true,
                esAlfabetico = true,
                tieneTeclasEscrituraCompleta = true
            )
        )

        val estado = DetectorTecladoFisico.evaluar(internos)

        assertFalse(estado.tecladoFisicoConectado)
        assertFalse(estado.escanerConectado)
        assertTrue(DetectorTecladoFisico.debeOcultarTecladoEnPantalla(estado))
    }
}
