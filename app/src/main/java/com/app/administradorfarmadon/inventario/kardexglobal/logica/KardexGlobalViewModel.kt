package com.app.administradorfarmadon.inventario.kardexglobal.logica

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.kardexglobal.datos.KardexGlobalRepository
import com.app.administradorfarmadon.inventario.kardexglobal.modelo.CategoriaKardex
import com.app.administradorfarmadon.inventario.kardexglobal.modelo.MovimientoKardexGlobal
import com.app.administradorfarmadon.inventario.kardexglobal.modelo.RangoFechaKardex
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

data class KardexGlobalUiState(
    val movimientosCargados: List<MovimientoKardexGlobal> = emptyList(),
    val movimientosVisibles: List<MovimientoKardexGlobal> = emptyList(),
    val busqueda: String = "",
    val categoria: CategoriaKardex = CategoriaKardex.TODOS,
    val rangoFecha: RangoFechaKardex = RangoFechaKardex.SIETE_DIAS,
    val cargando: Boolean = false,
    val cargandoMas: Boolean = false,
    val exportando: Boolean = false,
    val hayMas: Boolean = false,
    val error: String? = null,
    val mensajeExito: String? = null
)

/**
 * ViewModel del Kardex global de la sucursal y exportación CSV/Excel (R34).
 */
