package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.inventario.compartido.logica.BusquedaTokensHelper
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.PreciosEtiquetasRepository
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.avisosEtiquetaVistos
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.base_datos.AlertPersistenceManager
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@OptIn(kotlinx.coroutines.FlowPreview::class)
class InventarioViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository = InventarioFirestoreRepository()
    // Puerta canónica de las etiquetas de la ficha: el panel la usa para cerrar
    // de una vez la tanda de precios que acaba de imprimirse (una sola regla).
    private val preciosEtiquetasRepo = PreciosEtiquetasRepository()
    private val calculator = InventoryMetricsCalculator()

    private val _readAlerts =
        MutableStateFlow<Map<String, AlertPersistenceManager.AlertReadRecord>>(emptyMap())

    private val _uiState = MutableStateFlow(
        InventarioUiState()
    )
    val uiState: StateFlow<InventarioUiState> = _uiState.asStateFlow()

    /**
     * Si el acceso "Traer catálogo de otra sede" debe mostrarse.
     *
     * Solo es true cuando existe al menos otra sede y esa otra sede tiene al
     * menos un producto. La pantalla combina esta verdad con el permiso de la
     * persona; nunca decide por su cuenta.
     */
    private val _puedeImportarCatalogo = MutableStateFlow(false)
    val puedeImportarCatalogo: StateFlow<Boolean> = _puedeImportarCatalogo.asStateFlow()
    private var disponibilidadImportacionJob: Job? = null

    private val _filterState = MutableStateFlow(InventarioFilterState())
    val filterState: StateFlow<InventarioFilterState> = _filterState.asStateFlow()

    private val _estadoTab = MutableStateFlow("TODOS")
    val estadoTab: StateFlow<String> = _estadoTab.asStateFlow()

    /**
     * Cursor opaco de la paginación silenciosa (último visto, para startAfter).
     *
     * El VM lo guarda y lo devuelve al repositorio tal cual, sin inspeccionar
     * jamás su contenido: es un boleto de "dónde quedé", no un dato.
     */
    private var ultimoDoc: DocumentSnapshot? = null
    private var finListaAlcanzado = false
    /** Solo la ÚLTIMA página viva puede mover el cursor: una actualización de la
     * página 1 jamás hace retroceder el punto de "cargar más" (cero re-lecturas
     * de páginas ya entregadas). */
    private var ultimaPaginaViva = 0
    private var jobPagina: Job? = null
    /**
     * Dueña única de las escuchas de las páginas extra (2..N).
     *
     * Cada página cargada conserva su conexión en vivo: si el encargado baja
     * hasta la página 3, la 2 sigue actualizándose (una venta en caja no deja
     * stock viejo arriba en la lista). Todas se cierran juntas al recargar,
     * cambiar de sede o salir de la pantalla.
     */
    private val paginasExtraVivas = EscuchasPaginasExtra()
    /** Fichas que trajo la última emisión de la primera página (para fusionar sin tirar las páginas 2..N). */
    private var idsPaginaInicial: Set<String> = emptySet()
    private var debounceMasJob: Job? = null

    /**
     * Cursor opaco de la búsqueda paginada (estable en el VM, no en el estado).
     *
     * Igual que [ultimoDoc]: se guarda y se devuelve al repositorio sin
     * inspeccionar jamás su contenido.
     */
    private var cursorBusqueda: DocumentSnapshot? = null
    private var finBusqueda = false
    private var jobBusqueda: Job? = null
    private var busquedaRequestId: Long = 0L
    private var cargaSucursalGeneration: Long = 0L
    private var metricasJob: Job? = null
    /** Turno de la foto completa: una foto vieja que llega tarde no se pinta. */
    private var fotoGeneration: Long = 0L
    /** Marcas de "visto" que fallaron y el reintento del panel reintenta. */
    private var vistosPendientes: List<VistoPendiente>? = null
    /**
     * Huella de la sesión (farmacia + sede + usuario) que este ViewModel tiene
     * cargada. El VM vive a nivel de Activity y sobrevive al cierre de sesión:
     * sin esta huella, otra persona podía entrar y ver el inventario de la
     * sede que dejó la anterior bajo una cabecera nueva.
     */
    private var contextoSesionCargado: String = ""

    /**
     * Filtra la lista por pestaña con los predicados únicos (R25).
     *
     * "Por reponer" es stock bajo o agotado; "por vencer" es aviso o
     * vencido: la pestaña muestra exactamente lo que el filtro y los
     * botones cuentan. La búsqueda es 100% server (no depende de los 50).
     *
     * @param lista Productos cargados en pantalla.
     * @param tab Pestaña vigente.
     * @return Lista de la pestaña.
     */
    private fun aplicarTab(lista: List<PharmProduct>, tab: String): List<PharmProduct> {
        return when (tab) {
            "TODOS" -> lista
            "POR_REPONER" -> lista.filter { InventarioFilterLogic.esPorReponer(it) }
            "POR_VENCER" -> lista.filter { InventarioFilterLogic.esPorVencer(it) || InventarioFilterLogic.esVencido(it) }
            "PAUSADOS", "PAUSADO" -> lista.filter { !it.activo }
            "ACTIVO" -> lista.filter { it.activo }
            else -> lista
        }
    }

    // El orden vive en ordenarProductosInventario (fuente única al pie del archivo):
    // aquí no se duplica esa responsabilidad.

    /**
     * Foto completa de la sede: TODAS las fichas, no solo las páginas visibles.
     *
     * Es la base del universo [productosSede] y de las tarjetas superiores.
     * Solo lectura y cálculo por id: jamás duplica, pisa ni escribe datos.
     */
    private val _productosTodaLaSede = MutableStateFlow<List<PharmProduct>?>(null)

    /**
     * true mientras la foto completa de la sede está en viaje.
     *
     * Sin este estado, el panel de alertas no puede distinguir "todavía no
     * hay foto" de "hay una foto vieja que se está refrescando": en el segundo
     * caso pintaba el dato viejo como si fuera el final (y celebraba "TODO EN
     * ORDEN" con datos caducados). Con él, el panel avisa que está
     * actualizando en vez de afirmar una verdad que aún no conoce.
     */
    private val _fotoEnViaje = MutableStateFlow(false)

    /**
     * Universo único de la sede: la foto completa pisada por lo fresco (R25).
     *
     * Es la ÚNICA fuente de "todos los productos de la sede": de aquí salen las
     * alertas, las opciones y los conteos del panel de filtros y la tabla cuando
     * hay pestaña o filtros activos. Por eso las tarjetas de arriba, las
     * píldoras del filtro y las filas de la tabla cuentan lo mismo.
     * Mientras la foto viaja devuelve lo cargado en pantalla: parcial, y quién
     * lo pinta lo avisa ([OpcionesFiltrosInventario.completas]).
     */
    val productosSede: StateFlow<List<PharmProduct>> =
        combine(
            _productosTodaLaSede,
            _uiState.map { it.productsList }.distinctUntilChanged()
        ) { foto, frescas -> fusionarUniversoAlertas(foto, frescas) }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Filtrado base SIN aplicar la búsqueda (la búsqueda se resuelve después, combinando
    // memoria + servidor con su propio debounce).
    //
    /**
     * Búsqueda amortiguada para el filtrado en memoria:
     * - Si se limpia el buscador (queda en blanco), reacciona de inmediato (0 ms) para restaurar la lista base.
     * - Si se está escribiendo o escaneando con pistola, espera 150 ms para permitir que la ráfaga
     *   del lector o las pulsaciones rápidas entren de golpe sin recalcular miles de productos en cada tecla.
     */
    private val _searchQueryFiltrado = _uiState.map { it.searchQuery }
        .distinctUntilChanged()
        .debounce { query ->
            if (query.isBlank()) 0.milliseconds else 150.milliseconds
        }

    // La fuente la decide filtrarSobreTodaLaSede (dueña única, al pie del archivo):
    // sin pestaña ni filtros manda la página cargada (paginación viva, abrir la
    // pantalla no pinta miles de filas); con pestaña, con filtros activos o con
    // una búsqueda escrita manda la sede completa, para que "Por reponer", la
    // categoría "Jarabes" o un texto contenido en la ubicación ("Estante 4")
    // encuentren todo lo que existe y no solo las primeras 50 fichas.
    private val _filtradoBase = combine(
        _uiState.map { it.productsList }.distinctUntilChanged(),
        productosSede,
        _filterState,
        _estadoTab,
        _uiState.map { it.sortColumn }.distinctUntilChanged(),
        _uiState.map { it.sortDirection }.distinctUntilChanged(),
        _searchQueryFiltrado
    ) { args: Array<Any?> ->
        @Suppress("UNCHECKED_CAST")
        val pagina = args[0] as List<PharmProduct>
        @Suppress("UNCHECKED_CAST")
        val sede = args[1] as List<PharmProduct>
        val filter = args[2] as InventarioFilterState
        val tab = args[3] as String
        val sortCol = args[4] as InventarioSortColumn
        val sortDir = args[5] as InventarioSortDirection
        val busqueda = args[6] as String

        val fuente = if (filtrarSobreTodaLaSede(tab, filter, busqueda.isNotBlank())) sede else pagina
        val conFiltros = InventarioFilterLogic.applyFilters(fuente, filter)
        val base = aplicarTab(conFiltros, tab)
        ordenarProductosInventario(base, sortCol, sortDir)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Búsqueda Híbrida en Tiempo Real: combina filtrado local amortiguado + servidor.
    // La lista visible ES este cálculo (R25/UDF): se expone directo, cero copia sincronizada a mano.
    private val _filteredProducts = combine(
        _filtradoBase,
        _filterState,
        _estadoTab,
        _searchQueryFiltrado,
        _uiState.map { it.busquedaEstado }.distinctUntilChanged(),
        _uiState.map { it.isEnBusqueda }.distinctUntilChanged(),
        _uiState.map { it.resultadosBusqueda }.distinctUntilChanged(),
        _uiState.map { it.sortColumn }.distinctUntilChanged(),
        _uiState.map { it.sortDirection }.distinctUntilChanged()
    ) { args: Array<Any?> ->
        @Suppress("UNCHECKED_CAST")
        val base = args[0] as List<PharmProduct>
        val filter = args[1] as InventarioFilterState
        val tab = args[2] as String
        val searchQuery = args[3] as String
        val busquedaEstado = args[4] as InventarioBusquedaEstado
        val enBusqueda = args[5] as Boolean
        @Suppress("UNCHECKED_CAST")
        val resultadosBusqueda = args[6] as List<PharmProduct>
        val sortCol = args[7] as InventarioSortColumn
        val sortDir = args[8] as InventarioSortDirection

        val queryLimpia = searchQuery.trim().lowercase()
        if (queryLimpia.isNotBlank()) {
            // 1. Filtrado instantáneo local en memoria (funciona desde la 1era letra "c", "col", "cola" con o sin tildes)
            val locales = base.filter { prod -> coincideBusquedaLocal(prod, queryLimpia) }

            // 2. Resultados devueltos por la consulta al servidor Firestore, filtrados por la pestaña y filtros vigentes
            val servidor = if (busquedaEstado is InventarioBusquedaEstado.Exito) {
                val srvFiltrado = InventarioFilterLogic.applyFilters(resultadosBusqueda, filter)
                aplicarTab(srvFiltrado, tab)
            } else emptyList()

            // 3. Combinación por ID único (en viaje conserva los locales: sin vacíos por tecla).
            combinarResultadosBusqueda(locales, servidor, busquedaEstado, sortCol, sortDir)
        } else {
            base
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Lista visible ya filtrada, ordenada y combinada: la UI pinta esta.
     *
     * Es el cálculo derivado mismo, expuesto directo: imposible que discrepe
     * de sus fuentes porque no hay copia que sincronizar (R25).
     */
    val listaVisible: StateFlow<List<PharmProduct>> = _filteredProducts

    /**
     * true si lo que se ve de la sede NO es todavía el dato final: o no ha
     * llegado ninguna foto, o la que hay está siendo refrescada.
     */
    val estaCargandoAlertasGlobales: StateFlow<Boolean> =
        combine(_productosTodaLaSede, _fotoEnViaje) { foto, enViaje -> foto == null || enViaje }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val alertas: StateFlow<List<InventarioAlertasLogic.AlertaProducto>> =
        productosSede
            // Sin foto, lo que se ve es parcial y el panel lo avisa (nunca final).
            .map { InventarioAlertasLogic.calcularAlertas(it) }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Pide una foto fresca de TODA la sede (alertas + métricas) en un viaje.
     *
     * La usa el centro de alertas al abrirse: la persona merece la verdad de
     * este instante. La entrada a la pantalla NO lo repite: esa foto ya la pide
     * [cargarPaginaInicial], y pedirla dos veces cancelaba la primera lectura.
     */
    fun cargarAlertasTodaLaSede() {
        refrescarMetricasYAlertas()
    }

    private val _etiquetasPendientes = MutableStateFlow(EtiquetasPendientesSede())

    /**
     * Tanda de etiquetas por reimprimir de toda la sede (R14).
     *
     * El panel de alertas la pide al abrirse: ahí la persona ve cuántas
     * etiquetas quedaron pendientes de los cambios de precio y las manda a la
     * impresora de una sola vez, sin entrar ficha por ficha.
     */
    val etiquetasPendientes: StateFlow<EtiquetasPendientesSede> = _etiquetasPendientes.asStateFlow()

    /**
     * Lee de la sede las fichas con etiquetas pendientes de reimprimir.
     *
     * Una sola consulta acotada al campo que ya marca la ficha. Si falla, la
     * causa real queda en [etiquetasPendientes] con su reintento: nunca se
     * disfraza de "no hay etiquetas pendientes" (R28).
     */
    fun cargarEtiquetasPendientes() {
        if (_etiquetasPendientes.value.cargando) return
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            _etiquetasPendientes.update {
                it.copy(cargando = false, error = TraductorErroresHumanos.sesionNoValida())
            }
            return
        }
        // La tanda impresa sin marcar se conserva: volver a imprimirla gastaría papel.
        _etiquetasPendientes.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            try {
                val fichas = repository.leerProductosConEtiquetasPendientes(farmaciaId, sucursalId)
                _etiquetasPendientes.update { it.copy(cargando = false, fichas = fichas, error = null) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("InventarioViewModel", "Error leyendo etiquetas pendientes: ${e.message}", e)
                _etiquetasPendientes.update {
                    it.copy(
                        cargando = false,
                        error = TraductorErroresHumanos.traducir(e, "leer las etiquetas pendientes")
                    )
                }
            }
        }
    }

    /**
     * Marca como impresas las etiquetas de la tanda que acaba de salir.
     *
     * Cada ficha se cierra por su puerta canónica ([PreciosEtiquetasRepository.marcarEtiquetaImpresa])
     * con los avisos que esta terminal vio impresos: el aviso de otra terminal
     * sobrevive. Al terminar se vuelve a leer la tanda, para que el botón diga
     * la verdad nueva (0 = ya no hay nada pendiente).
     *
     * @param fichas Fichas cuyas etiquetas salieron en esta tanda.
     */
    fun marcarEtiquetasPendientesImpresas(fichas: List<MoldeProductos>) {
        if (fichas.isEmpty()) return
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            _etiquetasPendientes.value = _etiquetasPendientes.value.copy(
                error = TraductorErroresHumanos.sesionNoValida()
            )
            return
        }
        val usuarioEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        _etiquetasPendientes.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            var fallidas = 0
            var ultimaFalla: Exception? = null
            for (ficha in fichas) {
                val resultado = preciosEtiquetasRepo.marcarEtiquetaImpresa(
                    clienteId = clienteId,
                    productId = ficha.indice,
                    usuarioEmail = usuarioEmail,
                    presentacionIdsImpresas = avisosEtiquetaVistos(ficha)
                )
                if (resultado.isFailure) {
                    fallidas++
                    ultimaFalla = resultado.exceptionOrNull() as? Exception
                }
            }
            if (fallidas > 0) {
                Log.e("InventarioViewModel", "No se pudieron marcar $fallidas fichas con etiquetas impresas", ultimaFalla)
                // El papel ya salió: se conserva la tanda para reintentar SOLO el
                // marcado. Volver a imprimir duplicaría etiquetas por un fallo de red.
                _etiquetasPendientes.value = EtiquetasPendientesSede(
                    fichas = fichas,
                    error = TraductorErroresHumanos.traducir(
                        ultimaFalla,
                        "marcar como impresas las etiquetas"
                    ),
                    impresasSinMarcar = fichas
                )
                return@launch
            }
            _etiquetasPendientes.value = EtiquetasPendientesSede()
            cargarEtiquetasPendientes()
        }
    }

    /**
     * Opciones del desplegable de ubicaciones con la verdad de TODA la sede.
     *
     * Derivan del universo único [productosSede], no de la página parcial: una
     * ubicación o categoría existe aunque sus productos aún no estén cargados en
     * la lista. Sin foto, [OpcionesFiltrosInventario.completas] avisa que las
     * opciones son parciales.
     */
    val opcionesFiltros: StateFlow<OpcionesFiltrosInventario> =
        combine(
            productosSede,
            _productosTodaLaSede.map { it != null }.distinctUntilChanged()
        ) { universo, fotoCompleta ->
            OpcionesFiltrosInventario(
                ubicaciones = InventarioFilterLogic.getUbicaciones(universo),
                categorias = InventarioFilterLogic.getCategorias(universo),
                proveedores = InventarioFilterLogic.getProveedores(universo),
                completas = fotoCompleta
            )
        }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OpcionesFiltrosInventario())

    val unreadAlertsCount: StateFlow<Int> = combine(alertas, _readAlerts) { a, r ->
        a.count { al ->
            val key = InventarioAlertasLogic.claveVisto(al.productId, al.tipo.name, al.subclave)
            r[key] == null
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val unreadAlertIds: StateFlow<Set<String>> = combine(alertas, _readAlerts) { a, r ->
        a.filter { al ->
            val key = InventarioAlertasLogic.claveVisto(al.productId, al.tipo.name, al.subclave)
            r[key] == null
        }.map { InventarioAlertasLogic.claveVisto(it.productId, it.tipo.name, it.subclave) }.toSet()
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val readInfoMap: StateFlow<Map<String, String>> = _readAlerts.map { m ->
        m.mapValues { (_, rec) -> formatReadTimestamp(rec.timestamp) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    init {
        SessionManager.init(application)
        viewModelScope.launch {
            // UNA sola carga al entrar: cargarPaginaInicial ya pide la foto
            // completa de la sede (refrescarMetricasYAlertas). Repetirla aquí
            // cancelaba esa foto y volvía a leer todo el catálogo sin motivo.
            cargarPaginaInicial()
            refrescarDisponibilidadImportacion()
            loadReadAlerts()
            observarBusquedaServerSide()
        }
        // Contexto de sesión vivo: el VM sobrevive al logout/login en la misma
        // Activity. Si cambia farmacia, sede o usuario, se suelta la sede
        // anterior y se relee. Cubre el caso en que al cerrar sesión la sede
        // vuelve a "principal" y la nueva entrada repite el mismo id.
        viewModelScope.launch {
            combine(
                alertas,
                _readAlerts,
                _productosTodaLaSede
            ) { listaAlertas, leidas, fotoCompleta ->
                Triple(listaAlertas, leidas.keys, fotoCompleta != null)
            }.collect { (listaAlertas, readKeys, tieneFotoCompleta) ->
                if (!tieneFotoCompleta) return@collect
                val farmaciaId = SessionManager.clienteIdGarantizado
                val sucursalId = SessionManager.sucursalIdEfectiva
                if (farmaciaId.isNotBlank() && sucursalId.isNotBlank()) {
                    com.app.administradorfarmadon.notificaciones.StockNotificationDispatcher
                        .sincronizarYNotificarAlertas(
                            farmaciaId = farmaciaId,
                            sucursalId = sucursalId,
                            alertas = listaAlertas,
                            readAlertKeys = readKeys
                        )
                }
            }
        }
        viewModelScope.launch {
            combine(
                SessionManager.clienteIdFlow,
                SessionManager.sucursalFlow,
                SessionManager.cajeroFlow
            ) { clienteId, sucursalId, usuarioId ->
                Triple(clienteId, sucursalId.ifBlank { "principal" }, usuarioId)
            }
                .distinctUntilChanged()
                .collect { (clienteId, sucursalId, usuarioId) ->
                    val actual = huellaContexto(clienteId, sucursalId, usuarioId)
                    // Sin farmacia o sede no hay nada que consultar todavía; cuando
                    // llegan, se recarga aunque la huella anterior esté vacía (el
                    // primer intento pudo caer en medio del login y no dejar sello).
                    if (clienteId.isNotBlank() && sucursalId.isNotBlank() &&
                        contextoSesionCargado != actual
                    ) {
                        alCambiarSede()
                    }
                }
        }
        // La época cambia al entrar, salir o cambiar de sede: suelta cualquier
        // estado de la sesión anterior aunque la sede y el usuario se repitan.
        viewModelScope.launch {
            SessionManager.sessionEpoch.collect { sincronizarContextoDeSesion() }
        }
        // Los totales de arriba se miden sobre el universo VIVO (foto de la sede
        // pisada por las páginas escuchadas), no sobre una foto congelada: si
        // alguien registra una entrada, vende o elimina una ficha desde el
        // detalle, la cinta cambia en el acto (R14/R25).
        viewModelScope.launch(Dispatchers.Default) {
            productosSede.collect { universo -> aplicarMetricas(universo) }
        }
    }

    // La hora del servidor la sincroniza RelojServidorSincronizador (fuente única
    // en compartido/logica): aquí no se duplica esa responsabilidad.

    // ── Observador de búsqueda server-side con debounce 300ms y estados honestos ──
    private fun observarBusquedaServerSide() {
        _uiState.map { it.searchQuery }.distinctUntilChanged()
            .debounce(300.milliseconds)
            .onEach { queryRaw ->
                val query = queryRaw.trim()
                // Reset paginación búsqueda
                cursorBusqueda = null
                finBusqueda = false
                jobBusqueda?.cancel()
                if (query.isEmpty()) {
                    // Salir de búsqueda: estados honestos Idle, volver a lista base infinita
                    _uiState.update {
                        it.copy(
                            isEnBusqueda = false,
                            finListaBase = finListaAlcanzado,
                            busquedaEstado = InventarioBusquedaEstado.Idle,
                            resultadosBusqueda = emptyList(),
                            isLoading = false,
                            isLoadingMore = false
                        )
                    }
                    return@onEach
                }
                // Entrar en búsqueda: misma ejecución real que el botón "Reintentar"
                ejecutarBusquedaServer(query)
            }.launchIn(viewModelScope)
    }

    /**
     * Ejecución real de la búsqueda server-side. La usan el pipeline con debounce
     * y el botón "Reintenta la búsqueda": mismo camino, mismos estados honestos
     * y misma correlación contra respuestas tardías.
     */
    private fun ejecutarBusquedaServer(query: String) {
        _uiState.update {
            it.copy(
                isEnBusqueda = true,
                busquedaEstado = InventarioBusquedaEstado.Cargando,
                isLoading = true,
                isLoadingMore = false,
                finListaBusqueda = false,
                errorCargarMas = null
            )
        }
        jobBusqueda?.cancel()
        val reqId = ++busquedaRequestId
        jobBusqueda = viewModelScope.launch {
            try {
                        val farmaciaId = SessionManager.clienteIdGarantizado
                        val sucursalId = SessionManager.sucursalIdEfectiva
                        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
                            _uiState.update {
                                it.copy(
                                    busquedaEstado = InventarioBusquedaEstado.Error(TraductorErroresHumanos.sesionNoValida()),
                                    isLoading = false
                                )
                            }
                            return@launch
                        }
                        // Llamada server-side: NO depende de los 50 ya cargados, Firestore filtra por prefijo
                        val pagina = repository.buscarInventarioPaginado(
                            farmaciaId = farmaciaId,
                            sucursalId = sucursalId,
                            texto = query,
                            limit = 50,
                            startAfterDoc = null
                        )
                        // Blindaje de correlación: Si ya se disparó otra búsqueda más reciente, descartar esta respuesta tardía
                        if (reqId != busquedaRequestId || _uiState.value.searchQuery.trim() != query.trim() || sucursalId != SessionManager.sucursalIdEfectiva) {
                            return@launch
                        }
                        cursorBusqueda = pagina.ultimoDocumento
                        finBusqueda = pagina.esUltimaPagina
                        val resultadosServer = pagina.productos

                        val queryLimpia = query.trim().lowercase()
                        // Mismo predicado que la lista visible: si aquí no hay nada,
                        // la lista visible tampoco muestra nada (cero contradicciones).
                        // Se busca en el universo de la SEDE (foto + fresco), no en la
                        // página cargada: una coincidencia por ubicación, lote o
                        // palabra intermedia que vive más abajo del puesto 50 también
                        // aparece, aunque Firestore no la devuelva por prefijo.
                        val universoSede = productosSede.value.ifEmpty { _uiState.value.productsList }
                        val coincidenciasLocales = universoSede.filter { prod ->
                            coincideBusquedaLocal(prod, queryLimpia)
                        }

                        val resultadosFinales = (resultadosServer + coincidenciasLocales).distinctBy { it.id }

                        if (resultadosFinales.isEmpty()) {
                            // Estado honesto BusquedaVacia solo si NI en servidor NI en memoria hay coincidencias.
                            // La lista visible la escribe el cálculo derivado (único escritor): aquí no se toca.
                            _uiState.update {
                                it.copy(
                                    busquedaEstado = InventarioBusquedaEstado.BusquedaVacia,
                                    resultadosBusqueda = emptyList(),
                                    finListaBusqueda = true,
                                    isLoading = false,
                                    isLoadingMore = false
                                )
                            }
                        } else {
                            // Éxito: actualiza resultados (la lista visible la deriva el único escritor).
                            _uiState.update {
                                it.copy(
                                    busquedaEstado = InventarioBusquedaEstado.Exito,
                                    resultadosBusqueda = resultadosFinales,
                                    finListaBusqueda = finBusqueda,
                                    isLoading = false,
                                    isLoadingMore = false
                                )
                            }
                        }
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        Log.e("InventarioViewModel", "Error búsqueda server-side: ${e.message}", e)
                        _uiState.update {
                            it.copy(
                                busquedaEstado = InventarioBusquedaEstado.Error(
                                    TraductorErroresHumanos.traducir(e, "buscar en tu inventario")
                                ),
                                isLoading = false,
                                isLoadingMore = false
                            )
                        }
                    }
                }
    }

    /**
     * Reintento REAL de búsqueda: el pipeline solo reacciona cuando el texto CAMBIA,
     * así que el botón de error llama aquí y vuelve a pegarle al servidor con el
     * texto vigente (sin maquillar un no-op como si fuera reintento).
     */
    fun reintentarBusqueda() {
        val query = _uiState.value.searchQuery.trim()
        if (query.isEmpty()) return
        cursorBusqueda = null
        finBusqueda = false
        ejecutarBusquedaServer(query)
    }

    /**
     * Escribe los totales del inventario desde el universo que se está viendo (R25).
     *
     * ÚNICO escritor de los números de la cinta: corre cada vez que cambia el
     * universo vivo, no solo al entrar o al volver a primer plano. Así una
     * entrada, una venta o una eliminación hecha dentro del detalle se ven en
     * las tarjetas de arriba en el acto (R14), sin depender de un ON_RESUME que
     * la capa del detalle nunca dispara.
     *
     * No decide si los totales son completos: de eso es dueño
     * [refrescarMetricasYAlertas] con [InventarioUiState.metricasCompletas], que
     * la cinta usa para pintar "…" mientras la foto viaja.
     *
     * @param universo Universo vivo de la sede (foto + páginas escuchadas).
     */
    private fun aplicarMetricas(universo: List<PharmProduct>) {
        // Sin foto y sin página todavía no hay nada que medir (la cinta muestra "…").
        if (universo.isEmpty() && _productosTodaLaSede.value == null) return
        _uiState.update { current ->
            current.copy(
                totalProductsCount = universo.size,
                activeProductsCount = calculator.calculateActiveProductsCount(universo),
                totalInventoryValue = calculator.calculateTotalValue(universo),
                outOfStockCount = calculator.calculateOutOfStockCount(universo),
                lowStockCount = calculator.calculateLowStockCount(universo),
                porReponerCount = calculator.calculatePorReponerCount(universo),
                nearExpiryCount = calculator.calculateNearExpiryCount(universo),
                expiredCount = calculator.calculateExpiredCount(universo),
                expiredUnits = calculator.calculateExpiredUnits(universo),
                expiredLoss = calculator.calculateExpiredLoss(universo),
                illegibleDateCount = calculator.calculateIllegibleDateCount(universo),
                totalPresentacionesCount = calculator.calculatePresentationsCount(universo)
            )
        }
    }

    /**
     * Refresca las métricas globales y las alertas de toda la sede sin interrumpir la paginación viva.
     * Llamado al volver a primer plano (ON_RESUME) tras crear o editar productos (R8/R14).
     * UN SOLO VIAJE: descarga la colección una sola vez y alimenta alertas y métricas en memoria.
     */
    fun refrescarMetricasYAlertas() {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            _uiState.update {
                it.copy(metricasCompletas = false, errorMetricas = TraductorErroresHumanos.sesionNoValida())
            }
            return
        }
        _uiState.update { it.copy(errorMetricas = null) }
        metricasJob?.cancel()
        val generacionFoto = ++fotoGeneration
        val sedeEsperada = SessionManager.sucursalIdEfectiva
        _fotoEnViaje.value = true
        metricasJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val productos = repository.leerTodosLosProductos(farmaciaId, sucursalId)
                // Correlación: si mientras viajaba la foto cambió la sede (o
                // arrancó otra foto), esta respuesta vieja se tira sin pintar
                // datos de otra sede (R1).
                if (generacionFoto != fotoGeneration || sedeEsperada != SessionManager.sucursalIdEfectiva) {
                    return@launch
                }
                _productosTodaLaSede.value = productos
                // La foto ya está: los totales de la cinta son completos. Los números
                // los recalcula el observador del universo vivo (escritor único).
                _uiState.update { it.copy(metricasCompletas = true, errorMetricas = null) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("InventarioViewModel", "No se pudieron calcular las métricas completas del inventario: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        metricasCompletas = false,
                        errorMetricas = TraductorErroresHumanos.traducir(e, "calcular los totales de tu sede")
                    )
                }
            } finally {
                // Solo la foto vigente apaga la señal: una foto vieja que llega
                // tarde no puede dejar "actualizando" apagado.
                if (generacionFoto == fotoGeneration) _fotoEnViaje.value = false
            }
        }
    }

    /**
     * Reintento visible de la foto completa de la sede (métricas + alertas).
     *
     * Es el mismo camino que la carga normal: si la foto había fallado, la
     * cinta y el panel mostraban la causa con este reintento en vez de un
     * "…" eterno sin explicación.
     */
    fun reintentarMetricas() {
        refrescarMetricasYAlertas()
    }

    /**
     * Deja la ficha que acaba de cerrarse como verdad vigente (R14/R8).
     *
     * Mientras el detalle está abierto se pueden registrar entradas, corregir
     * lotes, cambiar precios o eliminar el producto. Ese detalle es una capa
     * dentro de esta misma pantalla: cerrarlo NO dispara ON_RESUME, así que la
     * lista y las tarjetas se quedaban con la foto vieja.
     *
     * Aquí se relee SOLO esa ficha (una lectura puntual, no la sede entera) y
     * se deja como verdad donde ya estaba: si sigue existiendo, entra fresca en
     * la lista, en los resultados de búsqueda y en la foto de la sede; si ya no
     * existe, sale de las tres (el universo vivo la descarta en el acto).
     *
     * @param productId Producto que estaba abierto en el detalle.
     */
    fun sincronizarFichaDelDetalle(productId: String) {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank() || productId.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val fresca = try {
                repository.leerFicha(farmaciaId, sucursalId, productId)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // No es una falla visible: la lista sigue con la escucha en vivo y la
                // próxima foto de la sede corrige cualquier resto (R19: nada mudo).
                Log.w("InventarioViewModel", "No se pudo releer la ficha cerrada: ${e.message}")
                return@launch
            }
            // Correlación de sede: nada de pintar la ficha de una sede que ya cambió (R1).
            if (sucursalId != SessionManager.sucursalIdEfectiva) return@launch
            if (fresca != null) {
                _uiState.update { estado ->
                    estado.copy(
                        productsList = estado.productsList.reemplazandoSiExiste(fresca),
                        resultadosBusqueda = estado.resultadosBusqueda.reemplazandoSiExiste(fresca)
                    )
                }
                _productosTodaLaSede.update { foto -> foto?.reemplazandoSiExiste(fresca) }
            } else {
                _uiState.update { estado ->
                    estado.copy(
                        productsList = estado.productsList.filterNot { it.id == productId },
                        resultadosBusqueda = estado.resultadosBusqueda.filterNot { it.id == productId }
                    )
                }
                _productosTodaLaSede.update { foto -> foto?.filterNot { it.id == productId } }
            }
        }
    }

    /**
     * Sincroniza el inventario con la sesión vigente al entrar a la pantalla.
     *
     * El ViewModel sobrevive al cierre de sesión porque vive en la Activity.
     * Si entró otra persona con otra sede (o otra farmacia), la primera
     * composición suelta la sede anterior en vez de mostrar su inventario bajo
     * la cabecera nueva. Si el contexto es el mismo, no relee nada.
     */
    fun sincronizarContextoDeSesion(): Boolean {
        val actual = contextoDeSesion()
        if (contextoSesionCargado.isNotBlank() && contextoSesionCargado != actual) {
            alCambiarSede()
            return true
        }
        return false
    }

    /**
     * Huella única del contexto operativo: farmacia + sede + usuario.
     *
     * Incluye el uid para que dos personas de la misma farmacia y sede
     * tampoco hereden estados locales del anterior.
     */
    private fun contextoDeSesion(): String = huellaContexto(
        clienteId = SessionManager.clienteIdGarantizado,
        sucursalId = SessionManager.sucursalIdEfectiva,
        usuarioId = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
    ) + "|${SessionManager.sessionEpoch.value}"

    private fun huellaContexto(clienteId: String, sucursalId: String, usuarioId: String): String =
        "$clienteId|$sucursalId|$usuarioId"

    /**
     * Actualiza si el acceso "Traer catálogo de otra sede" debe mostrarse.
     *
     * Se muestra solo si la persona puede operar el catálogo, existe otra sede
     * y esa otra sede tiene al menos un producto. La comprobación es puntual y
     * acotada; no abre escuchas ni bloquea la lista.
     */
    fun refrescarDisponibilidadImportacion() {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank() ||
            !PuertaDueno.puedeOperarDinero(SessionManager.rol)
        ) {
            disponibilidadImportacionJob?.cancel()
            _puedeImportarCatalogo.value = false
            return
        }
        disponibilidadImportacionJob?.cancel()
        disponibilidadImportacionJob = viewModelScope.launch(Dispatchers.IO) {
            val hayOtrasSedes = com.app.administradorfarmadon.compartido.logica.PuertaMultisede
                .hayOtrasSedesOperativas(farmaciaId = farmaciaId)
            val disponible = hayOtrasSedes && repository.hayOtraSedeConProductos(farmaciaId, sucursalId)
            // Una respuesta vieja jamás pinta la sede nueva.
            if (farmaciaId == SessionManager.clienteIdGarantizado &&
                sucursalId == SessionManager.sucursalIdEfectiva
            ) {
                _puedeImportarCatalogo.value = disponible
            }
        }
    }

    /**
     * Reinicia el contexto al cambiar de sede y recarga la lista nueva.
     *
     * La sede anterior no deja rastros: búsqueda, filtros, pestaña, orden,
     * lista, foto completa, métricas y errores se sueltan antes de pedir lo
     * nuevo (ver [reiniciarEstadoPorSede]). El detalle abierto lo cierra la
     * pantalla, dueña de ese estado local.
     */
    fun alCambiarSede() {
        val actual = contextoDeSesion()
        if (contextoSesionCargado == actual) return
        contextoSesionCargado = actual
        jobBusqueda?.cancel()
        busquedaRequestId++
        cursorBusqueda = null
        finBusqueda = false
        _productosTodaLaSede.value = null
        vistosPendientes = null
        _estadoTab.value = "TODOS"
        _filterState.value = InventarioFilterState()
        _uiState.update { reiniciarEstadoPorSede(it) }
        cargarPaginaInicial()
        refrescarDisponibilidadImportacion()
    }

    // ── Paginación silenciosa: primera página (limit 50) ──
    fun cargarPaginaInicial() {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorCargaInicial = TraductorErroresHumanos.sesionNoValida()
                )
            }
            return
        }
        val currentGen = ++cargaSucursalGeneration
        val sucursalEsperada = sucursalId
        // La huella se toma de EXACTAMENTE los mismos valores que se consultan.
        // Si la sesión cambia entre la lectura y la consulta, el observador de
        // sesión ve la diferencia y vuelve a cargar la sede correcta.
        contextoSesionCargado = huellaContexto(
            clienteId = farmaciaId,
            sucursalId = sucursalId,
            usuarioId = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        ) + "|${SessionManager.sessionEpoch.value}"
        finListaAlcanzado = false
        ultimoDoc = null
        ultimaPaginaViva = 0
        paginasExtraVivas.cancelarTodas()
        // La primera emisión suelta todo lo viejo (como un reemplazo) y las
        // siguientes fusionan: así nunca se mezcla lo de otra sede o carga.
        idsPaginaInicial = _uiState.value.productsList.map { it.id }.toSet()
        _uiState.update {
            it.copy(
                isLoading = true,
                isLoadingMore = false,
                finListaBase = false,
                errorCargaInicial = null,
                errorCargarMas = null
            )
        }
        jobPagina?.cancel()
        refrescarMetricasYAlertas()
        jobPagina = repository.observarInventarioPaginado(
            farmaciaId,
            sucursalId,
            limit = 50,
            startAfterDoc = null
        )
            .onEach { pagina ->
                onPagina(
                    pagina,
                    esInicial = true,
                    generation = currentGen,
                    sucursalEsperada = sucursalEsperada,
                    indicePagina = 0
                )
            }
            .catch { e ->
                if (e is CancellationException) throw e
                Log.e("InventarioViewModel", "Error cargando página inicial: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorCargaInicial = TraductorErroresHumanos.traducir(e, "cargar tu inventario")
                    )
                }
            }.flowOn(Dispatchers.Default).launchIn(viewModelScope)
    }

    /**
     * Re-suscribe SOLO la primera página a su rango vivo, conservando las
     * páginas 2..N ya cargadas ([fusionarPaginaInicial] las preserva). Así,
     * al volver a la lista tras crear o editar una ficha, lo nuevo entra en
     * su posición alfabética sin recargar la foto completa ni perder el
     * scroll. Los rangos aún no cargados siguen llegando por [cargarMas].
     */
    fun refrescarPrimeraPagina() {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return
        val currentGen = cargaSucursalGeneration
        jobPagina?.cancel()
        jobPagina = repository.observarInventarioPaginado(
            farmaciaId,
            sucursalId,
            limit = 50,
            startAfterDoc = null
        )
            .onEach { pagina ->
                onPagina(
                    pagina,
                    esInicial = true,
                    generation = currentGen,
                    sucursalEsperada = sucursalId,
                    indicePagina = 0
                )
            }
            .catch { e ->
                if (e is CancellationException) throw e
                Log.e("InventarioViewModel", "Error refrescando primera página: ${e.message}", e)
                if (_uiState.value.productsList.isEmpty()) {
                    _uiState.update {
                        it.copy(errorCargaInicial = TraductorErroresHumanos.traducir(e, "cargar tu inventario"))
                    }
                }
            }.flowOn(Dispatchers.Default).launchIn(viewModelScope)
    }

    fun cargarMas() {
        if (_uiState.value.isEnBusqueda) {
            cargarMasBusqueda()
            return
        }
        if (_uiState.value.isLoading || _uiState.value.isLoadingMore || finListaAlcanzado) return
        debounceMasJob?.cancel()
        debounceMasJob = viewModelScope.launch {
            delay(120)
            ejecutarCargarMas()
        }
    }

    private fun cargarMasBusqueda() {
        if (_uiState.value.isLoading || _uiState.value.isLoadingMore || finBusqueda) return
        if (_uiState.value.searchQuery.trim().isBlank() || cursorBusqueda == null) return
        debounceMasJob?.cancel()
        debounceMasJob = viewModelScope.launch {
            delay(120)
            // La consulta vigente vive en el estado (fuente única): se lee tras
            // el debounce y el cursor nulo frena si el texto cambió a mitad.
            val textoVigente = _uiState.value.searchQuery.trim()
            val reqIdCapturado = busquedaRequestId
            val sucursalCapturada = SessionManager.sucursalIdEfectiva
            if (textoVigente.isBlank() || cursorBusqueda == null) return@launch
            _uiState.update { it.copy(isLoadingMore = true, errorCargarMas = null) }
            try {
                val farmaciaId = SessionManager.clienteIdGarantizado
                val sucursalId = SessionManager.sucursalIdEfectiva
                val pagina = repository.buscarInventarioPaginado(
                    farmaciaId = farmaciaId,
                    sucursalId = sucursalId,
                    texto = textoVigente,
                    limit = 50,
                    startAfterDoc = cursorBusqueda
                )
                // Correlación: si mientras viajaba la página arrancó otra búsqueda
                // (o cambió la sede), esta página vieja se tira sin tocar lo nuevo.
                val decision = resolverPaginaBusqueda(
                    reqIdCapturado = reqIdCapturado,
                    reqIdVigente = busquedaRequestId,
                    textoCapturado = textoVigente,
                    textoVigente = _uiState.value.searchQuery.trim(),
                    sucursalCapturada = sucursalCapturada,
                    sucursalVigente = SessionManager.sucursalIdEfectiva,
                    enBusqueda = _uiState.value.isEnBusqueda
                )
                if (decision != DecisionPaginaBusqueda.APLICAR) {
                    if (decision == DecisionPaginaBusqueda.DESCARTAR_LIBERAR_CARGA) {
                        _uiState.update { it.copy(isLoadingMore = false) }
                    }
                    return@launch
                }
                cursorBusqueda = pagina.ultimoDocumento
                finBusqueda = pagina.esUltimaPagina
                val actuales = _uiState.value.resultadosBusqueda
                val mapa = actuales.associateBy { it.id }.toMutableMap()
                pagina.productos.forEach { mapa[it.id] = it }
                val acumulados = mapa.values.sortedBy { it.name.lowercase() }
                val estado: InventarioBusquedaEstado =
                    if (acumulados.isEmpty()) InventarioBusquedaEstado.BusquedaVacia else InventarioBusquedaEstado.Exito
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        finListaBusqueda = finBusqueda,
                        resultadosBusqueda = acumulados,
                        busquedaEstado = estado,
                        errorCargarMas = null
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("InventarioViewModel", "Error paginando búsqueda: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        errorCargarMas = TraductorErroresHumanos.traducir(e, "cargar más resultados")
                    )
                }
            }
        }
    }

    private fun ejecutarCargarMas() {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank() || ultimoDoc == null) return
        if (_uiState.value.isLoadingMore) return
        val currentGen = cargaSucursalGeneration
        val sucursalEsperada = sucursalId
        val indicePagina = ++ultimaPaginaViva
        _uiState.update { it.copy(isLoadingMore = true, errorCargarMas = null) }
        // Acumulativo: cada página mantiene su radio vivo; solo la última mueve el cursor
        val nuevoJob = repository.observarInventarioPaginado(
            farmaciaId,
            sucursalId,
            limit = 50,
            startAfterDoc = ultimoDoc
        )
            .onEach { pagina ->
                onPagina(
                    pagina,
                    esInicial = false,
                    generation = currentGen,
                    sucursalEsperada = sucursalEsperada,
                    indicePagina = indicePagina
                )
            }
            .catch { e ->
                if (e is CancellationException) throw e
                Log.e("InventarioViewModel", "Error cargando más: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        errorCargarMas = TraductorErroresHumanos.traducir(e, "cargar más productos")
                    )
                }
            }.flowOn(Dispatchers.Default).launchIn(viewModelScope)
        // Cada página conserva su escucha en vivo (no se pisa la de la anterior):
        // todas las fichas cargadas se refrescan mientras la persona sigue bajando.
        paginasExtraVivas.agregar(indicePagina, nuevoJob)
    }

    private fun onPagina(
        pagina: InventarioFirestoreRepository.PaginaInventario,
        esInicial: Boolean,
        generation: Long,
        sucursalEsperada: String,
        indicePagina: Int
    ) {
        if (generation != cargaSucursalGeneration || sucursalEsperada != SessionManager.sucursalIdEfectiva) {
            // Descartar página de generación o sede obsoleta
            return
        }
        // Solo la ÚLTIMA página pedida mueve el cursor, decide el fin de lista y
        // apaga el "cargando más": una actualización en vivo de una página
        // anterior refresca su contenido, pero no habilita otro pedido encima.
        val esUltimaPaginaPedida = indicePagina >= ultimaPaginaViva
        if (esUltimaPaginaPedida) {
            ultimoDoc = pagina.ultimoDocumento
            finListaAlcanzado = pagina.esUltimaPagina
        }
        // Con varias páginas escuchando a la vez, la fusión vive DENTRO del update
        // atómico: dos emisiones simultáneas no pueden pisarse la una a la otra
        // (ninguna página se pierde de la lista).
        val idsPreviosPaginaInicial = idsPaginaInicial
        _uiState.update { estado ->
            // La primera página se FUSIONA (nunca reemplaza): refresca sus fichas y
            // suelta las que ya no existen, pero conserva las páginas 2..N acumuladas.
            val combinada = if (esInicial) {
                fusionarPaginaInicial(estado.productsList, idsPreviosPaginaInicial, pagina.productos)
            } else {
                val mapa = estado.productsList.associateBy { it.id }.toMutableMap()
                pagina.productos.forEach { mapa[it.id] = it }
                mapa.values.sortedBy { it.name.lowercase() }
            }
            // Los totales NO se escriben aquí: los mide el observador del universo
            // vivo sobre foto + páginas (escritor único, R25). Pintar la página
            // parcial como total era lo que dejaba la cinta desactualizada tras
            // editar o eliminar una ficha en el detalle (R14).
            estado.copy(
                isLoading = false,
                isLoadingMore = if (esUltimaPaginaPedida) false else estado.isLoadingMore,
                errorCargaInicial = if (esInicial) null else estado.errorCargaInicial,
                errorCargarMas = if (esInicial) estado.errorCargarMas else null,
                finListaBase = finListaAlcanzado,
                productsList = combinada
            )
        }
        if (esInicial) {
            val idsFrescos = pagina.productos.map { it.id }.toSet()
            // Ojo: salir de la primera página NO es estar borrado. Al crearse
            // productos que ordenan antes, los últimos de la página quedan
            // fuera del rango (limit 50) pero siguen existiendo: purgarlos de
            // la foto hacía que el costo y el conteo bajaran solos. Solo sale
            // de la foto quien el servidor confirma que ya no existe (borrado
            // aquí o en otra terminal); ante cualquier duda, se queda.
            val salieronDePagina = idsPaginaInicial - idsFrescos
            idsPaginaInicial = idsFrescos
            if (salieronDePagina.isNotEmpty()) {
                val farmaciaId = SessionManager.clienteIdGarantizado
                val sedeCapturada = sucursalEsperada
                val generacionCapturada = generation
                viewModelScope.launch {
                    val existen = mutableMapOf<String, Boolean>()
                    for (id in salieronDePagina) {
                        existen[id] = try {
                            repository.leerFicha(farmaciaId, sedeCapturada, id) != null
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            true
                        }
                    }
                    val confirmados = confirmadosParaSalirDeFoto(salieronDePagina, existen)
                    if (confirmados.isEmpty()) return@launch
                    if (generacionCapturada != cargaSucursalGeneration ||
                        sedeCapturada != SessionManager.sucursalIdEfectiva
                    ) return@launch
                    _productosTodaLaSede.update { foto -> foto?.filterNot { it.id in confirmados } }
                }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        val queryTrimmed = query.trim()
        if (queryTrimmed.isEmpty()) {
            jobBusqueda?.cancel()
            cursorBusqueda = null
            finBusqueda = false
            _uiState.update {
                it.copy(
                    searchQuery = query,
                    isEnBusqueda = false,
                    finListaBase = finListaAlcanzado,
                    busquedaEstado = InventarioBusquedaEstado.Idle,
                    resultadosBusqueda = emptyList(),
                    isLoading = false,
                    isLoadingMore = false
                )
            }
        } else {
            _uiState.update { it.copy(searchQuery = query) }
        }
    }

    /**
     * Resuelve el código que acaba de disparar la pistola lectora.
     *
     * Mira el universo vivo de la sede ([productosSede]: foto completa pisada
     * por lo fresco), así encuentra fichas que están más abajo del puesto 50.
     * Devuelve null cuando ninguna ficha lo tiene o cuando dos lo comparten:
     * en ese caso no se abre nada y la lista sigue contando la verdad.
     *
     * @param codigo Código tal como lo entregó el lector.
     * @return La ficha única que lo tiene como código principal o alias.
     */
    fun productoPorCodigoEscaneado(codigo: String): PharmProduct? {
        val universo = productosSede.value.ifEmpty { _uiState.value.productsList }
        return productoUnicoPorCodigo(universo, codigo)
    }

    fun seleccionarEstadoTab(tab: String) {
        _estadoTab.value = tab
    }

    /**
     * Agrega o quita una categoría del filtro.
     *
     * Varias categorías pueden quedar marcadas a la vez (como los estados de
     * stock): la insignia cuenta cada una desde el estado, sin copias.
     *
     * @param category Categoría a marcar o desmarcar. "Todos" limpia el filtro.
     */
    fun toggleCategoryFilter(category: String) {
        // Fuente única: el estado de filtros gobierna (la insignia cuenta desde ahí).
        if (category == "Todos") {
            _filterState.update { it.copy(categorias = emptySet()) }
            return
        }
        _filterState.update { c ->
            c.copy(
                categorias = if (c.categorias.contains(category)) {
                    c.categorias - category
                } else {
                    c.categorias + category
                }
            )
        }
    }

    /** Agrega o quita un proveedor del filtro múltiple de inventario. */
    fun toggleProviderFilter(providerKey: String) {
        _filterState.update { state ->
            state.copy(
                proveedores = if (providerKey in state.proveedores) {
                    state.proveedores - providerKey
                } else {
                    state.proveedores + providerKey
                }
            )
        }
    }

    fun toggleEstadoStockFilter(estado: String) {
        _filterState.update { c -> c.copy(estadoStock = if (c.estadoStock.contains(estado)) c.estadoStock - estado else c.estadoStock + estado) }
    }

    fun toggleVencidosMetric() {
        _filterState.update { c ->
            val s = c.estadoStock.contains("Vencido")
            c.copy(estadoStock = if (s) c.estadoStock - "Vencido" else c.estadoStock + "Vencido")
        }
    }

    fun toggleClasificacionFilter(c: String) {
        _filterState.update { it.copy(clasificacion = if (it.clasificacion.contains(c)) it.clasificacion - c else it.clasificacion + c) }
    }

    fun setFilterPanelOpen(open: Boolean) {
        _uiState.update { it.copy(isFilterPanelOpen = open) }
    }

    fun updateFilter(update: InventarioFilterState.() -> InventarioFilterState) {
        _filterState.update { it.update() }
    }

    fun clearAllFilters() {
        _filterState.value = InventarioFilterState()
        _uiState.update {
            it.copy(
                sortColumn = SortOption.ALFABETICO_AZ.column,
                sortDirection = SortOption.ALFABETICO_AZ.direction
            )
        }
    }

    /**
     * Cambia el orden al tocar una columna del encabezado.
     *
     * La fuente única del orden es la pareja (columna, dirección): este es el único
     * camino que la mueve desde el encabezado. El panel deriva su etiqueta desde
     * esa pareja (cero espejo guardado).
     *
     * @param column Columna tocada por la persona (producto, stock o vencimiento).
     */
    fun toggleSort(column: InventarioSortColumn) {
        _uiState.update { c ->
            val (nc, nd) = siguientePasoOrden(c.sortColumn, c.sortDirection, column)
            c.copy(sortColumn = nc, sortDirection = nd)
        }
    }

    /**
     * Aplica el orden elegido en el panel de filtros.
     *
     * Mueve la pareja (columna, dirección), fuente única del orden real.
     *
     * @param option Orden elegido por la persona en el desplegable.
     */
    fun onSortOptionSelected(option: SortOption) {
        _uiState.update {
            it.copy(sortColumn = option.column, sortDirection = option.direction)
        }
    }

    /**
     * Marca como vistas TODAS las alertas actuales (barrido de la sede).
     *
     * Solo por acción explícita de la persona (botón «Marcar todas» del panel):
     * abrir el panel ya no marca nada. La marca de una sola alerta al abrir su
     * tarea es [markAsRead].
     *
     * Si alguna marca falla, la falla se ve en el panel con causa y reintento
     * (nunca queda solo en el registro): lo pendiente se guarda para que el
     * reintento repita exactamente esas marcas.
     */
    fun markAlertsAsRead() {
        val cur = alertas.value
        val read = _readAlerts.value
        if (cur.isEmpty()) return
        // R1: sin farmacia activa NO se escribe con otro identificador; la alerta
        // queda pendiente y la persona ve por qué (sesión) con su reintento.
        val tenant = resolverTenantAlertasVistas(SessionManager.clienteIdGarantizado)
        if (tenant == null) {
            Log.w("InventarioVM", "Sin farmacia activa: alertas no marcadas como vistas.")
            vistosPendientes = cur.map { VistoPendiente(it.productId, it.tipo.name, it.mensaje, it.subclave) }
            _uiState.update { it.copy(errorVistos = TraductorErroresHumanos.sesionNoValida()) }
            return
        }
        val pendientes = cur.filter { al ->
            val key = InventarioAlertasLogic.claveVisto(al.productId, al.tipo.name, al.subclave)
            val r = read[key]
            r == null || r.lastMessage != al.mensaje
        }.map { VistoPendiente(it.productId, it.tipo.name, it.mensaje, it.subclave) }
        if (pendientes.isEmpty()) return
        pendientes.forEach {
            com.app.administradorfarmadon.notificaciones.StockNotificationDispatcher
                .cancelarNotificacionAlerta(it.productId, it.tipo, it.subclave)
        }
        viewModelScope.launch {
            marcarVistos(tenant, pendientes)
        }
    }

    /**
     * Marca UNA alerta exacta (producto + tipo + detalle + mensaje).
     * Antes re-buscaba por producto+tipo y marcaba la primera: con dos
     * presentaciones del mismo producto, la segunda jamás quedaba vista.
     *
     * Si la marca falla, la falla se ve en el panel con causa y reintento.
     */
    fun markAsRead(productId: String, tipo: String, mensaje: String, sub: String = "") {
        val key = InventarioAlertasLogic.claveVisto(productId, tipo, sub)
        val rec = _readAlerts.value[key]
        val tenant = resolverTenantAlertasVistas(SessionManager.clienteIdGarantizado)
        if (tenant == null) {
            Log.w("InventarioVM", "Sin farmacia activa: alerta no marcada como vista.")
            vistosPendientes = listOf(VistoPendiente(productId, tipo, mensaje, sub))
            _uiState.update { it.copy(errorVistos = TraductorErroresHumanos.sesionNoValida()) }
            return
        }
        if (rec == null || rec.lastMessage != mensaje) {
            com.app.administradorfarmadon.notificaciones.StockNotificationDispatcher
                .cancelarNotificacionAlerta(productId, tipo, sub)
            viewModelScope.launch {
                marcarVistos(tenant, listOf(VistoPendiente(productId, tipo, mensaje, sub)))
            }
        }
    }

    /**
     * Único camino que escribe marcas de "visto" (R5).
     *
     * Marca la lista dada; si alguna falla, guarda lo pendiente y muestra
     * causa + reintento en el panel. Con éxito total, limpia el error.
     *
     * @param tenant Farmacia oficial de la sesión, ya validada.
     * @param pendientes Marcas exactas a escribir.
     */
    private suspend fun marcarVistos(tenant: String, pendientes: List<VistoPendiente>) {
        if (pendientes.isEmpty()) return
        try {
            val items = pendientes.map {
                AlertPersistenceManager.MarcaVistoItem(
                    productId = it.productId,
                    tipo = it.tipo,
                    message = it.mensaje,
                    sub = it.subclave
                )
            }
            AlertPersistenceManager.markAllAsReadBatch(tenant, items)
            vistosPendientes = null
            _uiState.update { it.copy(errorVistos = null) }
            loadReadAlerts()
        } catch (e: Exception) {
            Log.e("InventarioVM", "No se pudo marcar lote de alertas vistas: ${e.message}", e)
            vistosPendientes = pendientes
            _uiState.update {
                it.copy(errorVistos = TraductorErroresHumanos.traducir(e, "marcar tus alertas como vistas"))
            }
        }
    }

    /**
     * Reintento visible de los "vistos" que fallaron.
     *
     * Repite exactamente lo pendiente (las marcas que fallaron, o la lectura
     * si lo que falló fue leer): mismo camino, verdad reconciliada.
     */
    fun reintentarVistos() {
        when (val reintento = resolverReintentoVistos(vistosPendientes)) {
            is ReintentoVistos.RecargarVistos -> viewModelScope.launch { loadReadAlerts() }
            is ReintentoVistos.MarcarPendientes -> {
                val tenant = resolverTenantAlertasVistas(SessionManager.clienteIdGarantizado)
                if (tenant == null) {
                    _uiState.update { it.copy(errorVistos = TraductorErroresHumanos.sesionNoValida()) }
                    return
                }
                viewModelScope.launch { marcarVistos(tenant, reintento.pendientes) }
            }
        }
    }

    /**
     * Refresca las marcas de "visto" (no vuelve a leer el catálogo).
     *
     * La foto completa de la sede la piden sus dueños: la entrada a la pantalla
     * ([cargarPaginaInicial]) y el regreso a primer plano
     * ([refrescarMetricasYAlertas]). Antes esta función también la pedía, así
     * que cada entrada y cada vuelta leían toda la sede dos veces.
     */
    fun refrescarAlertasLeidas() {
        viewModelScope.launch { loadReadAlerts() }
    }

    /**
     * Lee las alertas ya vistas por la sede desde la farmacia oficial de la sesión (R1).
     *
     * La farmacia sale SIEMPRE de [SessionManager.clienteIdGarantizado] mediante la dueña
     * única [resolverTenantAlertasVistas]: jamás se sustituye por el id de la usuaria ni
     * por otro identificador. Sin farmacia activa no se lee nada y lo ya visto en memoria
     * se conserva tal cual (leer con otro identificador mezclaría sedes).
     *
     * Si la lectura falla, la falla se ve en el panel con causa y reintento.
     * Con éxito, limpia el error solo si no hay marcas pendientes (el error de
     * una marca fallida lo limpia su propio éxito, no esta lectura).
     */
    private suspend fun loadReadAlerts() {
        try {
            val farmaciaId = resolverTenantAlertasVistas(SessionManager.clienteIdGarantizado)
            if (farmaciaId == null) {
                Log.w("InventarioVM", "Sin farmacia activa: no se leen alertas vistas.")
                return
            }
            _readAlerts.value = AlertPersistenceManager.getReadAlerts(farmaciaId)
            if (vistosPendientes == null) {
                _uiState.update { it.copy(errorVistos = null) }
            }
        } catch (e: Exception) {
            android.util.Log.e("InventarioVM", "No se pudo leer alertas vistas: ${e.message}", e)
            _uiState.update {
                it.copy(errorVistos = TraductorErroresHumanos.traducir(e, "leer tus alertas vistas"))
            }
        }
    }

    private fun formatReadTimestamp(ts: Long): String {
        if (ts == 0L) return ""; return try {
            val sdf = java.text.SimpleDateFormat(
                "h:mm a",
                java.util.Locale.US
            ); sdf.format(java.util.Date(ts)).lowercase()
        } catch (e: Exception) {
            android.util.Log.w("InventarioVM", "format timestamp falló", e); ""
        }
    }


    /**
     * Cierra todas las escuchas vivas del inventario y los debounces pendientes.
     *
     * Es la salida limpia única: al cerrar la pantalla no queda ninguna conexión
     * abierta gastando lecturas ni pintando respuestas tardías (R8).
     */
    private fun cancelarTodasLasEscuchas() {
        jobPagina?.cancel()
        jobPagina = null
        paginasExtraVivas.cancelarTodas()
        jobBusqueda?.cancel()
        jobBusqueda = null
        debounceMasJob?.cancel()
        debounceMasJob = null
    }

    /**
     * Desmontaje total al cerrar sesión: cierra páginas vivas, búsqueda,
     * métricas e importación, invalida generaciones en vuelo y devuelve
     * cada estado a su valor inicial. El ViewModel vive a nivel de
     * Activity: sin esto el inventario de la cuenta que se fue quedaba
     * pintado bajo la sesión de la siguiente persona.
     */
    fun alCerrarSesion() {
        cancelarTodasLasEscuchas()
        disponibilidadImportacionJob?.cancel()
        disponibilidadImportacionJob = null
        metricasJob?.cancel()
        metricasJob = null
        busquedaRequestId++
        cargaSucursalGeneration++
        fotoGeneration++
        ultimoDoc = null
        finListaAlcanzado = false
        ultimaPaginaViva = 0
        idsPaginaInicial = emptySet()
        cursorBusqueda = null
        finBusqueda = false
        vistosPendientes = null
        contextoSesionCargado = ""
        _readAlerts.value = emptyMap()
        _etiquetasPendientes.value = EtiquetasPendientesSede()
        _uiState.value = InventarioUiState()
        _puedeImportarCatalogo.value = false
        _filterState.value = InventarioFilterState()
        _estadoTab.value = "TODOS"
    }

    override fun onCleared() {
        super.onCleared()
        cancelarTodasLasEscuchas()
    }

    fun refreshInventory() {
        cargarPaginaInicial()
        refrescarDisponibilidadImportacion()
    }
}

// ── Reglas puras de lista y estado (fuente única de cada decisión, R25) ──

/**
 * Dice si un producto coincide con lo que la persona escribió en el buscador.
 *
 * Es el ÚNICO predicado de coincidencia local: lo usan tanto la lista visible
 * como la comprobación de "sin resultados", para que nunca se contradigan.
 * Ignora mayúsculas y tildes ("cafe" encuentra "Café") y revisa nombre, código,
 * categoría, presentación, concentración, contenido, lote y proveedor.
 *
 * @param producto Ficha a revisar.
 * @param queryLimpia Texto ya recortado y en minúsculas.
 * @return true si el producto coincide con el texto.
 */
internal fun coincideBusquedaLocal(producto: PharmProduct, queryLimpia: String): Boolean {
    if (queryLimpia.isBlank()) return false
    val querySinAcentos = BusquedaTokensHelper.quitarAcentos(queryLimpia)
    val nomNorm = BusquedaTokensHelper.quitarAcentos(producto.name.lowercase())
    val labNorm = BusquedaTokensHelper.quitarAcentos(producto.laboratorio.lowercase())
    val catNorm = BusquedaTokensHelper.quitarAcentos(producto.category.lowercase())
    val presNorm = BusquedaTokensHelper.quitarAcentos(producto.presentation.lowercase())
    val concNorm = BusquedaTokensHelper.quitarAcentos(producto.concentration.lowercase())
    val contNorm = BusquedaTokensHelper.quitarAcentos(producto.content.lowercase())
    val summaryNorm = BusquedaTokensHelper.quitarAcentos(producto.inventoryVisualSummary.lowercase())
    val principiosNorm = BusquedaTokensHelper.quitarAcentos(
        producto.principiosActivos.joinToString(" ") { "${it.nombre} ${it.concentracion}" }.lowercase()
    )
    val ubiNorm = BusquedaTokensHelper.quitarAcentos(producto.ubicacion.lowercase())
    val empNorm = BusquedaTokensHelper.quitarAcentos(producto.empaque.lowercase())
    // Solo lotes vigentes: un lote retirado o sin existencias no debe hacer
    // aparecer el producto al buscar por su código (historial != anaquel).
    val coincideLote = producto.lotes.any {
        (it.cantidad + it.cantidadBloqueada) > 0.001 && it.numero.lowercase().contains(queryLimpia)
    }
    val provNorm = InventarioFilterLogic.normalizarProveedor(producto.proveedor)
    val provIdNorm = InventarioFilterLogic.normalizarProveedor(producto.proveedorId)
    val coincideProveedor =
        (provNorm.isNotBlank() && provNorm.contains(querySinAcentos)) ||
            (provIdNorm.isNotBlank() && provIdNorm.contains(queryLimpia)) ||
            producto.lotes.any { lote ->
                val provLoteNorm = InventarioFilterLogic.normalizarProveedor(lote.proveedorNombre)
                val provLoteIdNorm = InventarioFilterLogic.normalizarProveedor(lote.proveedorId)
                (provLoteNorm.isNotBlank() && provLoteNorm.contains(querySinAcentos)) ||
                    (provLoteIdNorm.isNotBlank() && provLoteIdNorm.contains(queryLimpia))
            }
    return nomNorm.contains(querySinAcentos) || producto.name.lowercase().contains(queryLimpia) ||
        labNorm.contains(querySinAcentos) ||
        producto.code.lowercase().contains(queryLimpia) ||
        producto.secondaryCodes.any { it.lowercase().contains(queryLimpia) } ||
        coincideLote ||
        coincideProveedor ||
        catNorm.contains(querySinAcentos) ||
        presNorm.contains(querySinAcentos) ||
        concNorm.contains(querySinAcentos) ||
        contNorm.contains(querySinAcentos) ||
        summaryNorm.contains(querySinAcentos) ||
        principiosNorm.contains(querySinAcentos) ||
        ubiNorm.contains(querySinAcentos) ||
        empNorm.contains(querySinAcentos)
}

/**
 * Fusiona una emisión fresca de la primera página con la lista acumulada.
 *
 * Refresca las fichas de la primera página y suelta las que ya no existen,
 * pero CONSERVA las páginas 2..N ya cargadas (nunca las tira). En la primera
 * emisión tras una recarga, [idsPreviosPaginaInicial] trae todo lo viejo, así
 * que el resultado equivale a un reemplazo limpio sin mezclar sedes.
 *
 * @param acumulada Lista acumulada hasta ahora (páginas 1..N).
 * @param idsPreviosPaginaInicial Fichas que trajo la emisión anterior de la primera página.
 * @param paginaInicialFresca Fichas frescas de la primera página.
 * @return Lista combinada por id único, ordenada por nombre.
 */
internal fun fusionarPaginaInicial(
    acumulada: List<PharmProduct>,
    idsPreviosPaginaInicial: Set<String>,
    paginaInicialFresca: List<PharmProduct>
): List<PharmProduct> {
    val mapa = acumulada.associateBy { it.id }.toMutableMap()
    idsPreviosPaginaInicial.forEach { mapa.remove(it) }
    paginaInicialFresca.forEach { mapa[it.id] = it }
    return mapa.values.sortedBy { it.name.lowercase() }
}

/**
 * Qué hacer con una página de búsqueda que acaba de llegar del servidor.
 */
internal enum class DecisionPaginaBusqueda {
    /** La página pertenece a la búsqueda vigente: se fusiona con lo acumulado. */
    APLICAR,
    /** La página es vieja y nadie más maneja la carga: se tira y se apaga el pie "Cargando más…". */
    DESCARTAR_LIBERAR_CARGA,
    /** La página es vieja pero una búsqueda más nueva ya maneja la carga: se tira sin tocar nada. */
    DESCARTAR_SIN_TOCAR
}

/**
 * Resuelve si una página de búsqueda recién llegada se aplica o se descarta.
 *
 * Correlación contra respuestas tardías: si mientras viajaba la página la persona
 * escribió otra cosa (o cambió de sede), la página vieja se tira para no mezclar
 * resultados de dos búsquedas distintas. Solo se apaga el pie de carga cuando
 * ninguna búsqueda más nueva es dueña de él.
 *
 * @param reqIdCapturado Identificador de la búsqueda vigente cuando se pidió la página.
 * @param reqIdVigente Identificador de la búsqueda vigente al llegar la página.
 * @param textoCapturado Texto buscado cuando se pidió la página.
 * @param textoVigente Texto buscado al llegar la página.
 * @param sucursalCapturada Sede vigente cuando se pidió la página.
 * @param sucursalVigente Sede vigente al llegar la página.
 * @param enBusqueda true si la pantalla sigue en modo búsqueda.
 * @return La decisión a aplicar con la página llegada.
 */
internal fun resolverPaginaBusqueda(
    reqIdCapturado: Long,
    reqIdVigente: Long,
    textoCapturado: String,
    textoVigente: String,
    sucursalCapturada: String,
    sucursalVigente: String,
    enBusqueda: Boolean
): DecisionPaginaBusqueda {
    val vigente = enBusqueda &&
        reqIdCapturado == reqIdVigente &&
        textoCapturado.trim() == textoVigente.trim() &&
        sucursalCapturada == sucursalVigente
    if (vigente) return DecisionPaginaBusqueda.APLICAR
    if (reqIdCapturado != reqIdVigente) return DecisionPaginaBusqueda.DESCARTAR_SIN_TOCAR
    return DecisionPaginaBusqueda.DESCARTAR_LIBERAR_CARGA
}

/**
 * Dueña única de las escuchas en vivo de las páginas extra (2..N).
 *
 * Cada página que la persona va cargando conserva su conexión para que sus
 * fichas se actualicen al instante mientras sigue bajando: antes solo la última
 * página escuchaba y las intermedias se quedaban con el dato viejo.
 * Ninguna conexión queda huérfana: [cancelarTodas] las cierra juntas al
 * recargar la lista, cambiar de sede o salir de la pantalla.
 */
internal class EscuchasPaginasExtra {
    /** Una conexión por página cargada (el número de página es la clave). */
    private val porPagina = mutableMapOf<Int, Job>()

    /**
     * Deja escuchando la página indicada.
     *
     * Si esa página ya tenía una escucha (reintento tras un fallo), la anterior
     * se cierra: nunca quedan dos conexiones mirando la misma página.
     *
     * @param indicePagina Número de página cargada (2, 3, 4…).
     * @param nuevo Trabajo de la escucha nueva.
     */
    fun agregar(indicePagina: Int, nuevo: Job) {
        porPagina.remove(indicePagina)?.cancel()
        porPagina[indicePagina] = nuevo
    }

    /** Cierra todas las escuchas extra y las olvida (recarga, cambio de sede o salida). */
    fun cancelarTodas() {
        porPagina.values.forEach { it.cancel() }
        porPagina.clear()
    }

    /** Cuántas páginas extra están escuchando en este momento. */
    val activas: Int get() = porPagina.count { it.value.isActive }
}

/**
 * Resuelve qué fin de lista se muestra, según el modo vigente.
 *
 * Cada modo guarda su propio fin de lista (base y búsqueda no se pisan);
 * esta es la ÚNICA regla que elige cuál de los dos ve la persona.
 *
 * @param isEnBusqueda true si la pantalla está en modo búsqueda.
 * @param finListaBase Fin de lista guardado del modo base.
 * @param finListaBusqueda Fin de lista guardado del modo búsqueda.
 * @return El fin de lista del modo vigente.
 */
internal fun resolverFinDeListaVisible(
    isEnBusqueda: Boolean,
    finListaBase: Boolean,
    finListaBusqueda: Boolean
): Boolean = if (isEnBusqueda) finListaBusqueda else finListaBase

/**
 * Devuelve la lista con la ficha fresca en el lugar de la vieja, si estaba.
 *
 * Nunca inventa filas: si el producto no pertenece a esa lista (por ejemplo,
 * no está en la página cargada ni en los resultados de búsqueda), la lista
 * vuelve tal cual y no se gasta ni una emisión. Así la sincronización del
 * detalle no altera lo que la paginación ya decidió mostrar.
 *
 * @param fresca Ficha releída del servidor.
 * @return La misma lista si la ficha no estaba; si estaba, con la fresca.
 */
internal fun List<PharmProduct>.reemplazandoSiExiste(fresca: PharmProduct): List<PharmProduct> =
    if (none { it.id == fresca.id }) this else map { if (it.id == fresca.id) fresca else it }

/**
 * Ordena productos con la ÚNICA fuente del orden: columna + dirección.
 *
 * - PRODUCTO: por nombre (A-Z o Z-A).
 * - VENCE: los que tienen fecha primero (próximos o lejanos), los sin fecha al final.
 * - STOCK: por cantidad física, desempata por nombre.
 * - NONE/ESTADO: por fecha de creación (antiguos o recientes primero, según dirección).
 * ESTADO no tiene botón en el encabezado: si alguna vez llega, cae a fecha de creación.
 *
 * @param lista Productos a ordenar (no se modifica).
 * @param columna Columna que gobierna el orden.
 * @param direccion Dirección ascendente o descendente.
 * @return Nueva lista ordenada.
 */
internal fun ordenarProductosInventario(
    lista: List<PharmProduct>,
    columna: InventarioSortColumn,
    direccion: InventarioSortDirection
): List<PharmProduct> {
    val asc = direccion == InventarioSortDirection.ASC
    return when (columna) {
        InventarioSortColumn.VENCE -> {
            if (asc) {
                lista.sortedWith(
                    compareBy<PharmProduct> { if (it.expiryTimestamp > 0L) 0 else 1 }
                        .thenBy { if (it.expiryTimestamp > 0L) it.expiryTimestamp else Long.MAX_VALUE }
                        .thenBy { it.name.lowercase() }
                )
            } else {
                lista.sortedWith(
                    compareBy<PharmProduct> { if (it.expiryTimestamp > 0L) 0 else 1 }
                        .thenByDescending { it.expiryTimestamp }
                        .thenBy { it.name.lowercase() }
                )
            }
        }
        InventarioSortColumn.PRODUCTO -> {
            if (asc) lista.sortedBy { it.name.lowercase() }
            else lista.sortedByDescending { it.name.lowercase() }
        }
        InventarioSortColumn.STOCK -> {
            if (asc) lista.sortedWith(compareBy({ it.stockFisico }, { it.name.lowercase() }))
            else lista.sortedWith(compareByDescending<PharmProduct> { it.stockFisico }.thenBy { it.name.lowercase() })
        }
        InventarioSortColumn.NONE, InventarioSortColumn.ESTADO -> {
            if (asc) lista.sortedWith(compareBy({ it.createdAtTimestamp }, { it.name.lowercase() }))
            else lista.sortedWith(compareByDescending<PharmProduct> { it.createdAtTimestamp }.thenBy { it.name.lowercase() })
        }
    }
}

/**
 * Calcula el siguiente paso del orden al tocar una columna (ciclo ASC → DESC → fecha).
 *
 * Tocar la misma columna avanza el ciclo; tocar otra empieza en ascendente.
 * Es el ÚNICO camino que mueve la pareja (columna, dirección) desde el encabezado.
 *
 * @param columnaActual Columna vigente.
 * @param direccionActual Dirección vigente.
 * @param columnaTocada Columna que tocó la persona.
 * @return Pareja (columna, dirección) resultante.
 */
internal fun siguientePasoOrden(
    columnaActual: InventarioSortColumn,
    direccionActual: InventarioSortDirection,
    columnaTocada: InventarioSortColumn
): Pair<InventarioSortColumn, InventarioSortDirection> = when {
    columnaActual == columnaTocada && direccionActual == InventarioSortDirection.ASC ->
        columnaTocada to InventarioSortDirection.DESC
    columnaActual == columnaTocada && direccionActual == InventarioSortDirection.DESC ->
        InventarioSortColumn.NONE to InventarioSortDirection.ASC
    else -> columnaTocada to InventarioSortDirection.ASC
}

/**
 * Deriva la etiqueta de orden del panel desde la fuente única (columna, dirección).
 *
 * Cero espejo guardado: cuando el orden real no tiene opción exacta en el
 * desplegable (vencimiento, stock, nombre Z-A), devuelve null y el panel lo
 * dice ("Orden de la tabla") en vez de afirmar un orden falso.
 *
 * @param columna Columna vigente del orden real.
 * @param direccion Dirección vigente del orden real.
 * @return Opción exacta si existe; null si el orden viene de la tabla.
 */
internal fun derivarOpcionOrden(
    columna: InventarioSortColumn,
    direccion: InventarioSortDirection
): SortOption? =
    SortOption.entries.firstOrNull { it.column == columna && it.direction == direccion }

/**
 * Combina los resultados de una búsqueda en la lista visible (dueña única, R25).
 *
 * Mientras la búsqueda viaja al servidor (Cargando), conserva los resultados
 * locales instantáneos en vez de vaciar la lista: la persona sigue viendo
 * resultados con una ruedita chica, sin esqueletos que parpadean por cada tecla.
 * Con la respuesta del servidor (Exito), suma ambos por id único sin repetir.
 *
 * @param locales Coincidencias instantáneas en memoria para el texto vigente.
 * @param servidorFiltrado Respuesta del servidor ya filtrada por pestaña y filtros.
 * @param busquedaEstado Estado honesto vigente de la búsqueda.
 * @param columna Columna que gobierna el orden.
 * @param direccion Dirección ascendente o descendente.
 * @return Lista visible ordenada, nunca vaciada por estar en viaje.
 */
internal fun combinarResultadosBusqueda(
    locales: List<PharmProduct>,
    servidorFiltrado: List<PharmProduct>,
    busquedaEstado: InventarioBusquedaEstado,
    columna: InventarioSortColumn,
    direccion: InventarioSortDirection
): List<PharmProduct> {
    if (busquedaEstado is InventarioBusquedaEstado.Cargando) {
        return ordenarProductosInventario(locales, columna, direccion)
    }
    return ordenarProductosInventario((locales + servidorFiltrado).distinctBy { it.id }, columna, direccion)
}

/**
 * Dice si la pantalla puede pintar el estado "vacío".
 *
 * Una falla de carga jamás se pinta como lista vacía: si la carga falló, el
 * aviso con causa y reintento manda sobre el cartel de vacío.
 *
 * @param listaVacia true si no hay filas visibles.
 * @param cargandoInicial true si la carga inicial sigue en viaje.
 * @param busquedaCargando true si una búsqueda sigue en viaje.
 * @param hayErrorCarga true si la carga inicial falló.
 * @return true solo cuando el vacío es verdad (sin carga en viaje ni error).
 */
internal fun debeMostrarVacioInventario(
    listaVacia: Boolean,
    cargandoInicial: Boolean,
    busquedaCargando: Boolean,
    hayErrorCarga: Boolean
): Boolean = listaVacia && !cargandoInicial && !busquedaCargando && !hayErrorCarga

/**
 * Error que pinta el pie de la lista + de dónde vino para elegir el reintento.
 *
 * @param aviso Causa en palabras simples + siguiente paso (dueño: TraductorErroresHumanos).
 * @param esDeCargaInicial true si el reintento recarga todo; false si trae más.
 */
internal data class ErrorPieInventario(
    val aviso: TraductorErroresHumanos.AvisoHumano,
    val esDeCargaInicial: Boolean
)

/**
 * Resuelve qué error pinta el pie de la lista.
 *
 * El error de "cargar más" manda; el de carga inicial solo baja al pie cuando
 * ya hay lista en pantalla (con lista vacía la falla inicial se muestra a
 * pantalla completa, nunca escondida en el pie).
 *
 * @param errorCargarMas Falla al traer más productos, si la hubo.
 * @param errorCargaInicial Falla de la carga inicial, si la hubo.
 * @param listaVacia true si no hay filas visibles.
 * @return El error del pie con su origen, o null si el pie descansa.
 */
internal fun resolverErrorPie(
    errorCargarMas: TraductorErroresHumanos.AvisoHumano?,
    errorCargaInicial: TraductorErroresHumanos.AvisoHumano?,
    listaVacia: Boolean
): ErrorPieInventario? = when {
    errorCargarMas != null -> ErrorPieInventario(errorCargarMas, esDeCargaInicial = false)
    errorCargaInicial != null && !listaVacia -> ErrorPieInventario(errorCargaInicial, esDeCargaInicial = true)
    else -> null
}

/**
 * Qué pinta el pie de la lista (una sola dueña, R25).
 */
internal sealed interface PieInventario {
    /** Nada que decir: el pie descansa. */
    data object Oculto : PieInventario
    /** Se están trayendo más productos: pie "Cargando más…". */
    data object CargandoMas : PieInventario
    /** La búsqueda viaja con resultados en pantalla: ruedita chica "Buscando…". */
    data object Buscando : PieInventario
    /** Una carga falló: causa en palabras simples + botón Reintentar. */
    data class Error(val error: ErrorPieInventario) : PieInventario
}

/**
 * Resuelve qué pinta el pie de la lista.
 *
 * El error manda sobre todo; luego la búsqueda en curso con resultados en
 * pantalla; luego la carga de más productos; si no, el pie descansa.
 *
 * @param cargandoMas true si se están trayendo más productos.
 * @param buscandoConResultados true si una búsqueda viaja con lista en pantalla.
 * @param errorCargarMas Falla al traer más productos, si la hubo.
 * @param errorCargaInicial Falla de la carga inicial, si la hubo.
 * @param listaVacia true si no hay filas visibles.
 * @return Qué pinta el pie.
 */
internal fun resolverPie(
    cargandoMas: Boolean,
    buscandoConResultados: Boolean,
    errorCargarMas: TraductorErroresHumanos.AvisoHumano?,
    errorCargaInicial: TraductorErroresHumanos.AvisoHumano?,
    listaVacia: Boolean
): PieInventario {
    val error = resolverErrorPie(errorCargarMas, errorCargaInicial, listaVacia)
    return when {
        error != null -> PieInventario.Error(error)
        buscandoConResultados -> PieInventario.Buscando
        cargandoMas -> PieInventario.CargandoMas
        else -> PieInventario.Oculto
    }
}

/**
 * Ajusta la posición guardada de la lista al tamaño vigente.
 *
 * Al girar la tablet la posición sobrevive; si la lista encogió mientras
 * tanto, el índice se recorta para no pedir una fila que ya no existe.
 *
 * @param indiceGuardado Fila visible guardada antes del giro.
 * @param totalVisible Filas que tiene la lista ahora.
 * @return Índice seguro dentro de la lista vigente.
 */
internal fun resolverIndiceInicialLista(indiceGuardado: Int, totalVisible: Int): Int =
    if (totalVisible <= 0) 0 else indiceGuardado.coerceIn(0, totalVisible - 1)

/**
 * Resuelve con qué farmacia se leen y marcan las alertas vistas (dueña única, R1/R25).
 *
 * La farmacia llega SIEMPRE de la sesión oficial (clienteIdGarantizado): esta regla
 * jamás la sustituye por el id de la usuaria ni por otro identificador. Sin farmacia
 * activa devuelve null y quien llama no lee ni escribe vistos (la alerta queda
 * pendiente hasta que la sesión sea válida), en vez de mezclar sedes.
 *
 * @param farmaciaIdSesion Farmacia oficial vigente de la sesión.
 * @return La misma farmacia si es válida; null si está en blanco.
 */
internal fun resolverTenantAlertasVistas(farmaciaIdSesion: String): String? =
    if (farmaciaIdSesion.isBlank()) null else farmaciaIdSesion

/**
 * Dice si la sede vigente cambió de verdad respecto a la anterior.
 *
 * La primera sede que se ve (sin anterior) NO es un cambio: es la entrada
 * normal y no cierra nada ni reinicia nada. Un texto vacío tampoco es sede.
 *
 * @param sedeAnterior Sede que se veía, o null si es la primera vez.
 * @param sedeActual Sede vigente ahora.
 * @return true solo cuando hay que soltar todo y cargar la sede nueva.
 */
internal fun esCambioSede(sedeAnterior: String?, sedeActual: String): Boolean =
    sedeAnterior != null && sedeActual.isNotBlank() && sedeAnterior != sedeActual

/**
 * Decide sobre qué universo se resuelve la tabla de inventario.
 *
 * Sin pestaña, sin filtros y sin texto escrito manda la página cargada: abrir
 * la pantalla no pinta miles de filas y la paginación sigue viva. Con una
 * pestaña distinta de TODOS, con cualquier filtro del panel o con una búsqueda
 * escrita, manda la sede completa: la pestaña "Por reponer", la categoría
 * "Jarabes" y un texto contenido en la ubicación, el lote, la concentración o
 * la segunda palabra del nombre encuentran TODO lo que existe en la sede, no
 * solo lo que cayó en las primeras 50 fichas por orden alfabético.
 *
 * @param tab Pestaña vigente del inventario.
 * @param filtros Filtros activos del panel lateral.
 * @param hayBusqueda true si la persona escribió algo en el buscador principal.
 * @return true si la tabla debe leerse del universo completo de la sede.
 */
internal fun filtrarSobreTodaLaSede(
    tab: String,
    filtros: InventarioFilterState,
    hayBusqueda: Boolean = false
): Boolean =
    tab != "TODOS" || InventarioFilterLogic.hayFiltrosActivos(filtros) || hayBusqueda

/**
 * Fusiona la foto completa de la sede con la lista fresca en pantalla.
 *
 * La foto cubre toda la sede; lo fresco en pantalla pisa por id lo que cambió
 * tras la foto (ej: una venta que agota stock mientras se mira). Sin foto
 * (todavía en viaje o fallida), devuelve lo fresco tal cual: eso es parcial,
 * y quien lo pinta debe avisarlo (nunca pintarlo como final).
 *
 * @param fotoSede Foto completa de la sede, o null si aún no llega.
 * @param frescas Lista viva acumulada en pantalla.
 * @return Universo único de la sede (alertas, opciones del panel y tabla filtrada).
 */
internal fun fusionarUniversoAlertas(
    fotoSede: List<PharmProduct>?,
    frescas: List<PharmProduct>
): List<PharmProduct> {
    val base = fotoSede ?: return frescas
    if (base.isEmpty()) return frescas
    val frescasPorId = frescas.associateBy { it.id }
    val merged = LinkedHashMap<String, PharmProduct>(base.size + frescasPorId.size)
    base.forEach { merged[it.id] = frescasPorId[it.id] ?: it }
    frescasPorId.forEach { (id, f) -> merged.putIfAbsent(id, f) }
    return merged.values.toList()
}

/**
 * Decide quién sale de la foto cuando la primera página cambió.
 *
 * Salir del rango visible (limit 50) no es estar borrado: los productos que
 * ordenan después quedan fuera de la página pero siguen existiendo, y
 * purgarlos de la foto bajaba el costo y el conteo sin motivo. Solo sale
 * quien el servidor confirmó inexistente ([existenEnServidor] en falso);
 * cualquier otro caso (existe o sin dato) se queda en la foto.
 *
 * @param salieronDePagina Ids que la emisión anterior traía y la nueva no.
 * @param existenEnServidor Verdad del servidor por id (ausente = sin dato).
 * @return Ids confirmados como borrados, listos para salir de la foto.
 */
internal fun confirmadosParaSalirDeFoto(
    salieronDePagina: Set<String>,
    existenEnServidor: Map<String, Boolean>
): Set<String> =
    salieronDePagina.filter { existenEnServidor[it] == false }.toSet()

/**
 * Estado limpio al cambiar de sede (dueña única del reinicio, R25).
 *
 * La sede anterior no deja rastros en la pantalla: lista, búsqueda, orden,
 * métricas, foto y errores se sueltan. Los filtros y la pestaña viven en sus
 * propios flujos y los reinicia [InventarioViewModel.alCambiarSede] junto a
 * esta regla. La lista visible se vacía aquí mismo (R1: nada de la sede
 * anterior se pinta ni un instante); el cálculo derivado llega al mismo vacío
 * y no lo contradice.
 *
 * @param estado Estado vigente de la sede anterior.
 * @return Estado listo para pedir la sede nueva, sin nada viejo pintado.
 */
internal fun reiniciarEstadoPorSede(estado: InventarioUiState): InventarioUiState =
    estado.copy(
        isLoading = true,
        isLoadingMore = false,
        productsList = emptyList(),
        searchQuery = "",
        isEnBusqueda = false,
        busquedaEstado = InventarioBusquedaEstado.Idle,
        resultadosBusqueda = emptyList(),
        finListaBase = false,
        finListaBusqueda = false,
        totalProductsCount = 0,
        activeProductsCount = 0,
        totalInventoryValue = 0.0,
        outOfStockCount = 0,
        lowStockCount = 0,
        nearExpiryCount = 0,
        expiredCount = 0,
        expiredUnits = 0.0,
        expiredLoss = 0.0,
        illegibleDateCount = 0,
        totalPresentacionesCount = 0,
        metricasCompletas = false,
        errorMetricas = null,
        errorVistos = null,
        errorCargaInicial = null,
        errorCargarMas = null,
        sortColumn = InventarioSortColumn.PRODUCTO,
        sortDirection = InventarioSortDirection.ASC
    )

/**
 * Marca de "visto" exacta pendiente de escribir (producto + tipo + mensaje).
 */
internal data class VistoPendiente(
    val productId: String,
    val tipo: String,
    val mensaje: String,
    val subclave: String
)

/**
 * Qué repite el reintento de "vistos" del panel (una sola dueña, R25).
 */
internal sealed interface ReintentoVistos {
    /** Lo que falló fue leer: el reintento vuelve a leer los vistos. */
    data object RecargarVistos : ReintentoVistos
    /** Fallaron marcas: el reintento escribe exactamente esas marcas. */
    data class MarcarPendientes(val pendientes: List<VistoPendiente>) : ReintentoVistos
}

/**
 * Resuelve qué repite el reintento de "vistos".
 *
 * Con marcas pendientes, repite esas marcas exactas; sin pendientes, lo que
 * falló fue la lectura y el reintento vuelve a leer.
 *
 * @param pendientes Marcas que fallaron, o null si no hay ninguna.
 * @return Qué hace el botón Reintentar del panel.
 */
internal fun resolverReintentoVistos(pendientes: List<VistoPendiente>?): ReintentoVistos =
    if (pendientes.isNullOrEmpty()) ReintentoVistos.RecargarVistos
    else ReintentoVistos.MarcarPendientes(pendientes)
