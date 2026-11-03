package com.app.administradorfarmadon.autenticacion.registro.contenedor.logica

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.app.administradorfarmadon.autenticacion.registro.contenedor.datos.RegistroIncidenteTipo

/**
 * Ejecutor del registro de farmacia con Firebase (R25, R5.1, R9).
 *
 * MANDA LA REGLA R25 (Modelo Padre-Hijos / SSOT / UDF Estricto):
 * - El UiState Padre [RegistroFarmaciaUiState] es la única fuente de verdad (SSOT) de la pantalla.
 * - Despacha la intención hacia [RegistroFarmaciaAltaService] con el estado inmutable padre.
 * - [RegistroFarmaciaAltaService] delega la persistencia multirrama a la puerta canónica
 *   [EscritorExpedienteRegistro], garantizando escrituras atómicas todo-o-nada (R9) generadas
 *   desde el Contrato Padre Canónico [RegistroExpedienteContrato].
 * - Cualquier cambio o error en el proceso actualiza el UiState Padre en cascada inmediata para todos
 *   los componentes visuales (pasos, diálogos, progreso), eliminando estados o banderas locales huérfanas.
 */
internal fun RegistroFarmaciaViewModel.ejecutarRegistroConFirebaseImpl() {

    _state.update {
        it.copy(
            cargando = true,
            progresoEnvio = 0.10f,
            mensajeProgreso = "Estableciendo conexión segura...",
            incidenteActual = null,
            paso1 = it.paso1.copy(erroresCampos = emptyMap())
        )
    }
    viewModelScope.launch {
        enviando = true
        try {
            val resultado = RegistroFarmaciaAltaService.ejecutar(
                state = _state.value,
                onProgreso = { avance, texto ->
                    _state.update { it.copy(progresoEnvio = avance, mensajeProgreso = texto) }
                }
            )
            when (resultado) {
                is RegistroAltaFarmaciaResultado.Exitoso -> {
                    borrarBorrador()
                    _state.update {
                        it.copy(
                            cargando = false,
                            progresoEnvio = 1.0f,
                            mensajeProgreso = "¡Completado exitosamente!",
                            exitoso = true
                        )
                    }
                }
                is RegistroAltaFarmaciaResultado.Fallo -> {
                    if (resultado.tipo == RegistroIncidenteTipo.SOLICITUD_YA_GUARDADA) {
                        _state.update {
                            it.copy(
                                cargando = false,
                                progresoEnvio = 0f,
                                mensajeProgreso = "",
                                incidenteActual = mapearIncidente(
                                    resultado.tipo,
                                    customMensaje = resultado.customMensaje,
                                    codigo = resultado.codigo
                                )
                            )
                        }
                    } else {
                        _state.update {
                            it.copy(
                                cargando = false,
                                incidenteActual = mapearIncidente(
                                    resultado.tipo,
                                    customMensaje = resultado.customMensaje,
                                    codigo = resultado.codigo
                                )
                            )
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } finally {
            enviando = false
        }
    }
}


