package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.logica.AlertaVencimiento
import com.app.administradorfarmadon.inventario.compartido.logica.RotacionStockHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.ProductoDetalleLecturaRepository
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.ResultadoInfoEliminacion
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.LotesOperacionesRepository
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.PreciosEtiquetasRepository
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.CampoConfiguracion
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import com.app.administradorfarmadon.inventario.compartido.logica.PerfTracker
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.google.firebase.auth.FirebaseAuth
import com.app.administradorfarmadon.compras.casos.AplicarCanjeProducto
import com.app.administradorfarmadon.compras.casos.AplicarCorreccionIngresoDirecto
import com.app.administradorfarmadon.compras.casos.AplicarDevolucionProveedor
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.UUID

class ProductDetailViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val lecturaRepo = ProductoDetalleLecturaRepository()
    private val lotesRepo = LotesOperacionesRepository()
    private val preciosRepo = PreciosEtiquetasRepository()
    private val aplicarDevolucion = AplicarDevolucionProveedor()
    private val aplicarCorreccionIngreso = AplicarCorreccionIngresoDirecto()
    private val aplicarCanje = AplicarCanjeProducto()
    private var productJob: Job? = null
    private var movementsJob: Job? = null
    // Historial del Kardex: UN solo observable por flujo (R25). El flujo de
    // movimientos lo escribe; la ficha jamás guarda una copia paralela.
    var movements by mutableStateOf<List<MovimientoInventario>>(emptyList())
        private set
    /** Bandera de carga del historial de movimientos para evitar parpadeos analíticos (R3 / R11). */
    var movimientosCargando by mutableStateOf(true)
        private set
    private var movimientosLimit: Long = 200

    // ── Ventana real de 30 días: Analítica y Mermas (R3) ──
    // El Kardex sigue paginando 200 filas; estas dos pestañas miran el MES y no
    // "lo que quepa en 200 filas". Es un flujo aparte, encendido solo cuando la
    // persona abre una de esas dos pestañas (F11: ni una lectura de más).
    /** Movimientos reales del mes, leídos por fecha y no por tope de filas. */
    var movimientosVentana by mutableStateOf<List<MovimientoInventario>>(emptyList())
        private set
    /** Verdadero mientras llega la ventana del mes. */
    var ventanaCargando by mutableStateOf(false)
        private set
    /** Verdadero si el tope de seguridad recortó el mes: se dice, nunca se calla. */
    var ventanaTruncada by mutableStateOf(false)
        private set
    /** Causa real si el mes no se pudo leer (R28/F6): jamás un mes falso en cero. */
    var ventanaError by mutableStateOf<String?>(null)
        private set
    private var ventanaJob: Job? = null
    private var ventanaProductoId: String? = null

    private data class OperacionPendiente(val idem: String, val clave: String)
    private var devolucionPendiente: OperacionPendiente? = null
    private var canjePendiente: OperacionPendiente? = null
    private var anularPendiente: OperacionPendiente? = null
    private var bloqueoPendiente: OperacionPendiente? = null
    private var correccionPendiente: OperacionPendiente? = null
    private var prioridadPendiente: OperacionPendiente? = null
    /**
     * Ticket del guardado de precios que aún no se confirmó (R9).
     *
     * Si el internet parpadea justo después de que Firebase aplicó el cambio,
     * el reintento debe ser la MISMA operación: mismo ticket, el servidor
     * reconoce que ya aterrizó y responde éxito sin duplicar el Kardex ni
     * acusar falsamente a "otro usuario". Al confirmarse se suelta, para que
     * un guardado nuevo (aunque sea con los mismos precios) sea una operación
     * nueva y el servidor vuelva a validar la verdad vigente.
     */
    private var preciosPendiente: OperacionPendiente? = null

    private fun idemPara(clave: String, pendiente: OperacionPendiente?): OperacionPendiente =
        if (pendiente?.clave == clave) pendiente else OperacionPendiente(UUID.randomUUID().toString(), clave)

    var uiState by mutableStateOf<ProductDetailState>(ProductDetailState.Loading)
        private set
    var infoEliminacion by mutableStateOf<ProductoDetalleLecturaRepository.InfoEliminacion?>(null)
        private set
    /** Producto al que pertenece [infoEliminacion]: el cartel jamás se pega a otro (lote9-2). */
    var infoEliminacionProductoId by mutableStateOf("")
        private set
    var kardexError by mutableStateOf<String?>(null)
        private set
    /** Aviso de éxito o fallo que sobrevive al giro; la persona lo cierra (lote9-1,7). */
    var avisoOperacion by mutableStateOf<AvisoOperacion?>(null)
        private set
    /**
     * Candado único de operaciones en curso (R25, lote9-4).
     *
     * Cada función se protege con su bandera: si un segundo toque llega
     * mientras está en curso, se ignora porque la operación ya partió. No hay
     * gemelas privadas: esta es la única fuente del candado.
     */
    var operacionesEnCurso by mutableStateOf(OperacionesEnCurso())
        private set
    /** Verdadero mientras el Kardex puede traer más páginas (lote9-5). */
    var kardexHayMas by mutableStateOf(true)
        private set
    /** Verdadero mientras se trae la siguiente página del Kardex (lote9-5). */
    var kardexCargandoMas by mutableStateOf(false)
        private set
    /** Cursor simple: fecha más vieja ya vista en el Kardex (lote9-5). */
    var kardexCursorFechaMs by mutableStateOf<Long?>(null)
        private set

    private var currentLoadedProductId: String = ""

    /**
     * Publica un aviso informativo que sobrevive al giro (lote9-1, R25/UDF).
     *
     * Única puerta de avisos no-error: las operaciones la usan por dentro y
     * la pantalla solo para lo que nace en ella (lote agotado).
     *
     * @param mensaje Texto en palabras de persona.
     */
    fun publicarAviso(mensaje: String) {
        avisoOperacion = AvisoOperacion(mensaje = mensaje, esError = false)
    }

    /**
     * Traduce un fallo y lo guarda en el estado (lote9-1,8).
     *
     * Usa al dueño único [TraductorErroresHumanos]: cero crudo en inglés.
     *
     * @param error Falla tal como llegó.
     * @param accion Qué se intentaba, en infinitivo.
     */
    private fun publicarError(error: Throwable?, accion: String) {
        avisoOperacion = AvisoOperacion(
            mensaje = TraductorErroresHumanos.traducir(error, accion).texto(),
            esError = true
        )
    }

    /**
     * Limpia el aviso cuando la persona lo cierra (lote9-7).
     */
    fun limpiarAvisoOperacion() {
        avisoOperacion = null
    }

    /**
     * Limpia el error del Kardex tras mostrarlo o reintentar (lote9-3).
     */
    fun limpiarErrorKardex() {
        kardexError = null
    }

    /**
     * Limpia el cartel de borrado y su producto atado (lote9-2).
     */
    fun limpiarInfoEliminacion() {
        infoEliminacion = null
        infoEliminacionProductoId = ""
    }

    /**
     * Carga quién borró el producto distinguiendo red fallida de sin ficha (R19).
     *
     * Con ficha la guarda atada a SU producto; sin ficha limpia el cartel;
     * con la red fallida publica la causa con su siguiente paso en vez de
     * tragarla en un nulo silencioso.
     *
     * @param clienteId Farmacia activa.
     * @param productId Producto borrado.
     */
    private suspend fun cargarInfoEliminacionDistinguida(clienteId: String, productId: String) {
        when (val r = lecturaRepo.obtenerInfoEliminacionDetallada(clienteId, productId)) {
            is ResultadoInfoEliminacion.Encontrada -> {
                if (currentLoadedProductId == productId) {
                    infoEliminacion = r.info
                    infoEliminacionProductoId = productId
                }
            }
            is ResultadoInfoEliminacion.SinInfo -> {
                if (currentLoadedProductId == productId) {
                    infoEliminacion = null
                    infoEliminacionProductoId = productId
                }
            }
            is ResultadoInfoEliminacion.ErrorRed -> {
                if (currentLoadedProductId == productId) {
                    publicarError(r.causa, "averiguar quién lo borró")
                }
            }
        }
    }

    /**
     * Fija la carga del Kardex en sus dos formas (R25).
     *
     * La pantalla mira [kardexCargandoMas] y el candado mira su bandera: este
     * es el único escritor de ambas, así jamás discrepan.
     *
     * @param enCurso Verdadero mientras se trae una página.
     */
    private fun fijarCargaKardex(enCurso: Boolean) {
        kardexCargandoMas = enCurso
        operacionesEnCurso = operacionesEnCurso.copy(cargandoMasKardex = enCurso)
    }

    /**
     * Carga la ficha y su historial, limpiando lo ajeno (lote9-2,3).
     *
     * Al cambiar de producto limpia aviso, error del Kardex, cartel de
     * borrado y paginación para que nada viejo parpadee aquí.
     *
     * @param productId Producto pedido.
     */
    fun loadProduct(productId: String) {
        val isPrivileged = com.app.administradorfarmadon.compartido.logica.PuertaDueno.puedeOperarDinero(SessionManager.rol)
        val clienteId = SessionManager.clienteIdGarantizado

        if (clienteId.isBlank()) {
            uiState = ProductDetailState.Error("No hay una farmacia activa. Vuelve a iniciar sesión.")
            return
        }

        if (currentLoadedProductId != productId) {
            currentLoadedProductId = productId
            movimientosLimit = 200
            // Producto nuevo, historial nuevo: el Kardex ajeno no parpadea aquí.
            movements = emptyList()
            movimientosCargando = true
            limpiarInfoEliminacion()
            limpiarErrorKardex()
            limpiarAvisoOperacion()
            kardexHayMas = true
            fijarCargaKardex(false)
            kardexCursorFechaMs = null
            // La ventana del mes también es de ESTE producto: se apaga y se
            // vuelve a pedir cuando la persona abra Analítica o Mermas. Queda
            // en espera declarada: un mes que aún no se leyó no es un mes en cero.
            detenerVentanaAnalitica()
            ventanaCargando = true
        }

        productJob?.cancel()
        limpiarErrorKardex()

        // 1. Si el estado anterior es de otro producto (incluido borrado), limpiarlo de inmediato —” evita parpadeo de "ELIMINADO" en producto ajeno
        val prev = uiState
        if (prev is ProductDetailState.Success && prev.product.indice != productId) {
            uiState = ProductDetailState.Loading
            // Limpiar caché stale del producto anterior
            if (PerfTracker.cachedDetailProduct?.indice != productId) {
                PerfTracker.cachedDetailProduct = null
            }
        }
        // 2. Si tenemos el producto precargado en memoria (0ms de latencia), mostrarlo de inmediato
        val cached = PerfTracker.cachedDetailProduct
        if (cached != null && cached.indice == productId) {
            uiState = ProductDetailState.Success(
                product = cached,
                isPrivileged = isPrivileged
            )
        } else {
            val current = uiState
            if (current !is ProductDetailState.Success || current.product.indice != productId) {
                uiState = ProductDetailState.Loading
            }
        }

        productJob = viewModelScope.launch {
            try {
                lecturaRepo.observarDetalleProducto(clienteId, productId).collect { fetchedProduct ->
                    if (fetchedProduct != null) {
                        uiState = ProductDetailState.Success(
                            product = fetchedProduct,
                            isPrivileged = isPrivileged
                        )
                    } else {
                        // Solo marcar borrado si el productId solicitado sigue siendo el actual
                        if (productId == PerfTracker.cachedDetailProduct?.indice || uiState is ProductDetailState.Loading || (uiState is ProductDetailState.Success && (uiState as ProductDetailState.Success).product.indice == productId)) {
                            when (val current = uiState) {
                                is ProductDetailState.Success -> {
                                    if (current.product.indice == productId) {
                                        uiState = current.copy(isDeleted = true)
                                        // Cargar info real de quién lo borró, atada a SU producto (lote9-2).
                                        viewModelScope.launch {
                                            cargarInfoEliminacionDistinguida(clienteId, productId)
                                        }
                                    } else uiState = ProductDetailState.Error("Producto no encontrado o eliminado del inventario.")
                                }
                                else -> {
                                    uiState = ProductDetailState.Error("Producto no encontrado o eliminado del inventario.")
                                    viewModelScope.launch {
                                        cargarInfoEliminacionDistinguida(clienteId, productId)
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                uiState = ProductDetailState.Error(TraductorErroresHumanos.traducir(e, "cargar la ficha del producto").texto())
            }
        }

        escucharMovimientos(clienteId, productId)
    }

    /**
     * Escucha el historial con paginación real y error traducido (lote9-3,5).
     *
     * Guarda página, cursor y si hay más; el fallo se traduce a palabras de
     * persona y se limpia al reintentar.
     *
     * @param clienteId Farmacia activa.
     * @param productId Producto del historial.
     */
    private fun escucharMovimientos(clienteId: String, productId: String) {
        movementsJob?.cancel()
        movimientosCargando = true
        movementsJob = viewModelScope.launch {
            try {
                lecturaRepo.observarMovimientosProducto(clienteId, productId, movimientosLimit).collect { fetchedMovements ->
                    movements = fetchedMovements
                    movimientosCargando = false
                    limpiarErrorKardex()
                    kardexHayMas = AyudasDetalleProducto.resolverHayMasKardex(fetchedMovements.size, movimientosLimit)
                    kardexCursorFechaMs = AyudasDetalleProducto.cursorKardexUltimo(fetchedMovements.map { it.fechaMs })
                    fijarCargaKardex(false)
                }
            } catch (e: Exception) {
                movimientosCargando = false
                if (e is CancellationException) throw e
                val detalle = e.localizedMessage ?: e.message ?: "Error de lectura"
                android.util.Log.w("ProductDetailVM", "Historial de movimientos no disponible para $productId: $detalle")
                // Si la bitácora ya tiene movimientos en memoria, no alarmamos al usuario con un error
                // destructivo; mantenemos la caché visible y disponible (F6/R10).
                if (movements.isEmpty()) {
                    kardexError = AyudasDetalleProducto.traducirErrorKardex(e)
                }
                fijarCargaKardex(false)
            }
        }
    }

    /**
     * Reintenta escuchar los movimientos del Kardex tras una desconexión o error de red.
     */
    fun reintentarKardex() {
        val clienteId = SessionManager.clienteIdGarantizado
        val prodId = currentLoadedProductId
        if (clienteId.isNotBlank() && prodId.isNotBlank()) {
            limpiarErrorKardex()
            escucharMovimientos(clienteId, prodId)
        }
    }

    /**
     * Enciende el mes real del producto para Analítica y Mermas (R3).
     *
     * Se llama solo cuando la persona abre una de esas dos pestañas: mirar
     * precios o lotes no paga ni una lectura de más (F11). Si el mes de este
     * producto ya se está escuchando, no se vuelve a pedir.
     */
    fun asegurarVentanaAnalitica() {
        val productId = currentLoadedProductId
        val clienteId = SessionManager.clienteIdGarantizado
        if (productId.isBlank() || clienteId.isBlank()) return
        if (ventanaJob != null && ventanaProductoId == productId) return

        ventanaJob?.cancel()
        ventanaProductoId = productId
        ventanaError = null
        ventanaTruncada = false
        ventanaCargando = true
        val desdeMs = RotacionStockHelper.inicioVentanaMs(HoraServidor.ahoraMs())

        ventanaJob = viewModelScope.launch {
            try {
                lecturaRepo.observarMovimientosVentana(clienteId, productId, desdeMs).collect { lista ->
                    movimientosVentana = lista
                    ventanaTruncada = lista.size >= ProductoDetalleLecturaRepository.TOPE_VENTANA_MOVIMIENTOS
                    ventanaCargando = false
                    ventanaError = null
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // Un mes que no se pudo leer no es un mes sin ventas (R28/F6):
                // se guarda el estado honesto y la pantalla lo dice con su causa.
                movimientosVentana = emptyList()
                ventanaCargando = false
                ventanaTruncada = false
                ventanaError = AyudasDetalleProducto.traducirErrorKardex(e)
                android.util.Log.w(
                    "ProductDetailVM",
                    "Ventana de 30 días no disponible para $productId: ${e.localizedMessage}"
                )
            }
        }
    }

    /**
     * Reintenta el mes real tras una caída de red o un error del servidor (R10/R28).
     */
    fun reintentarVentanaAnalitica() {
        detenerVentanaAnalitica()
        asegurarVentanaAnalitica()
    }

    /**
     * Apaga la ventana del mes y limpia su estado (R8/F11).
     *
     * Se usa al cambiar de producto y al salir de la ficha: el mes de un
     * producto nunca se queda pintado sobre el siguiente ni escuchando solo.
     */
    private fun detenerVentanaAnalitica() {
        ventanaJob?.cancel()
        ventanaJob = null
        ventanaProductoId = null
        movimientosVentana = emptyList()
        ventanaCargando = false
        ventanaTruncada = false
        ventanaError = null
    }

    /**
     * Pone o quita la cuarentena con aviso al estado (lote9-1,4).
     *
     * Publica éxito o fallo traducido y bandera observable.
     *
     * @param productId Producto del lote.
     * @param lote Lote afectado.
     * @param ponerEnCuarentena Verdadero para congelar, falso para liberar.
     * @param cantidadAfectada Unidades movidas.
     * @param motivo Motivo en palabras de persona.
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun cambiarBloqueoLote(productId: String, lote: LoteProducto, ponerEnCuarentena: Boolean, cantidadAfectada: Double = 0.0, motivo: String, onComplete: (Result<Unit>) -> Unit) {
        if (operacionesEnCurso.bloqueoLote) return
        operacionesEnCurso = operacionesEnCurso.copy(bloqueoLote = true)
        // R9: misma intención = mismo ticket; el reintento no repite el movimiento.
        val op = idemPara(
            "B|$productId|${lote.numero}|$ponerEnCuarentena|$cantidadAfectada|$motivo",
            bloqueoPendiente
        )
        bloqueoPendiente = op
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "cambiar la cuarentena del lote")
            onComplete(Result.failure(sinSede))
            operacionesEnCurso = operacionesEnCurso.copy(bloqueoLote = false)
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()

        viewModelScope.launch {
            try {
                val result = lotesRepo.cambiarBloqueoLote(
                    clienteId = clienteId,
                    productId = productId,
                    lote = lote,
                    ponerEnCuarentena = ponerEnCuarentena,
                    cantidadAfectada = cantidadAfectada,
                    motivo = motivo,
                    usuarioEmail = userEmail,
                    operacionId = op.idem
                )
                if (result.isSuccess) {
                    bloqueoPendiente = null
                    publicarAviso(AyudasDetalleProducto.mensajeCuarentena(cantidadAfectada, ponerEnCuarentena))
                } else {
                    publicarError(result.exceptionOrNull(), "cambiar la cuarentena del lote")
                }
                onComplete(result)
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(bloqueoLote = false)
            }
        }
    }

    /**
     * Elige el lote que se vende primero con aviso al estado (lote9-1,4).
     *
     * @param productId Producto del lote.
     * @param loteId Lote elegido, o nulo para volver al orden por vencimiento.
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun definirLotePrioritario(productId: String, loteId: String?, onComplete: (Result<Unit>) -> Unit) {
        if (operacionesEnCurso.definirPrioritario) return
        operacionesEnCurso = operacionesEnCurso.copy(definirPrioritario = true)
        val op = idemPara("P|$productId|${loteId.orEmpty()}", prioridadPendiente)
        prioridadPendiente = op
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "elegir el lote prioritario")
            onComplete(Result.failure(sinSede))
            operacionesEnCurso = operacionesEnCurso.copy(definirPrioritario = false)
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        val userRol = SessionManager.rol
        viewModelScope.launch {
            try {
                val result = lotesRepo.definirLotePrioritario(
                    clienteId = clienteId,
                    productId = productId,
                    loteId = loteId,
                    usuarioRol = userRol,
                    usuarioEmail = userEmail
                )
                if (result.isSuccess) {
                    prioridadPendiente = null
                    publicarAviso(if (loteId.isNullOrBlank()) "Orden por vencimiento restaurado" else "Este lote se venderá primero")
                } else {
                    publicarError(result.exceptionOrNull(), "elegir el lote prioritario")
                }
                onComplete(result)
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(definirPrioritario = false)
            }
        }
    }

    /**
     * Registra la devolución al proveedor con aviso al estado (lote9-1,4).
     *
     * @param productId Producto devuelto.
     * @param lote Lote devuelto.
     * @param cantidadDevuelta Unidades que vuelven al proveedor.
     * @param guiaRetiro Guía de retiro.
     * @param notaCredito Nota de crédito asociada.
     * @param motivo Motivo en palabras de persona.
     * @param modalidadCompensacion Cómo compensa el proveedor.
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun registrarDevolucionProveedor(
        productId: String,
        lote: LoteProducto,
        cantidadDevuelta: Double,
        guiaRetiro: String,
        notaCredito: String,
        motivo: String,
        modalidadCompensacion: String,
        onComplete: (ResultadoOperacionFinanciera) -> Unit
    ) {
        if (operacionesEnCurso.devolucion) return
        operacionesEnCurso = operacionesEnCurso.copy(devolucion = true)
        val op = idemPara(
            "D|$productId|${lote.numero}|$cantidadDevuelta|$guiaRetiro|$notaCredito|$motivo|$modalidadCompensacion",
            devolucionPendiente
        )
        devolucionPendiente = op
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            operacionesEnCurso = operacionesEnCurso.copy(devolucion = false)
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "registrar la devolución")
            onComplete(ResultadoOperacionFinanciera.ErrorPermanente(sinSede, "No hay una farmacia activa. Vuelve a iniciar sesión."))
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()

        viewModelScope.launch {
            try {
                val cmd = ComandoOperacionCompras.RegistrarDevolucionProveedor(
                    operacionId = op.idem,
                    farmaciaId = clienteId,
                    sucursalId = SessionManager.sucursalIdEfectiva,
                    usuarioEmail = userEmail,
                    usuarioNombre = SessionManager.nombreUsuario,
                    productId = productId,
                    loteNumero = lote.numero,
                    cantidadDevuelta = cantidadDevuelta,
                    guiaRetiro = guiaRetiro,
                    motivo = motivo,
                    modalidadCompensacion = modalidadCompensacion,
                    usuarioRol = SessionManager.rol
                )
                val res = aplicarDevolucion.ejecutar(cmd)
                when (res) {
                    is ResultadoOperacionFinanciera.Aplicada -> {
                        devolucionPendiente = null
                        publicarAviso(res.mensaje.ifBlank { "Devolución registrada; stock actualizado. Nota de crédito pendiente." })
                    }
                    is ResultadoOperacionFinanciera.YaAplicada -> {
                        devolucionPendiente = null
                        publicarAviso(res.mensaje.ifBlank { "Esta devolución ya estaba registrada; el stock no se descontó otra vez." })
                    }
                    is ResultadoOperacionFinanciera.ErrorReintentable -> {
                        publicarError(res.error, "registrar la devolución")
                    }
                    is ResultadoOperacionFinanciera.Conflicto -> {
                        // La causa real manda: se conserva el motivo y se suma el paso.
                        avisoOperacion = AvisoOperacion(
                            mensaje = "${res.motivo} Revisa el inventario actual.",
                            esError = true
                        )
                        devolucionPendiente = null
                    }
                    is ResultadoOperacionFinanciera.ErrorPermanente -> {
                        publicarError(res.error, "registrar la devolución")
                        devolucionPendiente = null
                    }
                    is ResultadoOperacionFinanciera.Pendiente -> {
                        // En proceso: la clave SE CONSERVA, el reintento usa la misma identidad.
                        avisoOperacion = AvisoOperacion(
                            mensaje = TraductorErroresHumanos.pendienteSinConfirmar(res.mensaje, "la devolución").texto(),
                            esError = true
                        )
                    }
                    is ResultadoOperacionFinanciera.Desconocido -> {
                        // Sin confirmar: la clave SE CONSERVA, el reintento usa la misma identidad.
                        avisoOperacion = AvisoOperacion(
                            mensaje = TraductorErroresHumanos.pendienteSinConfirmar(res.motivo, "la devolución").texto(),
                            esError = true
                        )
                    }
                    is ResultadoOperacionFinanciera.Cancelada -> {
                        publicarError(IllegalStateException(res.motivo.ifBlank { "Devolución cancelada." }), "registrar la devolución")
                        devolucionPendiente = null
                    }
                }
                onComplete(res)
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(devolucion = false)
            }
        }
    }

    /**
     * Registra el canje con aviso al estado (lote9-1,4).
     *
     * @param productId Producto del canje.
     * @param loteOrigen Lote que sale.
     * @param cantidadCanjeada Unidades canjeadas.
     * @param nuevoLoteNumero Lote nuevo que entra.
     * @param nuevoVencimiento Vencimiento del lote nuevo.
     * @param guiaCanje Guía del canje.
     * @param motivo Motivo en palabras de persona.
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun registrarCanjeProducto(
        productId: String,
        loteOrigen: LoteProducto,
        cantidadCanjeada: Double,
        nuevoLoteNumero: String,
        nuevoVencimiento: String,
        guiaCanje: String,
        motivo: String,
        onComplete: (Result<Unit>) -> Unit
    ) {
        if (operacionesEnCurso.canje) return
        operacionesEnCurso = operacionesEnCurso.copy(canje = true)
        val op = idemPara(
            "C|$productId|${loteOrigen.numero}|$cantidadCanjeada|$nuevoLoteNumero|$nuevoVencimiento|$guiaCanje|$motivo",
            canjePendiente
        )
        canjePendiente = op
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            operacionesEnCurso = operacionesEnCurso.copy(canje = false)
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "registrar el canje")
            onComplete(Result.failure(sinSede))
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()

        viewModelScope.launch {
            try {
                val cmd = ComandoOperacionCompras.RegistrarCanjeProducto(
                    operacionId = op.idem,
                    farmaciaId = clienteId,
                    sucursalId = SessionManager.sucursalIdEfectiva,
                    usuarioEmail = userEmail,
                    usuarioNombre = SessionManager.nombreUsuario,
                    productId = productId,
                    loteOrigenNumero = loteOrigen.numero,
                    cantidadCanjeada = cantidadCanjeada,
                    nuevoLoteNumero = nuevoLoteNumero,
                    nuevoVencimiento = nuevoVencimiento,
                    guiaCanje = guiaCanje,
                    motivo = motivo,
                    usuarioRol = SessionManager.rol
                )
                val res = aplicarCanje.ejecutar(cmd)
                val result = when (res) {
                    is ResultadoOperacionFinanciera.Aplicada,
                    is ResultadoOperacionFinanciera.YaAplicada -> {
                        canjePendiente = null
                        Result.success(Unit)
                    }
                    is ResultadoOperacionFinanciera.Conflicto ->
                        Result.failure(IllegalStateException(res.motivo))
                    is ResultadoOperacionFinanciera.ErrorReintentable ->
                        Result.failure(res.error)
                    is ResultadoOperacionFinanciera.ErrorPermanente ->
                        Result.failure(res.error)
                    is ResultadoOperacionFinanciera.Pendiente ->
                        Result.failure(IllegalStateException(res.mensaje.ifBlank { "Canje en proceso de confirmación." }))
                    is ResultadoOperacionFinanciera.Desconocido ->
                        Result.failure(IllegalStateException(res.motivo.ifBlank { "Estado desconocido del canje." }))
                    is ResultadoOperacionFinanciera.Cancelada ->
                        Result.failure(IllegalStateException(res.motivo.ifBlank { "Canje cancelado." }))
                }
                if (result.isSuccess) {
                    publicarAviso("Canje registrado")
                } else {
                    publicarError(result.exceptionOrNull(), "registrar el canje")
                }
                onComplete(result)
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(canje = false)
            }
        }
    }

    /**
     * Corrige el vencimiento con aviso al estado (lote9-1,4).
     *
     * @param productId Producto del lote.
     * @param lote Lote corregido.
     * @param nuevoVencimiento Nueva fecha en palabras simples.
     * @param motivo Motivo en palabras de persona.
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun corregirVencimientoLote(productId: String, lote: LoteProducto, nuevoVencimiento: String, motivo: String, onComplete: (Result<Unit>) -> Unit) {
        if (operacionesEnCurso.correccionVencimiento) return
        operacionesEnCurso = operacionesEnCurso.copy(correccionVencimiento = true)
        // R9: misma intención = mismo ticket; el reintento no repite el asiento.
        val op = idemPara(
            "V|$productId|${lote.numero}|$nuevoVencimiento|$motivo",
            correccionPendiente
        )
        correccionPendiente = op
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            operacionesEnCurso = operacionesEnCurso.copy(correccionVencimiento = false)
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "corregir el vencimiento")
            onComplete(Result.failure(sinSede))
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        viewModelScope.launch {
            try {
                val result = lotesRepo.corregirVencimientoLote(clienteId, productId, lote, nuevoVencimiento, motivo, userEmail, operacionId = op.idem)
                if (result.isSuccess) {
                    correccionPendiente = null
                    publicarAviso("Vencimiento corregido a $nuevoVencimiento")
                } else {
                    publicarError(result.exceptionOrNull(), "corregir el vencimiento")
                }
                onComplete(result)
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(correccionVencimiento = false)
            }
        }
    }

    /**
     * Anula el ingreso con aviso al estado (lote9-1,4).
     *
     * @param productId Producto del lote.
     * @param lote Lote anulado.
     * @param motivo Motivo en palabras de persona.
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun anularIngreso(productId: String, lote: LoteProducto, motivo: String, onComplete: (Result<Unit>) -> Unit) {
        if (operacionesEnCurso.anular) return
        operacionesEnCurso = operacionesEnCurso.copy(anular = true)
        val op = idemPara("A|$productId|${lote.numero}|$motivo", anularPendiente)
        anularPendiente = op
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            operacionesEnCurso = operacionesEnCurso.copy(anular = false)
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "anular el ingreso")
            onComplete(Result.failure(sinSede))
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()

        viewModelScope.launch {
            try {
                val cmd = ComandoOperacionCompras.CorregirIngresoDirecto(
                    operacionId = op.idem,
                    farmaciaId = clienteId,
                    sucursalId = SessionManager.sucursalIdEfectiva,
                    usuarioEmail = userEmail,
                    usuarioNombre = SessionManager.nombreUsuario,
                    productId = productId,
                    loteNumero = lote.numero,
                    motivo = motivo,
                    usuarioRol = SessionManager.rol
                )
                val res = aplicarCorreccionIngreso.ejecutar(cmd)
                val result = when (res) {
                    is ResultadoOperacionFinanciera.Aplicada,
                    is ResultadoOperacionFinanciera.YaAplicada -> {
                        anularPendiente = null
                        Result.success(Unit)
                    }
                    is ResultadoOperacionFinanciera.Conflicto ->
                        Result.failure(IllegalStateException(res.motivo))
                    is ResultadoOperacionFinanciera.ErrorReintentable ->
                        Result.failure(res.error)
                    is ResultadoOperacionFinanciera.ErrorPermanente ->
                        Result.failure(res.error)
                    is ResultadoOperacionFinanciera.Pendiente ->
                        Result.failure(IllegalStateException(res.mensaje.ifBlank { "Corrección en proceso de confirmación." }))
                    is ResultadoOperacionFinanciera.Desconocido ->
                        Result.failure(IllegalStateException(res.motivo.ifBlank { "Estado desconocido de la corrección." }))
                    is ResultadoOperacionFinanciera.Cancelada ->
                        Result.failure(IllegalStateException(res.motivo.ifBlank { "Corrección cancelada." }))
                }
                if (result.isSuccess) {
                    publicarAviso("Lote anulado")
                } else {
                    publicarError(result.exceptionOrNull(), "anular el ingreso")
                }
                onComplete(result)
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(anular = false)
            }
        }
    }

    /**
     * Guarda precios con aviso al estado (lote9-1,4).
     *
     * Lleva ticket único por intención (R9): reintentar el mismo borrador tras
     * un parpadeo de red reusa el ticket y el servidor responde éxito porque el
     * cambio ya estaba aplicado, sin duplicar el Kardex ni inventar un choque
     * entre usuarios.
     *
     * @param productId Producto de los precios.
     * @param presentaciones Presentaciones nuevas.
     * @param presentacionesOriginales Presentaciones antes de editar.
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun guardarPresentacionesYPrecios(
        productId: String,
        presentaciones: List<PresentacionProducto>,
        presentacionesOriginales: List<PresentacionProducto> = emptyList(),
        onComplete: (Result<Unit>) -> Unit
    ) {
        if (operacionesEnCurso.guardandoPrecios) return
        operacionesEnCurso = operacionesEnCurso.copy(guardandoPrecios = true)
        // R9: misma intención = mismo ticket; intención distinta = ticket nuevo.
        val op = idemPara(HuellaPresentacionesPrecios.calcular(productId, presentaciones), preciosPendiente)
        preciosPendiente = op
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            operacionesEnCurso = operacionesEnCurso.copy(guardandoPrecios = false)
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "guardar los precios")
            onComplete(Result.failure(sinSede))
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()

        viewModelScope.launch {
            try {
                val result = preciosRepo.guardarPresentacionesYPrecios(
                    clienteId = clienteId,
                    productId = productId,
                    presentaciones = presentaciones,
                    usuarioEmail = userEmail,
                    presentacionesOriginales = presentacionesOriginales,
                    operacionId = op.idem
                )
                if (result.isSuccess) {
                    preciosPendiente = null
                    publicarAviso("Precios actualizados")
                } else {
                    publicarError(result.exceptionOrNull(), "guardar los precios")
                }
                onComplete(result)
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(guardandoPrecios = false)
            }
        }
    }

    private var ubicacionesJob: Job? = null

    var ubicacionesDisponibles by mutableStateOf<List<String>>(emptyList())
        private set

    fun cargarCatalogoUbicaciones() {
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) return
        ubicacionesJob?.cancel()
        ubicacionesJob = viewModelScope.launch {
            lecturaRepo.observarCatalogoUbicaciones(clienteId).collect { lista ->
                ubicacionesDisponibles = lista
            }
        }
    }

    suspend fun generarCodigoInternoUnico(): String {
        val clienteId = SessionManager.clienteIdGarantizado
        return lecturaRepo.generarCodigoInternoUnico(clienteId)
    }

    suspend fun buscarDuplicadoCodigo(codigo: String, currentProductId: String): String? {
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) return null
        return lecturaRepo.buscarDuplicadoCodigoBarras(clienteId, codigo, currentProductId)
    }

    /**
     * Guarda configuración con aviso al estado (lote9-1,4).
     *
     * @param productId Producto configurado.
     * @param ubicacion Ubicación en el almacén.
     * @param stockMinimo Mínimo en palabras simples.
     * @param activo Verdadero si sigue a la venta.
     */
    private data class SolicitudConfiguracion(
        val productId: String,
        /** Ajustes que la persona tocó: son los únicos que se escribirán. */
        val campos: Set<CampoConfiguracion>,
        val ubicacion: String,
        val stockMinimo: Double,
        val activo: Boolean,
        val diasAlertaVencimiento: Int,
        val nuevoCodigo: String?,
        val ubicacionSecundaria: String,
        val fefoAutomatico: Boolean,
        val callbacks: MutableList<(Result<Unit>) -> Unit> = mutableListOf()
    )

    private var solicitudConfigPendiente: SolicitudConfiguracion? = null

    /**
     * Guarda configuración operativa y de logística del producto.
     * Implementa cola secuencial de consolidación: si el usuario modifica múltiples ajustes
     * rápidamente mientras la red responde, el último cambio no se descarta sino que se
     * ejecuta inmediatamente después, garantizando que todo cambio se guarde y que [onComplete]
     * siempre se invoque (R9, R10, R26).
     *
     * @param productId Producto a configurar.
     * @param campos Ajustes que la persona tocó: se escriben solo esos.
     * @param ubicacion Primera ubicación (mostrador).
     * @param stockMinimo Alerta de stock crítico.
     * @param activo Si está habilitado para la venta.
     * @param diasAlertaVencimiento Días de aviso previo.
     * @param nuevoCodigo Código nuevo, si cambia.
     * @param ubicacionSecundaria Segunda ubicación.
     * @param fefoAutomatico Verdadero si sale primero lo próximo a vencer.
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun guardarConfiguracionYLogistica(
        productId: String,
        campos: Set<CampoConfiguracion>,
        ubicacion: String,
        stockMinimo: Double,
        activo: Boolean,
        diasAlertaVencimiento: Int = AlertaVencimiento.DIAS_AVISO_DEFECTO,
        nuevoCodigo: String? = null,
        ubicacionSecundaria: String = "",
        fefoAutomatico: Boolean = true,
        onComplete: (Result<Unit>) -> Unit
    ) {
        if (operacionesEnCurso.guardandoConfig) {
            val pendienteActual = solicitudConfigPendiente
            if (pendienteActual != null && pendienteActual.productId == productId) {
                pendienteActual.callbacks.add(onComplete)
                solicitudConfigPendiente = pendienteActual.copy(
                    // Se ACUMULAN las intenciones: si dos ajustes se cambian mientras
                    // la red responde, el que espera no pierde el del anterior.
                    campos = pendienteActual.campos + campos,
                    ubicacion = ubicacion,
                    stockMinimo = stockMinimo,
                    activo = activo,
                    diasAlertaVencimiento = diasAlertaVencimiento,
                    nuevoCodigo = nuevoCodigo ?: pendienteActual.nuevoCodigo,
                    ubicacionSecundaria = ubicacionSecundaria,
                    fefoAutomatico = fefoAutomatico
                )
            } else {
                solicitudConfigPendiente = SolicitudConfiguracion(
                    productId = productId,
                    campos = campos,
                    ubicacion = ubicacion,
                    stockMinimo = stockMinimo,
                    activo = activo,
                    diasAlertaVencimiento = diasAlertaVencimiento,
                    nuevoCodigo = nuevoCodigo,
                    ubicacionSecundaria = ubicacionSecundaria,
                    fefoAutomatico = fefoAutomatico,
                    callbacks = mutableListOf(onComplete)
                )
            }
            return
        }

        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "guardar la configuración")
            onComplete(Result.failure(sinSede))
            return
        }

        // Optimización en vivo inmediata del catálogo local
        if (ubicacion.isNotBlank()) {
            ubicacionesDisponibles = (ubicacionesDisponibles + ubicacion.trim()).filter { it.isNotBlank() }.distinct().sorted()
        }
        if (ubicacionSecundaria.isNotBlank()) {
            ubicacionesDisponibles = (ubicacionesDisponibles + ubicacionSecundaria.trim()).filter { it.isNotBlank() }.distinct().sorted()
        }

        val inicial = SolicitudConfiguracion(
            productId = productId,
            campos = campos,
            ubicacion = ubicacion,
            stockMinimo = stockMinimo,
            activo = activo,
            diasAlertaVencimiento = diasAlertaVencimiento,
            nuevoCodigo = nuevoCodigo,
            ubicacionSecundaria = ubicacionSecundaria,
            fefoAutomatico = fefoAutomatico,
            callbacks = mutableListOf(onComplete)
        )
        operacionesEnCurso = operacionesEnCurso.copy(guardandoConfig = true)
        ejecutarGuardadoConfiguracion(inicial)
    }

    private fun ejecutarGuardadoConfiguracion(solicitud: SolicitudConfiguracion) {
        val clienteId = SessionManager.clienteIdGarantizado
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        val userRol = SessionManager.rol

        viewModelScope.launch {
            try {
                val result = preciosRepo.guardarConfiguracionYLogistica(
                    clienteId = clienteId,
                    productId = solicitud.productId,
                    campos = solicitud.campos,
                    ubicacion = solicitud.ubicacion,
                    stockMinimo = solicitud.stockMinimo,
                    activo = solicitud.activo,
                    diasAlertaVencimiento = solicitud.diasAlertaVencimiento,
                    usuarioEmail = userEmail,
                    usuarioRol = userRol,
                    nuevoCodigo = solicitud.nuevoCodigo,
                    ubicacionSecundaria = solicitud.ubicacionSecundaria,
                    fefoAutomatico = solicitud.fefoAutomatico
                )
                if (result.isSuccess) {
                    cargarCatalogoUbicaciones()
                    publicarAviso("Configuración guardada")
                } else {
                    publicarError(result.exceptionOrNull(), "guardar la configuración")
                }
                solicitud.callbacks.forEach { cb -> cb(result) }
            } finally {
                val siguiente = solicitudConfigPendiente
                if (siguiente != null && siguiente.productId == solicitud.productId) {
                    solicitudConfigPendiente = null
                    ejecutarGuardadoConfiguracion(siguiente)
                } else {
                    solicitudConfigPendiente = null
                    operacionesEnCurso = operacionesEnCurso.copy(guardandoConfig = false)
                }
            }
        }
    }

    /**
     * Elimina el producto con aviso al estado (lote9-1,4).
     *
     * @param productId Producto eliminado.
     * @param motivo Motivo en palabras de persona (mínimo 10 letras).
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun eliminarProductoDefinitivo(
        productId: String,
        motivo: String,
        onComplete: (Result<Unit>) -> Unit
    ) {
        if (operacionesEnCurso.eliminando) {
            onComplete(Result.failure(IllegalStateException("Ya hay una eliminación en curso. Espera a que termine.")))
            return
        }
        if (motivo.trim().length < 10) {
            val corto = IllegalArgumentException("El motivo debe tener al menos 10 caracteres.")
            publicarError(corto, "eliminar el producto")
            onComplete(Result.failure(corto))
            return
        }
        operacionesEnCurso = operacionesEnCurso.copy(eliminando = true)
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            operacionesEnCurso = operacionesEnCurso.copy(eliminando = false)
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "eliminar el producto")
            onComplete(Result.failure(sinSede))
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        viewModelScope.launch {
            try {
                val result = preciosRepo.eliminarProductoDefinitivo(
                    clienteId = clienteId,
                    productId = productId,
                    motivo = motivo,
                    usuarioEmail = userEmail
                )
                if (result.isSuccess) {
                    publicarAviso("Producto eliminado")
                } else {
                    publicarError(result.exceptionOrNull(), "eliminar el producto")
                }
                onComplete(result)
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(eliminando = false)
            }
        }
    }

    /**
     * Trae la siguiente página del Kardex con cursor y tope (lote9-5).
     *
     * No pide de nuevo cuando ya se llegó al final ni cuando otra carga
     * trabaja; el botón mira [kardexHayMas] y [kardexCargandoMas].
     */
    fun cargarMasMovimientos() {
        if (operacionesEnCurso.cargandoMasKardex || !kardexHayMas) return
        val current = uiState
        if (current is ProductDetailState.Success) {
            val pid = current.product.indice
            val clienteId = SessionManager.clienteIdGarantizado
            if (clienteId.isNotBlank()) {
                fijarCargaKardex(true)
                movimientosLimit += 50
                escucharMovimientos(clienteId, pid)
            }
        }
    }

    /**
     * Marca como impresas solo las etiquetas vistas, con aviso al estado (lote9-1).
     *
     * Pasa a la puerta canónica los avisos que la persona vio impresos: los
     * avisos de otra terminal sobreviven intactos. Con la lista vacía
     * (impresión manual) solo se registra la impresión, sin tocar avisos.
     *
     * @param productId Producto de la etiqueta.
     * @param presentacionIdsImpresas Avisos que la persona vio impresos.
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun marcarEtiquetaImpresa(
        productId: String,
        presentacionIdsImpresas: List<String> = emptyList(),
        onComplete: (Result<Unit>) -> Unit = {}
    ) {
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "marcar la etiqueta como impresa")
            onComplete(Result.failure(sinSede))
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()

        viewModelScope.launch {
            val result = preciosRepo.marcarEtiquetaImpresa(clienteId, productId, userEmail, presentacionIdsImpresas)
            if (result.isSuccess) {
                publicarAviso("Etiqueta marcada como impresa")
            } else {
                publicarError(result.exceptionOrNull(), "marcar la etiqueta como impresa")
            }
            onComplete(result)
        }
    }

    /**
     * Detiene de inmediato las escuchas activas en Firestore al salir de la pantalla (R8 / F11).
     * Previene listeners zombis y consumo innecesario de cuota en segundo plano.
     *
     * Incluye la escucha del catálogo de ubicaciones: antes quedaba viva después
     * de cerrar la ficha, consumiendo lecturas en segundo plano sin que nadie la viera.
     */
    fun detenerObservaciones() {
        productJob?.cancel()
        productJob = null
        movementsJob?.cancel()
        movementsJob = null
        detenerVentanaAnalitica()
        ubicacionesJob?.cancel()
        ubicacionesJob = null
    }

    override fun onCleared() {
        super.onCleared()
        detenerObservaciones()
    }
}
