package com.app.administradorfarmadon.ventas.recetas.logica

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.ventas.recetas.datos.LibroRecetasRepository
import com.app.administradorfarmadon.ventas.recetas.modelo.FiltroCustodiaReceta
import com.app.administradorfarmadon.ventas.recetas.modelo.RegistroRecetaMedica
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class LibroRecetasUiState(
    val ano: Int = Calendar.getInstance().get(Calendar.YEAR),
    val mes: Int = Calendar.getInstance().get(Calendar.MONTH), // 0-based
    val todosLosRegistros: List<RegistroRecetaMedica> = emptyList(),
    val cargando: Boolean = false,
    val busqueda: String = "",
    val filtroCustodia: FiltroCustodiaReceta = FiltroCustodiaReceta.TODAS,
    val recetaSeleccionada: RegistroRecetaMedica? = null,
    val mensajeAviso: String? = null
) {
    val mesClave: String
        get() = String.format(Locale.US, "%04d-%02d", ano, mes + 1)

    val mesNombreFormateado: String
        get() {
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, ano)
                set(Calendar.MONTH, mes)
                set(Calendar.DAY_OF_MONTH, 1)
            }
            val nombreMes = SimpleDateFormat("MMMM", Locale.forLanguageTag("es-ES")).format(cal.time)
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
            return "$nombreMes $ano"
        }

    val esMesActual: Boolean
        get() {
            val hoy = Calendar.getInstance()
            return hoy.get(Calendar.YEAR) == ano && hoy.get(Calendar.MONTH) == mes
        }

    val totalMes: Int get() = todosLosRegistros.size
    val totalRetenidas: Int get() = todosLosRegistros.count { it.esRetenida }
    val totalALaVista: Int get() = todosLosRegistros.count { !it.esRetenida }

    val registrosFiltrados: List<RegistroRecetaMedica>
        get() {
            val q = busqueda.trim().lowercase(Locale.US)
            return todosLosRegistros.filter { r ->
                // Filtro de custodia
                val cumpleCustodia = when (filtroCustodia) {
                    FiltroCustodiaReceta.TODAS -> true
                    FiltroCustodiaReceta.RETENIDAS -> r.esRetenida
                    FiltroCustodiaReceta.A_LA_VISTA -> !r.esRetenida
                }
                if (!cumpleCustodia) return@filter false

                // Filtro de búsqueda
                if (q.isBlank()) return@filter true
                r.pacienteNombre.lowercase(Locale.US).contains(q) ||
                r.pacienteDocumento.lowercase(Locale.US).contains(q) ||
                r.medicoNombre.lowercase(Locale.US).contains(q) ||
                r.medicoColegiatura.lowercase(Locale.US).contains(q) ||
                r.numeroReceta.lowercase(Locale.US).contains(q) ||
                r.productoNombre.lowercase(Locale.US).contains(q) ||
                r.numeroVenta.lowercase(Locale.US).contains(q) ||
                r.lotesTexto.lowercase(Locale.US).contains(q)
            }
        }
}

