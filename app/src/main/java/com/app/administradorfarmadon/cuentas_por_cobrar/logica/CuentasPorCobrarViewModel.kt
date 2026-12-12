package com.app.administradorfarmadon.cuentas_por_cobrar.logica

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.clientes.datos.ClientesRepository
import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.compartido.logica.PermisosSesion
import com.app.administradorfarmadon.configuracion.metodospago.datos.MetodosPagoRepository
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TIPOS_PAGO_FIJOS
import com.app.administradorfarmadon.configuracion.pos.datos.PosConfigRepository
import com.app.administradorfarmadon.configuracion.pos.modelo.PosFiadoConfig
import com.app.administradorfarmadon.ventas.compartido.datos.CuentaCorrienteRepository
import com.app.administradorfarmadon.ventas.compartido.logica.CuentaCorrienteReglas
import com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorriente
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * ViewModel del submódulo opcional **Cuentas por cobrar (Fiado)**.
 *
 * Responsabilidad única: coordinar la cartera de créditos por cliente (deudas activas
 * y clientes autorizados para fiado), el detalle de movimientos/abonos y las reglas
 * opcionales de fiado de la sede activa.
 */
class CuentasPorCobrarViewModel(
    private val cuentasRepo: CuentaCorrienteRepository = CuentaCorrienteRepository(),
    private val posConfigRepo: PosConfigRepository = PosConfigRepository(),
    private val metodosPagoRepo: MetodosPagoRepository = MetodosPagoRepository(),
    private val clientesRepo: ClientesRepository = ClientesRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(CuentasPorCobrarUiState())
    val uiState: StateFlow<CuentasPorCobrarUiState> = _uiState.asStateFlow()

    private val mutexOperacion = Mutex()
    private var claveAbonoPendiente: String? = null
    private var operationIdAbonoPendiente: String? = null

    init {
        recargarTodo()
    }

    private fun sucursalActiva(): String =
        SessionManager.sucursalIdEfectiva.ifBlank { "principal" }

    fun recargarTodo() {
        viewModelScope.launch {
            cargarConfiguracionInterna()
        }
        viewModelScope.launch {
            cargarDeudasInterna()
        }
        viewModelScope.launch {
            cargarMetodosAbonoInterno()
        }
    }

    fun recargarLista() {
        viewModelScope.launch {
            cargarDeudasInterna()
        }
    }

    fun cambiarPestana(pestana: PestanaCartera) {
        _uiState.update { it.copy(pestanaActiva = pestana) }
    }

    fun actualizarBusqueda(texto: String) {
        _uiState.update { it.copy(busqueda = texto) }
    }

    fun abrirSelectorClienteParaCredito() {
        _uiState.update {
            it.copy(
                mostrarSelectorCliente = true,
                busquedaSelectorCliente = ""
            )
        }
        viewModelScope.launch {
            try {
                val lista = clientesRepo.observarClientes().first()
                _uiState.update { it.copy(directorioClientes = lista) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
        }
    }

    fun cerrarSelectorClienteParaCredito() {
        _uiState.update {
            it.copy(
                mostrarSelectorCliente = false,
                busquedaSelectorCliente = ""
            )
        }
    }

    fun actualizarBusquedaSelectorCliente(texto: String) {
        _uiState.update { it.copy(busquedaSelectorCliente = texto) }
    }

    fun abrirCuentaDeClienteDirectorio(cliente: ClienteFarmacia) {
        val docLimpio = cliente.numeroDocumento.ifBlank { cliente.id }.trim()
        val ctaId = CuentaCorrienteReglas.ctaIdPorDocumento(docLimpio)
        if (ctaId.isBlank()) return
        val cfg = _uiState.value.fiadoConfig
        val provisional = CuentaCorriente(
            clienteId = ctaId,
            numeroDocumento = docLimpio,
            nombreCliente = cliente.nombre,
            permiteFiado = false,
            limiteCentimos = cfg.limiteDefectoCentimos,
            plazoDias = cfg.plazoDiasDefecto
        )
        _uiState.update {
            it.copy(
                mostrarSelectorCliente = false,
                busquedaSelectorCliente = "",
                cuentaSeleccionada = provisional,
                mostrarAbono = false,
                movimientos = emptyList(),
                errorDetalle = null
            )
        }
        cargarDetalleInterno(provisional)
    }

    fun seleccionarCuenta(cuenta: CuentaCorriente) {
        limpiarOperationIdAbono()
        _uiState.update {
            it.copy(
                cuentaSeleccionada = cuenta,
                mostrarAbono = false,
                movimientos = emptyList(),
                errorDetalle = null
            )
        }
        cargarDetalleInterno(cuenta)
    }

    fun cerrarDetalle() {
        limpiarOperationIdAbono()
        _uiState.update {
            it.copy(
                cuentaSeleccionada = null,
                movimientos = emptyList(),
                mostrarAbono = false,
                errorDetalle = null
            )
        }
    }

    fun abrirPanelAbono() {
        limpiarOperationIdAbono()
        _uiState.update { it.copy(mostrarAbono = true) }
    }

    fun cerrarPanelAbono() {
        limpiarOperationIdAbono()
        _uiState.update { it.copy(mostrarAbono = false) }
    }

    suspend fun registrarAbono(
        montoCentimos: Long,
        metodoTipoId: String,
        metodoNombre: String
    ): Result<Unit> {
        val sel = _uiState.value.cuentaSeleccionada
            ?: return Result.failure(IllegalStateException("Selecciona primero la cuenta del cliente."))

        return mutexOperacion.withLock {
            val clave = "${sel.clienteId}|$montoCentimos|$metodoTipoId"
            val opId = if (clave == claveAbonoPendiente && operationIdAbonoPendiente != null) {
                operationIdAbonoPendiente!!
            } else {
                UUID.randomUUID().toString().also {
                    claveAbonoPendiente = clave
                    operationIdAbonoPendiente = it
                }
            }

            val res = cuentasRepo.registrarAbono(
                ctaId = sel.clienteId,
                numeroDocumento = sel.numeroDocumento,
                nombreCliente = sel.nombreCliente,
                montoCentimos = montoCentimos,
                metodoTipoId = metodoTipoId,
                metodoNombre = metodoNombre,
                operationId = opId
            )

            if (res.isSuccess) {
                limpiarOperationIdAbono()
                cargarDeudasInterna()
                recargarCuentaYMovimientos(sel.clienteId)
                _uiState.update { it.copy(mostrarAbono = false) }
            }
            res
        }
    }

    suspend fun guardarConfigCliente(
        permiteFiado: Boolean,
        limiteCentimos: Long,
        plazoDias: Int
    ): Result<Unit> {
        val sel = _uiState.value.cuentaSeleccionada
            ?: return Result.failure(IllegalStateException("Selecciona primero la cuenta del cliente."))

        return mutexOperacion.withLock {
            _uiState.update { it.copy(guardandoCreditoCliente = true) }
            val res = try {
                cuentasRepo.guardarConfigCliente(
                    ctaId = sel.clienteId,
                    numeroDocumento = sel.numeroDocumento,
                    nombreCliente = sel.nombreCliente,
                    permiteFiado = permiteFiado,
                    limiteCentimos = limiteCentimos,
                    plazoDias = plazoDias
                )
            } finally {
                _uiState.update { it.copy(guardandoCreditoCliente = false) }
            }
            if (res.isSuccess) {
                cargarDeudasInterna()
                recargarCuentaYMovimientos(sel.clienteId)
            }
            res
        }
    }

    fun guardarFiadoSede(fiado: PosFiadoConfig) {
        viewModelScope.launch {
            if (_uiState.value.guardandoConfig) return@launch
            mutexOperacion.withLock {
                _uiState.update {
                    it.copy(
                        guardandoConfig = true,
                        mensajeConfig = null,
                        esErrorConfig = false
                    )
                }
                val s = sucursalActiva()
                val res = posConfigRepo.guardarFiado(
                    sucursalId = s,
                    fiado = fiado,
                    usuarioId = SessionManager.idCajera,
                    usuarioNombre = SessionManager.nombreUsuario,
                    rolUsuario = SessionManager.rol
                )
                if (res.isSuccess) {
                    val cfgActualizada = runCatching { posConfigRepo.obtener(s) }.getOrNull()
                    _uiState.update {
                        it.copy(
                            guardandoConfig = false,
                            configuracionPos = cfgActualizada ?: it.configuracionPos?.copy(fiado = fiado),
                            esErrorConfig = false,
                            mensajeConfig = if (fiado.activo) {
                                "Fiado activado en esta sede. Ya aparece en Ventas para clientes con crédito."
                            } else {
                                "Fiado apagado: Ventas ya no lo ofrece a nadie."
                            }
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            guardandoConfig = false,
                            esErrorConfig = true,
                            mensajeConfig = res.exceptionOrNull()?.let { e ->
                                mensajeErrorHonesto(e, "No se pudo guardar.")
                            } ?: "No se pudo guardar."
                        )
                    }
                }
            }
        }
    }

    private suspend fun cargarConfiguracionInterna() {
        _uiState.update { it.copy(cargandoConfig = true, errorConfig = null) }
        val s = sucursalActiva()
        try {
            val cfg = posConfigRepo.obtener(s)
            _uiState.update {
                it.copy(
                    configuracionPos = cfg,
                    cargandoConfig = false,
                    errorConfig = null,
                    simboloMoneda = SessionManager.monedaSimbolo.ifBlank { "S/" },
                    esDueno = PermisosSesion.esDueno
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            _uiState.update {
                it.copy(
                    cargandoConfig = false,
                    errorConfig = mensajeErrorHonesto(
                        e,
                        "No se pudo cargar la configuración del módulo."
                    )
                )
            }
        }
    }

    private suspend fun cargarDeudasInterna() {
        _uiState.update { it.copy(cargandoLista = true, errorLista = null) }
        val resDeudas = cuentasRepo.listarConDeuda()
        val resCredito = cuentasRepo.listarConCredito()
        if (resDeudas.isSuccess) {
            _uiState.update {
                it.copy(
                    deudas = resDeudas.getOrDefault(emptyList()),
                    cuentasConCredito = resCredito.getOrDefault(it.cuentasConCredito),
                    cargandoLista = false,
                    errorLista = null
                )
            }
        } else {
            val err = resDeudas.exceptionOrNull()
            if (err is CancellationException) throw err
            _uiState.update {
                it.copy(
                    cargandoLista = false,
                    errorLista = mensajeErrorHonesto(
                        err ?: Exception("Error"),
                        "No se pudo leer Cuentas por cobrar."
                    )
                )
            }
        }
    }

    private suspend fun cargarMetodosAbonoInterno() {
        try {
            val lista = metodosPagoRepo.observarMetodosPago(sucursalActiva()).first()
            val vistos = linkedMapOf<String, String>()
            lista.filter { it.activa }.forEach { inst ->
                val tipoInfo = TIPOS_PAGO_FIJOS.firstOrNull { it.id == inst.tipoId }
                vistos.putIfAbsent(inst.tipoId, tipoInfo?.nombre ?: inst.tipoId)
            }
            if (!vistos.containsKey("EFECTIVO")) {
                vistos["EFECTIVO"] = "Efectivo"
            }
            _uiState.update {
                it.copy(metodosAbono = vistos.entries.map { entry -> entry.key to entry.value })
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
        }
    }

    private fun cargarDetalleInterno(cuenta: CuentaCorriente) {
        viewModelScope.launch {
            recargarCuentaYMovimientos(cuenta.clienteId)
        }
    }

    private suspend fun recargarCuentaYMovimientos(ctaId: String) {
        _uiState.update { it.copy(cargandoDetalle = true, errorDetalle = null) }
        val rCuenta = cuentasRepo.leerCuenta(ctaId)
        val rMovs = cuentasRepo.leerMovimientos(ctaId)
        _uiState.update { estado ->
            val err = rCuenta.exceptionOrNull() ?: rMovs.exceptionOrNull()
            if (err is CancellationException) throw err
            estado.copy(
                cuentaSeleccionada = rCuenta.getOrNull() ?: estado.cuentaSeleccionada,
                movimientos = rMovs.getOrDefault(emptyList()),
                cargandoDetalle = false,
                errorDetalle = err?.let {
                    mensajeErrorHonesto(it, "No se pudo leer el historial.")
                }
            )
        }
    }

    private fun mensajeErrorHonesto(error: Throwable, respaldo: String): String {
        val fex = error as? FirebaseFirestoreException
        return when (fex?.code) {
            FirebaseFirestoreException.Code.UNAVAILABLE,
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                "Sin conexión con el servidor. Revisa tu internet e inténtalo de nuevo."
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "No tienes permiso para acceder a esta información en esta sede."
            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                "Tu sesión venció. Inicia sesión nuevamente."
            else -> error.message?.takeIf { it.isNotBlank() } ?: respaldo
        }
    }

    private fun limpiarOperationIdAbono() {
        claveAbonoPendiente = null
        operationIdAbonoPendiente = null
    }
}
