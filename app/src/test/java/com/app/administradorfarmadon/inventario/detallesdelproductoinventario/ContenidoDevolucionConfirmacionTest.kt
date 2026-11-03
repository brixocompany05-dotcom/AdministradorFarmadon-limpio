package com.app.administradorfarmadon.inventario.detallesdelproductoinventario

import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.mensajeConfirmacionDevolucionCanje
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.textoBotonConfirmarDevolucionCanje
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.tituloConfirmacionDevolucionCanje
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Confirmación de canje y devolución: el resumen de la pregunta "¿seguro?"
 * nombra cantidad, lote, guía y motivo, y no anuncia éxito antes de confirmar.
 */
class ContenidoDevolucionConfirmacionTest {

    @Test
    fun `canje resume cantidad lote reposicion guia y motivo`() {
        val resumen = mensajeConfirmacionDevolucionCanje(
            esCanje = true,
            cantidadTexto = "2.5",
            unidad = "cajas",
            loteOrigen = "L1",
            guia = "G9",
            motivo = "Mercadería dañada o rota",
            loteReposicion = "L2",
            mismoLoteReposicion = false
        )

        assertTrue(resumen.contains("2.5"))
        assertTrue(resumen.contains("L1"))
        assertTrue(resumen.contains("L2"))
        assertTrue(resumen.contains("G9"))
        assertTrue(resumen.contains("Mercadería dañada o rota"))
    }

    @Test
    fun `canje mismo lote lo dice sin pedir lote nuevo`() {
        val resumen = mensajeConfirmacionDevolucionCanje(
            esCanje = true,
            cantidadTexto = "1",
            unidad = "caja",
            loteOrigen = "L1",
            guia = "G9",
            motivo = "Defecto de Calidad / Falla de Fábrica",
            loteReposicion = "L1",
            mismoLoteReposicion = true
        )

        assertTrue(resumen.contains("mismo lote"))
    }

    @Test
    fun `devolucion resume salida al proveedor y avisa nota en cuentas`() {
        val resumen = mensajeConfirmacionDevolucionCanje(
            esCanje = false,
            cantidadTexto = "2.5",
            unidad = "cajas",
            loteOrigen = "L1",
            guia = "R4",
            motivo = "Devolución Definitiva por Sobrestock"
        )

        assertTrue(resumen.contains("2.5"))
        assertTrue(resumen.contains("L1"))
        assertTrue(resumen.contains("R4"))
        assertTrue(resumen.contains("Cuentas"))
    }

    @Test
    fun `titulos y botones hablan segun modalidad sin alarmar`() {
        assertEquals("¿Confirmas el canje?", tituloConfirmacionDevolucionCanje(true))
        assertEquals("¿Confirmas la devolución?", tituloConfirmacionDevolucionCanje(false))
        assertEquals("Sí, procesar canje", textoBotonConfirmarDevolucionCanje(true))
        assertEquals("Sí, registrar devolución", textoBotonConfirmarDevolucionCanje(false))
    }
}
