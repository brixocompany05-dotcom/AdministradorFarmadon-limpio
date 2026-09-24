package com.app.administradorfarmadon.ventas.compartido.logica

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verdad del papel: enviar bytes JAMÁS equivale a imprimir.
 *
 * Contrato que se ejecuta (no solo compila):
 * - Todo texto de "enviado" debe pasar el guardián [VerdadPapel.enviadoPrometePapel].
 * - El guardián debe cazar los falsos históricos ("salió", "impresa ✓", ...).
 * - La palabra "impresora" NO es promesa ("impresora" != "impreso").
 */
class VerdadPapelTest {

    @Test
    fun `enviado nunca promete papel en mano`() {
        val enviados = listOf(
            VerdadPapel.textoEnviando(),
            VerdadPapel.textoEnviadoCorto(),
            VerdadPapel.textoEnviado("Mi Impresora"),
            VerdadPapel.textoEnviado(""),
            VerdadPapel.textoEnviado("Impresora Térmica Xprinter 80mm"),
            VerdadPapel.textoEnviadoBoleta("B001-000042"),
            VerdadPapel.textoEnviadoBoleta("")
        )
        enviados.forEach { texto ->
            assertFalse(
                "ENVIADO promete papel y no debe: [$texto]",
                VerdadPapel.enviadoPrometePapel(texto)
            )
        }
    }

    @Test
    fun `guardian caza los falsos historicos`() {
        val falsos = listOf(
            "Listo, salió en MiImpresora.",
            "Boleta impresa ✓",
            "Boleta B001-12 salió en la impresora de esta caja.",
            "Imprimiendo boleta…"
        )
        falsos.forEach { texto ->
            assertTrue(
                "El guardián dejó pasar un falso histórico: [$texto]",
                VerdadPapel.enviadoPrometePapel(texto)
            )
        }
    }

    @Test
    fun `pendiente ofrece reimpresion real sin prometer papel`() {
        val texto = VerdadPapel.textoPendienteReimpresion()
        assertTrue(
            "El pendiente debe decir dónde reimprimir: [$texto]",
            texto.contains("Ventas del día")
        )
        assertFalse(
            "El pendiente no debe prometer papel: [$texto]",
            VerdadPapel.enviadoPrometePapel(texto)
        )
    }

    @Test
    fun `la palabra impresora no engana al guardian`() {
        // Regresión del guardián ingenuo por subcadena: "impresora" contiene
        // "impres", pero como palabra completa NO promete nada.
        assertFalse(
            VerdadPapel.enviadoPrometePapel(VerdadPapel.textoEnviando())
        )
        assertFalse(
            VerdadPapel.enviadoPrometePapel(VerdadPapel.textoEnviado("impresora"))
        )
    }
}