class KardexGlobalViewModel(
    private val repo: KardexGlobalRepository = KardexGlobalRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(KardexGlobalUiState())
    val uiState: StateFlow<KardexGlobalUiState> = _uiState.asStateFlow()

    private var cursorActual: DocumentSnapshot? = null
    private var ultimaFarmaciaId: String = ""
    private var ultimaSucursalId: String = ""
    private var ultimosProductosPorId: Map<String, PharmProduct> = emptyMap()

    fun cargarInicial(
        farmaciaId: String,
        sucursalId: String,
        productosSede: List<PharmProduct>,
        rango: RangoFechaKardex = _uiState.value.rangoFecha
    ) {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return
        ultimaFarmaciaId = farmaciaId
        ultimaSucursalId = sucursalId
        ultimosProductosPorId = productosSede.associateBy { it.id }
        cursorActual = null

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    rangoFecha = rango,
                    cargando = true,
                    error = null,
                    mensajeExito = null
                )
            }
            try {
                val desdeMs = calcularDesdeMs(rango)
                val pagina = repo.obtenerPagina(
                    farmaciaId = farmaciaId,
                    sucursalId = sucursalId,
                    desdeMs = desdeMs,
                    cursor = null,
                    limite = 80L,
                    productosPorId = ultimosProductosPorId
                )
                cursorActual = pagina.ultimoDocumento
                _uiState.update { estado ->
                    val filtrados = filtrarLista(pagina.movimientos, estado.busqueda, estado.categoria)
                    estado.copy(
                        movimientosCargados = pagina.movimientos,
                        movimientosVisibles = filtrados,
                        cargando = false,
                        hayMas = pagina.hayMas
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        cargando = false,
                        error = TraductorErroresHumanos.traducir(e, "cargar el Kardex global").causa
                    )
                }
            }
        }
    }

    fun cargarMas() {
        val estado = _uiState.value
        if (estado.cargando || estado.cargandoMas || !estado.hayMas) return
        if (ultimaFarmaciaId.isBlank() || ultimaSucursalId.isBlank()) return

        viewModelScope.launch {
            _uiState.update { it.copy(cargandoMas = true, error = null) }
            try {
                val desdeMs = calcularDesdeMs(_uiState.value.rangoFecha)
                val pagina = repo.obtenerPagina(
                    farmaciaId = ultimaFarmaciaId,
                    sucursalId = ultimaSucursalId,
                    desdeMs = desdeMs,
                    cursor = cursorActual,
                    limite = 80L,
                    productosPorId = ultimosProductosPorId
                )
                cursorActual = pagina.ultimoDocumento
                _uiState.update { actual ->
                    val combinados = (actual.movimientosCargados + pagina.movimientos).distinctBy { it.id }
                    val filtrados = filtrarLista(combinados, actual.busqueda, actual.categoria)
                    actual.copy(
                        movimientosCargados = combinados,
                        movimientosVisibles = filtrados,
                        cargandoMas = false,
                        hayMas = pagina.hayMas
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        cargandoMas = false,
                        error = TraductorErroresHumanos.traducir(e, "cargar más movimientos").causa
                    )
                }
            }
        }
    }

    fun seleccionarRango(
        rango: RangoFechaKardex,
        farmaciaId: String,
        sucursalId: String,
        productosSede: List<PharmProduct>
    ) {
        cargarInicial(farmaciaId, sucursalId, productosSede, rango)
    }

    fun seleccionarCategoria(categoria: CategoriaKardex) {
        _uiState.update { actual ->
            actual.copy(
                categoria = categoria,
                movimientosVisibles = filtrarLista(actual.movimientosCargados, actual.busqueda, categoria)
            )
        }
    }

    fun onBusquedaChange(texto: String) {
        _uiState.update { actual ->
            actual.copy(
                busqueda = texto,
                movimientosVisibles = filtrarLista(actual.movimientosCargados, texto, actual.categoria)
            )
        }
    }

    fun exportarKardex(context: Context, sucursalNombre: String) {
        val estadoActual = _uiState.value
        if (estadoActual.movimientosVisibles.isEmpty()) {
            _uiState.update { it.copy(error = "No hay movimientos en pantalla para exportar.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(exportando = true, error = null, mensajeExito = null) }
            try {
                // Si hay un rango de fechas acotado y quedaron más páginas sin cargar,
                // se descargan progresivamente hasta un tope sano (2,500) para que el Excel sea completo.
                val acumulado = estadoActual.movimientosCargados.toMutableList()
                var cursorExp = cursorActual
                var hayMasExp = estadoActual.hayMas
                val desdeMs = calcularDesdeMs(estadoActual.rangoFecha)
                val topeExportacion = 2500

                if (hayMasExp &&
                    ultimaFarmaciaId.isNotBlank() &&
                    ultimaSucursalId.isNotBlank()
                ) {
                    while (hayMasExp && acumulado.size < topeExportacion) {
                        val pagina = repo.obtenerPagina(
                            farmaciaId = ultimaFarmaciaId,
                            sucursalId = ultimaSucursalId,
                            desdeMs = desdeMs,
                            cursor = cursorExp,
                            limite = 250L,
                            productosPorId = ultimosProductosPorId
                        )
                        acumulado.addAll(pagina.movimientos)
                        cursorExp = pagina.ultimoDocumento
                        hayMasExp = pagina.hayMas
                    }
                }

                val listaExportar = filtrarLista(
                    acumulado.distinctBy { it.id },
                    estadoActual.busqueda,
                    estadoActual.categoria
                )
                val res = withContext(Dispatchers.IO) {
                    ExportadorInventarioCsv.exportarKardexCsv(context, sucursalNombre, listaExportar)
                }
                res.fold(
                    onSuccess = { archivo ->
                        ExportadorInventarioCsv.compartirArchivo(context, archivo, "Exportar Kardex a Excel")
                        val notaTope = if (hayMasExp && acumulado.size >= topeExportacion) {
                            " (tope de $topeExportacion alcanzado)"
                        } else ""
                        _uiState.update {
                            it.copy(
                                exportando = false,
                                mensajeExito = "Archivo listo con ${listaExportar.size} movimientos$notaTope (${archivo.name})."
                            )
                        }
                    },
                    onFailure = { e ->
                        _uiState.update {
                            it.copy(
                                exportando = false,
                                error = TraductorErroresHumanos.traducir(e, "exportar el Kardex").causa
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        exportando = false,
                        error = TraductorErroresHumanos.traducir(e, "exportar el Kardex").causa
                    )
                }
            }
        }
    }

    fun exportarInventario(context: Context, sucursalNombre: String, productosSede: List<PharmProduct>) {
        if (productosSede.isEmpty()) {
            _uiState.update { it.copy(error = "No hay productos en la sucursal para exportar.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(exportando = true, error = null, mensajeExito = null) }
            val res = withContext(Dispatchers.IO) {
                ExportadorInventarioCsv.exportarInventarioCsv(context, sucursalNombre, productosSede)
            }
            res.fold(
                onSuccess = { archivo ->
                    ExportadorInventarioCsv.compartirArchivo(context, archivo, "Exportar Inventario a Excel")
                    _uiState.update {
                        it.copy(
                            exportando = false,
                            mensajeExito = "Inventario exportado con ${productosSede.size} productos (${archivo.name})."
                        )
                    }
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(
                            exportando = false,
                            error = TraductorErroresHumanos.traducir(e, "exportar el inventario").causa
                        )
                    }
                }
            )
        }
    }

    fun limpiarMensajes() {
        _uiState.update { it.copy(error = null, mensajeExito = null) }
    }

    private fun filtrarLista(
        origen: List<MovimientoKardexGlobal>,
        busqueda: String,
        categoria: CategoriaKardex
    ): List<MovimientoKardexGlobal> {
        val q = busqueda.trim().lowercase(Locale.getDefault())
        return origen.filter { mov ->
            val cumpleCategoria = categoria == CategoriaKardex.TODOS || mov.categoria == categoria
            val cumpleBusqueda = q.isBlank() ||
                mov.productoNombre.lowercase(Locale.getDefault()).contains(q) ||
                mov.codigoProducto.lowercase(Locale.getDefault()).contains(q) ||
                mov.loteNumero.lowercase(Locale.getDefault()).contains(q) ||
                mov.referencia.lowercase(Locale.getDefault()).contains(q) ||
                mov.motivo.lowercase(Locale.getDefault()).contains(q) ||
                mov.usuarioNombre.lowercase(Locale.getDefault()).contains(q)
            cumpleCategoria && cumpleBusqueda
        }
    }

    private fun calcularDesdeMs(rango: RangoFechaKardex): Long? {
        val dias = rango.diasAtras ?: return null
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (dias > 0) {
                add(Calendar.DAY_OF_YEAR, -dias)
            }
        }
        return cal.timeInMillis
    }
}
