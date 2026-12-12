package com.app.administradorfarmadon.ventas.nuevaventa.logica

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.clientes.datos.ClientesRepository
import com.app.administradorfarmadon.configuracion.metodospago.datos.MetodosPagoRepository
import com.app.administradorfarmadon.configuracion.pos.datos.PosConfigRepository
import com.app.administradorfarmadon.facturacion.configuracion.datos.FacturacionConfigRepository
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import com.app.administradorfarmadon.ventas.compartido.datos.CajaRepository
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.VentaSuspendida
import com.app.administradorfarmadon.ventas.nuevaventa.borrador.logica.GestorBorradorPos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * ViewModel principal del Punto de Venta (POS): repartidor delgado.
 * Recibe los toques de la pantalla y los deriva al dueño de cada tema. El estado
 * sigue siendo uno solo ([NuevaVentaUiState]) y la pantalla no cambia.
 * - [VigilanteFrescuraPos]: stock/precio vivo y borrados confirmados.
 * - [CoordinadorObservadoresPos]: turno, catálogos, checklist y borrador inicial.
 * - [CoordinadorBusquedaPos]: búsqueda y lectura láser de códigos.
 * - [CoordinadorCarritoPos]: carrito, descuentos y receta.
 * - [CoordinadorClientePos]: cliente y directorio.
 * - [CoordinadorCobroPos]: cobro, idempotencia y boleta.
 * - [CoordinadorSuspendidasPos]: pausar y reanudar ventas.
 */
