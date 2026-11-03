package com.app.administradorfarmadon.ventas.nuevaventa.logica

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.ResolvedProductPresentation
import com.app.administradorfarmadon.inventario.compartido.modelo.resolverPresentacionPorCodigo
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.BuscadorProductosPos
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Dueño de la búsqueda del mostrador: texto con antirebote, lectura láser de
 * códigos y coincidencia exacta que agrega directo al carrito. El turno manda:
 * sin turno operativo no se agrega nada (R1/R21).
 */
internal class CoordinadorBusquedaPos(
    private val scope: CoroutineScope,
    private val leer: () -> NuevaVentaUiState,
    private val actualizar: ((NuevaVentaUiState) -> NuevaVentaUiState) -> Unit,
    private val inventarioRepository: InventarioFirestoreRepository,
    private val frescura: VigilanteFrescuraPos,
    private val alAgregarItem: (MoldeProductos, ResolvedProductPresentation, Int, OrigenAlertaProducto) -> Unit
) {
    private var jobBusqueda: Job? = null

    // Antirebote para escáner físico de mostrador (< 500 ms)
    private var ultimoCodigoEscaneado: String = ""
    private var ultimoTimestampEscaneoMs: Long = 0L

    private fun esReboteEscaner(codigo: String): Boolean {
        val ahora = System.currentTimeMillis()
        val esRebote = BuscadorProductosPos.esReboteEscaner(
            codigo = codigo,
            ultimoCodigoEscaneado = ultimoCodigoEscaneado,
            ultimoTimestampMs = ultimoTimestampEscaneoMs,
            ahoraMs = ahora
        )
        if (!esRebote) {
            ultimoCodigoEscaneado = codigo
            ultimoTimestampEscaneoMs = ahora
        }
        return esRebote
    }

    fun cancelar() {
        jobBusqueda?.cancel()
    }

    fun onBusquedaChange(texto: String) {
        leer().motivoBloqueoTurno("agregar productos al carrito")?.let { motivo ->
            actualizar {
                it.copy(
                    busquedaTexto = "",
                    buscando = false,
                    resultadosBusqueda = emptyList(),
                    busquedaTruncada = false,
                    busquedaSinResultados = false,
                    error = motivo
                )
            }
            return
        }
        actualizar { it.copy(busquedaTexto = texto, busquedaSinResultados = false) }
        jobBusqueda?.cancel()

        if (texto.trim().isBlank()) {
            actualizar {
                val alerta = if (it.alertaItemProducto?.origen == OrigenAlertaProducto.BUSCADOR) null else it.alertaItemProducto
                it.copy(
                    buscando = false,
                    resultadosBusqueda = emptyList(),
                    busquedaTruncada = false,
                    busquedaSinResultados = false,
                    alertaItemProducto = alerta
                )
            }
            frescura.sincronizar()
            return
        }

        jobBusqueda = scope.launch {
            delay(200)
            actualizar { it.copy(buscando = true) }
            try {
                val farmaciaId = SessionManager.clienteIdGarantizado
                val sucursalId = SessionManager.sucursalIdEfectiva
                val hallazgo = BuscadorProductosPos.buscarTodoLoQueCoincida(inventarioRepository, farmaciaId, sucursalId, texto)
                val moldes = hallazgo.productos

                val matchExacto = moldes.firstOrNull { BuscadorProductosPos.esCoincidenciaExactaCodigo(it, texto) }
                if (matchExacto != null) {
                    manejarCodigoExacto(texto, matchExacto)
                    return@launch
                }

                actualizar {
                    it.copy(
                        buscando = false,
                        resultadosBusqueda = moldes,
                        busquedaTruncada = hallazgo.truncada,
                        busquedaSinResultados = moldes.isEmpty(),
                        error = null
                    )
                }
                frescura.sincronizar()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e(TAG, "Error buscando productos en POS: ${e.message}", e)
                actualizar {
                    it.copy(
                        buscando = false,
                        resultadosBusqueda = emptyList(),
                        busquedaSinResultados = false,
                        error = e.message ?: "Error al buscar producto"
                    )
                }
            }
        }
    }

    fun ejecutarBusquedaInmediata() {
        leer().motivoBloqueoTurno("agregar productos al carrito")?.let { motivo ->
            actualizar {
                it.copy(
                    busquedaTexto = "",
                    buscando = false,
                    resultadosBusqueda = emptyList(),
                    busquedaTruncada = false,
                    busquedaSinResultados = false,
                    error = motivo
                )
            }
            return
        }
        val texto = leer().busquedaTexto.trim()
        if (texto.isBlank()) return
        jobBusqueda?.cancel()

        jobBusqueda = scope.launch {
            actualizar { it.copy(buscando = true) }
            try {
                val farmaciaId = SessionManager.clienteIdGarantizado
                val sucursalId = SessionManager.sucursalIdEfectiva
                val hallazgo = BuscadorProductosPos.buscarTodoLoQueCoincida(inventarioRepository, farmaciaId, sucursalId, texto)
                val moldes = hallazgo.productos

                val matchExacto = moldes.firstOrNull { BuscadorProductosPos.esCoincidenciaExactaCodigo(it, texto) }
                if (matchExacto != null) {
                    manejarCodigoExacto(texto, matchExacto)
                    return@launch
                }

                actualizar {
                    it.copy(
                        buscando = false,
                        resultadosBusqueda = moldes,
                        busquedaTruncada = hallazgo.truncada,
                        busquedaSinResultados = moldes.isEmpty(),
                        error = null
                    )
                }
                frescura.sincronizar()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e(TAG, "Error en búsqueda inmediata POS: ${e.message}", e)
                actualizar {
                    it.copy(
                        buscando = false,
                        resultadosBusqueda = emptyList(),
                        busquedaSinResultados = false,
                        error = e.message ?: "Error al buscar producto"
                    )
                }
            }
        }
    }

    fun limpiarBusqueda() {
        jobBusqueda?.cancel()
        actualizar {
            val alerta = if (it.alertaItemProducto?.origen == OrigenAlertaProducto.BUSCADOR) null else it.alertaItemProducto
            it.copy(
                busquedaTexto = "",
                buscando = false,
                resultadosBusqueda = emptyList(),
                busquedaTruncada = false,
                busquedaSinResultados = false,
                alertaItemProducto = alerta
            )
        }
        frescura.sincronizar()
    }

    /**
     * Escaneo global inmediato de código de barras desde cualquier parte del POS.
     * Si el producto existe en el inventario de esta sede, se agrega directo o suma +1 si ya estaba.
     * Si no existe, notifica honestamente sin bloquear la pantalla (R3 / R28).
     */
    fun escanearCodigoBarras(codigo: String) {
        val texto = codigo.trim()
        if (texto.isBlank()) return
        leer().motivoBloqueoTurno("agregar productos al carrito")?.let { motivo ->
            actualizar { it.copy(error = motivo) }
            return
        }
        jobBusqueda?.cancel()
        jobBusqueda = scope.launch {
            actualizar { it.copy(buscando = true, busquedaTexto = "") }
            try {
                val farmaciaId = SessionManager.clienteIdGarantizado
                val sucursalId = SessionManager.sucursalIdEfectiva
                val hallazgo = BuscadorProductosPos.buscarTodoLoQueCoincida(inventarioRepository, farmaciaId, sucursalId, texto)
                val matchExacto = hallazgo.productos.firstOrNull { BuscadorProductosPos.esCoincidenciaExactaCodigo(it, texto) }
                if (matchExacto != null) {
                    manejarCodigoExacto(texto, matchExacto)
                } else {
                    actualizar {
                        it.copy(
                            buscando = false,
                            busquedaTexto = "",
                            resultadosBusqueda = emptyList(),
                            error = "Producto con código '$texto' no encontrado en el inventario de esta sede."
                        )
                    }
                }
                frescura.sincronizar()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e(TAG, "Error al escanear código de barras en POS: ${e.message}", e)
                actualizar { it.copy(buscando = false, error = "Error al procesar el código de barras") }
            }
        }
    }

    /**
     * Trata el código exacto (escáner o tipeo): agrega directo al carrito.
     * Si el producto ya estaba, solo avisa en su fila; si no entró, lo muestra
     * en resultados para que la persona lo vea (R3: nada se traga en silencio).
     */
    private fun manejarCodigoExacto(texto: String, producto: MoldeProductos) {
        if (esReboteEscaner(texto)) {
            actualizar {
                it.copy(
                    busquedaTexto = "",
                    buscando = false,
                    resultadosBusqueda = emptyList(),
                    busquedaTruncada = false,
                    busquedaSinResultados = false
                )
            }
            return
        }
        val presResuelta = producto.resolverPresentacionPorCodigo(texto)
        val cantEnCarro = leer().carrito.any { it.productoId == producto.indice && it.presentacionId == presResuelta.presentacionId }
        val origenAlerta = if (cantEnCarro) OrigenAlertaProducto.CARRITO else OrigenAlertaProducto.BUSCADOR
        alAgregarItem(producto, presResuelta, 1, origenAlerta)
        if (!cantEnCarro && leer().carrito.none { it.productoId == producto.indice && it.presentacionId == presResuelta.presentacionId }) {
            actualizar {
                it.copy(
                    buscando = false,
                    resultadosBusqueda = listOf(producto),
                    busquedaTruncada = false,
                    busquedaSinResultados = false
                )
            }
        } else {
            actualizar {
                it.copy(
                    busquedaTexto = "",
                    buscando = false,
                    resultadosBusqueda = emptyList(),
                    busquedaTruncada = false,
                    busquedaSinResultados = false
                )
            }
        }
        frescura.sincronizar()
    }

    companion object {
        private const val TAG = "BusquedaPos"
    }
}