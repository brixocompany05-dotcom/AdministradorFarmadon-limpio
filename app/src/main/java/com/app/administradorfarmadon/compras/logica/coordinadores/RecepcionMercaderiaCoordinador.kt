package com.app.administradorfarmadon.compras.logica.coordinadores

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.casos.AplicarAnexarFactura
import com.app.administradorfarmadon.compras.casos.AplicarRecepcionPedido
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.ItemRecepcionEntrega
import com.app.administradorfarmadon.compras.datos.PedidoCompra
import com.app.administradorfarmadon.compras.datos.PedidoCompraRepository
import com.app.administradorfarmadon.compras.logica.ComprasHelper
import com.app.administradorfarmadon.compras.logica.ComprasUiState
import com.app.administradorfarmadon.compras.logica.MaquinaEstadosPedido
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.compras.modelo.esRespuestaTardiaDeSede
import com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import com.app.administradorfarmadon.inventario.compartido.datos.CategoriaRepository
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadParecidaException
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CrearProductoRepository
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.ProductoInventario
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import com.app.administradorfarmadon.compartido.logica.HoraServidor

/**
 * Coordinador de recepción física de mercadería y anexo tardío de comprobantes (R5.1, R9, R14).
 *
 * Responsabilidad única:
 * Gestiona el panel de recepción, la carga previa del índice de lotes existentes,
 * el asentamiento atómico de la recepción de mercadería y la anexación de facturas físicas.
 */
