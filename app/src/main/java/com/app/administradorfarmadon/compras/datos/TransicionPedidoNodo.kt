package com.app.administradorfarmadon.compras.datos

import com.app.administradorfarmadon.compras.logica.EstadoPedidoCompra
import com.app.administradorfarmadon.compras.logica.MaquinaEstadosPedido
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Transaction

/**
 * Aplica el cambio de estado y deja el documento en el nodo que le corresponde.
 * Puerta canónica del movimiento entre nodos (R5.1, R9).
 *
 * - ENVIADO / ENTREGA_PARCIAL → se queda en abiertos (tx.update).
 * - RECIBIDO / CANCELADO / COMPLETADA_AJUSTE → set completo en historial + delete en abiertos, misma tx.
 * - DESCONOCIDO, vacío o ilegible → lanza y no escribe nada (falla cerrada, R3).
 *   Decisión del dueño: no debe existir pedido desconocido; solo puede venir de un bug.
 *
 * @param snap documento YA LEÍD dentro de la misma transacción
 * @param updates incluye SIEMPRE "estado"
 */
/**
 * Calcula la versión optimista incrementada para una orden de compra.
 * Si el documento no tiene el campo "version", nace en 1L.
 */
fun versionIncrementada(snap: DocumentSnapshot): Long =
    (snap.getLong("version") ?: 0L) + 1L

fun aplicarEstadoYUbicar(
    tx: Transaction,
    refAbierto: DocumentReference,
    refHistorial: DocumentReference,
    snap: DocumentSnapshot,
    updates: Map<String, Any>
) {
    val estadoNuevo = (updates["estado"] as? String)?.trim().orEmpty()
    if (estadoNuevo.isBlank()) {
        throw IllegalStateException(
            "La orden quedaría sin estado, que no pertenece a ningún nodo. No se movió."
        )
    }
    val estadoEnum = MaquinaEstadosPedido.desdeString(estadoNuevo)
    if (estadoEnum == EstadoPedidoCompra.DESCONOCIDO) {
        throw IllegalStateException(
            "La orden quedaría en estado '$estadoNuevo', que no pertenece a ningún nodo. No se movió."
        )
    }
    val enAbiertos = snap.reference.path == refAbierto.path
    val enHistorial = snap.reference.path == refHistorial.path
    if (!enAbiertos && !enHistorial) {
        throw IllegalStateException(
            "La orden leída no está en abiertos ni en historial. No se movió."
        )
    }

    val updatesConVersion = updates.toMutableMap()
    if (!updatesConVersion.containsKey("version")) {
        updatesConVersion["version"] = versionIncrementada(snap)
    }

    if (MaquinaEstadosPedido.perteneceAEnCamino(estadoEnum.id)) {
        if (!enAbiertos) {
            throw IllegalStateException(
                "La orden quedaría ABIERTA ('$estadoNuevo') pero está en historial. Dato corrupto: no se movió."
            )
        }
        tx.update(refAbierto, updatesConVersion)
        return
    }
    if (!MaquinaEstadosPedido.perteneceAHistorial(estadoEnum.id)) {
        throw IllegalStateException(
            "La orden quedaría en estado '$estadoNuevo', que no pertenece a ningún nodo. No se movió."
        )
    }
    if (enHistorial) {
        // Ya resuelta: solo actas y montos, sin mover (historial mutable aprobado).
        tx.update(refHistorial, updatesConVersion)
        return
    }
    // A historial: documento completo + borrado del de abiertos, misma transacción.
    val dataFinal = (snap.data ?: emptyMap<String, Any>()).toMutableMap()
    dataFinal.putAll(updatesConVersion)
    dataFinal.remove("recepcionEditandoPor")
    dataFinal.remove("recepcionEditandoMs")
    tx.set(refHistorial, dataFinal)
    tx.delete(refAbierto)
}
