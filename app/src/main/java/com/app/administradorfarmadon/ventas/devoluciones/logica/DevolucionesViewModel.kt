package com.app.administradorfarmadon.ventas.devoluciones.logica

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.configuracion.metodospago.datos.MetodosPagoRepository
import com.app.administradorfarmadon.configuracion.pos.datos.PosConfigRepository
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import com.app.administradorfarmadon.ventas.compartido.datos.CajaRepository
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.devoluciones.busqueda.logica.BuscadorVentaDevolucion
import com.app.administradorfarmadon.ventas.devoluciones.ejecucion.logica.GestorEjecucionDevolucion
import com.app.administradorfarmadon.ventas.devoluciones.reembolso.logica.GestorReembolsoDevolucion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * ViewModel del módulo de Devoluciones y Cambios POS: repartidor delgado.
 * Recibe los toques de la pantalla y los deriva al dueño de cada tema. El estado
 * sigue siendo uno solo ([DevolucionesUiState]) y la pantalla no cambia.
 * - [CoordinadorObservadoresDev]: turno, métodos, ventas del día, pendientes y reglas.
 * - [CoordinadorSeleccionDev]: búsqueda y selección de la venta a devolver.
 * - [CoordinadorDevolucionDev]: reembolso simple e idempotencia.
 * - [CoordinadorCambioDev]: acto de cambio (nota + venta nueva).
 * - [CoordinadorImpresionDev]: constancia en papel.
 */
