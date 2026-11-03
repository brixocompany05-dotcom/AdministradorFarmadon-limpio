package com.app.administradorfarmadon.ventas.devoluciones.logica

import android.util.Log
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.logica.DiagnosticoOperacionPos
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.devoluciones.busqueda.logica.BuscadorVentaDevolucion
import com.app.administradorfarmadon.ventas.devoluciones.seleccion.logica.GestorSeleccionDevolucion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Dueño de la búsqueda y selección de la venta a devolver: encuentra el
 * comprobante, valida plazo y estado, y mantiene la escucha viva por si otra
 * terminal la anula o la devuelve mientras se opera (R8: la pantalla muestra
 * la verdad vigente). Con devolución o cambio en curso no se toca nada.
 */
internal class CoordinadorSeleccionDev(
    private val scope: CoroutineScope,
    private val leer: () -> DevolucionesUiState,
    private val actualizar: ((DevolucionesUiState) -> DevolucionesUiState) -> Unit,
    private val buscadorVenta: BuscadorVentaDevolucion,
    private val ventasRepository: VentasRepository,
    private val alLimpiarMoldesCambio: () -> Unit,
    private val alCancelarBusquedaCambio: () -> Unit
) {
    companion object {
        private const val TAG = "SeleccionDev"
    }

    private var jobBusqueda: Job? = null
    private var jobVentaSeleccionada: Job? = null

    fun cancelarTodo() {
        jobBusqueda?.cancel()
        jobBusqueda = null
        cancelarObservadorVenta()
    }

    /** Detiene la escucha de la venta seleccionada (al cobrar, pausar o cambiar de sede). */
    fun cancelarObservadorVenta() {
        jobVentaSeleccionada?.cancel()
        jobVentaSeleccionada = null
    }

    fun onBusquedaChange(texto: String) {
        actualizar { it.copy(busquedaTexto = texto) }
        jobBusqueda?.cancel()

        if (texto.trim().isBlank()) {
            actualizar { it.copy(buscando = false, resultadosBusqueda = emptyList()) }
            return
        }

        jobBusqueda = scope.launch {
            delay(300)
            actualizar { it.copy(buscando = true) }
            val res = buscadorVenta.buscarVentas(texto)
            res.onSuccess { lista ->
                actualizar { it.copy(buscando = false, resultadosBusqueda = lista) }
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                actualizar { it.copy(buscando = false, error = diag.mensajeCompleto()) }
            }
        }
    }

    fun precargarVenta(venta: Venta) {
        seleccionarVenta(venta)
    }

    fun seleccionarVenta(venta: Venta) {
        if (leer().procesandoDevolucion || leer().procesandoCambio) return
        val pend = leer().cambioPendiente
        if (pend != null) {
            actualizar {
                it.copy(
                    error = "Tienes un cambio pendiente (NC ${pend.devolucion.numeroCompleto}). Complétalo o descártalo antes de elegir otra venta."
                )
            }
            return
        }
        val plazo = leer().plazoDiasDevolucion
        val evaluacionPlazo = ReglaPlazoDevolucion.evaluar(venta, plazo)
        if (!evaluacionPlazo.dentroDePlazo) {
            actualizar { it.copy(error = evaluacionPlazo.mensajeBloqueo) }
            return
        }
        if (venta.estado == Venta.ESTADO_ANULADA) {
            actualizar { it.copy(error = "La venta '${venta.numeroCompleto}' fue anulada. No se pueden procesar devoluciones.") }
            return
        }
        if (venta.estado == Venta.ESTADO_DEVOLUCION_TOTAL) {
            actualizar { it.copy(error = "La venta '${venta.numeroCompleto}' ya fue devuelta en su totalidad.") }
            return
        }
        val idIdem = "dev_${UUID.randomUUID()}"
        val idCambioIdem = "cambio_${UUID.randomUUID()}"
        alLimpiarMoldesCambio()
        actualizar {
            it.copy(
                ventaSeleccionada = venta,
                itemsSeleccionados = emptyMap(),
                condicionesPorItem = emptyMap(),
                motivo = "",
                instanciaReembolsoId = "",
                idempotenciaIdActual = idIdem,
                itemsNuevos = emptyList(),
                busquedaCambio = "",
                resultadosCambio = emptyList(),
                busquedaCambioTruncada = false,
                presentacionesExpandidas = emptySet(),
                metodoNuevoId = "",
                idemCambioActual = idCambioIdem,
                mostrarRevisionFinal = false,
                confirmandoDescarte = false,
                avisoImpresion = null,
                error = null,
                resultadosBusqueda = emptyList(),
                busquedaTexto = ""
            )
        }
        conectarObservadorVentaSeleccionada(venta.id)
    }

    private fun conectarObservadorVentaSeleccionada(ventaId: String) {
        jobVentaSeleccionada?.cancel()
        jobVentaSeleccionada = scope.launch {
            ventasRepository.observarVenta(ventaId)
                .catch { Log.e(TAG, "Error escuchando venta seleccionada $ventaId: ${it.message}", it) }
                .collect { ventaFresca ->
                    if (ventaFresca == null) {
                        actualizar {
                            it.copy(
                                ventaSeleccionada = null,
                                itemsSeleccionados = emptyMap(),
                                condicionesPorItem = emptyMap(),
                                error = "La venta seleccionada ya no está disponible."
                            )
                        }
                        cancelarObservadorVenta()
                        return@collect
                    }

                    val evaluacionPlazo = ReglaPlazoDevolucion.evaluar(ventaFresca, leer().plazoDiasDevolucion)
                    if (!evaluacionPlazo.dentroDePlazo) {
                        actualizar {
                            it.copy(
                                ventaSeleccionada = null,
                                itemsSeleccionados = emptyMap(),
                                condicionesPorItem = emptyMap(),
                                error = evaluacionPlazo.mensajeBloqueo
                            )
                        }
                        cancelarObservadorVenta()
                        return@collect
                    }

                    if (ventaFresca.estado == Venta.ESTADO_ANULADA) {
                        actualizar {
                            it.copy(
                                ventaSeleccionada = null,
                                itemsSeleccionados = emptyMap(),
                                condicionesPorItem = emptyMap(),
                                error = "La venta '${ventaFresca.numeroCompleto}' fue anulada desde otra terminal."
                            )
                        }
                        cancelarObservadorVenta()
                        return@collect
                    }

                    if (ventaFresca.estado == Venta.ESTADO_DEVOLUCION_TOTAL) {
                        actualizar {
                            it.copy(
                                ventaSeleccionada = null,
                                itemsSeleccionados = emptyMap(),
                                condicionesPorItem = emptyMap(),
                                error = "La venta '${ventaFresca.numeroCompleto}' ya fue devuelta en su totalidad desde otra terminal."
                            )
                        }
                        cancelarObservadorVenta()
                        return@collect
                    }

                    actualizar { estadoPrevio ->
                        val nuevoMapa = mutableMapOf<String, Int>()
                        var huboAjuste = false
                        estadoPrevio.itemsSeleccionados.forEach { (clave, cantActual) ->
                            val itemVivo = ventaFresca.items.firstOrNull { "${it.productoId}_${it.presentacionId}" == clave }
                            if (itemVivo != null && itemVivo.cantidadDevolvible > 0) {
                                val cantAjustada = cantActual.coerceIn(1, itemVivo.cantidadDevolvible)
                                nuevoMapa[clave] = cantAjustada
                                if (cantAjustada != cantActual) huboAjuste = true
                            } else {
                                huboAjuste = true
                            }
                        }

                        val avisoAjuste = if (huboAjuste && estadoPrevio.itemsSeleccionados.isNotEmpty()) {
                            "Las cantidades devolvibles se actualizaron en tiempo real por movimientos en otra terminal."
                        } else estadoPrevio.error

                        estadoPrevio.copy(
                            ventaSeleccionada = ventaFresca,
                            itemsSeleccionados = nuevoMapa,
                            error = avisoAjuste
                        )
                    }
                }
        }
    }

    fun limpiarSeleccionVenta() {
        if (leer().procesandoDevolucion || leer().procesandoCambio) return
        cancelarObservadorVenta()
        alCancelarBusquedaCambio()
        alLimpiarMoldesCambio()
        actualizar {
            it.copy(
                ventaSeleccionada = null,
                itemsSeleccionados = emptyMap(),
                condicionesPorItem = emptyMap(),
                motivo = "",
                instanciaReembolsoId = "",
                idempotenciaIdActual = "",
                itemsNuevos = emptyList(),
                busquedaCambio = "",
                resultadosCambio = emptyList(),
                busquedaCambioTruncada = false,
                presentacionesExpandidas = emptySet(),
                metodoNuevoId = "",
                idemCambioActual = "",
                mostrarRevisionFinal = false,
                confirmandoDescarte = false,
                avisoImpresion = null,
                error = null
            )
        }
    }

    fun toggleItem(item: ItemVenta, seleccionado: Boolean) {
        if (leer().procesandoDevolucion || leer().procesandoCambio) return
        val (nuevoMapa, nuevasConds) = GestorSeleccionDevolucion.toggleItem(
            leer().itemsSeleccionados,
            leer().condicionesPorItem,
            item,
            seleccionado
        )
        actualizar { it.copy(itemsSeleccionados = nuevoMapa, condicionesPorItem = nuevasConds) }
    }

    fun setCondicionItem(item: ItemVenta, condicion: String) {
        if (leer().procesandoDevolucion || leer().procesandoCambio) return
        val nuevasConds = GestorSeleccionDevolucion.setCondicion(
            leer().itemsSeleccionados,
            leer().condicionesPorItem,
            item,
            condicion
        )
        actualizar { it.copy(condicionesPorItem = nuevasConds) }
    }

    fun setCantidadItem(item: ItemVenta, cantidad: Int) {
        if (leer().procesandoDevolucion || leer().procesandoCambio) return
        val (nuevoMapa, nuevasConds) = GestorSeleccionDevolucion.setCantidad(
            leer().itemsSeleccionados,
            leer().condicionesPorItem,
            item,
            cantidad
        )
        actualizar { it.copy(itemsSeleccionados = nuevoMapa, condicionesPorItem = nuevasConds) }
    }

    fun setMotivo(motivo: String) {
        if (leer().procesandoDevolucion || leer().procesandoCambio) return
        actualizar { it.copy(motivo = motivo) }
    }

    fun setMetodoReembolso(instanciaId: String) {
        if (leer().procesandoDevolucion || leer().procesandoCambio) return
        val instancia = leer().metodosPagoDisponibles.firstOrNull { it.id == instanciaId }
        if (instancia != null && instancia.tipoId == "TARJETA_POS") return
        actualizar { it.copy(instanciaReembolsoId = instanciaId) }
    }
}