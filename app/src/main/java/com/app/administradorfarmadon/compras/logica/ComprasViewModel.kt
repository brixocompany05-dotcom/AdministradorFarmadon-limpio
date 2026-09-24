package com.app.administradorfarmadon.compras.logica

import android.util.Log
import androidx.compose.foundation.lazy.LazyListState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.inventario.compartido.datos.FacturaCompraRepository
import com.app.administradorfarmadon.inventario.compartido.datos.IngresoMercaderiaRepository
import com.app.administradorfarmadon.inventario.compartido.datos.ProveedorRepository
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.compras.datos.PedidoCompra
import com.app.administradorfarmadon.compras.datos.PedidoCompraRepository
import com.app.administradorfarmadon.compras.datos.ResultadoDescarteProducto
import com.app.administradorfarmadon.compras.datos.ResultadoExisteCarrito
import com.app.administradorfarmadon.compras.datos.TicketYaProcesadoConPendientesException
import com.app.administradorfarmadon.compras.saldoafavor.datos.SaldoAFavorOperacionesRepository
import com.app.administradorfarmadon.configuracion.metodospago.datos.MetodosPagoRepository
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ComprasViewModel(
    private val proveedorRepository: ProveedorRepository = ProveedorRepository(),
    private val facturaRepository: FacturaCompraRepository = FacturaCompraRepository(),
    private val inventarioRepository: InventarioFirestoreRepository = InventarioFirestoreRepository(),
    private val pedidoCompraRepository: PedidoCompraRepository = PedidoCompraRepository(),
    private val ingresoRepository: IngresoMercaderiaRepository = IngresoMercaderiaRepository(),
    private val metodosPagoRepository: MetodosPagoRepository = MetodosPagoRepository()
) : ViewModel() {

    companion object {
        private const val TAG = "ComprasViewModel"

        // ── PERSISTENCIA EN MEMORIA DE SESIÓN (PERMANECE AL NAVEGAR ENTRE MÓDULOS) ──
        private var tabSesionGuardada: String = "REPOSICION"
        private var subTabProveedorGuardada: String = "RESUMEN"
        private var filtroEstadoFacturaGuardada: String = "TODAS"
        private var proveedorSeleccionadoIdGuardado: String? = null
        private var facturaSeleccionadaIdGuardada: String? = null
    }

    private val _uiState = MutableStateFlow(
        ComprasUiState(
            tabSeleccionada = tabSesionGuardada,
            subTabProveedor = subTabProveedorGuardada,
            filtroEstadoFactura = filtroEstadoFacturaGuardada,
            proveedorSeleccionadoId = proveedorSeleccionadoIdGuardado,
            facturaSeleccionadaId = facturaSeleccionadaIdGuardada
        )
    )
    val uiState: StateFlow<ComprasUiState> = _uiState.asStateFlow()

    private val escuchasJobs = mutableListOf<kotlinx.coroutines.Job>()
    private var sucursalObserverJob: kotlinx.coroutines.Job? = null
    private var jobEscuchaProveedorAbierto: kotlinx.coroutines.Job? = null
    private var proveedorAbiertoActual: String? = null

    // Scroll de cada pestaña vive en el ViewModel (uno solo por actividad): al navegar
    // entre módulos o cambiar de pestaña, la lista NO salta al inicio.
    val listaReposicion = LazyListState()
    val listaProveedores = LazyListState()
    val listaCuentas = LazyListState()

    // Debe vivir ANTES del init —” el reinicio por cambio de sede lo limpia al instante
    // ── UNA SOLA PUERTA: cola única de operaciones del carrito ──
    // Todo lo que cambia el borrador (sumar/restar, quitar un producto, vaciar
    // el proveedor) entra como operación en orden de llegada. La pantalla
    // SIEMPRE muestra servidor + cola simulada en ese mismo orden: por más
    // rápido que se marque, el número jamás salta hacia atrás ni parpadea.
    // Un solo escritor por proveedor ejecuta en ese orden; lo no confirmado
    // JAMÁS se drena por fallar: se reintenta solo con aviso honesto.
    private val colasCarrito = java.util.concurrent.ConcurrentHashMap<String, MutableList<OpCarrito>>()
    /** Por proveedor: ops tomadas para enviar y aún sin confirmar red. Clave de "en vuelo". */
    private val enVueloPorProveedor = java.util.concurrent.ConcurrentHashMap<String, MutableList<OpCarrito>>()
    /** Por proveedor: foto del carro del proveedor justo antes de iniciar el envío a la red. */
    private val baseAntesEnVueloPorProveedor = java.util.concurrent.ConcurrentHashMap<String, Map<String, Int>>()
    /** Un escritor por proveedor: ejecuta su cola en orden, sin encimarse. */
    private val escritores = mutableMapOf<String, kotlinx.coroutines.Job>()
    /** Aviso propio de sincronía (para limpiarlo al recuperar, sin tocar otros). */
    private var avisoSincroniaCarrito: String? = null
    /** Id de orden por proveedor: el reintento reutiliza el mismo documento (anti duplicación). */
    private val intentoEnvioIds = java.util.concurrent.ConcurrentHashMap<String, String>()
    private data class IntentoLoteCarrito(
        val huella: String,
        val intentId: String,
        val lote: Map<String, Int>
    )
    private val intentoCarritoPorProveedor = java.util.concurrent.ConcurrentHashMap<String, IntentoLoteCarrito>()
    /** Última foto viva confirmada por el servidor (para revertir sin pisar la verdad). */
    private var ultimoServidorCarrito: Map<String, Map<String, Int>> = emptyMap()
    /** Candado diario de purga de huérfanos: una vez cada 24h salvo que se fuerce al vaciar un pedido. */
    private var ultimaPurgaMs: Long = 0L
    private var ultimoAbonoIntentoId: String = ""
    private var huellaUltimoAbono: String = ""
    // Candado + huella del egreso de saldo a favor (cobro/pérdida): dos toques rápidos
    // jamás registran dos egresos, y el reintento tras un fallo ambiguo reutiliza el
    // mismo id de idempotencia (el servidor rechaza el duplicado con la verdad real).
    private var procesandoSaldoAFavor: Boolean = false
    private var ultimoEgresoSaldoIntentoId: String = ""
    private var huellaUltimoEgresoSaldo: String = ""

    /** Candado síncrono de acciones de UNA orden (cancelar, cerrar ajuste, descartar):
     * la clave "op:pedidoId[:productoId]" vive solo mientras la operación está en vuelo;
     * un segundo toque de la MISMA acción se ignora hasta tener respuesta del servidor. */
    private val accionesOrdenEnCurso = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /** Generación de contexto (H12): cada cambio de sucursal incrementa este contador.
     * Cualquier corrutina que termine con una generación distinta a la actual descarta sus escrituras
     * en _uiState para no contaminar la nueva sede con datos tardíos de la sede anterior. */
    private val generacionContexto = java.util.concurrent.atomic.AtomicInteger(1)

    private fun intentarAccionOrden(clave: String): Boolean = accionesOrdenEnCurso.add(clave)
    private fun liberarAccionOrden(clave: String) { accionesOrdenEnCurso.remove(clave) }

    private fun huellaAbono(
        facturaId: String,
        monto: Double,
        metodoPago: String,
        numeroOperacion: String,
        notas: String,
        pagos: List<com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle> = emptyList()
    ): String = ComprasHelper.huellaAbono(facturaId, monto, metodoPago, numeroOperacion, notas, pagos)

    private var ultimoNotaIntentoId: String = ""
    private var huellaUltimoNota: String = ""

    private fun huellaNotaCredito(
        facturaId: String,
        numeroDocumento: String,
        monto: Double,
        motivo: String,
        salidaProductoId: String = "",
        salidaLote: String = "",
        salidaCantidad: Double = 0.0
    ): String = ComprasHelper.huellaNotaCredito(
        facturaId, numeroDocumento, monto, motivo, salidaProductoId, salidaLote, salidaCantidad
    )

    /** Corte de red (UNAVAILABLE / Network / timeout): el intento en curso se conserva para reintentar sin duplicar. */
    private fun esFallaDeRed(detalle: String): Boolean =
        detalle.contains("UNAVAILABLE", true) ||
            detalle.contains("Network", true) ||
            detalle.contains("timeout", true)

    init {
        observarCambiosDeSucursal()
    }

    private fun observarCambiosDeSucursal() {
        sucursalObserverJob?.cancel()
        sucursalObserverJob = viewModelScope.launch {
            var ultimaSucursal: String? = null
            SessionManager.sucursalFlow.collect { sucursal ->
                if (sucursal != ultimaSucursal) {
                    ultimaSucursal = sucursal
                    reiniciarEscuchasPorCambioDeSucursal()
                }
            }
        }
    }

    private fun reiniciarEscuchasPorCambioDeSucursal() {
        val nuevaGen = generacionContexto.incrementAndGet()
        Log.d(TAG, "Reinicio de escuchas por cambio de sucursal. Nueva generación: $nuevaGen")
        // Política D: al cambiar de sede, los datos de la sede anterior se eliminan inmediato
        val teniaRecepcionAbierta = _uiState.value.mostrarDialogoRecepcion || _uiState.value.pedidoParaRecepcionar != null
        escuchasJobs.forEach { it.cancel() }
        escuchasJobs.clear()
        jobEscuchaProveedorAbierto?.cancel()
        jobEscuchaProveedorAbierto = null
        proveedorAbiertoActual = null
        colasCarrito.clear()
        enVueloPorProveedor.clear()
        baseAntesEnVueloPorProveedor.clear()
        avisoSincroniaCarrito = null
        escritores.values.toList().forEach { it.cancel() }
        escritores.clear()
        intentoEnvioIds.clear()
        ultimoServidorCarrito = emptyMap()
        ultimaPurgaMs = 0L
        _uiState.update {
            it.copy(
                proveedores = emptyList(),
                facturas = emptyList(),
                documentosFacturaConError = emptyList(),
                metodosPago = emptyList(),
                pedidosGuardados = emptyList(),
                pedidosPorProveedor = emptyMap(),
                todosLosProductos = emptyList(),
                cargando = true,
                errorEscucha = null,
                // 1F: Cerrar e invalidar recepción abierta al cambiar de sucursal
                mostrarDialogoRecepcion = false,
                pedidoParaRecepcionar = null,
                facturaRecepcionExistente = null,
                procesandoRecepcion = false,
                cargandoIndiceRecepcion = false,
                indiceLotesOrden = emptyMap(),
                idRecepcionActiva = "",
                sucursalRecepcionActiva = "",
                farmaciaRecepcionActiva = "",
                errorRecepcion = null,
                // C1: al cambiar de sede se libera el candado de envío; si quedó pegado
                // por un retorno temprano, la pestaña de reposición volvería a ser usable.
                enviandoPedido = false,
                mensajeError = if (teniaRecepcionAbierta) "Cambiaste de sucursal; la recepción se invalidó." else it.mensajeError
            )
        }
        viewModelScope.launch {
            listaReposicion.scrollToItem(0)
            listaProveedores.scrollToItem(0)
            listaCuentas.scrollToItem(0)
        }
        iniciarEscuchasTiempoReal()
        iniciarCarritoCompartido()
    }

    private fun iniciarCarritoCompartido() {
        val job = viewModelScope.launch {
            pedidoCompraRepository.observarCarritosReposicion(onErrorEscucha = ::marcarErrorEscucha)
                .catch { e ->
                    Log.e(TAG, "Error escuchando carrito compartido: ${e.message}", e)
                    marcarErrorEscucha(e.message ?: e.toString())
                }
                .collect { mapa ->
                    val conciliado = conciliarSnapshotConLocalConfirmado(
                        snapshot = mapa.totales,
                        localConfirmado = ultimoServidorCarrito,
                        colas = colasCarrito,
                        enVuelo = enVueloPorProveedor
                    )
                    ultimoServidorCarrito = conciliado
                    _uiState.update {
                        it.copy(
                            pedidosPorProveedor = pintarCarritoMostrado(
                                snapshot = mapa.totales,
                                localConfirmado = conciliado,
                                colas = colasCarrito,
                                enVuelo = enVueloPorProveedor,
                                baseAntesEnVuelo = baseAntesEnVueloPorProveedor
                            ),
                            contribuidoresCarrito = mapa.contribuidores,
                            proveedoresConTrabajoPendiente = proveedoresConTrabajoPendiente()
                        )
                    }
                }
        }
        escuchasJobs.add(job)
    }

    /**
     * El número que la pantalla debe mostrar: verdad consolidada (max entre snapshot
     * y local confirmado) más lotes en vuelo que el snapshot aún no refleje, más la cola
     * local en su orden exacto. Idéntico a como el servidor lo aplicará: una sola verdad.
     */
    private fun construirCarritoMostrado(snapshotOBase: Map<String, Map<String, Int>>): Map<String, Map<String, Int>> =
        pintarCarritoMostrado(
            snapshot = snapshotOBase,
            localConfirmado = ultimoServidorCarrito,
            colas = colasCarrito,
            enVuelo = enVueloPorProveedor,
            baseAntesEnVuelo = baseAntesEnVueloPorProveedor
        )

    fun hayTrabajoPendiente(clave: String): Boolean {
        if (clave.isBlank()) return false
        val cola = colasCarrito[clave]
        if (!cola.isNullOrEmpty()) return true
        val vuelo = enVueloPorProveedor[clave]
        if (!vuelo.isNullOrEmpty()) return true
        return false
    }

    fun proveedoresConTrabajoPendiente(): Set<String> {
        val pendientes = mutableSetOf<String>()
        colasCarrito.forEach { (prov, ops) -> if (ops.isNotEmpty()) pendientes.add(prov) }
        enVueloPorProveedor.forEach { (prov, ops) -> if (ops.isNotEmpty()) pendientes.add(prov) }
        return pendientes
    }

    /**
     * Limpieza de restos: borra del servidor los borradores de proveedores que ya
     * no existen y sus rastros en memoria local. No corre al arrancar. Corre solo
     * con botón/acción manual o una vez al día con candado de 24h.
     */
    fun intentarPurgarHuerfanos(forzar: Boolean = false) {
        val ahora = System.currentTimeMillis()
        if (!forzar && ahora - ultimaPurgaMs < 86_400_000L) return
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return
        viewModelScope.launch {
            pedidoCompraRepository.purgarCarritosHuerfanos(farmaciaId, sucursalId)
                .onSuccess { purgados ->
                    ultimaPurgaMs = System.currentTimeMillis()
                    purgados.forEach { clave ->
                        intentoEnvioIds.remove(clave)
                    }
                }
                .onFailure { e ->
                    Log.e(TAG, "Purga de huérfanos pendiente (reintenta sola): ${e.message}")
                }
        }
    }

    /** La pantalla jamás confunde "no hay datos" con "se cayó la actualización en vivo". */
    private fun marcarErrorEscucha(motivo: String) {
        _uiState.update { it.copy(errorEscucha = motivo) }
    }

    fun reintentarEscuchas() {
        escuchasJobs.forEach { it.cancel() }
        escuchasJobs.clear()
        jobEscuchaProveedorAbierto?.cancel()
        jobEscuchaProveedorAbierto = null
        _uiState.update { it.copy(cargando = true, errorEscucha = null) }
        iniciarEscuchasTiempoReal()
        iniciarCarritoCompartido()
        colasCarrito.keys.forEach { provNombre ->
            asegurarEscritor(provNombre)
        }
        proveedorAbiertoActual?.let { establecerProveedorAbiertoReposicion(it) }
    }

    fun reintentarSincronizacionCarrito(proveedorNombre: String? = null) {
        if (proveedorNombre != null) {
            asegurarEscritor(proveedorNombre)
        } else {
            colasCarrito.keys.forEach { provNombre ->
                asegurarEscritor(provNombre)
            }
        }
    }

    private fun iniciarEscuchasTiempoReal() {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva

        // 1. Escuchar Proveedores en tiempo real
        escuchasJobs.add(viewModelScope.launch {
            proveedorRepository.observarProveedores(onErrorEscucha = ::marcarErrorEscucha)
                .catch { e ->
                    Log.e(TAG, "Error en flujo de proveedores: ${e.message}", e)
                    marcarErrorEscucha(e.message ?: e.toString())
                }
                .collect { lista ->
                    _uiState.update {
                        it.copy(
                            proveedores = lista,
                            cargando = false
                        )
                    }
                    if (proveedorAbiertoActual != null && jobEscuchaProveedorAbierto == null) {
                        establecerProveedorAbiertoReposicion(proveedorAbiertoActual)
                    }
                }
        })

        // 2. Escuchar Facturas de Compra en tiempo real
        escuchasJobs.add(viewModelScope.launch {
            facturaRepository.observarFacturasRecientes(onErrorEscucha = ::marcarErrorEscucha)
                .catch { e ->
                    Log.e(TAG, "Error en flujo de facturas: ${e.message}", e)
                    marcarErrorEscucha(e.message ?: e.toString())
                }
                .collect { res ->
                    _uiState.update {
                        it.copy(
                            facturas = res.facturasOk,
                            documentosFacturaConError = res.documentosConError
                        )
                    }
                }
        })

        // 3. Métodos de pago configurados para ESTA sucursal (el dinero real, no una lista fija)
        escuchasJobs.add(viewModelScope.launch {
            metodosPagoRepository.observarMetodosPago(sucursalId)
                .catch { e ->
                    Log.e(TAG, "Error escuchando métodos de pago: ${e.message}", e)
                    marcarErrorEscucha(e.message ?: e.toString())
                }
                .collect { lista ->
                    _uiState.update { it.copy(metodosPago = lista) }
                }
        })

        // 3. Catálogo de Productos Base para Compras (Lectura puntual .get(), R8 Verdad Vigente)
        // Se carga una vez en segundo plano para poblar el directorio y totales sin saturar la red ni la tablet.
        // La escucha viva se conecta de forma quirúrgica solo al abrir el workspace de un proveedor específico.
        if (farmaciaId.isNotBlank() && sucursalId.isNotBlank()) {
            cargarInventarioInicial(farmaciaId, sucursalId)
        }

        // 4. Escuchar Pedidos de Compra Enviados (Tiempo Real)
        escuchasJobs.add(viewModelScope.launch {
            pedidoCompraRepository.observarPedidosRecientes(onErrorEscucha = ::marcarErrorEscucha)
                .catch { e ->
                    Log.e(TAG, "Error en flujo de pedidos_compra: ${e.message}", e)
                    marcarErrorEscucha(e.message ?: e.toString())
                }
                .collect { pedidos ->
                    _uiState.update { s ->
                        val pedidoRecepcionandoId = s.pedidoParaRecepcionar?.id
                        val ordenActualizada = if (pedidoRecepcionandoId != null) pedidos.find { it.id == pedidoRecepcionandoId } else null
                        val conflictoConcurrente = ordenActualizada != null && !MaquinaEstadosPedido.puedeRecibir(ordenActualizada.estado)
                        val eliminadaPorOtro = pedidoRecepcionandoId != null && ordenActualizada == null

                        val cerrarDialogo = conflictoConcurrente || eliminadaPorOtro
                        val aviso = if (conflictoConcurrente && ordenActualizada != null) {
                            "La orden fue modificada a '${ordenActualizada.estado}' en otra terminal. El panel se cerró para proteger el inventario."
                        } else if (eliminadaPorOtro) {
                            "La orden fue eliminada en otra terminal. El panel se cerró."
                        } else null

                        s.copy(
                            pedidosGuardados = pedidos,
                            mostrarDialogoRecepcion = if (cerrarDialogo) false else s.mostrarDialogoRecepcion,
                            pedidoParaRecepcionar = if (cerrarDialogo) null else s.pedidoParaRecepcionar,
                            facturaRecepcionExistente = if (cerrarDialogo) null else s.facturaRecepcionExistente,
                            cargandoIndiceRecepcion = if (cerrarDialogo) false else s.cargandoIndiceRecepcion,
                            mensajeError = aviso ?: s.mensajeError
                        )
                    }
                }
        })
    }

    private fun cargarInventarioInicial(farmaciaId: String, sucursalId: String) {
        val genCapturada = generacionContexto.get()
        viewModelScope.launch {
            try {
                val productos = inventarioRepository.leerTodosLosProductos(farmaciaId, sucursalId)
                if (generacionContexto.get() != genCapturada) {
                    Log.w(TAG, "Resultado de cargarInventarioInicial de sede anterior descartado (gen capturada: $genCapturada, actual: ${generacionContexto.get()})")
                    return@launch
                }
                _uiState.update { it.copy(todosLosProductos = productos, cargando = false) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (generacionContexto.get() != genCapturada) return@launch
                Log.e(TAG, "Error cargando catálogo base de compras: ${e.message}", e)
                _uiState.update { it.copy(cargando = false) }
                marcarErrorEscucha(e.message ?: e.toString())
            }
        }
    }

    /**
     * Recarga silenciosa del catálogo completo en segundo plano (R8 Verdad Vigente).
     * Se ejecuta tras mutaciones que afectan el inventario (envío de órdenes,
     * vinculación o desvinculación de productos a proveedores).
     */
    fun recargarInventarioSilencioso() {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return
        val genCapturada = generacionContexto.get()
        viewModelScope.launch {
            try {
                val productos = inventarioRepository.leerTodosLosProductos(farmaciaId, sucursalId)
                // A3: una recarga de la sede anterior no puede pisar el catálogo de la nueva.
                if (generacionContexto.get() != genCapturada) {
                    Log.w(TAG, "Recarga silenciosa de catálogo descartada por cambio de sede")
                    return@launch
                }
                _uiState.update { it.copy(todosLosProductos = productos) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e(TAG, "Error en recarga silenciosa de inventario: ${e.message}", e)
                marcarErrorEscucha("No se pudo refrescar el catálogo tras el pedido: ${e.message ?: e.toString()}")
            }
        }
    }

    /**
     * Copia FRESCA del catálogo para decisiones sin vuelta atrás (borrado físico).
     * Se trae justo antes de revisar: así dos tablets nunca se pisan por copia vieja.
     * Si no se puede traer (sin conexión), se devuelve el error real y quien llama
     * FRENA sin borrar. Ante la duda, no se borra.
     */
    private suspend fun traerCatalogoFresco(): Result<List<PharmProduct>> {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            return Result.failure(IllegalStateException("No hay una farmacia activa."))
        }
        val genCapturada = generacionContexto.get()
        return try {
            val frescos = inventarioRepository.leerTodosLosProductos(farmaciaId, sucursalId)
            // A3: si la sede cambió mientras se leía, esta copia ya no es verdad de la
            // sede actual. No se pinta ni se devuelve como base para borrar (R1/R8).
            if (generacionContexto.get() != genCapturada) {
                Log.w(TAG, "Catálogo fresco descartado por cambio de sede")
                return Result.failure(IllegalStateException("Cambiaste de sede; vuelve a intentar la acción en la sede correcta."))
            }
            _uiState.update { it.copy(todosLosProductos = frescos) }
            Result.success(frescos)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "No se pudo traer el catálogo fresco: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Conecta o desconecta la escucha viva quirúrgica según el proveedor abierto (R8).
     * Al entrar al detalle de una droguería, escucha únicamente los productos de esa droguería
     * (o los IDs activos del carrito/catálogo de esa droguería) con deltas livianos.
     * Al volver al directorio principal, desconecta la escucha de inmediato para dejar la tablet
     * completamente libre de re-cálculos masivos de CPU.
     */
    fun establecerProveedorAbiertoReposicion(proveedorNombre: String?) {
        jobEscuchaProveedorAbierto?.cancel()
        jobEscuchaProveedorAbierto = null

        val nombreLimpio = proveedorNombre?.trim().orEmpty()
        if (nombreLimpio.isBlank()) {
            proveedorAbiertoActual = null
            return
        }
        proveedorAbiertoActual = nombreLimpio

        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return

        val estado = _uiState.value
        val (provEntidad, avisoAmbiguedad) = resolverProveedorConAviso(
            id = nombreLimpio,
            ruc = nombreLimpio,
            nombre = nombreLimpio,
            proveedores = estado.proveedores
        )
        if (avisoAmbiguedad != null) {
            _uiState.update { it.copy(mensajeInfo = avisoAmbiguedad) }
        }
        val provId = provEntidad?.id ?: (if (estado.proveedores.any { it.id == nombreLimpio }) nombreLimpio else "")

        val prodsDeEsteProveedor = estado.todosLosProductos.filter { p ->
            if (provEntidad != null) {
                perteneceAProveedor(p, provEntidad, estado.proveedores)
            } else {
                resolverProveedorProducto(p, estado.proveedores).equals(nombreLimpio, ignoreCase = true)
            }
        }
        val idsConocidos = prodsDeEsteProveedor.map { it.id }.filter { it.isNotBlank() }

        jobEscuchaProveedorAbierto = viewModelScope.launch {
            val flow = if (idsConocidos.isNotEmpty()) {
                inventarioRepository.observarProductosPharmPorIds(farmaciaId, sucursalId, idsConocidos)
            } else if (provId.isNotBlank()) {
                inventarioRepository.observarProductosDeProveedor(farmaciaId, sucursalId, provId, nombreLimpio)
            } else null

            flow?.catch { e ->
                Log.e(TAG, "Error en escucha viva de productos de $nombreLimpio: ${e.message}", e)
                marcarErrorEscucha("Error de sincronización con productos de $nombreLimpio: ${e.message}")
            }?.collect { prodsActualizados ->
                if (prodsActualizados.isNotEmpty()) {
                    _uiState.update { current ->
                        val mapaNuevos = prodsActualizados.associateBy { it.id }
                        val listaActualizada = current.todosLosProductos.map { viejo ->
                            mapaNuevos[viejo.id] ?: viejo
                        }
                        current.copy(todosLosProductos = listaActualizada)
                    }
                }
            }
        }
    }

    fun seleccionarTab(tab: String) {
        tabSesionGuardada = tab
        _uiState.update {
            it.copy(
                tabSeleccionada = tab,
                busquedaQuery = ""
            )
        }
        if (tab == "REPOSICION" && _uiState.value.todosLosProductos.isEmpty()) {
            val farmaciaId = SessionManager.clienteIdGarantizado
            val sucursalId = SessionManager.sucursalIdEfectiva
            if (farmaciaId.isNotBlank() && sucursalId.isNotBlank()) {
                cargarInventarioInicial(farmaciaId, sucursalId)
            }
        }
    }

    fun seleccionarSubTabProveedor(subTab: String) {
        subTabProveedorGuardada = subTab
        _uiState.update { it.copy(subTabProveedor = subTab) }
    }

    fun modificarCantidadProducto(producto: PharmProduct, delta: Int, ignorarAviso: Boolean = false) {
        val estado = _uiState.value
        val provNombre = resolverProveedorProducto(producto, estado.proveedores)

        // Escudo anti doble pedido: si ya viene en una orden ENVIADO/PARCIAL, orientar antes de sumar
        val enCamino = pedidosEnCaminoPorProducto(estado.pedidosGuardados)
        val yaEnCamino = enCaminoDeProducto(enCamino, producto)
        val provEntidad = resolverProveedorUnico(id = producto.proveedorId, ruc = producto.proveedor, nombre = producto.proveedor, proveedores = estado.proveedores)
        val llaves = clavesCarritoGrupo(provNombre, provEntidad)
        val yaEnCarrito = llaves.firstNotNullOfOrNull { _uiState.value.pedidosPorProveedor[it]?.get(producto.id) } ?: 0
        if (!ignorarAviso && delta > 0 && yaEnCamino > 0 && yaEnCarrito == 0) {
            _uiState.update {
                it.copy(productoPendienteConfirmar = producto, cantidadExtraPropuesta = delta)
            }
            return
        }

        modificarCantidadPedirProveedor(provNombre, producto.id, delta)
    }

    fun confirmarAdicionExtra() {
        val producto = _uiState.value.productoPendienteConfirmar ?: return
        val delta = _uiState.value.cantidadExtraPropuesta
        _uiState.update { it.copy(productoPendienteConfirmar = null, cantidadExtraPropuesta = 0) }
        modificarCantidadProducto(producto, delta, ignorarAviso = true)
    }

    fun descartarAdicionExtra() {
        _uiState.update { it.copy(productoPendienteConfirmar = null, cantidadExtraPropuesta = 0) }
    }

    // ── UNA SOLA PLUMA: la escucha en vivo dibuja el borrador; aquí solo entran operaciones a la cola ──
    private fun aplicarCambiosCarrito(proveedorNombre: String, cambios: Map<String, Int>) {
        val efectivos = cambios.filterValues { it != 0 }
        if (efectivos.isEmpty()) return
        // El toque entra a la cola al instante (la pantalla responde ya).
        val cola = colasCarrito.getOrPut(proveedorNombre) { mutableListOf() }
        efectivos.forEach { (productoId, delta) ->
            cola.add(OpCarrito.Sumar(productoId, delta))
        }
        _uiState.update { current ->
            current.copy(
                pedidosPorProveedor = construirCarritoMostrado(ultimoServidorCarrito),
                proveedoresConTrabajoPendiente = proveedoresConTrabajoPendiente()
            )
        }
        asegurarEscritor(proveedorNombre)
    }

    /**
     * Escritor único por proveedor: ejecuta la cola en orden (un Vaciar/Quitar
     * solo, o la racha de Sumars junta en una petición). Lo no confirmado JAMÁS
     * se drena por fallar: se queda a la cabeza, se reintenta solo con pausa
     * creciente y la persona ve un aviso honesto. Al confirmar, se limpia el
     * aviso y el número ya estaba bien desde el toque: jamás baja y vuelve.
     */
    private fun asegurarEscritor(proveedorNombre: String) {
        if (escritores[proveedorNombre]?.isActive == true) return
        escritores[proveedorNombre] = viewModelScope.launch {
            try {
                var fallosSeguidos = 0
                while (true) {
                    // Sede al momento del envío (R1): jamás escribe en otra sede. Sin
                    // sede se aparca la cola (los toques esperan al próximo).
                    val farmaciaId = SessionManager.clienteIdGarantizado
                    val sucursalId = SessionManager.sucursalIdEfectiva
                    if (farmaciaId.isBlank() || sucursalId.isBlank()) break
                    val cola = colasCarrito[proveedorNombre]
                    if (cola.isNullOrEmpty()) {
                        colasCarrito.remove(proveedorNombre)
                        break
                    }
                    // Se toma el primer grupo: un Vaciar/Quitar solo, o la racha
                    // de Sumars neteada (10 toques rápidos salen en 1 petición).
                    val primero = cola.first()
                    var tomados = 0
                    val provId = resolverProveedorUnico(
                        id = proveedorNombre,
                        ruc = proveedorNombre,
                        nombre = proveedorNombre,
                        proveedores = _uiState.value.proveedores
                    )?.id
                    var loteSumar: Map<String, Int> = emptyMap()
                    when (primero) {
                        is OpCarrito.Vaciar -> {
                            tomados = 1
                        }
                        is OpCarrito.Quitar -> {
                            tomados = 1
                        }
                        is OpCarrito.Sumar -> {
                            val lote = mutableMapOf<String, Int>()
                            for (op in cola.toList()) {
                                if (op !is OpCarrito.Sumar) break
                                lote[op.productoId] = (lote[op.productoId] ?: 0) + op.delta
                                tomados++
                            }
                            lote.entries.removeIf { it.value == 0 }
                            loteSumar = lote
                        }
                    }

                    // ── CAMBIO 2: Mover tomados de la cola a enVuelo ANTES del await ──
                    val baseAntes = ultimoServidorCarrito[proveedorNombre]?.toMap() ?: emptyMap()
                    baseAntesEnVueloPorProveedor[proveedorNombre] = baseAntes
                    val opsTomadas = cola.take(tomados)
                    repeat(tomados) { if (cola.isNotEmpty()) cola.removeAt(0) }
                    enVueloPorProveedor[proveedorNombre] = opsTomadas.toMutableList()

                    // Repintado inmediato (un solo _uiState.update con construirCarritoMostrado)
                    _uiState.update { current ->
                        current.copy(
                            pedidosPorProveedor = construirCarritoMostrado(ultimoServidorCarrito),
                            proveedoresConTrabajoPendiente = proveedoresConTrabajoPendiente()
                        )
                    }

                    val resultado: Result<Unit> = when (primero) {
                        is OpCarrito.Vaciar -> {
                            pedidoCompraRepository.eliminarCarritoProveedor(proveedorNombre, farmaciaId, sucursalId, proveedorId = provId)
                        }
                        is OpCarrito.Quitar -> {
                            pedidoCompraRepository.quitarProductoDeCarrito(
                                proveedorNombre, primero.productoId, farmaciaId, sucursalId, proveedorId = provId
                            )
                        }
                        is OpCarrito.Sumar -> {
                            if (loteSumar.isEmpty()) {
                                Result.success(Unit)
                            } else {
                                val huellaActual = huellaLoteCarrito(loteSumar)
                                val previo = intentoCarritoPorProveedor[proveedorNombre]
                                var res: Result<Unit>

                                when {
                                    previo == null -> {
                                        val id = java.util.UUID.randomUUID().toString()
                                        intentoCarritoPorProveedor[proveedorNombre] = IntentoLoteCarrito(huellaActual, id, loteSumar)
                                        res = pedidoCompraRepository.guardarProductosCarrito(
                                            proveedorNombre = proveedorNombre,
                                            cambios = loteSumar,
                                            farmaciaIdParam = farmaciaId,
                                            sucursalIdParam = sucursalId,
                                            usuarioId = SessionManager.idCajera.ifBlank { "Sistema" },
                                            usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Sistema" },
                                            intentId = id,
                                            proveedorId = provId
                                        )
                                    }
                                    previo.huella == huellaActual -> {
                                        res = pedidoCompraRepository.guardarProductosCarrito(
                                            proveedorNombre = proveedorNombre,
                                            cambios = previo.lote,
                                            farmaciaIdParam = farmaciaId,
                                            sucursalIdParam = sucursalId,
                                            usuarioId = SessionManager.idCajera.ifBlank { "Sistema" },
                                            usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Sistema" },
                                            intentId = previo.intentId,
                                            proveedorId = provId
                                        )
                                    }
                                    else -> {
                                        // Paso 1: reconfirmar lote previo (idempotente)
                                        if (previo.lote.isNotEmpty()) {
                                            res = pedidoCompraRepository.guardarProductosCarrito(
                                                proveedorNombre = proveedorNombre,
                                                cambios = previo.lote,
                                                farmaciaIdParam = farmaciaId,
                                                sucursalIdParam = sucursalId,
                                                usuarioId = SessionManager.idCajera.ifBlank { "Sistema" },
                                                usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Sistema" },
                                                intentId = previo.intentId,
                                                proveedorId = provId
                                            )
                                            if (res.isSuccess) intentoCarritoPorProveedor.remove(proveedorNombre)
                                        } else {
                                            res = Result.success(Unit)
                                        }
                                        // Paso 2: solo si el previo ya no falló
                                        if (res.isSuccess) {
                                            val restantes = deltasPendientesTrasIntento(previo.lote, loteSumar)
                                            if (restantes.isEmpty()) {
                                                // neto igual al previo
                                                res = Result.success(Unit)
                                            } else {
                                                val id2 = java.util.UUID.randomUUID().toString()
                                                intentoCarritoPorProveedor[proveedorNombre] =
                                                    IntentoLoteCarrito(huellaLoteCarrito(restantes), id2, restantes)
                                                res = pedidoCompraRepository.guardarProductosCarrito(
                                                    proveedorNombre = proveedorNombre,
                                                    cambios = restantes,
                                                    farmaciaIdParam = farmaciaId,
                                                    sucursalIdParam = sucursalId,
                                                    usuarioId = SessionManager.idCajera.ifBlank { "Sistema" },
                                                    usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Sistema" },
                                                    intentId = id2,
                                                    proveedorId = provId
                                                )
                                            }
                                        }
                                    }
                                }
                                res
                            }
                        }
                    }
                    if (resultado.isFailure) {
                        // Restaurar ops al INICIO de la cola (orden preserved)
                        val opsADevolver = enVueloPorProveedor.remove(proveedorNombre) ?: opsTomadas
                        val colaRestaurada = colasCarrito.getOrPut(proveedorNombre) { mutableListOf() }
                        colaRestaurada.addAll(0, opsADevolver)
                        baseAntesEnVueloPorProveedor.remove(proveedorNombre)

                        // Solo si falla la escritura se queda la cola intacta (como hoy).
                        // C1: La operación queda a la cabeza y el botón REINTENTAR usa
                        // el MISMO intentId (el servidor no sumará dos veces si ya lo aplicó).
                        // Frena el bucle ciego infinito y marca aviso visible.
                        val causa = resultado.exceptionOrNull()?.message?.takeIf { it.isNotBlank() } ?: "falló la conexión"
                        val aviso = if (esFallaDeRed(causa)) {
                            "Problema de conexión al sincronizar pedido de '$proveedorNombre' ($causa). Usa Reintentar."
                        } else {
                            "Error al sincronizar pedido de '$proveedorNombre': $causa. Usa Reintentar."
                        }
                        avisoSincroniaCarrito = aviso
                        _uiState.update { current ->
                            current.copy(
                                pedidosPorProveedor = construirCarritoMostrado(ultimoServidorCarrito),
                                proveedoresConTrabajoPendiente = proveedoresConTrabajoPendiente(),
                                mensajeError = aviso
                            )
                        }
                        break
                    }

                    // ── Arreglo A: Al confirmar la escritura, sin esperar red ──
                    // En el mismo tramo síncrono (sin await entre medias):
                    // 1. Aplicar el lote escrito a ultimoServidorCarrito de forma IDEMPOTENTE
                    val actual = ultimoServidorCarrito.toMutableMap()
                    when (primero) {
                        is OpCarrito.Vaciar -> {
                            actual.remove(proveedorNombre)
                        }
                        is OpCarrito.Quitar -> {
                            val copia = actual[proveedorNombre]?.toMutableMap()
                            if (copia != null) {
                                copia.remove(primero.productoId)
                                if (copia.isEmpty()) actual.remove(proveedorNombre)
                                else actual[proveedorNombre] = copia
                            }
                        }
                        is OpCarrito.Sumar -> {
                            val copia = actual[proveedorNombre]?.toMutableMap() ?: mutableMapOf()
                            val antes = baseAntesEnVueloPorProveedor[proveedorNombre] ?: emptyMap()
                            actual[proveedorNombre] = fusionarLoteIdempotente(antes, copia, loteSumar)
                            if (actual[proveedorNombre]?.isEmpty() == true) actual.remove(proveedorNombre)
                        }
                    }
                    ultimoServidorCarrito = actual

                    // 2. Limpiar enVuelo y baseAntes (ya se confirmó)
                    enVueloPorProveedor.remove(proveedorNombre)
                    baseAntesEnVueloPorProveedor.remove(proveedorNombre)
                    intentoCarritoPorProveedor.remove(proveedorNombre)
                    fallosSeguidos = 0

                    // Limpiar cola si quedó vacía (los tomados ya se sacaron antes del await)
                    if (cola.isEmpty()) colasCarrito.remove(proveedorNombre)

                    // 3. Un solo repintado
                    val (nuevoAviso, msgLimpio) = limpiarAvisoSincroniaExitoso(
                        avisoSincroniaCarrito,
                        _uiState.value.mensajeError
                    )
                    avisoSincroniaCarrito = nuevoAviso
                    _uiState.update { current ->
                        current.copy(
                            pedidosPorProveedor = construirCarritoMostrado(ultimoServidorCarrito),
                            proveedoresConTrabajoPendiente = proveedoresConTrabajoPendiente(),
                            mensajeError = msgLimpio
                        )
                    }

                    // ── Arreglo C: Si falla la lectura de verificación tras una escritura YA exitosa:
                    // NO se reintroducen en la cola (ya están en el servidor; reintroducirlos genera picos).
                    try {
                        if (primero is OpCarrito.Sumar && loteSumar.isNotEmpty()) {
                            val resLectura = pedidoCompraRepository.leerCarritoProveedor(
                                proveedorNombre, farmaciaId, sucursalId, proveedorId = provId
                            )
                            if (resLectura.isSuccess) {
                                val frescos = resLectura.getOrDefault(emptyMap())
                                val servActual = ultimoServidorCarrito.toMutableMap()
                                if (frescos.isEmpty()) servActual.remove(proveedorNombre)
                                else servActual[proveedorNombre] = frescos
                                ultimoServidorCarrito = servActual
                                _uiState.update { current ->
                                    current.copy(pedidosPorProveedor = construirCarritoMostrado(ultimoServidorCarrito))
                                }
                            }
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Lectura de verificación KO: la cola ya se vació y no se reintroduce nada
                    }
                }
            } finally {
                escritores.remove(proveedorNombre)
            }
        }
    }

    private fun modificarCantidadPedirProveedor(proveedorNombre: String, productoId: String, delta: Int) {
        // El clic ES el incremento: se envía el +1/-1 tal cual. La transacción del
        // repositorio lo suma sobre la verdad vigente, de modo que dos usuarios que
        // tocan el mismo producto al mismo tiempo jamás pierden una unidad.
        if (delta == 0) return
        aplicarCambiosCarrito(proveedorNombre, mapOf(productoId to delta))
    }

    fun confirmarPedidoEnviado(pedido: PedidoProveedor) {
        if (_uiState.value.enviandoPedido) return
        val provKey = pedido.proveedorNombre
        if (hayTrabajoPendiente(provKey) || (pedido.proveedorId.isNotBlank() && hayTrabajoPendiente(pedido.proveedorId))) {
            return
        }

        // Validación: no enviar una orden vacía
        if (pedido.itemsValidos.isEmpty()) {
            _uiState.update { it.copy(mensajeError = "El pedido no tiene productos con cantidad mayor a 0.") }
            return
        }

        // Captura de sede al momento del toque (R1): la orden se consume, guarda y
        // restaura SIEMPRE en la sede donde el usuario la armó, jamás en otra.
        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        val provId = resolverProveedorUnico(
            id = pedido.proveedorId,
            ruc = pedido.proveedorRuc,
            nombre = pedido.proveedorNombre,
            proveedores = _uiState.value.proveedores
        )?.id ?: pedido.proveedorId.takeIf { it.isNotBlank() }

        // Idempotencia anti duplicación: si el envío falla de forma ambigua y el usuario
        // reintenta, se reutiliza el MISMO ticket de orden y se reconoce el mismo intento (1B).
        val claveIntento = provId ?: pedido.proveedorNombre
        val idEnvio = intentoEnvioIds.getOrPut(claveIntento) {
            java.util.UUID.randomUUID().toString()
        }

        val genCapturada = generacionContexto.get()
        // El candado se marca SÍNCRONO (antes del launch): dos toques en el mismo
        // instante jamás inician dos envíos (el segundo ve el candado y se detiene).
        _uiState.update { it.copy(enviandoPedido = true) }
        viewModelScope.launch {
            // C1: try/finally envuelve TODO el cuerpo (incluidos los retornos tempranos
            // por cambio de contexto). Sin esto, enviandoPedido se queda en true y el
            // botón de pedido queda muerto hasta recrear el ViewModel.
            try {
                if (com.app.administradorfarmadon.compras.modelo.esRespuestaTardiaDeSede(genCapturada, generacionContexto.get())) {
                    Log.w(TAG, "Envío cancelado/descartado por cambio de contexto")
                    return@launch
                }

                // Sede cambiada antes de empezar: nada se arma con datos mezclados.
                if (SessionManager.clienteIdGarantizado != farmaciaCapturada ||
                    SessionManager.sucursalIdEfectiva != sucursalCapturada
                ) {
                    _uiState.update {
                        it.copy(
                            mensajeError = "Cambiaste de sede antes del envío. Entra a la sede correcta para enviar el pedido."
                        )
                    }
                    return@launch
                }

                // 1A: Operación atómica indivisible: leer carrito + crear/sumar orden + borrar carrito juntos
                // C3 (raíz): el precio del pedido sale del SERVIDOR en este momento, no de la
                // copia en memoria (que puede estar vieja si otra terminal cambió el precio).
                // Si no se pueden leer los precios vigentes, NO se emite el pedido.
                val productosFrescos = try {
                    inventarioRepository.leerTodosLosProductos(farmaciaCapturada, sucursalCapturada)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    Log.e(TAG, "No se pudieron leer los precios vigentes al emitir el pedido: ${e.message}", e)
                    _uiState.update {
                        it.copy(
                            mensajeError = "No se pudieron leer los precios vigentes del inventario: ${e.message}. No se envió el pedido."
                        )
                    }
                    return@launch
                }
                if (com.app.administradorfarmadon.compras.modelo.esRespuestaTardiaDeSede(genCapturada, generacionContexto.get())) {
                    Log.w(TAG, "Resultado de precios frescos descartado por cambio de sede")
                    return@launch
                }
                // La pantalla también se queda con la verdad vigente, no con la copia vieja.
                _uiState.update { it.copy(todosLosProductos = productosFrescos) }
                val productosPorId = productosFrescos.associateBy { it.id }
                val resultado = pedidoCompraRepository.enviarPedidoDesdeCarrito(
                    proveedorId = provId ?: "",
                    proveedorNombre = pedido.proveedorNombre,
                    proveedorRuc = pedido.proveedorRuc,
                    proveedorTelefono = pedido.proveedorTelefono,
                    ticketId = idEnvio,
                    usuarioNombre = SessionManager.nombreUsuario,
                    catalogoProductos = productosPorId,
                    farmaciaIdParam = farmaciaCapturada,
                    sucursalIdParam = sucursalCapturada
                )

                if (com.app.administradorfarmadon.compras.modelo.esRespuestaTardiaDeSede(genCapturada, generacionContexto.get())) {
                    Log.w(TAG, "Resultado de confirmación de pedido descartado por cambio de sede posterior")
                    return@launch
                }

                resultado.fold(
                    onSuccess = { pedidoCreado ->
                        intentoEnvioIds.remove(claveIntento)
                        intentoEnvioIds.remove(pedido.proveedorNombre)
                        // Limpiar la verdad local confirmada del carrito para que el snapshot
                        // entrante con el documento eliminado no lo resucite por conciliación.
                        val actualServidor = ultimoServidorCarrito.toMutableMap()
                        actualServidor.remove(pedido.proveedorNombre)
                        if (pedido.proveedorId.isNotBlank()) actualServidor.remove(pedido.proveedorId)
                        if (provId != null) actualServidor.remove(provId)
                        ultimoServidorCarrito = actualServidor
                        // El borrador ya fue retirado por la transacción atómica: aquí solo se limpia la pantalla.
                        limpiarPedidoProveedor(pedido.proveedorNombre, borrarServidor = false)
                        _uiState.update {
                            it.copy(
                                envioExitosoProveedor = pedido.proveedorNombre,
                                // A4: celebrar SOLO las unidades recién enviadas (las del
                                // carrito de este toque), no el total consolidado de la orden.
                                unidadesExitoEnvio = pedido.totalUnidades,
                                envioExitosoNumeroOrden = pedidoCreado.numeroOrden,
                                envioExitosoEstado = pedidoCreado.estado
                            )
                        }
                    },
                    onFailure = { e ->
                        if ((e.message ?: "").contains("ya fue guardada", ignoreCase = true)) {
                            intentoEnvioIds.remove(claveIntento)
                            intentoEnvioIds.remove(pedido.proveedorNombre)
                        }
                        if (e is TicketYaProcesadoConPendientesException) {
                            // C2: el ticket anterior YA quedó aplicado en el servidor. Si se
                            // reutiliza, el reintento vuelve a fallar para siempre. Se libera
                            // para que el siguiente envío use un ticket nuevo y sí procese
                            // las unidades que siguen en el borrador.
                            intentoEnvioIds.remove(claveIntento)
                            intentoEnvioIds.remove(pedido.proveedorNombre)
                            _uiState.update {
                                it.copy(
                                    dialogoErrorEnvio = "El pedido anterior SÍ se guardó en el servidor. Las unidades del borrador NO se enviaron todavía. Revisa la orden en Enviados: si lo del borrador es lo mismo que ya salió, vacíalo; si es adicional, vuelve a pulsar REALIZAR PEDIDO."
                                )
                            }
                            return@fold
                        }
                        // Regla extra 1A: nunca decir que el borrador está intacto sin comprobar que sigue ahí
                        val resultadoBorrador = pedidoCompraRepository.comprobarExisteCarrito(
                            proveedorNombre = pedido.proveedorNombre,
                            proveedorId = provId,
                            farmaciaIdParam = farmaciaCapturada,
                            sucursalIdParam = sucursalCapturada
                        )
                        val avisoBorrador = when (resultadoBorrador) {
                            ResultadoExisteCarrito.EXISTE -> "El pedido sigue en el borrador; reintenta."
                            ResultadoExisteCarrito.NO_EXISTE -> "No está el borrador; revisa Enviados por si la orden ya salió."
                            ResultadoExisteCarrito.NO_SE_PUDO_VERIFICAR -> "No pude comprobar el borrador (red). No se borró nada."
                        }
                        _uiState.update {
                            it.copy(
                                mensajeError = "No se pudo procesar la orden: ${e.message}. $avisoBorrador"
                            )
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Log.e(TAG, "Error inesperado al confirmar pedido (${pedido.proveedorNombre}): ${e.message}", e)
                if (e is TicketYaProcesadoConPendientesException) {
                    // C2 (mismo tratamiento en el catch genérico): liberar el ticket.
                    intentoEnvioIds.remove(claveIntento)
                    intentoEnvioIds.remove(pedido.proveedorNombre)
                    _uiState.update {
                        it.copy(
                            dialogoErrorEnvio = "El pedido anterior SÍ se guardó en el servidor. Las unidades del borrador NO se enviaron todavía. Revisa la orden en Enviados: si lo del borrador es lo mismo que ya salió, vacíalo; si es adicional, vuelve a pulsar REALIZAR PEDIDO."
                        )
                    }
                } else {
                    val resultadoBorrador = pedidoCompraRepository.comprobarExisteCarrito(
                        proveedorNombre = pedido.proveedorNombre,
                        proveedorId = provId,
                        farmaciaIdParam = farmaciaCapturada,
                        sucursalIdParam = sucursalCapturada
                    )
                    val avisoBorrador = when (resultadoBorrador) {
                        ResultadoExisteCarrito.EXISTE -> "El pedido sigue en el borrador; reintenta."
                        ResultadoExisteCarrito.NO_EXISTE -> "No está el borrador; revisa Enviados por si la orden ya salió."
                        ResultadoExisteCarrito.NO_SE_PUDO_VERIFICAR -> "No pude comprobar el borrador (red). No se borró nada."
                    }
                    _uiState.update {
                        it.copy(
                            mensajeError = "Ocurrió un error inesperado al procesar el pedido: ${e.message ?: "Sin detalle"}. $avisoBorrador"
                        )
                    }
                }
            } finally {
                _uiState.update { it.copy(enviandoPedido = false) }
            }
        }
    }

    fun cancelarPedidoEnviado(pedidoId: String, onResultado: ((Boolean, String) -> Unit)? = null) {
        val orden = _uiState.value.pedidosGuardados.find { it.id == pedidoId }
        if (orden != null && !MaquinaEstadosPedido.puedeCancelar(orden.estado, orden.totalEntregasFisicas)) {
            val msg = "No se puede cancelar: la orden está en estado '${orden.estado}' o ya tiene entregas parciales."
            _uiState.update { it.copy(mensajeError = msg) }
            onResultado?.invoke(false, msg)
            return
        }
        if (!intentarAccionOrden("cancelar:$pedidoId")) {
            onResultado?.invoke(false, "Hay una acción en curso sobre esta orden.")
            return
        }
        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        viewModelScope.launch {
            try {
                pedidoCompraRepository.cancelarPedido(pedidoId, farmaciaCapturada, sucursalCapturada, SessionManager.nombreUsuario).fold(
                    onSuccess = {
                        val msg = "Pedido cancelado correctamente."
                        _uiState.update { it.copy(mensajeExito = msg) }
                        onResultado?.invoke(true, msg)
                    },
                    onFailure = { e ->
                        val msg = "Error al cancelar pedido: ${e.message}"
                        _uiState.update { it.copy(mensajeError = msg) }
                        onResultado?.invoke(false, msg)
                    }
                )
            } finally {
                liberarAccionOrden("cancelar:$pedidoId")
            }
        }
    }

    fun abrirDialogoRecepcion(pedido: PedidoCompra) {
        if (!MaquinaEstadosPedido.puedeRecibir(pedido.estado)) {
            _uiState.update {
                it.copy(mensajeError = "La orden ${pedido.numeroOrden} está en estado '${pedido.estado}' y no permite recibir mercadería.")
            }
            return
        }
        val ultimaFacturaNumero = pedido.recepciones.asReversed()
            .firstOrNull { it.numeroFactura.isNotBlank() }
            ?.numeroFactura
            ?.trim()
            ?.uppercase()
        val facturaViva = ultimaFacturaNumero?.let { numero ->
            _uiState.value.facturas.firstOrNull {
                it.numeroFactura.equals(numero, ignoreCase = true) &&
                        (pedido.proveedorId.isBlank() || it.proveedorId == pedido.proveedorId)
            }
        }
        val nuevoIdRecepcion = java.util.UUID.randomUUID().toString()
        val sucursalActual = SessionManager.sucursalIdEfectiva
        val farmaciaActual = SessionManager.clienteIdGarantizado
        _uiState.update {
            it.copy(
                pedidoParaRecepcionar = pedido,
                facturaRecepcionExistente = facturaViva,
                mostrarDialogoRecepcion = true,
                cargandoIndiceRecepcion = true,
                idRecepcionActiva = nuevoIdRecepcion,
                sucursalRecepcionActiva = sucursalActual,
                farmaciaRecepcionActiva = farmaciaActual,
                indiceLotesOrden = emptyMap(),
                errorIndiceLotes = null,
                errorRecepcion = null,
                mensajeError = null
            )
        }
        // El índice de lotes se carga ANTES de dibujar el panel: la recepción abre
        // con la verdad completa y nada de lo que el usuario escriba se pierde.
        val genCapturada = generacionContexto.get()
        viewModelScope.launch {
            val res = pedidoCompraRepository.cargarIndiceLotesDeProductos(pedido.items.map { it.productoId })
            if (generacionContexto.get() != genCapturada) {
                Log.w(TAG, "Índice de lotes descartado por cambio de sede")
                return@launch
            }
            _uiState.update { s ->
                // Escudo anti carrera: si el usuario ya cerró o abrió OTRA orden,
                // este resultado tardío se descarta (jamás contamina la recepción actual).
                if (s.pedidoParaRecepcionar?.id == pedido.id) {
                    res.fold(
                        onSuccess = { indice ->
                            s.copy(indiceLotesOrden = indice, errorIndiceLotes = null, cargandoIndiceRecepcion = false)
                        },
                        onFailure = { e ->
                            s.copy(indiceLotesOrden = emptyMap(), errorIndiceLotes = e.message ?: e.toString(), cargandoIndiceRecepcion = false)
                        }
                    )
                } else s
            }
        }
    }

    fun cerrarDialogoRecepcion() {
        if (_uiState.value.procesandoRecepcion) return
        _uiState.update {
            it.copy(
                pedidoParaRecepcionar = null,
                facturaRecepcionExistente = null,
                mostrarDialogoRecepcion = false,
                procesandoRecepcion = false,
                cargandoIndiceRecepcion = false,
                idRecepcionActiva = "",
                sucursalRecepcionActiva = "",
                farmaciaRecepcionActiva = "",
                indiceLotesOrden = emptyMap(),
                errorIndiceLotes = null,
                errorRecepcion = null
            )
        }
    }

    fun asentarRecepcionPedido(
        pedidoId: String,
        numeroFactura: String,
        condicionPago: String,
        fechaVencimientoPago: String,
        fechaEmisionPapel: String = "",
        montoFactura: Double,
        montoPagado: Double,
        metodoPago: String = "",
        pagosRecepcion: List<com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle> = emptyList(),
        saldoAFavorUsado: Double = 0.0,
        itemsRecepcion: List<com.app.administradorfarmadon.compras.datos.ItemRecepcionEntrega>,
        cerrarConAjuste: Boolean = false,
        notasActa: String = ""
    ) {
        // Candado síncrono: dos toques en CONFIRMAR jamás inician dos recepciones.
        if (_uiState.value.procesandoRecepcion) return

        // Captura de sede al momento del toque (R1): toda la recepción (stock,
        // kardex, factura, pedido) se asienta en la sede donde se abrió la orden.
        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        val sucursalApertura = _uiState.value.sucursalRecepcionActiva
        val farmaciaApertura = _uiState.value.farmaciaRecepcionActiva

        // 1F: Al confirmar: si la sucursal no es la misma con la que se abrió -> no se escribe nada.
        if ((sucursalApertura.isNotBlank() && sucursalApertura != sucursalCapturada) ||
            (farmaciaApertura.isNotBlank() && farmaciaApertura != farmaciaCapturada)) {
            _uiState.update {
                it.copy(
                    mostrarDialogoRecepcion = false,
                    pedidoParaRecepcionar = null,
                    facturaRecepcionExistente = null,
                    procesandoRecepcion = false,
                    idRecepcionActiva = "",
                    sucursalRecepcionActiva = "",
                    farmaciaRecepcionActiva = "",
                    mensajeError = "Cambiaste de sucursal; la recepción se invalidó y no se guardó nada."
                )
            }
            return
        }

        // 1C: El identificador de la recepción se crea al abrir el formulario y no cambia al reintentar.
        // Cada vez que abre una recepción nueva -> identificador nuevo.
        // Solo el mismo intento repetido se considera "ya estaba".
        val idIntento = _uiState.value.idRecepcionActiva.ifBlank {
            java.util.UUID.randomUUID().toString().also { nuevoId ->
                _uiState.update { it.copy(idRecepcionActiva = nuevoId) }
            }
        }

        // Bloqueo síncrono antes del launch (igual que abono y nota)
        _uiState.update { it.copy(procesandoRecepcion = true, errorRecepcion = null, mensajeError = null) }

        viewModelScope.launch {
            try {
                val usuarioEmail = SessionManager.email
                val res = pedidoCompraRepository.asentarRecepcionDirecta(
                    pedidoId = pedidoId,
                    numeroFactura = numeroFactura,
                    condicionPago = condicionPago,
                    fechaVencimientoPago = fechaVencimientoPago,
                    fechaEmisionPapel = fechaEmisionPapel,
                    montoFactura = montoFactura,
                    montoPagado = montoPagado,
                    metodoPago = metodoPago,
                    pagosRecepcion = pagosRecepcion,
                    saldoAFavorUsado = saldoAFavorUsado,
                    itemsRecepcion = itemsRecepcion,
                    cerrarConAjuste = cerrarConAjuste,
                    usuarioEmail = usuarioEmail,
                    usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Administración" },
                    idempotenciaId = idIntento,
                    notasActa = notasActa,
                    farmaciaIdParam = farmaciaCapturada,
                    sucursalIdParam = sucursalCapturada
                )

                res.fold(
                    onSuccess = {
                        val textoExito = if (cerrarConAjuste) {
                            " ¡Mercadería recibida con ajuste! La orden fue cerrada y trasladada al Historial. Stock y Factura $numeroFactura actualizados."
                        } else {
                            " ¡Mercadería recibida y asentada con éxito! Stock y Factura $numeroFactura actualizados."
                        }
                        _uiState.update {
                            it.copy(
                                procesandoRecepcion = false,
                                mostrarDialogoRecepcion = false,
                                pedidoParaRecepcionar = null,
                                facturaRecepcionExistente = null,
                                cargandoIndiceRecepcion = false,
                                idRecepcionActiva = "",
                                sucursalRecepcionActiva = "",
                                farmaciaRecepcionActiva = "",
                                indiceLotesOrden = emptyMap(),
                                errorRecepcion = null,
                                mensajeExito = textoExito
                            )
                        }
                    },
                    onFailure = { e ->
                        val msg = e.message ?: "Error desconocido al procesar la recepción"
                        val esConflictoConcurrente = msg.contains("CANCELADA", ignoreCase = true) ||
                                msg.contains("ya fue cerrada", ignoreCase = true) ||
                                msg.contains("ya fue RECIBIDA", ignoreCase = true) ||
                                msg.contains("no existe", ignoreCase = true) ||
                                msg.contains("no permite recibir", ignoreCase = true)

                        _uiState.update {
                            it.copy(
                                procesandoRecepcion = false,
                                mostrarDialogoRecepcion = if (esConflictoConcurrente) false else it.mostrarDialogoRecepcion,
                                pedidoParaRecepcionar = if (esConflictoConcurrente) null else it.pedidoParaRecepcionar,
                                facturaRecepcionExistente = if (esConflictoConcurrente) null else it.facturaRecepcionExistente,
                                cargandoIndiceRecepcion = if (esConflictoConcurrente) false else it.cargandoIndiceRecepcion,
                                idRecepcionActiva = if (esConflictoConcurrente) "" else it.idRecepcionActiva,
                                sucursalRecepcionActiva = if (esConflictoConcurrente) "" else it.sucursalRecepcionActiva,
                                farmaciaRecepcionActiva = if (esConflictoConcurrente) "" else it.farmaciaRecepcionActiva,
                                indiceLotesOrden = if (esConflictoConcurrente) emptyMap() else it.indiceLotesOrden,
                                errorRecepcion = if (esConflictoConcurrente) null else "No se pudo asentar la recepción: $msg",
                                mensajeError = if (esConflictoConcurrente) "No se pudo asentar la recepción: $msg" else null
                            )
                        }
                    }
                )
            } finally {
                _uiState.update { if (it.procesandoRecepcion) it.copy(procesandoRecepcion = false) else it }
            }
        }
    }

    fun cerrarOrdenConAjuste(
        pedidoId: String,
        motivo: String = "Quiebre de stock en proveedor",
        onResultado: ((Boolean, String) -> Unit)? = null
    ) {
        val orden = _uiState.value.pedidosGuardados.find { it.id == pedidoId }
        if (orden != null && !MaquinaEstadosPedido.puedeCerrarConAjuste(orden.estado, orden.totalEntregasFisicas)) {
            val msg = "No se puede cerrar con ajuste: la orden está en estado '${orden.estado}'."
            _uiState.update { it.copy(mensajeError = msg) }
            onResultado?.invoke(false, msg)
            return
        }
        if (!intentarAccionOrden("ajuste:$pedidoId")) {
            onResultado?.invoke(false, "Hay una acción en curso sobre esta orden.")
            return
        }
        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        viewModelScope.launch {
            try {
                pedidoCompraRepository.cerrarOrdenConAjuste(pedidoId, motivo, farmaciaCapturada, sucursalCapturada).fold(
                    onSuccess = {
                        val msg = "Orden cerrada con ajuste correctamente."
                        _uiState.update { it.copy(mensajeExito = msg) }
                        onResultado?.invoke(true, msg)
                    },
                    onFailure = { e ->
                        val msg = "Error al cerrar orden: ${e.message}"
                        _uiState.update { it.copy(mensajeError = msg) }
                        onResultado?.invoke(false, msg)
                    }
                )
            } finally {
                liberarAccionOrden("ajuste:$pedidoId")
            }
        }
    }

    fun descartarProductoDePedido(
        pedidoId: String,
        productoId: String,
        onResultado: ((Boolean, String) -> Unit)? = null
    ) {
        if (!intentarAccionOrden("descartar:$pedidoId:$productoId")) {
            onResultado?.invoke(false, "Hay una acción en curso sobre esta orden.")
            return
        }
        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        viewModelScope.launch {
            try {
                pedidoCompraRepository.descartarProductoDePedido(pedidoId, productoId, farmaciaCapturada, sucursalCapturada).fold(
                    onSuccess = { desenlace ->
                        val texto = when (desenlace) {
                            ResultadoDescarteProducto.ORDEN_CANCELADA ->
                                "Orden cancelada: ya no quedaba nada por pedir."
                            ResultadoDescarteProducto.LINEA_RETIRADA ->
                                "Producto retirado de la orden."
                            ResultadoDescarteProducto.FALTANTE_DESCARTADO ->
                                "Producto descartado del pedido por quiebre de stock."
                        }
                        _uiState.update { it.copy(mensajeExito = texto) }
                        onResultado?.invoke(true, texto)
                    },
                    onFailure = { e ->
                        val msg = "No se pudo descartar el producto: ${e.message}"
                        _uiState.update { it.copy(mensajeError = msg) }
                        onResultado?.invoke(false, msg)
                    }
                )
            } finally {
                liberarAccionOrden("descartar:$pedidoId:$productoId")
            }
        }
    }

    /**
     * Anexa el papel tardío a una orden que recibió S/C. Nace la deuda en Cuentas;
     * el stock no se mueve (ya entró). La pantalla se entera por las escuchas vivas.
     */
    fun anexarFacturaAOrden(
        pedidoId: String,
        numeroFactura: String,
        montoTotal: Double,
        condicionPago: String,
        fechaVencimientoPago: String = "",
        fechaEmisionPapel: String = ""
    ) {
        if (!intentarAccionOrden("anexar:$pedidoId")) {
            // El error va al DIÁLOGO (errorAnexarFactura), no al snackbar: si no,
            // el formulario se queda esperando un resultado que nunca llega.
            _uiState.update {
                it.copy(errorAnexarFactura = "Ya hay una acción en curso sobre esta orden. Espera un momento.")
            }
            return
        }
        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        viewModelScope.launch {
            _uiState.update { it.copy(anexandoFactura = true, errorAnexarFactura = null) }
            try {
                ingresoRepository.anexarFacturaAOrden(
                    pedidoId = pedidoId,
                    numeroFactura = numeroFactura,
                    montoTotal = montoTotal,
                    condicionPago = condicionPago,
                    fechaVencimientoPago = fechaVencimientoPago,
                    fechaEmisionPapel = fechaEmisionPapel,
                    usuarioEmail = SessionManager.email,
                    usuarioNombre = SessionManager.nombreUsuario,
                    farmaciaIdParam = farmaciaCapturada,
                    sucursalIdParam = sucursalCapturada
                ).fold(
                    onSuccess = {
                        val estadoCuenta = if (condicionPago.contains("Contado", ignoreCase = true)) {
                            "quedó PAGADA (ya se pagó al recibir la mercadería)"
                        } else {
                            "ya aparece en Cuentas por Pagar"
                        }
                        _uiState.update {
                            it.copy(
                                mensajeExito = "Factura $numeroFactura anexada: $estadoCuenta.",
                                errorAnexarFactura = null
                            )
                        }
                    },
                    onFailure = { e ->
                        // El error vive en el diálogo: lo escrito no se pierde (F1).
                        _uiState.update {
                            it.copy(errorAnexarFactura = e.message ?: "No se pudo anexar la factura.")
                        }
                    }
                )
            } finally {
                _uiState.update { it.copy(anexandoFactura = false) }
                liberarAccionOrden("anexar:$pedidoId")
            }
        }
    }

    fun limpiarPedidoProveedor(proveedorNombre: String, borrarServidor: Boolean = true) {
        // Optimismo inmediato: el panel vacía al instante y la red lo confirma.
        // borrarServidor=false: solo limpia la pantalla. Se usa tras un envío
        // exitoso, porque el consumo atómico YA retiró el borrador.
        intentoEnvioIds.remove(proveedorNombre)
        if (!borrarServidor) {
            val nuevoServidor = ultimoServidorCarrito.toMutableMap()
            nuevoServidor.remove(proveedorNombre)
            ultimoServidorCarrito = nuevoServidor
            _uiState.update { current ->
                val mapa = current.pedidosPorProveedor.toMutableMap()
                mapa.remove(proveedorNombre)
                current.copy(
                    pedidosPorProveedor = mapa,
                    proveedoresConTrabajoPendiente = proveedoresConTrabajoPendiente()
                )
            }
            return
        }
        intentarPurgarHuerfanos(forzar = true)
        // Vaciar manda por la única puerta: entra a la cola en orden (detrás de
        // los toques que ya iban en camino), la pantalla se vacía al instante y
        // el escritor lo confirma con reintento solo si falla. Nada resucita.
        colasCarrito.getOrPut(proveedorNombre) { mutableListOf() }.add(OpCarrito.Vaciar)
        _uiState.update { current ->
            current.copy(
                pedidosPorProveedor = construirCarritoMostrado(ultimoServidorCarrito),
                proveedoresConTrabajoPendiente = proveedoresConTrabajoPendiente()
            )
        }
        asegurarEscritor(proveedorNombre)
    }

    /**
     * Edición de un pedido REALIZADO con auditoría: guarda los cambios y registra
     * en la bitácora qué cambió, quién y cuándo. Solo se edita mientras el pedido
     * sigue sin mercadería recibida; una vez recibido, su historial vive en RECIBIDOS.
     */
    fun seleccionarProveedor(proveedorId: String) {
        proveedorSeleccionadoIdGuardado = proveedorId
        _uiState.update { it.copy(proveedorSeleccionadoId = proveedorId) }
        val prov = _uiState.value.proveedores.find { it.id == proveedorId }
        establecerProveedorAbiertoReposicion(prov?.nombre ?: proveedorId)
    }

    fun deseleccionarProveedorPorRetiroRemoto() {
        proveedorSeleccionadoIdGuardado = null
        establecerProveedorAbiertoReposicion(null)
        _uiState.update {
            it.copy(
                proveedorSeleccionadoId = null,
                mensajeInfo = "El proveedor ya no existe en el sistema."
            )
        }
    }

    fun vincularProductoAProveedor(
        productoId: String,
        proveedor: Proveedor,
        cantidadAPedir: Int = 0,
        onResultado: ((Result<Unit>) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val res = proveedorRepository.vincularProducto(productoId, proveedor.id, proveedor.nombre)
            res.fold(
                onSuccess = {
                    limpiarProductoDeOtrosCarritos(productoId, proveedor.nombre)
                    recargarInventarioSilencioso()
                    if (cantidadAPedir > 0) {
                        modificarCantidadPedirProveedor(proveedor.nombre, productoId, cantidadAPedir)
                        _uiState.update { it.copy(mensajeExito = "Producto afiliado a ${proveedor.nombre} y $cantidadAPedir und. agregadas al borrador de pedido.") }
                    } else {
                        _uiState.update { it.copy(mensajeExito = "Producto afiliado a ${proveedor.nombre}.") }
                    }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(mensajeError = "No se pudo afiliar el producto: ${e.message}") }
                }
            )
            onResultado?.invoke(res)
        }
    }

    fun desvincularProductoDeProveedor(productoId: String) {
        viewModelScope.launch {
            proveedorRepository.desvincularProducto(productoId).fold(
                onSuccess = {
                    limpiarProductoDeOtrosCarritos(productoId, null)
                    recargarInventarioSilencioso()
                    _uiState.update { it.copy(mensajeExito = "Producto desvinculado del proveedor.") }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(mensajeError = "No se pudo desvincular el producto: ${e.message}") }
                }
            )
        }
    }

    private fun limpiarProductoDeOtrosCarritos(productoId: String, proveedorExcluido: String?) {
        // Por la única puerta: entra como operación Quitar en orden (sale de
        // pantalla al instante y el escritor lo confirma). Jamás se cancela al
        // escritor ni se botan toques: eso resucitaba productos y duplicaba.
        val carritos = _uiState.value.pedidosPorProveedor
        var toco = false
        carritos.forEach { (provNombre, items) ->
            if (proveedorExcluido != null && provNombre.equals(proveedorExcluido, ignoreCase = true)) return@forEach
            if ((items[productoId] ?: 0) > 0) {
                colasCarrito.getOrPut(provNombre) { mutableListOf() }.add(OpCarrito.Quitar(productoId))
                toco = true
                asegurarEscritor(provNombre)
            }
        }
        if (toco) {
            _uiState.update { current ->
                current.copy(
                    pedidosPorProveedor = construirCarritoMostrado(ultimoServidorCarrito),
                    proveedoresConTrabajoPendiente = proveedoresConTrabajoPendiente()
                )
            }
        }
    }

    fun cobrarSaldoAFavor(proveedorId: String, monto: Double, documento: String, onComplete: (Result<Unit>) -> Unit) {
        if (!esUsuarioAutorizadoPlata) {
            _uiState.update { it.copy(mensajeError = "Solo el dueño o administración puede registrar egresos o cobros de saldo a favor.") }
            onComplete(Result.failure(IllegalStateException("Sin autorización de dinero/administración.")))
            return
        }
        registrarEgresoSaldoAFavor(
            proveedorId = proveedorId,
            monto = monto,
            tipo = SaldoAFavorOperacionesRepository.TIPO_COBRADO,
            documento = documento,
            motivo = "Cobro en efectivo del saldo a favor",
            onComplete = onComplete
        )
    }

    fun declararSaldoPerdido(proveedorId: String, monto: Double, motivo: String, onComplete: (Result<Unit>) -> Unit) {
        if (!esUsuarioAutorizadoPlata) {
            _uiState.update { it.copy(mensajeError = "Solo el dueño o administración puede declarar un saldo como perdido.") }
            onComplete(Result.failure(IllegalStateException("Sin autorización de dinero/administración.")))
            return
        }
        registrarEgresoSaldoAFavor(
            proveedorId = proveedorId,
            monto = monto,
            tipo = SaldoAFavorOperacionesRepository.TIPO_PERDIDO,
            documento = "",
            motivo = motivo,
            onComplete = onComplete
        )
    }

    /**
     * Único camino de egreso de saldo a favor (cobro o pérdida). Candado síncrono
     * ANTES del launch (dos toques jamás inician dos transacciones) + huella de
     * idempotencia: si el resultado se pierde y la persona reintenta con los mismos
     * datos, el servidor reconoce el egreso ya registrado y no lo duplica.
     */
    private fun registrarEgresoSaldoAFavor(
        proveedorId: String,
        monto: Double,
        tipo: String,
        documento: String,
        motivo: String,
        onComplete: (Result<Unit>) -> Unit
    ) {
        if (procesandoSaldoAFavor) return

        val huella = "$proveedorId|$tipo|$monto|$documento|$motivo"
        val idIntento = if (ultimoEgresoSaldoIntentoId.isNotBlank() && huellaUltimoEgresoSaldo == huella) {
            ultimoEgresoSaldoIntentoId
        } else {
            java.util.UUID.randomUUID().toString().also {
                ultimoEgresoSaldoIntentoId = it
                huellaUltimoEgresoSaldo = huella
            }
        }

        procesandoSaldoAFavor = true
        viewModelScope.launch {
            val res = SaldoAFavorOperacionesRepository().registrarEgresoSaldo(
                proveedorId = proveedorId,
                monto = monto,
                tipo = tipo,
                documento = documento,
                motivo = motivo,
                idempotenciaId = idIntento
            )
            procesandoSaldoAFavor = false
            onComplete(res)
        }
    }

    private var planReasignacion: Triple<String, String?, List<String>>? = null

    fun darDeBajaProveedor(
        proveedor: Proveedor,
        nuevoProveedor: Proveedor? = null,
        desvincularProductos: Boolean = false,
        onResult: (Boolean, String) -> Unit
    ) {
        if (_uiState.value.eliminandoProveedor) return
        _uiState.update { it.copy(eliminandoProveedor = true, mensajeError = null) }
        viewModelScope.launch {
            try {
                val clienteId = SessionManager.clienteIdGarantizado
                val sucursalId = SessionManager.sucursalIdEfectiva
                val usuarioEmail = SessionManager.email
                val usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Administración" }

                val productosIdsVinculados = _uiState.value.todosLosProductos
                    .filter { perteneceAProveedor(it, proveedor) }
                    .map { it.id }
                    .filter { it.isNotBlank() }
                    .distinct()

                planReasignacion = Triple(proveedor.id, nuevoProveedor?.id, productosIdsVinculados)

                // 1) PREFLIGHT SERVIDOR (C2): facturas pendientes por id+nombre, pedidos en curso, tieneBorradorConItems fail-closed.
                // Si bloquea: CERO movimientos + mensaje en diálogo.
                val preflight = proveedorRepository.validarPuedeDarDeBaja(
                    clienteId = clienteId,
                    sucursalId = sucursalId,
                    proveedorId = proveedor.id
                )
                if (preflight.isFailure) {
                    planReasignacion = null
                    val motivoBloqueo = preflight.exceptionOrNull()?.message ?: "El proveedor no puede ser archivado."
                    _uiState.update { it.copy(eliminandoProveedor = false, mensajeError = motivoBloqueo) }
                    onResult(false, motivoBloqueo)
                    return@launch
                }

                var seMovieronProductos = false

                // 2) SI PASA, MOVER PRODUCTOS
                if (nuevoProveedor != null && productosIdsVinculados.isNotEmpty()) {
                    val resAsignacion = proveedorRepository.asignarProveedorAProductos(
                        clienteId = clienteId,
                        sucursalId = sucursalId,
                        productosIds = productosIdsVinculados,
                        destino = nuevoProveedor,
                        motivo = "REASIGNACION_POR_BAJA",
                        usuarioEmail = usuarioEmail,
                        usuarioNombre = usuarioNombre
                    )
                    if (resAsignacion.isFailure) {
                        val rawMsg = resAsignacion.exceptionOrNull()?.message ?: "Error al reasignar productos."
                        val regex = Regex("(\\d+) de (\\d+)")
                        val match = regex.find(rawMsg)
                        val cantMovidos = match?.groupValues?.get(1)?.toIntOrNull() ?: 0
                        val msg = if (cantMovidos > 0) {
                            val rev = proveedorRepository.asignarProveedorAProductos(
                                clienteId = clienteId,
                                sucursalId = sucursalId,
                                productosIds = productosIdsVinculados.take(cantMovidos),
                                destino = proveedor,
                                motivo = "REVERSION_BAJA_FALLIDA",
                                usuarioEmail = usuarioEmail,
                                usuarioNombre = usuarioNombre
                            )
                            recargarInventarioSilencioso()
                            if (rev.isSuccess) {
                                "Falló la transferencia ($rawMsg). Se devolvieron los $cantMovidos producto(s) a '${proveedor.nombre}', reintenta."
                            } else {
                                val causaRev = rev.exceptionOrNull()?.message ?: "error de red"
                                "Falló la transferencia ($rawMsg) y no se pudo devolver ($causaRev). Reintenta a mano."
                            }
                        } else {
                            if (match != null) {
                                val (x, y) = match.destructured
                                "Se movieron $x de $y. Reintenta para terminar el resto."
                            } else rawMsg
                        }
                        planReasignacion = null
                        _uiState.update { it.copy(eliminandoProveedor = false, mensajeError = msg) }
                        onResult(false, msg)
                        return@launch
                    }
                    seMovieronProductos = true
                } else if (desvincularProductos && productosIdsVinculados.isNotEmpty()) {
                    val resDesvinculacion = proveedorRepository.asignarProveedorAProductos(
                        clienteId = clienteId,
                        sucursalId = sucursalId,
                        productosIds = productosIdsVinculados,
                        destino = null,
                        motivo = "DESVINCULACION_POR_BAJA",
                        usuarioEmail = usuarioEmail,
                        usuarioNombre = usuarioNombre
                    )
                    if (resDesvinculacion.isFailure) {
                        val rawMsg = resDesvinculacion.exceptionOrNull()?.message ?: "Error al desvincular productos."
                        val regex = Regex("(\\d+) de (\\d+)")
                        val match = regex.find(rawMsg)
                        val cantMovidos = match?.groupValues?.get(1)?.toIntOrNull() ?: 0
                        val msg = if (cantMovidos > 0) {
                            val rev = proveedorRepository.asignarProveedorAProductos(
                                clienteId = clienteId,
                                sucursalId = sucursalId,
                                productosIds = productosIdsVinculados.take(cantMovidos),
                                destino = proveedor,
                                motivo = "REVERSION_BAJA_FALLIDA",
                                usuarioEmail = usuarioEmail,
                                usuarioNombre = usuarioNombre
                            )
                            recargarInventarioSilencioso()
                            if (rev.isSuccess) {
                                "Falló la desvinculación ($rawMsg). Se devolvieron los $cantMovidos producto(s) a '${proveedor.nombre}', reintenta."
                            } else {
                                val causaRev = rev.exceptionOrNull()?.message ?: "error de red"
                                "Falló la desvinculación ($rawMsg) y no se pudo devolver ($causaRev). Reintenta a mano."
                            }
                        } else {
                            if (match != null) {
                                val (x, y) = match.destructured
                                "Se movieron $x de $y. Reintenta para terminar el resto."
                            } else rawMsg
                        }
                        planReasignacion = null
                        _uiState.update { it.copy(eliminandoProveedor = false, mensajeError = msg) }
                        onResult(false, msg)
                        return@launch
                    }
                    seMovieronProductos = true
                }

                // 3) EJECUTAR BAJA (re-valida en servidor antes de la transacción)
                val result = proveedorRepository.darDeBajaProveedor(
                    clienteId = clienteId,
                    sucursalId = sucursalId,
                    proveedorId = proveedor.id,
                    usuarioEmail = usuarioEmail
                )

                // 4) SI BAJA FALLA TRAS MOVER: revertir move al origen automáticamente (D2)
                if (result.isFailure) {
                    val errBaja = result.exceptionOrNull()?.message ?: "Error al dar de baja."
                    if (seMovieronProductos && productosIdsVinculados.isNotEmpty()) {
                        val rev = proveedorRepository.asignarProveedorAProductos(
                            clienteId = clienteId,
                            sucursalId = sucursalId,
                            productosIds = productosIdsVinculados,
                            destino = proveedor,
                            motivo = "REVERSION_BAJA_FALLIDA",
                            usuarioEmail = usuarioEmail,
                            usuarioNombre = usuarioNombre
                        )
                        recargarInventarioSilencioso()
                        planReasignacion = null
                        if (rev.isSuccess) {
                            val msgCompensado = "No se pudo archivar ($errBaja). Se devolvieron los productos a '${proveedor.nombre}', reintenta."
                            _uiState.update { it.copy(eliminandoProveedor = false, mensajeError = msgCompensado) }
                            onResult(false, msgCompensado)
                        } else {
                            val causaRev = rev.exceptionOrNull()?.message ?: "error de servidor"
                            val msgErrorReversion = "No se archivó y no se pudo devolver ($causaRev). Reabre y reintenta, nada quedó archivado."
                            _uiState.update { it.copy(eliminandoProveedor = false, mensajeError = msgErrorReversion) }
                            onResult(false, msgErrorReversion)
                        }
                    } else {
                        planReasignacion = null
                        val msgFalla = "No se pudo archivar a '${proveedor.nombre}': $errBaja"
                        _uiState.update { it.copy(eliminandoProveedor = false, mensajeError = msgFalla) }
                        recargarInventarioSilencioso()
                        onResult(false, msgFalla)
                    }
                    return@launch
                }

                planReasignacion = null
                limpiarProductoDeOtrosCarritos("", proveedor.nombre)
                recargarInventarioSilencioso()
                val msj = when {
                    nuevoProveedor != null && productosIdsVinculados.isNotEmpty() ->
                        "Proveedor '${proveedor.nombre}' archivado. Se transfirieron ${productosIdsVinculados.size} producto(s) a ${nuevoProveedor.nombre}."
                    desvincularProductos && productosIdsVinculados.isNotEmpty() ->
                        "Proveedor '${proveedor.nombre}' archivado y ${productosIdsVinculados.size} producto(s) desvinculado(s)."
                    else ->
                        "Proveedor '${proveedor.nombre}' archivado correctamente (productos conservados)."
                }
                _uiState.update {
                    it.copy(
                        eliminandoProveedor = false,
                        mensajeExito = msj
                    )
                }
                onResult(true, msj)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                planReasignacion = null
                val msg = e.message ?: "Error inesperado al dar de baja al proveedor."
                _uiState.update { it.copy(eliminandoProveedor = false, mensajeError = msg) }
                onResult(false, msg)
            }
        }
    }

    fun reactivarProveedor(
        proveedor: Proveedor,
        onResult: (Boolean, String) -> Unit
    ) {
        if (_uiState.value.eliminandoProveedor) return
        _uiState.update { it.copy(eliminandoProveedor = true, mensajeError = null) }
        viewModelScope.launch {
            try {
                val clienteId = SessionManager.clienteIdGarantizado
                val sucursalId = SessionManager.sucursalIdEfectiva
                val result = proveedorRepository.reactivarProveedor(
                    clienteId = clienteId,
                    sucursalId = sucursalId,
                    proveedorId = proveedor.id
                )
                result.onSuccess {
                    val msj = "Proveedor '${proveedor.nombre}' reactivado correctamente."
                    _uiState.update {
                        it.copy(
                            eliminandoProveedor = false,
                            mensajeExito = msj
                        )
                    }
                    onResult(true, msj)
                }.onFailure { e ->
                    val msg = e.message ?: "Error al reactivar el proveedor."
                    _uiState.update { it.copy(eliminandoProveedor = false, mensajeError = msg) }
                    onResult(false, msg)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val msg = e.message ?: "Error inesperado al reactivar el proveedor."
                _uiState.update { it.copy(eliminandoProveedor = false, mensajeError = msg) }
                onResult(false, msg)
            }
        }
    }

    fun migrarProductosLegadosCoincidencia(
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val clienteId = SessionManager.clienteIdGarantizado
                val sucursalId = SessionManager.sucursalIdEfectiva
                val provActivos = _uiState.value.proveedores.filter { it.activo }
                val productos = _uiState.value.todosLosProductos
                val res = proveedorRepository.vincularProductosLegadosPorCoincidenciaExacta(
                    clienteId = clienteId,
                    sucursalId = sucursalId,
                    productos = productos,
                    proveedoresActivos = provActivos,
                    usuarioEmail = SessionManager.email,
                    usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Administración" }
                )
                res.onSuccess { total ->
                    recargarInventarioSilencioso()
                    val msj = if (total > 0) "Se vincularon $total producto(s) legados por coincidencia exacta."
                              else "No se encontraron productos legados pendientes de vincular."
                    _uiState.update { it.copy(mensajeExito = msj) }
                    onResult(true, msj)
                }.onFailure { e ->
                    val msg = e.message ?: "Error al vincular productos legados."
                    _uiState.update { it.copy(mensajeError = msg) }
                    onResult(false, msg)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val msg = e.message ?: "Error inesperado en migración de productos legados."
                _uiState.update { it.copy(mensajeError = msg) }
                onResult(false, msg)
            }
        }
    }

    fun seleccionarFactura(facturaId: String) {
        facturaSeleccionadaIdGuardada = facturaId
        _uiState.update { it.copy(facturaSeleccionadaId = facturaId) }
    }

    fun deseleccionarFacturaPorRetiroRemoto() {
        facturaSeleccionadaIdGuardada = null
        _uiState.update {
            it.copy(
                facturaSeleccionadaId = null,
                mensajeInfo = "El comprobante ya no existe en el sistema."
            )
        }
    }

    fun setFiltroEstadoFactura(filtro: String) {
        filtroEstadoFacturaGuardada = filtro
        _uiState.update { it.copy(filtroEstadoFactura = filtro) }
    }

    fun abrirDialogoAbono(factura: FacturaCompra) {
        _uiState.update {
            it.copy(
                mostrarDialogoAbono = true,
                facturaParaAbonarId = factura.id,
                mensajeError = null
            )
        }
    }

    fun cerrarDialogoAbono() {
        if (_uiState.value.procesandoPago) return
        _uiState.update {
            it.copy(
                mostrarDialogoAbono = false,
                facturaParaAbonarId = null
            )
        }
    }

    fun registrarAbonoFactura(
        facturaId: String,
        monto: Double,
        metodoPago: String,
        numeroOperacion: String,
        pagos: List<com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle> = emptyList()
    ) {
        if (_uiState.value.procesandoPago) return
        if (!esUsuarioAutorizadoPlata) {
            _uiState.update { it.copy(mensajeError = "Solo el dueño o administración puede registrar abonos y pagos de facturas.") }
            return
        }

        // Captura de sede al momento del toque (R1): el abono se registra siempre
        // en la sucursal donde el usuario lo decidió.
        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva

        // G1: cada Confirmar del usuario nace como intento NUEVO (UUID propio).
        // El id solo se conserva en el intento en curso cuando la RED cortó con los
        // mismos datos: la huella desduplica el reintento de red, jamás decide que
        // un pago nuevo "ya estaba" ni traga un segundo abono legítimo.
        val huellaActual = huellaAbono(facturaId, monto, metodoPago, numeroOperacion, "", pagos)
        val idIntento = if (ultimoAbonoIntentoId.isNotBlank() && huellaUltimoAbono == huellaActual) {
            ultimoAbonoIntentoId
        } else {
            java.util.UUID.randomUUID().toString().also {
                ultimoAbonoIntentoId = it
                huellaUltimoAbono = huellaActual
            }
        }

        // Se marca antes de lanzar la corrutina: una segunda llamada inmediata
        // ve el estado ocupado y no inicia otro pago.
        _uiState.update {
            it.copy(procesandoPago = true, mensajeError = null, mensajeExito = null, mensajeInfo = null)
        }
        viewModelScope.launch {
            val usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Administración" }
            val usuarioEmail = SessionManager.email.ifBlank { "" }

            val res = facturaRepository.registrarAbono(
                facturaId = facturaId,
                monto = monto,
                metodoPago = metodoPago,
                numeroOperacion = numeroOperacion,
                pagos = pagos,
                usuarioNombre = usuarioNombre,
                usuarioEmail = usuarioEmail,
                notas = "",
                idempotenciaId = idIntento,
                farmaciaIdParam = farmaciaCapturada,
                sucursalIdParam = sucursalCapturada
            )

            res.fold(
                onSuccess = { aplicado ->
                    // Éxito o duplicado: el intento quedó resuelto; el próximo Confirmar es nuevo.
                    ultimoAbonoIntentoId = ""
                    huellaUltimoAbono = ""
                    if (aplicado) {
                        val montoStr = String.format(java.util.Locale.US, "%.2f", monto)
                        _uiState.update {
                            it.copy(
                                procesandoPago = false,
                                mostrarDialogoAbono = false,
                                facturaParaAbonarId = null,
                                mensajeExito = " Abono de ${SessionManager.monedaSimbolo.ifBlank { "S/" }} $montoStr registrado con éxito."
                            )
                        }
                    } else {
                        // El servidor confirmó que ese intento ya estaba: no es un éxito nuevo.
                        _uiState.update {
                            it.copy(
                                procesandoPago = false,
                                mostrarDialogoAbono = false,
                                facturaParaAbonarId = null,
                                mensajeInfo = "Ese pago ya estaba registrado; no se sumó de nuevo."
                            )
                        }
                    }
                },
                onFailure = { e ->
                    val detalle = e.message?.takeIf { it.isNotBlank() } ?: e.toString()
                    val esFallaDeConexion = esFallaDeRed(detalle)
                    if (!esFallaDeConexion) {
                        // Nunca se escribió: el intento no protege nada y se libera
                        // para que el próximo Confirmar del usuario sea uno nuevo.
                        ultimoAbonoIntentoId = ""
                        huellaUltimoAbono = ""
                    }
                    _uiState.update {
                        it.copy(
                            procesandoPago = false,
                            mensajeError = if (esFallaDeConexion) {
                                "Firebase no confirmó el abono por un problema de conexión. Reintenta el mismo pago; no se duplicará. Detalle: $detalle"
                            } else {
                                "No se pudo registrar el abono. Revisa el detalle antes de reintentar: $detalle"
                            }
                        )
                    }
                }
            )
        }
    }

    fun abrirDialogoProrroga(factura: FacturaCompra) {
        _uiState.update {
            it.copy(
                mostrarDialogoProrroga = true,
                facturaParaProrrogaId = factura.id,
                mensajeError = null
            )
        }
    }

    fun cerrarDialogoProrroga() {
        // Si hay una escritura de prórroga en vuelo, el diálogo no se cierra a medias.
        if (_uiState.value.procesandoProrroga) return
        _uiState.update {
            it.copy(
                mostrarDialogoProrroga = false,
                facturaParaProrrogaId = null,
                mensajeError = null
            )
        }
    }

    // ── ANULAR FACTURA (plan Anular Factura: papel + producto + plata, cerrados juntos) ──

    /** Regla de negocio de dinero (fail-closed): la define la puerta única de raíz. */
    val esUsuarioAutorizadoPlata: Boolean
        get() = com.app.administradorfarmadon.compartido.logica.PuertaDueno.puedeOperarDinero(SessionManager.rol)

    fun abrirDialogoAnularFactura(factura: FacturaCompra) {
        // Anular es acto terminal sobre dinero y stock: solo dueño/administración,
        // haya o no plata pagada. Un papel impago anulado por cualquiera también miente.
        if (!esUsuarioAutorizadoPlata) {
            _uiState.update {
                it.copy(mensajeError = "Solo el dueño o un encargado puede anular facturas. Pídele ayuda al dueño.")
            }
            return
        }
        _uiState.update {
            it.copy(
                mostrarDialogoAnulacion = true,
                facturaParaAnular = factura,
                procesandoAnulacion = false,
                cargandoLineasAnulacion = true,
                lineasAnulacion = emptyList(),
                mensajeError = null,
                errorAnulacion = null
            )
        }
        // Resumen EN VIVO: se lee el estante AHORA para mostrar entró/hoy/devuelve ANTES de confirmar.
        // La transacción final re-verifica atómicamente: si algo cambió mientras tanto, gana la tx.
        viewModelScope.launch {
            try {
                val lotesPorProducto = ingresoRepository.leerLotesDeProductos(factura.items.map { it.productoId })
                    ?: throw IllegalStateException("No se pudo leer el estante actual para comparar con la factura. Reintenta.")
                val lineas = factura.items.map { item ->
                    val lotes = lotesPorProducto[item.productoId]
                    val productoExiste = lotes != null
                    val loteRes = lotes?.let { FechaVencimientoHelper.resolverLote(it, item.loteNumero) }
                    val loteData = loteRes?.second as? Map<*, *>
                    val hoy = ((loteData?.get("cantidad") as? Number)?.toDouble() ?: 0.0).coerceAtLeast(0.0)
                    val devuelve = kotlin.math.min(item.cantidadTotal, hoy)
                    LineaAnulacionVista(
                        productoId = item.productoId,
                        productoNombre = item.productoNombre,
                        loteNumero = item.loteNumero,
                        vencimiento = loteData?.get("vencimiento") as? String ?: item.vencimiento,
                        entro = item.cantidadTotal,
                        hoy = hoy,
                        devuelve = devuelve,
                        noVuelve = (item.cantidadTotal - devuelve).coerceAtLeast(0.0),
                        loteExiste = loteRes != null,
                        productoExiste = productoExiste
                    )
                }
                _uiState.update { it.copy(cargandoLineasAnulacion = false, lineasAnulacion = lineas) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.update {
                    it.copy(
                        cargandoLineasAnulacion = false,
                        mostrarDialogoAnulacion = false,
                        facturaParaAnular = null,
                        mensajeError = "No se pudo leer el inventario actual para comparar con la factura: ${e.message}"
                    )
                }
            }
        }
    }

    fun cerrarDialogoAnularFactura() {
        if (_uiState.value.procesandoAnulacion) return
        _uiState.update {
            it.copy(
                mostrarDialogoAnulacion = false,
                facturaParaAnular = null,
                lineasAnulacion = emptyList(),
                errorAnulacion = null
            )
        }
    }

    fun confirmarAnulacionFactura(
        motivo: String,
        respuestaPlata: String?,
        metodoDevolucion: String? = null,
        referenciaDevolucion: String? = null,
        conDevolucion: Boolean = true
    ) {
        val factura = _uiState.value.facturaParaAnular ?: return
        if (_uiState.value.procesandoAnulacion) return
        // Doble candado: aunque el diálogo se abriera por otro camino, sin dueño no pasa.
        if (!esUsuarioAutorizadoPlata) {
            _uiState.update { it.copy(mensajeError = "Solo el dueño o administración puede anular facturas.") }
            return
        }
        if (factura.esAnulada) {
            _uiState.update { it.copy(errorAnulacion = "Esta factura ya fue anulada por otro usuario. Nada cambió.") }
            return
        }
        val plata = factura.plataPagadaEnFactura
        // Lo ya devuelto por notas no se decide dos veces (misma regla que la
        // pantalla y que el servidor: solo el resto está en juego).
        val yaAcreditadoVm = saldoYaAcreditadoPorNotas(
            _uiState.value.proveedores.firstOrNull { it.id == factura.proveedorId }, factura.id
        )
        val plataADecidirVm = (plata - yaAcreditadoVm).coerceAtLeast(0.0)
        if (plataADecidirVm > 0.01) {
            if (!esUsuarioAutorizadoPlata) {
                _uiState.update { it.copy(errorAnulacion = "Solo el dueño o administración puede anular una factura con dinero ya pagado. Pídele ayuda a un usuario de administración.") }
                return
            }
            if (respuestaPlata == null) {
                _uiState.update { it.copy(errorAnulacion = "Indica qué pasa con el dinero ya pagado: saldo a favor, devolución recibida o pérdida. La plata no puede quedar a medias.") }
                return
            }
            if (respuestaPlata == "DEVOLUCION_RECIBIDA" && metodoDevolucion.isNullOrBlank()) {
                _uiState.update { it.copy(errorAnulacion = "Indica en qué te devolvieron el dinero (efectivo, transferencia, cheque u otro).") }
                return
            }
        }
        // Captura de sede al momento del toque (R1): la anulación escribe en la sede donde se decidió.
        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        viewModelScope.launch {
            _uiState.update { it.copy(procesandoAnulacion = true, mensajeError = null, errorAnulacion = null) }
            val res = ingresoRepository.anularFactura(
                facturaId = factura.id,
                motivo = motivo,
                conDevolucion = conDevolucion,
                usuarioEmail = SessionManager.email,
                usuarioNombre = SessionManager.nombreUsuario,
                respuestaPlata = respuestaPlata ?: "",
                metodoDevolucion = metodoDevolucion.orEmpty(),
                referenciaDevolucion = referenciaDevolucion.orEmpty(),
                farmaciaIdParam = farmaciaCapturada,
                sucursalIdParam = sucursalCapturada
            )
            res.fold(
                onSuccess = { resAnulacion ->
                    val recordatorioCaja = if (respuestaPlata == "DEVOLUCION_RECIBIDA" &&
                        (metodoDevolucion ?: "").equals("Efectivo", ignoreCase = true)
                    ) {
                        " Registra el INGRESO en Caja para que el arqueo cuadre."
                    } else ""
                    val numFact = factura.numeroFactura.ifBlank { "sin número" }
                    val mensajeDevolucion = if (conDevolucion) {
                        if (resAnulacion.totalDevueltoFisico <= 0.001 && resAnulacion.totalYaVendido > 0.001) {
                            "Se anuló la factura pero no se devolvió stock al proveedor porque las ${resAnulacion.totalYaVendido.toInt()} unidades ya fueron vendidas.$recordatorioCaja"
                        } else if (resAnulacion.totalYaVendido > 0.001) {
                            "Factura $numFact anulada. Se devolvieron ${resAnulacion.totalDevueltoFisico.toInt()} unidades al proveedor (${resAnulacion.totalYaVendido.toInt()} ya vendidas en mostrador se quedaron).$recordatorioCaja"
                        } else {
                            "Factura $numFact anulada. El papel, el estante y la plata quedaron escritos.$recordatorioCaja"
                        }
                    } else {
                        "Factura $numFact anulada. El papel y la plata quedaron escritos (sin devolución física).$recordatorioCaja"
                    }
                    _uiState.update {
                        it.copy(
                            procesandoAnulacion = false,
                            mostrarDialogoAnulacion = false,
                            facturaParaAnular = null,
                            lineasAnulacion = emptyList(),
                            errorAnulacion = null,
                            mensajeExito = mensajeDevolucion
                        )
                    }
                },
                onFailure = { e ->
                    val detalle = e.message ?: "No se pudo anular la factura."
                    if (detalle.contains("ya está anulada", true)) {
                        // La primera operación sí llegó a Firebase y la respuesta se perdió:
                        // "ya está anulada" significa éxito, no error. Se cierra sin duplicar nada.
                        _uiState.update {
                            it.copy(
                                procesandoAnulacion = false,
                                mostrarDialogoAnulacion = false,
                                facturaParaAnular = null,
                                lineasAnulacion = emptyList(),
                                errorAnulacion = null,
                                mensajeExito = "La factura ya había sido anulada (por esta operación o por otro usuario). Nada cambió."
                            )
                        }
                    } else {
                        _uiState.update { it.copy(procesandoAnulacion = false, errorAnulacion = detalle) }
                    }
                }
            )
        }
    }

    fun prorrogarVencimientoFactura(facturaId: String, nuevaFechaVencimiento: String) {
        // Candado síncrono: dos toques jamás lanzan dos escrituras de fecha.
        if (_uiState.value.procesandoProrroga) return
        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        _uiState.update { it.copy(procesandoProrroga = true, mensajeError = null) }
        viewModelScope.launch {
            val res = facturaRepository.prorrogarVencimiento(facturaId, nuevaFechaVencimiento, farmaciaCapturada, sucursalCapturada)
            res.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            procesandoProrroga = false,
                            mostrarDialogoProrroga = false,
                            facturaParaProrrogaId = null,
                            mensajeExito = " Fecha de vencimiento prorrogada a $nuevaFechaVencimiento."
                        )
                    }
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(
                            procesandoProrroga = false,
                            mensajeError = e.message ?: "Error al prorrogar vencimiento. La fecha anterior sigue intacta."
                        )
                    }
                }
            )
        }
    }

    // ── NOTA DE CRÉDITO / AJUSTE DE FACTURA: el papel se reduce con documento, jamás en silencio ──
    fun abrirDialogoNotaCredito(factura: FacturaCompra) {
        _uiState.update {
            it.copy(
                mostrarDialogoNotaCredito = true,
                facturaParaNotaCreditoId = factura.id,
                mensajeError = null,
                errorNotaCredito = null
            )
        }
    }

    fun cerrarDialogoNotaCredito() {
        if (_uiState.value.procesandoNotaCredito) return
        _uiState.update {
            it.copy(
                mostrarDialogoNotaCredito = false,
                facturaParaNotaCreditoId = null,
                errorNotaCredito = null
            )
        }
    }

    fun registrarNotaCredito(
        facturaId: String,
        numeroDocumento: String,
        monto: Double,
        motivo: String,
        salidaProductoId: String = "",
        salidaProductoNombre: String = "",
        salidaLote: String = "",
        salidaCantidad: Double = 0.0
    ) {
        if (_uiState.value.procesandoNotaCredito) return
        if (!esUsuarioAutorizadoPlata) {
            _uiState.update {
                it.copy(errorNotaCredito = "Solo el dueño o administración puede registrar notas de crédito. Pídele ayuda a un usuario de administración.")
            }
            return
        }

        // G2: la huella cubre también el puente de stock (producto + lote + cantidad).
        // Cada Confirmar nace como intento nuevo; el id solo se conserva si la RED
        // cortó con los mismos datos (reintento del mismo intento, no otro lote).
        val huellaActual = huellaNotaCredito(
            facturaId, numeroDocumento, monto, motivo, salidaProductoId, salidaLote, salidaCantidad
        )
        val idIntento = if (ultimoNotaIntentoId.isNotBlank() && huellaUltimoNota == huellaActual) {
            ultimoNotaIntentoId
        } else {
            java.util.UUID.randomUUID().toString().also {
                ultimoNotaIntentoId = it
                huellaUltimoNota = huellaActual
            }
        }

        _uiState.update {
            it.copy(
                procesandoNotaCredito = true,
                mensajeError = null,
                mensajeExito = null,
                mensajeInfo = null,
                errorNotaCredito = null
            )
        }
        // Captura de sede al momento del toque (R1).
        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        viewModelScope.launch {
            val usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Administración" }
            val usuarioEmail = SessionManager.email
            val res = facturaRepository.registrarNotaCredito(
                facturaId = facturaId,
                numeroDocumento = numeroDocumento,
                monto = monto,
                motivo = motivo,
                usuarioNombre = usuarioNombre,
                usuarioEmail = usuarioEmail,
                idempotenciaId = idIntento,
                farmaciaIdParam = farmaciaCapturada,
                sucursalIdParam = sucursalCapturada,
                salidaProductoId = salidaProductoId,
                salidaProductoNombre = salidaProductoNombre,
                salidaLote = salidaLote,
                salidaCantidad = salidaCantidad
            )
            res.fold(
                onSuccess = { aplicado ->
                    // Resuelto (aplicada o ya estaba): el próximo Confirmar es un intento nuevo.
                    ultimoNotaIntentoId = ""
                    huellaUltimoNota = ""
                    if (aplicado) {
                        // Solo lo que el servidor confirmó: si hubo salida, ese lote SÍ se movió.
                        val montoStr = String.format(java.util.Locale.US, "%.2f", monto)
                        val extraStock = if (salidaCantidad > 0.0) " Salieron $salidaCantidad und. del lote $salidaLote." else ""
                        _uiState.update {
                            it.copy(
                                procesandoNotaCredito = false,
                                mostrarDialogoNotaCredito = false,
                                facturaParaNotaCreditoId = null,
                                errorNotaCredito = null,
                                mensajeExito = "Nota de crédito $numeroDocumento por ${SessionManager.monedaSimbolo.ifBlank { "S/" }} $montoStr registrada.$extraStock"
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                procesandoNotaCredito = false,
                                mostrarDialogoNotaCredito = false,
                                facturaParaNotaCreditoId = null,
                                errorNotaCredito = null,
                                mensajeInfo = "La nota de crédito $numeroDocumento ya estaba registrada; no se aplicó de nuevo."
                            )
                        }
                    }
                },
                onFailure = { e ->
                    val detalle = e.message?.takeIf { it.isNotBlank() } ?: e.toString()
                    if (!esFallaDeRed(detalle)) {
                        // Nunca se escribió: libera el intento para que el próximo Confirmar sea nuevo.
                        ultimoNotaIntentoId = ""
                        huellaUltimoNota = ""
                    }
                    _uiState.update {
                        it.copy(
                            procesandoNotaCredito = false,
                            errorNotaCredito = "No se pudo registrar la nota de crédito: $detalle"
                        )
                    }
                }
            )
        }
    }

    fun abrirDialogoCrearProveedor() {
        _uiState.update { it.copy(mostrarDialogoProveedor = true, proveedorEditando = null) }
    }

    fun abrirDialogoEditarProveedor(proveedor: Proveedor) {
        _uiState.update { it.copy(mostrarDialogoProveedor = true, proveedorEditando = proveedor) }
    }

    fun cerrarDialogoProveedor() {
        if (_uiState.value.guardandoProveedor) return
        _uiState.update {
            it.copy(
                mostrarDialogoProveedor = false,
                proveedorEditando = null,
                errorGuardadoProveedor = null
            )
        }
    }

    fun cerrarDialogoErrorEnvio() {
        _uiState.update { it.copy(dialogoErrorEnvio = null) }
    }

    fun guardarProveedor(
        nombre: String,
        idFiscal: String,
        contacto: String,
        telefono: String,
        email: String,
        direccion: String,
        montoMinimo: Double = 0.0
    ) {
        val nombreTrim = nombre.trim()
        if (nombreTrim.isBlank()) {
            _uiState.update { it.copy(errorGuardadoProveedor = "El nombre o razón social del proveedor es obligatorio.") }
            return
        }

        if (_uiState.value.guardandoProveedor) return

        val editando = _uiState.value.proveedorEditando
        val yaExisteNombre = _uiState.value.proveedores.any {
            it.id != editando?.id && it.nombre.trim().equals(nombreTrim, ignoreCase = true)
        }
        if (yaExisteNombre) {
            _uiState.update { it.copy(errorGuardadoProveedor = "Ya existe un proveedor con el nombre '$nombreTrim'.") }
            return
        }

        // Renombrar con borrador vivo lo dejaría zombi (el borrador vive bajo el
        // nombre viejo): se envía o se vacía primero. Se ve dentro del diálogo.
        val nombrePrevio = editando?.nombre?.trim().orEmpty()
        if (editando != null && nombrePrevio.isNotBlank() && !nombreTrim.equals(nombrePrevio, ignoreCase = true)) {
            val llavesPrevias = clavesCarritoGrupo(nombrePrevio, editando)
            val hayBorrador = llavesPrevias.any { k -> _uiState.value.pedidosPorProveedor[k]?.values?.any { it > 0 } == true }
            if (hayBorrador) {
                _uiState.update {
                    it.copy(errorGuardadoProveedor = "Envía o vacía el pedido en curso de '$nombrePrevio' antes de cambiarle el nombre: el borrador vive bajo ese nombre.")
                }
                return
            }
        }
        val montoLimpio = if (montoMinimo < 0.0) 0.0 else montoMinimo
        val esEdicion = editando != null
        val proveedorAGuardar = Proveedor(
            id = editando?.id ?: "",
            nombre = nombreTrim,
            idFiscal = idFiscal.trim(),
            contacto = contacto.trim(),
            telefono = telefono.trim(),
            email = email.trim(),
            direccion = direccion.trim(),
            montoMinimoPedido = montoLimpio
        )

        _uiState.update {
            it.copy(
                guardandoProveedor = true,
                errorGuardadoProveedor = null,
                mensajeError = null,
                mensajeExito = null
            )
        }

        viewModelScope.launch {
            val clienteId = SessionManager.clienteIdGarantizado
            val sucursalId = SessionManager.sucursalIdEfectiva
            val provId = editando?.id.orEmpty()
            if (editando != null && nombrePrevio.isNotBlank() && !nombreTrim.equals(nombrePrevio, ignoreCase = true)) {
                val checkServidor: Boolean = try {
                    proveedorRepository.tieneBorradorConItems(clienteId, sucursalId, provId, nombrePrevio)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    Log.w(TAG, "Error verificando borrador en servidor para renombramiento de '$nombrePrevio' (fail-closed): ${e.message}", e)
                    true
                } // fail-closed: ante duda, frenar
                if (checkServidor) {
                    _uiState.update {
                        it.copy(
                            guardandoProveedor = false,
                            errorGuardadoProveedor = "Envía o vacía el pedido en curso de '$nombrePrevio' antes de cambiarle el nombre: el borrador vive bajo ese nombre."
                        )
                    }
                    return@launch
                }
            }

            val res = proveedorRepository.registrarOActualizarProveedor(proveedorAGuardar)
            if (res.isSuccess) {
                _uiState.update {
                    it.copy(
                        guardandoProveedor = false,
                        mostrarDialogoProveedor = false,
                        proveedorEditando = null,
                        mensajeExito = "Proveedor \"${proveedorAGuardar.nombre}\" guardado correctamente."
                    )
                }
            } else {
                val errorMsg = res.exceptionOrNull()?.message ?: "Error al guardar el proveedor."
                _uiState.update {
                    it.copy(
                        guardandoProveedor = false,
                        // El error se ve DENTRO del diálogo, en el lugar del bloqueo (R3):
                        // el snackbar quedaría tapado por el diálogo y el fallo sería silencioso.
                        errorGuardadoProveedor = errorMsg,
                        mensajeError = if (!it.mostrarDialogoProveedor) errorMsg else it.mensajeError
                    )
                }
            }
        }
    }

    /** La pantalla ya cerró el detalle del proveedor enviado: se consume el evento. */
    fun consumirEnvioExitoso() {
        _uiState.update {
            it.copy(
                envioExitosoProveedor = null,
                unidadesExitoEnvio = 0,
                envioExitosoNumeroOrden = null,
                envioExitosoEstado = null
            )
        }
    }

    /** Cada mensaje se consume SOLO después de mostrarse: jamás se pierde uno en silencio. */
    fun consumirMensajeExito() {
        _uiState.update { it.copy(mensajeExito = null) }
    }

    /** Aviso neutro para cierres por cambios de otra terminal (no es error). */
    fun avisarContextoVencido(texto: String) {
        _uiState.update { it.copy(mensajeInfo = texto) }
    }

    fun consumirMensajeInfo() {
        _uiState.update { it.copy(mensajeInfo = null) }
    }

    fun consumirMensajeError() {
        _uiState.update { it.copy(mensajeError = null) }
    }

    override fun onCleared() {
        super.onCleared()
        sucursalObserverJob?.cancel()
        escuchasJobs.forEach { it.cancel() }
        escuchasJobs.clear()
        jobEscuchaProveedorAbierto?.cancel()
        jobEscuchaProveedorAbierto = null
        proveedorAbiertoActual = null
        escritores.values.toList().forEach { it.cancel() }
        escritores.clear()
        colasCarrito.clear()
        enVueloPorProveedor.clear()
        baseAntesEnVueloPorProveedor.clear()
    }
}