class NuevaVentaViewModel @JvmOverloads constructor(
    private val ventasRepository: VentasRepository = VentasRepository(),
    private val inventarioRepository: InventarioFirestoreRepository = InventarioFirestoreRepository(),
    private val cajaRepository: CajaRepository = CajaRepository(),
    private val metodosPagoRepository: MetodosPagoRepository = MetodosPagoRepository(),
    private val clientesRepository: ClientesRepository = ClientesRepository(),
    private val facturacionConfigRepository: FacturacionConfigRepository = FacturacionConfigRepository(),
    private val posConfigRepository: PosConfigRepository = PosConfigRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(NuevaVentaUiState())
    val uiState: StateFlow<NuevaVentaUiState> = _uiState.asStateFlow()

    private fun leer(): NuevaVentaUiState = _uiState.value
    private fun actualizar(fn: (NuevaVentaUiState) -> NuevaVentaUiState) = _uiState.update(fn)

    private val frescura = VigilanteFrescuraPos(viewModelScope, ::leer, ::actualizar, inventarioRepository)

    private val carrito: CoordinadorCarritoPos by lazy {
        CoordinadorCarritoPos(
            scope = viewModelScope,
            leer = ::leer,
            actualizar = ::actualizar,
            frescura = frescura,
            alPersistir = ::persistirBorradorActual,
            alCancelarBusqueda = { busqueda.cancelar() },
            alAlertarProducto = ::notificarAlertaProducto
        )
    }

    private val busqueda: CoordinadorBusquedaPos by lazy {
        CoordinadorBusquedaPos(
            scope = viewModelScope,
            leer = ::leer,
            actualizar = ::actualizar,
            inventarioRepository = inventarioRepository,
            frescura = frescura,
            alAgregarItem = carrito::agregarItemResuelto
        )
    }

    private val cliente: CoordinadorClientePos by lazy {
        CoordinadorClientePos(
            scope = viewModelScope,
            leer = ::leer,
            actualizar = ::actualizar,
            clientesRepository = clientesRepository,
            alPersistir = ::persistirBorradorActual
        )
    }

    private val cobro: CoordinadorCobroPos by lazy {
        CoordinadorCobroPos(
            scope = viewModelScope,
            leer = ::leer,
            actualizar = ::actualizar,
            ventasRepository = ventasRepository,
            clientesRepository = clientesRepository,
            frescura = frescura,
            alPersistir = ::persistirBorradorActual,
            alAutoAsignarCliente = cliente::aplicarResultadoCliente,
            alCancelarConsultaDoc = { cliente.cancelarConsulta() },
            alCancelarDeshacer = { carrito.cancelarDeshacer() }
        )
    }

    private val pausas: CoordinadorSuspendidasPos by lazy {
        CoordinadorSuspendidasPos(
            scope = viewModelScope,
            leer = ::leer,
            actualizar = ::actualizar,
            ventasRepository = ventasRepository,
            inventarioRepository = inventarioRepository,
            frescura = frescura,
            alPersistir = ::persistirBorradorActualVerificado,
            alLimpiarBorrador = {
                GestorBorradorPos.limpiarBorrador(
                    farmaciaId = SessionManager.clienteIdGarantizado,
                    sucursalId = SessionManager.sucursalIdEfectiva,
                    cajeroId = SessionManager.idCajera
                )
            },
            alCancelarBusqueda = { busqueda.cancelar() },
            alCancelarDeshacer = { carrito.cancelarDeshacer() }
        )
    }

    private val observadores: CoordinadorObservadoresPos by lazy {
        CoordinadorObservadoresPos(
            scope = viewModelScope,
            leer = ::leer,
            actualizar = ::actualizar,
            cajaRepository = cajaRepository,
            metodosPagoRepository = metodosPagoRepository,
            ventasRepository = ventasRepository,
            clientesRepository = clientesRepository,
            facturacionConfigRepository = facturacionConfigRepository,
            posConfigRepository = posConfigRepository,
            inventarioRepository = inventarioRepository,
            frescura = frescura,
            alTurnoCambiado = ::descartarEstadoTemporal,
            alPersistir = ::persistirBorradorActual,
            alLimpiarBorrador = {
                GestorBorradorPos.limpiarBorrador(
                    farmaciaId = SessionManager.clienteIdGarantizado,
                    sucursalId = SessionManager.sucursalIdEfectiva,
                    cajeroId = SessionManager.idCajera
                )
            },
            alCancelarBusqueda = { busqueda.cancelar() },
            alPosConfigActualizada = { cliente.recargarCuenta() }
        )
    }

    init {
        observadores.iniciar()
        // Borrador restaurado con cliente: su cuenta se recarga al entrar
        // (y otra vez cuando lleguen las reglas de la sede).
        cliente.recargarCuenta()
    }

    /**
     * Purga completa del estado temporal de la venta (R14 / Regla Global de Consistencia).
     *
     * Regla de POS: al cerrar el turno quien llama descarta también el
     * borrador local, para no arrastrar productos de la jornada anterior.
     */
    fun descartarEstadoTemporal() {
        busqueda.cancelar()
        frescura.cancelar()
        frescura.limpiarCache()

        _uiState.update {
            it.copy(
                carrito = emptyList(),
                mapaDisponibilidad = emptyMap(),
                cliente = ClienteDeVenta(),
                descuento = 0.0,
                canjearPuntosActivos = false,
                busquedaTexto = "",
                buscando = false,
                resultadosBusqueda = emptyList(),
                lineasPago = emptyList(),
                mostrarOverlayCobro = false,
                mostrarSheetSuspendidas = false,
                mostrarDialogoDescuento = false,
                resultadoConsultaDoc = null,
                idempotenciaIdActual = "",
                ventaEnDuda = false,
                consultandoVentaEnDuda = false,
                errorFrescura = null,
                imprimiendoTicket = false,
                mensajeImpresion = null,
                errorImpresion = null
            )
        }
    }

    /**
     * Foto de la impresora de ESTA caja para el POS (R3/R15: prevenir antes que rechazar).
     * Solo lee lo local: no bloquea la venta ni toca Firestore.
     */
    fun refrescarEstadoImpresora(context: Context) {
        val foto = leerFotoImpresora(context) ?: return
        _uiState.update {
            it.copy(
                tieneImpresora = foto.tieneImpresora,
                impresoraNombre = foto.nombre,
                bluetoothApagado = foto.bluetoothApagado
            )
        }
    }

    /**
     * Guardado automático por toque: encola la escritura del borrador sin
     * trabar la pantalla. La confirmación en disco solo se espera en pausa
     * y reanudación (ver [persistirBorradorActualVerificado]).
     */
    private fun persistirBorradorActual() {
        GestorBorradorPos.persistirBorradorActual(
            farmaciaId = SessionManager.clienteIdGarantizado,
            sucursalId = SessionManager.sucursalIdEfectiva,
            cajeroId = SessionManager.idCajera,
            state = _uiState.value,
            sincrono = false
        )
    }

    /**
     * Igual que [persistirBorradorActual], pero devuelve si el carrito quedó
     * realmente guardado en esta tablet. Lo usa la reanudación de pausas para
     * no marcarlas consumidas si el guardado local no se confirmó (R3/R9).
     */
    private fun persistirBorradorActualVerificado(): Boolean =
        GestorBorradorPos.persistirBorradorActual(
            farmaciaId = SessionManager.clienteIdGarantizado,
            sucursalId = SessionManager.sucursalIdEfectiva,
            cajeroId = SessionManager.idCajera,
            state = _uiState.value
        )

    /**
     * Reintenta las escuchas en vivo cuando una falló (p. ej. las reglas de la sede tras
     * un corte de red). NO vacía el carrito: solo reanuda las lecturas (R8/R14).
     */
    fun reconectar() {
        observadores.reconectar()
    }

    /** R8: reintento manual del listener de frescura tras un aviso no bloqueante. */
    fun reintentarFrescura() {
        frescura.reintentar()
    }

    // ───────────────────────────── BÚSQUEDA DE PRODUCTOS ─────────────────────────────

    fun onBusquedaChange(texto: String) {
        busqueda.onBusquedaChange(texto)
    }

    fun ejecutarBusquedaInmediata() {
        busqueda.ejecutarBusquedaInmediata()
    }

    fun limpiarBusqueda() {
        busqueda.limpiarBusqueda()
    }

    fun abrirEquivalentesDesdeBuscador(producto: MoldeProductos) {
        busqueda.abrirEquivalentesParaProducto(producto, itemCarrito = null)
    }

    fun abrirEquivalentesDesdeCarrito(item: ItemVenta) {
        busqueda.abrirEquivalentesDesdeCarrito(item)
    }

    fun reintentarEquivalentes() {
        busqueda.reintentarEquivalentes()
    }

    fun cerrarEquivalentes() {
        busqueda.cerrarEquivalentes()
    }

    fun registrarFaltanteProductoAgotado(producto: MoldeProductos) {
        busqueda.registrarFaltanteProductoAgotado(producto)
    }

    fun registrarFaltanteNoEncontrado(textoBuscado: String) {
        busqueda.registrarFaltanteNoEncontrado(textoBuscado)
    }

    fun agregarEquivalenteAlCarrito(producto: MoldeProductos, presentacion: PresentacionProducto) {
        val agregado = carrito.agregarAlCarrito(producto, presentacion, 1, OrigenAlertaProducto.BUSCADOR)
        if (agregado) {
            // Éxito confirmado en el carrito (con su beep): se cierra el panel y se
            // limpia el buscador para dejar visible el carrito listo para seguir o cobrar.
            busqueda.cerrarEquivalentes()
            busqueda.limpiarBusqueda()
        } else {
            // Sin éxito no se cierra nada: la causa queda visible en el propio
            // panel para elegir otro equivalente o salir con conocimiento.
            val st = leer()
            val panel = st.panelEquivalentes
            if (panel != null && panel.error == null) {
                val motivo = st.alertaItemProducto?.mensaje ?: st.error
                    ?: "No se pudo agregar «${producto.nombre}» al carrito en este momento."
                actualizar { it.copy(panelEquivalentes = it.panelEquivalentes?.copy(error = motivo)) }
            }
        }
    }

    fun reemplazarConEquivalente(
        itemOriginal: ItemVenta,
        productoEquivalente: MoldeProductos,
        presentacionEquivalente: PresentacionProducto
    ) {
        carrito.reemplazarConEquivalente(itemOriginal, productoEquivalente, presentacionEquivalente)
    }

    /**
     * Escaneo global de código de barras físico sin requerir foco en el buscador.
     */
    fun escanearCodigoBarras(codigo: String) {
        busqueda.escanearCodigoBarras(codigo)
    }

    /**
     * Retira el aviso flotante del escaneo. El propio aviso se autocierra;
     * esto existe para que la pantalla pueda cerrarlo antes si hace falta.
     */
    fun limpiarAvisoEscaneo() {
        _uiState.update { it.copy(avisoEscaneo = null) }
    }

    // ───────────────────────────── CARRITO DE VENTAS ─────────────────────────────

    fun agregarAlCarrito(
        producto: MoldeProductos,
        presentacion: PresentacionProducto,
        cantidadInicial: Int = 1,
        origen: OrigenAlertaProducto = OrigenAlertaProducto.BUSCADOR
    ) {
        carrito.agregarAlCarrito(producto, presentacion, cantidadInicial, origen)
    }

    fun cambiarCantidadItem(
        productoId: String,
        presentacionId: String,
        delta: Int,
        origen: OrigenAlertaProducto = OrigenAlertaProducto.CARRITO
    ) {
        carrito.cambiarCantidadItem(productoId, presentacionId, delta, origen)
    }

    fun setCantidadItem(
        productoId: String,
        presentacionId: String,
        cantidadDeseada: Int,
        origen: OrigenAlertaProducto = OrigenAlertaProducto.CARRITO
    ) {
        carrito.setCantidadItem(productoId, presentacionId, cantidadDeseada, origen)
    }

    fun eliminarItemCarrito(productoId: String, presentacionId: String) {
        carrito.eliminarItemCarrito(productoId, presentacionId)
    }

    fun deshacerEliminarItem() {
        carrito.deshacerEliminarItem()
    }

    fun descartarDeshacerItem() {
        carrito.descartarDeshacerItem()
    }

    fun deshacerVaciarCarrito() {
        carrito.deshacerVaciarCarrito()
    }

    fun descartarDeshacerVaciar() {
        carrito.descartarDeshacerVaciar()
    }

    fun cambiarPresentacionItem(
        productoId: String,
        presentacionIdActual: String,
        nuevaPresentacionId: String
    ) {
        carrito.cambiarPresentacionItem(productoId, presentacionIdActual, nuevaPresentacionId)
    }

    fun cambiarLoteItem(
        productoId: String,
        presentacionIdActual: String,
        loteNumero: String
    ) {
        carrito.cambiarLoteItem(productoId, presentacionIdActual, loteNumero)
    }

    fun vaciarCarrito() {
        carrito.vaciarCarrito()
    }

    // ───────────────────────────── DESCUENTOS Y RECETAS ─────────────────────────────

    fun abrirDialogoDescuento() {
        carrito.abrirDialogoDescuento()
    }

    fun cerrarDialogoDescuento() {
        _uiState.update { it.copy(mostrarDialogoDescuento = false) }
    }

    fun setDescuento(monto: Double) {
        carrito.aplicarDescuento(monto)
    }

    fun ajustarDescuentoAlTope() {
        carrito.ajustarDescuentoAlTope()
    }

    fun aplicarDescuento(monto: Double) {
        carrito.aplicarDescuento(monto)
    }

    fun verificarRecetaVenta(datosReceta: com.app.administradorfarmadon.ventas.compartido.modelo.DatosRecetaMedica?) {
        carrito.verificarRecetaVenta(datosReceta)
    }

    // ───────────────────────────── CLIENTE Y CONSULTAS ─────────────────────────────

    fun establecerCliente(cliente: ClienteDeVenta) {
        this.cliente.establecerCliente(cliente)
    }

    fun guardarClienteYEstablecer(cliente: ClienteDeVenta, guardarEnDirectorio: Boolean = true) {
        this.cliente.guardarClienteYEstablecer(cliente, guardarEnDirectorio)
    }

    fun consultarDocumentoCliente(tipo: String, numero: String, autoAsignarSiEncontrado: Boolean = true) {
        cliente.consultarDocumentoCliente(tipo, numero, autoAsignarSiEncontrado)
    }

    fun aplicarResultadoCliente(res: ResultadoDocUi.Encontrado) {
        cliente.aplicarResultadoCliente(res)
    }

    fun limpiarResultadoConsultaDoc() {
        cliente.limpiarResultadoConsultaDoc()
    }

    fun limpiarError() {
        _uiState.update { it.copy(error = null) }
    }

    fun consultarDocumentoAuto(numero: String, autoAsignarSiEncontrado: Boolean = true) {
        cliente.consultarDocumentoAuto(numero, autoAsignarSiEncontrado)
    }

    fun asignarClienteManual(
        tipo: String,
        numero: String,
        nombre: String,
        direccion: String = "",
        guardarEnDirectorio: Boolean = true
    ) {
        cliente.asignarClienteManual(tipo, numero, nombre, direccion, guardarEnDirectorio)
    }

    fun limpiarCliente() {
        cliente.limpiarCliente()
    }

    /** Abono a la cuenta corriente del cliente actual (entra a la caja del turno). */
    suspend fun registrarAbonoCuenta(
        montoCentimos: Long,
        metodoTipoId: String,
        metodoNombre: String
    ): Result<Unit> = cliente.registrarAbonoCuenta(montoCentimos, metodoTipoId, metodoNombre)

    /** Configuración de crédito del cliente actual (solo dueño; la valida el repo). */
    suspend fun guardarConfigCuentaCliente(
        permiteFiado: Boolean,
        limiteCentimos: Long,
        plazoDias: Int
    ): Result<Unit> = cliente.guardarConfigCuentaCliente(permiteFiado, limiteCentimos, plazoDias)

    // ───────────────────────────── FLUJO DE COBRO E IDEMPOTENCIA ─────────────────────────────

    fun abrirOverlayCobro() {
        cobro.abrirOverlayCobro()
    }

    fun cerrarOverlayCobro() {
        cobro.cerrarOverlayCobro()
    }

    fun actualizarLineasPago(nuevasLineas: List<PagoVenta>) {
        cobro.actualizarLineasPago(nuevasLineas)
    }

    fun confirmarVenta(context: Context? = null) {
        cobro.confirmarVenta(context)
    }

    fun toggleCanjearPuntos() {
        cobro.toggleCanjearPuntos()
    }

    fun consultarVentaEnDuda() {
        cobro.consultarVentaEnDuda()
    }

    fun descartarVentaEnDuda() {
        cobro.descartarVentaEnDuda()
    }

    /**
     * ACUSE del aviso de papel pendiente — NO es confirmación de impresión.
     *
     * CERRAR significa únicamente: "la persona vio el aviso y revisará el
     * papel / reimprimirá en Ventas del día". Garantías:
     * - No crea ni toca ningún estado "impreso" (ese estado no existe en la
     *   app: ver [VerdadPapel], solo la mano confirma el papel).
     * - No borra la constancia: la venta y el pago siguen guardados y la
     *   boleta se puede reimprimir en Ventas del día cuantas veces se necesite.
     * - No duplica nada: solo retira el aviso para seguir vendiendo.
     * - No oculta un error fresco: si llegó otro error detrás del aviso,
     *   queda visible en la franja al cerrar este.
     */
    fun confirmarAvisoImpresion() {
        val id = _uiState.value.ventaExitosa?.id ?: return
        _uiState.update { actual ->
            if (actual.ventaExitosa?.id != id) actual else actual.copy(
                ventaExitosa = null,
                mensajeExito = null,
                mensajeImpresion = null,
                errorImpresion = null,
                imprimiendoTicket = false
            )
        }
    }

    // ───────────────────────────── SUSPENDER / REANUDAR VENTAS ─────────────────────────────

    fun suspenderVentaDirecta() {
        pausas.suspenderVentaDirecta()
    }

    fun abrirSheetSuspendidas() {
        pausas.abrirSheetSuspendidas()
    }

    fun cerrarSheetSuspendidas() {
        pausas.cerrarSheetSuspendidas()
    }

    fun solicitarReanudarVenta(v: VentaSuspendida) {
        pausas.solicitarReanudarVenta(v)
    }

    fun reanudarVentaSuspendida(v: VentaSuspendida) {
        pausas.reanudarVentaSuspendida(v)
    }

    fun cancelarDialogoReanudacion() {
        pausas.cancelarDialogoReanudacion()
    }

    fun confirmarReanudacionVaciarYReanudar() {
        pausas.confirmarReanudacionVaciarYReanudar()
    }

    fun confirmarReanudacionAnadirACarrito() {
        pausas.confirmarReanudacionAnadirACarrito()
    }

    fun descartarVentaSuspendida(id: String) {
        pausas.descartarVentaSuspendida(id)
    }

    fun solicitarDescartarSuspendida(id: String) {
        pausas.solicitarDescartarSuspendida(id)
    }

    fun cancelarDescartarSuspendida() {
        pausas.cancelarDescartarSuspendida()
    }

    fun notificarFallo(mensaje: String) {
        _uiState.update { it.copy(error = mensaje) }
    }

    fun notificarAlertaProducto(
        productoId: String,
        presentacionId: String,
        mensaje: String,
        origen: OrigenAlertaProducto = OrigenAlertaProducto.CARRITO
    ) {
        _uiState.update {
            it.copy(
                alertaItemProducto = AlertaItemProducto(
                    productoId = productoId,
                    presentacionId = presentacionId,
                    mensaje = mensaje,
                    origen = origen
                ),
                error = null
            )
        }
    }

    fun limpiarAlertaProducto() {
        _uiState.update { it.copy(alertaItemProducto = null) }
    }

    fun limpiarMensajes() {
        _uiState.update { it.copy(error = null, errorLecturaPos = null, errorFrescura = null, errorCaja = null, errorMetodosPago = null, errorSuspendidas = null, errorClientes = null, errorEmisor = null, mensajeExito = null, alertaItemProducto = null) }
    }

    /**
     * Abre el modal centrado Apple de apertura de turno in-situ (R24, R29).
     */
    fun abrirDialogoApertura() {
        _uiState.update { it.copy(mostrarDialogoApertura = true, errorAperturaCaja = null) }
    }

    /**
     * Cierra el diálogo de apertura sin alterar el estado del mostrador.
     */
    fun cerrarDialogoApertura() {
        _uiState.update { it.copy(mostrarDialogoApertura = false, errorAperturaCaja = null) }
    }

    /**
     * Ejecuta la apertura de caja a través de la puerta canónica (R5.1, R25).
     * Al registrarse en Firestore, la escucha viva del turno actualiza
     * el estado automáticamente y desbloquea el mostrador in-situ.
     */
    fun abrirCaja(fondoInicial: Double) {
        if (leer().abriendoCaja) return
        _uiState.update { it.copy(abriendoCaja = true, errorAperturaCaja = null) }
        viewModelScope.launch {
            val resultado = withContext(Dispatchers.IO) {
                cajaRepository.abrirCaja(
                    fondoInicial = fondoInicial,
                    cajeroId = SessionManager.idCajera,
                    cajeroNombre = SessionManager.nombreUsuario
                )
            }
            resultado.onSuccess {
                _uiState.update { it.copy(abriendoCaja = false, mostrarDialogoApertura = false, errorAperturaCaja = null) }
            }.onFailure { e ->
                _uiState.update { it.copy(abriendoCaja = false, errorAperturaCaja = e.message ?: "No se pudo abrir la caja") }
            }
        }
    }

    fun cargarDatosPruebaUx() {
        // Operación deshabilitada por R12 (Cero Datos de Relleno, Cero Seeds/Mocks)
    }
}
