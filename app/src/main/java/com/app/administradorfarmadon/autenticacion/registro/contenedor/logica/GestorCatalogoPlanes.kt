package com.app.administradorfarmadon.autenticacion.registro.contenedor.logica

import android.util.Log
import com.app.administradorfarmadon.autenticacion.registro.paso2_plan.datos.PlanesRepository
import com.app.administradorfarmadon.base_datos.PlanSuscripcion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * Catálogo de planes del registro: escucha viva, filtro por país y reintento.
 *
 * Relanzable: un blip de red cierra el flujo con la causa real en errorPlanes
 * y REINTENTAR vuelve a abrirlo — jamás se convierte un fallo de lectura en
 * "no hay planes publicados".
 */
class GestorCatalogoPlanes(
    private val scope: CoroutineScope,
    private val planesRepository: PlanesRepository,
    private val actualizar: ((RegistroFarmaciaUiState) -> RegistroFarmaciaUiState) -> Unit,
    private val avisoParaError: (Throwable) -> String
) {
    private var crudos: List<PlanSuscripcion> = emptyList()
    private var planesJob: Job? = null

    fun observar() {
        planesJob?.cancel()
        planesJob = scope.launch {
            actualizar { it.copy(paso2 = it.paso2.copy(cargandoPlanes = true, errorPlanes = null)) }
            planesRepository.getPlanesActivos()
                .catch { e ->
                    Log.e("REGISTRO", "Error al consultar planes comerciales", e)
                    actualizar { currentState ->
                        currentState.copy(
                            paso2 = currentState.paso2.copy(
                                cargandoPlanes = false,
                                errorPlanes = avisoParaError(e)
                            )
                        )
                    }
                    }
                .collect { lista ->
                    crudos = lista
                    actualizar { currentState ->
                        actualizarDisponibles(currentState)
                    }
                }
        }
    }

    internal fun actualizarDisponibles(currentState: RegistroFarmaciaUiState): RegistroFarmaciaUiState {
        // Catálogo por país: el aspirante solo ve planes publicados para su
        // país de operación. Sin país (transitorio pre-elección) → NADA:
        // jamás casar con planes legados sin país (la vieja mentira, cerrada).
        val paisActual = currentState.paso1.paisIso.trim().uppercase()
        val delPais = if (paisActual.isBlank()) emptyList()
        else crudos.filter { it.paisIso.trim().uppercase() == paisActual }
        val filtrados = if (currentState.esCorreccion) {
            delPais.filter { it.id !in currentState.planesRechazados }
        } else {
            delPais
        }
        // Lógica honesta: si el plan precargado fue rechazado/observado, NO puede
        // seguir siendo la selección — quedaría un botón "ENVIAR" activo con un
        // plan que no se ve en ninguna tarjeta. Se deselecciona para forzar una
        // elección real y visible.
        val planASeleccionar = currentState.paso2.planSeleccionado?.let { sel ->
            filtrados.find { it.id == sel.id }
        }

        val nextPaso2 = currentState.paso2.copy(
            planesDisponibles = filtrados,
            planSeleccionado = planASeleccionar,
            cargandoPlanes = false
        )

        return currentState.copy(paso2 = nextPaso2)
    }
}
