package com.app.administradorfarmadon.compartido

import java.security.MessageDigest

fun String.sha256(): String =
    MessageDigest.getInstance("SHA-256").digest(toByteArray())
        .joinToString("") { "%02x".format(it) }

/**
 * Regla única de limpieza del documento de identidad (RUC/DNI).
 * Deja solo letras y números: "20-123456789" y "20123456789" son el mismo
 * documento. La revisión, el guardado y cada comparación usan esta regla;
 * ninguna la copia con otra limpieza (F1).
 */
fun String.normalizarDocumento(): String =
    filter { it.isLetterOrDigit() }

/**
 * Código corto para soporte a partir de un error. Nunca lleva el texto
 * técnico en inglés: la persona ve su mensaje claro y este código, y el
 * detalle completo queda en el registro interno para el programador.
 */
fun Throwable?.codigoSoporte(): String {
    val e = this ?: return "SinCodigo"
    if (e is com.google.firebase.auth.FirebaseAuthException) return "Auth.${e.errorCode}"
    if (e is com.google.firebase.firestore.FirebaseFirestoreException) return "Central.${e.code.name}"
    if (e is com.google.firebase.FirebaseNetworkException) return "Red.SinConexion"
    return e::class.simpleName ?: "ErrorDesconocido"
}
