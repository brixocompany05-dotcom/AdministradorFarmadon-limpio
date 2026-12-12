package com.app.administradorfarmadon.facturacion.configuracion.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TraductorErroresSunatTest {

    @Test
    fun `diagnostico traduce token o personaId invalido con sugerencia de soporte`() {
        val d = TraductorErroresSunat.diagnosticar("HTTP 401: Unauthorized personaToken invalid")
        assertTrue(d.titulo.contains("Credenciales", ignoreCase = true))
        assertTrue(d.sugiereSoporte)
    }

    @Test
    fun `diagnostico traduce certificado digital vencido`() {
        val d = TraductorErroresSunat.diagnosticar("Error 1032: Certificado digital expirado")
        assertTrue(d.titulo.contains("Certificado", ignoreCase = true))
        assertTrue(d.solucion.contains("CDT", ignoreCase = true))
        assertTrue(d.sugiereSoporte)
    }

    @Test
    fun `diagnostico traduce numeracion usada hacia sincronizacion local`() {
        val d = TraductorErroresSunat.diagnosticar("1033 Numeración repetida ya fue emitida")
        assertTrue(d.titulo.contains("Numeración", ignoreCase = true))
        assertFalse(d.sugiereSoporte)
    }

    @Test
    fun `extraerCorrelativoDeRespuesta lee formato numerico o documento completo`() {
        assertEquals(450L, TraductorErroresSunat.extraerCorrelativoDeRespuesta("""{"correlativo": 450}"""))
        assertEquals(128L, TraductorErroresSunat.extraerCorrelativoDeRespuesta("""{"suggestedNumber": "B001-00000128"}"""))
        assertEquals(42L, TraductorErroresSunat.extraerCorrelativoDeRespuesta("""{"data": {"number": "42"}}"""))
        assertNull(TraductorErroresSunat.extraerCorrelativoDeRespuesta("""{"message": "sin documentos"}"""))
        assertNull(TraductorErroresSunat.extraerCorrelativoDeRespuesta(""))
    }
}
