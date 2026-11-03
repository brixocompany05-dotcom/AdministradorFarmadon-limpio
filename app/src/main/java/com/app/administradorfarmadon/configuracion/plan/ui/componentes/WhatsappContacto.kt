package com.app.administradorfarmadon.configuracion.plan.ui.componentes

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder

/**
 * Abre el chat de WhatsApp con cobranzas de BRIXO.
 *
 * Lo usa el botón de asesor del historial. Si el número
 * no está publicado o el teléfono no puede abrir el enlace, devuelve el motivo
 * en palabras simples para que la persona lo lea en la pantalla, en vez de
 * dejarle un cartel del sistema que desaparece solo.
 *
 * @param context Contexto para abrir el enlace.
 * @param telefono Número de cobranzas publicado por la central.
 * @param mensaje Texto inicial del chat.
 * @return Motivo del fallo, o null si el chat se abrió bien.
 */
fun abrirWhatsappBrixo(context: Context, telefono: String, mensaje: String): String? {
    val telLimpio = telefono.replace("+", "").replace(" ", "").replace("-", "")
    if (telLimpio.isBlank()) {
        return "BRIXO aún no publica su canal de contacto"
    }
    return try {
        val url = "https://wa.me/$telLimpio?text=${URLEncoder.encode(mensaje, "UTF-8")}"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
        null
    } catch (_: Exception) {
        "No se pudo abrir WhatsApp en este dispositivo"
    }
}
