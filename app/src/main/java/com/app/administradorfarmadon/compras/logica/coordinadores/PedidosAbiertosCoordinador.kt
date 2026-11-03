package com.app.administradorfarmadon.compras.logica.coordinadores

import android.util.Log
import com.app.administradorfarmadon.compras.datos.PedidoCompraRepository
import com.app.administradorfarmadon.compras.logica.ComprasUiState
import com.app.administradorfarmadon.compras.logica.MaquinaEstadosPedido
import com.app.administradorfarmadon.compras.logica.PASO_VENTANA_ABIERTOS
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinador de la escucha viva de pedidos ABIERTOS (R5, R8, R19).
 *
 * Responsabilidad única: pedidosAbiertos con su propio error y reintento.
 * También vigila el panel de recepción: si la orden deja de estar recibible
 * (otra terminal la movió o cerró), cierra el panel con la verdad.
 */
class PedidosAbiertosCoordinador(
    private val uiState: MutableStateFlow<ComprasUiState>,
    private val scope: CoroutineScope,
    private val pedidoCompraRepository: PedidoCompraRepository,
    private val onMarcarErrorEscucha: (String) -> Unit
) {
    companion object {
        private const val TAG = "PedidosAbiertosCoordinador"
    }

    private var jobAbiertos: Job? = null

    private fun marcarErrorAbiertos(motivo: String) {
        uiState.update {
            it.copy(
                pedidosAbiertosError = motivo,
                pedidosAbiertosCargando = false,
                cargandoMasAbiertos = false,
                errorMasAbiertos = motivo
            )
        }
        onMarcarErrorEscucha(motivo)
    }

    fun suscribirAbiertos(): Job {
        jobAbiertos?.cancel()
        val limite = uiState.value.abiertosLimite.toLong()
        val job = scope.launch {
            pedidoCompraRepository.observarPedidosAbiertos(limite = limite, onErrorEscucha = ::marcarErrorAbiertos)
                .catch { e ->
                    Log.e(TAG, "Error en flujo de pedidosAbiertos: ${e.message}", e)
                    marcarErrorAbiertos(e.message ?: e.toString())
                }
                .collect { pagina ->
                    uiState.update { s ->
                        val pedidoRecepcionandoId = s.pedidoParaRecepcionarId
                        val ordenActualizada = if (pedidoRecepcionandoId != null) pagina.pedidos.find { it.id == pedidoRecepcionandoId } else null
                        val conflictoConcurrente = ordenActualizada != null && !MaquinaEstadosPedido.puedeRecibir(ordenActualizada.estado)
                        val eliminadaPorOtro = pedidoRecepcionandoId != null && ordenActualizada == null

                        val cerrarDialogo = conflictoConcurrente || eliminadaPorOtro
                        val aviso = if (conflictoConcurrente && ordenActualizada != null) {
                            "La orden fue modificada a '${ordenActualizada.estado}' en otra terminal. El panel se cerró para proteger el inventario."
                        } else if (eliminadaPorOtro) {
                            "La orden fue eliminada en otra terminal. El panel se cerró."
                        } else null

                        s.copy(
                            pedidosAbiertos = pagina.pedidos,
                            pedidosAbiertosCargando = false,
                            pedidosAbiertosError = null,
                            // Verdad de la ventana: si el servidor confirmó más, la pastilla
                            // "Ver 50 más" existe; si no, no se ofrece nada que no sea (R3).
                            abiertosHayMas = pagina.hayMas,
                            cargandoMasAbiertos = false,
                            errorMasAbiertos = null,
                            mostrarRecepcionMercaderia = if (cerrarDialogo) false else s.mostrarRecepcionMercaderia,
                            pedidoParaRecepcionarId = if (cerrarDialogo) null else s.pedidoParaRecepcionarId,
                            facturaRecepcionExistenteId = if (cerrarDialogo) null else s.facturaRecepcionExistenteId,
                            cargandoIndiceRecepcion = if (cerrarDialogo) false else s.cargandoIndiceRecepcion,
                            mensajeError = aviso ?: s.mensajeError
                        )
                    }
                }
        }
        jobAbiertos = job
        return job
    }

    /**
     * "Ver 50 más": amplía la ventana viva de órdenes abiertas y vuelve a escuchar.
     *
     * Nunca ofrece algo que no existe: si ya había una ampliación en curso, no se
     * dispara otra; y el pie del panel solo aparece cuando [ComprasUiState.abiertosHayMas].
     * Al volver a suscribir, la lista se reemplaza por la página ampliada con las
     * mismas claves, así que la posición de lectura no se mueve.
     */
    fun ampliarVentana() {
        val estado = uiState.value
        if (estado.cargandoMasAbiertos || !estado.abiertosHayMas) return
        uiState.update {
            it.copy(
                abiertosLimite = it.abiertosLimite + PASO_VENTANA_ABIERTOS,
                cargandoMasAbiertos = true,
                errorMasAbiertos = null
            )
        }
        suscribirAbiertos()
    }

    fun reintentarAbiertos() {
        uiState.update { it.copy(pedidosAbiertosCargando = true, pedidosAbiertosError = null) }
        suscribirAbiertos()
    }

    fun limpiarPorCambioDeSucursal() {
        jobAbiertos?.cancel()
        jobAbiertos = null
    }

    fun limpiar() {
        jobAbiertos?.cancel()
        jobAbiertos = null
    }
}
