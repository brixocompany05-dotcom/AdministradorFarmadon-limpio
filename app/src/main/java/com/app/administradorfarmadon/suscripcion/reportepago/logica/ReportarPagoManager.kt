package com.app.administradorfarmadon.suscripcion.reportepago.logica

import android.content.Intent
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ComprobanteCompartidoData(
    val textContent: String = ""
)

/**
 * Gestor global para capturar comprobantes bancarios compartidos desde afuera (Yape, BCP, BBVA, etc.)
 * y presentarlos directamente al usuario en Farmadon sin fricción ni rodeos.
 */
object ReportarPagoManager {
    private const val TAG = "ReportarPagoManager"

    private val _comprobanteCompartido = MutableStateFlow<ComprobanteCompartidoData?>(null)
    val comprobanteCompartido: StateFlow<ComprobanteCompartidoData?> = _comprobanteCompartido.asStateFlow()

    private val _mostrarDialogoManual = MutableStateFlow(false)
    val mostrarDialogoManual: StateFlow<Boolean> = _mostrarDialogoManual.asStateFlow()

    fun abrirDialogoManual() {
        _mostrarDialogoManual.value = true
    }

    fun cerrarDialogo() {
        _comprobanteCompartido.value = null
        _mostrarDialogoManual.value = false
    }

    /**
     * Recibe un texto compartido desde otra aplicación (banca móvil).
     *
     * Solo el texto abre el reporte: de ahí sale el Nº de operación. Una foto
     * compartida sola no abre nada porque el reporte ya no recibe fotos.
     *
     * @param intent contenido compartido por la otra aplicación.
     */
    fun capturarIntent(intent: Intent?) {
        if (intent == null || intent.action != Intent.ACTION_SEND) return

        val extraText = intent.getStringExtra(Intent.EXTRA_TEXT) ?: ""

        Log.d(TAG, "[INTENT] Texto recibido: $extraText")

        if (extraText.isNotBlank()) {
            _comprobanteCompartido.value = ComprobanteCompartidoData(textContent = extraText)
        }
    }
}
