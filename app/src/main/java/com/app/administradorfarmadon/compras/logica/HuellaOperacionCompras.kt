package com.app.administradorfarmadon.compras.logica

import java.security.MessageDigest

/**
 * Calculador único de huella SHA-256 para operaciones de compras y facturación (R1, R3, R14).
 * Convierte el payload determinista de cada comando en un hash inmutable.
 */
object HuellaOperacionCompras {

    fun calcular(payload: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(payload.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
