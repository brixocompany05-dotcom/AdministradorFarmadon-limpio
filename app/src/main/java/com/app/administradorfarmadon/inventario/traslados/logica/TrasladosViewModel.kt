package com.app.administradorfarmadon.inventario.traslados.logica

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.traslados.datos.TrasladosRepository
import com.app.administradorfarmadon.inventario.traslados.modelo.EstadoTraslado
import com.app.administradorfarmadon.inventario.traslados.modelo.ItemTraslado
import com.app.administradorfarmadon.inventario.traslados.modelo.TrasladoSucursal
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import java.util.UUID

enum class TabTraslados {
    ENVIAR,
    POR_RECIBIR,
    HISTORIAL
}

/**
 * Lote disponible de un producto en la sede origen para elegir en un traslado.
 */
data class LoteDisponibleTraslado(
    val numero: String,
    val vencimiento: String,
    val disponible: Double,
    val costoUnitario: Double
)

/**
 * Ítem en preparación dentro de la hoja de traslado.
 */
data class LineaBorradorTraslado(
    val producto: PharmProduct,
    val lotesDisponibles: List<LoteDisponibleTraslado>,
    val loteSeleccionado: LoteDisponibleTraslado,
    val cantidad: Double
)

data class TrasladosUiState(
    val tab: TabTraslados = TabTrasladoDefault,
    val sucursalDestinoId: String = "",
    val sucursalDestinoNombre: String = "",
    val busquedaProducto: String = "",
    val borrador: List<LineaBorradorTraslado> = emptyList(),
    val nota: String = "",
    val traslados: List<TrasladoSucursal> = emptyList(),
    val cargandoLista: Boolean = true,
    val enviando: Boolean = false,
    val recibiendoId: String? = null,
    val anulandoId: String? = null,
    val errorMensaje: String? = null,
    val avisoExito: String? = null
) {
    /** Total de líneas en preparación (derivado puro, UDF). */
    val totalLineas: Int get() = borrador.size

    /** Total de unidades físicas en preparación (derivado puro, UDF). */
    val totalUnidades: Double get() = borrador.sumOf { it.cantidad }
}

private val TabTrasladoDefault = TabTraslados.ENVIAR

/**
 * ViewModel para gestionar traslados de mercadería entre sucursales (R1, R9, R25).
 */
