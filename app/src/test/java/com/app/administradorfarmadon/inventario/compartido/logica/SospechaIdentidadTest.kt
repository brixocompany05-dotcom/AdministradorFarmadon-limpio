package com.app.administradorfarmadon.inventario.compartido.logica

import org.junit.Assert.*
import org.junit.Test

/**
 * Matriz de pruebas obligatoria para la red de sospecha de identidad (2da capa).
 *
 * Tres salidas posibles:
 * - IDENTICA -> BLOQUEO
 * - SOSPECHA_LEVE / SOSPECHA_FUERTE -> AVISO
 * - NINGUNA -> PERMITIR
 */
class SospechaIdentidadTest {

    // ── Pruebas de normalización pura E4 y E6 ───────────────────────

    @Test
    fun `normalizacion decimal E4 produce equivalencias exactas definidas`() {
        assertEquals("15", SospechaIdentidad.normalizarNumeroDecimal("1.5"))
        assertEquals("15", SospechaIdentidad.normalizarNumeroDecimal("15"))
        assertEquals("5", SospechaIdentidad.normalizarNumeroDecimal("0.5"))
        assertEquals("5", SospechaIdentidad.normalizarNumeroDecimal(".5"))
        assertEquals("5", SospechaIdentidad.normalizarNumeroDecimal("5"))
        assertEquals("1", SospechaIdentidad.normalizarNumeroDecimal("01"))
        assertEquals("1", SospechaIdentidad.normalizarNumeroDecimal("1"))
        // Prohibido inventar la equivalencia 1.5 ≡ 5 (15 != 5)
        assertNotEquals(
            SospechaIdentidad.normalizarNumeroDecimal("1.5"),
            SospechaIdentidad.normalizarNumeroDecimal("5")
        )
    }

    @Test
    fun `ceros finales E6 detecta solo diferencias de ceros al final`() {
        assertTrue(SospechaIdentidad.cerosFinalesEquivalentes("50", "500"))
        assertTrue(SospechaIdentidad.cerosFinalesEquivalentes("5", "50"))
        assertFalse(SospechaIdentidad.cerosFinalesEquivalentes("500", "600"))
        assertFalse(SospechaIdentidad.cerosFinalesEquivalentes("500", "501"))
        assertFalse(SospechaIdentidad.cerosFinalesEquivalentes("15", "50"))
    }

    // ── Matriz: Casos que DEBEN AVISAR (Sospecha) ───────────────────

    @Test
    fun `caso 1 Coca Cola 1 vs Coca Cola 15 debe avisar`() {
        val nivel = SospechaIdentidad.analizar(
            "Coca Cola 1", "Botella", "1.5", "L", "",
            "Coca Cola 15", "Botella", "1.5", "L", ""
        )
        assertEquals(SospechaIdentidad.Nivel.SOSPECHA_FUERTE, nivel)
    }

    @Test
    fun `caso 2 Coca Cola 1 punto 5 vs Coca Cola 15 debe avisar`() {
        val nivel = SospechaIdentidad.analizar(
            "Coca Cola 1.5", "Botella", "1.5", "L", "",
            "Coca Cola 15", "Botella", "1.5", "L", ""
        )
        assertEquals(SospechaIdentidad.Nivel.SOSPECHA_FUERTE, nivel)
    }

    @Test
    fun `caso 3 Coca Cola vs Coca Cola 1 punto 5 debe avisar`() {
        val nivel = SospechaIdentidad.analizar(
            "Coca Cola", "Botella", "1.5", "L", "",
            "Coca Cola 1.5", "Botella", "1.5", "L", ""
        )
        assertEquals(SospechaIdentidad.Nivel.SOSPECHA_FUERTE, nivel)
    }

    @Test
    fun `caso 4 500mg Paracetamol vs Paracetamol 500mg debe avisar`() {
        val nivel = SospechaIdentidad.analizar(
            "500mg Paracetamol", "Caja", "500", "mg", "",
            "Paracetamol 500mg", "Caja", "500", "mg", ""
        )
        assertEquals(SospechaIdentidad.Nivel.SOSPECHA_FUERTE, nivel)
    }

