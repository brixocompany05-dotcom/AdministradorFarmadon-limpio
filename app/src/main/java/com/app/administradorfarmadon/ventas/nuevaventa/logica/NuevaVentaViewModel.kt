package com.app.administradorfarmadon.ventas.nuevaventa.logica

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.clientes.datos.ClientesRepository
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.configuracion.metodospago.datos.MetodosPagoRepository
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TIPOS_PAGO_FIJOS
import com.app.administradorfarmadon.configuracion.pos.datos.PosConfigRepository
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.BluetoothImpresoraManager
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.ImpresionTickets
import com.app.administradorfarmadon.facturacion.configuracion.datos.EmisorFiscal
import com.app.administradorfarmadon.facturacion.configuracion.datos.FacturacionConfigRepository
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.ResolvedProductPresentation
import com.app.administradorfarmadon.inventario.compartido.modelo.resolverPresentacionPorCodigo
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import com.app.administradorfarmadon.ventas.compartido.datos.CajaRepository
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.logica.ReglaBloqueoTurnoCaja
import com.app.administradorfarmadon.ventas.compartido.logica.SonidosPOS
import com.app.administradorfarmadon.ventas.compartido.logica.esDeJornadaAnterior
import com.app.administradorfarmadon.ventas.compartido.logica.estadoOperativo
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.ChecklistAperturaSede
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoOperativoTurno
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.compartido.modelo.VentaSuspendida
import com.app.administradorfarmadon.ventas.nuevaventa.borrador.logica.GestorBorradorPos
import com.app.administradorfarmadon.ventas.nuevaventa.borrador.logica.ResultadoRecuperacionBorrador
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.BuscadorProductosPos
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica.DisponibilidadStockPos
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica.GestorAccionesCarritoPos
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica.GestorCarritoPos
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica.ResultadoCarrito
import com.app.administradorfarmadon.ventas.compartido.logica.DiagnosticoOperacionPos
import com.app.administradorfarmadon.ventas.nuevaventa.cliente.logica.GestorClientesPos
import com.app.administradorfarmadon.ventas.nuevaventa.cobro.logica.GestorCobroPos
import com.app.administradorfarmadon.ventas.nuevaventa.cobro.logica.GestorDescuentosPos
import com.app.administradorfarmadon.ventas.nuevaventa.cobro.logica.ResultadoDescuento
import com.app.administradorfarmadon.ventas.nuevaventa.cobro.logica.ValidadorCobroPos
import com.app.administradorfarmadon.ventas.nuevaventa.sesion.logica.GestorSesionPos
import com.app.administradorfarmadon.ventas.nuevaventa.sincronizacion.logica.SincronizadorInventarioPos
import com.app.administradorfarmadon.ventas.nuevaventa.suspendidas.logica.GestorVentasSuspendidasPos
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

/**
 * ViewModel principal del Punto de Venta (POS).
 * Orquestador reactivo de alto nivel que delega cada responsabilidad a su sub-módulo especializado:
 * - [BuscadorProductosPos]: Búsqueda y lectura láser de códigos.
 * - [DisponibilidadStockPos]: Inventario, stock por presentación y revalidación en vivo.
 * - [GestorCarritoPos]: Mutaciones del carrito, cantidades, FEFO y recetas.
 * - [GestorClientesPos]: Búsqueda y validación de clientes DNI/RUC.
 * - [GestorVentasSuspendidasPos]: Pausas y resolución de reanudación.
 * - [ValidadorCobroPos]: Reglas de negocio pre-cobro y balanceo de pagos.
 * - [GestorBorradorPos]: Persistencia y recuperación del borrador local.
 * - [GestorCobroPos]: Transacción de cobro, reintentos atómicos y tickets PDF.
 * - [SincronizadorInventarioPos]: Sincronización de inventario vivo en tiempo real.
 */
