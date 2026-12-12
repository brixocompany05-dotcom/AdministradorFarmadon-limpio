package com.app.administradorfarmadon.inventario.importarcatalogo.logica

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.inventario.importarcatalogo.datos.ImportarCatalogoRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Pasos del asistente de importación. */
enum class PasoImportacion {
    ORIGEN,
    PREVIEW,
    RESUMEN,
    IMPORTANDO,
    RESULTADO
}

/**
 * Estado único de la pantalla de importación.
 *
 * @param paso Paso visible.
 * @param cargando Lectura en curso (sedes o vista previa).
 * @param importando Escritura en curso.
 * @param error Causa real de un fallo de preparación.
 * @param sedes Sedes hermanas disponibles.
 * @param sedeSeleccionada Sede de origen elegida.
 * @param preview Comparación contra la sede destino.
 * @param seleccionados IDs de productos nuevos que la persona eligió traer.
 * @param progreso Avance real de la escritura.
 * @param resultado Resultado final.
 * @param deteniendo true si la persona pidió detener al terminar el producto actual.
 */
data class ImportarCatalogoUiState(
    val paso: PasoImportacion = PasoImportacion.ORIGEN,
    val cargando: Boolean = false,
    val importando: Boolean = false,
    val error: String? = null,
    val sedes: List<SedeCatalogoResumen> = emptyList(),
    val sedeSeleccionada: SedeCatalogoResumen? = null,
    val preview: PreviewImportacion? = null,
    val seleccionados: Set<String> = emptySet(),
    val progreso: ProgresoImportacion? = null,
    val resultado: ResultadoImportacion? = null,
    val deteniendo: Boolean = false
)

/**
 * Coordina la lectura, la vista previa y la escritura de la importación.
 *
 * Solo el dueño o un administrador pueden ejecutarla. La sede destino es
 * siempre la sede activa de la sesión: no se importa a una sede que la persona
 * no está operando.
 */