    @Test
    fun `caso 5 Amoxicilna vs Amoxicilina debe avisar`() {
        val nivel = SospechaIdentidad.analizar(
            "Amoxicilna", "Caja", "500", "mg", "",
            "Amoxicilina", "Caja", "500", "mg", ""
        )
        assertEquals(SospechaIdentidad.Nivel.SOSPECHA_LEVE, nivel)
    }

    @Test
    fun `caso 6 Amoxikilina vs Amoxicilina debe avisar`() {
        val nivel = SospechaIdentidad.analizar(
            "Amoxikilina", "Caja", "500", "mg", "",
            "Amoxicilina", "Caja", "500", "mg", ""
        )
        assertEquals(SospechaIdentidad.Nivel.SOSPECHA_LEVE, nivel)
    }

    @Test
    fun `caso 7 Amoxicilin vs Amoxicilina debe avisar`() {
        val nivel = SospechaIdentidad.analizar(
            "Amoxicilin", "Caja", "500", "mg", "",
            "Amoxicilina", "Caja", "500", "mg", ""
        )
        assertEquals(SospechaIdentidad.Nivel.SOSPECHA_LEVE, nivel)
    }

    @Test
    fun `caso 8 Paracettamol vs Paracetamol debe avisar`() {
        val nivel = SospechaIdentidad.analizar(
            "Paracettamol", "Caja", "500", "mg", "",
            "Paracetamol", "Caja", "500", "mg", ""
        )
        assertEquals(SospechaIdentidad.Nivel.SOSPECHA_LEVE, nivel)
    }

    @Test
    fun `caso 9 Cocacola vs Coca Cola debe avisar`() {
        val nivel = SospechaIdentidad.analizar(
            "Cocacola", "Botella", "1.5", "L", "",
            "Coca Cola", "Botella", "1.5", "L", ""
        )
        assertEquals(SospechaIdentidad.Nivel.SOSPECHA_FUERTE, nivel)
    }

    @Test
    fun `caso 10 Parace tamol vs Paracetamol debe avisar`() {
        val nivel = SospechaIdentidad.analizar(
            "Parace tamol", "Caja", "500", "mg", "",
            "Paracetamol", "Caja", "500", "mg", ""
        )
        assertEquals(SospechaIdentidad.Nivel.SOSPECHA_FUERTE, nivel)
    }

    @Test
    fun `caso 11 0 punto 5 vs punto 5 debe avisar`() {
        val nivel = SospechaIdentidad.analizar(
            "0.5", "Frasco", "0.5", "L", "",
            ".5", "Frasco", "0.5", "L", ""
        )
        assertEquals(SospechaIdentidad.Nivel.SOSPECHA_FUERTE, nivel)
    }

    @Test
    fun `caso 12 01 vs 1 debe avisar`() {
        val nivel = SospechaIdentidad.analizar(
            "01", "Caja", "1", "Und", "",
            "1", "Caja", "1", "Und", ""
        )
        assertEquals(SospechaIdentidad.Nivel.SOSPECHA_FUERTE, nivel)
    }

    @Test
    fun `caso 13 Tableta vs Tabletas debe avisar`() {
        val nivel = SospechaIdentidad.analizar(
            "Tableta", "Caja", "1", "Und", "",
            "Tabletas", "Caja", "1", "Und", ""
        )
        assertEquals(SospechaIdentidad.Nivel.SOSPECHA_LEVE, nivel)
    }

    @Test
    fun `caso 14 Panadol Paracetamol vs Paracetamol Panadol debe avisar`() {
        val nivel = SospechaIdentidad.analizar(
            "Panadol Paracetamol", "Caja", "500", "mg", "",
            "Paracetamol Panadol", "Caja", "500", "mg", ""
        )
        assertEquals(SospechaIdentidad.Nivel.SOSPECHA_FUERTE, nivel)
    }

