package com.app.administradorfarmadon.ventas.devoluciones.logica

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.configuracion.metodospago.datos.MetodosPagoRepository
import com.app.administradorfarmadon.configuracion.pos.datos.PosConfigRepository
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.ImpresionTickets
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.calcularStockMaximoPresentacion
import com.app.administradorfarmadon.inventario.compartido.modelo.fisicoPorUnidadDePresentacion
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import com.app.administradorfarmadon.ventas.compartido.datos.CajaRepository
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.logica.cantidadMerma
import com.app.administradorfarmadon.ventas.compartido.logica.DiagnosticoOperacionPos
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemCambioNuevo
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.devoluciones.busqueda.logica.BuscadorVentaDevolucion
import com.app.administradorfarmadon.ventas.devoluciones.cambio.logica.ConstructorCambio
import com.app.administradorfarmadon.ventas.devoluciones.cambio.logica.ReglaCambioPos
import com.app.administradorfarmadon.ventas.devoluciones.ejecucion.logica.GestorEjecucionDevolucion
import com.app.administradorfarmadon.ventas.devoluciones.reembolso.logica.GestorReembolsoDevolucion
import com.app.administradorfarmadon.ventas.devoluciones.seleccion.logica.GestorSeleccionDevolucion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * ViewModel coordinador del módulo de Devoluciones y Cambios POS (R1, R3, R6, R8, R14).
 * Delega la lógica de negocio a sus gestores dedicados.
 */
