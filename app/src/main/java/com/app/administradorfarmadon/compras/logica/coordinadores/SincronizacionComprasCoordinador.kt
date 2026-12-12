package com.app.administradorfarmadon.compras.logica.coordinadores

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.demanda.datos.DemandaPerdidaRepository
import com.app.administradorfarmadon.compartido.demanda.datos.EstadoLecturaDemandaPerdida
import com.app.administradorfarmadon.compras.logica.ComprasUiState
import com.app.administradorfarmadon.configuracion.metodospago.datos.MetodosPagoRepository
import com.app.administradorfarmadon.inventario.compartido.datos.FacturaCompraRepository
import com.app.administradorfarmadon.inventario.compartido.datos.ProveedorRepository
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinador de sincronización en tiempo real y contexto de sucursal (R1, R8, R10).
 *
 * Responsabilidad única:
 * Centraliza la observación en tiempo real de proveedores, facturas, métodos de pago,
 * catálogo base y la detección de cambios de sucursal en SessionManager.
 */
class SincronizacionComprasCoordinador(
    private val uiState: MutableStateFlow<ComprasUiState>,
    private val scope: CoroutineScope,
    private val generacionContexto: AtomicInteger,
    private val proveedorRepository: ProveedorRepository,
    private val facturaRepository: FacturaCompraRepository,
    private val metodosPagoRepository: MetodosPagoRepository,
    private val inventarioRepository: InventarioFirestoreRepository,
    private val onCambioDeSucursal: () -> Unit,
    private val onSuscribirAbiertos: () -> Job,
    private val onSuscribirHistorial: () -> Job,
    private val onEjecutarBackfill: () -> Unit,
    private val onIniciarCarritoCompartido: () -> Job,
    private val onReasegurarEscritoresCarrito: () -> Unit,
    private val onEstablecerProveedorAbierto: (String?) -> Unit,
    private val getProveedorAbiertoActual: () -> String?,
    private val getEstaEscuchaProveedorAbiertoActiva: () -> Boolean,
    private val demandaPerdidaRepository: DemandaPerdidaRepository = DemandaPerdidaRepository()
) {
    companion object {
        private const val TAG = "SincronizacionCompras"
    }

    private var sucursalObserverJob: Job? = null
    private val escuchasJobs = mutableListOf<Job>()
    private var lecturaCatalogoJob: Job? = null
    /** Solo la lectura más nueva puede pintar el catálogo. Una más vieja no lo pisa. */
    private val lecturaCatalogo = AtomicInteger(0)
    /**
     * Fichas creadas en esta sesión que la foto del catálogo todavía no trae.
     * Se descartan solas cuando una lectura completa las incluye, y al cambiar
     * de farmacia o sede. Así ninguna foto vieja las borra de «Vincular
     * producto» ni de «Sin proveedor» (R1, R7).
     */
    private val productosRecienCreados = LinkedHashMap<String, FichaReciente>()

    /** Ficha recién creada junto al contexto exacto que la leyó (R1). */
    private data class FichaReciente(
        val producto: PharmProduct,
        val farmaciaId: String,
        val sucursalId: String
    )

    fun observarCambiosDeSucursal() {
        sucursalObserverJob?.cancel()
        sucursalObserverJob = scope.launch {
            var ultimaSucursal: String? = null
            SessionManager.sucursalFlow.collect { sucursal ->
                if (sucursal != ultimaSucursal) {
                    ultimaSucursal = sucursal
                    onCambioDeSucursal()
                }
            }
        }
    }

    fun marcarErrorEscucha(motivo: String) {
        uiState.update { it.copy(errorEscucha = motivo) }
    }

    fun reintentarEscuchas() {
        escuchasJobs.forEach { it.cancel() }
        escuchasJobs.clear()
        uiState.update {
            it.copy(
                cargando = true,
                errorEscucha = null,
                facturasCargando = true,
                facturasError = null,
                pedidosAbiertosCargando = true,
                pedidosAbiertosError = null,
                historialCargando = true,
                historialError = null,
                cargandoMasHistorial = false,
                errorMasHistorial = null,
                errorPedidosMes = null
            )
        }
        iniciarEscuchasTiempoReal()
        val jobCarrito = onIniciarCarritoCompartido()
        escuchasJobs.add(jobCarrito)
        onReasegurarEscritoresCarrito()
        getProveedorAbiertoActual()?.let { onEstablecerProveedorAbierto(it) }
    }

    fun iniciarEscuchasTiempoReal() {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva

        // 0. Unir la agenda global una vez por proceso. Es idempotente y no
        // bloquea la pantalla: si falla, la lista local sigue funcionando y el
        // próximo intento la retoma.
        escuchasJobs.add(scope.launch {
            proveedorRepository.sincronizarAgendaMaestra().onFailure { e ->
                Log.w(TAG, "No se pudo unir la agenda de proveedores: ${e.message}", e)
            }
        })

        // 1. Escuchar Proveedores en tiempo real
        escuchasJobs.add(scope.launch {
            proveedorRepository.observarProveedores(onErrorEscucha = ::marcarErrorEscucha)
                .catch { e ->
                    Log.e(TAG, "Error en flujo de proveedores: ${e.message}", e)
                    marcarErrorEscucha(e.message ?: e.toString())
                }
                .collect { lista ->
                    uiState.update {
                        it.copy(
                            proveedores = lista,
                            cargando = false
                        )
                    }
                    val proveedorAbiertoActual = getProveedorAbiertoActual()
                    if (proveedorAbiertoActual != null && !getEstaEscuchaProveedorAbiertoActiva()) {
                        onEstablecerProveedorAbierto(proveedorAbiertoActual)
                    }
                }
        })

        // 2. Escuchar Facturas de Compra en tiempo real (error aislado en facturasError)
        escuchasJobs.add(scope.launch {
            facturaRepository.observarFacturasRecientes(onErrorEscucha = { motivo ->
                uiState.update { it.copy(facturasCargando = false, facturasError = motivo) }
            })
                .catch { e ->
                    Log.e(TAG, "Error en flujo de facturas: ${e.message}", e)
                    val msg = e.message ?: e.toString()
                    uiState.update { it.copy(facturasCargando = false, facturasError = msg) }
                }
                .collect { res ->
                    uiState.update {
                        it.copy(
                            facturas = res.facturasOk,
                            documentosFacturaConError = res.documentosConError,
                            facturasCargando = false,
                            facturasError = null
                        )
                    }
                }
        })

        // 3. Métodos de pago configurados para ESTA sucursal (degradación silenciosa sin contaminar encabezado global)
        escuchasJobs.add(scope.launch {
            metodosPagoRepository.observarMetodosPago(sucursalId)
                .catch { e ->
                    Log.e(TAG, "Error escuchando métodos de pago: ${e.message}", e)
                }
                .collect { lista ->
                    uiState.update { it.copy(metodosPago = lista) }
                }
        })

        // 4. Catálogo base: foto al entrar. Al volver a Compras se vuelve a leer,
        // porque un producto creado en Inventario no existe en la foto anterior.
        if (farmaciaId.isNotBlank() && sucursalId.isNotBlank()) {
            cargarInventarioInicial(farmaciaId, sucursalId)
        }

        // 5. En camino siempre en vivo (evita el doble ingreso). Historial solo
        // con su pestaña abierta: en Reposición no se lee historial (7.4).
        escuchasJobs.add(onSuscribirAbiertos())
        if (uiState.value.tabSeleccionada == "HISTORIAL") {
            escuchasJobs.add(onSuscribirHistorial())
        }

        // 6. Demanda perdida del mostrador POS para esta sucursal (R1, R7, R35)
        escuchasJobs.add(scope.launch {
            demandaPerdidaRepository.observarPendientesEnSedeActiva()
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.e(TAG, "Error observando demanda perdida en Compras: ${e.message}", e)
                    uiState.update { it.copy(demandaPerdidaError = e.message ?: e.toString()) }
                }
                .collect { lectura ->
                    when (lectura) {
                        is EstadoLecturaDemandaPerdida.Exito -> {
                            uiState.update {
                                it.copy(
                                    demandaPerdidaPendiente = lectura.items,
                                    demandaPerdidaError = null
                                )
                            }
                        }
                        is EstadoLecturaDemandaPerdida.Error -> {
                            uiState.update { it.copy(demandaPerdidaError = lectura.mensaje) }
                        }
                    }
                }
        })

        // 7. Mantenimiento de sesión: completar fechaEmisionMs en pedidos viejos
        onEjecutarBackfill()
    }

    fun registrarEscuchaJob(job: Job) {
        escuchasJobs.add(job)
    }

    fun cargarInventarioInicial(farmaciaId: String, sucursalId: String) {
        leerCatalogo(farmaciaId, sucursalId, mostrarEsqueleto = true)
    }

    fun recargarInventarioSilencioso() {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return
        leerCatalogo(farmaciaId, sucursalId, mostrarEsqueleto = false)
    }

    /**
     * Suma al catálogo una ficha creada en esta sesión.
     *
     * La foto del catálogo puede tardar en traerla. Se guarda como aviso y se
     * vuelve a unir a cada lectura hasta que una la incluya; así aparece de
     * inmediato en «Vincular producto» y en «Sin proveedor» sin inventar datos
     * ni escuchar toda la colección (R5.1, R34).
     *
     * Solo se acepta si la farmacia y sede capturadas siguen siendo las de la
     * sesión: una lectura vieja jamás cruza de sede (R1).
     */
    fun incorporarProductoRecienCreado(
        producto: PharmProduct,
        farmaciaId: String,
        sucursalId: String
    ) {
        if (producto.id.isBlank()) return
        if (farmaciaId != SessionManager.clienteIdGarantizado ||
            sucursalId != SessionManager.sucursalIdEfectiva
        ) {
            return
        }
        productosRecienCreados[producto.id] = FichaReciente(producto, farmaciaId, sucursalId)
        uiState.update { actual ->
            if (actual.todosLosProductos.any { it.id == producto.id }) actual
            else actual.copy(todosLosProductos = actual.todosLosProductos + producto)
        }
    }

    /**
     * Une la foto leída con las fichas recién creadas que aún no llegaron.
     * Cuando la lectura ya las trae, retira el aviso para no retenerlas de más.
     * Los avisos de otra farmacia o sede se descartan sin mostrarse.
     */
    private fun fusionarCatalogoLeido(
        productos: List<PharmProduct>,
        farmaciaId: String,
        sucursalId: String
    ): List<PharmProduct> {
        if (productosRecienCreados.isEmpty()) return productos
        val idsLeidos = productos.mapTo(mutableSetOf()) { it.id }
        productosRecienCreados.entries.removeAll { (_, ficha) ->
            ficha.farmaciaId != farmaciaId ||
                ficha.sucursalId != sucursalId ||
                ficha.producto.id in idsLeidos
        }
        if (productosRecienCreados.isEmpty()) return productos
        return productos + productosRecienCreados.values.map { it.producto }
    }

    /**
     * Vuelve a leer el catálogo al entrar a Compras.
     *
     * La foto del arranque no conoce el producto que se acaba de crear.
     * Sin esta lectura, no sale en «Vincular producto» ni en «Sin proveedor»
     * hasta cerrar la app.
     */
    fun refrescarCatalogoAlVolverAPantalla() {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return
        val aunNoHayLista = uiState.value.todosLosProductos.isEmpty() && !uiState.value.catalogoCargando
        leerCatalogo(farmaciaId, sucursalId, mostrarEsqueleto = aunNoHayLista)
    }

    /**
     * Lee el catálogo de la sede y deja en pantalla solo el resultado más nuevo.
     *
     * @param mostrarEsqueleto true solo cuando todavía no hay lista que mostrar.
     */
    private fun leerCatalogo(farmaciaId: String, sucursalId: String, mostrarEsqueleto: Boolean) {
        val genContexto = generacionContexto.get()
        val genLectura = lecturaCatalogo.incrementAndGet()
        lecturaCatalogoJob?.cancel()
        if (mostrarEsqueleto) {
            // Hasta que esta lectura responda, la columna no se declara vacía (R3).
            uiState.update { it.copy(catalogoCargando = true, catalogoError = null) }
        }
        lecturaCatalogoJob = scope.launch {
            try {
                val productos = inventarioRepository.leerTodosLosProductos(farmaciaId, sucursalId)
                if (!lecturaSigueVigente(genContexto, genLectura)) {
                    Log.w(TAG, "Lectura de catálogo descartada (sede o lectura más nueva)")
                    return@launch
                }
                val visibles = fusionarCatalogoLeido(productos, farmaciaId, sucursalId)
                uiState.update {
                    it.copy(
                        todosLosProductos = visibles,
                        cargando = false,
                        catalogoCargando = false,
                        catalogoError = null
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (!lecturaSigueVigente(genContexto, genLectura)) return@launch
                Log.e(TAG, "Error cargando catálogo base de compras: ${e.message}", e)
                val detalle = e.message ?: e.toString()
                if (mostrarEsqueleto || uiState.value.todosLosProductos.isEmpty()) {
                    uiState.update {
                        it.copy(
                            cargando = false,
                            catalogoCargando = false,
                            catalogoError = detalle
                        )
                    }
                }
                marcarErrorEscucha(detalle)
            }
        }
    }

    suspend fun traerCatalogoFresco(): Result<List<PharmProduct>> {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            return Result.failure(IllegalStateException("No hay una farmacia activa."))
        }
        val genContexto = generacionContexto.get()
        val genLectura = lecturaCatalogo.incrementAndGet()
        lecturaCatalogoJob?.cancel()
        return try {
            val leidos = inventarioRepository.leerTodosLosProductos(farmaciaId, sucursalId)
            val frescos = fusionarCatalogoLeido(leidos, farmaciaId, sucursalId)
            if (generacionContexto.get() != genContexto) {
                Log.w(TAG, "Catálogo fresco descartado por cambio de sede")
                return Result.failure(IllegalStateException("Cambiaste de sede; vuelve a intentar la acción en la sede correcta."))
            }
            if (lecturaCatalogo.get() == genLectura) {
                uiState.update {
                    it.copy(
                        todosLosProductos = frescos,
                        catalogoCargando = false,
                        catalogoError = null
                    )
                }
            }
            Result.success(frescos)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "No se pudo traer el catálogo fresco: ${e.message}", e)
            Result.failure(e)
        }
    }

    private fun lecturaSigueVigente(genContexto: Int, genLectura: Int): Boolean =
        generacionContexto.get() == genContexto && lecturaCatalogo.get() == genLectura

    fun limpiarPorCambioDeSucursal() {
        lecturaCatalogo.incrementAndGet()
        lecturaCatalogoJob?.cancel()
        lecturaCatalogoJob = null
        val farmaciaActual = SessionManager.clienteIdGarantizado
        val sucursalActual = SessionManager.sucursalIdEfectiva
        productosRecienCreados.entries.removeAll { (_, ficha) ->
            ficha.farmaciaId != farmaciaActual || ficha.sucursalId != sucursalActual
        }
        escuchasJobs.forEach { it.cancel() }
        escuchasJobs.clear()
    }

    fun limpiar() {
        lecturaCatalogo.incrementAndGet()
        lecturaCatalogoJob?.cancel()
        lecturaCatalogoJob = null
        productosRecienCreados.clear()
        sucursalObserverJob?.cancel()
        escuchasJobs.forEach { it.cancel() }
        escuchasJobs.clear()
    }
}