    @Test
    fun `caso 15 Coca Cola 50 vs Coca Cola 500 debe avisar`() {
        val nivel = SospechaIdentidad.analizar(
            "Coca Cola 50", "Botella", "1.5", "L", "",
            "Coca Cola 500", "Botella", "1.5", "L", ""
        )
        assertEquals(SospechaIdentidad.Nivel.SOSPECHA_FUERTE, nivel)
    }

    // ── Matriz: Casos que DEBEN BLOQUEAR (Clave exacta) ────────────

    @Test
    fun `bloqueo exacto Vit-C vs Vit C`() {
        val nivel = SospechaIdentidad.analizar(
            "Vit-C", "Caja", "500", "mg", "",
            "Vit C", "Caja", "500", "mg", ""
        )
        assertEquals(SospechaIdentidad.Nivel.IDENTICA, nivel)
    }

    @Test
    fun `bloqueo exacto Omega-3 vs Omega 3`() {
        val nivel = SospechaIdentidad.analizar(
            "Omega-3", "Frasco", "1000", "mg", "",
            "Omega 3", "Frasco", "1000", "mg", ""
        )
        assertEquals(SospechaIdentidad.Nivel.IDENTICA, nivel)
    }

    @Test
    fun `bloqueo exacto Panadol vs panadol`() {
        val nivel = SospechaIdentidad.analizar(
            "Panadol", "Caja", "500", "mg", "",
            "panadol", "Caja", "500", "mg", ""
        )
        assertEquals(SospechaIdentidad.Nivel.IDENTICA, nivel)
    }

    @Test
    fun `bloqueo exacto 500mg vs 500 mg`() {
        val nivel = SospechaIdentidad.analizar(
            "500mg", "Caja", "500", "mg", "",
            "500 mg", "Caja", "500", "mg", ""
        )
        assertEquals(SospechaIdentidad.Nivel.IDENTICA, nivel)
    }

    @Test
    fun `bloqueo exacto 1 punto 5L vs 1 punto 5 L`() {
        val nivel = SospechaIdentidad.analizar(
            "1.5L", "Botella", "1.5", "L", "",
            "1.5 L", "Botella", "1.5", "L", ""
        )
        assertEquals(SospechaIdentidad.Nivel.IDENTICA, nivel)
    }

    @Test
    fun `bloqueo exacto 1 coma 5 vs 1 punto 5`() {
        val nivel = SospechaIdentidad.analizar(
            "1,5", "Botella", "1.5", "L", "",
            "1.5", "Botella", "1.5", "L", ""
        )
        assertEquals(SospechaIdentidad.Nivel.IDENTICA, nivel)
    }

    // ── Matriz: Casos que NO deben avisar ni bloquear (PERMITIR) ────

    @Test
    fun `presentaciones legitimas distintas Coca Cola 1 punto 5L vs 500ml deben permitirse`() {
        val nivel = SospechaIdentidad.analizar(
            "Coca Cola 1.5 L", "Botella", "1.5", "L", "",
            "Coca Cola 500 ml", "Botella", "500", "ml", ""
        )
        assertEquals(SospechaIdentidad.Nivel.NINGUNA, nivel)
    }

    @Test
    fun `dosis legitima 500mg vs 600mg debe permitirse`() {
        val nivel = SospechaIdentidad.analizar(
            "Paracetamol 500 mg", "Caja", "500", "mg", "",
            "Paracetamol 600 mg", "Caja", "600", "mg", ""
        )
        assertEquals(SospechaIdentidad.Nivel.NINGUNA, nivel)
    }

    @Test
    fun `contenido legitimo distinto 1 punto 5 L vs 500 ml debe permitirse`() {
        val nivel = SospechaIdentidad.analizar(
            "Coca Cola 1.5 L", "Botella", "1.5", "L", "",
            "Coca Cola 500 ml", "Botella", "500", "ml", ""
        )
        assertEquals(SospechaIdentidad.Nivel.NINGUNA, nivel)
    }

    @Test
    fun `envase legitimo distinto Botella vs Caja debe permitirse`() {
        val nivel = SospechaIdentidad.analizar(
            "Amoxicilina 1.5 L", "Botella", "1.5", "L", "",
            "Amoxicilina 1.5 L", "Caja", "1.5", "L", ""
        )
        assertEquals(SospechaIdentidad.Nivel.NINGUNA, nivel)
    }

