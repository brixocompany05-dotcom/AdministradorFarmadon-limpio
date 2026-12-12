package com.app.administradorfarmadon.ventas.devoluciones.logica

import com.app.administradorfarmadon.configuracion.pos.modelo.PosDevolucionConfig
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReglaAutorizacionDevolucionTest {

    @Test
    fun `cajera con politica abierta puede procesar devoluciones dentro del tope`() {
        val config = PosDevolucionConfig(
            exigirAutorizacionEncargado = false,
            montoTopeSinAutorizacion = 100.0
        )

        val eval = ReglaAutorizacionDevolucion.evaluar(
            config = config,
            montoReembolso = 45.0,
            rolUsuario = "Cajera"
        )

        assertTrue(eval.autorizado)
    }

    @Test
    fun `cajera queda bloqueada si el reembolso supera el tope sin encargado`() {
        val config = PosDevolucionConfig(
            exigirAutorizacionEncargado = false,
            montoTopeSinAutorizacion = 50.0
        )

        val eval = ReglaAutorizacionDevolucion.evaluar(
            config = config,
            montoReembolso = 75.0,
            rolUsuario = "Cajera"
        )

        assertFalse(eval.autorizado)
        assertTrue(eval.mensajeBloqueo.orEmpty().contains("tope sin encargado"))
    }

    @Test
    fun `cajera queda bloqueada cuando la sede exige autorizacion de encargado`() {
        val config = PosDevolucionConfig(
            exigirAutorizacionEncargado = true,
            montoTopeSinAutorizacion = 0.0
        )

        val eval = ReglaAutorizacionDevolucion.evaluar(
            config = config,
            montoReembolso = 12.0,
            rolUsuario = "Cajera"
        )

        assertFalse(eval.autorizado)
        assertTrue(eval.mensajeBloqueo.orEmpty().contains("autorización de encargado"))
    }

    @Test
    fun `administrador o dueno pasa aunque exista tope y exigencia de encargado`() {
        val config = PosDevolucionConfig(
            exigirAutorizacionEncargado = true,
            montoTopeSinAutorizacion = 20.0
        )

        val evalAdmin = ReglaAutorizacionDevolucion.evaluar(
            config = config,
            montoReembolso = 250.0,
            rolUsuario = "Administrador"
        )
        val evalDueno = ReglaAutorizacionDevolucion.evaluar(
            config = config,
            montoReembolso = 250.0,
            rolUsuario = "Dueño"
        )

        assertTrue(evalAdmin.autorizado)
        assertTrue(evalDueno.autorizado)
    }
}
