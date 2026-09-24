package com.app.administradorfarmadon.organizacion.datos

import com.app.administradorfarmadon.compartido.logica.ConfigNacional
import com.app.administradorfarmadon.facturacion.envio.datos.FacturacionPayloadBuilder
import com.app.administradorfarmadon.organizacion.modelo.ComprobanteNacional
import com.app.administradorfarmadon.organizacion.modelo.DocumentoNacional
import com.app.administradorfarmadon.organizacion.modelo.PaisNacional
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Prueba de mutación de la verdad nacional (Etapa Países · PE):
 * si cambia la tasa publicada, el cálculo cambia; la venta histórica no.
 * Sin ficha publicada rige legado explícito, jamás un invento.
 */
class PaisNacionalMutacionTest {

    private fun fichaPE(): PaisNacional = PaisNacional(
        iso = "PE",
        estadoPublicacion = "PUBLICADA",
        zonaHorariaId = "America/Lima",
        documentos = listOf(
            DocumentoNacional("DNI", 8, 8, "PERSONA", "1"),
            DocumentoNacional("RUC", 11, 11, "EMPRESA", "6")
        ),
        comprobantes = listOf(
            ComprobanteNacional("BOLETA", "Boleta", true, "03", "EMITE_POS"),
            ComprobanteNacional("FACTURA", "Factura", true, "01", "EMITE_POS"),
            ComprobanteNacional("NOTA_CREDITO", "Nota de crédito", true, "07", "DEVOLUCION"),
            ComprobanteNacional("NOTA_DEBITO", "Nota de débito", false, "08", "NO_DISPONIBLE")
        ),
        exigeDocDesde = 700.0
    )

    @Test
    fun desglose_usaTasaPublicada_noLiteralFijo() {
        // v3 publicada con IGV 18: 118.00 → base 100 + igv 18.
        val v3 = FacturacionPayloadBuilder.calcularDesgloseIgv(118.0, 18.0, true)
        assertEquals(100.0, v3.baseGravada, 0.001)
        assertEquals(18.0, v3.igv, 0.001)

        // Mutación: si BrixoPanel publica tasa 10, el MISMO total desglosa distinto.
        val mutado = FacturacionPayloadBuilder.calcularDesgloseIgv(118.0, 10.0, true)
        assertEquals(107.27, mutado.baseGravada, 0.01)
        assertEquals(10.73, mutado.igv, 0.01)
    }

    @Test
    fun desglose_respetaReglaIncluido() {
        // Precio sin impuesto incluido: base = total, igv = total * tasa.
        val d = FacturacionPayloadBuilder.calcularDesgloseIgv(100.0, 18.0, false)
        assertEquals(100.0, d.baseGravada, 0.001)
        assertEquals(18.0, d.igv, 0.001)
    }

    @Test
    fun ventaHistorica_conservaTasaDeSuVersion() {
        // Venta registrada con v3 (18%): aunque hoy rija otra tasa (10%), su desglose no cambia.
        // La tasa vive en el snapshot de la venta, no en este espejo.
        val historica = FacturacionPayloadBuilder.calcularDesgloseIgv(118.0, 18.0, true)
        val vigente = FacturacionPayloadBuilder.calcularDesgloseIgv(118.0, 10.0, true)
        assertEquals(18.0, historica.igv, 0.001)
        assertEquals(10.73, vigente.igv, 0.01)
    }

    @Test
    fun puerta_usaDocumentosPublicados() {
        ConfigNacional.actualizar(fichaPE(), confirmadaAusencia = false)
        try {
            assertTrue(ConfigNacional.validaDocumento("DNI", "12345678", "PE"))
            assertTrue(ConfigNacional.validaDocumento("RUC", "20601234567", "PE"))
            assertFalse(ConfigNacional.validaDocumento("DNI", "1234567", "PE"))
            assertEquals("1", ConfigNacional.codigoFiscalDoc("DNI", "12345678", "PE"))
            assertEquals("6", ConfigNacional.codigoFiscalDoc("RUC", "20601234567", "PE"))
            assertEquals("FACTURA", ConfigNacional.tipoComprobanteVenta("RUC", "20601234567", "PE"))
            assertEquals("BOLETA", ConfigNacional.tipoComprobanteVenta("DNI", "12345678", "PE"))
            assertEquals(700.0, ConfigNacional.exigeDocDesde("PE"), 0.001)
            assertTrue(ConfigNacional.puedeEmitirEnPos("FACTURA", "PE"))
            assertFalse(ConfigNacional.puedeEmitirEnPos("NOTA_DEBITO", "PE"))
            // Sin capacidad configurada rige disponible: BrixoPanel solo dice qué existe.
            val sinCap = fichaPE().copy(
                comprobantes = fichaPE().comprobantes.map { it.copy(capacidad = "") }
            )
            ConfigNacional.actualizar(sinCap, confirmadaAusencia = false)
            assertTrue(ConfigNacional.puedeEmitirEnPos("FACTURA", "PE"))
            assertTrue(ConfigNacional.puedeEmitirEnPos("BOLETA", "PE"))
        } finally {
            // Restaura verdad publicada equivalente a legado (no contamina otros tests).
            ConfigNacional.actualizar(fichaPE(), confirmadaAusencia = false)
        }
    }

    @Test
    fun puerta_sinFicha_legadoExplicitoPreFicha() {
        ConfigNacional.actualizar(null, confirmadaAusencia = true)
        try {
            assertEquals(ConfigNacional.EstadoFicha.NO_PUBLICADA, ConfigNacional.estado)
            // Legado explícito: DNI 8 / RUC 11, boleta por defecto.
            assertTrue(ConfigNacional.validaDocumento("DNI", "12345678", "PE"))
            assertEquals("BOLETA", ConfigNacional.tipoComprobanteVenta("DNI", "12345678", "PE"))
        } finally {
            ConfigNacional.actualizar(fichaPE(), confirmadaAusencia = false)
        }
    }

    @Test
    fun ficha_fromMap_soloPublicadaRige() {
        val map = mapOf<String, Any?>(
            "iso" to "PE",
            "nombre" to "Perú",
            "version" to 3L,
            "estadoPublicacion" to "PUBLICADA",
            "monedaIso" to "PEN",
            "simboloMoneda" to "S/",
            "impuesto" to mapOf("codigo" to "IGV", "tasa" to 18.0, "incluidoEnPrecio" to true)
        )
        val pais = PaisNacional.fromMap("PE", map)
        assertTrue(pais.publicado())
        assertEquals("PE", pais.iso)

        val borrador = PaisNacional.fromMap("PE", map + ("estadoPublicacion" to "BORRADOR"))
        assertFalse(borrador.publicado())
    }
}
