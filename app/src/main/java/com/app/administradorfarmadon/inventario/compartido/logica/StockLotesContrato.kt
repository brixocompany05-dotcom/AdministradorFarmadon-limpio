package com.app.administradorfarmadon.inventario.compartido.logica

import com.google.firebase.firestore.FieldValue

/**
 * Padre único del paquete de stock en ficha (R25).
 *
 * Todo movimiento de lotes que actualiza el estante escribe la misma forma:
 * lotes, stock, stock total, vencimiento guía, sellos de hora y marca de
 * actividad. Si mañana cambia una llave, cambia una sola vez y alcanza a
 * ingreso, bloqueo, canje y anulación. Puro JVM: se prueba con tests unitarios.
 */
object StockLotesContrato {

    /** Llaves canónicas del paquete de stock, en orden. */
    val LLAVES: List<String> = listOf(
        "lotes",
        "stock",
        "stockTotal",
        "vencimientoMasCercano",
        "actualizadoEl",
        "actualizadoEn",
        ActividadProductoHelper.CAMPO_TUVO_ACTIVIDAD,
        ActividadProductoHelper.CAMPO_ULTIMA_ACTIVIDAD_EN
    )

    /**
     * Arma el paquete canónico de stock desde los lotes ya mutados.
     *
     * Los totales salen del resumen único ([FechaVencimientoHelper.resumenStockYFefo]):
     * imposible que dos caminos calculen distinto el mismo estante.
     *
     * @param lotes Mapa de lotes tal como debe quedar guardado.
     * @return Mapa mutable listo para update (se le puede agregar más llaves).
     */
    fun paqueteStock(lotes: Map<*, *>): MutableMap<String, Any> {
        // CERO LOTES FANTASMA EN LA BASE: un lote que llega a cero sale del
        // mapa en esta misma escritura. Su trazabilidad vive intacta en el
        // Kardex; ningún camino deja cascarones vacíos guardados.
        val lotesVivos = lotes.filterValues { valor ->
            val lote = valor as? Map<*, *> ?: return@filterValues true
            val cantidad = (lote["cantidad"] as? Number)?.toDouble() ?: 0.0
            val bloqueada = (lote["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0
            (cantidad + bloqueada) > 0.001
        }
        val (stock, stockTotal, vencimiento) = FechaVencimientoHelper.resumenStockYFefo(lotesVivos)
        val updates = mutableMapOf<String, Any>(
            "lotes" to lotesVivos,
            "stock" to stock,
            "stockTotal" to stockTotal,
            "vencimientoMasCercano" to vencimiento,
            "actualizadoEl" to FieldValue.serverTimestamp(),
            "actualizadoEn" to FieldValue.serverTimestamp()
        )
        ActividadProductoHelper.aplicarMarcaActividad(updates)
        return updates
    }

    /**
     * Limpia el lote principal de consumo cuando se agotó o borró.
     *
     * Mismas 3 llaves en todos los caminos: bloqueo, canje, anulación y FEFO.
     *
     * @param updates Paquete de [paqueteStock] a completar.
     */
    fun limpiarLotePrincipal(updates: MutableMap<String, Any>) {
        updates["lotePrioritarioId"] = ""
        updates["lotePrioritarioPor"] = ""
        updates["lotePrioritarioPorRol"] = ""
        updates["fefoAutomatico"] = true
    }

    /** Llaves del puntero de prioridad de consumo, en orden. */
    val LLAVES_PRIORIDAD: List<String> = listOf(
        "lotePrioritarioId",
        "lotePrioritarioPor",
        "lotePrioritarioPorRol"
    )

    /**
     * Fija el lote principal de consumo con su autoría completa.
     *
     * Siempre el trío entero (lote, quién, rol): jamás se deja el rol con
     * el valor de una decisión anterior. Lo usan la elección manual y el
     * apagado de FEFO.
     *
     * @param updates Mapa a completar.
     * @param loteId Lote que se consume primero (o "" para volver a FEFO).
     * @param email Quién decide.
     * @param rol Rol de quién decide.
     */
    fun fijarLotePrincipal(
        updates: MutableMap<String, Any>,
        loteId: String,
        email: String,
        rol: String
    ) {
        updates["lotePrioritarioId"] = loteId
        updates["lotePrioritarioPor"] = email
        updates["lotePrioritarioPorRol"] = rol
        updates["fefoAutomatico"] = loteId.isBlank()
    }

    /** Llaves de la auditoría de prioridad de consumo, en orden. */
    val LLAVES_AUDITORIA_PRIORIDAD: List<String> = listOf(
        "evento",
        "productoId",
        "loteAnterior",
        "loteNuevo",
        "rol",
        "usuarioEmail",
        "fecha"
    )

    /**
     * Arma el asiento de auditoría de un cambio de prioridad.
     *
     * Registra quién, con qué rol y el antes → ahora: la decisión nunca
     * es anónima.
     *
     * @return Mapa listo para guardar.
     */
    fun auditoriaPrioridadLote(
        productoId: String,
        loteAnterior: String,
        loteNuevo: String,
        rol: String,
        usuarioEmail: String
    ): Map<String, Any> = mapOf(
        "evento" to "PRIORIDAD_CONSUMO_LOTE",
        "productoId" to productoId,
        "loteAnterior" to loteAnterior,
        "loteNuevo" to loteNuevo,
        "rol" to rol,
        "usuarioEmail" to usuarioEmail,
        "fecha" to FieldValue.serverTimestamp()
    )
}
