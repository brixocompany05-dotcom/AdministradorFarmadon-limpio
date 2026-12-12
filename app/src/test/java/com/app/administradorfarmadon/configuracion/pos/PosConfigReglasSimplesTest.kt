package com.app.administradorfarmadon.configuracion.pos

import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigUiState
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigValidador
import com.app.administradorfarmadon.configuracion.pos.logica.ResultadoValidacionPos
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.CategoriaReglaPos
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.resumenCategoriaPos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias de los resúmenes simples y validación de Reglas de caja.
 */
class PosConfigReglasSimplesTest {

    @Test
    fun `resumenes explican cada regla en lenguaje claro de mostrador`() {
        val estado = PosConfigUiState(
            permitirPagoMixto = true,
            retiroMaxStr = "300.00",
            maxPctStr = "10",
            maxMontoStr = "0.00",
            copiasTicketStr = "2",
            exigirConfirmacionReceta = true,
            plazoDevolucionDiasStr = "7",
            permitirCambioProducto = true
        )

        assertEquals("Pago combinado · Retiro máx. S/ 300", resumenCategoriaPos(CategoriaReglaPos.COBROS, estado))
        assertEquals("Hasta 10% por venta", resumenCategoriaPos(CategoriaReglaPos.DESCUENTOS, estado))
        assertEquals("2 copias · Pide receta", resumenCategoriaPos(CategoriaReglaPos.TICKETS, estado))
        assertEquals("Hasta 7 días · Con cambio", resumenCategoriaPos(CategoriaReglaPos.DEVOLUCIONES, estado))
    }

    @Test
    fun `valores por defecto conservan seguridad sanitaria automatica y sin limites forzados`() {
        val estado = PosConfigUiState()
        val resultado = PosConfigValidador.validar(estado, "farmacia-1")

        assertTrue(resultado is ResultadoValidacionPos.Valido)
        val config = (resultado as ResultadoValidacionPos.Valido).config
        assertEquals(0.0, config.descuento.maxPct, 0.001)
        assertEquals(1, config.ticket.copias)
        assertTrue(config.devolucion.soloEmpaqueSelladoParaReingreso)
        assertTrue(config.devolucion.bloquearReingresoCadenaFrio)
        assertTrue(config.devolucion.bloquearDevolucionRecetaOControlados)
        assertTrue(config.devolucion.preferirMismoMedioPago)
    }
}
