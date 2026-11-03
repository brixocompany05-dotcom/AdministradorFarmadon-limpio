package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import androidx.compose.runtime.Immutable
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos

/**
 * Estado inmutable de la pantalla de inventario con paginación silenciosa.
 *
 * Reglas:
 * - [isLoading] gobierna la carga inicial; vacía + sin carga = vacío.
 * - La UI nunca ve "50" ni el cursor; solo ve lista infinita y pie "Cargando más...".
 * - Lista acumulada [productsList] crece lote a lote (limit 50 interno en Repository).
 * - El cursor vive solo en el ViewModel (startAfter), jamás en el estado.
 * - [isLoadingMore] = true mientras se trae la siguiente página (debounce 300ms en ViewModel).
 * - Búsqueda con debounce 300ms se aplica dentro del ViewModel sobre [searchQuery].
 * - Cada dato tiene UNA dueña: sin listas, banderas ni errores duplicados (R25).
 * - La lista visible vive en el flujo derivado del ViewModel (listaVisible):
 *   cero copia sincronizada a mano en el estado (R25).
 * - El fin de lista se guarda SEPARADO por modo ([finListaBase], [finListaBusqueda]);
 *   [endOfListReached] se deriva del modo vigente (cero espejo guardado).
 * - El orden efectivo tiene UNA sola fuente: ([sortColumn], [sortDirection]).
 *   El panel deriva su etiqueta desde esa pareja con [derivarOpcionOrden]:
 *   cero espejo guardado (un espejo manual afirma un orden falso).
 * - [metricasCompletas] en falso = lo que se ve es parcial o va en viaje:
 *   la cinta muestra "…" y el panel de alertas avisa que actualiza.
 * - [errorMetricas] y [errorVistos] llevan causa + siguiente paso con reintento;
 *   una falla jamás queda solo en el registro ni se pinta como "…" eterno.
 */
/**
 * Estados honestos para búsqueda server-side -> 100% en ViewModel.
 * Nunca filtra local; Repo hace whereGreaterThanOrEqualTo...limit(50).
 * Idle / Cargando / BusquedaVacia / Exito / Error (una sola variante por caso).
 * El estado NO guarda listas: los resultados viven solo en
 * [InventarioUiState.resultadosBusqueda] (dueña única, R25).
 */
sealed interface InventarioBusquedaEstado {
    data object Idle : InventarioBusquedaEstado
    data object Cargando : InventarioBusquedaEstado
    data object BusquedaVacia : InventarioBusquedaEstado
    data class Error(val aviso: TraductorErroresHumanos.AvisoHumano) : InventarioBusquedaEstado
    /** La búsqueda trajo resultados (viven en resultadosBusqueda, única dueña). */
    data object Exito : InventarioBusquedaEstado
}

@Immutable
data class InventarioUiState(
    // Carga inicial: la lista vacía + sin carga = vacío (fuente única).
    val isLoading: Boolean = true,
    // Lista acumulada silenciosa -> crece con cada página de 50, UI ve infinita
    val productsList: List<PharmProduct> = emptyList(),
    // Flag silencioso de carga incremental -> dispara pie "Cargando más..."
    val isLoadingMore: Boolean = false,
    // Búsqueda con debounce 300ms (gestionado en ViewModel, reflejado aquí)
    val searchQuery: String = "",
    // Fin de lista del modo base (dueña: paginación silenciosa).
    val finListaBase: Boolean = false,
    // Fin de lista del modo búsqueda (dueña: paginación de búsqueda).
    val finListaBusqueda: Boolean = false,
    // Métricas de la foto completa de la sede
    val totalProductsCount: Int = 0,
    val totalInventoryValue: Double = 0.0,
    val outOfStockCount: Int = 0,
    val lowStockCount: Int = 0,
    // Contador de la pestaña "Por reponer": su regla incluye la autonomía por
    // demanda real (se agota en pocos días aunque esté sobre el mínimo fijo).
    val porReponerCount: Int = 0,
    val nearExpiryCount: Int = 0,
    val expiredCount: Int = 0,
    val expiredUnits: Double = 0.0,
    val expiredLoss: Double = 0.0,
    val illegibleDateCount: Int = 0,
    val totalPresentacionesCount: Int = 0,
    val isFilterPanelOpen: Boolean = false,
    // Orden efectivo (FUENTE ÚNICA): columna + dirección gobiernan el orden real.
    // El panel deriva su etiqueta con derivarOpcionOrden: nada guardado que mienta.
    val sortColumn: InventarioSortColumn = InventarioSortColumn.PRODUCTO,
    val sortDirection: InventarioSortDirection = InventarioSortDirection.ASC,
    val activeProductsCount: Int = 0,
    val metricasCompletas: Boolean = false,
    // Falla de la foto completa de la sede (métricas + alertas): causa y reintento.
    val errorMetricas: TraductorErroresHumanos.AvisoHumano? = null,
    // Falla al leer o marcar alertas vistas: causa y reintento en el panel.
    val errorVistos: TraductorErroresHumanos.AvisoHumano? = null,
    // Búsqueda server-side silenciosa -> estados honestos 300ms debounce
    val busquedaEstado: InventarioBusquedaEstado = InventarioBusquedaEstado.Idle,
    val isEnBusqueda: Boolean = false,
    // Resultados crudos del servidor (dueña única del dato de búsqueda; la lista
    // visible con pestaña/filtros/orden vive en el flujo derivado listaVisible).
    val resultadosBusqueda: List<PharmProduct> = emptyList(),
    // Falla de la carga inicial: manda un aviso con causa y reintento, nunca vacío.
    val errorCargaInicial: TraductorErroresHumanos.AvisoHumano? = null,
    // Falla al traer más productos: se muestra en el pie con su reintento.
    val errorCargarMas: TraductorErroresHumanos.AvisoHumano? = null
) {
    /**
     * Fin de lista visible, derivado del modo vigente (cero espejo guardado).
     *
     * Dueña única [resolverFinDeListaVisible]: base y búsqueda guardan su
     * propio fin y esta regla elige el vigente. Imposible que discrepen.
     */
    val endOfListReached: Boolean
        get() = resolverFinDeListaVisible(isEnBusqueda, finListaBase, finListaBusqueda)
}

/**
 * Opciones del panel de filtros con verdad de toda la sede.
 *
 * Nacen del universo foto+fresco (dueña única [fusionarUniversoAlertas]), no
 * de la página parcial: una ubicación, categoría o proveedor existe aunque sus
 * productos aún no estén cargados en la lista.
 *
 * @param ubicaciones Ubicaciones reales para el desplegable.
 * @param categorias Categorías reales para el filtro por categoría.
 * @param proveedores Proveedores reales de fichas y lotes.
 * @param completas true cuando la foto completa ya llegó; false si son parciales.
 */
data class OpcionesFiltrosInventario(
    val ubicaciones: List<String> = emptyList(),
    val categorias: List<String> = emptyList(),
    val proveedores: List<ProveedorFiltroInventario> = emptyList(),
    val completas: Boolean = false
)
