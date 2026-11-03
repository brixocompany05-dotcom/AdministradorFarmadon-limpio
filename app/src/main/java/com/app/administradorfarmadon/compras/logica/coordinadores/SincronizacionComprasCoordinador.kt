package com.app.administradorfarmadon.compras.logica.coordinadores

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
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
    private val getEstaEscuchaProveedorAbiertoActiva: () -> Boolean
) {
    companion object {
        private const val TAG = "SincronizacionCompras"
    }

    private var sucursalObserverJob: Job? = null
    private val escuchasJobs = mutableListOf<Job>()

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

        // 4. Catálogo de Productos Base para Compras (Lectura puntual .get(), R8 Verdad Vigente)
        if (farmaciaId.isNotBlank() && sucursalId.isNotBlank()) {
            cargarInventarioInicial(farmaciaId, sucursalId)
        }

        // 5. En camino siempre en vivo (evita el doble ingreso). Historial solo
        // con su pestaña abierta: en Reposición no se lee historial (7.4).
        escuchasJobs.add(onSuscribirAbiertos())
        if (uiState.value.tabSeleccionada == "HISTORIAL") {
            escuchasJobs.add(onSuscribirHistorial())
        }

        // 6. Mantenimiento de sesión: backfill legacy una vez por sesión
        onEjecutarBackfill()
    }

    fun registrarEscuchaJob(job: Job) {
        escuchasJobs.add(job)
    }

    fun cargarInventarioInicial(farmaciaId: String, sucursalId: String) {
        val genCapturada = generacionContexto.get()
        // El catálogo tiene su propia verdad de carga (SSOT por dato): hasta que esta
        // lectura responda, la pantalla muestra su tarjeta con esqueleto. Antes el
        // indicador global se apagaba con la llegada de proveedores y la columna
        // izquierda se declaraba "vacía" sin serlo (R3, R25).
        uiState.update { it.copy(catalogoCargando = true, catalogoError = null) }
        scope.launch {
            try {
                val productos = inventarioRepository.leerTodosLosProductos(farmaciaId, sucursalId)
                if (generacionContexto.get() != genCapturada) {
                    Log.w(TAG, "Resultado de cargarInventarioInicial de sede anterior descartado (gen capturada: $genCapturada, actual: ${generacionContexto.get()})")
                    return@launch
                }
                uiState.update {
                    it.copy(
                        todosLosProductos = productos,
                        cargando = false,
                        catalogoCargando = false,
                        catalogoError = null
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (generacionContexto.get() != genCapturada) return@launch
                Log.e(TAG, "Error cargando catálogo base de compras: ${e.message}", e)
                // El panel izquierdo declara este fallo con SU causa (catalogoError) y
                // el aviso global conserva el botón único "Reintentar" de la barra (R3, R19).
                uiState.update {
                    it.copy(
                        cargando = false,
                        catalogoCargando = false,
                        catalogoError = e.message ?: e.toString()
                    )
                }
                marcarErrorEscucha(e.message ?: e.toString())
            }
        }
    }

    fun recargarInventarioSilencioso() {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return
        val genCapturada = generacionContexto.get()
        scope.launch {
            try {
                val productos = inventarioRepository.leerTodosLosProductos(farmaciaId, sucursalId)
                if (generacionContexto.get() != genCapturada) {
                    Log.w(TAG, "Recarga silenciosa de catálogo descartada por cambio de sede")
                    return@launch
                }
                uiState.update { it.copy(todosLosProductos = productos) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e(TAG, "Error en recarga silenciosa de inventario: ${e.message}", e)
                marcarErrorEscucha("No se pudo refrescar el catálogo tras el pedido: ${e.message ?: e.toString()}")
            }
        }
    }

    suspend fun traerCatalogoFresco(): Result<List<PharmProduct>> {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            return Result.failure(IllegalStateException("No hay una farmacia activa."))
        }
        val genCapturada = generacionContexto.get()
        return try {
            val frescos = inventarioRepository.leerTodosLosProductos(farmaciaId, sucursalId)
            if (generacionContexto.get() != genCapturada) {
                Log.w(TAG, "Catálogo fresco descartado por cambio de sede")
                return Result.failure(IllegalStateException("Cambiaste de sede; vuelve a intentar la acción en la sede correcta."))
            }
            uiState.update { it.copy(todosLosProductos = frescos) }
            Result.success(frescos)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "No se pudo traer el catálogo fresco: ${e.message}", e)
            Result.failure(e)
        }
    }

    fun limpiarPorCambioDeSucursal() {
        escuchasJobs.forEach { it.cancel() }
        escuchasJobs.clear()
    }

    fun limpiar() {
        sucursalObserverJob?.cancel()
        escuchasJobs.forEach { it.cancel() }
        escuchasJobs.clear()
    }
}