class TrasladosViewModel(
    private val repo: TrasladosRepository = TrasladosRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(TrasladosUiState())
    val uiState: StateFlow<TrasladosUiState> = _uiState.asStateFlow()

    private val mutexOperacion = Mutex()
    private var observacionJob: Job? = null
    private var avisoExitoJob: Job? = null
    private var farmaciaActual: String = ""
    private var sucursalActual: String = ""

    init {
        // La lista pertenece a UNA sede: al cambiar, la escucha de la
        // anterior se apaga (iniciarObservacion cancela la previa) y nace
        // la de la nueva con la lista en blanco mientras carga.
        viewModelScope.launch {
            var ultimaSucursal: String? = null
            SessionManager.sucursalFlow.collect { sucursal ->
                val efectiva = sucursal.ifBlank { SessionManager.sucursalIdEfectiva }
                if (ultimaSucursal == null) {
                    ultimaSucursal = efectiva
                    return@collect
                }
                if (efectiva != ultimaSucursal) {
                    ultimaSucursal = efectiva
                    val fid = SessionManager.clienteIdGarantizado
                    if (fid.isNotBlank() && efectiva.isNotBlank()) {
                        _uiState.update { it.copy(traslados = emptyList(), cargandoLista = true) }
                        iniciarObservacion(fid, efectiva)
                    }
                }
            }
        }
    }
    private var trasladoIdIdempotente: String = UUID.randomUUID().toString()

    fun iniciarObservacion(farmaciaId: String, sucursalId: String) {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return
        if (farmaciaId == farmaciaActual && sucursalId == sucursalActual && observacionJob?.isActive == true) {
            return
        }
        farmaciaActual = farmaciaId
        sucursalActual = sucursalId
        observacionJob?.cancel()
        _uiState.update { it.copy(cargandoLista = true) }
        observacionJob = viewModelScope.launch {
            repo.observarTrasladosSucursal(farmaciaId, sucursalId)
                .catch { err ->
                    _uiState.update {
                        it.copy(
                            cargandoLista = false,
                            errorMensaje = TraductorErroresHumanos.traducir(err, "cargar traslados").causa
                        )
                    }
                }
                .collect { lista ->
                    _uiState.update { it.copy(traslados = lista, cargandoLista = false) }
                }
        }
    }

    fun seleccionarTab(tab: TabTraslados) {
        _uiState.update { it.copy(tab = tab, errorMensaje = null, avisoExito = null) }
    }

    fun seleccionarDestino(sucursalId: String, sucursalNombre: String) {
        _uiState.update {
            it.copy(
                sucursalDestinoId = sucursalId,
                sucursalDestinoNombre = sucursalNombre,
                errorMensaje = null
            )
        }
    }

    fun onBusquedaChange(texto: String) {
        _uiState.update { it.copy(busquedaProducto = texto) }
    }

    fun onNotaChange(texto: String) {
        _uiState.update { it.copy(nota = texto.take(160)) }
    }

    fun agregarProducto(producto: PharmProduct) {
        val lotesConStock = producto.lotes.filter { it.cantidad > 0.0001 }
        val lotesOrdenados = TrasladosReglas.lotesTransferibles(producto)
        if (lotesOrdenados.isEmpty()) {
            val soloRetirados = lotesConStock.isNotEmpty() && lotesConStock.all { it.retiroLoteActivo }
            val mensaje = if (soloRetirados) {
                "${producto.name} solo tiene stock en lotes con retiro sanitario activo."
            } else {
                "${producto.name} no tiene stock disponible en lotes."
            }
            _uiState.update { it.copy(errorMensaje = mensaje) }
            return
        }

        _uiState.update { estado ->
            val lista = estado.borrador.toMutableList()
            val lotesYaUsados = lista.filter { it.producto.id == producto.id }.map { it.loteSeleccionado.numero }.toSet()
            val siguienteLote = lotesOrdenados.firstOrNull { it.numero !in lotesYaUsados } ?: lotesOrdenados.first()
            val idxExistente = lista.indexOfFirst {
                it.producto.id == producto.id && it.loteSeleccionado.numero == siguienteLote.numero
            }
            if (idxExistente >= 0) {
                val actual = lista[idxExistente]
                val nuevaCant = (actual.cantidad + 1.0).coerceAtMost(actual.loteSeleccionado.disponible)
                lista[idxExistente] = actual.copy(cantidad = nuevaCant)
            } else {
                lista.add(
                    LineaBorradorTraslado(
                        producto = producto,
                        lotesDisponibles = lotesOrdenados,
                        loteSeleccionado = siguienteLote,
                        cantidad = 1.0.coerceAtMost(siguienteLote.disponible)
                    )
                )
            }
            estado.copy(borrador = lista, errorMensaje = null, avisoExito = null)
        }
    }

    /** Agrega una línea adicional para otro lote del mismo producto que aún no esté en el envío. */
    fun agregarOtroLote(indiceLinea: Int) {
        _uiState.update { estado ->
            val lista = estado.borrador.toMutableList()
            val lineaBase = lista.getOrNull(indiceLinea) ?: return@update estado
            val usados = lista.filter { it.producto.id == lineaBase.producto.id }
                .map { it.loteSeleccionado.numero }.toSet()
            val libre = lineaBase.lotesDisponibles.firstOrNull { it.numero !in usados } ?: return@update estado
            lista.add(
                indiceLinea + 1,
                LineaBorradorTraslado(
                    producto = lineaBase.producto,
                    lotesDisponibles = lineaBase.lotesDisponibles,
                    loteSeleccionado = libre,
                    cantidad = 1.0.coerceAtMost(libre.disponible)
                )
            )
            estado.copy(borrador = lista, errorMensaje = null)
        }
    }

    fun cambiarLoteLinea(indice: Int, loteNumero: String) {
        _uiState.update { estado ->
            val lista = estado.borrador.toMutableList()
            val linea = lista.getOrNull(indice) ?: return@update estado
            val nuevoLote = linea.lotesDisponibles.firstOrNull { it.numero == loteNumero } ?: return@update estado
            lista[indice] = linea.copy(
                loteSeleccionado = nuevoLote,
                cantidad = linea.cantidad.coerceIn(1.0, nuevoLote.disponible)
            )
            estado.copy(borrador = lista, errorMensaje = null)
        }
    }

    fun cambiarCantidadLinea(indice: Int, nuevaCantidad: Double) {
        _uiState.update { estado ->
            val lista = estado.borrador.toMutableList()
            val linea = lista.getOrNull(indice) ?: return@update estado
            val acotada = nuevaCantidad.coerceIn(0.0, linea.loteSeleccionado.disponible)
            if (acotada <= 0.0001) {
                lista.removeAt(indice)
            } else {
                lista[indice] = linea.copy(cantidad = acotada)
            }
            estado.copy(borrador = lista, errorMensaje = null)
        }
    }

    fun quitarLinea(indice: Int) {
        _uiState.update { estado ->
            val lista = estado.borrador.toMutableList()
            if (indice in lista.indices) lista.removeAt(indice)
            estado.copy(borrador = lista, errorMensaje = null)
        }
    }

    fun limpiarMensajes() {
        _uiState.update { it.copy(errorMensaje = null, avisoExito = null) }
    }

    /**
     * Descarta el borrador y los mensajes al cambiar de sede o de usuario.
     *
     * Un borrador nació con los productos y lotes de una sede concreta; si la
     * persona cambia de sede, reutilizarlo enviaría stock leído de otra sede
     * (R1). La escucha de traslados y su historial se conservan.
     */
    fun limpiarSesion() {
        trasladoIdIdempotente = UUID.randomUUID().toString()
        _uiState.update {
            it.copy(
                tab = TabTrasladoDefault,
                sucursalDestinoId = "",
                sucursalDestinoNombre = "",
                busquedaProducto = "",
                borrador = emptyList(),
                nota = "",
                errorMensaje = null,
                avisoExito = null
            )
        }
    }

    private fun publicarAvisoExito(mensaje: String) {
        avisoExitoJob?.cancel()
        _uiState.update { it.copy(avisoExito = mensaje, errorMensaje = null) }
        avisoExitoJob = viewModelScope.launch {
            delay(3_500L)
            _uiState.update { actual ->
                if (actual.avisoExito == mensaje) actual.copy(avisoExito = null) else actual
            }
        }
    }

    fun enviarTraslado(
        farmaciaId: String,
        sucursalOrigenId: String,
        sucursalOrigenNombre: String
    ) {
        if (!mutexOperacion.tryLock()) return
        val estado = _uiState.value
        if (estado.enviando) {
            mutexOperacion.unlock()
            return
        }
        if (estado.sucursalDestinoId.isBlank()) {
            mutexOperacion.unlock()
            _uiState.update { it.copy(errorMensaje = "Elige la sucursal destino.") }
            return
        }
        if (estado.borrador.isEmpty()) {
            mutexOperacion.unlock()
            _uiState.update { it.copy(errorMensaje = "Agrega al menos un producto para trasladar.") }
            return
        }

        val items = estado.borrador.map { linea ->
            ItemTraslado(
                productoIdOrigen = linea.producto.id,
                productoMaestroId = "",
                nombreProducto = linea.producto.name,
                codigo = linea.producto.code,
                empaque = linea.producto.empaque,
                loteNumero = linea.loteSeleccionado.numero,
                fechaVencimiento = linea.loteSeleccionado.vencimiento,
                cantidad = linea.cantidad,
                costoUnitario = linea.loteSeleccionado.costoUnitario
            )
        }
        val usuarioNombre = try {
            SessionManager.nombreUsuario.ifBlank { SessionManager.email }
        } catch (_: Exception) {
            "Administrador"
        }

        _uiState.update { it.copy(enviando = true, errorMensaje = null, avisoExito = null) }
        viewModelScope.launch {
            try {
                val res = repo.enviarTraslado(
                    trasladoId = trasladoIdIdempotente,
                    farmaciaId = farmaciaId,
                    sucursalOrigenId = sucursalOrigenId,
                    sucursalOrigenNombre = sucursalOrigenNombre,
                    sucursalDestinoId = estado.sucursalDestinoId,
                    sucursalDestinoNombre = estado.sucursalDestinoNombre,
                    items = items,
                    nota = estado.nota,
                    usuarioNombre = usuarioNombre
                )
                if (sucursalActual.isNotBlank() && sucursalActual != sucursalOrigenId) return@launch
                res.onSuccess {
                    trasladoIdIdempotente = UUID.randomUUID().toString()
                    _uiState.update {
                        it.copy(
                            enviando = false,
                            borrador = emptyList(),
                            nota = "",
                            busquedaProducto = ""
                        )
                    }
                    publicarAvisoExito("Traslado enviado a ${estado.sucursalDestinoNombre}.")
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            enviando = false,
                            errorMensaje = TraductorErroresHumanos.traducir(err, "enviar el traslado").causa
                        )
                    }
                }
            } finally {
                if (sucursalActual.isNotBlank() && sucursalActual != sucursalOrigenId) {
                    _uiState.update { it.copy(enviando = false) }
                }
                mutexOperacion.unlock()
            }
        }
    }

    fun confirmarRecepcion(
        trasladoId: String,
        farmaciaId: String,
        sucursalDestinoId: String,
        recibidoPor: String = "",
        notaRecepcion: String = ""
    ) {
        if (!mutexOperacion.tryLock()) return
        if (_uiState.value.recibiendoId != null) {
            mutexOperacion.unlock()
            return
        }
        val quienRecibe = recibidoPor.trim().ifBlank {
            try {
                SessionManager.nombreUsuario.ifBlank { SessionManager.email }
            } catch (_: Exception) {
                "Administrador"
            }
        }
        _uiState.update { it.copy(recibiendoId = trasladoId, errorMensaje = null, avisoExito = null) }
        viewModelScope.launch {
            try {
                val res = repo.confirmarRecepcion(
                    trasladoId = trasladoId,
                    farmaciaId = farmaciaId,
                    sucursalDestinoId = sucursalDestinoId,
                    recibidoPor = quienRecibe,
                    notaRecepcion = notaRecepcion
                )
                if (sucursalActual.isNotBlank() && sucursalActual != sucursalDestinoId) return@launch
                res.onSuccess {
                    _uiState.update { it.copy(recibiendoId = null) }
                    publicarAvisoExito("Mercadería recibida e ingresada al inventario.")
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            recibiendoId = null,
                            errorMensaje = TraductorErroresHumanos.traducir(err, "confirmar la recepción").causa
                        )
                    }
                }
            } finally {
                if (sucursalActual.isNotBlank() && sucursalActual != sucursalDestinoId) {
                    _uiState.update { it.copy(recibiendoId = null) }
                }
                mutexOperacion.unlock()
            }
        }
    }

    /**
     * Anula un traslado en tránsito y, si [precargarParaCorregir] es true,
     * carga sus productos y destino en «Nuevo envío» para corregirlo en 1 toque.
     */
    fun anularTraslado(
        trasladoId: String,
        farmaciaId: String,
        sucursalOrigenId: String,
        productosOrigen: List<PharmProduct>,
        precargarParaCorregir: Boolean = false
    ) {
        if (!mutexOperacion.tryLock()) return
        if (_uiState.value.anulandoId != null || _uiState.value.recibiendoId != null) {
            mutexOperacion.unlock()
            return
        }
        val usuarioNombre = try {
            SessionManager.nombreUsuario.ifBlank { SessionManager.email }
        } catch (_: Exception) {
            "Administrador"
        }
        _uiState.update { it.copy(anulandoId = trasladoId, errorMensaje = null, avisoExito = null) }
        viewModelScope.launch {
            try {
                val res = repo.anularTraslado(
                    trasladoId = trasladoId,
                    farmaciaId = farmaciaId,
                    sucursalOrigenId = sucursalOrigenId,
                    usuarioNombre = usuarioNombre
                )
                if (sucursalActual.isNotBlank() && sucursalActual != sucursalOrigenId) return@launch
                res.onSuccess { traslado ->
                    if (precargarParaCorregir) {
                        val nuevasLineas = traslado.items.groupBy { it.productoIdOrigen }
                            .flatMap { (prodId, itemsProd) ->
                                val prod = productosOrigen.firstOrNull { it.id == prodId }
                                    ?: return@flatMap emptyList()
                                val devueltosPorLote = itemsProd
                                    .groupBy { it.loteNumero.ifBlank { "SIN_LOTE" }.trim().uppercase() }
                                    .mapValues { (_, list) -> list.sumOf { it.cantidad } }
                                val lotesBase = TrasladosReglas.lotesParaCorreccion(
                                    lotesProducto = prod.lotes,
                                    itemsProducto = itemsProd,
                                    devueltosPorLote = devueltosPorLote
                                )
                                itemsProd.mapNotNull { item ->
                                    val loteElegido = lotesBase.firstOrNull {
                                        it.numero.equals(item.loteNumero.ifBlank { "SIN_LOTE" }, ignoreCase = true)
                                    } ?: lotesBase.firstOrNull() ?: return@mapNotNull null
                                    LineaBorradorTraslado(
                                        producto = prod,
                                        lotesDisponibles = lotesBase,
                                        loteSeleccionado = loteElegido,
                                        cantidad = item.cantidad.coerceAtMost(loteElegido.disponible)
                                    )
                                }
                            }
                        _uiState.update {
                            it.copy(
                                anulandoId = null,
                                tab = TabTraslados.ENVIAR,
                                sucursalDestinoId = traslado.sucursalDestinoId,
                                sucursalDestinoNombre = traslado.sucursalDestinoNombre,
                                borrador = nuevasLineas,
                                nota = traslado.nota
                            )
                        }
                        publicarAvisoExito("Envío anterior anulado. Ajusta los datos y vuelve a enviar.")
                    } else {
                        _uiState.update { it.copy(anulandoId = null) }
                        publicarAvisoExito("Traslado anulado y stock devuelto a esta sede.")
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            anulandoId = null,
                            errorMensaje = TraductorErroresHumanos.traducir(err, "anular el traslado").causa
                        )
                    }
                }
            } finally {
                if (sucursalActual.isNotBlank() && sucursalActual != sucursalOrigenId) {
                    _uiState.update { it.copy(anulandoId = null) }
                }
                mutexOperacion.unlock()
            }
        }
    }

    override fun onCleared() {
        observacionJob?.cancel()
        super.onCleared()
    }
}
