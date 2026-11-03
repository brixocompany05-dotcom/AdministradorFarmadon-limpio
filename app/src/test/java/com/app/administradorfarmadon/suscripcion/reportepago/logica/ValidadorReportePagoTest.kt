package com.app.administradorfarmadon.suscripcion.reportepago.logica

import com.app.administradorfarmadon.suscripcion.reportepago.modelo.EstadoSolicitudPago
import com.app.administradorfarmadon.suscripcion.reportepago.modelo.SolicitudPago
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidadorReportePagoTest {

    private val clienteValido = "cliente_farmacia_123"
    private val bancosValidos = listOf("BCP Soles", "BBVA Soles")

    @Test
    fun `falla si clienteId es en blanco`() {
        val res = ValidadorReportePago.validar(
            clienteId = "",
            bancoSeleccionado = "BCP Soles",
            numeroOperacion = "12345",
            notaAclaratoria = "",
            monto = 100.0,
            bancosDisponibles = bancosValidos,
            hayBancosPublicados = true,
            errorCanales = null,
            solicitudActual = null
        )
        assertTrue(res is ValidacionReporteResult.Invalido)
        assertEquals("No se pudo identificar la farmacia en sesión.", (res as ValidacionReporteResult.Invalido).motivo)
    }

    @Test
    fun `falla si no hay bancos publicados por BRIXO`() {
        val res = ValidadorReportePago.validar(
            clienteId = clienteValido,
            bancoSeleccionado = "BCP Soles",
            numeroOperacion = "12345",
            notaAclaratoria = "",
            monto = 100.0,
            bancosDisponibles = emptyList(),
            hayBancosPublicados = false,
            errorCanales = "Cuentas no disponibles",
            solicitudActual = null
        )
        assertTrue(res is ValidacionReporteResult.Invalido)
        assertEquals("Cuentas no disponibles", (res as ValidacionReporteResult.Invalido).motivo)
    }

    @Test
    fun `falla si banco seleccionado no coincide con bancos publicados`() {
        val res = ValidadorReportePago.validar(
            clienteId = clienteValido,
            bancoSeleccionado = "Banco Fantasma",
            numeroOperacion = "12345",
            notaAclaratoria = "",
            monto = 100.0,
            bancosDisponibles = bancosValidos,
            hayBancosPublicados = true,
            errorCanales = null,
            solicitudActual = null
        )
        assertTrue(res is ValidacionReporteResult.Invalido)
        assertEquals("Selecciona el banco que usaste.", (res as ValidacionReporteResult.Invalido).motivo)
    }

    @Test
    fun `falla si esta observada y no se ingresa nota aclaratoria`() {
        val solicitudObservada = SolicitudPago(
            id = "sol_1",
            estado = EstadoSolicitudPago.OBSERVADO,
            comprobanteUrl = "https://example.com/voucher.jpg"
        )
        val res = ValidadorReportePago.validar(
            clienteId = clienteValido,
            bancoSeleccionado = "BCP Soles",
            numeroOperacion = "12345",
            notaAclaratoria = "   ",
            monto = 100.0,
            bancosDisponibles = bancosValidos,
            hayBancosPublicados = true,
            errorCanales = null,
            solicitudActual = solicitudObservada
        )
        assertTrue(res is ValidacionReporteResult.Invalido)
        assertEquals("Ingresa una explicación o nota aclaratoria para BRIXO.", (res as ValidacionReporteResult.Invalido).motivo)
    }

    @Test
    fun `falla si monto es menor o igual a cero`() {
        val res = ValidadorReportePago.validar(
            clienteId = clienteValido,
            bancoSeleccionado = "BCP Soles",
            numeroOperacion = "12345",
            notaAclaratoria = "",
            monto = 0.0,
            bancosDisponibles = bancosValidos,
            hayBancosPublicados = true,
            errorCanales = null,
            solicitudActual = null
        )
        assertTrue(res is ValidacionReporteResult.Invalido)
        assertEquals("No pudimos determinar el monto de tu plan. Revisa tu conexión a internet.", (res as ValidacionReporteResult.Invalido).motivo)
    }

    @Test
    fun `falla si numero operacion esta en blanco`() {
        val res = ValidadorReportePago.validar(
            clienteId = clienteValido,
            bancoSeleccionado = "BCP Soles",
            numeroOperacion = "  ",
            notaAclaratoria = "",
            monto = 100.0,
            bancosDisponibles = bancosValidos,
            hayBancosPublicados = true,
            errorCanales = null,
            solicitudActual = null
        )
        assertTrue(res is ValidacionReporteResult.Invalido)
        assertEquals("Ingresa el Nº de operación de tu pago.", (res as ValidacionReporteResult.Invalido).motivo)
    }

    @Test
    fun `falla si numero operacion esta en blanco aunque haya comprobante previo`() {
        val solicitudObservada = SolicitudPago(
            id = "sol_1",
            estado = EstadoSolicitudPago.OBSERVADO,
            comprobanteUrl = "https://example.com/voucher.jpg"
        )
        val res = ValidadorReportePago.validar(
            clienteId = clienteValido,
            bancoSeleccionado = "BCP Soles",
            numeroOperacion = "  ",
            notaAclaratoria = "Corrijo el número",
            monto = 100.0,
            bancosDisponibles = bancosValidos,
            hayBancosPublicados = true,
            errorCanales = null,
            solicitudActual = solicitudObservada
        )
        assertTrue(res is ValidacionReporteResult.Invalido)
        assertEquals("Ingresa el Nº de operación de tu pago.", (res as ValidacionReporteResult.Invalido).motivo)
    }

    @Test
    fun `falla si hay solicitud PENDIENTE en revision`() {
        val solicitudPendiente = SolicitudPago(
            id = "sol_1",
            estado = EstadoSolicitudPago.PENDIENTE
        )
        val res = ValidadorReportePago.validar(
            clienteId = clienteValido,
            bancoSeleccionado = "BCP Soles",
            numeroOperacion = "12345",
            notaAclaratoria = "",
            monto = 100.0,
            bancosDisponibles = bancosValidos,
            hayBancosPublicados = true,
            errorCanales = null,
            solicitudActual = solicitudPendiente
        )
        assertTrue(res is ValidacionReporteResult.Invalido)
        assertEquals("Ya tienes una constancia en revisión por BRIXO. Espera su validación antes de enviar otra.", (res as ValidacionReporteResult.Invalido).motivo)
    }

    @Test
    fun `falla si hay solicitud SUBSANADA en revision`() {
        val solicitudSubsanada = SolicitudPago(
            id = "sol_1",
            estado = EstadoSolicitudPago.SUBSANADA
        )
        val res = ValidadorReportePago.validar(
            clienteId = clienteValido,
            bancoSeleccionado = "BCP Soles",
            numeroOperacion = "12345",
            notaAclaratoria = "",
            monto = 100.0,
            bancosDisponibles = bancosValidos,
            hayBancosPublicados = true,
            errorCanales = null,
            solicitudActual = solicitudSubsanada
        )
        assertTrue(res is ValidacionReporteResult.Invalido)
        assertEquals("Tu constancia corregida está en revisión. Espera la respuesta antes de enviar otra.", (res as ValidacionReporteResult.Invalido).motivo)
    }

    @Test
    fun `es valido para nuevo pago cuando se ingresa numero operacion`() {
        val res = ValidadorReportePago.validar(
            clienteId = clienteValido,
            bancoSeleccionado = "BCP Soles",
            numeroOperacion = "12345",
            notaAclaratoria = "",
            monto = 100.0,
            bancosDisponibles = bancosValidos,
            hayBancosPublicados = true,
            errorCanales = null,
            solicitudActual = null
        )
        assertEquals(ValidacionReporteResult.Valido, res)
    }

    @Test
    fun `es valido para subsanacion con nota aclaratoria`() {
        val solicitudObservada = SolicitudPago(
            id = "sol_1",
            estado = EstadoSolicitudPago.OBSERVADO,
            comprobanteUrl = "https://example.com/voucher.jpg"
        )
        val res = ValidadorReportePago.validar(
            clienteId = clienteValido,
            bancoSeleccionado = "BCP Soles",
            numeroOperacion = "99988",
            notaAclaratoria = "Adjunto el número corregido de la operación",
            monto = 100.0,
            bancosDisponibles = bancosValidos,
            hayBancosPublicados = true,
            errorCanales = null,
            solicitudActual = solicitudObservada
        )
        assertEquals(ValidacionReporteResult.Valido, res)
    }
}