class ImportarCatalogoViewModel(
    private val repositorio: ImportarCatalogoRepository = ImportarCatalogoRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(ImportarCatalogoUiState())
    val uiState: StateFlow<ImportarCatalogoUiState> = _uiState.asStateFlow()

    /** Bandera cooperativa: la importación se detiene al terminar el producto actual. */
    @Volatile
    private var detenerSolicitado = false

    /** ¿La sesión puede ejecutar una importación de catálogo? */
    val puedeImportar: Boolean
        get() = PuertaDueno.puedeOperarDinero(SessionManager.rol) &&
            SessionManager.clienteIdGarantizado.isNotBlank()

    /** Reinicia el asistente al abrirlo y vuelve a leer las sedes. */
    fun reiniciar() {
        detenerSolicitado = false
        _uiState.value = ImportarCatalogoUiState()
        cargarSedes()
    }

    /** Lee las sedes hermanas con su conteo real. */
    fun cargarSedes() {
        if (!puedeImportar) {
            _uiState.value = _uiState.value.copy(
                cargando = false,
                error = "Solo el dueño o un administrador pueden traer el catálogo de otra sede."
            )
            return
        }
        val clienteId = SessionManager.clienteIdGarantizado
        val sedeActual = SessionManager.sucursalIdEfectiva
        if (clienteId.isBlank() || sedeActual.isBlank()) {
            _uiState.value = _uiState.value.copy(
                cargando = false,
                error = "No pudimos identificar la farmacia o la sede actual."
            )
            return
        }
        _uiState.value = _uiState.value.copy(cargando = true, error = null)
        viewModelScope.launch {
            try {
                val sedes = repositorio.listarSedesOrigen(clienteId, sedeActual)
                _uiState.value = _uiState.value.copy(
                    cargando = false,
                    sedes = sedes,
                    error = null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    cargando = false,
                    error = "No pudimos leer las sedes: ${e.message ?: "revisa la conexión"}"
                )
            }
        }
    }

    /**
     * Elige la sede de origen y prepara la comparación contra la sede actual.
     *
     * @param sede Sede tocada en la lista.
     */
    fun seleccionarSede(sede: SedeCatalogoResumen) {
        _uiState.value = _uiState.value.copy(
            sedeSeleccionada = sede,
            preview = null,
            error = null
        )
    }

    /** Lee el catálogo de origen y calcula nuevos, existentes y conflictos. */
    fun previsualizar() {
        val sede = _uiState.value.sedeSeleccionada ?: return
        val clienteId = SessionManager.clienteIdGarantizado
        val sedeDestino = SessionManager.sucursalIdEfectiva
        if (clienteId.isBlank() || sedeDestino.isBlank()) {
            _uiState.value = _uiState.value.copy(
                error = "No pudimos identificar la farmacia o la sede destino."
            )
            return
        }
        _uiState.value = _uiState.value.copy(
            paso = PasoImportacion.PREVIEW,
            cargando = true,
            preview = null,
            seleccionados = emptySet(),
            error = null
        )
        viewModelScope.launch {
            try {
                val preview = repositorio.previsualizar(
                    clienteId = clienteId,
                    sedeOrigenId = sede.id,
                    sedeDestinoId = sedeDestino
                )
                _uiState.value = _uiState.value.copy(
                    cargando = false,
                    paso = PasoImportacion.PREVIEW,
                    preview = preview,
                    seleccionados = preview.items.map { it.origenId }.toSet(),
                    error = null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    cargando = false,
                    paso = PasoImportacion.PREVIEW,
                    error = "No pudimos preparar la vista previa: ${e.message ?: "revisa la conexión"}"
                )
            }
        }
    }

    /**
     * Va al resumen de confirmación con la selección hecha.
     *
     * No escribe nada: solo deja la persona revisar antes de traer.
     * Sin selección no avanza.
     */
    fun irAConfirmar() {
        if (_uiState.value.preview == null || _uiState.value.seleccionados.isEmpty()) return
        _uiState.value = _uiState.value.copy(paso = PasoImportacion.RESUMEN)
    }

    /** Vuelve a la lista manteniendo la selección. */
    fun volverAPreview() {
        if (_uiState.value.preview == null) return
        _uiState.value = _uiState.value.copy(paso = PasoImportacion.PREVIEW)
    }

    /** Vuelve a elegir sede sin perder la sesión. */
    fun volverAOrigen() {
        detenerSolicitado = false
        _uiState.value = _uiState.value.copy(
            paso = PasoImportacion.ORIGEN,
            preview = null,
            seleccionados = emptySet(),
            progreso = null,
            resultado = null,
            error = null,
            deteniendo = false
        )
    }

    /**
     * Marca o desmarca un producto de la lista.
     *
     * @param origenId Documento del producto en la sede de origen.
     */
    fun alternarSeleccion(origenId: String) {
        val actuales = _uiState.value.seleccionados
        _uiState.value = _uiState.value.copy(
            seleccionados = if (origenId in actuales) actuales - origenId else actuales + origenId
        )
    }

    /** Selecciona todos los productos nuevos de la vista previa. */
    fun seleccionarTodos() {
        val ids = _uiState.value.preview?.items?.map { it.origenId }?.toSet().orEmpty()
        _uiState.value = _uiState.value.copy(seleccionados = ids)
    }

    /** Quita toda la selección. */
    fun limpiarSeleccion() {
        _uiState.value = _uiState.value.copy(seleccionados = emptySet())
    }

    /**
     * Agrega a la selección los productos visibles después de buscar o filtrar.
     *
     * @param ids Productos que la persona está viendo.
     */
    fun seleccionarVisibles(ids: Set<String>) {
        _uiState.value = _uiState.value.copy(
            seleccionados = _uiState.value.seleccionados + ids
        )
    }

    /**
     * Pide una parada segura: se termina el producto en curso y no se empieza
     * el siguiente. Nunca corta una transacción a mitad de camino.
     */
    fun detenerImportacion() {
        if (!_uiState.value.importando) return
        detenerSolicitado = true
        _uiState.value = _uiState.value.copy(deteniendo = true)
    }

    /** Ejecuta la importación de los productos seleccionados. */
    fun importar() {
        val preview = _uiState.value.preview ?: return
        val seleccionados = _uiState.value.seleccionados
            .intersect(preview.items.map { it.origenId }.toSet())
        if (_uiState.value.importando || seleccionados.isEmpty()) return
        val clienteId = SessionManager.clienteIdGarantizado
        val sedeDestino = SessionManager.sucursalIdEfectiva
        val sedeDestinoNombre = SessionManager.sucursalNombre.ifBlank { "esta sede" }
        if (clienteId.isBlank() || sedeDestino.isBlank()) {
            _uiState.value = _uiState.value.copy(
                error = "No pudimos identificar la farmacia o la sede destino."
            )
            return
        }
        detenerSolicitado = false
        _uiState.value = _uiState.value.copy(
            paso = PasoImportacion.IMPORTANDO,
            importando = true,
            error = null,
            deteniendo = false,
            progreso = ProgresoImportacion(
                hechos = 0,
                total = seleccionados.size,
                creados = 0,
                omitidos = 0,
                fallidos = 0
            )
        )
        viewModelScope.launch {
            try {
                val resultado = repositorio.importar(
                    clienteId = clienteId,
                    sedeOrigenId = preview.sedeOrigenId,
                    sedeOrigenNombre = preview.sedeOrigenNombre,
                    sedeDestinoId = sedeDestino,
                    sedeDestinoNombre = sedeDestinoNombre,
                    idsSeleccionados = seleccionados,
                    debeDetener = { detenerSolicitado },
                    onProgreso = { progreso ->
                        _uiState.value = _uiState.value.copy(progreso = progreso)
                    }
                )
                _uiState.value = _uiState.value.copy(
                    paso = PasoImportacion.RESULTADO,
                    importando = false,
                    deteniendo = false,
                    resultado = resultado
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    paso = PasoImportacion.RESULTADO,
                    importando = false,
                    deteniendo = false,
                    resultado = ResultadoImportacion(
                        total = seleccionados.size,
                        creados = 0,
                        omitidos = 0,
                        fallidos = seleccionados.size,
                        detallesFallos = listOf(
                            e.message ?: "No se pudo completar la importación."
                        )
                    )
                )
            }
        }
    }

    /** Limpia el error visible sin tocar el resto del estado. */
    fun limpiarError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