class RecepcionMercaderiaCoordinador(
    private val uiState: MutableStateFlow<ComprasUiState>,
    private val scope: CoroutineScope,
    private val generacionContexto: AtomicInteger,
    private val ordenLock: AccionesOrdenLock,
    private val pedidoCompraRepository: PedidoCompraRepository,
    private val aplicarRecepcion: AplicarRecepcionPedido,
    private val aplicarAnexar: AplicarAnexarFactura,
    private val categoriaRepository: CategoriaRepository = CategoriaRepository(),
    private val crearProductoRepository: CrearProductoRepository = CrearProductoRepository()
) {
    companion object {
        private const val TAG = "RecepcionMercaderiaCoordinador"
    }

    private var ultimoAnexarIntentoId: String = ""
    private var huellaUltimoAnexar: String = ""
    private var categoriasJob: Job? = null
    private var presenciaJob: Job? = null

    private fun miIdentificadorPresencia(): String =
        com.app.administradorfarmadon.compras.modelo.identificadorPresenciaActual()

    private suspend fun actualizarPresencia(farmaciaId: String, sucursalId: String, pedidoId: String) {
        val res = pedidoCompraRepository.actualizarPresenciaRecepcion(
            farmaciaId = farmaciaId,
            sucursalId = sucursalId,
            pedidoId = pedidoId,
            identificador = miIdentificadorPresencia(),
            tiempoMs = HoraServidor.ahoraMs()
        )
        if (res.isFailure) {
            val ex = res.exceptionOrNull()
            val msg = ex?.message.orEmpty()
            val esNotFound = msg.contains("NOT_FOUND", ignoreCase = true) ||
                msg.contains("No document to update", ignoreCase = true) ||
                (ex != null && ex::class.java.simpleName.contains("NotFound", ignoreCase = true))
            if (esNotFound) {
                presenciaJob?.cancel()
                presenciaJob = null
                uiState.update {
                    it.copy(mostrarAvisoOrdenCerrada = true)
                }
            }
        } else {
            val pres = res.getOrNull()
            if (pres != null && !pres.adquirida) {
                Log.d(TAG, "Presencia en orden $pedidoId no adquirida: ocupada por '${pres.ocupadaPor}'. Heartbeat no roba el turno.")
            }
        }
    }

    private fun limpiarPresenciaCondicional(farmaciaId: String, sucursalId: String, pedidoId: String) {
        val miId = miIdentificadorPresencia()
        scope.launch {
            pedidoCompraRepository.limpiarPresenciaRecepcionCondicional(
                farmaciaId = farmaciaId,
                sucursalId = sucursalId,
                pedidoId = pedidoId,
                identificador = miId
            )
        }
    }

    /**
     * Abre la pantalla de recepción física de mercadería contra una orden de compra enviada.
     * Registra el ID de orden e ID de factura previa como SSOT en [ComprasUiState].
     *
     * @param pedido Orden de compra a recepcionar.
     */
    fun abrirRecepcionMercaderia(pedido: PedidoCompra) {
        if (!MaquinaEstadosPedido.puedeRecibir(pedido.estado)) {
            uiState.update {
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
            uiState.value.facturas.firstOrNull {
                it.numeroFactura.equals(numero, ignoreCase = true) &&
                        (pedido.proveedorId.isBlank() || it.proveedorId == pedido.proveedorId)
            }
        }
        val nuevoIdRecepcion = UUID.randomUUID().toString()
        val sucursalActual = SessionManager.sucursalIdEfectiva
        val farmaciaActual = SessionManager.clienteIdGarantizado
        uiState.update {
            it.copy(
                pedidoParaRecepcionarId = pedido.id,
                facturaRecepcionExistenteId = facturaViva?.id,
                mostrarRecepcionMercaderia = true,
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
        val genCapturada = generacionContexto.get()
        presenciaJob?.cancel()
        val pedidoIdParaPresencia = pedido.id
        // El heartbeat sigue intentando cada 60 s; si pierde internet, la marca se vuelve inválida a los 120 s (TTL);
        // ningún usuario de otra tablet puede asentar mientras la marca esté vigente porque la versión de la orden cambia.
        presenciaJob = scope.launch {
            actualizarPresencia(farmaciaActual, sucursalActual, pedidoIdParaPresencia)
            while (isActive) {
                delay(60_000L)
                actualizarPresencia(farmaciaActual, sucursalActual, pedidoIdParaPresencia)
            }
        }
        categoriasJob?.cancel()
        categoriasJob = scope.launch {
            try {
                categoriaRepository.observarCategorias()
                    .catch { e -> Log.e(TAG, "Error escuchando categorías: ${e.message}") }
                    .collect { lista ->
                        if (generacionContexto.get() == genCapturada) {
                            uiState.update { it.copy(categoriasProducto = lista) }
                        }
                    }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e(TAG, "Excepción en flujo de categorías: ${e.message}")
            }
        }
        scope.launch {
            val res = pedidoCompraRepository.cargarIndiceLotesDeProductos(pedido.items.map { it.productoId })
            if (generacionContexto.get() != genCapturada) {
                Log.w(TAG, "Índice de lotes descartado por cambio de sede")
                return@launch
            }
            uiState.update { s ->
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

    /**
     * Cierra la pantalla de recepción física limpiando marcas de presencia y liberando el estado activo.
     */
    fun cerrarRecepcionMercaderia() {
        if (uiState.value.procesandoRecepcion) return
        presenciaJob?.cancel()
        presenciaJob = null
        val pedidoCerrando = uiState.value.pedidoParaRecepcionar
        val farmaciaCerrando = uiState.value.farmaciaRecepcionActiva
        val sucursalCerrando = uiState.value.sucursalRecepcionActiva
        if (pedidoCerrando != null) {
            limpiarPresenciaCondicional(farmaciaCerrando, sucursalCerrando, pedidoCerrando.id)
        }
        categoriasJob?.cancel()
        categoriasJob = null
        uiState.update {
            it.copy(
                pedidoParaRecepcionarId = null,
                facturaRecepcionExistenteId = null,
                mostrarRecepcionMercaderia = false,
                procesandoRecepcion = false,
                cargandoIndiceRecepcion = false,
                idRecepcionActiva = "",
                sucursalRecepcionActiva = "",
                farmaciaRecepcionActiva = "",
                indiceLotesOrden = emptyMap(),
                categoriasProducto = emptyList(),
                errorIndiceLotes = null,
                errorRecepcion = null,
                mostrarAvisoOrdenActualizada = false,
                mostrarAvisoOrdenCerrada = false
            )
        }
    }


    /**
     * Asienta de manera atómica la recepción física de mercadería contra la orden de compra.
     * Adquiere un candado síncrono [ordenLock] para blindar la operación contra dobles toques
     * y mutaciones concurrentes mientras se ejecuta la transacción en el servidor.
     */
    fun asentarRecepcionPedido(
        pedidoId: String,
        numeroFactura: String,
        condicionPago: String,
        fechaVencimientoPago: String,
        fechaEmisionPapel: String = "",
        montoFactura: Double,
        montoPagado: Double,
        metodoPago: String = "",
        pagosRecepcion: List<PagoDetalle> = emptyList(),
        saldoAFavorUsado: Double = 0.0,
        itemsRecepcion: List<ItemRecepcionEntrega>,
        cerrarConAjuste: Boolean = false,
        notasActa: String = "",
        causaDiferencia: String = "",
        detalleDiferencia: String = "",
        faltantesDescartados: List<String> = emptyList()
    ) {
        if (uiState.value.procesandoRecepcion) return
        if (!ordenLock.intentarOrden(pedidoId)) {
            uiState.update {
                it.copy(errorRecepcion = "Ya hay una acción en curso sobre esta orden. Espera un momento.")
            }
            return
        }

        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        val sucursalApertura = uiState.value.sucursalRecepcionActiva
        val farmaciaApertura = uiState.value.farmaciaRecepcionActiva

        if ((sucursalApertura.isNotBlank() && sucursalApertura != sucursalCapturada) ||
            (farmaciaApertura.isNotBlank() && farmaciaApertura != farmaciaCapturada)) {
            ordenLock.liberarOrden(pedidoId)
            presenciaJob?.cancel()
            presenciaJob = null
            uiState.value.pedidoParaRecepcionar?.let { p ->
                limpiarPresenciaCondicional(farmaciaApertura, sucursalApertura, p.id)
            }
            uiState.update {
                it.copy(
                    mostrarRecepcionMercaderia = false,
                    pedidoParaRecepcionarId = null,
                    facturaRecepcionExistenteId = null,
                    procesandoRecepcion = false,
                    idRecepcionActiva = "",
                    sucursalRecepcionActiva = "",
                    farmaciaRecepcionActiva = "",
                    mensajeError = "Cambiaste de sucursal; la recepción se invalidó y no se guardó nada."
                )
            }
            return
        }

        val idIntento = uiState.value.idRecepcionActiva.ifBlank {
            UUID.randomUUID().toString().also { nuevoId ->
                uiState.update { it.copy(idRecepcionActiva = nuevoId) }
            }
        }

        val genCapturada = generacionContexto.get()
        uiState.update { it.copy(procesandoRecepcion = true, errorRecepcion = null, mensajeError = null) }

        scope.launch {
            try {
                val usuarioEmail = SessionManager.email
                val cmd = ComandoOperacionCompras.RecepcionPedido(
                    operacionId = idIntento,
                    farmaciaId = farmaciaCapturada,
                    sucursalId = sucursalCapturada,
                    usuarioEmail = usuarioEmail,
                    usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Administración" },
                    posTerminalId = SessionManager.posTerminalId,
                    pedidoId = pedidoId,
                    numeroFactura = numeroFactura,
                    condicionPago = condicionPago,
                    fechaVencimientoPago = fechaVencimientoPago,
                    fechaEmisionPapel = fechaEmisionPapel,
                    montoFactura = montoFactura,
                    montoPagadoEnRecepcion = montoPagado,
                    metodoPago = metodoPago,
                    pagosRecepcion = pagosRecepcion,
                    saldoAFavorUsado = saldoAFavorUsado,
                    items = itemsRecepcion,
                    cerrarConAjuste = cerrarConAjuste,
                    notasActa = notasActa,
                    causaDiferencia = causaDiferencia,
                    detalleDiferencia = detalleDiferencia,
                    faltantesDescartados = faltantesDescartados,
                    versionPedidoAlAbrir = uiState.value.pedidoParaRecepcionar?.version
                )
                val res = aplicarRecepcion.ejecutar(cmd)

                if (esRespuestaTardiaDeSede(genCapturada, generacionContexto.get())) {
                    Log.w(TAG, "Resultado de recepción descartado por cambio de sede posterior")
                    return@launch
                }

                when (res) {
                    is ResultadoOperacionFinanciera.Aplicada,
                    is ResultadoOperacionFinanciera.YaAplicada -> {
                        presenciaJob?.cancel()
                        presenciaJob = null
                        val msgResultado = when (res) {
                            is ResultadoOperacionFinanciera.Aplicada -> res.mensaje
                            is ResultadoOperacionFinanciera.YaAplicada -> res.mensaje
                        }
                        val comprobanteFinal = msgResultado.substringAfter("Comprobante: ").takeIf { it.isNotBlank() && it != msgResultado }
                            ?: numeroFactura.ifBlank { "comprobante" }
                        val textoExito = if (cerrarConAjuste) {
                            " ¡Mercadería recibida con ajuste! La orden fue cerrada y trasladada al Historial. Stock y Comprobante $comprobanteFinal actualizados."
                        } else {
                            " ¡Mercadería recibida y asentada con éxito! Stock y Comprobante $comprobanteFinal actualizados."
                        }
                        uiState.update {
                            it.copy(
                                procesandoRecepcion = false,
                                mostrarRecepcionMercaderia = false,
                                pedidoParaRecepcionarId = null,
                                facturaRecepcionExistenteId = null,
                                cargandoIndiceRecepcion = false,
                                idRecepcionActiva = "",
                                sucursalRecepcionActiva = "",
                                farmaciaRecepcionActiva = "",
                                indiceLotesOrden = emptyMap(),
                                errorRecepcion = null,
                                mensajeExito = textoExito
                            )
                        }
                    }
                    is ResultadoOperacionFinanciera.Conflicto -> {
                        // El servidor rechazó el asento con una foto vieja de la orden, pero el
                        // trabajo de la persona sigue siendo válido: la ventana NO se cierra y
                        // NADA de lo digitado se pierde (R10, R22, estado-post-mutación). La orden
                        // viva ya llega por escucha y se fusiona sin borrar datos; se renueva la
                        // huella de operación para que el reintento no choque consigo mismo (R9).
                        uiState.update {
                            it.copy(
                                procesandoRecepcion = false,
                                idRecepcionActiva = UUID.randomUUID().toString(),
                                errorRecepcion = "No se pudo asentar: ${res.motivo} Nada se perdió: tu recepción sigue abierta; revisa los datos y vuelve a intentar."
                            )
                        }
                    }
                    is ResultadoOperacionFinanciera.ErrorReintentable -> {
                        uiState.update {
                            it.copy(
                                procesandoRecepcion = false,
                                errorRecepcion = "Error de conexión al procesar la recepción: ${res.causa}. Reintenta la operación."
                            )
                        }
                    }
                    is ResultadoOperacionFinanciera.ErrorPermanente -> {
                        val msg = res.causa
                        val esOrdenActualizada = msg.contains("ha cambiado de datos", ignoreCase = true)
                        val esOrdenCerrada = msg.contains("CANCELADA", ignoreCase = true) ||
                                msg.contains("ya fue cerrada", ignoreCase = true) ||
                                msg.contains("ya fue RECIBIDA", ignoreCase = true) ||
                                msg.contains("no permite recibir", ignoreCase = true) ||
                                msg.contains("no existe en la sucursal actual", ignoreCase = true)

                        if (esOrdenActualizada) {
                            uiState.update {
                                it.copy(
                                    procesandoRecepcion = false,
                                    mostrarAvisoOrdenActualizada = true,
                                    errorRecepcion = null,
                                    mensajeError = null
                                )
                            }
                        } else if (esOrdenCerrada) {
                            presenciaJob?.cancel()
                            presenciaJob = null
                            limpiarPresenciaCondicional(farmaciaCapturada, sucursalCapturada, pedidoId)
                            uiState.update {
                                it.copy(
                                    procesandoRecepcion = false,
                                    mostrarAvisoOrdenCerrada = true,
                                    errorRecepcion = null,
                                    mensajeError = null
                                )
                            }
                        } else {
                            uiState.update {
                                it.copy(
                                    procesandoRecepcion = false,
                                    errorRecepcion = "No se pudo asentar la recepción: $msg"
                                )
                            }
                        }
                    }
                    is ResultadoOperacionFinanciera.Pendiente -> {
                        uiState.update {
                            it.copy(
                                procesandoRecepcion = false,
                                mensajeInfo = res.mensaje.ifBlank { "La recepción se encuentra en proceso." }
                            )
                        }
                    }
                    is ResultadoOperacionFinanciera.Desconocido -> {
                        uiState.update {
                            it.copy(
                                procesandoRecepcion = false,
                                errorRecepcion = "Estado incierto tras fallo de conexión: ${res.motivo}. Verifica el historial antes de reintentar."
                            )
                        }
                    }
                    is ResultadoOperacionFinanciera.Cancelada -> {
                        uiState.update {
                            it.copy(
                                procesandoRecepcion = false,
                                mensajeInfo = "La recepción fue cancelada: ${res.motivo}"
                            )
                        }
                    }
                }
            } finally {
                ordenLock.liberarOrden(pedidoId)
                uiState.update { if (it.procesandoRecepcion) it.copy(procesandoRecepcion = false) else it }
            }
        }
    }

    /**
     * Anexa tardíamente un comprobante de pago o factura física sobre una orden ya recibida.
     * Protegido por el candado unificado [AccionesOrdenLock.intentarOrden] (R9 / Blindaje de Concurrencia).
     */
    fun anexarFacturaAOrden(
        pedidoId: String,
        numeroFactura: String,
        montoTotal: Double,
        condicionPago: String,
        fechaVencimientoPago: String = "",
        fechaEmisionPapel: String = "",
        metodoPago: String = "",
        numeroComprobantePago: String = "",
        causaDiferencia: String = ""
    ) {
        if (!ordenLock.intentarOrden(pedidoId)) {
            uiState.update {
                it.copy(errorAnexarFactura = "Ya hay una acción en curso sobre esta orden. Espera un momento.")
            }
            return
        }
        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        val rolCapturado = SessionManager.rol
        val emailCapturado = SessionManager.email
        val nombreCapturado = SessionManager.nombreUsuario

        val huellaActual = ComandoOperacionCompras.AnexarFactura(
            operacionId = "",
            farmaciaId = farmaciaCapturada,
            sucursalId = sucursalCapturada,
            usuarioEmail = emailCapturado,
            usuarioNombre = nombreCapturado,
            usuarioRol = rolCapturado,
            pedidoId = pedidoId,
            numeroFactura = numeroFactura,
            montoTotal = montoTotal,
            causaDiferencia = causaDiferencia,
            condicionPago = condicionPago,
            fechaVencimientoPago = fechaVencimientoPago,
            fechaEmisionPapel = fechaEmisionPapel,
            metodoPago = metodoPago,
            numeroComprobantePago = numeroComprobantePago
        ).calcularPayloadHuella()

        val opId = if (ultimoAnexarIntentoId.isNotBlank() && huellaUltimoAnexar == huellaActual) {
            ultimoAnexarIntentoId
        } else {
            UUID.randomUUID().toString().also {
                ultimoAnexarIntentoId = it
                huellaUltimoAnexar = huellaActual
            }
        }

        scope.launch {
            uiState.update { it.copy(anexandoFactura = true, errorAnexarFactura = null) }
            try {
                val cmd = ComandoOperacionCompras.AnexarFactura(
                    operacionId = opId,
                    farmaciaId = farmaciaCapturada,
                    sucursalId = sucursalCapturada,
                    usuarioEmail = emailCapturado,
                    usuarioNombre = nombreCapturado,
                    usuarioRol = rolCapturado,
                    pedidoId = pedidoId,
                    numeroFactura = numeroFactura,
                    montoTotal = montoTotal,
                    causaDiferencia = causaDiferencia,
                    condicionPago = condicionPago,
                    fechaVencimientoPago = fechaVencimientoPago,
                    fechaEmisionPapel = fechaEmisionPapel,
                    metodoPago = metodoPago,
                    numeroComprobantePago = numeroComprobantePago
                )
                val res = aplicarAnexar.ejecutar(cmd)
                when (res) {
                    is ResultadoOperacionFinanciera.Aplicada,
                    is ResultadoOperacionFinanciera.YaAplicada -> {
                        ultimoAnexarIntentoId = ""
                        huellaUltimoAnexar = ""
                        val estadoCuenta = ComprasHelper.describirEstadoCuentaAnexo(
                            condicionPago = condicionPago,
                            numeroComprobantePago = numeroComprobantePago
                        )
                        uiState.update {
                            it.copy(
                                mensajeExito = "Factura $numeroFactura anexada: $estadoCuenta.",
                                errorAnexarFactura = null
                            )
                        }
                    }
                    is ResultadoOperacionFinanciera.Conflicto -> {
                        ultimoAnexarIntentoId = ""
                        huellaUltimoAnexar = ""
                        uiState.update {
                            it.copy(errorAnexarFactura = "Conflicto al anexar factura: ${res.motivo}")
                        }
                    }
                    is ResultadoOperacionFinanciera.ErrorReintentable -> {
                        uiState.update {
                            it.copy(errorAnexarFactura = "Error de conexión al anexar factura: ${res.causa}. Reintenta.")
                        }
                    }
                    is ResultadoOperacionFinanciera.ErrorPermanente -> {
                        ultimoAnexarIntentoId = ""
                        huellaUltimoAnexar = ""
                        uiState.update {
                            it.copy(errorAnexarFactura = res.causa)
                        }
                    }
                    is ResultadoOperacionFinanciera.Pendiente -> {
                        uiState.update {
                            it.copy(errorAnexarFactura = null, mensajeInfo = res.mensaje.ifBlank { "Anexación en proceso." })
                        }
                    }
                    is ResultadoOperacionFinanciera.Desconocido -> {
                        uiState.update {
                            it.copy(errorAnexarFactura = "Estado de anexación no confirmado: ${res.motivo}. Verifica la factura antes de reintentar.")
                        }
                    }
                    is ResultadoOperacionFinanciera.Cancelada -> {
                        ultimoAnexarIntentoId = ""
                        huellaUltimoAnexar = ""
                        uiState.update {
                            it.copy(errorAnexarFactura = null, mensajeInfo = "Anexación cancelada: ${res.motivo}")
                        }
                    }
                }
            } finally {
                uiState.update { it.copy(anexandoFactura = false) }
                ordenLock.liberarOrden(pedidoId)
            }
        }
    }

    /**
     * Refresca la orden de compra y el índice de lotes con los datos vigentes del servidor tras un aviso de concurrencia.
     * Actualiza la lista reactiva de [ComprasUiState.pedidosAbiertos] y enlaza el ID de recepción (SSOT / R25).
     *
     * @param pedidoId Identificador de la orden a refrescar.
     */
    fun actualizarRecepcionConOrdenFresca(pedidoId: String) {
        if (pedidoId.isBlank()) return
        uiState.update {
            it.copy(
                mostrarAvisoOrdenActualizada = false,
                cargandoIndiceRecepcion = true,
                errorRecepcion = null
            )
        }
        val genCapturada = generacionContexto.get()
        scope.launch {
            val resPedido = pedidoCompraRepository.leerPedidoAbierto(pedidoId)
            if (esRespuestaTardiaDeSede(genCapturada, generacionContexto.get())) return@launch

            resPedido.fold(
                onSuccess = { ordenFresca ->
                    if (ordenFresca == null || !MaquinaEstadosPedido.puedeRecibir(ordenFresca.estado)) {
                        uiState.update {
                            it.copy(
                                cargandoIndiceRecepcion = false,
                                mostrarAvisoOrdenCerrada = true
                            )
                        }
                        return@launch
                    }

                    val resLotes = pedidoCompraRepository.cargarIndiceLotesDeProductos(ordenFresca.items.map { it.productoId })
                    if (esRespuestaTardiaDeSede(genCapturada, generacionContexto.get())) return@launch

                    uiState.update { s ->
                        val listaAbiertos = if (s.pedidosAbiertos.any { it.id == ordenFresca.id }) {
                            s.pedidosAbiertos.map { if (it.id == ordenFresca.id) ordenFresca else it }
                        } else {
                            s.pedidosAbiertos + ordenFresca
                        }
                        resLotes.fold(
                            onSuccess = { indice ->
                                s.copy(
                                    pedidosAbiertos = listaAbiertos,
                                    pedidoParaRecepcionarId = ordenFresca.id,
                                    indiceLotesOrden = indice,
                                    errorIndiceLotes = null,
                                    cargandoIndiceRecepcion = false,
                                    mostrarAvisoOrdenActualizada = false
                                )
                            },
                            onFailure = { e ->
                                s.copy(
                                    pedidosAbiertos = listaAbiertos,
                                    pedidoParaRecepcionarId = ordenFresca.id,
                                    indiceLotesOrden = emptyMap(),
                                    errorIndiceLotes = e.message ?: e.toString(),
                                    cargandoIndiceRecepcion = false,
                                    mostrarAvisoOrdenActualizada = false
                                )
                            }
                        )
                    }
                },
                onFailure = { e ->
                    uiState.update {
                        it.copy(
                            cargandoIndiceRecepcion = false,
                            errorRecepcion = "No se pudo actualizar la orden: ${e.message ?: e.toString()}"
                        )
                    }
                }
            )
        }
    }

    fun descartarAvisosOrden() {
        uiState.update {
            it.copy(
                mostrarAvisoOrdenActualizada = false,
                mostrarAvisoOrdenCerrada = false
            )
        }
    }

    fun limpiarPorCambioDeSucursal() {
        presenciaJob?.cancel()
        presenciaJob = null
        val pedidoCerrando = uiState.value.pedidoParaRecepcionar
        val farmaciaCerrando = uiState.value.farmaciaRecepcionActiva
        val sucursalCerrando = uiState.value.sucursalRecepcionActiva
        if (pedidoCerrando != null) {
            limpiarPresenciaCondicional(farmaciaCerrando, sucursalCerrando, pedidoCerrando.id)
        }
        ultimoAnexarIntentoId = ""
        huellaUltimoAnexar = ""
        descartarAvisosOrden()
    }
}