    @Test
    fun `producto distinto Coca Cola vs Pepsi debe permitirse`() {
        val nivel = SospechaIdentidad.analizar(
            "Coca Cola", "Botella", "1.5", "L", "",
            "Pepsi", "Botella", "1.5", "L", ""
        )
        assertEquals(SospechaIdentidad.Nivel.NINGUNA, nivel)
    }

    @Test
    fun `token de una letra Vitamina C vs Vitamina D debe permitirse`() {
        val nivel = SospechaIdentidad.analizar(
            "Vitamina C 500mg", "Caja", "500", "mg", "",
            "Vitamina D 500mg", "Caja", "500", "mg", ""
        )
        assertEquals(SospechaIdentidad.Nivel.NINGUNA, nivel)
    }

    @Test
    fun `abreviatura Ac Salic vs Acido Salicilico queda fuera de alcance y se permite`() {
        val nivel = SospechaIdentidad.analizar(
            "Ac. Salic.", "Frasco", "100", "ml", "",
            "Acido Salicilico", "Frasco", "100", "ml", ""
        )
        assertEquals(SospechaIdentidad.Nivel.NINGUNA, nivel)
    }

    @Test
    fun `marca distinta Crema Nivea vs Crema Ponds se permite`() {
        val nivel = SospechaIdentidad.analizar(
            "Crema Nivea", "Pote", "100", "g", "",
            "Crema Pond's", "Pote", "100", "g", ""
        )
        assertEquals(SospechaIdentidad.Nivel.NINGUNA, nivel)
    }

    @Test
    fun `typo con dosis distinta Amoxisilina 500mg vs Amoxicilina 600mg se permite`() {
        val nivel = SospechaIdentidad.analizar(
            "Amoxisilina 500mg", "Caja", "500", "mg", "",
            "Amoxicilina 600mg", "Caja", "600", "mg", ""
        )
        assertEquals(SospechaIdentidad.Nivel.NINGUNA, nivel)
    }

    @Test
    fun `typo de letra con envase distinto debe avisar`() {
        val nivel = SospechaIdentidad.analizar(
            "Amoxisilina 500mg", "Caja", "500", "mg", "",
            "Amoxicilina 500mg", "Blíster", "500", "mg", ""
        )
        assertEquals(SospechaIdentidad.Nivel.SOSPECHA_LEVE, nivel)
    }

    @Test
    fun `mismo nombre con envase distinto se permite`() {
        val nivel = SospechaIdentidad.analizar(
            "Amoxicilina 500mg", "Caja", "500", "mg", "",
            "Amoxicilina 500mg", "Blíster", "500", "mg", ""
        )
        assertEquals(SospechaIdentidad.Nivel.NINGUNA, nivel)
    }

    @Test
    fun `dosis distinta con envase distinto se permite`() {
        val nivel = SospechaIdentidad.analizar(
            "Paracetamol 500 mg", "Caja", "500", "mg", "",
            "Paracetamol 600 mg", "Blíster", "600", "mg", ""
        )
        assertEquals(SospechaIdentidad.Nivel.NINGUNA, nivel)
    }

    @Test
    fun `typo numerico con envase distinto se permite`() {
        val nivel = SospechaIdentidad.analizar(
            "Paracetamol 500 mg", "Caja", "500", "mg", "",
            "Paracetamol 501 mg", "Blíster", "501", "mg", ""
        )
        assertEquals(SospechaIdentidad.Nivel.NINGUNA, nivel)
    }

    @Test
    fun `numero movido E4 con envase distinto debe avisar`() {
        val nivel = SospechaIdentidad.analizar(
            "Coca Cola 1.5", "Frasco", "1.5", "L", "",
            "Coca Cola 15", "Botella", "1.5", "L", ""
        )
        assertEquals(SospechaIdentidad.Nivel.SOSPECHA_FUERTE, nivel)
    }
}
