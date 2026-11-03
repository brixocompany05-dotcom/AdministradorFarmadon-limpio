package com.app.administradorfarmadon.ventas.compartido.logica

import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Log

/**
 * Emisor nativo de sonidos para retroalimentación auditiva inmediata en mostrador POS.
 * Utiliza ToneGenerator de Android, disponible de fábrica sin necesidad de archivos de audio externos.
 */
object SonidosPOS {
    private const val TAG = "SonidosPOS"
    private var toneGen: ToneGenerator? = null

    /**
     * Modo silencioso: la confirmación del escaneo se realiza de forma visual limpia en la pantalla
     * sin emitir pitidos estridentes por los altavoces de la tablet (A2 elegida por BRIXO).
     */
    var modoSilencioso: Boolean = true

    init {
        try {
            toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
        } catch (e: Throwable) {
            Log.w(TAG, "No se pudo inicializar ToneGenerator nativo: ${e.message}")
        }
    }

    /**
     * Tono doble claro (Beep-Beep) cuando un producto ya presente en el carrito
     * incrementa su cantidad. Avisa al cajero que el escáner leyó exitosamente y sumó +1 unidad.
     */
    fun emitirBeepCantidadIncrementada() {
        if (modoSilencioso) return
        try {
            toneGen?.startTone(ToneGenerator.TONE_PROP_BEEP2, 180)
        } catch (e: Throwable) {
            Log.w(TAG, "Error emitiendo tono de cantidad incrementada: ${e.message}")
        }
    }

    /**
     * Tono simple corto para escaneo de un nuevo producto añadido por primera vez al carrito.
     */
    fun emitirBeepNuevoItem() {
        if (modoSilencioso) return
        try {
            toneGen?.startTone(ToneGenerator.TONE_PROP_BEEP, 100)
        } catch (e: Throwable) {
            Log.w(TAG, "Error emitiendo tono de escaneo: ${e.message}")
        }
    }
}
