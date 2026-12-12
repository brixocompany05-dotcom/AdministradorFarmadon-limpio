package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * La referencia del Kardex debe leerse una sola vez.
 *
 * El ticket ya aparece al inicio de la fila; repetirlo dentro de
 * "(Comprobante X)" alarga la línea, ensucia la lectura y obliga a medir
 * texto de más en cada movimiento.
 */
class SanitizarReferenciaKardexTest {

    @Test
    fun `quita el comprobante repetido cuando el ticket ya esta visible`() {
        val texto = sanitizarReferenciaKardex(
            raw = "F001-CONT-02 · Prov: Droguería Prueba PRD · (Comprobante F001-CONT-02)",
            loteNumero = "LOT-CONT-03"
        )

        assertEquals("F001-CONT-02 · Prov: Droguería Prueba PRD", texto)
        assertFalse(texto.contains("Comprobante", ignoreCase = true))
    }

    @Test
    fun `conserva el comprobante cuando no hay otro ticket que lo repita`() {
        val texto = sanitizarReferenciaKardex(
            raw = "INT-261107-1450 · Prov: Droguería · Fact: F001-0001 · Daño de origen",
            loteNumero = "LOT-PAR-001"
        )

        assertEquals(
            "INT-261107-1450 · Prov: Droguería · Fact: F001-0001 · Daño de origen",
            texto
        )
    }

    @Test
    fun `quita uuid y lote repetido sin perder el ticket`() {
        val texto = sanitizarReferenciaKardex(
            raw = "Lote: LOT-1 · fe50113f-a6c1-4c6b-b87d-4c6c73394e24 · B001-000004",
            loteNumero = "LOT-1"
        )

        assertEquals("Ticket B001-000004", texto)
    }

    @Test
    fun `no confunde un ticket con otro que solo empieza igual`() {
        val texto = sanitizarReferenciaKardex(
            raw = "F001-CONT-10 · Prov: Droguería Prueba PRD · (Comprobante F001-CONT-1)",
            loteNumero = ""
        )

        assertEquals(
            "F001-CONT-10 · Prov: Droguería Prueba PRD · (Comprobante F001-CONT-1)",
            texto
        )
    }

    @Test
    fun `no deja segmentos vacios ni separadores sueltos`() {
        val texto = sanitizarReferenciaKardex(
            raw = " · (Comprobante F001-7777) · Prov: Droguería · ",
            loteNumero = ""
        )

        assertTrue(texto.isNotBlank())
        assertFalse(texto.startsWith("·"))
        assertFalse(texto.endsWith("·"))
    }
}
