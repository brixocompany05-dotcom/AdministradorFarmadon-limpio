package com.app.administradorfarmadon.ventas.compartido.logica

/**
 * ÚNICA verdad del papel (una regla, un solo lugar).
 *
 * La app jamás lee el estado físico de la impresora: el Bluetooth solo
 * confirma que los bytes fueron aceptados. Por eso existen 3 estados y
 * NUNCA un cuarto "impreso":
 * - ENVIANDO: bytes en camino.
 * - ENVIADO: bytes aceptados, papel PENDIENTE de confirmación en mano.
 * - PENDIENTE: algo falló, la venta está guardada, el papel se reimprime
 *   en Ventas del día.
 *
 * Declarar "impreso/imprimió/salió/✓" desde la app está prohibido: solo la
 * persona frente al papel puede confirmarlo. [enviadoPrometePapel] es el
 * guardián de esa regla (con su test de regresión).
 */
object VerdadPapel {

    /** Palabras completas que prometen papel en mano (nunca en un "enviado"). */
    private val PALABRAS_IMPRESO = setOf(
        "impreso", "impresa", "imprimido", "imprimida",
        "imprimio", "imprimió", "imprimiendo",
        "salio", "salió", "listo"
    )

    fun textoEnviando(): String = "Enviando a la impresora…"

    fun textoEnviadoCorto(): String = "Enviada · confirma en el papel"

    fun textoEnviado(nombreImpresora: String): String {
        val nombre = nombreImpresora.ifBlank { "tu impresora" }
        return "Enviado a $nombre · confirma en el papel"
    }

    fun textoEnviadoBoleta(numero: String): String =
        "Boleta $numero enviada a la impresora · confirma en el papel"

    fun textoPendienteReimpresion(): String =
        "Boleta pendiente · la reimprimes en Ventas del día"

    /**
     * Guardián de la regla: true si el texto promete papel en mano.
     * Compara palabra completa ("impresora" NO es "impreso").
     * Todo texto de "enviado" debe dar false, siempre.
     */
    fun enviadoPrometePapel(texto: String): Boolean {
        if (texto.contains("✓") || texto.contains("✔")) return true
        val tokens = texto.lowercase().split(Regex("[^a-záéíóúñü]+"))
        return tokens.any { it in PALABRAS_IMPRESO }
    }
}
