package com.app.administradorfarmadon.ventas.devoluciones.logica

import android.content.Context
import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.fisicoPorUnidadDePresentacion
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.logica.DiagnosticoOperacionPos
import com.app.administradorfarmadon.ventas.compartido.logica.ReglaBloqueoTurnoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemCambioNuevo
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.devoluciones.cambio.logica.ConstructorCambio
import com.app.administradorfarmadon.ventas.devoluciones.cambio.logica.ReglaCambioPos
import com.app.administradorfarmadon.ventas.devoluciones.ejecucion.logica.GestorEjecucionDevolucion
import com.app.administradorfarmadon.ventas.devoluciones.reembolso.logica.GestorReembolsoDevolucion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Dueño del acto de cambio (nota de crédito + venta nueva). Si la venta nueva
 * falla, la nota queda a salvo y se ofrece completarla sin repetir la
 * devolución: nada se pierde en el camino (R3/R9). Con devolución o cambio en
 * curso no se toca nada.
 */
internal class CoordinadorCambioDev(
    private val scope: CoroutineScope,
    private val leer: () -> DevolucionesUiState,
    private val actualizar: ((DevolucionesUiState) -> DevolucionesUiState) -> Unit,
    private val inventarioRepository: InventarioFirestoreRepository,
    private val gestorReembolso: GestorReembolsoDevolucion,
    private val gestorEjecucion: GestorEjecucionDevolucion,
    private val ventasRepository: VentasRepository,
    private val alCancelarObservadorVenta: () -> Unit,
    private val alVerificarPendientes: () -> Unit,
    private val alImprimirCambio: (Context?, DevolucionVenta, Venta, ClienteDeVenta, String) -> Unit,
    private val alImprimirTicketVenta: (Context?, Venta) -> Unit
) {
    private var jobBusquedaCambio: Job? = null
    private val moldesCambio = mutableMapOf<String, MoldeProductos>()

    fun cancelarTodo() {
        cancelarBusqueda()
    }

    fun cancelarBusqueda() {
        jobBusquedaCambio?.cancel()
    }

    fun limpiarMoldes() {
        moldesCambio.clear()
    }

    fun onBusquedaCambioChange(texto: String) {
        if (leer().procesandoCambio || leer().procesandoDevolucion) return
        actualizar { it.copy(busquedaCambio = texto) }
        jobBusquedaCambio?.cancel()
        if (texto.trim().isBlank()) {
            actualizar { it.copy(buscandoCambio = false, resultadosCambio = emptyList(), busquedaCambioTruncada = false) }
            return
        }
        jobBusquedaCambio = scope.launch {
            delay(300)
            actualizar { it.copy(buscandoCambio = true) }
            try {
                val farmaciaId = SessionManager.clienteIdGarantizado
                val sucursalId = SessionManager.sucursalIdEfectiva
                if (farmaciaId.isBlank() || sucursalId.isBlank()) {
                    actualizar { it.copy(buscandoCambio = false, resultadosCambio = emptyList()) }
                    return@launch
                }
                val res = inventarioRepository.buscarTodoLoQueCoincida(
                    farmaciaId = farmaciaId,
                    sucursalId = sucursalId,
                    texto = texto,
                    maximoResultados = 300
                )
                res.productos.forEach { moldesCambio[it.indice] = it }
                actualizar {
                    it.copy(
                        buscandoCambio = false,
                        resultadosCambio = res.productos,
                        busquedaCambioTruncada = res.truncada,
                        error = null
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e(TAG, "Error buscando productos para cambio: ${e.message}", e)
                actualizar {
                    it.copy(
                        buscandoCambio = false,
                        resultadosCambio = emptyList(),
                        error = e.message ?: "Error al buscar producto"
                    )
                }
            }
        }
    }

    fun limpiarBusquedaCambio() {
        cancelarBusqueda()
        actualizar { it.copy(busquedaCambio = "", buscandoCambio = false, resultadosCambio = emptyList(), busquedaCambioTruncada = false) }
    }

    fun togglePresentaciones(productoId: String) {
        if (leer().procesandoDevolucion || leer().procesandoCambio) return
        val actual = leer().presentacionesExpandidas
        actualizar {
            it.copy(
                presentacionesExpandidas = if (actual.contains(productoId)) actual - productoId else actual + productoId
            )
        }
    }

    fun agregarItemNuevo(producto: MoldeProductos, presentacion: PresentacionProducto) {
        if (leer().procesandoCambio || leer().procesandoDevolucion) return
        val simPrecio = try { SessionManager.monedaSimbolo.ifBlank { "S/" } } catch (_: Exception) { "S/" }
        val eval = ReglaCambioPos.evaluar(producto, presentacion, simPrecio)
        if (!eval.sePuedeAgregar) {
            actualizar { it.copy(error = eval.mensajeHumano) }
            return
        }
        val maxDisponible = eval.stockVendible
        if (maxDisponible <= 0) {
            actualizar { it.copy(error = "El producto '${producto.nombre}' no cuenta con stock disponible en lotes vigentes.") }
            return
        }
        moldesCambio[producto.indice] = producto
        val actual = leer().itemsNuevos.toMutableList()
        val idx = actual.indexOfFirst { it.productoId == producto.indice && it.presentacionId == presentacion.presentacionId }
        if (idx >= 0) {
            val previo = actual[idx]
            val nuevaCant = (previo.cantidad + 1).coerceAtMost(maxDisponible)
            if (nuevaCant == previo.cantidad) {
                actualizar { it.copy(error = "Solo quedan $maxDisponible ${presentacion.nombre} disponibles en stock.") }
                return
            }
            actual[idx] = previo.copy(cantidad = nuevaCant)
        } else {
            actual.add(
                ItemCambioNuevo(
                    productoId = producto.indice,
                    nombreProducto = producto.nombre,
                    presentacionId = presentacion.presentacionId,
                    presentacionNombre = presentacion.nombre,
                    cantidad = 1,
                    precioUnitario = presentacion.precioventa,
                    requiereReceta = producto.requiereReceta,
                    recetaVerificada = false,
                    unidadesPorPresentacion = producto.fisicoPorUnidadDePresentacion(presentacion.presentacionId)
                )
            )
        }
        actualizar { it.copy(itemsNuevos = actual, error = null) }
    }

    fun setCantidadNuevo(productoId: String, presentacionId: String, cantidad: Int) {
        if (leer().procesandoCambio || leer().procesandoDevolucion) return
        val actual = leer().itemsNuevos.toMutableList()
        val idx = actual.indexOfFirst { it.productoId == productoId && it.presentacionId == presentacionId }
        if (idx < 0) return
        if (cantidad <= 0) {
            actual.removeAt(idx)
        } else {
            val molde = moldesCambio[productoId]
                ?: run {
                    actualizar { it.copy(error = "Vuelve a buscar el producto para verificar stock.") }
                    return
                }
            val pres = molde.presentaciones.firstOrNull { it.presentacionId == presentacionId }
                ?: run {
                    actualizar { it.copy(error = "Presentación no encontrada en producto.") }
                    return
                }
            val simPrecio = try { SessionManager.monedaSimbolo.ifBlank { "S/" } } catch (_: Exception) { "S/" }
            val eval = ReglaCambioPos.evaluar(molde, pres, simPrecio)
            val maximo = eval.stockVendible
            if (cantidad > maximo) {
                actualizar { it.copy(error = "Solo quedan $maximo disponibles en stock.") }
                return
            }
            actual[idx] = actual[idx].copy(cantidad = cantidad)
        }
        actualizar { it.copy(itemsNuevos = actual, error = null) }
    }

    fun quitarItemNuevo(productoId: String, presentacionId: String) {
        if (leer().procesandoCambio || leer().procesandoDevolucion) return
        actualizar {
            it.copy(itemsNuevos = it.itemsNuevos.filterNot { i -> i.productoId == productoId && i.presentacionId == presentacionId })
        }
    }

    fun toggleRecetaNuevo(productoId: String, presentacionId: String, verificada: Boolean) {
        if (leer().procesandoCambio || leer().procesandoDevolucion) return
        actualizar { estado ->
            estado.copy(
                itemsNuevos = estado.itemsNuevos.map { i ->
                    if (i.productoId == productoId && i.presentacionId == presentacionId && i.requiereReceta) {
                        i.copy(recetaVerificada = verificada)
                    } else i
                }
            )
        }
    }

    fun setMetodoNuevo(instanciaId: String) {
        if (leer().procesandoCambio || leer().procesandoDevolucion) return
        actualizar { it.copy(metodoNuevoId = instanciaId) }
    }

    fun confirmarCambio(context: Context? = null) {
        val estado = leer()
        if (estado.procesandoCambio || estado.procesandoDevolucion) return

        val validacionBase = gestorReembolso.validarPrecondiciones(estado)
        if (validacionBase.isFailure) {
            actualizar { it.copy(error = validacionBase.exceptionOrNull()?.message) }
            return
        }

        val venta = estado.ventaSeleccionada ?: return
        val evalPlazo = ReglaPlazoDevolucion.evaluar(venta, estado.plazoDiasDevolucion)
        if (!evalPlazo.dentroDePlazo) {
            actualizar { it.copy(error = evalPlazo.mensajeBloqueo) }
            return
        }

        if (estado.itemsNuevos.isEmpty()) {
            actualizar { it.copy(error = "Elige qué producto(s) se lleva el cliente a cambio.") }
            return
        }
        if (!estado.recetaNuevosOk) {
            actualizar { it.copy(error = "Marca la receta como verificada en cada producto nuevo que la requiere.") }
            return
        }
        val metodoNuevo = estado.metodoNuevoSeleccionado
        if (metodoNuevo == null) {
            actualizar { it.copy(error = "Elige el método con que se cobra lo nuevo.") }
            return
        }
        val params = ConstructorCambio.paramsDevolucion(venta, estado.itemsSeleccionados, estado.condicionesPorItem)
        if (params.isEmpty()) {
            actualizar { it.copy(error = "No hay productos seleccionados para devolver.") }
            return
        }
        val itemsVenta = ConstructorCambio.itemsVentaNuevos(estado.itemsNuevos)
        val totalNuevo = estado.totalNuevos
        val pagos = ConstructorCambio.pagosNuevos(estado.metodoNuevoSeleccionado, totalNuevo)
        if (pagos.isEmpty()) {
            actualizar { it.copy(error = "Elige el método con que se cobra lo nuevo.") }
            return
        }

        val metodoInstancia = estado.instanciaReembolsoSeleccionada
        val tipoReembolso = metodoInstancia?.tipoId ?: "EFECTIVO"
        val idemDev = estado.idempotenciaIdActual.ifBlank { "dev_${UUID.randomUUID()}" }
        val idemVenta = estado.idemCambioActual.ifBlank { "v_${UUID.randomUUID()}" }
        val confirmaReceta = estado.recetaNuevosOk && estado.itemsNuevos.any { it.requiereReceta }
        val recetaPor = if (confirmaReceta) SessionManager.nombreUsuario else ""
        val recetaEnMs = if (confirmaReceta) HoraServidor.ahoraMs() else 0L

        actualizar { it.copy(idemCambioActual = idemVenta) }

        scope.launch {
            actualizar { it.copy(procesandoCambio = true, error = null) }

            val res = gestorEjecucion.ejecutarCambio(
                venta = venta,
                itemsADevolver = params,
                motivo = estado.motivo,
                tipoReembolso = tipoReembolso,
                idemDevolucion = idemDev,
                itemsNuevos = itemsVenta,
                pagosNuevos = pagos,
                idemVentaNueva = idemVenta,
                confirmoRecetaNueva = estado.recetaNuevosOk,
                recetaVerificadaPor = recetaPor,
                recetaVerificadaEnMs = recetaEnMs
            )

            res.onSuccess { cambio ->
                if (cambio.ventaNueva != null) {
                    alCancelarObservadorVenta()
                    limpiarMoldes()
                    actualizar {
                        it.copy(
                            procesandoCambio = false,
                            cambioPendiente = null,
                            ventaSeleccionada = null,
                            itemsSeleccionados = emptyMap(),
                            condicionesPorItem = emptyMap(),
                            motivo = "",
                            idempotenciaIdActual = "",
                            idemCambioActual = "",
                            itemsNuevos = emptyList(),
                            busquedaCambio = "",
                            resultadosCambio = emptyList(),
                            mensajeExito = "Cambio completo: NC ${cambio.devolucion.numeroCompleto} + ${cambio.ventaNueva.numeroCompleto}." + detalleMermaDev(cambio.devolucion)
                        )
                    }
                    alImprimirCambio(context, cambio.devolucion, cambio.ventaNueva, venta.cliente, venta.simbolo)
                    alVerificarPendientes()
                } else {
                    actualizar {
                        it.copy(
                            procesandoCambio = false,
                            cambioPendiente = CambioPendienteUi(
                                devolucion = cambio.devolucion,
                                itemsNuevos = estado.itemsNuevos,
                                cliente = venta.cliente,
                                idemVentaNueva = idemVenta,
                                confirmoReceta = estado.recetaNuevosOk,
                                errorVenta = cambio.errorVentaPendiente
                            ),
                            error = "Nota ${cambio.devolucion.numeroCompleto} emitida, pero la venta nueva falló: ${cambio.errorVentaPendiente}. Puedes completarla sin repetir la devolución."
                        )
                    }
                }
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                actualizar {
                    it.copy(
                        procesandoCambio = false,
                        error = diag.mensajeCompleto()
                    )
                }
            }
        }
    }

    fun completarVentaPendiente(context: Context? = null) {
        val pendiente = leer().cambioPendiente ?: return
        val estado = leer()
        if (estado.procesandoCambio || estado.procesandoDevolucion) return

        val checkTurno = ReglaBloqueoTurnoCaja.validarOperacionMutante(
            estado.estadoCaja,
            "cobrar o registrar ventas",
            SessionManager.idCajera
        )
        if (checkTurno.isFailure) {
            actualizar { it.copy(error = checkTurno.exceptionOrNull()?.message) }
            return
        }

        scope.launch {
            actualizar { it.copy(procesandoCambio = true, error = null) }
            val fuenteNuevos = if (pendiente.itemsNuevos.isNotEmpty()) pendiente.itemsNuevos else leer().itemsNuevos
            if (fuenteNuevos.isEmpty()) {
                actualizar {
                    it.copy(procesandoCambio = false, error = "Elige qué se lleva el cliente.")
                }
                return@launch
            }
            val itemsVenta = ConstructorCambio.itemsVentaNuevos(fuenteNuevos)
            val totalNuevo = kotlin.math.round(fuenteNuevos.sumOf { it.subtotal } * 100.0) / 100.0
            val pagos = ConstructorCambio.pagosNuevos(leer().metodoNuevoSeleccionado, totalNuevo)
            if (pagos.isEmpty()) {
                actualizar {
                    it.copy(procesandoCambio = false, error = "El método de cobro ya no está activo. Elige otro en el cambio.")
                }
                return@launch
            }
            val confirmoReceta = if (pendiente.itemsNuevos.isNotEmpty()) pendiente.confirmoReceta else leer().recetaNuevosOk

            val res = gestorEjecucion.completarVentaPendiente(
                devolucionId = pendiente.devolucion.id,
                devolucionNumero = pendiente.devolucion.numeroCompleto,
                itemsNuevos = itemsVenta,
                clienteNuevo = pendiente.cliente,
                pagosNuevos = pagos,
                idemVentaNueva = pendiente.idemVentaNueva,
                confirmoRecetaNueva = confirmoReceta
            )

            res.onSuccess { venta ->
                limpiarMoldes()
                actualizar {
                    it.copy(
                        procesandoCambio = false,
                        cambioPendiente = null,
                        ventaSeleccionada = null,
                        itemsSeleccionados = emptyMap(),
                        condicionesPorItem = emptyMap(),
                        motivo = "",
                        idempotenciaIdActual = "",
                        idemCambioActual = "",
                        itemsNuevos = emptyList(),
                        mensajeExito = "Venta del cambio completada: ${venta.numeroCompleto}." + detalleMermaDev(pendiente.devolucion)
                    )
                }
                alImprimirTicketVenta(context, venta)
                alVerificarPendientes()
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                actualizar {
                    it.copy(
                        procesandoCambio = false,
                        cambioPendiente = pendiente.copy(errorVenta = diag.mensajeCompleto()),
                        error = diag.mensajeCompleto()
                    )
                }
            }
        }
    }

    fun descartarCambioPendiente() {
        if (leer().procesandoCambio) return
        val devId = leer().cambioPendiente?.devolucion?.id.orEmpty()
        if (devId.isBlank()) {
            actualizar {
                it.copy(
                    cambioPendiente = null,
                    itemsNuevos = emptyList(),
                    busquedaCambio = "",
                    resultadosCambio = emptyList(),
                    busquedaCambioTruncada = false,
                    presentacionesExpandidas = emptySet(),
                    metodoNuevoId = "",
                    idemCambioActual = "",
                    confirmandoDescarte = false,
                    mostrarRevisionFinal = false,
                    error = null
                )
            }
            return
        }
        scope.launch {
            actualizar { it.copy(procesandoCambio = true, error = null) }
            val res = gestorEjecucion.desvincularCambio(devId)
            res.onSuccess {
                actualizar {
                    it.copy(
                        procesandoCambio = false,
                        cambioPendiente = null,
                        itemsNuevos = emptyList(),
                        busquedaCambio = "",
                        resultadosCambio = emptyList(),
                        busquedaCambioTruncada = false,
                        presentacionesExpandidas = emptySet(),
                        metodoNuevoId = "",
                        idemCambioActual = "",
                        confirmandoDescarte = false,
                        mostrarRevisionFinal = false,
                        error = null,
                        mensajeExito = "Quedó como reembolso simple: la nota de crédito sigue válida."
                    )
                }
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                actualizar {
                    it.copy(
                        procesandoCambio = false,
                        confirmandoDescarte = false,
                        mostrarRevisionFinal = false,
                        error = "No se pudo descartar el cambio pendiente: ${diag.mensajeCompleto()}"
                    )
                }
            }
        }
    }

    fun continuarCambioServidor(dev: DevolucionVenta) {
        if (leer().procesandoCambio || leer().procesandoDevolucion) return
        scope.launch {
            actualizar { it.copy(error = null, mensajeExito = "Buscando la venta origen de la NC ${dev.numeroCompleto}…") }
            val res = ventasRepository.buscarVentaPorNumero(dev.numeroVenta)
            res.onSuccess { lista ->
                val venta = lista.firstOrNull { it.id == dev.ventaId } ?: lista.firstOrNull()
                if (venta == null) {
                    actualizar {
                        it.copy(error = "No se encontró la venta origen ${dev.numeroVenta} para completar el cambio.")
                    }
                    return@onSuccess
                }
                alCancelarObservadorVenta()
                actualizar {
                    it.copy(
                        ventaSeleccionada = null,
                        itemsSeleccionados = emptyMap(),
                        condicionesPorItem = emptyMap(),
                        motivo = "",
                        cambioPendiente = CambioPendienteUi(
                            devolucion = dev,
                            itemsNuevos = emptyList(),
                            cliente = venta.cliente,
                            idemVentaNueva = dev.ventaNuevaId.ifBlank { "v_${UUID.randomUUID()}" },
                            confirmoReceta = false,
                            errorVenta = "Pendiente desde antes: elige qué se lleva y confirma."
                        ),
                        mensajeExito = null,
                        error = null
                    )
                }
            }.onFailure { err ->
                actualizar { it.copy(error = "No se pudo retomar el cambio: ${err.message}") }
            }
        }
    }

    companion object {
        private const val TAG = "CambioDev"
    }
}