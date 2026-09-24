package com.app.administradorfarmadon.ventas.compartido.logica

import java.util.UUID

/**
 * IDENTIFICADORES DE DOCUMENTOS — capa lógica.
 *
 * Los IDs con prefijo (v_, dev_, mov_) hacen idempotentes los reintentos:
 * si el servidor ya grabó pero la red cayó, el reintento encuentra el
 * documento y no duplica. Una sola normalización para todos.
 */
object IdsVentas {

    fun normalizarIdVenta(idem: String): String {
        val raw = idem.trim().ifBlank { UUID.randomUUID().toString() }
        return if (raw.startsWith("v_")) raw else "v_$raw"
    }

    fun normalizarIdDevolucion(idem: String): String {
        val raw = idem.trim().ifBlank { UUID.randomUUID().toString() }
        return if (raw.startsWith("dev_")) raw else "dev_$raw"
    }
}
