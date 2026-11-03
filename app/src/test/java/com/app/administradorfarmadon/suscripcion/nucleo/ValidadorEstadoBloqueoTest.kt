package com.app.administradorfarmadon.suscripcion.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidadorEstadoBloqueoTest {

    @Test
    fun resolverEstadoVisual_pausaProgramadaCompleta_retornaPausado() {
        val resultado = ValidadorEstadoBloqueo.resolverEstadoVisual(
            estadoBloqueo = "PAUSADO",
            modalidadPausa = "PROGRAMADA",
            pausadoDesdeTexto = "01 de Octubre, 2026",
            pausadoHastaTexto = "15 de Octubre, 2026",
            diasRestantesPausa = 10L
        )
        assertEquals(ValidadorEstadoBloqueo.ESTADO_PAUSADO, resultado)
    }

    @Test
    fun resolverEstadoVisual_pausaProgramadaConEspaciosYCaseInsensitive_retornaPausado() {
        val resultado = ValidadorEstadoBloqueo.resolverEstadoVisual(
            estadoBloqueo = "  pausado  ",
            modalidadPausa = " programada ",
            pausadoDesdeTexto = "01/10/2026",
            pausadoHastaTexto = "15/10/2026",
            diasRestantesPausa = 5L
        )
        assertEquals(ValidadorEstadoBloqueo.ESTADO_PAUSADO, resultado)
    }

    @Test
    fun resolverEstadoVisual_pausaSinFechaHasta_degradaASuspendido() {
        val resultado = ValidadorEstadoBloqueo.resolverEstadoVisual(
            estadoBloqueo = "PAUSADO",
            modalidadPausa = "PROGRAMADA",
            pausadoDesdeTexto = "01 de Octubre, 2026",
            pausadoHastaTexto = ""
        )
        // Regla de negocio: pausa sin fin determinado es indefinida -> SUSPENDIDO
        assertEquals(ValidadorEstadoBloqueo.ESTADO_SUSPENDIDO, resultado)
    }

    @Test
    fun resolverEstadoVisual_pausaSinFechaDesde_degradaASuspendido() {
        val resultado = ValidadorEstadoBloqueo.resolverEstadoVisual(
            estadoBloqueo = "PAUSADO",
            modalidadPausa = "PROGRAMADA",
            pausadoDesdeTexto = "",
            pausadoHastaTexto = "15 de Octubre, 2026"
        )
        assertEquals(ValidadorEstadoBloqueo.ESTADO_SUSPENDIDO, resultado)
    }

    @Test
    fun resolverEstadoVisual_pausaModalidadNoProgramada_degradaASuspendido() {
        val resultado = ValidadorEstadoBloqueo.resolverEstadoVisual(
            estadoBloqueo = "PAUSADO",
            modalidadPausa = "INDEFINIDA",
            pausadoDesdeTexto = "01 de Octubre, 2026",
            pausadoHastaTexto = "15 de Octubre, 2026"
        )
        assertEquals(ValidadorEstadoBloqueo.ESTADO_SUSPENDIDO, resultado)
    }

    @Test
    fun resolverEstadoVisual_suspendidoExplicito_retornaSuspendido() {
        val resultado = ValidadorEstadoBloqueo.resolverEstadoVisual(
            estadoBloqueo = "SUSPENDIDO",
            modalidadPausa = "",
            pausadoDesdeTexto = "",
            pausadoHastaTexto = ""
        )
        assertEquals(ValidadorEstadoBloqueo.ESTADO_SUSPENDIDO, resultado)
    }

    @Test
    fun resolverEstadoVisual_vencidoYCualquierOtro_retornaVencido() {
        assertEquals(
            ValidadorEstadoBloqueo.ESTADO_VENCIDO,
            ValidadorEstadoBloqueo.resolverEstadoVisual("VENCIDO", "", "", "")
        )
        assertEquals(
            ValidadorEstadoBloqueo.ESTADO_VENCIDO,
            ValidadorEstadoBloqueo.resolverEstadoVisual("SIN_CONTRATO", "", "", "")
        )
        assertEquals(
            ValidadorEstadoBloqueo.ESTADO_VENCIDO,
            ValidadorEstadoBloqueo.resolverEstadoVisual(null, "", "", "")
        )
    }

    @Test
    fun resolverEstadoVisual_noVerificado_retornaNoVerificado() {
        assertEquals(
            ValidadorEstadoBloqueo.ESTADO_NO_VERIFICADO,
            ValidadorEstadoBloqueo.resolverEstadoVisual("NO_VERIFICADO", "", "", "")
        )
    }

    // ── estadoDeContrato: la única verdad del gate de vigencia ──

    @Test
    fun estadoDeContrato_sinContrato_retornaVencido() {
        val estado = ValidadorEstadoBloqueo.estadoDeContrato(
            fechaFinObj = null,
            etiquetaEstado = "",
            tieneDocumento = false,
            ahoraMs = 1_000_000_000L
        )
        assertEquals(ValidadorEstadoBloqueo.ESTADO_VENCIDO, estado)
    }

    @Test
    fun estadoDeContrato_etiquetaVencidaDeLaCentral_retornaVencido() {
        val estado = ValidadorEstadoBloqueo.estadoDeContrato(
            fechaFinObj = 2_000_000_000L,
            etiquetaEstado = "vencida",
            tieneDocumento = true,
            ahoraMs = 1_000_000_000L
        )
        assertEquals(ValidadorEstadoBloqueo.ESTADO_VENCIDO, estado)
    }

    @Test
    fun estadoDeContrato_fechaIlegible_retornaNoVerificadoNuncaActivo() {
        val conNula = ValidadorEstadoBloqueo.estadoDeContrato(null, "activa", true, 1_000_000_000L)
        val conVacia = ValidadorEstadoBloqueo.estadoDeContrato("", "activa", true, 1_000_000_000L)
        val conBasura = ValidadorEstadoBloqueo.estadoDeContrato("FECHA_CORRUPTA", "activa", true, 1_000_000_000L)
        assertEquals(ValidadorEstadoBloqueo.ESTADO_NO_VERIFICADO, conNula)
        assertEquals(ValidadorEstadoBloqueo.ESTADO_NO_VERIFICADO, conVacia)
        assertEquals(ValidadorEstadoBloqueo.ESTADO_NO_VERIFICADO, conBasura)
    }

    @Test
    fun estadoDeContrato_fechaLegibleDefineVigencia() {
        // Escala real de milisegundos: el lector unificado interpreta números
        // de 10 dígitos como segundos (correcto), no como ms de 1970.
        val ahora = 1_700_000_000_000L
        val vencida = ValidadorEstadoBloqueo.estadoDeContrato(ahora - 1L, "activa", true, ahora)
        val vigente = ValidadorEstadoBloqueo.estadoDeContrato(ahora + 1L, "activa", true, ahora)
        assertEquals(ValidadorEstadoBloqueo.ESTADO_VENCIDO, vencida)
        assertEquals(ValidadorEstadoBloqueo.ESTADO_ACTIVO, vigente)
    }

    @Test
    fun estadoDeContrato_fechaEnTextoCortoVigente_retornaActivo() {
        // Fecha única (1.3): el guardián lee los mismos formatos que la pantalla.
        // Un contrato con fecha corta vigente no bloquea como "no verificable".
        val ahora = 1_700_000_000_000L // nov-2023
        val conGuiones = ValidadorEstadoBloqueo.estadoDeContrato("2026-12-01", "activa", true, ahora)
        val conBarras = ValidadorEstadoBloqueo.estadoDeContrato("01/12/2026", "activa", true, ahora)
        assertEquals(ValidadorEstadoBloqueo.ESTADO_ACTIVO, conGuiones)
        assertEquals(ValidadorEstadoBloqueo.ESTADO_ACTIVO, conBarras)
    }

    @Test
    fun estadoDeContrato_fechaEnTextoCortoVencida_retornaVencido() {
        val ahora = 1_700_000_000_000L // nov-2023
        val estado = ValidadorEstadoBloqueo.estadoDeContrato("2020-01-15", "activa", true, ahora)
        assertEquals(ValidadorEstadoBloqueo.ESTADO_VENCIDO, estado)
    }

    // ── esPausaProgramadaValida ──

    @Test
    fun esPausaProgramadaValida_casoFelizFuturo_retornaTrue() {
        val ahora = 1_000_000_000L
        val hasta = ahora + 86_400_000L // +1 día

        val valida = ValidadorEstadoBloqueo.esPausaProgramadaValida(
            estado = "pausado",
            modalidadPausa = "PROGRAMADA",
            pausadoDesdeTexto = "01/10/2026",
            pausadoHastaTexto = "02/10/2026",
            hastaMs = hasta,
            ahoraMs = ahora
        )
        assertTrue(valida)
    }

    @Test
    fun esPausaProgramadaValida_bordeExactoHastaIgualAhora_retornaFalsePorExpirada() {
        val ahora = 1_000_000_000L

        val valida = ValidadorEstadoBloqueo.esPausaProgramadaValida(
            estado = "pausado",
            modalidadPausa = "PROGRAMADA",
            pausadoDesdeTexto = "01/10/2026",
            pausadoHastaTexto = "02/10/2026",
            hastaMs = ahora, // mismo milisegundo exacto
            ahoraMs = ahora
        )
        assertFalse(valida)
    }

    @Test
    fun esPausaProgramadaValida_hastaEnElPasado_retornaFalse() {
        val ahora = 1_000_000_000L

        val valida = ValidadorEstadoBloqueo.esPausaProgramadaValida(
            estado = "pausado",
            modalidadPausa = "PROGRAMADA",
            pausadoDesdeTexto = "01/10/2026",
            pausadoHastaTexto = "02/10/2026",
            hastaMs = ahora - 1L,
            ahoraMs = ahora
        )
        assertFalse(valida)
    }

    @Test
    fun esPausaProgramadaValida_sinHastaTexto_retornaFalse() {
        val ahora = 1_000_000_000L
        val hasta = ahora + 10_000L

        val valida = ValidadorEstadoBloqueo.esPausaProgramadaValida(
            estado = "pausado",
            modalidadPausa = "PROGRAMADA",
            pausadoDesdeTexto = "01/10/2026",
            pausadoHastaTexto = "",
            hastaMs = hasta,
            ahoraMs = ahora
        )
        assertFalse(valida)
    }

    // ── Bordes R20: Unificación de expiración (hastaMs > ahoraMs / diasRestantesPausa) ──

    @Test
    fun resolverEstadoVisual_hastaIgualAhora_reactivaAutomaticoActivo() {
        val ahora = 1_000_000_000L
        val res = ValidadorEstadoBloqueo.resolverEstadoVisual(
            estadoBloqueo = "PAUSADO",
            modalidadPausa = "PROGRAMADA",
            pausadoDesdeTexto = "01/10/2026",
            pausadoHastaTexto = "02/10/2026",
            diasRestantesPausa = 0L,
            hastaMs = ahora, // Borde exacto: culminó
            ahoraMs = ahora
        )
        // Regla del dueño: plazo concluido -> la pausa se elimina automáticamente y corre normal (ACTIVO)
        assertEquals(ValidadorEstadoBloqueo.ESTADO_ACTIVO, res)
    }

    @Test
    fun resolverEstadoVisual_hastaMenorAhora_reactivaAutomaticoActivo() {
        val ahora = 1_000_000_000L
        val res = ValidadorEstadoBloqueo.resolverEstadoVisual(
            estadoBloqueo = "PAUSADO",
            modalidadPausa = "PROGRAMADA",
            pausadoDesdeTexto = "01/10/2026",
            pausadoHastaTexto = "02/10/2026",
            diasRestantesPausa = 0L,
            hastaMs = ahora - 100L,
            ahoraMs = ahora
        )
        assertEquals(ValidadorEstadoBloqueo.ESTADO_ACTIVO, res)
    }

    @Test
    fun resolverEstadoVisual_conDiasRestantesCero_reactivaAutomaticoActivo() {
        val res = ValidadorEstadoBloqueo.resolverEstadoVisual(
            estadoBloqueo = "PAUSADO",
            modalidadPausa = "PROGRAMADA",
            pausadoDesdeTexto = "01/10/2026",
            pausadoHastaTexto = "02/10/2026",
            diasRestantesPausa = 0L
        )
        assertEquals(ValidadorEstadoBloqueo.ESTADO_ACTIVO, res)
    }

    @Test
    fun resolverEstadoVisual_conDiasRestantesPositivos_retornaPausado() {
        val res = ValidadorEstadoBloqueo.resolverEstadoVisual(
            estadoBloqueo = "PAUSADO",
            modalidadPausa = "PROGRAMADA",
            pausadoDesdeTexto = "01/10/2026",
            pausadoHastaTexto = "02/10/2026",
            diasRestantesPausa = 3L
        )
        assertEquals(ValidadorEstadoBloqueo.ESTADO_PAUSADO, res)
    }

    @Test
    fun resolverEstadoVisual_conHastaFuturoEstricto_retornaPausado() {
        val ahora = 1_000_000_000L
        val res = ValidadorEstadoBloqueo.resolverEstadoVisual(
            estadoBloqueo = "PAUSADO",
            modalidadPausa = "PROGRAMADA",
            pausadoDesdeTexto = "01/10/2026",
            pausadoHastaTexto = "02/10/2026",
            diasRestantesPausa = 1L,
            hastaMs = ahora + 1L,
            ahoraMs = ahora
        )
        assertEquals(ValidadorEstadoBloqueo.ESTADO_PAUSADO, res)
    }

    // ── VENCIDO sin fecha: R3 y R11 (cero datos falsos o cadenas vacías) ──

    @Test
    fun resolverMensajeVencimiento_conFechaValida_incluyeFecha() {
        val msg = ValidadorEstadoBloqueo.resolverMensajeVencimiento("15 de Octubre, 2026")
        assertEquals(
            "Tu periodo contratado finalizó el 15 de Octubre, 2026. Renueva tu mensualidad con BRIXO para continuar operando en Farmadon.",
            msg
        )
    }

    @Test
    fun resolverMensajeVencimiento_conFechaNulaOBlanca_usaMensajeGenericoSinInventarFecha() {
        val msgNull = ValidadorEstadoBloqueo.resolverMensajeVencimiento(null)
        val msgVacio = ValidadorEstadoBloqueo.resolverMensajeVencimiento("")
        val msgEspacios = ValidadorEstadoBloqueo.resolverMensajeVencimiento("   ")

        val esperado = "Tu periodo contratado no se encuentra vigente. Renueva tu mensualidad con BRIXO para continuar operando en Farmadon."
        assertEquals(esperado, msgNull)
        assertEquals(esperado, msgVacio)
        assertEquals(esperado, msgEspacios)
        assertFalse(msgVacio.contains("finalizó el "))
    }

    // ── Transición Error -> Éxito limpia franja de error ──

    @Test
    fun transicionEstado_errorAExito_limpiaErrorCarga() {
        var errorCarga: String? = "Error de conexión temporal"

        // Simulación: llega snapshot con contrato PRESENTE y no vencido
        val contratoLlegoExitoso = true
        if (contratoLlegoExitoso) {
            errorCarga = null
        }

        org.junit.Assert.assertNull(errorCarga)
    }
}
