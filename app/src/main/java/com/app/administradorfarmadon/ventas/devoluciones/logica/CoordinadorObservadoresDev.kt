package com.app.administradorfarmadon.ventas.devoluciones.logica

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.configuracion.metodospago.datos.MetodosPagoRepository
import com.app.administradorfarmadon.configuracion.pos.datos.PosConfigRepository
import com.app.administradorfarmadon.ventas.compartido.datos.CajaRepository
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.logica.DiagnosticoOperacionPos
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.devoluciones.busqueda.logica.BuscadorVentaDevolucion
import com.app.administradorfarmadon.ventas.devoluciones.ejecucion.logica.GestorEjecucionDevolucion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Dueño de las escuchas vivas de devoluciones (R8: la pantalla muestra la verdad
 * vigente): turno de caja, métodos de reembolso, ventas del día, cambios con
 * boleta pendiente y reglas de la sede. Si una lectura falla, el aviso se ve en
 * la franja con REINTENTAR: jamás queda oculto tras un log.
 */
internal class CoordinadorObservadoresDev(
    private val scope: CoroutineScope,
    private val leer: () -> DevolucionesUiState,
    private val actualizar: ((DevolucionesUiState) -> DevolucionesUiState) -> Unit,
    private val cajaRepository: CajaRepository,
    private val metodosPagoRepository: MetodosPagoRepository,
    private val ventasRepository: VentasRepository,
    private val posConfigRepository: PosConfigRepository,
    private val buscadorVenta: BuscadorVentaDevolucion,
    private val gestorEjecucion: GestorEjecucionDevolucion,
    private val alCancelarVentaSeleccionada: () -> Unit,
    private val alCancelarBusquedaCambio: () -> Unit,
    private val alLimpiarMoldesCambio: () -> Unit
) {
    companion object {
        private const val TAG = "ObservadoresDev"
    }

    private var sucursalObserverJob: Job? = null
    private val observadoresJobs = mutableListOf<Job>()
    private var jobVentasDia: Job? = null
    private var jobPosConfig: Job? = null

    fun iniciar() {
        observarCambiosDeSucursal()
    }

    fun cancelarTodo() {
        sucursalObserverJob?.cancel()
        sucursalObserverJob = null
        observadoresJobs.forEach { it.cancel() }
        observadoresJobs.clear()
        jobVentasDia?.cancel()
        jobVentasDia = null
        jobPosConfig?.cancel()
        jobPosConfig = null
    }

    private fun observarCambiosDeSucursal() {
        sucursalObserverJob?.cancel()
        sucursalObserverJob = scope.launch {
            var ultimaSucursal: String? = null
            var ultimoCajero: String? = null
            combine(SessionManager.sucursalFlow, SessionManager.cajeroFlow) { suc, caj ->
                suc to caj
            }.collect { (sucursal, cajero) ->
                if (sucursal != ultimaSucursal || cajero != ultimoCajero) {
                    ultimaSucursal = sucursal
                    ultimoCajero = cajero
                    reiniciarObservadores()
                }
            }
        }
    }

    private fun reiniciarObservadores() {
        alCancelarVentaSeleccionada()
        alCancelarBusquedaCambio()
        jobVentasDia?.cancel()
        jobVentasDia = null
        alLimpiarMoldesCambio()
        observadoresJobs.forEach { it.cancel() }
        observadoresJobs.clear()
        actualizar {
            it.copy(
                ventaSeleccionada = null,
                itemsSeleccionados = emptyMap(),
                condicionesPorItem = emptyMap(),
                motivo = "",
                resultadosBusqueda = emptyList(),
                busquedaTexto = "",
                busquedaCambio = "",
                resultadosCambio = emptyList(),
                itemsNuevos = emptyList(),
                cambioPendiente = null,
                cambiosPendientesServidor = emptyList(),
                mostrarRevisionFinal = false,
                confirmandoDescarte = false,
                avisoImpresion = null,
                error = null,
                errorLectura = null,
                mensajeExito = null,
                cajaCargando = true
            )
        }
        iniciarObservadores()
    }

    private fun iniciarObservadores() {
        val sucursalId = SessionManager.sucursalIdEfectiva
        val cajeroId = SessionManager.idCajera

        // 1. Escuchar Estado de Caja
        observadoresJobs += scope.launch {
            cajaRepository.observarEstadoCaja(cajeroId)
                .catch { e ->
                    Log.e(TAG, "Error escuchando estado de caja: ${e.message}", e)
                    actualizar { it.copy(cajaCargando = false) }
                }
                .collect { estado ->
                    actualizar { it.copy(estadoCaja = estado, cajaCargando = false) }
                }
        }

        // 2. Escuchar Métodos de Pago Activos de la Sucursal
        if (sucursalId.isNotBlank()) {
            observadoresJobs += scope.launch {
                metodosPagoRepository.observarMetodosPago(sucursalId)
                    .catch { Log.e(TAG, "Error escuchando métodos de pago: ${it.message}", it) }
                    .collect { metodos ->
                        val activas = metodos.filter { it.activa }
                        val activasReembolso = activas.filter { it.tipoId != "TARJETA_POS" }
                        actualizar { estadoPrevio ->
                            val sigueActiva = estadoPrevio.instanciaReembolsoId.isNotBlank() && activasReembolso.any { it.id == estadoPrevio.instanciaReembolsoId }
                            val defaultId = if (sigueActiva) estadoPrevio.instanciaReembolsoId else ""
                            val aviso = if (!sigueActiva && estadoPrevio.instanciaReembolsoId.isNotBlank() && activasReembolso.isNotEmpty()) {
                                "El método de reembolso seleccionado no está disponible. Selecciona un método activo."
                            } else if (activasReembolso.isEmpty() && estadoPrevio.instanciaReembolsoId.isNotBlank()) {
                                "No hay métodos de reembolso disponibles en esta sede."
                            } else null

                            estadoPrevio.copy(
                                metodosPagoDisponibles = activas,
                                instanciaReembolsoId = defaultId,
                                error = aviso ?: estadoPrevio.error
                            )
                        }
                    }
            }
        }

        // 3. Escuchar Ventas por Día (por defecto hoy, o el día seleccionado)
        val hoy = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(HoraServidor.ahoraMs()))
        val diaActual = leer().diaSeleccionado.ifBlank { hoy }
        actualizar { it.copy(diaSeleccionado = diaActual) }
        observarVentas(diaActual)

        // 4. Cambios con boleta pendiente
        observadoresJobs += scope.launch {
            verificarCambiosPendientes()
        }

        // 5. Escuchar Configuración POS de la sede viva (R1/R8)
        if (sucursalId.isNotBlank()) {
            observarPosConfig(sucursalId)
        }
    }

    /**
     * Escucha las reglas del POS de la sede. Si la lectura falla (red/permiso), el aviso
     * se ve en la franja de estado con REINTENTAR (R19/F6): no se oculta tras un log.
     */
    private fun observarPosConfig(sucursalId: String) {
        jobPosConfig?.cancel()
        jobPosConfig = scope.launch {
            posConfigRepository.observar(sucursalId)
                .catch { e ->
                    Log.e(TAG, "Error escuchando configuración POS: ${e.message}", e)
                    actualizar {
                        it.copy(
                            errorLectura = "No se pudieron leer las reglas de la sede (${e.message ?: "sin conexión"}). Reintenta para continuar."
                        )
                    }
                }
                .collect { config ->
                    actualizar { it.copy(posConfig = config, errorLectura = null) }
                }
        }
    }

    /** R8: al re-entrar a la pestaña se reanima la escucha si murió; botón REINTENTAR la invoca. */
    fun reconectar() {
        // La lectura de reglas puede caer por red/permiso aunque el resto de escuchas
        // siga vivo: se reanuda por su cuenta para no dejar la sede sin reglas vigentes
        // esperando a que todo lo demás falle.
        if (jobPosConfig?.isActive != true) {
            observarPosConfig(SessionManager.sucursalIdEfectiva)
        }
        if (observadoresJobs.any { it.isActive }) {
            // Las escuchas vivas siguen activas: el fallo fue de una LECTURA (reglas o
            // cambios pendientes). REINTENTAR reanuda esas lecturas y limpia SOLO el
            // aviso de lectura. NO toca `error` (operación): si una devolución falló,
            // ese aviso sigue en pantalla — reconectar no la vuelve a registrar, así que
            // ofrecerle REINTENTAR vestiría el fallo (R19/F6).
            actualizar { it.copy(errorLectura = null) }
            verificarCambiosPendientes()
            return
        }
        reiniciarObservadores()
    }

    private fun observarVentas(diaClave: String) {
        jobVentasDia?.cancel()
        jobVentasDia = scope.launch {
            ventasRepository.observarVentasPorDia(diaClave)
                .catch { Log.e(TAG, "Error escuchando ventas por día ($diaClave): ${it.message}", it) }
                .collect { ventas ->
                    val devolvibles = buscadorVenta.filtrarVentasDevolvibles(ventas)
                    actualizar { estado ->
                        val busquedaActualizada = estado.resultadosBusqueda.mapNotNull { rb ->
                            val viva = ventas.firstOrNull { it.id == rb.id }
                            if (viva != null) {
                                if (viva.estado != Venta.ESTADO_DEVOLUCION_TOTAL && viva.estado != Venta.ESTADO_ANULADA) viva else null
                            } else rb
                        }
                        estado.copy(
                            ventasDelDia = devolvibles,
                            resultadosBusqueda = busquedaActualizada
                        )
                    }
                }
        }
    }

    fun onDiaChange(diaClave: String) {
        val diaLimpio = diaClave.trim().ifBlank {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(HoraServidor.ahoraMs()))
        }
        actualizar { it.copy(diaSeleccionado = diaLimpio, confirmandoDescarte = false, avisoImpresion = null) }
        observarVentas(diaLimpio)
    }

    fun verificarCambiosPendientes() {
        scope.launch {
            val res = gestorEjecucion.consultarCambiosPendientes()
            res.onSuccess { pendientes ->
                actualizar { it.copy(cambiosPendientesServidor = pendientes, errorLectura = null) }
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                actualizar { it.copy(errorLectura = diag.mensajeCompleto()) }
            }
        }
    }
}