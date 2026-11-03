package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.ReparacionIdentidadRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Estado de la verificación de identidad del catálogo.
 *
 * @property ejecutando true mientras se recorren las fichas en el servidor.
 * @property hechos Fichas revisadas hasta ahora.
 * @property total Fichas totales de la sede (0 mientras se prepara).
 * @property reporte Resultado final, o null si aún no terminó.
 * @property error Causa en palabras simples si la verificación falló.
 */
data class EstadoReparacionIdentidad(
    val ejecutando: Boolean = false,
    val hechos: Int = 0,
    val total: Int = 0,
    val reporte: ReparacionIdentidadRepository.ReporteReparacion? = null,
    val error: String? = null
)

/**
 * Dueña de la verificación y reparación de identidad del catálogo.
 *
 * Corre en el `viewModelScope` del inventario: girar la tablet o reacomodar la
 * ventana ya no corta el proceso a mitad de camino; al volver, la pantalla
 * dibuja el mismo avance y el mismo reporte (R5/R25).
 *
 * @param scope Scope dueño de la corrutina (siempre el del ViewModel).
 */
internal class ReparacionIdentidadLogica(private val scope: CoroutineScope) {

    private val repo = ReparacionIdentidadRepository()

    private val _estado = MutableStateFlow(EstadoReparacionIdentidad())
    /** Estado vigente de la verificación. */
    val estado: StateFlow<EstadoReparacionIdentidad> = _estado.asStateFlow()

    private var job: Job? = null

    /** Lanza la verificación (una sola a la vez). */
    fun iniciar() {
        if (_estado.value.ejecutando) return
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        _estado.value = EstadoReparacionIdentidad(ejecutando = true)
        job?.cancel()
        job = scope.launch {
            try {
                val reporte = repo.reparar(clienteId, sucursalId) { hechos, total ->
                    _estado.value = _estado.value.copy(hechos = hechos, total = total)
                }
                _estado.value = _estado.value.copy(ejecutando = false, reporte = reporte)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _estado.value = _estado.value.copy(
                    ejecutando = false,
                    error = TraductorErroresHumanos.traducir(e, "verificar tu catálogo").texto()
                )
            }
        }
    }

    /** Vuelve la ventana a su estado inicial (al abrir la verificación de nuevo). */
    fun reiniciar() {
        if (_estado.value.ejecutando) return
        job?.cancel()
        job = null
        _estado.value = EstadoReparacionIdentidad()
    }
}
