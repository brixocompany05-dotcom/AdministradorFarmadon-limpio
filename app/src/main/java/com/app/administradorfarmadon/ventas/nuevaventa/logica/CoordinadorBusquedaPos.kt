package com.app.administradorfarmadon.ventas.nuevaventa.logica

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.demanda.datos.DemandaPerdidaRepository
import com.app.administradorfarmadon.compartido.demanda.logica.DemandaPerdidaReglas
import com.app.administradorfarmadon.compartido.escaneo.MotivoEscaneoPos
import com.app.administradorfarmadon.compartido.escaneo.ReglaEscaneoPos
import com.app.administradorfarmadon.compartido.escaneo.ResultadoEscaneoPos
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica.DisponibilidadStockPos
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.ResolvedProductPresentation
import com.app.administradorfarmadon.inventario.compartido.modelo.resolverPresentacionPorCodigo
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.BuscadorEquivalentesPos
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.BuscadorProductosPos
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeout
import java.util.UUID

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
    private val alAgregarItem: (MoldeProductos, ResolvedProductPresentation, Int, OrigenAlertaProducto) -> Unit,
    private val demandaPerdidaRepository: DemandaPerdidaRepository = DemandaPerdidaRepository()
) {
    private var jobBusqueda: Job? = null
    private var generacionBusqueda = 0
    private var jobEquivalentes: Job? = null
    private var generacionEquivalentes = 0
    private val faltanteMutex = Mutex()
    private var ultimaClaveFaltante: String = ""
    private var ultimoOperationIdFaltante: String = ""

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
        jobEquivalentes?.cancel()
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

        if (texto.trim().isBlank() || texto.trim().length < MINIMO_LETRAS_BUSQUEDA) {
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

        val miGeneracion = ++generacionBusqueda
        jobBusqueda = scope.launch {
            delay(200)
            if (miGeneracion != generacionBusqueda) return@launch
            actualizar { it.copy(buscando = true) }
            try {
                val farmaciaId = SessionManager.clienteIdGarantizado
                val sucursalId = SessionManager.sucursalIdEfectiva
                val hallazgo = withTimeout(10_000L) {
                    BuscadorProductosPos.buscarTodoLoQueCoincida(
                        inventarioRepository, farmaciaId, sucursalId, texto,
                        onProgreso = { acumulados, _ ->
                            if (miGeneracion == generacionBusqueda) {
                                actualizar { it.copy(resultadosBusqueda = acumulados, busquedaTruncada = false, error = null) }
                            }
                        }
                    )
                }
                if (miGeneracion != generacionBusqueda) return@launch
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
            } catch (e: TimeoutCancellationException) {
                // withTimeout venció: es TimeoutCancellationException (subclase de
                // CancellationException), pero la búsqueda sigue viva y debe liberar
                // el estado «buscando» con causa honesta, no quedar girando.
                Log.w(TAG, "Búsqueda en POS venció por timeout: ${e.message}", e)
                actualizar {
                    it.copy(
                        buscando = false,
                        resultadosBusqueda = emptyList(),
                        busquedaSinResultados = false,
                        error = "La búsqueda tardó demasiado. Revisa tu conexión y vuelve a buscar."
                    )
                }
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
        if (texto.isBlank() || texto.length < MINIMO_LETRAS_BUSQUEDA) return
        jobBusqueda?.cancel()

        val miGeneracion = ++generacionBusqueda
        jobBusqueda = scope.launch {
            actualizar { it.copy(buscando = true) }
            try {
                val farmaciaId = SessionManager.clienteIdGarantizado
                val sucursalId = SessionManager.sucursalIdEfectiva
                val hallazgo = withTimeout(10_000L) {
                    BuscadorProductosPos.buscarTodoLoQueCoincida(
                        inventarioRepository, farmaciaId, sucursalId, texto,
                        onProgreso = { acumulados, _ ->
                            if (miGeneracion == generacionBusqueda) {
                                actualizar { it.copy(resultadosBusqueda = acumulados, busquedaTruncada = false, error = null) }
                            }
                        }
                    )
                }
                if (miGeneracion != generacionBusqueda) return@launch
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
            } catch (e: TimeoutCancellationException) {
                Log.w(TAG, "Búsqueda inmediata POS venció por timeout: ${e.message}", e)
                actualizar {
                    it.copy(
                        buscando = false,
                        resultadosBusqueda = emptyList(),
                        busquedaSinResultados = false,
                        error = "La búsqueda tardó demasiado. Revisa tu conexión y vuelve a buscar."
                    )
                }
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
     *
     * Va directo contra el estado en memoria y el repositorio POR CÓDIGO: no
     * pasa por el flujo visual del buscador ni espera debounce de búsqueda.
     *
     * - Producto con stock vendible: entra al carrito con la misma lógica del
     *   resto del mostrador.
     * - Producto sin stock, vencido o código que nadie tiene: se publica un
     *   aviso flotante con el motivo exacto. Nunca un diálogo que detenga al
     *   cajero ni corte el siguiente escaneo (R3/R13).
     */
    fun escanearCodigoBarras(codigo: String) {
        val texto = codigo.trim()
        if (texto.isBlank()) return
        leer().motivoBloqueoTurno("agregar productos al carrito")?.let { motivo ->
            actualizar { it.copy(error = motivo) }
            return
        }
        jobBusqueda?.cancel()
        val miGeneracion = ++generacionBusqueda
        jobBusqueda = scope.launch {
            try {
                val producto = resolverProductoPorCodigo(texto)
                if (miGeneracion != generacionBusqueda) return@launch
                if (producto == null) {
                    publicarAvisoEscaneo(
                        ReglaEscaneoPos.decidir(codigo = texto, encontrado = false)
                    )
                    return@launch
                }
                val presResuelta = producto.resolverPresentacionPorCodigo(texto)
                val veredicto = ReglaEscaneoPos.decidir(
                    codigo = texto,
                    encontrado = true,
                    nombreProducto = producto.nombre,
                    presentacionId = presResuelta.presentacionId,
                    stockVendible = DisponibilidadStockPos.calcularStockMaximoPresentacion(
                        producto = producto,
                        presentacionId = presResuelta.presentacionId
                    ),
                    hayLotesVencidos = ReglaEscaneoPos.tieneLotesVencidos(producto)
                )
                if (veredicto.motivo == MotivoEscaneoPos.AGREGADO) {
                    manejarCodigoExacto(texto, producto)
                } else {
                    publicarAvisoEscaneo(veredicto)
                    frescura.sincronizar()
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e(TAG, "Error al escanear código de barras en POS: ${e.message}", e)
                actualizar { it.copy(buscando = false, error = "Error al procesar el código de barras") }
            }
        }
    }

    /**
     * Resuelve el producto de un código escaneado.
     *
     * Primero contra el estado en memoria (respuesta inmediata, sin red) y
     * solo si no está, contra el repositorio por código de barras.
     */
    private suspend fun resolverProductoPorCodigo(codigo: String): MoldeProductos? {
        val enMemoria = BuscadorProductosPos.moldePorCodigoBarras(frescura.mapaMoldes.values, codigo)
        if (enMemoria != null) return enMemoria
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        val hallazgo = BuscadorProductosPos.buscarTodoLoQueCoincida(
            inventarioRepository, farmaciaId, sucursalId, codigo
        )
        return BuscadorProductosPos.moldePorCodigoBarras(hallazgo.productos, codigo)
    }

    /**
     * Publica el aviso flotante del escaneo. Es informativo: no tapa la
     * pantalla, no detiene el trabajo y se retira solo.
     */
    private fun publicarAvisoEscaneo(resultado: ResultadoEscaneoPos) {
        actualizar {
            it.copy(
                buscando = false,
                resultadosBusqueda = emptyList(),
                busquedaTruncada = false,
                busquedaSinResultados = false,
                error = null,
                avisoEscaneo = AvisoEscaneoPos(
                    motivo = resultado.motivo,
                    nombreProducto = resultado.nombreProducto,
                    codigo = resultado.codigo
                )
            )
        }
    }

    /**
     * Trata el código exacto (escáner o tipeo): agrega directo al carrito.
     * Si el producto ya estaba, solo avisa en su fila; si no entró, lo muestra
     * en resultados para que la persona lo vea (R3: nada se traga en silencio).
     */
    private fun manejarCodigoExacto(texto: String, producto: MoldeProductos) {
        // Una carga directa tapa el aviso anterior: el último escaneo manda.
        actualizar { it.copy(avisoEscaneo = null) }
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

    /**
     * Abre el panel de sustitutos y genéricos para [producto] consultando únicamente la sede actual (R1/R7).
     */
    fun abrirEquivalentesParaProducto(producto: MoldeProductos, itemCarrito: ItemVenta? = null) {
        if (!BuscadorEquivalentesPos.puedeBuscarEquivalentes(producto)) return
        jobEquivalentes?.cancel()
        val miGen = ++generacionEquivalentes

        val estadoInicial = leer()
        val locales = (estadoInicial.resultadosBusqueda + frescura.mapaMoldes.values)
            .distinctBy { it.indice }
        val preview = BuscadorEquivalentesPos.buscarEquivalentes(
            origen = producto,
            candidatos = locales,
            carrito = estadoInicial.carrito
        )

        actualizar {
            it.copy(
                panelEquivalentes = EstadoPanelEquivalentesPos(
                    origen = producto,
                    itemCarritoAReemplazar = itemCarrito,
                    cargando = true,
                    resultado = if (!preview.estaVacio) preview else null,
                    error = null
                )
            )
        }

        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            actualizar { st ->
                val p = st.panelEquivalentes ?: return@actualizar st
                st.copy(
                    panelEquivalentes = p.copy(
                        cargando = false,
                        error = "No hay una sede activa seleccionada para consultar equivalentes."
                    )
                )
            }
            return
        }

        val terminos = BuscadorEquivalentesPos.terminosBusquedaFirestore(producto)
        if (terminos.isEmpty()) {
            actualizar { st ->
                val p = st.panelEquivalentes ?: return@actualizar st
                st.copy(panelEquivalentes = p.copy(cargando = false, resultado = preview))
            }
            return
        }

        jobEquivalentes = scope.launch {
            try {
                val acumulados = LinkedHashMap<String, MoldeProductos>()
                locales.forEach { if (it.indice.isNotBlank()) acumulados[it.indice] = it }

                for (termino in terminos.take(2)) {
                    val hallazgo = withTimeout(8_000L) {
                        BuscadorProductosPos.buscarTodoLoQueCoincida(
                            inventarioRepository = inventarioRepository,
                            farmaciaId = farmaciaId,
                            sucursalId = sucursalId,
                            texto = termino,
                            limite = 120
                        )
                    }
                    hallazgo.productos.forEach { prod ->
                        if (prod.indice.isNotBlank()) acumulados[prod.indice] = prod
                    }
                }
                if (miGen != generacionEquivalentes) return@launch

                val actual = leer()
                val resultadoFinal = BuscadorEquivalentesPos.buscarEquivalentes(
                    origen = producto,
                    candidatos = acumulados.values,
                    carrito = actual.carrito
                )
                actualizar { st ->
                    val p = st.panelEquivalentes ?: return@actualizar st
                    if (p.origen.indice != producto.indice) return@actualizar st
                    st.copy(
                        panelEquivalentes = p.copy(
                            cargando = false,
                            resultado = resultadoFinal,
                            error = null
                        )
                    )
                }
            } catch (e: TimeoutCancellationException) {
                // Timeout de la consulta (8 s): el panel conserva la vista previa
                // local y ofrece Reintentar; nunca queda girando en «cargando».
                if (miGen != generacionEquivalentes) return@launch
                Log.w(TAG, "Consulta de equivalentes venció por timeout para ${producto.indice}: ${e.message}", e)
                actualizar { st ->
                    val p = st.panelEquivalentes ?: return@actualizar st
                    if (p.origen.indice != producto.indice) return@actualizar st
                    st.copy(
                        panelEquivalentes = p.copy(
                            cargando = false,
                            error = "No se pudieron consultar equivalentes en esta sede en el tiempo esperado. Revisa tu conexión y toca Reintentar."
                        )
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (miGen != generacionEquivalentes) return@launch
                Log.w(TAG, "Error cargando equivalentes para ${producto.indice}: ${e.message}", e)
                actualizar { st ->
                    val p = st.panelEquivalentes ?: return@actualizar st
                    if (p.origen.indice != producto.indice) return@actualizar st
                    st.copy(
                        panelEquivalentes = p.copy(
                            cargando = false,
                            error = "No se pudieron consultar equivalentes en esta sede (${e.message ?: "sin conexión"})."
                        )
                    )
                }
            }
        }
    }

    /**
     * Abre equivalentes para un ítem ya presente en el carrito; si su ficha no está en caché
     * (p.ej. borrador restaurado), la carga desde la sede antes de buscar sustitutos.
     */
    fun abrirEquivalentesDesdeCarrito(item: ItemVenta) {
        val moldeCache = frescura.moldeDe(item.productoId)
            ?: leer().resultadosBusqueda.firstOrNull { it.indice == item.productoId }
        if (moldeCache != null) {
            abrirEquivalentesParaProducto(moldeCache, itemCarrito = item)
            return
        }

        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return

        jobEquivalentes?.cancel()
        val miGen = ++generacionEquivalentes
        jobEquivalentes = scope.launch {
            try {
                val resMolde = withTimeout(6_000L) {
                    inventarioRepository.obtenerMoldesFrescos(farmaciaId, sucursalId, listOf(item.productoId))
                }
                if (miGen != generacionEquivalentes) return@launch
                val moldeFresco = resMolde.getOrNull()?.get(item.productoId)
                if (moldeFresco != null && BuscadorEquivalentesPos.puedeBuscarEquivalentes(moldeFresco)) {
                    frescura.guardarMolde(item.productoId, moldeFresco)
                    abrirEquivalentesParaProducto(moldeFresco, itemCarrito = item)
                } else {
                    actualizar {
                        it.copy(error = "Este producto no tiene un principio activo registrado para buscar equivalentes.")
                    }
                }
            } catch (e: TimeoutCancellationException) {
                if (miGen != generacionEquivalentes) return@launch
                Log.w(TAG, "Resolución de producto de carrito venció por timeout para ${item.productoId}: ${e.message}", e)
                actualizar {
                    it.copy(error = "No se pudo cargar el producto en el tiempo esperado. Revisa tu conexión y toca Equiv. de nuevo.")
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.w(TAG, "Error resolviendo producto de carrito para equivalentes: ${e.message}", e)
            }
        }
    }

    fun reintentarEquivalentes() {
        val actual = leer().panelEquivalentes ?: return
        abrirEquivalentesParaProducto(actual.origen, actual.itemCarritoAReemplazar)
    }

    fun cerrarEquivalentes() {
        jobEquivalentes?.cancel()
        actualizar { it.copy(panelEquivalentes = null) }
    }

    /**
     * Anota en 1 toque un producto existente que salió agotado para alimentar
     * el reporte de demanda perdida en Compras → Reposición (R1, R7, R26).
     */
    fun registrarFaltanteProductoAgotado(producto: MoldeProductos) {
        if (producto.indice.isBlank()) return
        ejecutarRegistroFaltante(
            clave = "prod_${producto.indice}",
            productoId = producto.indice,
            nombreVisible = producto.nombre
        )
    }

    /**
     * Anota en 1 toque un producto buscado que aún no existe en catálogo.
     */
    fun registrarFaltanteNoEncontrado(textoBuscado: String) {
        val limpio = DemandaPerdidaReglas.formatearNombreVisible(textoBuscado)
        if (limpio.length < MINIMO_LETRAS_BUSQUEDA) return
        val clave = "txt_${DemandaPerdidaReglas.normalizarClaveTexto(limpio)}"
        ejecutarRegistroFaltante(
            clave = clave,
            productoId = null,
            nombreVisible = limpio
        )
    }

    private fun ejecutarRegistroFaltante(
        clave: String,
        productoId: String?,
        nombreVisible: String
    ) {
        if (!faltanteMutex.tryLock()) return
        val opId = if (ultimaClaveFaltante == clave && ultimoOperationIdFaltante.isNotBlank()) {
            ultimoOperationIdFaltante
        } else {
            "falt_${UUID.randomUUID()}".also {
                ultimaClaveFaltante = clave
                ultimoOperationIdFaltante = it
            }
        }
        actualizar { it.copy(registrandoFaltanteKey = clave, error = null) }

        scope.launch {
            try {
                val res = demandaPerdidaRepository.registrarFaltante(
                    productoId = productoId,
                    nombreProductoOTexto = nombreVisible,
                    operationId = opId
                )
                res.onSuccess { item ->
                    ultimaClaveFaltante = ""
                    ultimoOperationIdFaltante = ""
                    jobBusqueda?.cancel()
                    actualizar {
                        it.copy(
                            registrandoFaltanteKey = null,
                            busquedaTexto = "",
                            buscando = false,
                            resultadosBusqueda = emptyList(),
                            busquedaTruncada = false,
                            busquedaSinResultados = false,
                            mensajeExito = "Faltante anotado: ${item.nombreVisible}"
                        )
                    }
                }.onFailure { err ->
                    actualizar {
                        it.copy(
                            registrandoFaltanteKey = null,
                            error = err.message ?: "No se pudo anotar el faltante."
                        )
                    }
                }
            } finally {
                if (faltanteMutex.isLocked) faltanteMutex.unlock()
            }
        }
    }

    companion object {
        private const val TAG = "BusquedaPos"

        /**
         * Mínimo de letras antes de consultar inventario en el mostrador.
         *
         * Con una sola letra casi todo el catálogo coincide: la búsqueda se
         * vuelve lenta e inútil. Dos o más letras acotan el hallazgo.
         */
        internal const val MINIMO_LETRAS_BUSQUEDA = 2
    }
}