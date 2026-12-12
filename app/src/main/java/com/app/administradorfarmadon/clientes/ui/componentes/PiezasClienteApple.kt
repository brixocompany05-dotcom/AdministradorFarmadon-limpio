package com.app.administradorfarmadon.clientes.ui.componentes

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import java.util.Locale

/**
 * Piezas propias del Directorio de Clientes que usan la lista, avisos y ficha.
 *
 * Un solo dueño para iniciales, normalización de documento y apertura segura
 * de WhatsApp, evitando lógica duplicada entre componentes.
 */

/**
 * Iniciales del cliente: hasta dos letras del nombre, sin inventar nada.
 */
internal fun inicialesCliente(nombre: String): String {
    val palabras = nombre.trim().split(" ").filter { it.isNotBlank() }
    if (palabras.isEmpty()) return "?"
    if (palabras.size == 1) return palabras.first().take(2).uppercase(Locale.getDefault())
    return (palabras[0].take(1) + palabras[1].take(1)).uppercase(Locale.getDefault())
}

/**
 * Extrae únicamente dígitos de un número de documento o teléfono.
 */
internal fun soloDigitosTexto(texto: String): String = texto.filter { it.isDigit() }

/**
 * Normaliza un teléfono local a formato internacional para abrir WhatsApp.
 */
internal fun normalizarTelefonoWhatsApp(telefono: String): String {
    val digitos = soloDigitosTexto(telefono)
    val codigoPais = if (SessionManager.paisIso.equals("PE", ignoreCase = true)) "51" else ""
    return if (digitos.length == 9 && codigoPais.isNotBlank()) {
        codigoPais + digitos
    } else {
        digitos
    }
}

/**
 * Abre WhatsApp en una conversación prellenada (sin envío automático).
 * Devuelve true si se pudo lanzar la actividad externa.
 */
internal fun abrirWhatsAppCliente(
    context: Context,
    telefonoNormalizado: String,
    mensaje: String = ""
): Boolean {
    if (telefonoNormalizado.length < 9) return false
    val url = buildString {
        append("https://wa.me/")
        append(telefonoNormalizado)
        if (mensaje.isNotBlank()) {
            append("?text=")
            append(Uri.encode(mensaje))
        }
    }
    return try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        true
    } catch (e: Exception) {
        Log.w("ClientesWhatsApp", "No se pudo abrir WhatsApp", e)
        false
    }
}