class NuevaVentaViewModel(
    private val ventasRepository: VentasRepository = VentasRepository(),
    private val inventarioRepository: InventarioFirestoreRepository = InventarioFirestoreRepository(),
    private val cajaRepository: CajaRepository = CajaRepository(),
    private val metodosPagoRepository: MetodosPagoRepository = MetodosPagoRepository(),
    private val clientesRepository: ClientesRepository = ClientesRepository(),
    private val facturacionConfigRepository: FacturacionConfigRepository = FacturacionConfigRepository(),
    private val posConfigRepository: PosConfigRepository = PosConfigRepository()
) : ViewModel() {

    companion object {
        private const val TAG = "NuevaVentaViewModel"
    }

    private val _uiState = MutableStateFlow(NuevaVentaUiState())
    val uiState: StateFlow<NuevaVentaUiState> = _uiState.asStateFlow()

    private var jobBusqueda: Job? = null
    private val observadoresJobs = mutableListOf<Job>()
    private var sucursalObserverJob: Job? = null
    private var jobObservadorProductosActivos: Job? = null
    private var ultimosIdsObservados: Set<String> = emptySet()
    private var jobLimpiarDeshacer: Job? = null
    private var jobConsultaDoc: Job? = null
    private var suspensionEnCurso = false

    // Cache reactivo para cálculo puro de Checklist (R1/R3/R8)
    private var ultimoEmisor: EmisorFiscal? = null
    private val productosEnCarrito = mutableMapOf<String, MoldeProductos>()
    /** Ids con borrado confirmado por lectura completa (el vivo por chunks puede llegar parcial). */
    private val idsBorradosConfirmados = mutableSetOf<String>()

    // Antirebote para escáner físico de mostrador (< 500 ms)
    private var ultimoCodigoEscaneado: String = ""
    private var ultimoTimestampEscaneoMs: Long = 0L

    private fun esReboteEscaner(codigo: String): Boolean {
        val ahora = System.currentTimeMillis()
        val esRebote = BuscadorProductosPos.esReboteEscaner(
            codigo = codigo,
            ultimoCodigoEscaneado = ultimoCodigoEscaneado,
            ultimoTimestampMs = ultimoTimestampEscaneoMs,
            ahoraMs = ahora
        )
        if (!esRebote) {
            ultimoCodigoEscaneado = codigo
            ultimoTimestampEscaneoMs = ahora
        }
        return esRebote
    }

    init {
        observarCambiosDeSucursal()
        viewModelScope.launch {
            NetworkHealthMonitor.status.collect {
                val online = NetworkHealthMonitor.isOnline()
                val lenta = it == com.app.administradorfarmadon.appconexioninternet.NetworkStatus.CONEXION_LENTA
                _uiState.update { current ->
                    current.copy(isOnline = online, conexionLenta = lenta)
                }
            }
        }
    }

    /**
     * Purga completa del estado temporal de la venta (R14 / Regla Global de Consistencia).
     */
    fun descartarEstadoTemporal() {
        jobBusqueda?.cancel()
        jobObservadorProductosActivos?.cancel()
        jobObservadorProductosActivos = null
        ultimosIdsObservados = emptySet()
        limpiarCacheProductos()

        GestorBorradorPos.limpiarBorrador(
            farmaciaId = SessionManager.clienteIdGarantizado,
            sucursalId = SessionManager.sucursalIdEfectiva,
            cajeroId = SessionManager.idCajera
        )

        _uiState.update {
            it.copy(
                carrito = emptyList(),
                mapaDisponibilidad = emptyMap(),
                cliente = ClienteDeVenta(),
                descuento = 0.0,
                busquedaTexto = "",
                buscando = false,
                resultadosBusqueda = emptyList(),
                lineasPago = emptyList(),
                mostrarOverlayCobro = false,
                mostrarDialogoSuspender = false,
                mostrarSheetSuspendidas = false,
                mostrarDialogoDescuento = false,
                mostrarDialogoCliente = false,
                resultadoConsultaDoc = null,
                idempotenciaIdActual = "",
                imprimiendoTicket = false,
                mensajeImpresion = null,
                errorImpresion = null
            )
        }
    }

    /**
     * Foto de la impresora de ESTA caja para el POS (R3/R15: prevenir antes que rechazar).
     * Solo lee lo local: no bloquea la venta ni toca Firestore.
     */
    fun refrescarEstadoImpresora(context: Context) {
        try {
            ImpresionPrefs.init(context)
            val tiene = ImpresionPrefs.tieneImpresora
            val nombre = ImpresionPrefs.impresoraNombre.trim()
            val btApagado = try {
                BluetoothImpresoraManager.hayBluetooth(context) &&
                    !BluetoothImpresoraManager.bluetoothEncendido(context)
            } catch (_: Exception) { false }
            _uiState.update {
                it.copy(
                    tieneImpresora = tiene,
                    impresoraNombre = nombre,
                    bluetoothApagado = btApagado
                )
            }
        } catch (_: Exception) { }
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
                    val esCambioReal = ultimaSucursal != null || ultimoCajero != null
                    ultimaSucursal = sucursal
                    ultimoCajero = cajero
                    if (esCambioReal) {
                        reiniciarObservadoresPorCambioDeSucursal()
                    } else {
                        iniciarObservadores()
                    }
                }
            }
        }
    }

    private fun reiniciarObservadoresPorCambioDeSucursal() {
        observadoresJobs.forEach { it.cancel() }
        observadoresJobs.clear()
        jobObservadorProductosActivos?.cancel()
        jobObservadorProductosActivos = null
        jobBusqueda?.cancel()
        jobBusqueda = null
        jobConsultaDoc?.cancel()
        jobConsultaDoc = null
        ultimosIdsObservados = emptySet()
        limpiarCacheProductos()
        _uiState.update {
            it.copy(
                carrito = emptyList(),
                mapaDisponibilidad = emptyMap(),
                descuento = 0.0,
                lineasPago = emptyList(),
                busquedaTexto = "",
                buscando = false,
                resultadosBusqueda = emptyList(),
                busquedaTruncada = false,
                busquedaSinResultados = false,
                alertaItemProducto = null,
                cliente = ClienteDeVenta(),
                consultandoDoc = false,
                resultadoConsultaDoc = null,
                error = null,
                mensajeExito = "Cambiaste de sede: tu canasta anterior quedó guardada en el borrador.",
                imprimiendoTicket = false,
                mensajeImpresion = null,
                errorImpresion = null
            )
        }
        iniciarObservadores()
    }

    private fun iniciarObservadores() {
        val sucursalId = SessionManager.sucursalIdEfectiva
        val farmaciaId = SessionManager.clienteIdGarantizado
        val cajeroId = SessionManager.idCajera

        // 0. Reglas POS de la Sucursal
        if (sucursalId.isNotBlank()) {
            observadoresJobs += viewModelScope.launch {
                posConfigRepository.observar(sucursalId)
                    .catch { Log.e(TAG, "Error escuchando posConfig: ${it.message}", it) }
                    .collect { config ->
                        _uiState.update { it.copy(posConfig = config) }
                        recalcularChecklist()
                    }
            }
        }

        // 1. Estado de Caja individual del cajero
        observadoresJobs += viewModelScope.launch {
            var ultimoSesionId: String? = null
            var ultimoEstadoOperativo: EstadoOperativoTurno? = null
            var borradorYaVerificado = false

            cajaRepository.observarEstadoCaja(cajeroId)
                .catch { Log.e(TAG, "Error escuchando estado de caja: ${it.message}", it) }
                .collect { nuevoEstado ->
                    val operNuevo = nuevoEstado.estadoOperativo
                    val cambioTurno = ultimoSesionId != null && ultimoSesionId != nuevoEstado.sesionId
                    val pasoANoOperativo = ultimoEstadoOperativo == EstadoOperativoTurno.OPERATIVO &&
                            operNuevo != EstadoOperativoTurno.OPERATIVO

                    if (cambioTurno || pasoANoOperativo || operNuevo == EstadoOperativoTurno.TURNO_VENCIDO) {
                        if (_uiState.value.carrito.isNotEmpty()) {
                            descartarEstadoTemporal()
                        }
                    }

                    ultimoSesionId = nuevoEstado.sesionId
                    ultimoEstadoOperativo = operNuevo

                    _uiState.update {
                        it.copy(
                            estadoCaja = nuevoEstado,
                        )
                    }
                    recalcularChecklist()

                    if (!borradorYaVerificado) {
                        borradorYaVerificado = true
                        if (operNuevo == EstadoOperativoTurno.OPERATIVO) {
                            verificarYRecuperarBorrador(nuevoEstado)
                        } else {
                            GestorBorradorPos.limpiarBorrador(
                                farmaciaId = SessionManager.clienteIdGarantizado,
                                sucursalId = SessionManager.sucursalIdEfectiva,
                                cajeroId = cajeroId
                            )
                        }
                    }
                }
        }

        // 2. Métodos de Pago Activos de la Sucursal
        if (sucursalId.isNotBlank()) {
            observadoresJobs += viewModelScope.launch {
                metodosPagoRepository.observarMetodosPago(sucursalId)
                    .catch { Log.e(TAG, "Error escuchando métodos de pago: ${it.message}", it) }
                    .collect { lista ->
                        val activas = lista.filter { m -> m.activa }
                        val idsActivas = activas.map { it.id }.toSet()
                        val tiposActivos = activas.map { it.tipoId }.toSet()

                        _uiState.update { state ->
                            val lineasDesactivadas = state.lineasPago.filterNot { linea ->
                                if (linea.instanciaId.isNotBlank()) linea.instanciaId in idsActivas
                                else linea.tipoId in tiposActivos
                            }

                            val avisoDesactivado = if (lineasDesactivadas.isNotEmpty()) {
                                val nombres = lineasDesactivadas.map { it.nombreMetodo.ifBlank { it.tipoId } }.distinct()
                                "El método de pago '${nombres.joinToString(", ")}' fue desactivado en la farmacia. Selecciona un método activo."
                            } else null

                            val lineasValidas = state.lineasPago.filterNot { it in lineasDesactivadas }
                            val lineasFinales = if (lineasValidas.isEmpty() && state.lineasPago.isNotEmpty() && state.carrito.isNotEmpty() && activas.isNotEmpty()) {
                                val ef = activas.firstOrNull { it.tipoId == "EFECTIVO" } ?: activas.firstOrNull()
                                if (ef != null) {
                                    val tipoMetodo = TIPOS_PAGO_FIJOS.firstOrNull { it.id == ef.tipoId }
                                    listOf(
                                        PagoVenta(
                                            tipoId = ef.tipoId,
                                            instanciaId = ef.id,
                                            nombreMetodo = tipoMetodo?.nombre ?: ef.tipoId,
                                            monto = state.total,
                                            numeroOperacion = ""
                                        )
                                    )
                                } else emptyList()
                            } else lineasValidas

                            state.copy(
                                metodosPagoDisponibles = activas,
                                lineasPago = lineasFinales,
                                error = avisoDesactivado ?: state.error
                            )
                        }
                        recalcularChecklist()
                    }
            }
        }

        // 3. Ventas Suspendidas
        observadoresJobs += viewModelScope.launch {
            ventasRepository.observarSuspendidas(SessionManager.idCajera)
                .catch { Log.e(TAG, "Error escuchando suspendidas: ${it.message}", it) }
                .collect { suspList ->
                    _uiState.update { it.copy(ventasSuspendidas = suspList) }
                }
        }

        // 4. Directorio de Clientes
        observadoresJobs += viewModelScope.launch {
            clientesRepository.observarClientes()
                .catch { Log.e(TAG, "Error escuchando directorio de clientes: ${it.message}", it) }
                .collect { clientes ->
                    _uiState.update { it.copy(directorioClientes = clientes) }
                }
        }

        // 5. Facturación Electrónica SUNAT
        if (farmaciaId.isNotBlank()) {
            observadoresJobs += viewModelScope.launch {
                facturacionConfigRepository.observarEmisor(farmaciaId)
                    .catch { Log.e(TAG, "Error escuchando emisor fiscal: ${it.message}", it) }
                    .collect { emisor ->
                        ultimoEmisor = emisor
                        val completo = emisor?.estaCompleta == true
                        _uiState.update { it.copy(emisorCompleto = completo) }
                        recalcularChecklist()
                    }
            }
        }
    }

    private fun recalcularChecklist() {
        val estado = _uiState.value
        val checklistActualizado = GestorSesionPos.calcularChecklist(
            estadoCaja = estado.estadoCaja,
            posConfig = estado.posConfig,
            metodosActivos = estado.metodosPagoDisponibles,
            emisor = ultimoEmisor
        )

        _uiState.update {
            it.copy(
                checklist = checklistActualizado,
                emisorCompleto = ultimoEmisor?.estaCompleta == true,
                checklistCargado = true
            )
        }
    }

    private fun verificarYRecuperarBorrador(estadoCaja: EstadoCaja = _uiState.value.estadoCaja) {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        val cajeroId = SessionManager.idCajera
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return

        viewModelScope.launch {
            val res = GestorBorradorPos.recuperarBorrador(
                farmaciaId = farmaciaId,
                sucursalId = sucursalId,
                cajeroId = cajeroId,
                estadoCaja = estadoCaja,
                posConfig = _uiState.value.posConfig,
                ventasRepository = ventasRepository,
                inventarioRepository = inventarioRepository,

                productosEnCarritoMap = productosEnCarrito
            )

            when (res) {
                is ResultadoRecuperacionBorrador.SinBorrador -> Unit
                is ResultadoRecuperacionBorrador.FalloLectura -> {
                    _uiState.update { it.copy(error = res.motivo) }
                }
                is ResultadoRecuperacionBorrador.VentaYaRegistrada -> {
                    _uiState.update {
                        it.copy(carrito = emptyList(), mensajeExito = res.mensajeExito)
                    }
                }
                is ResultadoRecuperacionBorrador.Descartado -> {
                    _uiState.update {
                        it.copy(
                            carrito = emptyList(),
                            mapaDisponibilidad = emptyMap(),
                            error = res.motivo
                        )
                    }
                    sincronizarObservacionProductos()
                }
                is ResultadoRecuperacionBorrador.Exito -> {
                    _uiState.update {
                        ValidadorCobroPos.autoAjustarLineasPago(
                            it.copy(
                                carrito = res.items,
                                mapaDisponibilidad = res.mapaDisponibilidad,
                                cliente = res.cliente,
                                descuento = res.descuento,
                                idempotenciaIdActual = res.idempotenciaId,
                                mensajeExito = res.mensajeExito,
                                error = res.error
                            )
                        )
                    }
                    persistirBorradorActual()
                    sincronizarObservacionProductos()
                }
            }
        }
    }

    private fun persistirBorradorActual() {
        GestorBorradorPos.persistirBorradorActual(
            farmaciaId = SessionManager.clienteIdGarantizado,
            sucursalId = SessionManager.sucursalIdEfectiva,
            cajeroId = SessionManager.idCajera,
            state = _uiState.value
        )
    }

    private fun sincronizarObservacionProductos() {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            jobObservadorProductosActivos?.cancel()
            jobObservadorProductosActivos = null
            ultimosIdsObservados = emptySet()
            return
        }

        val state = _uiState.value
        val idsResultados = state.resultadosBusqueda.map { it.indice }.filter { it.isNotBlank() }
        val idsCarrito = state.carrito.map { it.productoId }.filter { it.isNotBlank() }
        val nuevosIds = (idsResultados + idsCarrito).distinct().filterNot { it.startsWith("mock_") }.toSet()

        if (nuevosIds == ultimosIdsObservados && jobObservadorProductosActivos?.isActive == true) return
        ultimosIdsObservados = nuevosIds

        jobObservadorProductosActivos?.cancel()
        if (nuevosIds.isEmpty()) {
            jobObservadorProductosActivos = null
            return
        }

        jobObservadorProductosActivos = viewModelScope.launch {
            inventarioRepository.observarProductosPorIds(farmaciaId, sucursalId, nuevosIds.toList())
                .catch { e ->
                    Log.e(TAG, "Error en observador de productos activos: ${e.message}", e)
                    ultimosIdsObservados = emptySet()
                    _uiState.update { actual ->
                        actual.copy(error = "No se pudo actualizar stock/precio (${e.message ?: "sin conexión"}). Se reintentará al moverte.")
                    }
                }
                .collect { productosFrescos ->
                    val syncRes = SincronizadorInventarioPos.aplicarProductosFrescos(
                        state = _uiState.value,
                        productosFrescos = productosFrescos,
                        productosEnCarrito = productosEnCarrito
                    )
                    var estadoNuevo = syncRes.estado
                    var avisoNuevo = syncRes.aviso
                    // Borrado real: el vivo por chunks puede llegar parcial, así que la
                    // ausencia solo se confirma con una lectura completa. Sin red no se asume nada.
                    val recibidos = productosFrescos.map { it.indice }.toSet()
                    idsBorradosConfirmados.retainAll { id ->
                        id !in recibidos && estadoNuevo.carrito.any { it.productoId == id }
                    }
                    val sospechosos = estadoNuevo.carrito.filter { item ->
                        item.productoId !in recibidos &&
                            !item.productoId.startsWith("mock_") &&
                            item.productoId !in idsBorradosConfirmados
                    }
                    if (sospechosos.isNotEmpty()) {
                        val conf = inventarioRepository.obtenerMoldesFrescos(
                            farmaciaId,
                            sucursalId,
                            sospechosos.map { it.productoId }
                        )
                        val mapaConf = conf.getOrNull()
                        if (mapaConf != null) {
                            mapaConf.forEach { (id, molde) -> productosEnCarrito[id] = molde }
                            val nuevosBorrados = sospechosos
                                .filter { it.productoId !in mapaConf.keys }
                                .map { it.productoId }
                                .toSet()
                            if (nuevosBorrados.isNotEmpty()) {
                                idsBorradosConfirmados.addAll(nuevosBorrados)
                                if (avisoNuevo == null) {
                                    val primero = sospechosos.firstOrNull { it.productoId in nuevosBorrados }
                                    avisoNuevo = "'${primero?.nombreProducto ?: "El producto"}' ya no existe en inventario."
                                }
                            }
                        }
                    }
                    if (idsBorradosConfirmados.isNotEmpty()) {
                        idsBorradosConfirmados.forEach { productosEnCarrito.remove(it) }
                        val mapaBloq = estadoNuevo.mapaDisponibilidad.toMutableMap()
                        var cambioMapa = false
                        estadoNuevo.carrito.forEach { item ->
                            if (item.productoId in idsBorradosConfirmados) {
                                val clave = "${item.productoId}_${item.presentacionId}"
                                val bloqueado = DisponibilidadItemCarrito.ProductoAgotado(
                                    "'${item.nombreProducto}' ya no existe en inventario."
                                )
                                if (mapaBloq[clave] != bloqueado) {
                                    mapaBloq[clave] = bloqueado
                                    cambioMapa = true
                                }
                            }
                        }
                        if (cambioMapa) estadoNuevo = estadoNuevo.copy(mapaDisponibilidad = mapaBloq)
                    }
                    if (syncRes.huboCambios || avisoNuevo != null || estadoNuevo != syncRes.estado) {
                        _uiState.update { current ->
                            estadoNuevo.copy(
                                error = avisoNuevo ?: current.error
                            )
                        }
                    }
                }
        }
    }

    /** Limpia el molde cacheado y los borrados confirmados (cambio de sede, venta cobrada, carrito vaciado). */
    private fun limpiarCacheProductos() {
        productosEnCarrito.clear()
        idsBorradosConfirmados.clear()
    }

    /** R8: reintento manual del listener de frescura tras un aviso no bloqueante. */
    fun reintentarFrescura() {
        ultimosIdsObservados = emptySet()
        sincronizarObservacionProductos()
    }

    // ───────────────────────────── BÚSQUEDA DE PRODUCTOS ─────────────────────────────

    fun onBusquedaChange(texto: String) {
        val check = ReglaBloqueoTurnoCaja.validarOperacionMutante(
            _uiState.value.estadoCaja,
            "agregar productos al carrito",
            SessionManager.idCajera
        )
        if (check.isFailure) {
            _uiState.update {
                it.copy(
                    busquedaTexto = "",
                    buscando = false,
                    resultadosBusqueda = emptyList(),
                    busquedaTruncada = false,
                    busquedaSinResultados = false,
                    error = check.exceptionOrNull()?.message
                )
            }
            return
        }
        _uiState.update { it.copy(busquedaTexto = texto, busquedaSinResultados = false) }
        jobBusqueda?.cancel()

        if (texto.trim().isBlank()) {
            _uiState.update {
                val alerta = if (it.alertaItemProducto?.origen == OrigenAlertaProducto.BUSCADOR) null else it.alertaItemProducto
                it.copy(
                    buscando = false,
                    resultadosBusqueda = emptyList(),
                    busquedaTruncada = false,
                    busquedaSinResultados = false,
                    alertaItemProducto = alerta
                )
            }
            sincronizarObservacionProductos()
            return
        }

        jobBusqueda = viewModelScope.launch {
            delay(200)
            _uiState.update { it.copy(buscando = true) }
            try {
                val farmaciaId = SessionManager.clienteIdGarantizado
                val sucursalId = SessionManager.sucursalIdEfectiva
                val hallazgo = BuscadorProductosPos.buscarTodoLoQueCoincida(inventarioRepository, farmaciaId, sucursalId, texto)
                val moldes = hallazgo.productos

                if (moldes.size == 1 && BuscadorProductosPos.esCoincidenciaExactaCodigo(moldes.first(), texto)) {
                    if (esReboteEscaner(texto)) {
                        _uiState.update {
                            it.copy(
                                busquedaTexto = "",
                                buscando = false,
                                resultadosBusqueda = emptyList(),
                                busquedaTruncada = false,
                                busquedaSinResultados = false
                            )
                        }
                        return@launch
                    }
                    val unicoProd = moldes.first()
                    val presResuelta = unicoProd.resolverPresentacionPorCodigo(texto)
                    val cantEnCarro = _uiState.value.carrito.any { it.productoId == unicoProd.indice && it.presentacionId == presResuelta.presentacionId }
                    val origenAlerta = if (cantEnCarro) OrigenAlertaProducto.CARRITO else OrigenAlertaProducto.BUSCADOR
                    agregarItemResuelto(unicoProd, presResuelta, 1, origenAlerta)
                    if (!cantEnCarro && _uiState.value.carrito.none { it.productoId == unicoProd.indice && it.presentacionId == presResuelta.presentacionId }) {
                        _uiState.update {
                            it.copy(
                                buscando = false,
                                resultadosBusqueda = listOf(unicoProd),
                                busquedaTruncada = false,
                                busquedaSinResultados = false
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                busquedaTexto = "",
                                buscando = false,
                                resultadosBusqueda = emptyList(),
                                busquedaTruncada = false,
                                busquedaSinResultados = false
                            )
                        }
                    }
                    sincronizarObservacionProductos()
                    return@launch
                }

                _uiState.update {
                    it.copy(
                        buscando = false,
                        resultadosBusqueda = moldes,
                        busquedaTruncada = hallazgo.truncada,
                        busquedaSinResultados = moldes.isEmpty(),
                        error = null
                    )
                }
                sincronizarObservacionProductos()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e(TAG, "Error buscando productos en POS: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        buscando = false,
                        resultadosBusqueda = emptyList(),
                        busquedaSinResultados = false,
                        error = e.message ?: "Error al buscar producto"
                    )
                }
            }
        }
    }

    fun ejecutarBusquedaInmediata() {
        val check = ReglaBloqueoTurnoCaja.validarOperacionMutante(
            _uiState.value.estadoCaja,
            "agregar productos al carrito",
            SessionManager.idCajera
        )
        if (check.isFailure) {
            _uiState.update {
                it.copy(
                    busquedaTexto = "",
                    buscando = false,
                    resultadosBusqueda = emptyList(),
                    busquedaTruncada = false,
                    busquedaSinResultados = false,
                    error = check.exceptionOrNull()?.message
                )
            }
            return
        }
        val texto = _uiState.value.busquedaTexto.trim()
        if (texto.isBlank()) return
        jobBusqueda?.cancel()

        jobBusqueda = viewModelScope.launch {
            _uiState.update { it.copy(buscando = true) }
            try {
                val farmaciaId = SessionManager.clienteIdGarantizado
                val sucursalId = SessionManager.sucursalIdEfectiva
                val hallazgo = BuscadorProductosPos.buscarTodoLoQueCoincida(inventarioRepository, farmaciaId, sucursalId, texto)
                val moldes = hallazgo.productos

                val matchExacto = moldes.firstOrNull { BuscadorProductosPos.esCoincidenciaExactaCodigo(it, texto) }
                if (matchExacto != null) {
                    if (esReboteEscaner(texto)) {
                        _uiState.update {
                            it.copy(
                                busquedaTexto = "",
                                buscando = false,
                                resultadosBusqueda = emptyList(),
                                busquedaTruncada = false,
                                busquedaSinResultados = false
                            )
                        }
                        return@launch
                    }
                    val presResuelta = matchExacto.resolverPresentacionPorCodigo(texto)
                    val cantEnCarro = _uiState.value.carrito.any { it.productoId == matchExacto.indice && it.presentacionId == presResuelta.presentacionId }
                    val origenAlerta = if (cantEnCarro) OrigenAlertaProducto.CARRITO else OrigenAlertaProducto.BUSCADOR
                    agregarItemResuelto(matchExacto, presResuelta, 1, origenAlerta)
                    if (!cantEnCarro && _uiState.value.carrito.none { it.productoId == matchExacto.indice && it.presentacionId == presResuelta.presentacionId }) {
                        _uiState.update {
                            it.copy(
                                buscando = false,
                                resultadosBusqueda = listOf(matchExacto),
                                busquedaTruncada = false,
                                busquedaSinResultados = false
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                busquedaTexto = "",
                                buscando = false,
                                resultadosBusqueda = emptyList(),
                                busquedaTruncada = false,
                                busquedaSinResultados = false
                            )
                        }
                    }
                    sincronizarObservacionProductos()
                    return@launch
                }

                _uiState.update {
                    it.copy(
                        buscando = false,
                        resultadosBusqueda = moldes,
                        busquedaTruncada = hallazgo.truncada,
                        busquedaSinResultados = moldes.isEmpty(),
                        error = null
                    )
                }
                sincronizarObservacionProductos()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e(TAG, "Error en búsqueda inmediata POS: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        buscando = false,
                        resultadosBusqueda = emptyList(),
                        busquedaSinResultados = false,
                        error = e.message ?: "Error al buscar producto"
                    )
                }
            }
        }
    }

    fun limpiarBusqueda() {
        jobBusqueda?.cancel()
        _uiState.update {
            val alerta = if (it.alertaItemProducto?.origen == OrigenAlertaProducto.BUSCADOR) null else it.alertaItemProducto
            it.copy(
                busquedaTexto = "",
                buscando = false,
                resultadosBusqueda = emptyList(),
                busquedaTruncada = false,
                busquedaSinResultados = false,
                alertaItemProducto = alerta
            )
        }
        sincronizarObservacionProductos()
    }

    // ───────────────────────────── CARRITO DE VENTAS ─────────────────────────────

    fun agregarAlCarrito(
        producto: MoldeProductos,
        presentacion: PresentacionProducto,
        cantidadInicial: Int = 1,
        origen: OrigenAlertaProducto = OrigenAlertaProducto.BUSCADOR
    ) {
        val check = ReglaBloqueoTurnoCaja.validarOperacionMutante(
            _uiState.value.estadoCaja,
            "agregar productos al carrito",
            SessionManager.idCajera
        )
        if (check.isFailure) {
            _uiState.update { it.copy(error = check.exceptionOrNull()?.message) }
            return
        }
        val res = ResolvedProductPresentation(
            presentacionId = presentacion.presentacionId,
            nombrePresentacion = presentacion.nombre,
            cantidadUnidades = presentacion.cantidad,
            precioVenta = presentacion.precioventa
        )
        agregarItemResuelto(producto, res, cantidadInicial, origen)
    }

    private fun agregarItemResuelto(
        producto: MoldeProductos,
        res: ResolvedProductPresentation,
        cantidadInicial: Int = 1,
        origen: OrigenAlertaProducto = OrigenAlertaProducto.BUSCADOR
    ) {
        if (_uiState.value.procesandoCobro || _uiState.value.suspendiendoVenta || _uiState.value.reanudandoVentaId != null || _uiState.value.vaciandoCarrito) return
        val checkTurno = ReglaBloqueoTurnoCaja.validarOperacionMutante(
            _uiState.value.estadoCaja,
            "agregar productos al carrito",
            SessionManager.idCajera
        )
        if (checkTurno.isFailure) {
            _uiState.update { it.copy(error = checkTurno.exceptionOrNull()?.message) }
            return
        }

        val (nuevoEstado, persistir) = GestorAccionesCarritoPos.agregarItemResuelto(
            estado = _uiState.value,
            producto = producto,
            res = res,
            cantidadInicial = cantidadInicial,
            origen = origen,

            productosEnCarrito = productosEnCarrito
        )

        _uiState.value = nuevoEstado
        if (persistir) {
            persistirBorradorActual()
            sincronizarObservacionProductos()
        }
    }

    fun cambiarCantidadItem(
        productoId: String,
        presentacionId: String,
        delta: Int,
        origen: OrigenAlertaProducto = OrigenAlertaProducto.CARRITO
    ) {
        if (_uiState.value.procesandoCobro || _uiState.value.suspendiendoVenta || _uiState.value.reanudandoVentaId != null || _uiState.value.vaciandoCarrito) return
        val check = ReglaBloqueoTurnoCaja.validarOperacionMutante(
            _uiState.value.estadoCaja,
            "modificar el carrito de venta",
            SessionManager.idCajera
        )
        if (check.isFailure) {
            _uiState.update { it.copy(error = check.exceptionOrNull()?.message) }
            return
        }

        val itemActual = _uiState.value.carrito.firstOrNull { it.productoId == productoId && it.presentacionId == presentacionId }
        if (itemActual != null && itemActual.cantidad + delta <= 0) {
            eliminarItemCarrito(productoId, presentacionId)
            return
        }

        _uiState.value = GestorAccionesCarritoPos.cambiarCantidad(
            estado = _uiState.value,
            productoId = productoId,
            presentacionId = presentacionId,
            delta = delta,
            origen = origen,

            productosEnCarrito = productosEnCarrito
        )
        persistirBorradorActual()
        sincronizarObservacionProductos()
    }

    fun setCantidadItem(
        productoId: String,
        presentacionId: String,
        cantidadDeseada: Int,
        origen: OrigenAlertaProducto = OrigenAlertaProducto.CARRITO
    ) {
        if (_uiState.value.procesandoCobro || _uiState.value.suspendiendoVenta || _uiState.value.reanudandoVentaId != null || _uiState.value.vaciandoCarrito) return
        val check = ReglaBloqueoTurnoCaja.validarOperacionMutante(
            _uiState.value.estadoCaja,
            "modificar el carrito de venta",
            SessionManager.idCajera
        )
        if (check.isFailure) {
            _uiState.update { it.copy(error = check.exceptionOrNull()?.message) }
            return
        }

        _uiState.value = GestorAccionesCarritoPos.setCantidad(
            estado = _uiState.value,
            productoId = productoId,
            presentacionId = presentacionId,
            cantidadDeseada = cantidadDeseada,
            origen = origen,

            productosEnCarrito = productosEnCarrito
        )
        persistirBorradorActual()
        sincronizarObservacionProductos()
    }

    fun eliminarItemCarrito(productoId: String, presentacionId: String) {
        if (_uiState.value.procesandoCobro || _uiState.value.suspendiendoVenta || _uiState.value.reanudandoVentaId != null || _uiState.value.vaciandoCarrito) return
        val check = ReglaBloqueoTurnoCaja.validarOperacionMutante(
            _uiState.value.estadoCaja,
            "modificar el carrito de venta",
            SessionManager.idCajera
        )
        if (check.isFailure) {
            _uiState.update { it.copy(error = check.exceptionOrNull()?.message) }
            return
        }
        val itemEliminado = _uiState.value.carrito.find {
            it.productoId == productoId && it.presentacionId == presentacionId
        }
        val carritoActual = _uiState.value.carrito.filterNot {
            it.productoId == productoId && it.presentacionId == presentacionId
        }
        if (carritoActual.none { it.productoId == productoId }) {
            productosEnCarrito.remove(productoId)
        }
        val nuevoMapa = DisponibilidadStockPos.calcularMapaDisponibilidad(
            carrito = carritoActual,
            mapaProductos = productosEnCarrito,
            productosBuscador = _uiState.value.resultadosBusqueda,

        )
        val nuevoToken = System.currentTimeMillis()
        _uiState.update {
            ValidadorCobroPos.autoAjustarLineasPago(
                it.copy(
                    carrito = carritoActual,
                    mapaDisponibilidad = nuevoMapa,
                    itemEliminadoParaDeshacer = itemEliminado,
                    tokenDeshacerItem = nuevoToken
                )
            )
        }
        persistirBorradorActual()
        sincronizarObservacionProductos()

        jobLimpiarDeshacer?.cancel()
        jobLimpiarDeshacer = viewModelScope.launch {
            delay(5000L)
            _uiState.update {
                if (it.tokenDeshacerItem == nuevoToken) {
                    it.copy(itemEliminadoParaDeshacer = null, tokenDeshacerItem = 0L)
                } else it
            }
        }
    }

    fun deshacerEliminarItem() {
        jobLimpiarDeshacer?.cancel()
        val itemParaRestaurar = _uiState.value.itemEliminadoParaDeshacer ?: return
        val carritoActual = _uiState.value.carrito.toMutableList()
        if (carritoActual.none { it.productoId == itemParaRestaurar.productoId && it.presentacionId == itemParaRestaurar.presentacionId }) {
            carritoActual.add(itemParaRestaurar)
            val nuevoMapa = DisponibilidadStockPos.calcularMapaDisponibilidad(
                carrito = carritoActual,
                mapaProductos = productosEnCarrito,
                productosBuscador = _uiState.value.resultadosBusqueda,

            )
            _uiState.update {
                ValidadorCobroPos.autoAjustarLineasPago(
                    it.copy(
                        carrito = carritoActual,
                        mapaDisponibilidad = nuevoMapa,
                        itemEliminadoParaDeshacer = null,
                        tokenDeshacerItem = 0L
                    )
                )
            }
            persistirBorradorActual()
            sincronizarObservacionProductos()
        } else {
            _uiState.update { it.copy(itemEliminadoParaDeshacer = null, tokenDeshacerItem = 0L) }
        }
    }

    fun descartarDeshacerItem() {
        jobLimpiarDeshacer?.cancel()
        _uiState.update { it.copy(itemEliminadoParaDeshacer = null, tokenDeshacerItem = 0L) }
    }

    fun cambiarPresentacionItem(
        productoId: String,
        presentacionIdActual: String,
        nuevaPresentacionId: String
    ) {
        if (_uiState.value.procesandoCobro || _uiState.value.suspendiendoVenta || _uiState.value.reanudandoVentaId != null || _uiState.value.vaciandoCarrito) return
        val check = ReglaBloqueoTurnoCaja.validarOperacionMutante(
            _uiState.value.estadoCaja,
            "modificar el carrito de venta",
            SessionManager.idCajera
        )
        if (check.isFailure) {
            _uiState.update { it.copy(error = check.exceptionOrNull()?.message) }
            return
        }
        val producto = productosEnCarrito[productoId]
            ?: _uiState.value.resultadosBusqueda.firstOrNull { it.indice == productoId }
        if (producto == null) {
            _uiState.update { it.copy(error = "No se encontró la información del producto para cambiar presentación.") }
            return
        }

        val maxDisponible = DisponibilidadStockPos.calcularStockMaximoPresentacion(
            producto = producto,
            presentacionId = nuevaPresentacionId,

        )

        val res = GestorCarritoPos.cambiarPresentacion(
            carritoActual = _uiState.value.carrito,
            producto = producto,
            presentacionIdActual = presentacionIdActual,
            nuevaPresentacionId = nuevaPresentacionId,
            maxDisponible = maxDisponible
        )

        when (res) {
            is ResultadoCarrito.Error -> {
                notificarAlertaProducto(productoId, presentacionIdActual, res.mensaje, OrigenAlertaProducto.CARRITO)
            }
            is ResultadoCarrito.Exito -> {
                val nuevoMapa = DisponibilidadStockPos.calcularMapaDisponibilidad(
                    carrito = res.nuevoCarrito,
                    mapaProductos = productosEnCarrito,
                    productosBuscador = _uiState.value.resultadosBusqueda,

                )
                _uiState.update { state ->
                    ValidadorCobroPos.autoAjustarLineasPago(
                        state.copy(
                            carrito = res.nuevoCarrito,
                            mapaDisponibilidad = nuevoMapa,
                            error = null,
                            mensajeExito = res.mensajeAlerta
                        )
                    )
                }
                persistirBorradorActual()
                sincronizarObservacionProductos()
            }
        }
    }

    fun vaciarCarrito() {
        if (_uiState.value.procesandoCobro || _uiState.value.suspendiendoVenta || _uiState.value.reanudandoVentaId != null || _uiState.value.vaciandoCarrito) return
        val check = ReglaBloqueoTurnoCaja.validarOperacionMutante(
            _uiState.value.estadoCaja,
            "modificar el carrito de venta",
            SessionManager.idCajera
        )
        if (check.isFailure) {
            _uiState.update { it.copy(error = check.exceptionOrNull()?.message) }
            return
        }
        if (_uiState.value.carrito.isEmpty() && _uiState.value.busquedaTexto.isBlank()) {
            return
        }

        _uiState.update { it.copy(vaciandoCarrito = true) }
        try {
            jobBusqueda?.cancel()
            jobLimpiarDeshacer?.cancel()
            limpiarCacheProductos()
            jobObservadorProductosActivos?.cancel()
            jobObservadorProductosActivos = null
            ultimosIdsObservados = emptySet()

            _uiState.update {
                it.copy(
                    vaciandoCarrito = false,
                    carrito = emptyList(),
                    mapaDisponibilidad = emptyMap(),
                    alertaItemProducto = null,
                    cliente = ClienteDeVenta(),
                    descuento = 0.0,
                    resultadoConsultaDoc = null,
                    mostrarOverlayCobro = false,
                    mostrarDialogoDescuento = false,
                    mostrarDialogoCliente = false,
                    mostrarDialogoSuspender = false,
                    lineasPago = emptyList(),
                    idempotenciaIdActual = "",
                    busquedaTexto = "",
                    buscando = false,
                    resultadosBusqueda = emptyList(),
                    itemEliminadoParaDeshacer = null,
                    tokenDeshacerItem = 0L,
                    error = null,
                    mensajeExito = null,
                    imprimiendoTicket = false,
                    mensajeImpresion = null,
                    errorImpresion = null
                )
            }

            GestorBorradorPos.limpiarBorrador(
                farmaciaId = SessionManager.clienteIdGarantizado,
                sucursalId = SessionManager.sucursalIdEfectiva,
                cajeroId = SessionManager.idCajera
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error vaciando carrito: ${e.message}", e)
            _uiState.update {
                it.copy(
                    vaciandoCarrito = false,
                    error = e.message ?: "No se pudo vaciar el carrito."
                )
            }
        }
    }

    // ───────────────────────────── DESCUENTOS Y RECETAS ─────────────────────────────

    fun abrirDialogoDescuento() {
        if (_uiState.value.procesandoCobro || _uiState.value.suspendiendoVenta || _uiState.value.reanudandoVentaId != null || _uiState.value.vaciandoCarrito) return
        val check = ReglaBloqueoTurnoCaja.validarOperacionMutante(
            _uiState.value.estadoCaja,
            "modificar el carrito de venta",
            SessionManager.idCajera
        )
        if (check.isFailure) {
            _uiState.update { it.copy(error = check.exceptionOrNull()?.message) }
            return
        }
        _uiState.update { it.copy(mostrarDialogoDescuento = true, error = null) }
    }

    fun cerrarDialogoDescuento() {
        _uiState.update { it.copy(mostrarDialogoDescuento = false) }
    }

    fun setDescuento(monto: Double) {
        aplicarDescuento(monto)
    }

    fun ajustarDescuentoAlTope() {
        if (_uiState.value.procesandoCobro || _uiState.value.suspendiendoVenta || _uiState.value.reanudandoVentaId != null || _uiState.value.vaciandoCarrito) return
        val check = ReglaBloqueoTurnoCaja.validarOperacionMutante(
            _uiState.value.estadoCaja,
            "modificar el carrito de venta",
            SessionManager.idCajera
        )
        if (check.isFailure) {
            _uiState.update { it.copy(error = check.exceptionOrNull()?.message) }
            return
        }
        val subtotal = _uiState.value.subtotal
        if (subtotal <= 0.0 || _uiState.value.descuento <= 0.0) return

        when (val res = GestorDescuentosPos.calcularAjusteAlTope(subtotal, _uiState.value.posConfig)) {
            is ResultadoDescuento.Error -> {
                _uiState.update { it.copy(error = res.mensaje) }
            }
            is ResultadoDescuento.Exito -> {
                _uiState.update {
                    ValidadorCobroPos.autoAjustarLineasPago(
                        it.copy(
                    descuento = res.nuevoDescuento,
                            error = null,
                            mensajeExito = res.mensajeAviso
                        )
                    )
                }
                persistirBorradorActual()
            }
        }
    }

    fun aplicarDescuento(monto: Double) {
        if (_uiState.value.procesandoCobro || _uiState.value.suspendiendoVenta || _uiState.value.reanudandoVentaId != null || _uiState.value.vaciandoCarrito) return
        val check = ReglaBloqueoTurnoCaja.validarOperacionMutante(
            _uiState.value.estadoCaja,
            "modificar el carrito de venta",
            SessionManager.idCajera
        )
        if (check.isFailure) {
            _uiState.update { it.copy(error = check.exceptionOrNull()?.message) }
            return
        }

        when (val res = GestorDescuentosPos.validarYAplicarDescuento(
            monto = monto,
            subtotal = _uiState.value.subtotal,
            posConfig = _uiState.value.posConfig
        )) {
            is ResultadoDescuento.Error -> {
                _uiState.update { it.copy(error = res.mensaje) }
            }
            is ResultadoDescuento.Exito -> {
                _uiState.update {
                    ValidadorCobroPos.autoAjustarLineasPago(
                        it.copy(
                            descuento = res.nuevoDescuento,
                            mostrarDialogoDescuento = false,
                            error = null,
                            mensajeExito = res.mensajeAviso
                        )
                    )
                }
                persistirBorradorActual()
            }
        }
    }

    fun setRecetaItemVerificada(productoId: String, presentacionId: String, verificada: Boolean) {
        if (_uiState.value.procesandoCobro || _uiState.value.suspendiendoVenta || _uiState.value.reanudandoVentaId != null || _uiState.value.vaciandoCarrito) return
        val check = ReglaBloqueoTurnoCaja.validarOperacionMutante(
            _uiState.value.estadoCaja,
            "modificar el carrito de venta",
            SessionManager.idCajera
        )
        if (check.isFailure) {
            _uiState.update { it.copy(error = check.exceptionOrNull()?.message) }
            return
        }
        val carritoActual = _uiState.value.carrito.map { item ->
            if (item.productoId == productoId && item.presentacionId == presentacionId && item.requiereReceta) {
                item.copy(recetaVerificada = verificada)
            } else item
        }
        _uiState.update { it.copy(carrito = carritoActual, error = null) }
        persistirBorradorActual()
    }

    // ───────────────────────────── CLIENTE Y CONSULTAS ─────────────────────────────

    fun abrirDialogoCliente() {
        _uiState.update { it.copy(mostrarDialogoCliente = true, error = null) }
    }

    fun cerrarDialogoCliente() {
        _uiState.update { it.copy(mostrarDialogoCliente = false) }
    }

    fun establecerCliente(cliente: ClienteDeVenta) {
        val idEnlazado = if (cliente.tipoDocumento != "NINGUNO" && cliente.numeroDocumento.isNotBlank()) {
            _uiState.value.directorioClientes.firstOrNull { it.numeroDocumento == cliente.numeroDocumento.trim() }?.id
                ?: cliente.numeroDocumento.trim()
        } else ""

        _uiState.update {
            it.copy(
                cliente = cliente.copy(clienteId = idEnlazado),
                mostrarDialogoCliente = false
            )
        }
        persistirBorradorActual()
    }

    fun guardarClienteYEstablecer(cliente: ClienteDeVenta, guardarEnDirectorio: Boolean = true) {
        viewModelScope.launch {
            if (guardarEnDirectorio) {
                val res = GestorClientesPos.guardarClienteEnDirectorio(
                    clientesRepository = clientesRepository,
                    cliente = cliente,
                    creadoPor = SessionManager.nombreUsuario
                )
                res.onFailure { err ->
                    _uiState.update { it.copy(error = "Venta enlazada, pero la ficha no se guardó en el directorio: ${err.message}") }
                }
            }
            val numLimpio = cliente.numeroDocumento.filter { it.isDigit() }.trim()
            val clienteSaneado = cliente.copy(
                tipoDocumento = if (numLimpio.isBlank()) "NINGUNO" else cliente.tipoDocumento.trim().uppercase(),
                numeroDocumento = numLimpio,
                nombre = cliente.nombre.trim(),
                clienteId = numLimpio
            )
            _uiState.update { it.copy(cliente = clienteSaneado, mostrarDialogoCliente = false) }
            persistirBorradorActual()
        }
    }

    fun consultarDocumentoCliente(tipo: String, numero: String) {
        jobConsultaDoc?.cancel()
        jobConsultaDoc = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    consultandoDoc = true,
                    resultadoConsultaDoc = null,
                    error = null
                )
            }
            val res = GestorClientesPos.consultarDocumento(tipo, numero, _uiState.value.directorioClientes)
            _uiState.update {
                it.copy(
                    consultandoDoc = false,
                    resultadoConsultaDoc = res
                )
            }
        }
    }

    fun aplicarResultadoCliente(res: ResultadoDocUi.Encontrado) {
        jobConsultaDoc?.cancel()
        val nuevoCliente = ClienteDeVenta(
            tipoDocumento = res.tipo,
            numeroDocumento = res.numero,
            nombre = res.nombreCompleto,
            direccion = res.direccion,
            clienteId = res.numero
        )
        _uiState.update {
            it.copy(
                cliente = nuevoCliente,
                consultandoDoc = false,
                resultadoConsultaDoc = null,
                mensajeExito = "Cliente asignado a la venta: ${res.nombreCompleto}"
            )
        }
        persistirBorradorActual()
    }

    fun limpiarResultadoConsultaDoc() {
        jobConsultaDoc?.cancel()
        _uiState.update { it.copy(consultandoDoc = false, resultadoConsultaDoc = null) }
    }

    fun limpiarError() {
        _uiState.update { it.copy(error = null) }
    }

    fun consultarDocumentoAuto(numero: String) {
        val numLimpio = numero.filter { it.isDigit() }.trim()
        if (numLimpio.isBlank()) {
            limpiarCliente()
            limpiarResultadoConsultaDoc()
            return
        }
        val tipo = when (numLimpio.length) {
            8 -> "DNI"
            11 -> "RUC"
            else -> {
                limpiarResultadoConsultaDoc()
                return
            }
        }
        consultarDocumentoCliente(tipo, numLimpio)
    }

    fun asignarClienteManual(
        tipo: String,
        numero: String,
        nombre: String,
        direccion: String = "",
        guardarEnDirectorio: Boolean = true
    ) {
        jobConsultaDoc?.cancel()
        val resValidacion = GestorClientesPos.validarClienteManual(tipo, numero, nombre, direccion)
        resValidacion.onFailure { err ->
            _uiState.update { it.copy(error = err.message) }
            return
        }
        val nuevoCliente = resValidacion.getOrThrow()

        _uiState.update {
            it.copy(
                cliente = nuevoCliente,
                consultandoDoc = false,
                mostrarDialogoCliente = false,
                error = null,
                mensajeExito = "Cliente asignado a la venta: ${nuevoCliente.nombre}"
            )
        }
        persistirBorradorActual()

        if (guardarEnDirectorio && nuevoCliente.numeroDocumento.isNotBlank()) {
            viewModelScope.launch {
                val resDir = try {
                    GestorClientesPos.guardarClienteEnDirectorio(
                        clientesRepository = clientesRepository,
                        cliente = nuevoCliente,
                        creadoPor = SessionManager.nombreUsuario
                    )
                } catch (e: Exception) {
                    Result.failure(e)
                }
                if (resDir.isFailure) {
                    val causa = resDir.exceptionOrNull()?.message ?: "sin conexión"
                    Log.w(TAG, "No se pudo auto-guardar en directorio: $causa")
                    _uiState.update { actual ->
                        actual.copy(mensajeExito = "Cliente asignado a la venta: ${nuevoCliente.nombre} (no quedó guardado: $causa).")
                    }
                }
            }
        }
    }

    fun limpiarCliente() {
        jobConsultaDoc?.cancel()
        _uiState.update {
            it.copy(
                cliente = ClienteDeVenta(
                    tipoDocumento = "NINGUNO",
                    numeroDocumento = "",
                    nombre = "Consumidor Final",
                    clienteId = ""
                ),
                consultandoDoc = false,
                resultadoConsultaDoc = null,
                error = null
            )
        }
        persistirBorradorActual()
    }

    // ───────────────────────────── FLUJO DE COBRO E IDEMPOTENCIA ─────────────────────────────

    private fun mostrarFaltasParaCobrar(faltas: List<String>): Boolean {
        if (faltas.isEmpty()) return true
        _uiState.update {
            it.copy(error = "Te falta para cobrar:\n" + faltas.joinToString("\n") { "• $it" })
        }
        return false
    }

    fun abrirOverlayCobro() {
        if (_uiState.value.procesandoCobro || _uiState.value.suspendiendoVenta || _uiState.value.reanudandoVentaId != null || _uiState.value.vaciandoCarrito) return
        val estadoActual = _uiState.value
        val faltas = ValidadorCobroPos.motivosNoListoParaCobrar(
            estado = estadoActual,
            validarPago = false
        )
        if (!mostrarFaltasParaCobrar(faltas)) return
        continuarAperturaCobro(estadoActual)
    }

    private fun continuarAperturaCobro(estadoActual: NuevaVentaUiState) {
        val total = estadoActual.total
        val idIdem = estadoActual.idempotenciaIdActual.ifBlank { "v_${UUID.randomUUID()}" }

        val resDoc = estadoActual.resultadoConsultaDoc
        if (estadoActual.cliente.numeroDocumento.isBlank() && resDoc is ResultadoDocUi.Encontrado &&
            estadoActual.busquedaTexto.isBlank()
        ) {
            aplicarResultadoCliente(resDoc)
        }

        val primerMetodoActivo = estadoActual.metodosPagoDisponibles.firstOrNull { it.tipoId == "EFECTIVO" }
            ?: estadoActual.metodosPagoDisponibles.firstOrNull()
        val tipoMetodoInfo = primerMetodoActivo?.let { act -> TIPOS_PAGO_FIJOS.firstOrNull { it.id == act.tipoId } }
        val lineaDefecto = if (primerMetodoActivo != null) {
            listOf(
                PagoVenta(
                    tipoId = primerMetodoActivo.tipoId,
                    instanciaId = primerMetodoActivo.id,
                    nombreMetodo = tipoMetodoInfo?.nombre ?: primerMetodoActivo.tipoId,
                    monto = total,
                    numeroOperacion = ""
                )
            )
        } else {
            emptyList()
        }

        _uiState.update { current ->
            val conOverlay = current.copy(
                mostrarOverlayCobro = true,
                idempotenciaIdActual = idIdem,
                lineasPago = if (current.lineasPago.isEmpty()) lineaDefecto else current.lineasPago,
                error = null
            )
            ValidadorCobroPos.autoAjustarLineasPago(conOverlay)
        }
        persistirBorradorActual()
    }

    fun cerrarOverlayCobro() {
        if (_uiState.value.procesandoCobro) return
        _uiState.update { it.copy(mostrarOverlayCobro = false) }
    }

    fun actualizarLineasPago(nuevasLineas: List<PagoVenta>) {
        if (_uiState.value.procesandoCobro) return
        val activas = _uiState.value.metodosPagoDisponibles
        if (nuevasLineas.isNotEmpty() && activas.isNotEmpty()) {
            val idsActivas = activas.map { it.id }.toSet()
            val tiposActivos = activas.map { it.tipoId }.toSet()
            val invalida = nuevasLineas.firstOrNull { linea ->
                if (linea.instanciaId.isNotBlank()) linea.instanciaId !in idsActivas
                else linea.tipoId !in tiposActivos
            }
            if (invalida != null) {
                _uiState.update {
                    it.copy(error = "El método '${invalida.nombreMetodo.ifBlank { invalida.tipoId }}' ya no está activo en esta sucursal. Elige uno activo.")
                }
                return
            }
        }
        _uiState.update { it.copy(lineasPago = nuevasLineas) }
    }

    fun confirmarVenta(context: Context? = null) {
        val estado = _uiState.value
        if (estado.procesandoCobro || estado.suspendiendoVenta || estado.reanudandoVentaId != null || estado.vaciandoCarrito) return
        val faltas = ValidadorCobroPos.motivosNoListoParaCobrar(
            estado = estado,
            validarPago = true
        )
        if (!mostrarFaltasParaCobrar(faltas)) return

        viewModelScope.launch {
            _uiState.update { it.copy(procesandoCobro = true, error = null) }
            var ventaExitosa: Venta? = null
            try {
                val res = GestorCobroPos.procesarCobro(
                    ventasRepository = ventasRepository,
                    clientesRepository = clientesRepository,
                    items = estado.carrito,
                    cliente = estado.cliente,
                    pagos = estado.lineasPago,
                    descuento = estado.descuento,
                    confirmoReceta = estado.recetaTodoVerificado,
                    recetaVerificadaPor = if (estado.requiereReceta && estado.recetaTodoVerificado) SessionManager.nombreUsuario else "",
                    recetaVerificadaEnMs = if (estado.requiereReceta && estado.recetaTodoVerificado) HoraServidor.ahoraMs() else 0L,
                    idempotenciaId = estado.idempotenciaIdActual,
                    cajaSesionId = estado.estadoCaja.sesionId,
                    directorioClientes = estado.directorioClientes
                )
                val cobro = res.getOrThrow()
                ventaExitosa = cobro.venta
                aplicarVentaExitosa(cobro.venta, context, cobro.avisoCliente)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                val ventaRecuperada = ventasRepository.consultarVentaPorIdempotencia(estado.idempotenciaIdActual)
                if (ventaRecuperada != null) {
                    ventaExitosa = ventaRecuperada
                    val resDir = try {
                        GestorCobroPos.autoRegistrarClienteEnDirectorio(
                            clientesRepository,
                            ventaRecuperada,
                            estado.directorioClientes
                        )
                    } catch (re: Exception) {
                        Result.failure(re)
                    }
                    val avisoRecuperado = resDir.exceptionOrNull()?.message?.let { "Cliente no quedó guardado ($it)." }
                    aplicarVentaExitosa(ventaRecuperada, context, avisoRecuperado)
                } else {
                    val diag = DiagnosticoOperacionPos.analizar(e)
                    _uiState.update {
                        it.copy(
                            error = diag.mensajeCompleto()
                        )
                    }
                }
            } finally {
                if (ventaExitosa == null) {
                    _uiState.update {
                        it.copy(
                            procesandoCobro = false
                        )
                    }
                    sincronizarObservacionProductos()
                }
            }
        }
    }

    private fun aplicarVentaExitosa(ventaCompletada: Venta, context: Context? = null, avisoCliente: String? = null) {
        GestorBorradorPos.limpiarBorrador(
            farmaciaId = SessionManager.clienteIdGarantizado,
            sucursalId = SessionManager.sucursalIdEfectiva,
            cajeroId = SessionManager.idCajera
        )
        limpiarCacheProductos()
        jobLimpiarDeshacer?.cancel()

        // Foto de la impresora al momento del cobro (R3: la persona lo ve antes de decidir).
        var nombreImpresora = _uiState.value.impresoraNombre
        var hayImpresora = _uiState.value.tieneImpresora
        var btApagado = _uiState.value.bluetoothApagado
        if (context != null) {
            try {
                ImpresionPrefs.init(context)
                hayImpresora = ImpresionPrefs.tieneImpresora
                nombreImpresora = ImpresionPrefs.impresoraNombre.trim()
                btApagado = try {
                    BluetoothImpresoraManager.hayBluetooth(context) &&
                        !BluetoothImpresoraManager.bluetoothEncendido(context)
                } catch (_: Exception) { false }
            } catch (_: Exception) { }
        }
        val intentarImprimir = context != null

        jobConsultaDoc?.cancel()
        jobConsultaDoc = null
        _uiState.update {
            it.copy(
                procesandoCobro = false,
                mostrarOverlayCobro = false,
                ventaExitosa = ventaCompletada,
                carrito = emptyList(),
                descuento = 0.0,
                lineasPago = emptyList(),
                idempotenciaIdActual = "",
                cliente = ClienteDeVenta(),
                itemEliminadoParaDeshacer = null,
                tokenDeshacerItem = 0L,
                tieneImpresora = hayImpresora,
                impresoraNombre = nombreImpresora,
                bluetoothApagado = btApagado,
                imprimiendoTicket = intentarImprimir,
                mensajeImpresion = null,
                errorImpresion = null,
                mensajeExito = "¡Venta ${ventaCompletada.numeroCompleto} registrada exitosamente!" +
                    (avisoCliente?.let { " $it" } ?: ""),
                resultadoConsultaDoc = null,
                consultandoDoc = false,
                busquedaTexto = "",
                buscando = false,
                resultadosBusqueda = emptyList(),
                busquedaTruncada = false,
                busquedaSinResultados = false,
                mapaDisponibilidad = emptyMap(),
                alertaItemProducto = null
            )
        }
        sincronizarObservacionProductos()

        // Boleta Bluetooth en segundo plano: la venta YA quedó guardada.
        // La persona ve "Enviando a la impresora…" y luego la verdad:
        // enviada (verifica el papel) o pendiente (reimprime en Ventas del día).
        // Fallar el papel jamás la pierde ni la duplica (R3). Nada de PDF.
        // Cierre del resultado: automático SOLO cuando todo salió bien. Si el
        // papel quedó pendiente, la franja espera a que la persona la cierre:
        // nada se borra sin ser leído.
        fun limpiarResultadoVenta() {
            val id = ventaCompletada.id
            viewModelScope.launch {
                delay(3200)
                _uiState.update { actual ->
                    if (actual.ventaExitosa?.id != id) actual else actual.copy(
                        ventaExitosa = null,
                        error = null,
                        mensajeExito = null,
                        mensajeImpresion = null,
                        errorImpresion = null,
                        imprimiendoTicket = false
                    )
                }
            }
        }
        if (context == null) {
            limpiarResultadoVenta()
        } else {
            val ctxApp = context.applicationContext
            val ventaId = ventaCompletada.id
            viewModelScope.launch {
                val resImpresion = GestorCobroPos.imprimirComprobante(
                    context = ctxApp,
                    ventasRepository = ventasRepository,
                    venta = ventaCompletada,
                    ticketConfig = _uiState.value.posConfig.ticket
                )
                resImpresion.onSuccess {
                    _uiState.update { actual ->
                        if (actual.ventaExitosa?.id != ventaId) actual else actual.copy(
                            imprimiendoTicket = false,
                            mensajeImpresion = "ok",
                            errorImpresion = null
                        )
                    }
                    // Avance automático en éxito: queda listo para la siguiente venta (R14).
                    limpiarResultadoVenta()
                }.onFailure { err ->
                    // La causa real queda en el log para diagnóstico; en pantalla
                    // la verdad sin tecnicismos ni trabas. La franja NO se cierra
                    // sola: la persona la cierra cuando la lee.
                    val msg = if (ImpresionTickets.esSinImpresora(err)) {
                        ImpresionTickets.mensajeSinPrefijo(err)
                    } else {
                        err.message ?: "No se pudo imprimir. La venta quedó guardada."
                    }
                    Log.w(TAG, "Boleta no salió (venta $ventaId guardada): $msg")
                    _uiState.update { actual ->
                        if (actual.ventaExitosa?.id != ventaId) actual else actual.copy(
                            imprimiendoTicket = false,
                            mensajeImpresion = null,
                            errorImpresion = "pendiente"
                        )
                    }
                }
            }
        }
    }

    /**
     * ACUSE del aviso de papel pendiente — NO es confirmación de impresión.
     *
     * CERRAR significa únicamente: "la persona vio el aviso y revisará el
     * papel / reimprimirá en Ventas del día". Garantías:
     * - No crea ni toca ningún estado "impreso" (ese estado no existe en la
     *   app: ver [VerdadPapel], solo la mano confirma el papel).
     * - No borra la constancia: la venta y el pago siguen guardados y la
     *   boleta se puede reimprimir en Ventas del día cuantas veces se necesite.
     * - No duplica nada: solo retira el aviso para seguir vendiendo.
     * - No oculta un error fresco: si llegó otro error detrás del aviso,
     *   queda visible en la franja al cerrar este.
     */
    fun confirmarAvisoImpresion() {
        val id = _uiState.value.ventaExitosa?.id ?: return
        _uiState.update { actual ->
            if (actual.ventaExitosa?.id != id) actual else actual.copy(
                ventaExitosa = null,
                mensajeExito = null,
                mensajeImpresion = null,
                errorImpresion = null,
                imprimiendoTicket = false
            )
        }
    }

    // ───────────────────────────── SUSPENDER / REANUDAR VENTAS ─────────────────────────────

    fun suspenderVentaDirecta() {
        if (suspensionEnCurso || _uiState.value.procesandoCobro || _uiState.value.suspendiendoVenta || _uiState.value.reanudandoVentaId != null || _uiState.value.vaciandoCarrito) return
        val estado = _uiState.value
        val check = ReglaBloqueoTurnoCaja.validarOperacionMutante(
            estado.estadoCaja,
            "suspender ventas en curso",
            SessionManager.idCajera
        )
        if (check.isFailure) {
            _uiState.update { it.copy(error = check.exceptionOrNull()?.message) }
            return
        }
        if (estado.carrito.isEmpty()) {
            _uiState.update { it.copy(error = "El carrito está vacío, no hay nada que suspender.") }
            return
        }

        suspensionEnCurso = true
        _uiState.update {
            it.copy(
                suspendiendoVenta = true,
                mostrarDialogoSuspender = false,
                error = null
            )
        }
        viewModelScope.launch {
            val res = ventasRepository.suspenderVenta(
                items = estado.carrito,
                cliente = estado.cliente,
                descuento = estado.descuento,
                nota = ""
            )
            suspensionEnCurso = false
            res.onSuccess { ventaCreada ->
                jobBusqueda?.cancel()
                jobLimpiarDeshacer?.cancel()
                limpiarCacheProductos()
                jobObservadorProductosActivos?.cancel()
                jobObservadorProductosActivos = null
                ultimosIdsObservados = emptySet()
                _uiState.update {
                    it.copy(
                        suspendiendoVenta = false,
                        carrito = emptyList(),
                        mapaDisponibilidad = emptyMap(),
                        alertaItemProducto = null,
                        cliente = ClienteDeVenta(),
                        descuento = 0.0,
                        resultadoConsultaDoc = null,
                        mostrarDialogoDescuento = false,
                        mostrarDialogoCliente = false,
                        lineasPago = emptyList(),
                        idempotenciaIdActual = "",
                        busquedaTexto = "",
                        buscando = false,
                        resultadosBusqueda = emptyList(),
                        itemEliminadoParaDeshacer = null,
                        tokenDeshacerItem = 0L,
                        mensajeExito = "Venta pausada como ${ventaCreada.nota}."
                    )
                }
                persistirBorradorActual()
                sincronizarObservacionProductos()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        suspendiendoVenta = false,
                        error = err.message ?: "No se pudo suspender la venta."
                    )
                }
            }
        }
    }

    fun suspenderVenta(nota: String) {
        suspenderVentaDirecta()
    }

    fun abrirSheetSuspendidas() {
        if (_uiState.value.procesandoCobro || _uiState.value.suspendiendoVenta) return
        val check = ReglaBloqueoTurnoCaja.validarOperacionMutante(
            _uiState.value.estadoCaja,
            "recuperar ventas suspendidas",
            SessionManager.idCajera
        )
        if (check.isFailure) {
            _uiState.update { it.copy(error = check.exceptionOrNull()?.message) }
            return
        }
        _uiState.update { it.copy(mostrarSheetSuspendidas = true, error = null) }
    }

    fun cerrarSheetSuspendidas() {
        if (_uiState.value.reanudandoVentaId != null || _uiState.value.descartandoVentaId != null) return
        _uiState.update { it.copy(mostrarSheetSuspendidas = false) }
    }

    fun solicitarReanudarVenta(v: VentaSuspendida) {
        if (_uiState.value.procesandoCobro || _uiState.value.suspendiendoVenta || _uiState.value.reanudandoVentaId != null || _uiState.value.descartandoVentaId != null || _uiState.value.vaciandoCarrito) return
        val check = ReglaBloqueoTurnoCaja.validarOperacionMutante(
            _uiState.value.estadoCaja,
            "recuperar ventas suspendidas",
            SessionManager.idCajera
        )
        if (check.isFailure) {
            _uiState.update {
                it.copy(
                    mostrarSheetSuspendidas = false,
                    error = check.exceptionOrNull()?.message
                )
            }
            return
        }
        if (_uiState.value.carrito.isEmpty()) {
            ejecutarReanudacionReemplazando(v)
        } else {
            _uiState.update {
                it.copy(
                    ventaPendienteReanudacion = v,
                    mostrarSheetSuspendidas = false,
                    error = null
                )
            }
        }
    }

    fun reanudarVentaSuspendida(v: VentaSuspendida) {
        solicitarReanudarVenta(v)
    }

    fun cancelarDialogoReanudacion() {
        if (_uiState.value.reanudandoVentaId != null) return
        _uiState.update { it.copy(ventaPendienteReanudacion = null) }
    }

    fun confirmarReanudacionVaciarYReanudar() {
        if (_uiState.value.reanudandoVentaId != null) return
        val venta = _uiState.value.ventaPendienteReanudacion ?: return
        val actualItems = _uiState.value.carrito.toList()
        if (actualItems.isEmpty()) {
            ejecutarReanudacionReemplazando(venta)
            return
        }
        val actualCliente = _uiState.value.cliente
        val actualDescuento = _uiState.value.descuento
        _uiState.update { it.copy(reanudandoVentaId = venta.id, error = null) }
        viewModelScope.launch {
            val resGuarda = ventasRepository.suspenderVenta(
                items = actualItems,
                cliente = actualCliente,
                descuento = actualDescuento,
                nota = ""
            )
            if (resGuarda.isFailure) {
                _uiState.update {
                    it.copy(
                        reanudandoVentaId = null,
                        error = "No se pudo proteger lo actual en pausa: ${resGuarda.exceptionOrNull()?.message}. No se tocó nada."
                    )
                }
                return@launch
            }
            val pausaNueva = resGuarda.getOrNull()
            limpiarCacheProductos()
            _uiState.update {
                it.copy(
                    carrito = emptyList(),
                    mapaDisponibilidad = emptyMap(),
                    cliente = ClienteDeVenta(),
                    descuento = 0.0,
                    lineasPago = emptyList(),
                    reanudandoVentaId = null,
                    ventaPendienteReanudacion = venta,
                    mensajeExito = "Lo actual se guardó como ${pausaNueva?.nota ?: "pausa"}. Trayendo la otra..."
                )
            }
            persistirBorradorActual()
            ejecutarReanudacionReemplazando(venta)
        }
    }

    fun confirmarReanudacionAnadirACarrito() {
        if (_uiState.value.reanudandoVentaId != null) return
        val venta = _uiState.value.ventaPendienteReanudacion ?: return
        ejecutarReanudacionAnadiendo(venta)
    }

    private fun ejecutarReanudacionReemplazando(v: VentaSuspendida) {
        if (_uiState.value.reanudandoVentaId != null) return
        _uiState.update { it.copy(reanudandoVentaId = v.id, error = null) }
        viewModelScope.launch {
            val res = ventasRepository.reanudarVentaSuspendida(v.id)
            res.onSuccess { ventaRecuperada ->
                val farmaciaId = SessionManager.clienteIdGarantizado
                val sucursalId = SessionManager.sucursalIdEfectiva
                val resFrescos = inventarioRepository.obtenerMoldesFrescos(farmaciaId, sucursalId, ventaRecuperada.items.map { it.productoId })
                val causaFrescos = resFrescos.exceptionOrNull()
                if (causaFrescos != null) {
                    limpiarCacheProductos()
                    _uiState.update {
                        ValidadorCobroPos.autoAjustarLineasPago(
                            it.copy(
                                reanudandoVentaId = null,
                                carrito = ventaRecuperada.items,
                                mapaDisponibilidad = emptyMap(),
                                cliente = ventaRecuperada.cliente,
                                descuento = ventaRecuperada.descuento,
                                mostrarSheetSuspendidas = false,
                                ventaPendienteReanudacion = null,
                                lineasPago = emptyList(),
                                mensajeExito = "Venta pausada reanudada en el carrito.",
                                error = "No se pudo verificar stock (${causaFrescos.message ?: "sin conexión"}); el servidor lo validará al cobrar."
                            )
                        )
                    }
                    persistirBorradorActual()
                    sincronizarObservacionProductos()
                    return@onSuccess
                }
                val frescos = resFrescos.getOrThrow()
                limpiarCacheProductos()
                frescos.forEach { (id, molde) -> productosEnCarrito[id] = molde }
                val reval = DisponibilidadStockPos.revalidarItemsPausados(
                    items = ventaRecuperada.items,
                    moldesFrescos = frescos,

                )
                if (reval.items.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            reanudandoVentaId = null,
                            mostrarSheetSuspendidas = false,
                            ventaPendienteReanudacion = null,
                            error = "La venta pausada ya no tiene stock disponible (${reval.eliminados.firstOrNull() ?: "sin unidades vigentes"}). Se descartó para no vender humo."
                        )
                    }
                    persistirBorradorActual()
                    sincronizarObservacionProductos()
                    return@onSuccess
                }
                val subNuevo = kotlin.math.round(reval.items.sumOf { it.precioUnitario * it.cantidad } * 100.0) / 100.0
                var descFinal = ventaRecuperada.descuento
                if (descFinal >= subNuevo && subNuevo > 0.0) {
                    descFinal = DisponibilidadStockPos.topeDescuentoPermitido(subNuevo, _uiState.value.posConfig)
                }
                val mapaInicial = DisponibilidadStockPos.calcularMapaDisponibilidad(
                    carrito = reval.items,
                    mapaProductos = productosEnCarrito,

                )
                val detalleCambios = buildList {
                    if (reval.eliminados.isNotEmpty()) add("Se retiraron ${reval.eliminados.size} sin stock")
                    if (reval.ajustados.isNotEmpty()) add("Se ajustaron ${reval.ajustados.size} a lo disponible")
                    if (reval.preciosActualizados.isNotEmpty()) add("Se actualizaron ${reval.preciosActualizados.size} precios")
                }.joinToString(". ")
                val mensaje = if (detalleCambios.isBlank()) {
                    "Venta pausada reanudada en el carrito."
                } else {
                    "Venta pausada reanudada con limpieza automática. $detalleCambios."
                }
                _uiState.update {
                    ValidadorCobroPos.autoAjustarLineasPago(
                        it.copy(
                            reanudandoVentaId = null,
                            carrito = reval.items,
                            mapaDisponibilidad = mapaInicial,
                            cliente = ventaRecuperada.cliente,
                            descuento = descFinal,
                            mostrarSheetSuspendidas = false,
                            ventaPendienteReanudacion = null,
                            lineasPago = emptyList(),
                            mensajeExito = mensaje,
                            error = if (reval.eliminados.isNotEmpty()) reval.eliminados.take(2).joinToString("; ") else null
                        )
                    )
                }
                persistirBorradorActual()
                sincronizarObservacionProductos()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        reanudandoVentaId = null,
                        ventaPendienteReanudacion = null,
                        error = err.message ?: "No se pudo reanudar la venta suspendida."
                    )
                }
            }
        }
    }

    private fun ejecutarReanudacionAnadiendo(v: VentaSuspendida) {
        if (_uiState.value.reanudandoVentaId != null) return
        _uiState.update { it.copy(reanudandoVentaId = v.id, error = null) }
        viewModelScope.launch {
            val res = ventasRepository.reanudarVentaSuspendida(v.id)
            res.onSuccess { ventaRecuperada ->
                val fusionado = GestorVentasSuspendidasPos.fusionarItemsVenta(_uiState.value.carrito, ventaRecuperada.items)

                val farmaciaId = SessionManager.clienteIdGarantizado
                val sucursalId = SessionManager.sucursalIdEfectiva
                val resFrescos = inventarioRepository.obtenerMoldesFrescos(farmaciaId, sucursalId, fusionado.map { it.productoId })
                val causaFrescos = resFrescos.exceptionOrNull()
                if (causaFrescos != null) {
                    val clienteFinalSinVerificar = GestorVentasSuspendidasPos.resolverClienteFusion(_uiState.value.cliente, ventaRecuperada.cliente)
                    _uiState.update {
                        ValidadorCobroPos.autoAjustarLineasPago(
                            it.copy(
                                reanudandoVentaId = null,
                                carrito = fusionado,
                                mapaDisponibilidad = emptyMap(),
                                cliente = clienteFinalSinVerificar,
                                mostrarSheetSuspendidas = false,
                                ventaPendienteReanudacion = null,
                                mensajeExito = "Productos añadidos al carrito actual.",
                                error = "No se pudo verificar stock (${causaFrescos.message ?: "sin conexión"}); el servidor lo validará al cobrar."
                            )
                        )
                    }
                    persistirBorradorActual()
                    sincronizarObservacionProductos()
                    return@onSuccess
                }
                val frescos = resFrescos.getOrThrow()
                frescos.forEach { (id, molde) -> productosEnCarrito[id] = molde }
                val reval = DisponibilidadStockPos.revalidarItemsPausados(
                    items = fusionado,
                    moldesFrescos = frescos,

                )
                if (reval.items.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            reanudandoVentaId = null,
                            ventaPendienteReanudacion = null,
                            mostrarSheetSuspendidas = false,
                            error = "Al juntar la venta pausada todo quedó sin stock disponible. No se añadió nada para no vender humo."
                        )
                    }
                    persistirBorradorActual()
                    sincronizarObservacionProductos()
                    return@onSuccess
                }

                val clienteFinal = GestorVentasSuspendidasPos.resolverClienteFusion(_uiState.value.cliente, ventaRecuperada.cliente)
                val subCombinado = kotlin.math.round(reval.items.sumOf { it.precioUnitario * it.cantidad } * 100.0) / 100.0
                val (descuentoFinal, avisoTope) = GestorVentasSuspendidasPos.resolverDescuentoFusion(
                    descuentoActual = _uiState.value.descuento,
                    descuentoRecuperado = ventaRecuperada.descuento,
                    subtotalCombinado = subCombinado,
                    posConfig = _uiState.value.posConfig
                )

                val mapaActualizado = DisponibilidadStockPos.calcularMapaDisponibilidad(
                    carrito = reval.items,
                    mapaProductos = productosEnCarrito,

                )
                val detalleCambios = buildList {
                    if (reval.eliminados.isNotEmpty()) add("se retiraron ${reval.eliminados.size} sin stock")
                    if (reval.ajustados.isNotEmpty()) add("se ajustaron ${reval.ajustados.size} a lo disponible")
                    if (reval.preciosActualizados.isNotEmpty()) add("se actualizaron ${reval.preciosActualizados.size} precios")
                    if (avisoTope != null) add("descuento recortado al tope")
                }.joinToString(", ")

                _uiState.update {
                    ValidadorCobroPos.autoAjustarLineasPago(
                        it.copy(
                            reanudandoVentaId = null,
                            carrito = reval.items,
                            mapaDisponibilidad = mapaActualizado,
                            cliente = clienteFinal,
                            descuento = descuentoFinal,
                            mostrarSheetSuspendidas = false,
                            ventaPendienteReanudacion = null,
                            mensajeExito = if (detalleCambios.isBlank()) "Productos añadidos al carrito actual." else "Productos añadidos con limpieza automática: $detalleCambios.",
                            error = avisoTope ?: if (reval.eliminados.isNotEmpty()) reval.eliminados.take(2).joinToString("; ") else null
                        )
                    )
                }
                persistirBorradorActual()
                sincronizarObservacionProductos()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        reanudandoVentaId = null,
                        ventaPendienteReanudacion = null,
                        error = err.message ?: "No se pudo fusionar la venta suspendida."
                    )
                }
            }
        }
    }

    fun descartarVentaSuspendida(id: String) {
        if (_uiState.value.procesandoCobro || _uiState.value.suspendiendoVenta || _uiState.value.reanudandoVentaId != null || _uiState.value.descartandoVentaId != null || _uiState.value.vaciandoCarrito) return
        _uiState.update {
            it.copy(
                descartandoVentaId = id,
                confirmarEliminarSuspendidaId = null,
                error = null
            )
        }
        viewModelScope.launch {
            val res = ventasRepository.eliminarSuspendida(id)
            res.onSuccess {
                _uiState.update { it.copy(descartandoVentaId = null) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        descartandoVentaId = null,
                        error = "No se pudo eliminar la venta suspendida: ${err.message}"
                    )
                }
            }
        }
    }

    fun solicitarDescartarSuspendida(id: String) {
        if (_uiState.value.descartandoVentaId != null) return
        _uiState.update { it.copy(confirmarEliminarSuspendidaId = id, error = null) }
    }

    fun cancelarDescartarSuspendida() {
        if (_uiState.value.descartandoVentaId != null) return
        _uiState.update { it.copy(confirmarEliminarSuspendidaId = null) }
    }

    fun notificarFallo(mensaje: String) {
        _uiState.update { it.copy(error = mensaje) }
    }

    fun notificarAlertaProducto(
        productoId: String,
        presentacionId: String,
        mensaje: String,
        origen: OrigenAlertaProducto = OrigenAlertaProducto.CARRITO
    ) {
        _uiState.update {
            it.copy(
                alertaItemProducto = AlertaItemProducto(
                    productoId = productoId,
                    presentacionId = presentacionId,
                    mensaje = mensaje,
                    origen = origen
                ),
                error = null
            )
        }
    }

    fun limpiarAlertaProducto() {
        _uiState.update { it.copy(alertaItemProducto = null) }
    }

    fun limpiarMensajes() {
        _uiState.update { it.copy(error = null, mensajeExito = null, alertaItemProducto = null) }
    }

    fun cargarDatosPruebaUx() {
        // Operación deshabilitada por R12 (Cero Datos de Relleno, Cero Seeds/Mocks)
    }
}
