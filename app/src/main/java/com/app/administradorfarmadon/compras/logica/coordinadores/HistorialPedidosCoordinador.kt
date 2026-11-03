package com.app.administradorfarmadon.compras.logica.coordinadores

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.datos.PedidoCompraRepository
import com.app.administradorfarmadon.compras.logica.ComprasUiState
import com.app.administradorfarmadon.compras.modelo.esRespuestaTardiaDeSede
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinador de consultas del Historial de Pedidos (R5, R8).
 *
 * Responsabilidad única: escucha viva de pedidosHistorial, mes servido y backfill.
 * Los pedidos abiertos los escucha PedidosAbiertosCoordinador (error y reintento propios, R19).
 */
class HistorialPedidosCoordinador(
    private val uiState: MutableStateFlow<ComprasUiState>,
    private val scope: CoroutineScope,
    private val generacionContexto: AtomicInteger,
    private val pedidoCompraRepository: PedidoCompraRepository,
    private val onMarcarErrorEscucha: (String) -> Unit
) {
    companion object {
        private const val TAG = "HistorialPedidosCoordinador"
    }

    private var jobHistorial: Job? = null
    private var jobMes: Job? = null
    private var jobMas: Job? = null
    private var jobConteo: Job? = null
    private var jobBusqueda: Job? = null
    private var backfillPedidosIntentado = false
    private var backfillPedidosIntentos = 0

    private fun marcarErrorHistorial(motivo: String) {
        uiState.update { it.copy(historialError = motivo, historialCargando = false) }
        onMarcarErrorEscucha(motivo)
    }

    fun suscribirHistorial(): Job {
        jobHistorial?.cancel()
        val limite = uiState.value.limitePedidos.toLong()
        val job = scope.launch {
            pedidoCompraRepository.observarHistorial(limite = limite, onErrorEscucha = ::marcarErrorHistorial)
                .catch { e ->
                    Log.e(TAG, "Error en flujo de pedidosHistorial: ${e.message}", e)
                    marcarErrorHistorial(e.message ?: e.toString())
                }
                .collect { pagina ->
                    uiState.update { s ->
                        s.copy(
                            historialPedidos = pagina.pedidos,
                            historialCargando = false,
                            historialError = null
                        )
                    }
                }
        }
        jobHistorial = job
        return job
    }

    fun ejecutarBackfillMantenimiento() {
        if (backfillPedidosIntentado || backfillPedidosIntentos > 3) return
        backfillPedidosIntentado = true
        scope.launch {
            pedidoCompraRepository.backfillFechasEmisionMs().fold(
                onSuccess = { r ->
                    Log.i(TAG, "Backfill fechaEmisionMs (completado=${r.completado}): ${r.corregidos} corregidos de ${r.revisados} revisados (yaOk ${r.yaOk}, ilegibles ${r.ilegibles}, sin fecha ${r.sinFecha}, omitidos ${r.omitidosPorCambio}).")
                },
                onFailure = { e ->
                    Log.e(TAG, "Backfill fechaEmisionMs pendiente: ${e.message}", e)
                    backfillPedidosIntentado = false
                    backfillPedidosIntentos++
                }
            )
        }
    }

    fun reintentarHistorial() {
        uiState.update { it.copy(historialCargando = true, historialError = null) }
        suscribirHistorial()
    }

    /**
     * Pausa la escucha viva del historial (al salir de la pestaña).
     * Los tramos ya cargados se conservan; al volver se reanuda.
     */
    fun pausarHistorial() {
        jobHistorial?.cancel()
        jobHistorial = null
        jobMes?.cancel()
        jobMes = null
        jobMas?.cancel()
        jobMas = null
        jobConteo?.cancel()
        jobConteo = null
        jobBusqueda?.cancel()
        jobBusqueda = null
    }

    /**
     * Pide el mes elegido al servidor, de a 50 (primer tramo).
     * Revisita al mismo mes confirmado NO recarga: los tramos se conservan
     * y VER MÁS continúa donde quedó (0 consultas). Solo recarga si cambia
     * de mes, si lo anterior falló o si se fuerza con Actualizar.
     * El total se cuenta una sola vez por mes; si falla, se muestra sin total.
     * [horaConsultaMesMs] se confirma con cada tramo que responde el servidor.
     */
    fun cargarHistorialDelMes(anio: Int, mes0: Int, forzar: Boolean = false) {
        jobMes?.cancel()
        jobMas?.cancel()
        jobConteo?.cancel()
        if (!forzar) {
            val actual = uiState.value
            if (actual.anioHistorialMes == anio &&
                actual.mesHistorialMes == mes0 &&
                actual.horaConsultaMesMs != null
            ) {
                return
            }
        }
        val genCapturada = generacionContexto.get()
        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        uiState.update {
            it.copy(
                cargandoMesPedidos = true,
                errorPedidosMes = null,
                horaConsultaMesMs = null,
                pedidosMesServidor = emptyList(),
                cursorHistorialMes = null,
                historialMesHayMas = false,
                totalHistorialMes = null,
                anioHistorialMes = anio,
                mesHistorialMes = mes0,
                cargandoMasHistorial = false,
                errorMasHistorial = null
            )
        }
        jobMes = scope.launch {
            pedidoCompraRepository.cargarTramoHistorial(anio, mes0).fold(
                onSuccess = { tramo ->
                    // R1/R8: la respuesta pertenece a la sede y al mes que la pidió.
                    if (esRespuestaTardiaDeSede(genCapturada, generacionContexto.get())) return@launch
                    if (SessionManager.clienteIdGarantizado != farmaciaCapturada ||
                        SessionManager.sucursalIdEfectiva != sucursalCapturada
                    ) return@launch
                    uiState.update { s ->
                        if (s.anioHistorialMes != anio || s.mesHistorialMes != mes0) return@update s
                        s.copy(
                            pedidosMesServidor = tramo.pedidos.distinctBy { it.id },
                            cursorHistorialMes = tramo.cursorSiguiente,
                            historialMesHayMas = tramo.hayMas,
                            cargandoMesPedidos = false,
                            errorPedidosMes = null,
                            horaConsultaMesMs = HoraServidor.ahoraMs()
                        )
                    }
                },
                onFailure = { e ->
                    if (!esRespuestaTardiaDeSede(genCapturada, generacionContexto.get())) {
                        uiState.update { it.copy(cargandoMesPedidos = false, errorPedidosMes = e.message ?: e.toString()) }
                    }
                }
            )
        }
        jobConteo = scope.launch {
            pedidoCompraRepository.contarHistorialDelMes(anio, mes0).fold(
                onSuccess = { total ->
                    if (esRespuestaTardiaDeSede(genCapturada, generacionContexto.get())) return@launch
                    if (SessionManager.clienteIdGarantizado != farmaciaCapturada ||
                        SessionManager.sucursalIdEfectiva != sucursalCapturada
                    ) return@launch
                    uiState.update { s ->
                        if (s.anioHistorialMes != anio || s.mesHistorialMes != mes0) return@update s
                        s.copy(totalHistorialMes = total)
                    }
                },
                onFailure = {
                    // Sin total no se inventa: la pantalla muestra "Mostrando 1-N".
                    Log.w(TAG, "Conteo del mes pendiente: ${it.message}")
                }
            )
        }
    }

    /**
     * VER MÁS: suma el siguiente tramo al final, sin reemplazar.
     * Un clic, una consulta: si ya hay una en curso o no hay más, no hace nada.
     * Si falla, conserva lo cargado y deja causa real + reintento (R19).
     */
    fun cargarMasHistorial() {
        val actual = uiState.value
        if (actual.cargandoMesPedidos || actual.cargandoMasHistorial) return
        if (!actual.historialMesHayMas) return
        val cursor = actual.cursorHistorialMes ?: return
        val anio = actual.anioHistorialMes ?: return
        val mes0 = actual.mesHistorialMes ?: return
        val genCapturada = generacionContexto.get()
        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        uiState.update { it.copy(cargandoMasHistorial = true, errorMasHistorial = null) }
        jobMas?.cancel()
        jobMas = scope.launch {
            pedidoCompraRepository.cargarTramoHistorial(anio, mes0, cursor).fold(
                onSuccess = { tramo ->
                    if (esRespuestaTardiaDeSede(genCapturada, generacionContexto.get())) return@launch
                    if (SessionManager.clienteIdGarantizado != farmaciaCapturada ||
                        SessionManager.sucursalIdEfectiva != sucursalCapturada
                    ) return@launch
                    uiState.update { s ->
                        if (s.anioHistorialMes != anio || s.mesHistorialMes != mes0) return@update s
                        s.copy(
                            pedidosMesServidor = (s.pedidosMesServidor + tramo.pedidos).distinctBy { it.id },
                            cursorHistorialMes = tramo.cursorSiguiente,
                            historialMesHayMas = tramo.hayMas,
                            cargandoMasHistorial = false,
                            errorMasHistorial = null,
                            horaConsultaMesMs = HoraServidor.ahoraMs()
                        )
                    }
                },
                onFailure = { e ->
                    if (!esRespuestaTardiaDeSede(genCapturada, generacionContexto.get())) {
                        uiState.update { it.copy(cargandoMasHistorial = false, errorMasHistorial = e.message ?: e.toString()) }
                    }
                }
            )
        }
    }

    /**
     * Búsqueda viva en todo el historial por N° de orden, proveedor, RUC o
     * comprobante (R1, R8, R19).
     *
     * Con menos de 2 caracteres no se consulta el servidor (evita leer medio
     * historial por una letra); la pantalla pide seguir escribiendo. Si [query]
     * está en blanco, cancela el listener y restablece el estado. Con texto,
     * aplica debounce de 400 ms (o inmediato con 0 ms en reintento).
     */
    fun buscarEnHistorial(query: String, debounceMs: Long = 400L) {
        val q = query.trim()
        if (q.length < 2) {
            jobBusqueda?.cancel()
            jobBusqueda = null
            uiState.update {
                it.copy(
                    busquedaHistorialQuery = query,
                    busquedaHistorialResultados = emptyList(),
                    busquedaHistorialCargando = false,
                    busquedaHistorialError = null
                )
            }
            return
        }

        uiState.update {
            it.copy(
                busquedaHistorialQuery = query,
                busquedaHistorialCargando = true,
                busquedaHistorialError = null
            )
        }

        jobBusqueda?.cancel()
        val genCapturada = generacionContexto.get()
        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva

        jobBusqueda = scope.launch {
            if (debounceMs > 0) {
                kotlinx.coroutines.delay(debounceMs)
            }
            pedidoCompraRepository.observarBusquedaHistorial(
                query = q,
                limite = 50,
                onErrorEscucha = { err ->
                    if (!esRespuestaTardiaDeSede(genCapturada, generacionContexto.get())) {
                        uiState.update { it.copy(busquedaHistorialError = err, busquedaHistorialCargando = false) }
                    }
                }
            )
            .catch { e ->
                if (!esRespuestaTardiaDeSede(genCapturada, generacionContexto.get())) {
                    Log.e(TAG, "Error en flujo de búsqueda historial: ${e.message}", e)
                    uiState.update {
                        it.copy(
                            busquedaHistorialError = e.message ?: e.toString(),
                            busquedaHistorialCargando = false
                        )
                    }
                }
            }
            .collect { resultados ->
                if (esRespuestaTardiaDeSede(genCapturada, generacionContexto.get())) return@collect
                if (SessionManager.clienteIdGarantizado != farmaciaCapturada ||
                    SessionManager.sucursalIdEfectiva != sucursalCapturada
                ) return@collect

                uiState.update { s ->
                    if (s.busquedaHistorialQuery != query) return@update s
                    s.copy(
                        busquedaHistorialResultados = resultados,
                        busquedaHistorialCargando = false,
                        busquedaHistorialError = null
                    )
                }
            }
        }
    }

    fun reintentarBusquedaHistorial() {
        val q = uiState.value.busquedaHistorialQuery
        if (q.isNotBlank()) {
            buscarEnHistorial(q, debounceMs = 0L)
        }
    }

    /**
     * Cancela cualquier búsqueda activa en el historial y restablece los estados a vacío (R1, R18).
     */
    fun cancelarBusqueda() {
        buscarEnHistorial("", debounceMs = 0L)
    }

    fun limpiarPorCambioDeSucursal() {
        jobHistorial?.cancel()
        jobHistorial = null
        jobMes?.cancel()
        jobMes = null
        jobMas?.cancel()
        jobMas = null
        jobConteo?.cancel()
        jobConteo = null
        jobBusqueda?.cancel()
        jobBusqueda = null
        backfillPedidosIntentado = false
        backfillPedidosIntentos = 0
        uiState.update {
            it.copy(
                busquedaHistorialQuery = "",
                busquedaHistorialResultados = emptyList(),
                busquedaHistorialCargando = false,
                busquedaHistorialError = null
            )
        }
    }

    fun limpiar() {
        jobHistorial?.cancel()
        jobHistorial = null
        jobMes?.cancel()
        jobMes = null
        jobMas?.cancel()
        jobMas = null
        jobConteo?.cancel()
        jobConteo = null
        jobBusqueda?.cancel()
        jobBusqueda = null
        uiState.update {
            it.copy(
                busquedaHistorialQuery = "",
                busquedaHistorialResultados = emptyList(),
                busquedaHistorialCargando = false,
                busquedaHistorialError = null
            )
        }
    }
}
