package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.compartido.logica.BusquedaTokensHelper
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.base_datos.AlertPersistenceManager
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic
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
    private val calculator = InventoryMetricsCalculator()

    private val _readAlerts =
        MutableStateFlow<Map<String, AlertPersistenceManager.AlertReadRecord>>(emptyMap())

    private val _uiState = MutableStateFlow(
        InventarioUiState()
    )
    val uiState: StateFlow<InventarioUiState> = _uiState.asStateFlow()

    @Suppress("unused")
    val uiStateCompat: StateFlow<InventarioUIStateLegacy> get() = _uiStateCompat
    private val _uiStateCompat: StateFlow<InventarioUIStateLegacy> = _uiState.map { s ->
        InventarioUIStateLegacy(
            isLoading = s.isLoading,
            isNextPageLoading = s.isNextPageLoading,
            isLoadingMore = s.isLoadingMore,
            ultimoDoc = s.ultimoDoc,
            ultimoDocumento = s.ultimoDocumento,
            listaAcumulada = s.listaAcumulada,
            productsList = s.productsList,
            filteredProducts = s.filteredProducts,
            pagedProducts = s.pagedProducts,
            estadoCarga = s.estadoCarga,
            searchQuery = s.searchQuery,
            categories = s.categories,
            totalProductsCount = s.totalProductsCount,
            totalInventoryValue = s.totalInventoryValue,
            lowStockCount = s.lowStockCount,
            nearExpiryCount = s.nearExpiryCount,
            activeProductsCount = s.activeProductsCount,
            currentPage = s.currentPage,
            itemsPerPage = s.itemsPerPage,
            totalPages = s.totalPages,
            errorMessage = s.errorMessage,
            endOfListReached = s.endOfListReached,
            busquedaEstado = s.busquedaEstado,
            isEnBusqueda = s.isEnBusqueda,
            resultadosBusqueda = s.resultadosBusqueda,
            busquedaError = s.busquedaError
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InventarioUIStateLegacy())

    private val _filterState = MutableStateFlow(InventarioFilterState())
    val filterState: StateFlow<InventarioFilterState> = _filterState.asStateFlow()

    private val _estadoTab = MutableStateFlow("TODOS")
    val estadoTab: StateFlow<String> = _estadoTab.asStateFlow()

    // Cursor paginación silenciosa — último DocumentSnapshot para startAfter()
    private var ultimoDoc: DocumentSnapshot? = null
    private var finListaAlcanzado = false
    /** Solo la ÚLTIMA página viva puede mover el cursor: una actualización de la
     * página 1 jamás hace retroceder el punto de "cargar más" (cero re-lecturas
     * de páginas ya entregadas). */
    private var ultimaPaginaViva = 0
    private var jobPagina: Job? = null
    private val jobsPaginaExtra = mutableListOf<Job>()
    private var jobCargarMas: Job? = null
    private var debounceMasJob: Job? = null

    // Búsqueda server-side silenciosa — cursor y estado honesto
    private var cursorBusqueda: DocumentSnapshot? = null
    private var finBusqueda = false
    private var jobBusqueda: Job? = null
    private var textoBusquedaActual: String = ""
    private var busquedaRequestId: Long = 0L
    private var cargaSucursalGeneration: Long = 0L
    private var metricasJob: Job? = null
    private var conteoGlobalProductos: Int = 0
    private var conteoGlobalActivos: Int = 0

    // Filtrado base SIN búsqueda (búsqueda es 100% server, no depende de los 50 cargados)
    private fun aplicarTab(lista: List<PharmProduct>, tab: String): List<PharmProduct> {
        return when (tab) {
            "TODOS" -> lista
            "POR_REPONER" -> lista.filter { it.status == "Stock bajo" || it.status == "Agotado" || (it.minStock > 0 && (it.stockFisico <= it.minStock || it.stock <= it.minStock)) }
            "POR_VENCER" -> lista.filter {
                (it.stockFisico > 0.001 || it.stock > 0 || it.stockBloqueado > 0) && it.expiryDate != "—" && (
                    it.status == "Por vencer" || it.status == "Vencido" ||
                    (it.expiryTimestamp in 1L..com.app.administradorfarmadon.compartido.logica.HoraServidor.ahoraMs() + (it.diasAlertaVencimiento.toLong().coerceIn(15L, 365L) * 86_400_000L) && it.expiryDate.isNotBlank())
                )
            }
            "PAUSADOS", "PAUSADO" -> lista.filter { !it.activo }
            "ACTIVO" -> lista.filter { it.activo }
            else -> lista
        }
    }

    // Filtrado base SIN búsqueda (búsqueda es 100% server, no depende de los 50 cargados)
    // Debounce 300ms para filtros locales suaves, pero búsqueda tiene su propio debounce 300 server
    private val _filtradoBase = combine(
        _uiState.map { it.productsList }.distinctUntilChanged(),
        _filterState,
        _estadoTab,
        _uiState.map { it.selectedSortOption }.distinctUntilChanged()
    ) { products, filter, tab, sortOption ->
        val conFiltros = InventarioFilterLogic.applyFilters(products, filter)
        val base = aplicarTab(conFiltros, tab)
        when (sortOption) {
            SortOption.ALFABETICO_AZ -> base.sortedBy { it.name.lowercase() }
            SortOption.FECHA_ANTIGUOS -> base.sortedWith(
                compareBy(
                    { it.createdAtTimestamp },
                    { it.name.lowercase() })
            )
            else -> base.sortedWith(compareByDescending<PharmProduct> { it.createdAtTimestamp }.thenBy { it.name.lowercase() })
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Búsqueda Híbrida en Tiempo Real: combina filtrado local instantáneo (desde 1era letra: "c", "col", "cola") + servidor
    private val _filteredProducts = combine(
        _filtradoBase,
        _filterState,
        _estadoTab,
        _uiState.map { it.searchQuery }.distinctUntilChanged(),
        _uiState.map { it.busquedaEstado }.distinctUntilChanged(),
        _uiState.map { it.isEnBusqueda }.distinctUntilChanged(),
        _uiState.map { it.resultadosBusqueda }.distinctUntilChanged()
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

        val queryLimpia = searchQuery.trim().lowercase()
        if (enBusqueda && queryLimpia.isNotBlank()) {
            // 1. Filtrado instantáneo local en memoria (funciona desde la 1era letra "c", "col", "cola" con o sin tildes)
            val querySinAcentos = BusquedaTokensHelper.quitarAcentos(queryLimpia)
            val locales = base.filter { prod ->
                val nomNorm = BusquedaTokensHelper.quitarAcentos(prod.name.lowercase())
                val catNorm = BusquedaTokensHelper.quitarAcentos(prod.category.lowercase())
                val presNorm = BusquedaTokensHelper.quitarAcentos(prod.presentation.lowercase())
                val concNorm = BusquedaTokensHelper.quitarAcentos(prod.concentration.lowercase())
                val contNorm = BusquedaTokensHelper.quitarAcentos(prod.content.lowercase())
                nomNorm.contains(querySinAcentos) || prod.name.lowercase().contains(queryLimpia) ||
                prod.code.lowercase().contains(queryLimpia) ||
                catNorm.contains(querySinAcentos) ||
                presNorm.contains(querySinAcentos) ||
                concNorm.contains(querySinAcentos) ||
                contNorm.contains(querySinAcentos)
            }

            // 2. Resultados devueltos por la consulta al servidor Firestore, filtrados por la pestaña y filtros vigentes
            val servidor = if (busquedaEstado is InventarioBusquedaEstado.Exito) {
                val srvFiltrado = InventarioFilterLogic.applyFilters(resultadosBusqueda, filter)
                aplicarTab(srvFiltrado, tab)
            } else emptyList()

            // 3. Combinación por ID único para no repetir elementos
            val combinados = (locales + servidor).distinctBy { it.id }

            when (_uiState.value.selectedSortOption) {
                SortOption.ALFABETICO_AZ -> combinados.sortedBy { it.name.lowercase() }
                SortOption.FECHA_ANTIGUOS -> combinados.sortedWith(
                    compareBy({ it.createdAtTimestamp }, { it.name.lowercase() })
                )
                else -> combinados.sortedWith(compareByDescending<PharmProduct> { it.createdAtTimestamp }.thenBy { it.name.lowercase() })
            }
        } else {
            base
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredProducts: StateFlow<List<PharmProduct>> = _filteredProducts

    /**
     * Alertas con la verdad COMPLETA y FRESCA de la sede (R1/R8).
     * Base: foto completa (cubre las 1.000+ fichas, no solo páginas visibles).
     * Frescura: la lista viva acumulada pisa por id lo que cambió tras la foto
     * (ej: una venta que agota stock mientras miras la pantalla).
     * Solo lectura y cálculo por id: jamás duplica, pisa ni escribe datos.
     */
    private val _productosTodaLaSede = MutableStateFlow<List<PharmProduct>?>(null)

    val estaCargandoAlertasGlobales: StateFlow<Boolean> = _productosTodaLaSede.map { it == null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val alertas: StateFlow<List<InventarioAlertasLogic.AlertaProducto>> =
        combine(_productosTodaLaSede, _uiState) { todaLaSede, ui ->
            val base = todaLaSede ?: emptyList()
            val frescasPorId = ui.productsList.associateBy { it.id }
            val universo: List<PharmProduct> = if (base.isEmpty()) {
                ui.productsList
            } else {
                val merged = LinkedHashMap<String, PharmProduct>(base.size + frescasPorId.size)
                base.forEach { merged[it.id] = frescasPorId[it.id] ?: it }
                frescasPorId.forEach { (id, f) -> merged.putIfAbsent(id, f) }
                merged.values.toList()
            }
            InventarioAlertasLogic.calcularAlertas(
                universo,
                SessionManager.monedaSimbolo.ifBlank { "S/" }
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Lee TODA la sede una vez para las alertas y métricas en un solo viaje atómico.
     */
    fun cargarAlertasTodaLaSede() {
        refrescarMetricasYAlertas()
    }

    val unreadAlertsCount: StateFlow<Int> = combine(alertas, _readAlerts) { a, r ->
        a.count { al ->
            val key = AlertPersistenceManager.readKey(al.productId, al.tipo.name, al.subclave)
            r[key] == null
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val unreadAlertIds: StateFlow<Set<String>> = combine(alertas, _readAlerts) { a, r ->
        a.filter { al ->
            val key = AlertPersistenceManager.readKey(al.productId, al.tipo.name, al.subclave)
            r[key] == null
        }.map { AlertPersistenceManager.readKey(it.productId, it.tipo.name, it.subclave) }.toSet()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val readInfoMap: StateFlow<Map<String, String>> = _readAlerts.map { m ->
        m.mapValues { (_, rec) -> formatReadTimestamp(rec.timestamp) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    init {
        SessionManager.init(application)
        viewModelScope.launch {
            cargarPaginaInicial()
            loadReadAlerts()
            cargarAlertasTodaLaSede()
            observarBusquedaServerSide()
        }
        // Sincroniza pagedProducts y filteredProducts con la lista visible calculada en tiempo real
        _filteredProducts.onEach { visible ->
            _uiState.update { current ->
                if (current.pagedProducts == visible && current.filteredProducts == visible) {
                    current
                } else {
                    current.copy(
                        pagedProducts = visible,
                        filteredProducts = visible,
                        totalProductsCount = if (current.isEnBusqueda) {
                            visible.size
                        } else if (conteoGlobalProductos > 0 && _estadoTab.value == "TODOS" && !_filterState.value.hayFiltrosActivos) {
                            conteoGlobalProductos
                        } else {
                            visible.size
                        }
                    )
                }
            }
        }.launchIn(viewModelScope)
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
                textoBusquedaActual = query
                jobBusqueda?.cancel()
                if (query.isEmpty()) {
                    // Salir de búsqueda: estados honestos Idle, volver a lista base infinita
                    _uiState.update {
                        it.copy(
                            isEnBusqueda = false,
                            endOfListReached = finListaAlcanzado,
                            busquedaEstado = InventarioBusquedaEstado.Idle,
                            resultadosBusqueda = emptyList(),
                            busquedaError = null,
                            isLoading = false,
                            isLoadingMore = false,
                            isNextPageLoading = false,
                            estadoCarga = if (it.productsList.isEmpty()) InventarioCargaEstado.Vacio else InventarioCargaEstado.Listo,
                            errorMessage = null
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
                busquedaError = null,
                isLoading = true,
                isLoadingMore = false,
                isNextPageLoading = false,
                errorMessage = null,
                estadoCarga = InventarioCargaEstado.Cargando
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
                                    busquedaEstado = InventarioBusquedaEstado.Error("Sesión no válida"),
                                    busquedaError = "Sesión no válida",
                                    isLoading = false,
                                    estadoCarga = InventarioCargaEstado.Error("Sesión no válida"),
                                    errorMessage = "Sesión no válida"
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
                        val coincidenciasLocales = _uiState.value.productsList.filter { prod ->
                            prod.name.lowercase().contains(queryLimpia) ||
                            prod.code.lowercase().contains(queryLimpia) ||
                            prod.category.lowercase().contains(queryLimpia) ||
                            prod.presentation.lowercase().contains(queryLimpia) ||
                            prod.concentration.lowercase().contains(queryLimpia) ||
                            prod.content.lowercase().contains(queryLimpia)
                        }

                        val resultadosFinales = (resultadosServer + coincidenciasLocales).distinctBy { it.id }

                        if (resultadosFinales.isEmpty()) {
                            // Estado honesto BusquedaVacia solo si NI en servidor NI en memoria hay coincidencias
                            _uiState.update {
                                it.copy(
                                    busquedaEstado = InventarioBusquedaEstado.BusquedaVacia,
                                    resultadosBusqueda = emptyList(),
                                    pagedProducts = emptyList(),
                                    filteredProducts = emptyList(),
                                    totalProductsCount = 0,
                                    isLoading = false,
                                    isLoadingMore = false,
                                    isNextPageLoading = false,
                                    estadoCarga = InventarioCargaEstado.Vacio,
                                    errorMessage = null
                                )
                            }
                        } else {
                            // Éxito: actualiza resultados
                            _uiState.update {
                                it.copy(
                                    busquedaEstado = InventarioBusquedaEstado.Exito(resultadosFinales),
                                    resultadosBusqueda = resultadosFinales,
                                    pagedProducts = resultadosFinales,
                                    filteredProducts = resultadosFinales,
                                    totalProductsCount = resultadosFinales.size,
                                    isLoading = false,
                                    isLoadingMore = false,
                                    isNextPageLoading = false,
                                    estadoCarga = InventarioCargaEstado.Listo,
                                    endOfListReached = finBusqueda,
                                    errorMessage = null
                                )
                            }
                        }
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        Log.e("InventarioViewModel", "Error búsqueda server-side: ${e.message}", e)
                        val msg = when {
                            e.message?.contains("offline", ignoreCase = true) == true -> "Sin conexión. Verifica tu internet."
                            e.message?.contains("UNAVAILABLE", ignoreCase = true) == true -> "Sin conexión con inventario. Verifica internet."
                            e.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true -> "No tienes permiso para buscar en este inventario."
                            else -> e.message ?: "Error buscando inventario"
                        }
                        _uiState.update {
                            it.copy(
                                busquedaEstado = InventarioBusquedaEstado.Error(msg),
                                busquedaError = msg,
                                isLoading = false,
                                isLoadingMore = false,
                                isNextPageLoading = false,
                                estadoCarga = InventarioCargaEstado.Error(msg),
                                errorMessage = msg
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

    private fun actualizarMetricasDesdeProductos(productos: List<PharmProduct>) {
        val total = productos.size
        val activos = calculator.calculateActiveProductsCount(productos)
        val valorTotal = calculator.calculateTotalValue(productos)
        val stockBajo = calculator.calculateLowStockCount(productos)
        val porVencer = calculator.calculateNearExpiryCount(productos)
        conteoGlobalProductos = total
        conteoGlobalActivos = activos
        _uiState.update { current ->
            current.copy(
                totalProductsCount = total,
                activeProductsCount = activos,
                totalInventoryValue = valorTotal,
                lowStockCount = stockBajo,
                nearExpiryCount = porVencer,
                metricasCompletas = true,
                metricasError = null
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
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return
        metricasJob?.cancel()
        metricasJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val productos = repository.leerTodosLosProductos(farmaciaId, sucursalId)
                _productosTodaLaSede.value = productos
                actualizarMetricasDesdeProductos(productos)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("InventarioViewModel", "No se pudieron calcular las métricas completas del inventario: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        metricasCompletas = false,
                        metricasError = e.localizedMessage ?: e.message ?: "No se pudieron calcular las métricas."
                    )
                }
            }
        }
    }

    // ── Paginación silenciosa: primera página (limit 50) ──
    fun cargarPaginaInicial() {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    estadoCarga = InventarioCargaEstado.Error("Sesión no iniciada"),
                    errorMessage = "Sesión no iniciada"
                )
            }
            return
        }
        val currentGen = ++cargaSucursalGeneration
        val sucursalEsperada = sucursalId
        finListaAlcanzado = false
        ultimoDoc = null
        ultimaPaginaViva = 0
        jobsPaginaExtra.forEach { it.cancel() }
        jobsPaginaExtra.clear()
        jobCargarMas?.cancel()
        jobCargarMas = null
        _uiState.update {
            it.copy(
                isLoading = true,
                isLoadingMore = false,
                isNextPageLoading = false,
                endOfListReached = false,
                errorMessage = null,
                estadoCarga = InventarioCargaEstado.Cargando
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
                val msg = when {
                    e.message?.contains("offline", ignoreCase = true) == true -> "Sin conexión. Verifica tu internet."
                    e.message?.contains("UNAVAILABLE", ignoreCase = true) == true -> "Servidor no disponible temporalmente. Verifica tu internet."
                    e.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true -> "No tienes permiso para acceder a este inventario."
                    else -> e.localizedMessage ?: e.message ?: "Error al cargar inventario"
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        isNextPageLoading = false,
                        estadoCarga = InventarioCargaEstado.Error(msg),
                        errorMessage = msg
                    )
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
            delay(300)
            ejecutarCargarMas()
        }
    }

    private fun cargarMasBusqueda() {
        if (_uiState.value.isLoading || _uiState.value.isLoadingMore || finBusqueda) return
        if (textoBusquedaActual.isBlank() || cursorBusqueda == null) return
        debounceMasJob?.cancel()
        debounceMasJob = viewModelScope.launch {
            delay(300)
            _uiState.update { it.copy(isLoadingMore = true, isNextPageLoading = true) }
            try {
                val farmaciaId = SessionManager.clienteIdGarantizado
                val sucursalId = SessionManager.sucursalIdEfectiva
                val pagina = repository.buscarInventarioPaginado(
                    farmaciaId = farmaciaId,
                    sucursalId = sucursalId,
                    texto = textoBusquedaActual,
                    limit = 50,
                    startAfterDoc = cursorBusqueda
                )
                cursorBusqueda = pagina.ultimoDocumento
                finBusqueda = pagina.esUltimaPagina
                val actuales = _uiState.value.resultadosBusqueda
                val mapa = actuales.associateBy { it.id }.toMutableMap()
                pagina.productos.forEach { mapa[it.id] = it }
                val acumulados = mapa.values.sortedBy { it.name.lowercase() }
                val estado: InventarioBusquedaEstado =
                    if (acumulados.isEmpty()) InventarioBusquedaEstado.BusquedaVacia else InventarioBusquedaEstado.Exito(
                        acumulados
                    )
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        isNextPageLoading = false,
                        endOfListReached = finBusqueda,
                        resultadosBusqueda = acumulados,
                        pagedProducts = acumulados,
                        filteredProducts = acumulados,
                        totalProductsCount = acumulados.size,
                        busquedaEstado = estado,
                        estadoCarga = if (acumulados.isEmpty()) InventarioCargaEstado.Vacio else InventarioCargaEstado.Listo
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("InventarioViewModel", "Error paginando búsqueda: ${e.message}", e)
                val msg = e.message ?: "Error cargando más resultados"
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        isNextPageLoading = false,
                        busquedaEstado = InventarioBusquedaEstado.Error(msg),
                        busquedaError = msg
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
        _uiState.update { it.copy(isLoadingMore = true, isNextPageLoading = true) }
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
                val msg = when {
                    e.message?.contains("offline", ignoreCase = true) == true -> "Sin conexión para cargar más productos."
                    e.message?.contains("UNAVAILABLE", ignoreCase = true) == true -> "Servidor no disponible al cargar más productos."
                    else -> e.localizedMessage ?: e.message ?: "Error al cargar más productos"
                }
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        isNextPageLoading = false,
                        estadoCarga = InventarioCargaEstado.Error(msg)
                    )
                }
            }.flowOn(Dispatchers.Default).launchIn(viewModelScope)
        jobsPaginaExtra.add(nuevoJob)
        jobCargarMas = nuevoJob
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
        // Solo la ÚLTIMA página viva mueve el cursor y decide el fin de lista;
        // las emisiones de páginas antiguas solo refrescan su propio contenido.
        if (indicePagina >= ultimaPaginaViva) {
            ultimoDoc = pagina.ultimoDocumento
            finListaAlcanzado = pagina.esUltimaPagina
        }
        val actual = _uiState.value.productsList
        val combinada = if (esInicial) {
            pagina.productos
        } else {
            val mapa = actual.associateBy { it.id }.toMutableMap()
            pagina.productos.forEach { mapa[it.id] = it }
            mapa.values.sortedBy { it.name.lowercase() }
        }
        val estado: InventarioCargaEstado = when {
            combinada.isEmpty() -> InventarioCargaEstado.Vacio
            else -> InventarioCargaEstado.Listo
        }
        val cats = listOf("Todos") + combinada.flatMap {
            it.categories + it.category.split(",").map { c -> c.trim() }
        }.distinct().filter { it.isNotBlank() }.sorted()
        val catsWithCounts =
            combinada.flatMap { it.categories + it.category.split(",").map { c -> c.trim() } }
                .filter { it.isNotBlank() }.groupBy { it }.map { Pair(it.key, it.value.size) }
                .sortedByDescending { it.second }
        _uiState.update {
            it.copy(
                isLoading = false, isLoadingMore = false, isNextPageLoading = false,
                endOfListReached = finListaAlcanzado, lastLoadedKey = ultimoDoc?.id,
                ultimoDoc = ultimoDoc, ultimoDocumento = ultimoDoc,
                productsList = combinada, listaAcumulada = combinada,
                categories = cats, categoriesWithCounts = catsWithCounts,
                totalProductsCount = if (it.isEnBusqueda) it.totalProductsCount else maxOf(conteoGlobalProductos, combinada.size),
                totalInventoryValue = if (it.metricasCompletas) it.totalInventoryValue else calculator.calculateTotalValue(combinada),
                lowStockCount = if (it.metricasCompletas) it.lowStockCount else calculator.calculateLowStockCount(combinada),
                nearExpiryCount = if (it.metricasCompletas) it.nearExpiryCount else calculator.calculateNearExpiryCount(combinada),
                activeProductsCount = if (it.isEnBusqueda) it.activeProductsCount else maxOf(conteoGlobalActivos, calculator.calculateActiveProductsCount(combinada)),
                estadoCarga = if (it.isEnBusqueda) it.estadoCarga else estado,
                errorMessage = null, isRealtimeConnected = true
            )
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun seleccionarEstadoTab(tab: String) {
        _estadoTab.value = tab
    }

    fun toggleCategoryFilter(category: String) {
        if (category == "Todos") {
            _filterState.update { it.copy(categorias = emptySet()) }; _uiState.update {
                it.copy(
                    selectedCategories = emptySet()
                )
            }; return
        }
        _filterState.update { it.copy(categorias = setOf(category)) }
        _uiState.update { it.copy(selectedCategories = setOf(category)) }
    }

    fun toggleEstadoStockFilter(estado: String) {
        _filterState.update { c -> c.copy(estadoStock = if (c.estadoStock.contains(estado)) c.estadoStock - estado else c.estadoStock + estado) }
    }

    fun toggleStockBajoMetric() {
        _filterState.update { c ->
            val s =
                c.estadoStock.contains("Stock bajo"); c.copy(estadoStock = if (s) c.estadoStock - "Stock bajo" else c.estadoStock + "Stock bajo")
        }
    }

    fun togglePorVencerMetric() {
        _filterState.update { c ->
            val s =
                c.estadoStock.contains("Por vencer") || c.estadoStock.contains("Vencido"); c.copy(
            estadoStock = if (s) c.estadoStock - "Por vencer" - "Vencido" else c.estadoStock + "Por vencer" + "Vencido"
        )
        }
    }

    fun clearMetricFilters() {
        _filterState.update { it.copy(estadoStock = it.estadoStock - "Stock bajo" - "Por vencer" - "Vencido") }
    }

    fun toggleClasificacionFilter(c: String) {
        _filterState.update { it.copy(clasificacion = if (it.clasificacion.contains(c)) it.clasificacion - c else it.clasificacion + c) }
    }

    fun toggleUseCaseFilter(useCase: String) {
        _filterState.update { it.copy(clasificacion = if (it.clasificacion.contains(useCase)) it.clasificacion - useCase else it.clasificacion + useCase) }
        _uiState.update { it.copy(selectedUseCases = if (it.selectedUseCases.contains(useCase)) it.selectedUseCases - useCase else it.selectedUseCases + useCase) }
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
                selectedCategories = emptySet(),
                selectedUseCases = emptySet(),
                selectedSortOption = SortOption.ALFABETICO_AZ,
                sortColumn = SortOption.ALFABETICO_AZ.column,
                sortDirection = SortOption.ALFABETICO_AZ.direction
            )
        }
    }

    fun getUbicaciones(): List<String> =
        InventarioFilterLogic.getUbicaciones(_uiState.value.productsList)

    fun getCategorias(): List<String> =
        InventarioFilterLogic.getCategorias(_uiState.value.productsList)

    fun getPrecioMax(): Float = InventarioFilterLogic.getPrecioMax(_uiState.value.productsList)

    fun toggleSort(column: InventarioSortColumn) {
        _uiState.update { c ->
            val (nc, nd) = when {
                c.sortColumn == column && c.sortDirection == InventarioSortDirection.ASC -> column to InventarioSortDirection.DESC
                c.sortColumn == column && c.sortDirection == InventarioSortDirection.DESC -> InventarioSortColumn.NONE to InventarioSortDirection.ASC
                else -> column to InventarioSortDirection.ASC
            }
            val opt = SortOption.entries.firstOrNull { it.column == nc && it.direction == nd }
            c.copy(
                sortColumn = nc,
                sortDirection = nd,
                selectedSortOption = opt ?: c.selectedSortOption
            )
        }
    }

    fun onSortOptionSelected(option: SortOption) {
        _uiState.update {
            it.copy(
                selectedSortOption = option,
                sortColumn = option.column,
                sortDirection = option.direction
            )
        }
    }

    fun onPageChanged(page: Int) {
        _uiState.update { it.copy(currentPage = page) }
    }

    fun onItemsPerPageChanged(count: Int) {
        _uiState.update { c ->
            val tp = kotlin.math.ceil(c.totalProductsCount.toDouble() / count).toInt()
                .coerceAtLeast(1); c.copy(itemsPerPage = count, totalPages = tp, currentPage = 1)
        }
    }

    fun markAlertsAsRead() {
        val cur = alertas.value
        val read = _readAlerts.value
        if (cur.isEmpty()) return
        // R1: sin farmacia activa NO se escribe con otro identificador; la alerta
        // simplemente queda pendiente hasta que la sesión sea válida.
        val tenant = SessionManager.clienteIdGarantizado
        if (tenant.isBlank()) {
            Log.w("InventarioVM", "Sin farmacia activa: alertas no marcadas como vistas.")
            return
        }
        viewModelScope.launch {
            var ch = false
            cur.forEach { al ->
                val key = AlertPersistenceManager.readKey(al.productId, al.tipo.name, al.subclave)
                val r = read[key]
                if (r == null || r.lastMessage != al.mensaje) {
                    try {
                        AlertPersistenceManager.markAsRead(tenant, al.productId, al.tipo.name, al.mensaje, al.subclave)
                        ch = true
                    } catch (e: Exception) {
                        Log.e("InventarioVM", "No se pudo marcar vista la alerta ${al.productId}: ${e.message}", e)
                    }
                }
            }
            if (ch) loadReadAlerts()
        }
    }

    /**
     * Marca UNA alerta exacta (producto + tipo + detalle + mensaje).
     * Antes re-buscaba por producto+tipo y marcaba la primera: con dos
     * presentaciones del mismo producto, la segunda jamás quedaba vista.
     */
    fun markAsRead(productId: String, tipo: String, mensaje: String, sub: String = "") {
        val key = AlertPersistenceManager.readKey(productId, tipo, sub)
        val rec = _readAlerts.value[key]
        val tenant = SessionManager.clienteIdGarantizado
        if (tenant.isBlank()) {
            Log.w("InventarioVM", "Sin farmacia activa: alerta no marcada como vista.")
            return
        }
        if (rec == null || rec.lastMessage != mensaje) {
            viewModelScope.launch {
                try {
                    AlertPersistenceManager.markAsRead(tenant, productId, tipo, mensaje, sub)
                } catch (e: Exception) {
                    Log.e("InventarioVM", "No se pudo marcar vista la alerta $productId: ${e.message}", e)
                }
                loadReadAlerts()

            }
        }
    }

    fun refrescarAlertasLeidas() {
        viewModelScope.launch { loadReadAlerts() }
        // Contrato de frescura: al volver a primer plano también se repite la
        // foto completa de la sede (alertas de stock/vencimiento con verdad total).
        cargarAlertasTodaLaSede()
    }

    private suspend fun loadReadAlerts() {
        try {
            _readAlerts.value = AlertPersistenceManager.getReadAlerts(
                SessionManager.clienteIdGarantizado.ifBlank { SessionManager.idCajera }
            )
        } catch (e: Exception) {
            android.util.Log.e("InventarioVM", "No se pudo leer alertas vistas: ${e.message}", e)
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


    override fun onCleared() {
        super.onCleared()
        jobsPaginaExtra.forEach { it.cancel() }
        jobsPaginaExtra.clear()
        jobPagina?.cancel()
        jobCargarMas?.cancel()
        jobBusqueda?.cancel()
        debounceMasJob?.cancel()
    }

    fun resetAndReload() {
        cargarPaginaInicial()
    }

    fun refreshInventory() {
        cargarPaginaInicial()
    }
}
