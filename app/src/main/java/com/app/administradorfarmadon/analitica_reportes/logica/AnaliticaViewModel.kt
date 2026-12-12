package com.app.administradorfarmadon.analitica_reportes.logica

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.analitica_reportes.datos.AnaliticaRepository
import com.app.administradorfarmadon.analitica_reportes.modelo.*
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.TimeZone

class AnaliticaViewModel @JvmOverloads constructor(
    private val repository: AnaliticaRepository = AnaliticaRepository()
) : ViewModel() {

    companion object {
        val TIMEZONE_LIMA: TimeZone = AnaliticaPeriodoHelper.TIMEZONE_LIMA
        fun formatoDia(): SimpleDateFormat = AnaliticaPeriodoHelper.formatoDia()
    }

    private val _uiState = MutableStateFlow<AnaliticaUiState>(AnaliticaUiState.Loading)
    val uiState: StateFlow<AnaliticaUiState> = _uiState.asStateFlow()

    // Profesional retail: se abre en 7 días (tendencia real al primer vistazo).
    // La última elección vive mientras exista esta pantalla: volver no resetea.
    // Solo el cambio de sede/contexto recarga (mismo período, otros datos).
    private val _periodoSeleccionado = MutableStateFlow(PeriodoAnalitica.ESTE_MES)
    val periodoSeleccionado: StateFlow<PeriodoAnalitica> = _periodoSeleccionado.asStateFlow()

    // Fechas personalizadas en ms
    private var customInicioMs: Long = 0L
    private var customFinMs: Long = 0L
    private val _rangoPersonalizado = MutableStateFlow<Pair<Long, Long>?>(null)
    val rangoPersonalizado: StateFlow<Pair<Long, Long>?> = _rangoPersonalizado.asStateFlow()

    // Mes específico seleccionado (año, mes 1..12)
    private var customAnio: Int = 0
    private var customMes: Int = 0
    private val _mesSeleccionado = MutableStateFlow<Pair<Int, Int>?>(null)
    val mesSeleccionado: StateFlow<Pair<Int, Int>?> = _mesSeleccionado.asStateFlow()

    // Drill-down de venta
    private val _ventaSeleccionada = MutableStateFlow<Venta?>(null)
    val ventaSeleccionada: StateFlow<Venta?> = _ventaSeleccionada.asStateFlow()

    private val _mensajeFeedback = MutableStateFlow<String?>(null)
    val mensajeFeedback: StateFlow<String?> = _mensajeFeedback.asStateFlow()

    private val _sucursalesDisponibles = MutableStateFlow<List<SucursalInfo>>(emptyList())
    val sucursalesDisponibles: StateFlow<List<SucursalInfo>> = _sucursalesDisponibles.asStateFlow()

    private val _sedeSeleccionada =
        MutableStateFlow(SessionManager.sucursalIdEfectiva.ifBlank { "principal" })
    val sedeSeleccionada: StateFlow<String> = _sedeSeleccionada.asStateFlow()

    // Sede donde se OPERA (POS): ver otra en analítica jamás la cambia (R1/R14).
    // La pantalla avisa "solo vista" cuando difieren.
    private val _sedeOperativa =
        MutableStateFlow(SessionManager.sucursalIdEfectiva.ifBlank { "principal" })
    val sedeOperativa: StateFlow<String> = _sedeOperativa.asStateFlow()

    // Permiso para ELEGIR sede en vista (plan multi). "TODAS" jamás existe (R16).
    // Fail-closed: arranca apagado; se enciende solo con prueba del servidor.
    private val _puedeVerMultisede = MutableStateFlow(false)
    val puedeVerMultisede: StateFlow<Boolean> = _puedeVerMultisede.asStateFlow()

    private var activeJob: Job? = null
    private var cargaJobId: Long = 0L
    private var sucursalObserverJob: Job? = null
    private var comprasObserverJob: Job? = null

    init {
        observarCambiosDeSucursal()
        resolverPermisoVerSedes()
        cargarPeriodo(PeriodoAnalitica.ESTE_MES)
    }

    /**
     * Permiso para ELEGIR sede en el selector (R1/R16): plan multi + más de una
     * creada. Sin eso el selector ni se ofrece (cero UI imposible).
     * Jamás existe "TODAS": se ve de a una sede, la que se elija.
     * Encapsulado en el repositorio de analítica (R5 Clean Architecture).
     */
    private fun resolverPermisoVerSedes() {
        viewModelScope.launch {
            try {
                val farmaciaId = SessionManager.clienteIdGarantizado
                if (farmaciaId.isBlank()) return@launch
                val planPermite = repository.planPermiteMultiSede(farmaciaId)
                val sedes = _sucursalesDisponibles.value.ifEmpty {
                    repository.obtenerSucursales(farmaciaId).also { _sucursalesDisponibles.value = it }
                }
                _puedeVerMultisede.value = com.app.administradorfarmadon.compartido.logica.PuertaMultisede
                    .hayOtrasSedesOperativas(planPermite, sedes.size)
            } catch (_: Exception) {
                _puedeVerMultisede.value = false
            }
        }
    }

    /**
     * Cambio de contexto (reasignación de sede / cambio de usuario) = la pantalla deja de
     * hablar del contexto anterior por completo (R1/R8): el selector vuelve a la sede viva
     * de la sesión, se cierra cualquier detalle abierto del contexto viejo y se re-evalúa
     * la puerta multi-sede (puede cambiar al reasignar al usuario).
     */
    private fun observarCambiosDeSucursal() {
        sucursalObserverJob?.cancel()
        sucursalObserverJob = viewModelScope.launch {
            var ultimaSucursal: String = SessionManager.sucursalIdEfectiva
            SessionManager.sucursalFlow.collect { sucursal ->
                val efectiva = sucursal.ifBlank { "principal" }
                if (efectiva != ultimaSucursal) {
                    ultimaSucursal = efectiva
                    _sucursalesDisponibles.value = emptyList()
                    _sedeSeleccionada.value = efectiva
                    _sedeOperativa.value = efectiva
                    _ventaSeleccionada.value = null
                    resolverPermisoVerSedes()
                    cargarPeriodo(_periodoSeleccionado.value)
                }
            }
        }
    }

    fun seleccionarPeriodo(periodo: PeriodoAnalitica) {
        _periodoSeleccionado.value = periodo
        cargarPeriodo(periodo)
    }

    fun seleccionarMesEspecifico(anio: Int, mes: Int) {
        customAnio = anio
        customMes = mes
        _mesSeleccionado.value = Pair(anio, mes)
        _periodoSeleccionado.value = PeriodoAnalitica.MES
        cargarPeriodo(PeriodoAnalitica.MES)
    }

    fun seleccionarRangoPersonalizado(inicioMs: Long, finMs: Long) {
        customInicioMs = inicioMs
        customFinMs = finMs
        _rangoPersonalizado.value = Pair(inicioMs, finMs)
        _periodoSeleccionado.value = PeriodoAnalitica.PERSONALIZADO
        cargarPeriodo(PeriodoAnalitica.PERSONALIZADO)
    }

    fun limpiarFeedback() {
        _mensajeFeedback.value = null
    }

    fun recargar() {
        cargarPeriodo(_periodoSeleccionado.value)
    }

    fun reintentarFuente(fuente: FuenteDatos) {
        recargar()
    }

    /**
     * Elegir sede PARA VER (R1/R16): jamás opera — operar vive en la sesión del POS.
     * "TODAS" no existe: ver es de a una sede. Sin permiso multi solo vale la propia;
     * con permiso, cualquiera de las creadas. Lo imposible se rechaza en silencio.
     */
    fun seleccionarSede(sedeId: String) {
        val limpia = sedeId.trim()
        if (limpia.isBlank() || limpia == "TODAS") return
        val operativa = SessionManager.sucursalIdEfectiva.ifBlank { "principal" }
        if (limpia != operativa) {
            if (!_puedeVerMultisede.value) return
            if (_sucursalesDisponibles.value.none { it.id == limpia }) return
        }
        if (limpia == _sedeSeleccionada.value) return
        _sedeSeleccionada.value = limpia
        _ventaSeleccionada.value = null
        cargarPeriodo(_periodoSeleccionado.value)
    }

    private fun cargarPeriodo(periodo: PeriodoAnalitica) {
        activeJob?.cancel()
        comprasObserverJob?.cancel()
        val miJobId = ++cargaJobId

        val currentExito = _uiState.value as? AnaliticaUiState.Exito
        if (currentExito != null) {
            _uiState.value = currentExito.copy(estaActualizando = true)
        } else {
            _uiState.value = AnaliticaUiState.Loading
        }

        val farmaciaId = SessionManager.clienteIdGarantizado
        if (farmaciaId.isBlank()) {
            _uiState.value = AnaliticaUiState.Error("Sesión no válida: farmacia no identificada (R1).")
            return
        }

        activeJob = viewModelScope.launch {
            try {
                if (_sucursalesDisponibles.value.isEmpty()) {
                    _sucursalesDisponibles.value = repository.obtenerSucursales(farmaciaId)
                }
                if (miJobId != cargaJobId) return@launch

                // Sede EN VISTA (una sola, jamás "TODAS"): ver no es operar.
                val sedeSel = _sedeSeleccionada.value.ifBlank { SessionManager.sucursalIdEfectiva.ifBlank { "principal" } }
                val hoyClave = formatoDia().format(Date(HoraServidor.ahoraMs()))

                val (inicioRangoMs, finRangoMs) = if (periodo == PeriodoAnalitica.HOY) {
                    val (i, _) = AnaliticaPeriodoHelper.calcularInicioFinDia(Date(HoraServidor.ahoraMs()))
                    Pair(i, HoraServidor.ahoraMs())
                } else {
                    val (_, i, f) = resolverRango(periodo)
                    Pair(i, f)
                }

                iniciarObservadorCompras(farmaciaId, sedeSel, inicioRangoMs, finRangoMs, miJobId)

                if (periodo == PeriodoAnalitica.HOY) {
                    val inicioHoyMs = AnaliticaPeriodoHelper.calcularInicioFinDia(Date(HoraServidor.ahoraMs())).first

                    combine(
                        repository.observarVentasHoy(farmaciaId, sedeSel, hoyClave),
                        repository.observarDevolucionesHoy(farmaciaId, sedeSel, hoyClave),
                        repository.observarEstadoCaja(farmaciaId, sedeSel)
                    ) { ventas, devs, punterosCaja ->
                        Triple(ventas, devs, punterosCaja)
                    }.collect { (ventas, devs, punterosCaja) ->
                        if (miJobId != cargaJobId) return@collect

                        // Turnos vivos: uno por cajero; se combinan en un único estado de la sede (R1/R13).
                        val estadoCaja = AnaliticaCalculadora.combinarEstadosCaja(punterosCaja)

                        procesarDatos(
                            farmaciaId = farmaciaId,
                            sucursalId = sedeSel,
                            ventas = ventas,
                            devoluciones = devs,
                            estadoCaja = estadoCaja,
                            inicioMs = inicioHoyMs,
                            finMs = HoraServidor.ahoraMs(),
                            jobId = miJobId
                        )
                    }
                } else {
                    val (dias, inicioMs, finMs) = resolverRango(periodo)
                    // UNA sola lectura ancha (período ∪ 30d) y se parte en memoria:
                    // antes eran dos lecturas (7 + 30 claves). Misma verdad, mitad de viajes.
                    val diasLectura = if (dias.size >= 30) dias
                    else (dias + AnaliticaPeriodoHelper.generarDiasAtras(30).first).distinct()

                    val setPeriodo = dias.toSet()
                    val ventasDeferred = async { repository.obtenerVentasPeriodo(farmaciaId, sedeSel, diasLectura) }
                    val devsDeferred = async { repository.obtenerDevolucionesPeriodo(farmaciaId, sedeSel, dias, inicioMs, finMs) }
                    val ventasLectura = ventasDeferred.await()
                    val devoluciones = devsDeferred.await()
                    if (miJobId != cargaJobId) return@launch

                    val ventas = if (diasLectura.size == dias.size) ventasLectura
                    else ventasLectura.filter { it.diaClave in setPeriodo }
                    val ventas30d = if (diasLectura.size == dias.size) null else ventasLectura
                    procesarDatos(
                        farmaciaId = farmaciaId,
                        sucursalId = sedeSel,
                        ventas = ventas,
                        devoluciones = devoluciones,
                        estadoCaja = EstadoCaja(),
                        inicioMs = inicioMs,
                        finMs = finMs,
                        jobId = miJobId,
                        ventas30d = ventas30d
                    )
                }
            } catch (e: Exception) {
                if (miJobId == cargaJobId) {
                    _uiState.value = AnaliticaUiState.Error(e.message ?: "Error al cargar analítica del período")
                }
            }
        }
    }

    /**
     * Procesa y consolida las métricas del período seleccionado delegando el cómputo pesado
     * a [Dispatchers.Default] para garantizar 60 fps / cero jank en la interfaz (R4/R5).
     */
    private suspend fun procesarDatos(
        farmaciaId: String,
        sucursalId: String,
        ventas: List<Venta>,
        devoluciones: List<DevolucionVenta>,
        estadoCaja: EstadoCaja,
        inicioMs: Long,
        finMs: Long,
        jobId: Long = 0L,
        // Ventas ya leídas para velocidad de rotación (30d): si vienen, no se releen.
        ventas30d: List<Venta>? = null
    ) {
        val exito = withContext(Dispatchers.Default) {
            AnaliticaConsolidador.procesarSedeUnica(
                repository = repository,
                farmaciaId = farmaciaId,
                sucursalId = sucursalId,
                ventas = ventas,
                devoluciones = devoluciones,
                estadoCaja = estadoCaja,
                inicioMs = inicioMs,
                finMs = finMs,
                periodoActivo = _periodoSeleccionado.value,
                periodoEtiqueta = resolverEtiquetaPeriodo(_periodoSeleccionado.value),
                sucursalesDisponibles = _sucursalesDisponibles.value,
                ventas30d = ventas30d
            )
        }
        if (jobId != 0L && jobId != cargaJobId) return
        // El detalle abierto se refresca con la venta fresca de esta misma
        // emisión: si cambió (anulación, devolución), el modal nunca queda viejo.
        val selVigente = _ventaSeleccionada.value
        if (selVigente != null) {
            _ventaSeleccionada.value = ventas.firstOrNull { it.id == selVigente.id } ?: selVigente
        }
        _uiState.value = exito
    }

    // ── DRILL DOWN Y SELECCIONES REACTIVAS (SSOT R25) ──────────────────────────

    /**
     * Selecciona una venta para inspección y modal de drill-down.
     * Actualiza sincrónicamente el estado Padre inmutable [AnaliticaUiState.Exito.ventaSeleccionadaId]
     * y mantiene [_ventaSeleccionada] para retrocompatibilidad total (R25).
     */
    fun seleccionarVenta(venta: Venta) {
        _ventaSeleccionada.value = venta
        val st = _uiState.value
        if (st is AnaliticaUiState.Exito) {
            _uiState.value = st.copy(ventaSeleccionadaId = venta.id)
        }
    }

    /**
     * Cierra el modal de detalle de venta liberando los punteros reactivos.
     */
    fun cerrarDetalleVenta() {
        _ventaSeleccionada.value = null
        val st = _uiState.value
        if (st is AnaliticaUiState.Exito) {
            _uiState.value = st.copy(ventaSeleccionadaId = null)
        }
    }

    /**
     * Selecciona una factura de compra para modal de detalle o auditoría (R25 SSOT).
     * Sincroniza el ID en el estado Padre inmutable para derivar la entidad reactivamente.
     */
    fun seleccionarFacturaCompra(facturaId: String?) {
        val st = _uiState.value
        if (st is AnaliticaUiState.Exito) {
            _uiState.value = st.copy(facturaCompraSeleccionadaId = facturaId)
        }
    }

    /**
     * Cierra el modal de inspección de factura de compra notificando al Padre (R25 SSOT).
     */
    fun cerrarDetalleFacturaCompra() {
        seleccionarFacturaCompra(null)
    }

    /**
     * Busca comprobantes de venta por número o correlativo con aislamiento estricto por sede (R1).
     */
    fun buscarVentaParaDrillDown(numeroCompleto: String) {
        viewModelScope.launch {
            val farmaciaId = SessionManager.clienteIdGarantizado
            val sedeSel = _sedeSeleccionada.value.ifBlank { SessionManager.sucursalIdEfectiva.ifBlank { "principal" } }
            val res = repository.buscarVentaPorNumero(farmaciaId, sedeSel, numeroCompleto)
            res.onSuccess { list ->
                val encontrada = list.firstOrNull { it.numeroCompleto.equals(numeroCompleto, ignoreCase = true) }
                    ?: list.firstOrNull()
                _ventaSeleccionada.value = encontrada
                val st = _uiState.value
                if (st is AnaliticaUiState.Exito) {
                    _uiState.value = st.copy(ventaSeleccionadaId = encontrada?.id)
                }
                if (encontrada == null) {
                    _mensajeFeedback.value = "No se encontró el comprobante '$numeroCompleto'."
                }
            }.onFailure { e ->
                _mensajeFeedback.value = "Error buscando comprobante: ${e.message}"
            }
        }
    }

    // ── CÁLCULO DE RANGOS DE FECHA Y DIAS-CLAVE (Delegado a AnaliticaPeriodoHelper) ──

    private fun resolverRango(periodo: PeriodoAnalitica): Triple<List<String>, Long, Long> =
        AnaliticaPeriodoHelper.resolverRango(
            periodo = periodo,
            customInicioMs = customInicioMs,
            customFinMs = customFinMs,
            customAnio = customAnio,
            customMes = customMes
        )

    fun resolverEtiquetaPeriodo(periodo: PeriodoAnalitica): String =
        AnaliticaPeriodoHelper.resolverEtiquetaPeriodo(periodo, _mesSeleccionado.value, customInicioMs, customFinMs)

    fun resolverEtiquetaSede(sedeSel: String, sucursales: List<SucursalInfo>): String =
        AnaliticaPeriodoHelper.resolverEtiquetaSede(sedeSel, sucursales)

    /**
     * Observador en tiempo real de facturas de compras de LA sede en vista (R8).
     * Ver ≠ operar: solo lee la sede elegida, jamás toca la sesión del POS.
     * Valida [jobId == cargaJobId] y coincidencia del estado [Exito] antes de mutar (R25 / Concurrencia).
     */
    private fun iniciarObservadorCompras(
        farmaciaId: String,
        sedeId: String,
        inicioMs: Long,
        finMs: Long,
        jobId: Long
    ) {
        comprasObserverJob?.cancel()
        comprasObserverJob = viewModelScope.launch {
            repository.observarComprasPeriodo(farmaciaId, sedeId, inicioMs, finMs)
                .collect { facturasVivas ->
                    if (jobId != cargaJobId) return@collect
                    val st = _uiState.value
                    if (st is AnaliticaUiState.Exito && jobId == cargaJobId) {
                        val nuevasCompras = AnaliticaCalculadora.calcularCompras(facturasVivas)
                        _uiState.value = st.copy(compras = nuevasCompras)
                    }
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeJob?.cancel()
        comprasObserverJob?.cancel()
        sucursalObserverJob?.cancel()
    }
}
