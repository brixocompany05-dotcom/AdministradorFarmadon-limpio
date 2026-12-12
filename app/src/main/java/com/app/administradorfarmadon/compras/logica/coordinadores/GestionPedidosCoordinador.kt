package com.app.administradorfarmadon.compras.logica.coordinadores

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.PedidoCompraRepository
import com.app.administradorfarmadon.compras.datos.ResultadoDescarteProducto
import com.app.administradorfarmadon.compras.datos.ResultadoExisteCarrito
import com.app.administradorfarmadon.compras.datos.handlers.ClasificadorErrorFirestore
import com.app.administradorfarmadon.compras.logica.*
import com.app.administradorfarmadon.compras.modelo.ErrorEnvioPedido
import com.app.administradorfarmadon.compras.modelo.PedidoProveedor
import com.app.administradorfarmadon.compras.modelo.esRespuestaTardiaDeSede
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinador de ciclo de vida de órdenes y pedidos a proveedor (R5.1, R9, R14).
 *
 * Responsabilidad única:
 * Emisión indivisible de órdenes con precios vigentes leídos del servidor,
 * cancelación protegida por candado, cierre con ajuste y descarte de productos por quiebre de stock.
 */
class GestionPedidosCoordinador(
    private val uiState: MutableStateFlow<ComprasUiState>,
    private val scope: CoroutineScope,
    private val generacionContexto: AtomicInteger,
    private val ordenLock: AccionesOrdenLock,
    private val pedidoCompraRepository: PedidoCompraRepository,
    private val inventarioRepository: InventarioFirestoreRepository? = null,
    private val carritoGestor: ReposicionCarritoGestor,
    private val aplicarDescartarFaltantes: com.app.administradorfarmadon.compras.casos.AplicarDescartarFaltantesPedido = com.app.administradorfarmadon.compras.casos.AplicarDescartarFaltantesPedido()
) {
    companion object {
        private const val TAG = "GestionPedidosCoordinador"

        /**
         * Traduce una causa de falla durante el envío de pedidos a un mensaje claro y comprensible
         * para el operador (R3, R19), sin exponer trazas técnicas ni cadenas crudas de Firebase.
         */
        fun traducirErrorEnvio(
            e: Throwable,
            avisoBorrador: String = "",
            esFallaRed: ((Throwable) -> Boolean)? = null
        ): String {
            return when (e) {
                is ErrorEnvioPedido -> e.mensajeCompleto()
                else -> {
                    val esRed = (esFallaRed?.invoke(e) == true) || ClasificadorErrorFirestore.esErrorReintentable(e)
                    if (esRed) {
                        "Se interrumpió la conexión al procesar el pedido. No sabemos si la orden quedó registrada: revisa 'PEDIDOS' a la derecha antes de reintentar. Reintentar no duplica la orden."
                    } else {
                        val sufijoBorrador = if (avisoBorrador.isNotBlank()) " $avisoBorrador" else ""
                        "Ocurrió un inconveniente al procesar la orden.$sufijoBorrador"
                    }
                }
            }
        }

        /**
         * Traduce errores en acciones sobre órdenes (cancelar, cerrar con ajuste) a mensajes en lenguaje simple (R3, R19).
         */
        fun traducirErrorAccionOrden(
            e: Throwable,
            accion: String,
            esFallaRed: ((Throwable) -> Boolean)? = null
        ): String {
            if ((esFallaRed?.invoke(e) == true) || ClasificadorErrorFirestore.esErrorReintentable(e)) {
                return "Se interrumpió la conexión al $accion la orden. Revisa la lista de pedidos para verificar el estado."
            }
            val raw = e.message.orEmpty()
            return when {
                raw.contains("recibiendo", ignoreCase = true) -> raw
                raw.contains("entregas parciales", ignoreCase = true) -> raw
                raw.contains("no existe", ignoreCase = true) -> "La orden seleccionada ya no existe en el servidor."
                raw.contains("Transición prohibida", ignoreCase = true) -> "El estado de la orden ya no permite esta acción."
                raw.contains("ajuste", ignoreCase = true) && raw.contains("estado", ignoreCase = true) -> raw
                else -> "No se pudo $accion la orden. Revisa su estado en la lista de pedidos."
            }
        }
    }

    fun confirmarPedidoEnviado(pedido: PedidoProveedor) {
        if (uiState.value.enviandoPedido) return
        val provKey = claveLocalProveedor(pedido.proveedorId, pedido.proveedorNombre)
        if (carritoGestor.hayTrabajoPendiente(provKey)) {
            return
        }

        if (pedido.itemsValidos.isEmpty()) {
            uiState.update { it.copy(mensajeError = "El pedido no tiene productos con cantidad mayor a 0.") }
            return
        }

        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        val provId = resolverProveedorUnico(
            id = pedido.proveedorId,
            ruc = pedido.proveedorRuc,
            nombre = pedido.proveedorNombre,
            proveedores = uiState.value.proveedores
        )?.id ?: pedido.proveedorId.takeIf { it.isNotBlank() }

        val claveIntento = provId ?: pedido.proveedorNombre
        val idEnvio = carritoGestor.obtenerOCrearIdEnvio(claveIntento)
        val seleccionesUi = uiState.value.presentacionesCarrito[provKey]
            ?: provId?.let { uiState.value.presentacionesCarrito[it] }
            ?: uiState.value.presentacionesCarrito[pedido.proveedorNombre]
            ?: emptyMap()

        val genCapturada = generacionContexto.get()
        uiState.update { it.copy(enviandoPedido = true) }
        scope.launch {
            try {
                if (esRespuestaTardiaDeSede(genCapturada, generacionContexto.get())) {
                    Log.w(TAG, "Envío cancelado/descartado por cambio de contexto")
                    return@launch
                }

                if (SessionManager.clienteIdGarantizado != farmaciaCapturada ||
                    SessionManager.sucursalIdEfectiva != sucursalCapturada
                ) {
                    uiState.update {
                        it.copy(
                            mensajeError = "Cambiaste de sede antes del envío. Entra a la sede correcta para enviar el pedido."
                        )
                    }
                    return@launch
                }

                val resultado = pedidoCompraRepository.enviarPedidoDesdeCarrito(
                    proveedorId = provId ?: "",
                    proveedorNombre = pedido.proveedorNombre,
                    proveedorRuc = pedido.proveedorRuc,
                    proveedorTelefono = pedido.proveedorTelefono,
                    ticketId = idEnvio,
                    usuarioNombre = SessionManager.nombreUsuario,
                    farmaciaIdParam = farmaciaCapturada,
                    sucursalIdParam = sucursalCapturada,
                    sumarAOrdenExistente = pedido.sumarAOrdenExistente,
                    seleccionesUi = seleccionesUi
                )

                if (esRespuestaTardiaDeSede(genCapturada, generacionContexto.get())) {
                    Log.w(TAG, "Resultado de confirmación de pedido descartado por cambio de sede posterior")
                    return@launch
                }

                resultado.fold(
                    onSuccess = { pedidoCreado ->
                        carritoGestor.limpiarTrasEnvioExitoso(
                            proveedorNombre = pedido.proveedorNombre,
                            proveedorId = pedido.proveedorId,
                            provId = provId,
                            claveIntento = claveIntento,
                            totalUnidades = pedidoCreado.totalUnidades,
                            numeroOrden = pedidoCreado.numeroOrden,
                            estado = pedidoCreado.estado
                        )
                        val mensaje = if (pedidoCreado.bitacora.lastOrNull()?.tipo == "EDICION") {
                            "Se agregaron los productos a la orden por recibir (${pedidoCreado.numeroOrden})."
                        } else {
                            "Orden creada correctamente (${pedidoCreado.numeroOrden})."
                        }
                        uiState.update {
                            it.copy(
                                mensajeExito = mensaje,
                                mensajeError = null
                            )
                        }
                    },
                    onFailure = { e ->
                        if (e is ErrorEnvioPedido.ProveedorConExpedientePendiente) {
                            // La escucha viva convierte la pantalla en el expediente
                            // pendiente y desactiva el envío; no se interrumpe con
                            // un aviso que la persona tendría que cerrar.
                            uiState.update { it.copy(mensajeError = null) }
                        } else {
                            procesarFallaEnvio(
                                e = e,
                                pedido = pedido,
                                provId = provId,
                                claveIntento = claveIntento,
                                provKey = provKey,
                                farmaciaCapturada = farmaciaCapturada,
                                sucursalCapturada = sucursalCapturada
                            )
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                procesarFallaEnvio(
                    e = e,
                    pedido = pedido,
                    provId = provId,
                    claveIntento = claveIntento,
                    provKey = provKey,
                    farmaciaCapturada = farmaciaCapturada,
                    sucursalCapturada = sucursalCapturada
                )
            } finally {
                uiState.update { it.copy(enviandoPedido = false) }
            }
        }
    }

    /**
     * Traduce una causa de falla durante el envío de pedidos a un mensaje claro y comprensible
     * para el operador (R3, R19), sin exponer trazas técnicas ni cadenas crudas de Firebase.
     */
    internal fun traducirErrorEnvio(
        e: Throwable,
        avisoBorrador: String = ""
    ): String = Companion.traducirErrorEnvio(e, avisoBorrador) { carritoGestor.esFallaDeRed(it) }

    /**
     * Procesa de forma unificada cualquier fallo en la confirmación del pedido (R3, R9, R25).
     */
    private suspend fun procesarFallaEnvio(
        e: Throwable,
        pedido: PedidoProveedor,
        provId: String?,
        claveIntento: String,
        provKey: String,
        farmaciaCapturada: String,
        sucursalCapturada: String
    ) {
        Log.e(TAG, "Falla al procesar pedido (${pedido.proveedorNombre}): ${e.message}", e)
        if ((e.message ?: "").contains("ya fue guardada", ignoreCase = true) || e is ErrorEnvioPedido.TicketYaProcesado) {
            carritoGestor.removerIdEnvio(claveIntento)
            carritoGestor.removerIdEnvio(provKey)
        }

        val avisoBorrador = if (e is ErrorEnvioPedido) {
            ""
        } else {
            val resultadoBorrador = pedidoCompraRepository.comprobarExisteCarrito(
                proveedorNombre = pedido.proveedorNombre,
                proveedorId = provId,
                farmaciaIdParam = farmaciaCapturada,
                sucursalIdParam = sucursalCapturada
            )
            when (resultadoBorrador) {
                ResultadoExisteCarrito.EXISTE -> "El pedido sigue en el borrador; reintenta."
                ResultadoExisteCarrito.NO_EXISTE -> "No está el borrador; revisa Enviados por si la orden ya salió."
                ResultadoExisteCarrito.NO_SE_PUDO_VERIFICAR -> "No pude comprobar el borrador (red). No se borró nada."
            }
        }

        val mensajeErrorFinal = traducirErrorEnvio(e, avisoBorrador)
        uiState.update { it.copy(mensajeError = mensajeErrorFinal) }
    }

    /**
     * Traduce errores en acciones sobre órdenes (cancelar, cerrar con ajuste) a mensajes en lenguaje simple (R3, R19).
     */
    internal fun traducirErrorAccionOrden(e: Throwable, accion: String): String =
        Companion.traducirErrorAccionOrden(e, accion) { carritoGestor.esFallaDeRed(it) }

    /**
     * Cancela formalmente una orden de compra emitida protegiendo la mutación con el candado
     * unificado [AccionesOrdenLock.intentarOrden] (R9 / Blindaje de Concurrencia).
     *
     * @param pedidoId ID de la orden a cancelar.
     * @param onResultado Callback con el resultado booleano y mensaje de respuesta.
     */
    fun cancelarPedidoEnviado(pedidoId: String, onResultado: ((Boolean, String) -> Unit)? = null) {
        val orden = uiState.value.pedidosAbiertos.find { it.id == pedidoId }
        if (orden != null && !MaquinaEstadosPedido.puedeCancelar(orden.estado, orden.totalEntregasFisicas)) {
            val msg = "No se puede cancelar: la orden está en estado '${orden.estado}' o ya tiene entregas parciales."
            uiState.update { it.copy(mensajeError = msg) }
            onResultado?.invoke(false, msg)
            return
        }
        if (!ordenLock.intentarOrden(pedidoId)) {
            onResultado?.invoke(false, "Hay una acción en curso sobre esta orden.")
            return
        }
        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        scope.launch {
            try {
                pedidoCompraRepository.cancelarPedido(pedidoId, farmaciaCapturada, sucursalCapturada, SessionManager.nombreUsuario).fold(
                    onSuccess = {
                        val msg = "Pedido cancelado correctamente."
                        uiState.update { it.copy(mensajeExito = msg) }
                        onResultado?.invoke(true, msg)
                    },
                    onFailure = { e ->
                        Log.e(TAG, "Error al cancelar pedido $pedidoId: ${e.message}", e)
                        val msg = traducirErrorAccionOrden(e, "cancelar")
                        uiState.update { it.copy(mensajeError = msg) }
                        onResultado?.invoke(false, msg)
                    }
                )
            } finally {
                ordenLock.liberarOrden(pedidoId)
            }
        }
    }

    /**
     * Cierra anticipadamente una orden de compra registrando un ajuste por quiebre de stock o faltante.
     * Protegido por candado unificado [AccionesOrdenLock.intentarOrden].
     *
     * @param pedidoId ID de la orden a cerrar con ajuste.
     * @param motivo Justificación del cierre.
     * @param onResultado Callback con el resultado booleano y mensaje de respuesta.
     */
    fun cerrarOrdenConAjuste(
        pedidoId: String,
        motivo: String = "Quiebre de stock en proveedor",
        onResultado: ((Boolean, String) -> Unit)? = null
    ) {
        val orden = uiState.value.pedidosAbiertos.find { it.id == pedidoId }
        if (orden != null && !MaquinaEstadosPedido.puedeCerrarConAjuste(orden.estado, orden.totalEntregasFisicas)) {
            val msg = "No se puede cerrar con ajuste: la orden está en estado '${orden.estado}'."
            uiState.update { it.copy(mensajeError = msg) }
            onResultado?.invoke(false, msg)
            return
        }
        if (!ordenLock.intentarOrden(pedidoId)) {
            onResultado?.invoke(false, "Hay una acción en curso sobre esta orden.")
            return
        }
        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        scope.launch {
            try {
                pedidoCompraRepository.cerrarOrdenConAjuste(pedidoId, motivo, farmaciaCapturada, sucursalCapturada).fold(
                    onSuccess = {
                        val msg = "Orden cerrada con ajuste correctamente."
                        uiState.update { it.copy(mensajeExito = msg) }
                        onResultado?.invoke(true, msg)
                    },
                    onFailure = { e ->
                        Log.e(TAG, "Error al cerrar orden con ajuste $pedidoId: ${e.message}", e)
                        val msg = traducirErrorAccionOrden(e, "cerrar con ajuste")
                        uiState.update { it.copy(mensajeError = msg) }
                        onResultado?.invoke(false, msg)
                    }
                )
            } finally {
                ordenLock.liberarOrden(pedidoId)
            }
        }
    }

    /**
     * Descarta ítems faltantes en una orden de compra abierta delegando la operación atómica
     * en el caso de uso inyectado [AplicarDescartarFaltantesPedido] (R5.1).
     *
     * @param pedidoId ID de la orden de compra.
     * @param productoIds Lista de productos a descartar por quiebre en proveedor.
     * @param onResultado Callback con el resultado booleano y mensaje de respuesta.
     */
    fun descartarFaltantesPedido(
        pedidoId: String,
        productoIds: List<String>,
        onResultado: ((Boolean, String) -> Unit)? = null
    ) {
        val orden = uiState.value.pedidosAbiertos.find { it.id == pedidoId }
        if (orden != null && orden.estado != "ENVIADO" && orden.estado != "ENTREGA_PARCIAL") {
            val msg = "No se puede descartar faltantes: la orden está en estado '${orden.estado}'."
            uiState.update { it.copy(mensajeError = msg) }
            onResultado?.invoke(false, msg)
            return
        }
        if (!ordenLock.intentarOrden(pedidoId)) {
            onResultado?.invoke(false, "Hay una acción en curso sobre esta orden.")
            return
        }
        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        scope.launch {
            try {
                val comando = ComandoOperacionCompras.DescartarFaltantesPedido(
                    operacionId = java.util.UUID.randomUUID().toString(),
                    farmaciaId = farmaciaCapturada,
                    sucursalId = sucursalCapturada,
                    usuarioEmail = SessionManager.email,
                    usuarioNombre = SessionManager.nombreUsuario,
                    pedidoId = pedidoId,
                    productoIds = productoIds
                )
                val resultado = aplicarDescartarFaltantes.ejecutar(comando)
                when (resultado) {
                    is ResultadoOperacionFinanciera.Aplicada -> {
                        val msg = "Faltantes descartados correctamente."
                        uiState.update { it.copy(mensajeExito = msg) }
                        onResultado?.invoke(true, msg)
                    }
                    is ResultadoOperacionFinanciera.YaAplicada -> {
                        val msg = "El descarte ya estaba registrado; no se duplicó."
                        uiState.update { it.copy(mensajeExito = msg) }
                        onResultado?.invoke(true, msg)
                    }
                    is ResultadoOperacionFinanciera.Conflicto -> {
                        val msg = "Conflicto: ${resultado.motivo}"
                        uiState.update { it.copy(mensajeError = msg) }
                        onResultado?.invoke(false, msg)
                    }
                    is ResultadoOperacionFinanciera.ErrorPermanente -> {
                        val msg = resultado.causa
                        uiState.update { it.copy(mensajeError = msg) }
                        onResultado?.invoke(false, msg)
                    }
                    is ResultadoOperacionFinanciera.ErrorReintentable -> {
                        val msg = resultado.causa
                        uiState.update { it.copy(mensajeError = msg) }
                        onResultado?.invoke(false, msg)
                    }
                    is ResultadoOperacionFinanciera.Pendiente -> {
                        val msg = resultado.mensaje
                        uiState.update { it.copy(mensajeError = msg) }
                        onResultado?.invoke(false, msg)
                    }
                    is ResultadoOperacionFinanciera.Desconocido -> {
                        val msg = resultado.motivo
                        uiState.update { it.copy(mensajeError = msg) }
                        onResultado?.invoke(false, msg)
                    }
                    is ResultadoOperacionFinanciera.Cancelada -> {
                        val msg = resultado.motivo
                        uiState.update { it.copy(mensajeError = msg) }
                        onResultado?.invoke(false, msg)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error al descartar faltantes en orden $pedidoId: ${e.message}", e)
                val msg = traducirErrorAccionOrden(e, "descartar faltantes de")
                uiState.update { it.copy(mensajeError = msg) }
                onResultado?.invoke(false, msg)
            } finally {
                ordenLock.liberarOrden(pedidoId)
            }
        }
    }



    fun consumirEnvioExitoso() {
        uiState.update { it.consumirEnvioExitoso() }
    }

    fun cerrarDialogoErrorEnvio() {
        uiState.update { it.copy(dialogoErrorEnvio = null) }
    }
}
