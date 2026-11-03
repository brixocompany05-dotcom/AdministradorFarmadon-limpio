package com.app.administradorfarmadon.compras.datos

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Transaction

/**
 * Resuelve el pedido por ID DENTRO de la transacción (R5.1, R9).
 * El abierto primero, porque es el caso normal. Sin queries (Firestore no las
 * permite en transacción) y sin ventana de carrera: dos tx.get() atómicos.
 */
fun leerPedidoEnTx(
    tx: Transaction,
    refAbierto: DocumentReference,
    refHistorial: DocumentReference
): DocumentSnapshot? {
    val snapAbierto = tx.get(refAbierto)
    if (snapAbierto.exists()) return snapAbierto
    val snapHistorial = tx.get(refHistorial)
    return if (snapHistorial.exists()) snapHistorial else null
}