class LibroRecetasViewModel(
    private val repository: LibroRecetasRepository = LibroRecetasRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibroRecetasUiState())
    val uiState: StateFlow<LibroRecetasUiState> = _uiState.asStateFlow()

    private var escuchaJob: Job? = null

    /** Farmacia+sede+mes que la escucha vigente está observando. */
    private var contextoEscucha: String = ""

    init {
        // Sin permiso para ver el Libro ni siquiera se abre la escucha:
        // los datos de pacientes no entran a memoria de esta pantalla.
        if (PuertaLibroRecetas.puedeVerSesion()) {
            iniciarEscuchaMesActual()
            // Al cambiar de sesión/sede, el Libro anterior no queda visible:
            // se cancela y se vuelve a escuchar en el contexto nuevo (R1).
            viewModelScope.launch {
                SessionManager.sessionEpoch.collect {
                    val nuevo = contextoActual()
                    if (contextoEscucha.isNotBlank() && nuevo != contextoEscucha) {
                        iniciarEscuchaMesActual()
                    }
                }
            }
        }
    }

    private fun contextoActual(): String =
        "${SessionManager.farmaciaId}|${SessionManager.sucursalId}|${_uiState.value.mesClave}"

    private fun iniciarEscuchaMesActual() {
        val clave = _uiState.value.mesClave
        escuchaJob?.cancel()
        if (!PuertaLibroRecetas.puedeVerSesion()) {
            contextoEscucha = ""
            _uiState.update {
                it.copy(cargando = false, todosLosRegistros = emptyList(), recetaSeleccionada = null)
            }
            return
        }
        contextoEscucha = contextoActual()
        _uiState.update { it.copy(cargando = true) }

        escuchaJob = viewModelScope.launch {
            repository.observarRecetasDelMes(clave).collect { lista ->
                _uiState.update {
                    it.copy(
                        todosLosRegistros = lista,
                        cargando = false
                    )
                }
            }
        }
    }

    fun irAMesAnterior() {
        _uiState.update { actual ->
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, actual.ano)
                set(Calendar.MONTH, actual.mes)
                add(Calendar.MONTH, -1)
            }
            actual.copy(
                ano = cal.get(Calendar.YEAR),
                mes = cal.get(Calendar.MONTH)
            )
        }
        iniciarEscuchaMesActual()
    }

    fun irAMesSiguiente() {
        _uiState.update { actual ->
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, actual.ano)
                set(Calendar.MONTH, actual.mes)
                add(Calendar.MONTH, 1)
            }
            actual.copy(
                ano = cal.get(Calendar.YEAR),
                mes = cal.get(Calendar.MONTH)
            )
        }
        iniciarEscuchaMesActual()
    }

    fun irAHoy() {
        val hoy = Calendar.getInstance()
        _uiState.update {
            it.copy(
                ano = hoy.get(Calendar.YEAR),
                mes = hoy.get(Calendar.MONTH)
            )
        }
        iniciarEscuchaMesActual()
    }

    fun setBusqueda(texto: String) {
        _uiState.update { it.copy(busqueda = texto) }
    }

    fun setFiltroCustodia(filtro: FiltroCustodiaReceta) {
        _uiState.update { it.copy(filtroCustodia = filtro) }
    }

    fun seleccionarRecetaParaDetalle(receta: RegistroRecetaMedica?) {
        if (receta != null && !PuertaLibroRecetas.puedeVerSesion()) return
        _uiState.update { it.copy(recetaSeleccionada = receta) }
    }

    fun limpiarMensajeAviso() {
        _uiState.update { it.copy(mensajeAviso = null) }
    }

    fun exportarAExcel(context: Context, onExito: (File) -> Unit = {}) {
        if (!PuertaLibroRecetas.puedeVerSesion()) {
            _uiState.update {
                it.copy(mensajeAviso = "Tu usuario no tiene permiso para ver el Libro de Recetas.")
            }
            return
        }
        val estado = _uiState.value
        val itemsAExportar = estado.registrosFiltrados
        if (itemsAExportar.isEmpty()) {
            _uiState.update { it.copy(mensajeAviso = "No hay recetas para exportar en este período o filtro.") }
            return
        }

        val resultado = ExportadorLibroRecetas.exportarAExcel(
            context = context,
            mesNombre = estado.mesNombreFormateado,
            registros = itemsAExportar
        )

        resultado.fold(
            onSuccess = { archivo ->
                ExportadorLibroRecetas.compartirArchivo(
                    context = context,
                    archivo = archivo,
                    titulo = "Libro de Recetas · ${estado.mesNombreFormateado}"
                )
                onExito(archivo)
            },
            onFailure = { error ->
                _uiState.update { it.copy(mensajeAviso = "Error exportando archivo: ${error.message}") }
            }
        )
    }
}
