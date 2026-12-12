package com.app.administradorfarmadon.soporte.logica

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Retroalimentación sonora y táctil para el chat de Soporte.
 *
 * - Usa el sonido y canal oficial de notificaciones del sistema de la tablet
 *   (`RingtoneManager.TYPE_NOTIFICATION` + `USAGE_NOTIFICATION`).
 * - Bloquea duplicados y solapamientos: si un tono ya está sonando o sonó hace menos
 *   de 4 segundos, ignora nuevos disparos para nunca cortar ni acumular sonidos.
 */
object SonidosSoporte {
    private const val VENTANA_ANTIDUPLICADO_MS = 4000L

    @Volatile
    private var toneGen: ToneGenerator? = null

    @Volatile
    private var ringtoneEnCurso: Ringtone? = null

    @Volatile
    private var ultimoAvisoRecibidoMs: Long = 0L

    private fun asegurarGenerador(): ToneGenerator? {
        if (toneGen != null) return toneGen
        return try {
            ToneGenerator(AudioManager.STREAM_NOTIFICATION, 40).also { toneGen = it }
        } catch (_: Throwable) {
            null
        }
    }

    private fun sonidoPermitido(context: Context): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return am.ringerMode == AudioManager.RINGER_MODE_NORMAL &&
            am.getStreamVolume(AudioManager.STREAM_NOTIFICATION) > 0
    }

    /** Indica si actualmente hay un aviso sonoro en curso o recién disparado dentro de la ventana segura. */
    @Synchronized
    fun puedeAlertarAhora(): Boolean {
        val sonando = runCatching { ringtoneEnCurso?.isPlaying == true }.getOrDefault(false)
        if (sonando) return false
        val ahora = SystemClock.elapsedRealtime()
        return (ahora - ultimoAvisoRecibidoMs) >= VENTANA_ANTIDUPLICADO_MS
    }

    @Synchronized
    fun registrarAvisoExterno() {
        ultimoAvisoRecibidoMs = SystemClock.elapsedRealtime()
    }

    /** Toque suave y confirmación sonora breve cuando un mensaje se envía. */
    fun emitirEnvio(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (!sonidoPermitido(view.context)) return
        try {
            asegurarGenerador()?.startTone(ToneGenerator.TONE_PROP_ACK, 55)
        } catch (_: Throwable) {
        }
    }

    /** Reproduce el tono de notificación del sistema sin duplicar ni cortar el que ya está sonando. */
    fun emitirRecibido(view: View) {
        emitirRecibido(view.context)
    }

    /** Versión con [Context] para poder sonar también cuando la app está en segundo plano. */
    @Synchronized
    fun emitirRecibido(context: Context) {
        val appCtx = context.applicationContext
        if (!sonidoPermitido(appCtx)) return
        if (!puedeAlertarAhora()) return
        ultimoAvisoRecibidoMs = SystemClock.elapsedRealtime()

        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: RingtoneManager.getActualDefaultRingtoneUri(appCtx, RingtoneManager.TYPE_NOTIFICATION)
            if (uri != null) {
                val ringtone = RingtoneManager.getRingtone(appCtx, uri)
                if (ringtone != null) {
                    ringtone.audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    ringtoneEnCurso = ringtone
                    ringtone.play()
                    return
                }
            }
            asegurarGenerador()?.startTone(ToneGenerator.TONE_PROP_BEEP, 120)
        } catch (_: Throwable) {
        }
    }

    /** Pulso táctil tipo obturador suave al capturar pantalla. */
    fun emitirCaptura(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        if (!sonidoPermitido(view.context)) return
        try {
            asegurarGenerador()?.startTone(ToneGenerator.TONE_PROP_BEEP2, 65)
        } catch (_: Throwable) {
        }
    }
}