class DevolucionesViewModel @JvmOverloads constructor(
    private val ventasRepository: VentasRepository = VentasRepository(),
    private val cajaRepository: CajaRepository = CajaRepository(),
    private val metodosPagoRepository: MetodosPagoRepository = MetodosPagoRepository(),
    private val inventarioRepository: InventarioFirestoreRepository = InventarioFirestoreRepository(),
    private val posConfigRepository: PosConfigRepository = PosConfigRepository(),
    private val buscadorVenta: BuscadorVentaDevolucion = BuscadorVentaDevolucion(ventasRepository),
    private val gestorReembolso: GestorReembolsoDevolucion = GestorReembolsoDevolucion(),
    private val gestorEjecucion: GestorEjecucionDevolucion = GestorEjecucionDevolucion(ventasRepository)
) : ViewModel() {

    private val _uiState = MutableStateFlow(DevolucionesUiState())
    val uiState: StateFlow<DevolucionesUiState> = _uiState.asStateFlow()

    private fun leer(): DevolucionesUiState = _uiState.value
    private fun actualizar(fn: (DevolucionesUiState) -> DevolucionesUiState) = _uiState.update(fn)

    private val seleccion: CoordinadorSeleccionDev by lazy {
        CoordinadorSeleccionDev(
            scope = viewModelScope,
            leer = ::leer,
            actualizar = ::actualizar,
            buscadorVenta = buscadorVenta,
            ventasRepository = ventasRepository,
            alLimpiarMoldesCambio = { cambio.limpiarMoldes() },
            alCancelarBusquedaCambio = { cambio.cancelarBusqueda() }
        )
    }

    private val devolucion: CoordinadorDevolucionDev by lazy {
        CoordinadorDevolucionDev(
            scope = viewModelScope,
            leer = ::leer,
            actualizar = ::actualizar,
            gestorReembolso = gestorReembolso,
            gestorEjecucion = gestorEjecucion,
            alCancelarObservadorVenta = { seleccion.cancelarObservadorVenta() },
            alImprimirDevolucion = { ctx, dev, cli, sim -> impresion.dispararDevolucion(ctx, dev, cli, sim) }
        )
    }

    private val cambio: CoordinadorCambioDev by lazy {
        CoordinadorCambioDev(
            scope = viewModelScope,
            leer = ::leer,
            actualizar = ::actualizar,
            inventarioRepository = inventarioRepository,
            gestorReembolso = gestorReembolso,
            gestorEjecucion = gestorEjecucion,
            ventasRepository = ventasRepository,
            alCancelarObservadorVenta = { seleccion.cancelarObservadorVenta() },
            alVerificarPendientes = { observadores.verificarCambiosPendientes() },
            alImprimirCambio = { ctx, dev, vn, cli, sim -> impresion.dispararCambio(ctx, dev, vn, cli, sim) },
            alImprimirTicketVenta = { ctx, vn -> impresion.dispararTicketVenta(ctx, vn) }
        )
    }

    private val impresion: CoordinadorImpresionDev by lazy {
        CoordinadorImpresionDev(
            scope = viewModelScope,
            leer = ::leer,
            actualizar = ::actualizar,
            ventasRepository = ventasRepository
        )
    }

    private val observadores: CoordinadorObservadoresDev by lazy {
        CoordinadorObservadoresDev(
            scope = viewModelScope,
            leer = ::leer,
            actualizar = ::actualizar,
            cajaRepository = cajaRepository,
            metodosPagoRepository = metodosPagoRepository,
            ventasRepository = ventasRepository,
            posConfigRepository = posConfigRepository,
            buscadorVenta = buscadorVenta,
            gestorEjecucion = gestorEjecucion,
            alCancelarVentaSeleccionada = { seleccion.cancelarObservadorVenta() },
            alCancelarBusquedaCambio = { cambio.cancelarBusqueda() },
            alLimpiarMoldesCambio = { cambio.limpiarMoldes() }
        )
    }

    init {
        observadores.iniciar()
    }

    fun precargarVenta(venta: Venta) {
        seleccion.precargarVenta(venta)
    }

    /** R8: al re-entrar a la pestaña se reanima la escucha si murió; botón REINTENTAR la invoca. */
    fun reconectar() {
        observadores.reconectar()
    }

    fun onDiaChange(diaClave: String) {
        observadores.onDiaChange(diaClave)
    }

    // ───────────────────────────── BÚSQUEDA Y SELECCIÓN DE VENTAS ─────────────────────────────

    fun onBusquedaChange(texto: String) {
        seleccion.onBusquedaChange(texto)
    }

    fun seleccionarVenta(venta: Venta) {
        seleccion.seleccionarVenta(venta)
    }

    fun limpiarSeleccionVenta() {
        seleccion.limpiarSeleccionVenta()
    }

    // ───────────────────────────── SELECCIÓN DE ÍTEMS Y CONDICIONES ─────────────────────────────

    fun toggleItem(item: ItemVenta, seleccionado: Boolean) {
        seleccion.toggleItem(item, seleccionado)
    }

    fun setCondicionItem(item: ItemVenta, condicion: String) {
        seleccion.setCondicionItem(item, condicion)
    }

    fun setCantidadItem(item: ItemVenta, cantidad: Int) {
        seleccion.setCantidadItem(item, cantidad)
    }

    fun setMotivo(motivo: String) {
        seleccion.setMotivo(motivo)
    }

    fun setMetodoReembolso(instanciaId: String) {
        seleccion.setMetodoReembolso(instanciaId)
    }

    // ───────────────────────────── REGISTRO DE DEVOLUCIÓN (ATÓMICO) ─────────────────────────────

    /** Abre la hoja de revisión previa. Nada se ejecuta aquí: el SÍ ejecuta. */
    fun solicitarRevision() {
        devolucion.solicitarRevision()
    }

    fun solicitarDescartePendiente() {
        if (_uiState.value.procesandoCambio || _uiState.value.procesandoDevolucion) return
        if (_uiState.value.cambioPendiente == null) return
        _uiState.update { it.copy(confirmandoDescarte = true, mostrarRevisionFinal = true) }
    }

    fun cerrarRevision() {
        _uiState.update { it.copy(mostrarRevisionFinal = false, confirmandoDescarte = false) }
    }

    fun confirmarDevolucion(context: Context? = null) {
        devolucion.confirmarDevolucion(context)
    }

    // ───────────────────────────── ACTO DE CAMBIO (NC + VENTA NUEVA) ─────────────────────────────

    fun onBusquedaCambioChange(texto: String) {
        cambio.onBusquedaCambioChange(texto)
    }

    fun limpiarBusquedaCambio() {
        cambio.limpiarBusquedaCambio()
    }

    fun togglePresentaciones(productoId: String) {
        cambio.togglePresentaciones(productoId)
    }

    fun agregarItemNuevo(producto: MoldeProductos, presentacion: PresentacionProducto) {
        cambio.agregarItemNuevo(producto, presentacion)
    }

    fun setCantidadNuevo(productoId: String, presentacionId: String, cantidad: Int) {
        cambio.setCantidadNuevo(productoId, presentacionId, cantidad)
    }

    fun quitarItemNuevo(productoId: String, presentacionId: String) {
        cambio.quitarItemNuevo(productoId, presentacionId)
    }

    fun toggleRecetaNuevo(productoId: String, presentacionId: String, verificada: Boolean) {
        cambio.toggleRecetaNuevo(productoId, presentacionId, verificada)
    }

    fun setMetodoNuevo(instanciaId: String) {
        cambio.setMetodoNuevo(instanciaId)
    }

    fun confirmarCambio(context: Context? = null) {
        cambio.confirmarCambio(context)
    }

    fun completarVentaPendiente(context: Context? = null) {
        cambio.completarVentaPendiente(context)
    }

    fun descartarCambioPendiente() {
        cambio.descartarCambioPendiente()
    }

    fun continuarCambioServidor(dev: DevolucionVenta) {
        cambio.continuarCambioServidor(dev)
    }

    fun verificarCambiosPendientes() {
        observadores.verificarCambiosPendientes()
    }

    fun limpiarNotificaciones() {
        _uiState.update { it.copy(error = null, errorLectura = null, mensajeExito = null) }
    }

    fun limpiarAvisoImpresion() {
        _uiState.update { it.copy(avisoImpresion = null) }
    }

    override fun onCleared() {
        super.onCleared()
        observadores.cancelarTodo()
        seleccion.cancelarTodo()
        cambio.cancelarTodo()
    }
}
