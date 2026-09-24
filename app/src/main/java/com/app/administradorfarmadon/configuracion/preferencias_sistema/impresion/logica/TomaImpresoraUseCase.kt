package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica

import android.content.Context
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.BluetoothImpresoraManager
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresoraOwnershipRepository

/**
 * Toma de la impresora en DOS pasos atómicos (lógica, R6):
 * 1. Responde por Bluetooth = sirve (no se guarda lo que no anda).
 * 2. Dueña exclusiva por transacción (si otra ganó, se informa, no se roba).
 */
class TomaImpresoraUseCase(private val app: Context) {

    sealed interface Resultado {
        data class Lista(val nombre: String) : Resultado
        data class Ocupada(val mensaje: String) : Resultado
        data class Fallo(val mensaje: String) : Resultado
    }

    suspend fun ejecutar(mac: String, nombre: String, anchoMm: Int): Resultado {
        when (val valida = BluetoothImpresoraManager.validarListaParaUsar(mac)) {
            is BluetoothImpresoraManager.ResultadoImpresion.Ocupada ->
                return Resultado.Ocupada(valida.detalle)
            is BluetoothImpresoraManager.ResultadoImpresion.Fallo ->
                return Resultado.Fallo(valida.mensajeHumano)
            else -> {}
        }
        return when (val toma = ImpresoraOwnershipRepository.tomar(app, mac, nombre)) {
            is ImpresoraOwnershipRepository.ResultadoToma.Mia -> {
                ImpresionPrefs.guardarMiImpresora(nombre, mac, anchoMm)
                Resultado.Lista(nombre)
            }
            is ImpresoraOwnershipRepository.ResultadoToma.Ocupada ->
                Resultado.Ocupada("Ya está en ${toma.duena.descripcionCaja()}. Elige otra impresora.")
            is ImpresoraOwnershipRepository.ResultadoToma.Fallo ->
                Resultado.Fallo(toma.mensajeHumano)
        }
    }
}
