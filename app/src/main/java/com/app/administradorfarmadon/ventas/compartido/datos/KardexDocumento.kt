package com.app.administradorfarmadon.ventas.compartido.datos

import com.google.firebase.firestore.FieldValue

/**
 * Constructor único de documentos de kardex (movimientos de inventario).
 * Venta, devolución y anulación describen lo mismo —qué producto, cuánto,
 * quién, cuándo y por qué— con su tipo y sus cifras. Una sola forma de
 * escribirlo: si cambia un campo común, cambia en las tres operaciones.
 */
internal object KardexDocumento {

    /**
     * Nombre comercial de la presentación para el kardex: el nombre de la
     * presentación, salvo que sea igual al del producto (ahí va el empaque).
     */
    internal fun empaqueComercial(
        presentacionNombre: String,
        nombreProducto: String,
        empaque: String
    ): String {
        val pNom = presentacionNombre.trim()
        val prodNom = nombreProducto.trim()
        return if (pNom.isNotBlank() && !pNom.equals(prodNom, ignoreCase = true)) {
            pNom
        } else {
            empaque.ifBlank { "Unidad" }
        }
    }

    /**
     * Cuerpo común del kardex + cifras y referencias propias de cada operación
     * (vía [extras]: presentacionId/costoTotal/precioVenta/lotes en la venta,
     * ventaId/ventaNumero en la devolución).
     */
    internal fun construir(
        docId: String,
        tipo: String,
        productoId: String,
        productoNombre: String,
        presentacionNombre: String,
        empaque: String,
        cantidadTotal: Double,
        cantidadComercial: Double,
        cantidad: Double,
        referenciaNumero: String,
        referenciaId: String,
        cajaSesionId: String,
        usuarioId: String,
        usuarioNombre: String,
        usuarioEmail: String,
        origen: String,
        motivo: String,
        notas: String,
        ahoraMs: Long,
        extras: Map<String, Any> = emptyMap()
    ): Map<String, Any> = mapOf(
        "id" to docId,
        "tipo" to tipo,
        "productoId" to productoId,
        "productoNombre" to productoNombre,
        "presentacionNombre" to presentacionNombre,
        "empaque" to empaque,
        "empaqueComercial" to empaque,
        "cantidadTotal" to cantidadTotal,
        "cantidadComercial" to cantidadComercial,
        "cantidad" to cantidad,
        "referenciaNumero" to referenciaNumero,
        "referenciaId" to referenciaId,
        "cajaSesionId" to cajaSesionId,
        "usuarioId" to usuarioId,
        "usuarioNombre" to usuarioNombre,
        "usuarioEmail" to usuarioEmail,
        "origen" to origen,
        "motivo" to motivo,
        "notas" to notas,
        "fecha" to FieldValue.serverTimestamp(),
        "fechaMs" to ahoraMs
    ) + extras

    /**
     * Merma valorizada: mismo rastro en devolución y anulación. No mueve
     * stock vendible; deja constancia con condición para la pestaña Mermas.
     */
    internal fun construirMerma(
        docId: String,
        productoId: String,
        productoNombre: String,
        empaque: String,
        cantidadTotal: Double,
        cantidadComercial: Double,
        cantidad: Double,
        costoTotal: Double,
        loteNumero: String,
        referenciaNumero: String,
        referenciaId: String,
        cajaSesionId: String,
        usuarioId: String,
        usuarioNombre: String,
        usuarioEmail: String,
        origen: String,
        motivo: String,
        notas: String,
        ahoraMs: Long
    ): Map<String, Any> = mapOf(
        "id" to docId,
        "tipo" to "SALIDA_AJUSTE_MERMA",
        "productoId" to productoId,
        "productoNombre" to productoNombre,
        "empaque" to empaque,
        "empaqueComercial" to empaque,
        "cantidadTotal" to cantidadTotal,
        "cantidadComercial" to cantidadComercial,
        "cantidad" to cantidad,
        "costoTotal" to costoTotal,
        "loteNumero" to loteNumero,
        "referenciaNumero" to referenciaNumero,
        "referenciaId" to referenciaId,
        "cajaSesionId" to cajaSesionId,
        "usuarioId" to usuarioId,
        "usuarioNombre" to usuarioNombre,
        "usuarioEmail" to usuarioEmail,
        "origen" to origen,
        "motivo" to motivo,
        "notas" to notas,
        "fecha" to FieldValue.serverTimestamp(),
        "fechaMs" to ahoraMs
    )
}