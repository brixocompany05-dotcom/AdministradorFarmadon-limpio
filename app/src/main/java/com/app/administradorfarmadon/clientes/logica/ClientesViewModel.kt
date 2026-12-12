package com.app.administradorfarmadon.clientes.logica

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.clientes.datos.ClientesRepository
import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.clientes.modelo.FidelizacionConfig
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.ventas.compartido.datos.CuentaCorrienteRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

/**
 * ViewModel del módulo CRM y Fidelización:
 * - Directorio compartido entre sedes con alta/edición de contacto (WhatsApp, dirección, notas).
 * - Clientes frecuentes derivados de las ventas reales de la sede.
 * - Cola diaria "Avisar hoy" (solo fiado vencido real; nada se infiere de hábitos).
 * - Configuración del programa de puntos de la farmacia.
 */
class ClientesViewModel @JvmOverloads constructor(
    private val clientesRepository: ClientesRepository = ClientesRepository(),
    private val cuentasRepository: CuentaCorrienteRepository = CuentaCorrienteRepository()
) : ViewModel() {

    companion object {
        private const val TAG = "ClientesViewModel"
    }

    private val _uiState = MutableStateFlow(ClientesUiState())
    val uiState: StateFlow<ClientesUiState> = _uiState.asStateFlow()

    private var jobHistorial: Job? = null
    private var jobAvisos: Job? = null
    private val mutexGuardarCliente = Mutex()
    private val mutexGuardarConfig = Mutex()

    init {
        observarConfigFidelizacion()
        recargarTotalClientes()
        iniciarObservadorClientes()
        recargarAvisos()
    }

    private fun observarConfigFidelizacion() {
        viewModelScope.launch {
            SessionManager.fidelizacionConfigFlow.collect { config ->
                _uiState.update { it.copy(fidelizacionConfig = config) }
            }
        }
        viewModelScope.launch {
            clientesRepository.obtenerConfigFidelizacion()
        }
    }

    fun cambiarSeccion(seccion: SeccionCrm) {
        _uiState.update { it.copy(seccionActiva = seccion) }
    }

    fun recargarAvisos() {
        jobAvisos?.cancel()
        jobAvisos = viewModelScope.launch {
            _uiState.update { it.copy(cargandoAvisos = true, errorAvisos = null) }
            try {
                // Ventas recientes alimentan «Clientes frecuentes»; la cola
                // de avisos solo mira el fiado vencido real de la sede.
                val ventasOk = clientesRepository.obtenerVentasRecientesSede()
                val cuentas = cuentasRepository.listarConDeuda().getOrThrow()
                val avisos = withContext(Dispatchers.Default) {
                    AvisosHoyCalculadora.calcular(
                        directorio = _uiState.value.clientes,
                        cuentas = cuentas,
                        ahoraMs = HoraServidor.ahoraMs(),
                        sedeNombre = SessionManager.sucursalNombre.ifBlank { "Tu farmacia" },
                        simboloMoneda = SessionManager.monedaSimbolo,
                        codigoPaisTelefono = if (SessionManager.paisIso.equals("PE", ignoreCase = true)) "51" else ""
                    )
                }
                _uiState.update {
                    it.copy(
                        ventasRecientes = ventasOk,
                        avisosHoy = avisos,
                        cargandoAvisos = false
                    )
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.e(TAG, "No se pudo armar la cola de avisos: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        cargandoAvisos = false,
                        errorAvisos = e.message ?: "No se pudieron revisar los avisos de hoy."
                    )
                }
            }
        }
    }

    fun marcarAvisado(avisoId: String) {
        if (avisoId.isBlank()) return
        _uiState.update { it.copy(avisosCompletados = it.avisosCompletados + avisoId) }
    }

    fun recargarTotalClientes() {
        viewModelScope.launch {
            val total = clientesRepository.obtenerTotalClientes()
            if (total > 0) {
                _uiState.update { it.copy(totalClientesServidor = total) }
            }
        }
    }

    private fun iniciarObservadorClientes() {
        viewModelScope.launch {
            _uiState.update { it.copy(cargando = true) }
            clientesRepository.observarClientes()
                .catch { err ->
                    Log.e(TAG, "Error observando directorio de clientes: ${err.message}", err)
                    _uiState.update { it.copy(cargando = false, error = err.message ?: "No se pudieron cargar los clientes.") }
                }
                .collect { lista ->
                    _uiState.update { estado ->
                        val selActualizada = estado.clienteSeleccionado?.let { sel ->
                            lista.firstOrNull { it.id == sel.id }
                        }
                        val totalSrv = if (estado.totalClientesServidor > 0) estado.totalClientesServidor else lista.size
                        estado.copy(
                            clientes = lista,
                            totalClientesServidor = maxOf(totalSrv, lista.size),
                            cargando = false,
                            clienteSeleccionado = selActualizada
                        )
                    }
                    recargarTotalClientes()
                }
        }
    }

    fun setFiltroTexto(texto: String) {
        _uiState.update { it.copy(filtroTexto = texto) }
    }

    fun setFiltroTipoDocumento(tipo: String) {
        _uiState.update { it.copy(filtroTipoDocumento = tipo) }
    }

    fun seleccionarCliente(cliente: ClienteFarmacia?) {
        _uiState.update { it.copy(clienteSeleccionado = cliente, historialVentas = emptyList()) }
        jobHistorial?.cancel()

        if (cliente == null || cliente.id.isBlank()) return

        jobHistorial = viewModelScope.launch {
            _uiState.update { it.copy(cargandoHistorial = true) }
            clientesRepository.observarHistorialVentas(cliente.id)
                .catch { err ->
                    Log.e(TAG, "Error escuchando historial de ventas: ${err.message}", err)
                    _uiState.update { it.copy(cargandoHistorial = false) }
                }
                .collect { ventas ->
                    _uiState.update { it.copy(historialVentas = ventas, cargandoHistorial = false) }
                }
        }
    }

    fun abrirClientePorDocumento(documento: String, nombreFallback: String = "") {
        val digitos = documento.filter { it.isDigit() }
        if (digitos.isBlank()) return
        val encontrado = _uiState.value.clientes.firstOrNull {
            it.numeroDocumento.filter { c -> c.isDigit() } == digitos ||
                it.id.filter { c -> c.isDigit() } == digitos
        }
        if (encontrado != null) {
            _uiState.update { it.copy(seccionActiva = SeccionCrm.DIRECTORIO) }
            seleccionarCliente(encontrado)
        } else {
            abrirNuevoCliente(documentoInicial = digitos, nombreInicial = nombreFallback)
        }
    }

    // ── Alta y edición de datos de cliente (WhatsApp, dirección, notas) ──

    fun abrirNuevoCliente(documentoInicial: String = "", nombreInicial: String = "") {
        val esRucSug = documentoInicial.filter { it.isDigit() }.length == 11
        val prefill = if (documentoInicial.isNotBlank() || nombreInicial.isNotBlank()) {
            ClienteFarmacia(
                tipoDocumento = if (esRucSug) "RUC" else "DNI",
                numeroDocumento = documentoInicial.filter { it.isDigit() },
                nombre = nombreInicial
            )
        } else null
        _uiState.update {
            it.copy(
                mostrarFormularioCliente = true,
                clienteEnEdicion = prefill,
                errorFormularioCliente = null
            )
        }
    }

    fun abrirEditarCliente(cliente: ClienteFarmacia) {
        val docNormalizado = cliente.numeroDocumento.ifBlank { cliente.id }
        val base = if (docNormalizado != cliente.numeroDocumento) {
            cliente.copy(numeroDocumento = docNormalizado)
        } else cliente

        _uiState.update {
            it.copy(
                mostrarFormularioCliente = true,
                clienteEnEdicion = base,
                errorFormularioCliente = null
            )
        }
    }

    fun abrirEditarClientePorDocumento(documento: String, nombreFallback: String = "") {
        val digitos = documento.filter { it.isDigit() }
        val existente = _uiState.value.clientes.firstOrNull {
            it.numeroDocumento.filter { c -> c.isDigit() } == digitos ||
                it.id.filter { c -> c.isDigit() } == digitos
        }
        if (existente != null) {
            abrirEditarCliente(existente)
        } else if (digitos.isNotBlank()) {
            viewModelScope.launch {
                val remoto = clientesRepository.buscarClientePorDocumento(digitos).getOrNull()
                if (remoto != null) {
                    abrirEditarCliente(remoto)
                } else {
                    abrirNuevoCliente(documentoInicial = digitos, nombreInicial = nombreFallback)
                }
            }
        } else {
            abrirNuevoCliente(documentoInicial = digitos, nombreInicial = nombreFallback)
        }
    }

    fun cerrarFormularioCliente() {
        if (_uiState.value.guardandoCliente) return
        _uiState.update {
            it.copy(
                mostrarFormularioCliente = false,
                clienteEnEdicion = null,
                errorFormularioCliente = null
            )
        }
    }

    fun guardarCliente(
        tipoDocumento: String,
        numeroDocumento: String,
        nombre: String,
        telefono: String,
        direccion: String,
        notas: String
    ) {
        if (!mutexGuardarCliente.tryLock()) return
        val enEdicion = _uiState.value.clienteEnEdicion
        val esEdicionExistente = enEdicion != null && enEdicion.id.isNotBlank()
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(guardandoCliente = true, errorFormularioCliente = null) }
                val clienteParaGuardar = ClienteFarmacia(
                    id = enEdicion?.id.orEmpty(),
                    tipoDocumento = tipoDocumento,
                    numeroDocumento = numeroDocumento,
                    nombre = nombre,
                    telefono = telefono,
                    direccion = direccion,
                    notas = notas,
                    creadoPor = enEdicion?.creadoPor?.ifBlank { SessionManager.nombreUsuario } ?: SessionManager.nombreUsuario,
                    fechaMs = enEdicion?.fechaMs ?: 0L,
                    puntos = enEdicion?.puntos ?: 0L,
                    puntosAcumuladosHistoricos = enEdicion?.puntosAcumuladosHistoricos ?: 0L,
                    puntosCanjeadosHistoricos = enEdicion?.puntosCanjeadosHistoricos ?: 0L,
                    fidelizacionVersion = enEdicion?.fidelizacionVersion ?: 0L
                )
                val res = clientesRepository.guardarCliente(
                    cliente = clienteParaGuardar,
                    permitirLimpiarOpcionales = esEdicionExistente || enEdicion == null || enEdicion.id.isBlank(),
                    idOriginal = enEdicion?.id.orEmpty()
                )
                res.onSuccess { guardado ->
                    _uiState.update {
                        it.copy(
                            mostrarFormularioCliente = false,
                            clienteEnEdicion = null,
                            guardandoCliente = false,
                            errorFormularioCliente = null,
                            seccionActiva = SeccionCrm.DIRECTORIO,
                            mensajeExito = if (esEdicionExistente) "Datos de ${guardado.nombre} actualizados." else "${guardado.nombre} registrado en clientes."
                        )
                    }
                    seleccionarCliente(guardado)
                    recargarAvisos()
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            guardandoCliente = false,
                            errorFormularioCliente = err.message ?: "No se pudo guardar el cliente."
                        )
                    }
                }
            } finally {
                if (mutexGuardarCliente.isLocked) mutexGuardarCliente.unlock()
            }
        }
    }

    // ── Configuración de programa de puntos ──

    fun abrirConfigPuntos() {
        _uiState.update {
            it.copy(
                mostrarConfigPuntos = true,
                errorConfigPuntos = null
            )
        }
    }

    fun cerrarConfigPuntos() {
        if (_uiState.value.guardandoConfigPuntos) return
        _uiState.update {
            it.copy(
                mostrarConfigPuntos = false,
                errorConfigPuntos = null
            )
        }
    }

    fun guardarConfigPuntos(
        activo: Boolean,
        montoPorPunto: Double,
        puntosMinimosCanje: Long,
        valorCanjePorPunto: Double
    ) {
        if (!mutexGuardarConfig.tryLock()) return
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(guardandoConfigPuntos = true, errorConfigPuntos = null) }
                val nuevaConfig = FidelizacionConfig(
                    activo = activo,
                    montoPorPunto = montoPorPunto,
                    puntosMinimosCanje = puntosMinimosCanje,
                    valorCanjePorPunto = valorCanjePorPunto
                )
                val res = clientesRepository.guardarConfigFidelizacion(nuevaConfig)
                res.onSuccess { guardada ->
                    _uiState.update {
                        it.copy(
                            fidelizacionConfig = guardada,
                            mostrarConfigPuntos = false,
                            guardandoConfigPuntos = false,
                            errorConfigPuntos = null,
                            mensajeExito = if (guardada.activo) {
                                "Programa de puntos activado y listo en caja."
                            } else {
                                "Programa de puntos pausado."
                            }
                        )
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            guardandoConfigPuntos = false,
                            errorConfigPuntos = err.message ?: "No se pudieron guardar las reglas."
                        )
                    }
                }
            } finally {
                if (mutexGuardarConfig.isLocked) mutexGuardarConfig.unlock()
            }
        }
    }

    fun limpiarMensajes() {
        _uiState.update { it.copy(error = null, mensajeExito = null) }
    }

    fun mostrarAvisoOperativo(mensaje: String) {
        if (mensaje.isBlank()) return
        _uiState.update { it.copy(error = mensaje) }
    }
}
