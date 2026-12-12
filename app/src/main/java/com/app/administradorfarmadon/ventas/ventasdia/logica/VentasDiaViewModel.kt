package com.app.administradorfarmadon.ventas.ventasdia.logica

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.ventas.compartido.datos.CajaRepository
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.logica.DiagnosticoOperacionPos
import com.app.administradorfarmadon.ventas.compartido.logica.VerdadPapel
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.ventasdia.anulacion.logica.GestorAnulacionVentaDia
import com.app.administradorfarmadon.ventas.ventasdia.detalle.logica.GestorDetalleVentaDia
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Date

/**
 * ViewModel orquestador para Ventas del Día (R4, R6, R8, R14).
 * Responsabilidad única: Coordinar la escucha viva de Firestore y delegar
 * el filtrado, impresión y anulación a sus respectivos gestores de subdominio.
 */
class VentasDiaViewModel @JvmOverloads constructor(
    private val ventasRepository: VentasRepository = VentasRepository(),
    private val cajaRepository: CajaRepository = CajaRepository(),
    private val gestorDetalle: GestorDetalleVentaDia = GestorDetalleVentaDia(ventasRepository),
    private val gestorAnulacion: GestorAnulacionVentaDia = GestorAnulacionVentaDia(ventasRepository)
) : ViewModel() {

    companion object {
        private const val TAG = "VentasDiaViewModel"

        /** Modo Anular: revierte stock y caja con su NC/baja. */
        const val MODO_ANULAR = 0

        /** Modo Corregir: NC/baja + nuevo comprobante, sin tocar stock ni caja. */
        const val MODO_CORREGIR = 1
    }

    private val _uiState = MutableStateFlow(VentasDiaUiState())
    val uiState: StateFlow<VentasDiaUiState> = _uiState.asStateFlow()

    private var jobObservador: Job? = null
    private var sucursalObserverJob: Job? = null
    private var diaObservado: String = ""

    init {
        observarCambiosDeSucursal()
    }

    private fun observarCambiosDeSucursal() {
        sucursalObserverJob?.cancel()
        sucursalObserverJob = viewModelScope.launch {
            var ultimaSucursal: String? = null
            var ultimoCajero: String? = null
            combine(
                SessionManager.sucursalFlow,
                SessionManager.cajeroFlow
            ) { suc, caj -> suc to caj }
                .collect { (sucursal, cajero) ->
                    if (sucursal != ultimaSucursal || cajero != ultimoCajero) {
                        ultimaSucursal = sucursal
                        ultimoCajero = cajero
                        _uiState.update {
                            it.copy(
                                ventas = emptyList(),
                                devolucionesDia = emptyList(),
                                ventaSeleccionada = null,
                                cargando = true
                            )
                        }
                        reconectar()
                    }
                }
        }
    }

    fun reconectarSiCambioDia() {
        val hoy = diaClaveHoy()
        if (hoy.isNotBlank() && hoy == diaObservado) {
            if (jobObservador?.isActive == true) return
            reconectar()
            return
        }
        if (diaObservado.isBlank() && jobObservador?.isActive == true && hoy.isNotBlank()) {
            diaObservado = hoy
            return
        }
        reconectar()
    }

    fun reconectar() {
        jobObservador?.cancel()
        diaObservado = diaClaveHoy()
        _uiState.update { it.copy(cargando = true, error = null) }

        val cajeroId = SessionManager.idCajera

        jobObservador = viewModelScope.launch {
            combine(
                ventasRepository.observarVentasDelDia(cajeroId),
                ventasRepository.observarDevolucionesDelDia(cajeroId),
                cajaRepository.observarEstadoCaja(cajeroId)
            ) { ventas, devs, estadoCaja -> Triple(ventas, devs, estadoCaja) }
                .catch { err ->
                    Log.e(TAG, "Error observando ventas del día: ${err.message}", err)
                    _uiState.update {
                        it.copy(
                            cargando = false,
                            error = err.message ?: "No se pudieron cargar las ventas del día."
                        )
                    }
                }
                .collect { (listaVentas, listaDevs, estadoCaja) ->
                    _uiState.update { estadoPrevio ->
                        val selActualizada = estadoPrevio.ventaSeleccionada?.let { sel ->
                            listaVentas.firstOrNull { it.id == sel.id }
                        }
                        val anularActualizada = estadoPrevio.ventaAAnular?.let { a ->
                            listaVentas.firstOrNull { it.id == a.id }
                        }
                        // Solo es "otro usuario" si no soy yo quien está ejecutando:
                        // con procesandoAnulacion=true, el actor cierra la hoja
                        // con su propio resultado y el aviso sería falso (R3).
                        val yaAnuladaPorOtro = anularActualizada != null &&
                            anularActualizada.estado == Venta.ESTADO_ANULADA &&
                            !estadoPrevio.procesandoAnulacion
                        val cerrarDialogoAnular = estadoPrevio.mostrarDialogoAnular && yaAnuladaPorOtro
                        val errorNuevo = if (cerrarDialogoAnular && anularActualizada != null) {
                            "La venta '${anularActualizada.numeroCompleto}' ya fue anulada por otro usuario."
                        } else estadoPrevio.error

                        val filtroMetodoVigente = if (estadoPrevio.filtroMetodo != "TODOS") {
                            val metodosAhora = mutableSetOf<String>()
                            listaVentas.filter { it.estado != Venta.ESTADO_ANULADA }.forEach { v ->
                                v.pagos.forEach { metodosAhora.add(it.tipoId.trim().ifBlank { "SIN_ESPECIFICAR" }) }
                            }
                            listaDevs.forEach { metodosAhora.add(it.metodoReembolso.trim().ifBlank { "SIN_ESPECIFICAR" }) }
                            if (estadoPrevio.filtroMetodo in metodosAhora) estadoPrevio.filtroMetodo else "TODOS"
                        } else "TODOS"

                        estadoPrevio.copy(
                            ventas = listaVentas,
                            devolucionesDia = listaDevs,
                            estadoCaja = estadoCaja,
                            cargando = false,
                            ventaSeleccionada = selActualizada,
                            ventaAAnular = if (cerrarDialogoAnular) null else (anularActualizada ?: estadoPrevio.ventaAAnular),
                            mostrarDialogoAnular = if (cerrarDialogoAnular) false else estadoPrevio.mostrarDialogoAnular,
                            error = errorNuevo,
                            filtroMetodo = filtroMetodoVigente
                        )
                    }
                }
        }
    }

    fun seleccionarVenta(venta: Venta?) {
        _uiState.update { it.copy(ventaSeleccionada = venta) }
    }

    fun setFiltroTexto(texto: String) {
        _uiState.update { it.copy(filtroTexto = texto) }
    }

    fun setFiltroEstado(estado: String) {
        _uiState.update { it.copy(filtroEstado = estado) }
    }

    fun setFiltroMetodo(metodo: String) {
        _uiState.update { it.copy(filtroMetodo = metodo) }
    }

    fun abrirDialogoAnular(venta: Venta) {
        val validacion = gestorAnulacion.validarPrecondiciones(uiState.value.estadoCaja, venta)
        if (validacion.isFailure) {
            _uiState.update { it.copy(error = validacion.exceptionOrNull()?.message) }
            return
        }
        _uiState.update {
            it.copy(
                mostrarDialogoAnular = true,
                ventaAAnular = venta,
                modoAnulacion = MODO_ANULAR,
                error = null
            )
        }
    }

    /**
     * Alterna el modo de la hoja entre Anular y Corregir comprobante.
     * Un solo panel ajustable: cero pestañas duplicadas, un solo camino.
     */
    fun setModoAnulacion(modo: Int) {
        _uiState.update { it.copy(modoAnulacion = modo) }
    }

    fun cerrarDialogoAnular() {
        _uiState.update {
            it.copy(
                mostrarDialogoAnular = false,
                ventaAAnular = null,
                modoAnulacion = MODO_ANULAR,
                motivoAnulacionPendiente = ""
            )
        }
    }

    fun anularVenta(ventaId: String, motivo: String) {
        if (uiState.value.procesandoAnulacion) return
        val estadoActual = uiState.value
        val venta = estadoActual.ventas.firstOrNull { it.id == ventaId } ?: return

        val validacion = gestorAnulacion.validarPrecondiciones(estadoActual.estadoCaja, venta)
        if (validacion.isFailure) {
            _uiState.update { it.copy(error = validacion.exceptionOrNull()?.message) }
            return
        }

        viewModelScope.launch {
            when (val evaluacion = gestorAnulacion.evaluarAprobacion(venta, motivo)) {
                is GestorAnulacionVentaDia.EvaluacionAnulacion.Bloqueado -> {
                    _uiState.update { it.copy(error = evaluacion.razon) }
                }
                is GestorAnulacionVentaDia.EvaluacionAnulacion.ProcederDirecto -> {
                    ejecutarAnulacionInterna(ventaId, motivo.trim())
                }
            }
        }
    }

    private fun ejecutarAnulacionInterna(
        ventaId: String,
        motivoLimpio: String
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(procesandoAnulacion = true, error = null) }
            val res = gestorAnulacion.ejecutarAnulacion(ventaId, motivoLimpio)
            res.onSuccess { ventaAnulada ->
                _uiState.update {
                    it.copy(
                        procesandoAnulacion = false,
                        mostrarDialogoAnular = false,
                        ventaAAnular = null,
                        modoAnulacion = MODO_ANULAR,
                        motivoAnulacionPendiente = "",
                        ventaSeleccionada = ventaAnulada,
                        mensajeExito = "Venta ${ventaAnulada.numeroCompleto} anulada correctamente. Stock restituido a sus lotes."
                    )
                }
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                _uiState.update {
                    it.copy(
                        procesandoAnulacion = false,
                        error = diag.mensajeCompleto()
                    )
                }
            }
        }
    }

    /**
     * Ejecuta la corrección: NC/baja del original + nuevo comprobante con los
     * datos corregidos, en una sola transacción idempotente. El éxito deja
     * seleccionado el comprobante nuevo (verdad visible) y cierra la hoja.
     */
    fun corregirVenta(
        ventaId: String,
        motivo: String,
        nuevoTipoComprobante: String,
        nuevoCliente: com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta?,
        nuevoDescuento: Double?
    ) {
        if (uiState.value.procesandoAnulacion) return
        val estadoActual = uiState.value
        val venta = estadoActual.ventas.firstOrNull { it.id == ventaId } ?: return

        val validacion = gestorAnulacion.validarPrecondiciones(estadoActual.estadoCaja, venta)
        if (validacion.isFailure) {
            _uiState.update { it.copy(error = validacion.exceptionOrNull()?.message) }
            return
        }

        viewModelScope.launch {
            when (val evaluacion = gestorAnulacion.evaluarAprobacion(venta, motivo)) {
                is GestorAnulacionVentaDia.EvaluacionAnulacion.Bloqueado -> {
                    _uiState.update { it.copy(error = evaluacion.razon) }
                }
                is GestorAnulacionVentaDia.EvaluacionAnulacion.ProcederDirecto -> {
                    _uiState.update { it.copy(procesandoAnulacion = true, error = null) }
                    val res = gestorAnulacion.ejecutarCorreccion(
                        ventaId = ventaId,
                        motivo = motivo.trim(),
                        nuevoTipoComprobante = nuevoTipoComprobante,
                        nuevoCliente = nuevoCliente,
                        nuevoDescuento = nuevoDescuento
                    )
                    res.onSuccess { ventaNueva ->
                        _uiState.update {
                            it.copy(
                                procesandoAnulacion = false,
                                mostrarDialogoAnular = false,
                                ventaAAnular = null,
                                modoAnulacion = MODO_ANULAR,
                                motivoAnulacionPendiente = "",
                                ventaSeleccionada = ventaNueva,
                                mensajeExito = "Comprobante corregido: ${venta.numeroCompleto} anulada y reemitida como ${ventaNueva.numeroCompleto}. Sin mover stock ni caja."
                            )
                        }
                    }.onFailure { err ->
                        val diag = DiagnosticoOperacionPos.analizar(err)
                        _uiState.update {
                            it.copy(
                                procesandoAnulacion = false,
                                error = diag.mensajeCompleto()
                            )
                        }
                    }
                }
            }
        }
    }

    fun consumirGloboImpresion() {
        _uiState.update { it.copy(eventoGloboImpresion = null) }
    }

    fun cargarDisponibilidadCambioMismoProducto(venta: Venta) {
        _uiState.update {
            it.copy(
                cargandoDisponibilidadCambio = true,
                errorCambioMismoProducto = null,
                loteSalidaCambioMismoProducto = null
            )
        }
        viewModelScope.launch {
            val res = ventasRepository.verificarDisponibilidadCambioMismoProducto(venta)
            res.onSuccess { mapa ->
                _uiState.update {
                    it.copy(
                        cargandoDisponibilidadCambio = false,
                        disponibilidadCambioMismoProducto = mapa
                    )
                }
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                _uiState.update {
                    it.copy(
                        cargandoDisponibilidadCambio = false,
                        errorCambioMismoProducto = diag.mensajeCompleto()
                    )
                }
            }
        }
    }

    fun confirmarCambioMismoProducto(
        ventaId: String,
        item: com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta,
        cantidad: Int,
        condicion: String,
        motivo: String,
        operationId: String
    ) {
        if (_uiState.value.procesandoCambioMismoProducto) return
        _uiState.update {
            it.copy(
                procesandoCambioMismoProducto = true,
                errorCambioMismoProducto = null
            )
        }
        viewModelScope.launch {
            val res = ventasRepository.registrarCambioMismoProducto(
                ventaId = ventaId,
                item = item,
                cantidad = cantidad,
                condicion = condicion,
                motivo = motivo,
                idempotenciaId = operationId
            )
            res.onSuccess { loteSalida ->
                _uiState.update {
                    it.copy(
                        procesandoCambioMismoProducto = false,
                        loteSalidaCambioMismoProducto = loteSalida.ifBlank { "Lote sano" }
                    )
                }
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                _uiState.update {
                    it.copy(
                        procesandoCambioMismoProducto = false,
                        errorCambioMismoProducto = diag.mensajeCompleto()
                    )
                }
            }
        }
    }

    fun limpiarEstadoCambioMismoProducto() {
        _uiState.update {
            it.copy(
                cargandoDisponibilidadCambio = false,
                procesandoCambioMismoProducto = false,
                errorCambioMismoProducto = null,
                loteSalidaCambioMismoProducto = null
            )
        }
    }

    fun precargarCatalogoCambioDiferente() {
        val actual = _uiState.value
        if (actual.catalogoCambioDiferente.isNotEmpty() || actual.cargandoCatalogoCambioDiferente) return
        buscarCatalogoCambioDiferente("")
    }

    fun buscarCatalogoCambioDiferente(consulta: String = "") {
        _uiState.update {
            it.copy(
                cargandoCatalogoCambioDiferente = true,
                errorCambioDiferente = null
            )
        }
        viewModelScope.launch {
            val permitirMenor = ventasRepository.obtenerPermitirCambioMenorValor()
            val res = ventasRepository.buscarCatalogoParaCambio(consulta)
            res.onSuccess { lista ->
                _uiState.update {
                    it.copy(
                        cargandoCatalogoCambioDiferente = false,
                        permitirCambioMenorValorCambioDiferente = permitirMenor,
                        catalogoCambioDiferente = lista
                    )
                }
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                _uiState.update {
                    it.copy(
                        cargandoCatalogoCambioDiferente = false,
                        errorCambioDiferente = diag.mensajeCompleto()
                    )
                }
            }
        }
    }

    fun confirmarCambioProductoDiferente(
        ventaId: String,
        itemDevuelto: com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta,
        cantidadDevuelta: Int,
        condicionEntrada: String,
        motivo: String,
        productosNuevos: List<VentasRepository.ProductoCambioNuevoParam>,
        metodoDiferencia: String,
        operationId: String
    ) {
        if (_uiState.value.procesandoCambioDiferente) return
        _uiState.update {
            it.copy(
                procesandoCambioDiferente = true,
                errorCambioDiferente = null
            )
        }
        viewModelScope.launch {
            val res = ventasRepository.registrarCambioProductoDiferente(
                ventaId = ventaId,
                itemDevuelto = itemDevuelto,
                cantidadDevuelta = cantidadDevuelta,
                condicionEntrada = condicionEntrada,
                motivo = motivo,
                productosNuevos = productosNuevos,
                metodoDiferencia = metodoDiferencia,
                idempotenciaId = operationId
            )
            res.onSuccess { resultado ->
                _uiState.update {
                    it.copy(
                        procesandoCambioDiferente = false,
                        diferenciaExitoCambioDiferente = resultado
                    )
                }
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                _uiState.update {
                    it.copy(
                        procesandoCambioDiferente = false,
                        errorCambioDiferente = diag.mensajeCompleto()
                    )
                }
            }
        }
    }

    fun limpiarEstadoCambioDiferente() {
        _uiState.update {
            it.copy(
                cargandoCatalogoCambioDiferente = false,
                procesandoCambioDiferente = false,
                errorCambioDiferente = null,
                diferenciaExitoCambioDiferente = null
            )
        }
    }

    fun confirmarReembolso(
        ventaId: String,
        itemsADevolver: List<com.app.administradorfarmadon.ventas.compartido.modelo.ItemDevolucionParam>,
        motivo: String,
        metodoReembolso: String,
        operationId: String
    ) {
        if (_uiState.value.procesandoReembolso) return
        _uiState.update {
            it.copy(
                procesandoReembolso = true,
                errorReembolso = null
            )
        }
        viewModelScope.launch {
            val res = ventasRepository.registrarDevolucion(
                ventaId = ventaId,
                itemsADevolver = itemsADevolver,
                motivo = motivo,
                metodoReembolso = metodoReembolso,
                idempotenciaId = operationId
            )
            res.onSuccess { dev ->
                _uiState.update {
                    it.copy(
                        procesandoReembolso = false,
                        devolucionExitoReembolso = dev
                    )
                }
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                _uiState.update {
                    it.copy(
                        procesandoReembolso = false,
                        errorReembolso = diag.mensajeCompleto()
                    )
                }
            }
        }
    }

    fun limpiarEstadoReembolso() {
        _uiState.update {
            it.copy(
                procesandoReembolso = false,
                errorReembolso = null,
                devolucionExitoReembolso = null
            )
        }
    }

    fun imprimirTicket(context: Context, venta: Venta) {
        if (_uiState.value.imprimiendoVentaId != null) {
            _uiState.update {
                it.copy(
                    eventoGloboImpresion = EventoGloboImpresion(
                        exito = false,
                        mensaje = "Impresión en curso..."
                    )
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                imprimiendoVentaId = venta.id,
                eventoGloboImpresion = null
            )
        }
        viewModelScope.launch {
            val res = gestorDetalle.imprimirTicket(context.applicationContext, venta)
            res.onSuccess {
                _uiState.update {
                    it.copy(
                        imprimiendoVentaId = null,
                        eventoGloboImpresion = EventoGloboImpresion(
                            exito = true,
                            mensaje = "Boleta impresa"
                        )
                    )
                }
            }.onFailure { err ->
                // Verdad real del papel (R9): sin impresora o fallo BT, la venta sigue intacta.
                val msg = if (com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.ImpresionTickets.esSinImpresora(err)) {
                    "Impresora no conectada"
                } else {
                    try {
                        com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.ImpresionTickets
                            .mensajeSinPrefijo(err)
                    } catch (_: Exception) {
                        err.message ?: "No se pudo imprimir"
                    }
                }
                Log.w(TAG, "Reimpresión falló (venta ${venta.id} intacta): $msg")
                _uiState.update {
                    it.copy(
                        imprimiendoVentaId = null,
                        eventoGloboImpresion = EventoGloboImpresion(
                            exito = false,
                            mensaje = msg
                        )
                    )
                }
            }
        }
    }

    fun imprimirConstanciaDevolucion(
        context: Context,
        venta: Venta,
        devolucion: com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta? = null
    ) {
        if (_uiState.value.imprimiendoVentaId != null) {
            _uiState.update { it.copy(error = "Impresión en curso, espera un momento.") }
            return
        }
        _uiState.update { it.copy(imprimiendoVentaId = venta.id, error = null, mensajeExito = null) }
        viewModelScope.launch {
            val res = gestorDetalle.imprimirConstanciaDevolucion(context.applicationContext, venta, devolucion)
            res.onSuccess { aviso ->
                val base = "Constancia de devolución enviada a la impresora."
                val msg = if (!aviso.isNullOrBlank()) "$base ($aviso)" else base
                _uiState.update {
                    it.copy(
                        imprimiendoVentaId = null,
                        mensajeExito = msg
                    )
                }
            }.onFailure { err ->
                val msg = try {
                    com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.ImpresionTickets
                        .mensajeSinPrefijo(err)
                } catch (_: Exception) {
                    err.message ?: "No se pudo imprimir la constancia."
                }
                Log.w(TAG, "Reimpresión de constancia falló (venta ${venta.id} intacta): $msg")
                _uiState.update {
                    it.copy(
                        imprimiendoVentaId = null,
                        error = msg
                    )
                }
            }
        }
    }

    fun limpiarMensajes() {
        _uiState.update { it.copy(error = null, mensajeExito = null) }
    }

    private fun diaClaveHoy(): String = try {
        VentasRepository.formatoDiaClave().format(Date(HoraServidor.ahoraMs()))
    } catch (_: Exception) {
        ""
    }
}