class DevolucionesViewModel(
    private val ventasRepository: VentasRepository = VentasRepository(),
    private val cajaRepository: CajaRepository = CajaRepository(),
    private val metodosPagoRepository: MetodosPagoRepository = MetodosPagoRepository(),
    private val inventarioRepository: InventarioFirestoreRepository = InventarioFirestoreRepository(),
    private val posConfigRepository: PosConfigRepository = PosConfigRepository(),
    private val buscadorVenta: BuscadorVentaDevolucion = BuscadorVentaDevolucion(ventasRepository),
    private val gestorReembolso: GestorReembolsoDevolucion = GestorReembolsoDevolucion(),
    private val gestorEjecucion: GestorEjecucionDevolucion = GestorEjecucionDevolucion(ventasRepository)
) : ViewModel() {

    companion object {
        private const val TAG = "DevolucionesViewModel"
    }

    private val _uiState = MutableStateFlow(DevolucionesUiState())
    val uiState: StateFlow<DevolucionesUiState> = _uiState.asStateFlow()

    private var jobBusqueda: Job? = null
    private var jobBusquedaCambio: Job? = null
    private var jobVentaSeleccionada: Job? = null
    private var jobVentasDia: Job? = null
    private val observadoresJobs = mutableListOf<Job>()
    private var sucursalObserverJob: Job? = null
    private val moldesCambio = mutableMapOf<String, MoldeProductos>()

    init {
        observarCambiosDeSucursal()
    }

    private fun observarCambiosDeSucursal() {
        sucursalObserverJob?.cancel()
        sucursalObserverJob = viewModelScope.launch {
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
        jobVentaSeleccionada?.cancel()
        jobVentaSeleccionada = null
        jobBusquedaCambio?.cancel()
        jobBusquedaCambio = null
        jobVentasDia?.cancel()
        jobVentasDia = null
        moldesCambio.clear()
        observadoresJobs.forEach { it.cancel() }
        observadoresJobs.clear()
        _uiState.update {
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
        observadoresJobs += viewModelScope.launch {
            cajaRepository.observarEstadoCaja(cajeroId)
                .catch { e ->
                    Log.e(TAG, "Error escuchando estado de caja: ${e.message}", e)
                    _uiState.update { it.copy(cajaCargando = false) }
                }
                .collect { estado ->
                    _uiState.update { it.copy(estadoCaja = estado, cajaCargando = false) }
                }
        }

        // 2. Escuchar Métodos de Pago Activos de la Sucursal
        if (sucursalId.isNotBlank()) {
            observadoresJobs += viewModelScope.launch {
                metodosPagoRepository.observarMetodosPago(sucursalId)
                    .catch { Log.e(TAG, "Error escuchando métodos de pago: ${it.message}", it) }
                    .collect { metodos ->
                        val activas = metodos.filter { it.activa }
                        val activasReembolso = activas.filter { it.tipoId != "TARJETA_POS" }
                        _uiState.update { estadoPrevio ->
                            val sigueActiva = activasReembolso.any { it.id == estadoPrevio.instanciaReembolsoId }
                            val defaultId = if (sigueActiva) {
                                estadoPrevio.instanciaReembolsoId
                            } else {
                                activasReembolso.firstOrNull { it.tipoId == "EFECTIVO" }?.id ?: activasReembolso.firstOrNull()?.id ?: ""
                            }
                            val aviso = if (!sigueActiva && estadoPrevio.instanciaReembolsoId.isNotBlank() && activasReembolso.isNotEmpty()) {
                                "El método de reembolso seleccionado no está disponible. Se seleccionó otro método activo."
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
        val diaActual = _uiState.value.diaSeleccionado.ifBlank { hoy }
        _uiState.update { it.copy(diaSeleccionado = diaActual) }
        observarVentas(diaActual)

        // 4. Cambios con boleta pendiente
        observadoresJobs += viewModelScope.launch {
            verificarCambiosPendientes()
        }

        // 5. Escuchar Configuración POS de la sede viva (R1/R8)
        if (sucursalId.isNotBlank()) {
            observadoresJobs += viewModelScope.launch {
                posConfigRepository.observar(sucursalId)
                    .catch { Log.e(TAG, "Error escuchando configuración POS: ${it.message}", it) }
                    .collect { config ->
                        _uiState.update { it.copy(posConfig = config) }
                    }
            }
        }
    }

    fun precargarVenta(venta: Venta) {
        seleccionarVenta(venta)
    }

    /** R8: al re-entrar a la pestaña se reanima la escucha si murió; botón REINTENTAR la invoca. */
    fun reconectar() {
        if (observadoresJobs.any { it.isActive }) return
        reiniciarObservadores()
    }

    private fun observarVentas(diaClave: String) {
        jobVentasDia?.cancel()
        jobVentasDia = viewModelScope.launch {
            ventasRepository.observarVentasPorDia(diaClave)
                .catch { Log.e(TAG, "Error escuchando ventas por día ($diaClave): ${it.message}", it) }
                .collect { ventas ->
                    val devolvibles = buscadorVenta.filtrarVentasDevolvibles(ventas)
                    _uiState.update { estado ->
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
        _uiState.update { it.copy(diaSeleccionado = diaLimpio, confirmandoDescarte = false, avisoImpresion = null) }
        observarVentas(diaLimpio)
    }

    // ───────────────────────────── BÚSQUEDA Y SELECCIÓN DE VENTAS ─────────────────────────────

    fun onBusquedaChange(texto: String) {
        _uiState.update { it.copy(busquedaTexto = texto) }
        jobBusqueda?.cancel()

        if (texto.trim().isBlank()) {
            _uiState.update { it.copy(buscando = false, resultadosBusqueda = emptyList()) }
            return
        }

        jobBusqueda = viewModelScope.launch {
            delay(300)
            _uiState.update { it.copy(buscando = true) }
            val res = buscadorVenta.buscarVentas(texto)
            res.onSuccess { lista ->
                _uiState.update { it.copy(buscando = false, resultadosBusqueda = lista) }
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                _uiState.update { it.copy(buscando = false, error = diag.mensajeCompleto()) }
            }
        }
    }

    fun seleccionarVenta(venta: Venta) {
        if (_uiState.value.procesandoDevolucion || _uiState.value.procesandoCambio) return
        val pend = _uiState.value.cambioPendiente
        if (pend != null) {
            _uiState.update {
                it.copy(
                    error = "Tienes un cambio pendiente (NC ${pend.devolucion.numeroCompleto}). Complétalo o descártalo antes de elegir otra venta."
                )
            }
            return
        }
        val plazo = _uiState.value.plazoDiasDevolucion
        val evaluacionPlazo = ReglaPlazoDevolucion.evaluar(venta, plazo)
        if (!evaluacionPlazo.dentroDePlazo) {
            _uiState.update { it.copy(error = evaluacionPlazo.mensajeBloqueo) }
            return
        }
        if (venta.estado == Venta.ESTADO_ANULADA) {
            _uiState.update { it.copy(error = "La venta '${venta.numeroCompleto}' fue anulada. No se pueden procesar devoluciones.") }
            return
        }
        if (venta.estado == Venta.ESTADO_DEVOLUCION_TOTAL) {
            _uiState.update { it.copy(error = "La venta '${venta.numeroCompleto}' ya fue devuelta en su totalidad.") }
            return
        }
        val idIdem = "dev_${UUID.randomUUID()}"
        val idCambioIdem = "cambio_${UUID.randomUUID()}"
        moldesCambio.clear()
        _uiState.update {
            it.copy(
                ventaSeleccionada = venta,
                itemsSeleccionados = emptyMap(),
                condicionesPorItem = emptyMap(),
                motivo = "",
                idempotenciaIdActual = idIdem,
                itemsNuevos = emptyList(),
                busquedaCambio = "",
                resultadosCambio = emptyList(),
                busquedaCambioTruncada = false,
                presentacionesExpandidas = emptySet(),
                metodoNuevoId = "",
                idemCambioActual = idCambioIdem,
                mostrarRevisionFinal = false,
                confirmandoDescarte = false,
                avisoImpresion = null,
                error = null,
                resultadosBusqueda = emptyList(),
                busquedaTexto = ""
            )
        }
        conectarObservadorVentaSeleccionada(venta.id)
    }

    private fun conectarObservadorVentaSeleccionada(ventaId: String) {
        jobVentaSeleccionada?.cancel()
        jobVentaSeleccionada = viewModelScope.launch {
            ventasRepository.observarVenta(ventaId)
                .catch { Log.e(TAG, "Error escuchando venta seleccionada $ventaId: ${it.message}", it) }
                .collect { ventaFresca ->
                    if (ventaFresca == null) {
                        _uiState.update {
                            it.copy(
                                ventaSeleccionada = null,
                                itemsSeleccionados = emptyMap(),
                                condicionesPorItem = emptyMap(),
                                error = "La venta seleccionada ya no está disponible."
                            )
                        }
                        jobVentaSeleccionada?.cancel()
                        jobVentaSeleccionada = null
                        return@collect
                    }

                    val evaluacionPlazo = ReglaPlazoDevolucion.evaluar(ventaFresca, _uiState.value.plazoDiasDevolucion)
                    if (!evaluacionPlazo.dentroDePlazo) {
                        _uiState.update {
                            it.copy(
                                ventaSeleccionada = null,
                                itemsSeleccionados = emptyMap(),
                                condicionesPorItem = emptyMap(),
                                error = evaluacionPlazo.mensajeBloqueo
                            )
                        }
                        jobVentaSeleccionada?.cancel()
                        jobVentaSeleccionada = null
                        return@collect
                    }

                    if (ventaFresca.estado == Venta.ESTADO_ANULADA) {
                        _uiState.update {
                            it.copy(
                                ventaSeleccionada = null,
                                itemsSeleccionados = emptyMap(),
                                condicionesPorItem = emptyMap(),
                                error = "La venta '${ventaFresca.numeroCompleto}' fue anulada desde otra terminal."
                            )
                        }
                        jobVentaSeleccionada?.cancel()
                        jobVentaSeleccionada = null
                        return@collect
                    }

                    if (ventaFresca.estado == Venta.ESTADO_DEVOLUCION_TOTAL) {
                        _uiState.update {
                            it.copy(
                                ventaSeleccionada = null,
                                itemsSeleccionados = emptyMap(),
                                condicionesPorItem = emptyMap(),
                                error = "La venta '${ventaFresca.numeroCompleto}' ya fue devuelta en su totalidad desde otra terminal."
                            )
                        }
                        jobVentaSeleccionada?.cancel()
                        jobVentaSeleccionada = null
                        return@collect
                    }

                    _uiState.update { estadoPrevio ->
                        val nuevoMapa = mutableMapOf<String, Int>()
                        var huboAjuste = false
                        estadoPrevio.itemsSeleccionados.forEach { (clave, cantActual) ->
                            val itemVivo = ventaFresca.items.firstOrNull { "${it.productoId}_${it.presentacionId}" == clave }
                            if (itemVivo != null && itemVivo.cantidadDevolvible > 0) {
                                val cantAjustada = cantActual.coerceIn(1, itemVivo.cantidadDevolvible)
                                nuevoMapa[clave] = cantAjustada
                                if (cantAjustada != cantActual) huboAjuste = true
                            } else {
                                huboAjuste = true
                            }
                        }

                        val avisoAjuste = if (huboAjuste && estadoPrevio.itemsSeleccionados.isNotEmpty()) {
                            "Las cantidades devolvibles se actualizaron en tiempo real por movimientos en otra terminal."
                        } else estadoPrevio.error

                        estadoPrevio.copy(
                            ventaSeleccionada = ventaFresca,
                            itemsSeleccionados = nuevoMapa,
                            error = avisoAjuste
                        )
                    }
                }
        }
    }

    fun limpiarSeleccionVenta() {
        if (_uiState.value.procesandoDevolucion || _uiState.value.procesandoCambio) return
        jobVentaSeleccionada?.cancel()
        jobVentaSeleccionada = null
        jobBusquedaCambio?.cancel()
        moldesCambio.clear()
        _uiState.update {
            it.copy(
                ventaSeleccionada = null,
                itemsSeleccionados = emptyMap(),
                condicionesPorItem = emptyMap(),
                motivo = "",
                idempotenciaIdActual = "",
                itemsNuevos = emptyList(),
                busquedaCambio = "",
                resultadosCambio = emptyList(),
                busquedaCambioTruncada = false,
                presentacionesExpandidas = emptySet(),
                metodoNuevoId = "",
                idemCambioActual = "",
                mostrarRevisionFinal = false,
                confirmandoDescarte = false,
                avisoImpresion = null,
                error = null
            )
        }
    }

    // ───────────────────────────── SELECCIÓN DE ÍTEMS Y CONDICIONES ─────────────────────────────

    fun toggleItem(item: ItemVenta, seleccionado: Boolean) {
        if (_uiState.value.procesandoDevolucion || _uiState.value.procesandoCambio) return
        val (nuevoMapa, nuevasConds) = GestorSeleccionDevolucion.toggleItem(
            _uiState.value.itemsSeleccionados,
            _uiState.value.condicionesPorItem,
            item,
            seleccionado
        )
        _uiState.update { it.copy(itemsSeleccionados = nuevoMapa, condicionesPorItem = nuevasConds) }
    }

    fun setCondicionItem(item: ItemVenta, condicion: String) {
        if (_uiState.value.procesandoDevolucion || _uiState.value.procesandoCambio) return
        val nuevasConds = GestorSeleccionDevolucion.setCondicion(
            _uiState.value.itemsSeleccionados,
            _uiState.value.condicionesPorItem,
            item,
            condicion
        )
        _uiState.update { it.copy(condicionesPorItem = nuevasConds) }
    }

    fun setCantidadItem(item: ItemVenta, cantidad: Int) {
        if (_uiState.value.procesandoDevolucion || _uiState.value.procesandoCambio) return
        val (nuevoMapa, nuevasConds) = GestorSeleccionDevolucion.setCantidad(
            _uiState.value.itemsSeleccionados,
            _uiState.value.condicionesPorItem,
            item,
            cantidad
        )
        _uiState.update { it.copy(itemsSeleccionados = nuevoMapa, condicionesPorItem = nuevasConds) }
    }

    fun setMotivo(motivo: String) {
        if (_uiState.value.procesandoDevolucion || _uiState.value.procesandoCambio) return
        _uiState.update { it.copy(motivo = motivo) }
    }

    fun setMetodoReembolso(instanciaId: String) {
        if (_uiState.value.procesandoDevolucion || _uiState.value.procesandoCambio) return
        val instancia = _uiState.value.metodosPagoDisponibles.firstOrNull { it.id == instanciaId }
        if (instancia != null && instancia.tipoId == "TARJETA_POS") return
        _uiState.update { it.copy(instanciaReembolsoId = instanciaId) }
    }

    // ───────────────────────────── REGISTRO DE DEVOLUCIÓN (ATÓMICO) ─────────────────────────────

    /** Abre la hoja de revisión previa. Nada se ejecuta aquí: el SÍ ejecuta. */
    fun solicitarRevision() {
        val estado = _uiState.value
        if (estado.procesandoDevolucion || estado.procesandoCambio) return
        val venta = estado.ventaSeleccionada
        if (venta == null && estado.cambioPendiente == null) return
        val evalPlazo = venta?.let { ReglaPlazoDevolucion.evaluar(it, estado.plazoDiasDevolucion) }
        if (evalPlazo != null && !evalPlazo.dentroDePlazo) {
            _uiState.update { it.copy(error = evalPlazo.mensajeBloqueo) }
            return
        }
        if (!estado.puedeRegistrarDevolucion && !estado.puedeConfirmarCambio && estado.cambioPendiente == null) {
            val eval = gestorReembolso.evaluarAprobacion(estado)
            if (eval is GestorReembolsoDevolucion.EvaluacionDevolucion.Bloqueado) {
                _uiState.update { it.copy(error = eval.razon) }
                return
            }
        }
        _uiState.update { it.copy(mostrarRevisionFinal = true) }
    }

    fun solicitarDescartePendiente() {
        if (_uiState.value.procesandoCambio || _uiState.value.procesandoDevolucion) return
        if (_uiState.value.cambioPendiente == null) return
        _uiState.update { it.copy(confirmandoDescarte = true, mostrarRevisionFinal = true) }
    }

    fun cerrarRevision() {
        _uiState.update { it.copy(mostrarRevisionFinal = false, confirmandoDescarte = false) }
    }

    fun confirmarDevolucion(context: Context? = null) {
        val estado = _uiState.value
        if (estado.procesandoDevolucion) return
        val venta = estado.ventaSeleccionada ?: return
        val evalPlazo = ReglaPlazoDevolucion.evaluar(venta, estado.plazoDiasDevolucion)
        if (!evalPlazo.dentroDePlazo) {
            _uiState.update { it.copy(error = evalPlazo.mensajeBloqueo) }
            return
        }

        viewModelScope.launch {
            when (val evaluacion = gestorReembolso.evaluarAprobacion(estado)) {
                is GestorReembolsoDevolucion.EvaluacionDevolucion.Bloqueado -> {
                    _uiState.update { it.copy(error = evaluacion.razon) }
                }
                is GestorReembolsoDevolucion.EvaluacionDevolucion.ProcederDirecto -> {
                    val tipoReembolso = estado.instanciaReembolsoSeleccionada?.tipoId ?: "EFECTIVO"
                    val params = ConstructorCambio.paramsDevolucion(
                        venta,
                        estado.itemsSeleccionados,
                        estado.condicionesPorItem
                    )
                    ejecutarDevolucion(venta, params, tipoReembolso, context)
                }
            }
        }
    }

    private fun ejecutarDevolucion(
        venta: Venta,
        params: List<com.app.administradorfarmadon.ventas.compartido.modelo.ItemDevolucionParam>,
        tipoReembolso: String,
        context: Context? = null
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(procesandoDevolucion = true, error = null) }
            val estado = _uiState.value

            val res = gestorEjecucion.ejecutarDevolucion(
                ventaId = venta.id,
                params = params,
                motivo = estado.motivo,
                tipoReembolso = tipoReembolso,
                idempotenciaId = estado.idempotenciaIdActual
            )

            res.onSuccess { dev ->
                jobVentaSeleccionada?.cancel()
                jobVentaSeleccionada = null
                _uiState.update {
                    it.copy(
                        procesandoDevolucion = false,
                        ventaSeleccionada = null,
                        itemsSeleccionados = emptyMap(),
                        condicionesPorItem = emptyMap(),
                        motivo = "",
                        idempotenciaIdActual = "",
                        mostrarRevisionFinal = false,
                        mensajeExito = buildString {
                            append("Nota de crédito ${dev.numeroCompleto.ifBlank { dev.id }} registrada. Reembolso de ${try { SessionManager.monedaSimbolo.ifBlank { "S/" } } catch (_: Exception) { "S/" }} ${String.format(Locale.US, "%.2f", dev.montoReembolso)} por ${dev.metodoReembolso}.")
                            append(detalleMerma(dev))
                        }
                    )
                }
                dispararImpresionDevolucion(context, dev, venta.cliente, venta.simbolo)
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                _uiState.update {
                    it.copy(
                        procesandoDevolucion = false,
                        error = diag.mensajeCompleto()
                    )
                }
            }
        }
    }

    /**
     * Detalle veraz de lo que no volvió al lote (Fase 11): viaja en el mensaje
     * de éxito de la Franja de Estado, no en un diálogo aparte.
     */
    private fun detalleMerma(dev: DevolucionVenta): String = buildString {
        val merma = dev.cantidadMerma()
        if (merma > 0) append(" $merma unidad(es) a merma: no volvieron al lote.")
        if (dev.productosSinRestitucion.isNotEmpty()) {
            append(" Sin restitución: ${dev.productosSinRestitucion.take(2).joinToString(", ")}.")
        }
    }

    // ───────────────────────────── ACTO DE CAMBIO (NC + VENTA NUEVA) ─────────────────────────────

    fun onBusquedaCambioChange(texto: String) {
        if (_uiState.value.procesandoCambio || _uiState.value.procesandoDevolucion) return
        _uiState.update { it.copy(busquedaCambio = texto) }
        jobBusquedaCambio?.cancel()
        if (texto.trim().isBlank()) {
            _uiState.update { it.copy(buscandoCambio = false, resultadosCambio = emptyList(), busquedaCambioTruncada = false) }
            return
        }
        jobBusquedaCambio = viewModelScope.launch {
            delay(300)
            _uiState.update { it.copy(buscandoCambio = true) }
            try {
                val farmaciaId = SessionManager.clienteIdGarantizado
                val sucursalId = SessionManager.sucursalIdEfectiva
                if (farmaciaId.isBlank() || sucursalId.isBlank()) {
                    _uiState.update { it.copy(buscandoCambio = false, resultadosCambio = emptyList()) }
                    return@launch
                }
                val res = inventarioRepository.buscarTodoLoQueCoincida(
                    farmaciaId = farmaciaId,
                    sucursalId = sucursalId,
                    texto = texto,
                    maximoResultados = 300
                )
                res.productos.forEach { moldesCambio[it.indice] = it }
                _uiState.update {
                    it.copy(
                        buscandoCambio = false,
                        resultadosCambio = res.productos,
                        busquedaCambioTruncada = res.truncada,
                        error = null
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e(TAG, "Error buscando productos para cambio: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        buscandoCambio = false,
                        resultadosCambio = emptyList(),
                        error = e.message ?: "Error al buscar producto"
                    )
                }
            }
        }
    }

    fun limpiarBusquedaCambio() {
        jobBusquedaCambio?.cancel()
        _uiState.update { it.copy(busquedaCambio = "", buscandoCambio = false, resultadosCambio = emptyList(), busquedaCambioTruncada = false) }
    }

    fun togglePresentaciones(productoId: String) {
        if (_uiState.value.procesandoDevolucion || _uiState.value.procesandoCambio) return
        val actual = _uiState.value.presentacionesExpandidas
        _uiState.update {
            it.copy(
                presentacionesExpandidas = if (actual.contains(productoId)) actual - productoId else actual + productoId
            )
        }
    }

    fun agregarItemNuevo(producto: MoldeProductos, presentacion: PresentacionProducto) {
        if (_uiState.value.procesandoCambio || _uiState.value.procesandoDevolucion) return
        val simPrecio = try { SessionManager.monedaSimbolo.ifBlank { "S/" } } catch (_: Exception) { "S/" }
        val eval = ReglaCambioPos.evaluar(producto, presentacion, simPrecio)
        if (!eval.sePuedeAgregar) {
            _uiState.update { it.copy(error = eval.mensajeHumano) }
            return
        }
        val maxDisponible = eval.stockVendible
        if (maxDisponible <= 0) {
            _uiState.update { it.copy(error = "El producto '${producto.nombre}' no cuenta con stock disponible en lotes vigentes.") }
            return
        }
        moldesCambio[producto.indice] = producto
        val actual = _uiState.value.itemsNuevos.toMutableList()
        val idx = actual.indexOfFirst { it.productoId == producto.indice && it.presentacionId == presentacion.presentacionId }
        if (idx >= 0) {
            val previo = actual[idx]
            val nuevaCant = (previo.cantidad + 1).coerceAtMost(maxDisponible)
            if (nuevaCant == previo.cantidad) {
                _uiState.update { it.copy(error = "Solo quedan $maxDisponible ${presentacion.nombre} disponibles en stock.") }
                return
            }
            actual[idx] = previo.copy(cantidad = nuevaCant)
        } else {
            actual.add(
                ItemCambioNuevo(
                    productoId = producto.indice,
                    nombreProducto = producto.nombre,
                    presentacionId = presentacion.presentacionId,
                    presentacionNombre = presentacion.nombre,
                    cantidad = 1,
                    precioUnitario = presentacion.precioventa,
                    requiereReceta = producto.requiereReceta,
                    recetaVerificada = false,
                    unidadesPorPresentacion = producto.fisicoPorUnidadDePresentacion(presentacion.presentacionId)
                )
            )
        }
        _uiState.update { it.copy(itemsNuevos = actual, error = null) }
    }

    fun setCantidadNuevo(productoId: String, presentacionId: String, cantidad: Int) {
        if (_uiState.value.procesandoCambio || _uiState.value.procesandoDevolucion) return
        val actual = _uiState.value.itemsNuevos.toMutableList()
        val idx = actual.indexOfFirst { it.productoId == productoId && it.presentacionId == presentacionId }
        if (idx < 0) return
        if (cantidad <= 0) {
            actual.removeAt(idx)
        } else {
            val molde = moldesCambio[productoId]
                ?: run {
                    _uiState.update { it.copy(error = "Vuelve a buscar el producto para verificar stock.") }
                    return
                }
            val pres = molde.presentaciones.firstOrNull { it.presentacionId == presentacionId }
                ?: run {
                    _uiState.update { it.copy(error = "Presentación no encontrada en producto.") }
                    return
                }
            val simPrecio = try { SessionManager.monedaSimbolo.ifBlank { "S/" } } catch (_: Exception) { "S/" }
            val eval = ReglaCambioPos.evaluar(molde, pres, simPrecio)
            val maximo = eval.stockVendible
            if (cantidad > maximo) {
                _uiState.update { it.copy(error = "Solo quedan $maximo disponibles en stock.") }
                return
            }
            actual[idx] = actual[idx].copy(cantidad = cantidad)
        }
        _uiState.update { it.copy(itemsNuevos = actual, error = null) }
    }

    fun quitarItemNuevo(productoId: String, presentacionId: String) {
        if (_uiState.value.procesandoCambio || _uiState.value.procesandoDevolucion) return
        _uiState.update {
            it.copy(itemsNuevos = it.itemsNuevos.filterNot { i -> i.productoId == productoId && i.presentacionId == presentacionId })
        }
    }

    fun toggleRecetaNuevo(productoId: String, presentacionId: String, verificada: Boolean) {
        if (_uiState.value.procesandoCambio || _uiState.value.procesandoDevolucion) return
        _uiState.update { estado ->
            estado.copy(
                itemsNuevos = estado.itemsNuevos.map { i ->
                    if (i.productoId == productoId && i.presentacionId == presentacionId && i.requiereReceta) {
                        i.copy(recetaVerificada = verificada)
                    } else i
                }
            )
        }
    }

    fun setMetodoNuevo(instanciaId: String) {
        if (_uiState.value.procesandoCambio || _uiState.value.procesandoDevolucion) return
        _uiState.update { it.copy(metodoNuevoId = instanciaId) }
    }

    fun confirmarCambio(context: Context? = null) {
        val estado = _uiState.value
        if (estado.procesandoCambio || estado.procesandoDevolucion) return

        val validacionBase = gestorReembolso.validarPrecondiciones(estado)
        if (validacionBase.isFailure) {
            _uiState.update { it.copy(error = validacionBase.exceptionOrNull()?.message) }
            return
        }

        val venta = estado.ventaSeleccionada ?: return
        val evalPlazo = ReglaPlazoDevolucion.evaluar(venta, estado.plazoDiasDevolucion)
        if (!evalPlazo.dentroDePlazo) {
            _uiState.update { it.copy(error = evalPlazo.mensajeBloqueo) }
            return
        }

        if (estado.itemsNuevos.isEmpty()) {
            _uiState.update { it.copy(error = "Elige qué producto(s) se lleva el cliente a cambio.") }
            return
        }
        if (!estado.recetaNuevosOk) {
            _uiState.update { it.copy(error = "Marca la receta como verificada en cada producto nuevo que la requiere.") }
            return
        }
        val metodoNuevo = estado.metodoNuevoSeleccionado
        if (metodoNuevo == null) {
            _uiState.update { it.copy(error = "Elige el método con que se cobra lo nuevo.") }
            return
        }
        val params = ConstructorCambio.paramsDevolucion(venta, estado.itemsSeleccionados, estado.condicionesPorItem)
        if (params.isEmpty()) {
            _uiState.update { it.copy(error = "No hay productos seleccionados para devolver.") }
            return
        }
        val itemsVenta = ConstructorCambio.itemsVentaNuevos(estado.itemsNuevos)
        val totalNuevo = estado.totalNuevos
        val pagos = ConstructorCambio.pagosNuevos(estado.metodoNuevoSeleccionado, totalNuevo)
        if (pagos.isEmpty()) {
            _uiState.update { it.copy(error = "Elige el método con que se cobra lo nuevo.") }
            return
        }

        val metodoInstancia = estado.instanciaReembolsoSeleccionada
        val tipoReembolso = metodoInstancia?.tipoId ?: "EFECTIVO"
        val idemDev = estado.idempotenciaIdActual.ifBlank { "dev_${UUID.randomUUID()}" }
        val idemVenta = estado.idemCambioActual.ifBlank { "v_${UUID.randomUUID()}" }
        val confirmaReceta = estado.recetaNuevosOk && estado.itemsNuevos.any { it.requiereReceta }
        val recetaPor = if (confirmaReceta) SessionManager.nombreUsuario else ""
        val recetaEnMs = if (confirmaReceta) HoraServidor.ahoraMs() else 0L

        _uiState.update { it.copy(idemCambioActual = idemVenta) }

        viewModelScope.launch {
            _uiState.update { it.copy(procesandoCambio = true, error = null) }

            val res = gestorEjecucion.ejecutarCambio(
                venta = venta,
                itemsADevolver = params,
                motivo = estado.motivo,
                tipoReembolso = tipoReembolso,
                idemDevolucion = idemDev,
                itemsNuevos = itemsVenta,
                pagosNuevos = pagos,
                idemVentaNueva = idemVenta,
                confirmoRecetaNueva = estado.recetaNuevosOk,
                recetaVerificadaPor = recetaPor,
                recetaVerificadaEnMs = recetaEnMs
            )

            res.onSuccess { cambio ->
                if (cambio.ventaNueva != null) {
                    jobVentaSeleccionada?.cancel()
                    jobVentaSeleccionada = null
                    moldesCambio.clear()
                    _uiState.update {
                        it.copy(
                            procesandoCambio = false,
                            cambioPendiente = null,
                            ventaSeleccionada = null,
                            itemsSeleccionados = emptyMap(),
                            condicionesPorItem = emptyMap(),
                            motivo = "",
                            idempotenciaIdActual = "",
                            idemCambioActual = "",
                            itemsNuevos = emptyList(),
                            busquedaCambio = "",
                            resultadosCambio = emptyList(),
                            mensajeExito = "Cambio completo: NC ${cambio.devolucion.numeroCompleto} + ${cambio.ventaNueva.numeroCompleto}." + detalleMerma(cambio.devolucion)
                        )
                    }
                    dispararImpresionCambio(context, cambio.devolucion, cambio.ventaNueva, venta.cliente, venta.simbolo)
                    verificarCambiosPendientes()
                } else {
                    _uiState.update {
                        it.copy(
                            procesandoCambio = false,
                            cambioPendiente = CambioPendienteUi(
                                devolucion = cambio.devolucion,
                                itemsNuevos = estado.itemsNuevos,
                                cliente = venta.cliente,
                                idemVentaNueva = idemVenta,
                                confirmoReceta = estado.recetaNuevosOk,
                                errorVenta = cambio.errorVentaPendiente
                            ),
                            error = "Nota ${cambio.devolucion.numeroCompleto} emitida, pero la venta nueva falló: ${cambio.errorVentaPendiente}. Puedes completarla sin repetir la devolución."
                        )
                    }
                }
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                _uiState.update {
                    it.copy(
                        procesandoCambio = false,
                        error = diag.mensajeCompleto()
                    )
                }
            }
        }
    }

    fun completarVentaPendiente(context: Context? = null) {
        val pendiente = _uiState.value.cambioPendiente ?: return
        val estado = _uiState.value
        if (estado.procesandoCambio || estado.procesandoDevolucion) return

        val checkTurno = com.app.administradorfarmadon.ventas.compartido.logica.ReglaBloqueoTurnoCaja.validarOperacionMutante(
            estado.estadoCaja,
            "cobrar o registrar ventas",
            SessionManager.idCajera
        )
        if (checkTurno.isFailure) {
            _uiState.update { it.copy(error = checkTurno.exceptionOrNull()?.message) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(procesandoCambio = true, error = null) }
            val fuenteNuevos = if (pendiente.itemsNuevos.isNotEmpty()) pendiente.itemsNuevos else _uiState.value.itemsNuevos
            if (fuenteNuevos.isEmpty()) {
                _uiState.update {
                    it.copy(procesandoCambio = false, error = "Elige qué se lleva el cliente.")
                }
                return@launch
            }
            val itemsVenta = ConstructorCambio.itemsVentaNuevos(fuenteNuevos)
            val totalNuevo = kotlin.math.round(fuenteNuevos.sumOf { it.subtotal } * 100.0) / 100.0
            val pagos = ConstructorCambio.pagosNuevos(_uiState.value.metodoNuevoSeleccionado, totalNuevo)
            if (pagos.isEmpty()) {
                _uiState.update {
                    it.copy(procesandoCambio = false, error = "El método de cobro ya no está activo. Elige otro en el cambio.")
                }
                return@launch
            }
            val confirmoReceta = if (pendiente.itemsNuevos.isNotEmpty()) pendiente.confirmoReceta else _uiState.value.recetaNuevosOk

            val res = gestorEjecucion.completarVentaPendiente(
                devolucionId = pendiente.devolucion.id,
                devolucionNumero = pendiente.devolucion.numeroCompleto,
                itemsNuevos = itemsVenta,
                clienteNuevo = pendiente.cliente,
                pagosNuevos = pagos,
                idemVentaNueva = pendiente.idemVentaNueva,
                confirmoRecetaNueva = confirmoReceta
            )

            res.onSuccess { venta ->
                moldesCambio.clear()
                _uiState.update {
                    it.copy(
                        procesandoCambio = false,
                        cambioPendiente = null,
                        ventaSeleccionada = null,
                        itemsSeleccionados = emptyMap(),
                        condicionesPorItem = emptyMap(),
                        motivo = "",
                        idempotenciaIdActual = "",
                        idemCambioActual = "",
                        itemsNuevos = emptyList(),
                        mensajeExito = "Venta del cambio completada: ${venta.numeroCompleto}." + detalleMerma(pendiente.devolucion)
                    )
                }
                dispararImpresionTicketVenta(context, venta)
                verificarCambiosPendientes()
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                _uiState.update {
                    it.copy(
                        procesandoCambio = false,
                        cambioPendiente = pendiente.copy(errorVenta = diag.mensajeCompleto()),
                        error = diag.mensajeCompleto()
                    )
                }
            }
        }
    }

    // ───────────────────────────── IMPRESIÓN TÉRMICA ESC/POS ─────────────────────────────

    private fun avisarFalloImpresion(que: String, err: Throwable?) {
        val msg = if (ImpresionTickets.esSinImpresora(err)) {
            ImpresionTickets.mensajeSinPrefijo(err)
        } else {
            val base = que.ifBlank { "No se pudo imprimir el comprobante." }
            val causa = err?.message.orEmpty()
            val detalle = if (causa.isNotBlank()) " Causa: $causa." else ""
            "$base$detalle Reimprímelo desde Ventas del Día."
        }
        _uiState.update { st ->
            val actual = st.avisoImpresion
            val acumulado = if (actual.isNullOrBlank()) msg else "$actual\n$msg"
            st.copy(avisoImpresion = acumulado)
        }
    }

    private fun dispararImpresionDevolucion(
        context: Context?,
        devolucion: DevolucionVenta,
        cliente: ClienteDeVenta,
        simboloMoneda: String
    ) {
        if (context == null) return
        val ctxApp = context.applicationContext
        val ticketConfig = _uiState.value.posConfig.ticket
        viewModelScope.launch(Dispatchers.IO) {
            val emisorRes = ventasRepository.obtenerEmisor()
            val emisor = emisorRes.getOrNull()
            if (emisor == null) {
                Log.w(TAG, "No se pudo obtener datos del emisor para imprimir constancia de devolución")
                avisarFalloImpresion("No se pudo obtener datos del emisor para imprimir constancia de devolución.", emisorRes.exceptionOrNull())
                return@launch
            }
            ImpresionTickets.imprimirNotaCredito(
                context = ctxApp,
                devolucion = devolucion,
                emisor = emisor,
                cliente = cliente,
                copias = ticketConfig.copias,
                simboloMoneda = simboloMoneda,
                pie = ticketConfig.pie
            ).onFailure { err ->
                avisarFalloImpresion("No se pudo imprimir la nota de crédito.", err)
            }
        }
    }

    private fun dispararImpresionCambio(
        context: Context?,
        devolucion: DevolucionVenta,
        ventaNueva: Venta,
        cliente: ClienteDeVenta,
        simboloMoneda: String
    ) {
        if (context == null) return
        val ctxApp = context.applicationContext
        val ticketConfig = _uiState.value.posConfig.ticket
        viewModelScope.launch(Dispatchers.IO) {
            val emisorRes = ventasRepository.obtenerEmisor()
            val emisor = emisorRes.getOrNull()
            if (emisor == null) {
                Log.w(TAG, "No se pudo obtener datos del emisor para imprimir")
                avisarFalloImpresion("No se pudo obtener datos del emisor para imprimir.", emisorRes.exceptionOrNull())
                return@launch
            }
            // 1. Imprime Nota de Crédito
            ImpresionTickets.imprimirNotaCredito(
                context = ctxApp,
                devolucion = devolucion,
                emisor = emisor,
                cliente = cliente,
                copias = ticketConfig.copias,
                simboloMoneda = simboloMoneda,
                pie = ticketConfig.pie
            ).onFailure { err ->
                avisarFalloImpresion("No se pudo imprimir la nota de crédito del cambio.", err)
            }
            // 2. Imprime Ticket de Venta Nueva
            val tieneEfectivo = ventaNueva.pagos.any { it.tipoId.equals("EFECTIVO", ignoreCase = true) }
            val pulsoCajon = ticketConfig.abrirCajonConEfectivo && tieneEfectivo
            ImpresionTickets.imprimir(
                context = ctxApp,
                venta = ventaNueva,
                emisor = emisor,
                copias = ticketConfig.copias,
                pie = ticketConfig.pie,
                pulsoCajon = pulsoCajon
            ).onFailure { err ->
                avisarFalloImpresion("No se pudo imprimir el ticket de la nueva venta.", err)
            }
        }
    }

    private fun dispararImpresionTicketVenta(
        context: Context?,
        ventaNueva: Venta
    ) {
        if (context == null) return
        val ctxApp = context.applicationContext
        val ticketConfig = _uiState.value.posConfig.ticket
        val tieneEfectivo = ventaNueva.pagos.any { it.tipoId.equals("EFECTIVO", ignoreCase = true) }
        val pulsoCajon = ticketConfig.abrirCajonConEfectivo && tieneEfectivo
        viewModelScope.launch(Dispatchers.IO) {
            val emisorRes = ventasRepository.obtenerEmisor()
            val emisor = emisorRes.getOrNull()
            if (emisor == null) {
                Log.w(TAG, "No se pudo obtener datos del emisor para imprimir comprobante de venta nueva")
                avisarFalloImpresion("No se pudo obtener datos del emisor para imprimir comprobante de venta nueva.", emisorRes.exceptionOrNull())
                return@launch
            }
            ImpresionTickets.imprimir(
                context = ctxApp,
                venta = ventaNueva,
                emisor = emisor,
                copias = ticketConfig.copias,
                pie = ticketConfig.pie,
                pulsoCajon = pulsoCajon
            ).onFailure { err ->
                avisarFalloImpresion("No se pudo imprimir el comprobante de venta.", err)
            }
        }
    }

    fun descartarCambioPendiente() {
        if (_uiState.value.procesandoCambio) return
        val devId = _uiState.value.cambioPendiente?.devolucion?.id.orEmpty()
        if (devId.isBlank()) {
            _uiState.update {
                it.copy(
                    cambioPendiente = null,
                    itemsNuevos = emptyList(),
                    busquedaCambio = "",
                    resultadosCambio = emptyList(),
                    busquedaCambioTruncada = false,
                    presentacionesExpandidas = emptySet(),
                    metodoNuevoId = "",
                    idemCambioActual = "",
                    confirmandoDescarte = false,
                    mostrarRevisionFinal = false,
                    error = null
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(procesandoCambio = true, error = null) }
            val res = gestorEjecucion.desvincularCambio(devId)
            res.onSuccess {
                _uiState.update {
                    it.copy(
                        procesandoCambio = false,
                        cambioPendiente = null,
                        itemsNuevos = emptyList(),
                        busquedaCambio = "",
                        resultadosCambio = emptyList(),
                        busquedaCambioTruncada = false,
                        presentacionesExpandidas = emptySet(),
                        metodoNuevoId = "",
                        idemCambioActual = "",
                        confirmandoDescarte = false,
                        mostrarRevisionFinal = false,
                        error = null,
                        mensajeExito = "Quedó como reembolso simple: la nota de crédito sigue válida."
                    )
                }
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                _uiState.update {
                    it.copy(
                        procesandoCambio = false,
                        confirmandoDescarte = false,
                        mostrarRevisionFinal = false,
                        error = "No se pudo descartar el cambio pendiente: ${diag.mensajeCompleto()}"
                    )
                }
            }
        }
    }

    fun continuarCambioServidor(dev: DevolucionVenta) {
        if (_uiState.value.procesandoCambio || _uiState.value.procesandoDevolucion) return
        viewModelScope.launch {
            _uiState.update { it.copy(error = null, mensajeExito = "Buscando la venta origen de la NC ${dev.numeroCompleto}…") }
            val res = ventasRepository.buscarVentaPorNumero(dev.numeroVenta)
            res.onSuccess { lista ->
                val venta = lista.firstOrNull { it.id == dev.ventaId } ?: lista.firstOrNull()
                if (venta == null) {
                    _uiState.update {
                        it.copy(error = "No se encontró la venta origen ${dev.numeroVenta} para completar el cambio.")
                    }
                    return@onSuccess
                }
                jobVentaSeleccionada?.cancel()
                jobVentaSeleccionada = null
                _uiState.update {
                    it.copy(
                        ventaSeleccionada = null,
                        itemsSeleccionados = emptyMap(),
                        condicionesPorItem = emptyMap(),
                        motivo = "",
                        cambioPendiente = CambioPendienteUi(
                            devolucion = dev,
                            itemsNuevos = emptyList(),
                            cliente = venta.cliente,
                            idemVentaNueva = dev.ventaNuevaId.ifBlank { "v_${UUID.randomUUID()}" },
                            confirmoReceta = false,
                            errorVenta = "Pendiente desde antes: elige qué se lleva y confirma."
                        ),
                        mensajeExito = null,
                        error = null
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(error = "No se pudo retomar el cambio: ${err.message}") }
            }
        }
    }

    fun verificarCambiosPendientes() {
        viewModelScope.launch {
            val res = gestorEjecucion.consultarCambiosPendientes()
            res.onSuccess { pendientes ->
                _uiState.update { it.copy(cambiosPendientesServidor = pendientes) }
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                _uiState.update { it.copy(error = diag.mensajeCompleto()) }
            }
        }
    }

    fun limpiarMensajes() {
        _uiState.update { it.copy(error = null, mensajeExito = null) }
    }

    fun limpiarNotificaciones() {
        _uiState.update { it.copy(error = null, mensajeExito = null) }
    }

    fun limpiarAvisoImpresion() {
        _uiState.update { it.copy(avisoImpresion = null) }
    }

    override fun onCleared() {
        super.onCleared()
        jobVentaSeleccionada?.cancel()
        jobBusqueda?.cancel()
        jobBusquedaCambio?.cancel()
        observadoresJobs.forEach { it.cancel() }
        observadoresJobs.clear()
        sucursalObserverJob?.cancel()
    }
}
