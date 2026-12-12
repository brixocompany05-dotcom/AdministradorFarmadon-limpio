package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.configuracion.MOTIVO_BORRADO_PRODUCTO
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.configuracion.PanelBorradoProductoApple
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ProveedorTecladoVioraSiFalta
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.ReemplazoSeleccionado
import com.app.administradorfarmadon.inventario.compartido.logica.EstadoReclamoProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DialogoAccionApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.componentes_maestros.ui.DeletedProductOverlay
import com.app.administradorfarmadon.inventario.ajustesinventario.logica.AjusteInventarioViewModel
import com.app.administradorfarmadon.inventario.ajustesinventario.logica.ModoRegistroStock
import com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes.PanelAjustarStock
import com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes.PanelEntradaStock
import com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes.PanelSalidaStock
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.PanelReclamosProveedor
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.avisosEtiquetaVistos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AyudasDetalleProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailState
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailViewModel

/**
 * Pantalla de la ficha de detalle con avisos que sobreviven al giro (lote9).
 *
 * Muestra carga con contexto, error con causa y botones para reintentar o
 * volver, y un banner que la persona cierra cuando termina de leer. Todo
 * fallo sale en palabras simples con su siguiente paso.
 *
 * @param productId Producto pedido.
 * @param initialTabIndex Pestaña inicial.
 * @param modoEntradaInicial Verdadero si abre directo en registrar entrada.
 * @param modoSalidaInicial Verdadero si abre directo en registrar salida.
 * @param mostrarAccionesCreacion Verdadero si la entrada se abrió desde el alta
 *        de un producto: al terminar, ofrece crear otro o ir al inventario.
 * @param onCrearOtroProducto Aviso para volver al alta con una ficha nueva.
 * @param loteParaSalidaId Lote que la alerta señala para retirar (null = FEFO decide).
 * @param onClose Vuelve a la lista.
 * @param onEdit Abre la edición de la ficha.
 * @param onTabChanged Avisa qué pestaña se mira.
 * @param onAdjustStock Abre el ajuste de stock.
 * @param onFocusModeChanged Avisa el modo de enfoque.
 * @param viewModel Dueño del estado de la ficha.
 */
@Composable
fun ProductDetailScreen(
    productId: String,
    initialTabIndex: Int = 0,
    modoEntradaInicial: Boolean = false,
    modoSalidaInicial: Boolean = false,
    mostrarAccionesCreacion: Boolean = false,
    onCrearOtroProducto: () -> Unit = {},
    loteParaSalidaId: String? = null,
    onClose: () -> Unit,
    onEdit: (MoldeProductos) -> Unit,
    onTabChanged: (Int) -> Unit = {},
    onAdjustStock: (MoldeProductos, LoteProducto?) -> Unit = { _, _ -> },
    onFocusModeChanged: (Boolean) -> Unit = {},
    viewModel: ProductDetailViewModel = viewModel()
) {
    val uiState = viewModel.uiState
    val ajusteInventarioViewModel: AjusteInventarioViewModel = viewModel()
    val estadoAjuste by ajusteInventarioViewModel.state.collectAsState()
    // Ajustar mueve stock sin factura: el permiso se resuelve una sola vez y lo
    // usan tanto el panel del inspector como el de la alerta de stock.
    val puedeAjustarInventario = PuertaDueno.puedeOperarDinero(SessionManager.rol)
    // Una tarea por pantalla: nulo = ficha; ENTRADA, SALIDA o AJUSTE = registro.
    // La alerta puede pedir la tarea ya abierta: la entrada que falta o la salida del lote vencido.
    var modoRegistro by remember(productId, modoEntradaInicial, modoSalidaInicial) {
        mutableStateOf(
            when {
                modoSalidaInicial -> ModoRegistroStock.SALIDA
                modoEntradaInicial -> ModoRegistroStock.ENTRADA
                else -> null
            }
        )
    }
    var loteSeleccionadoParaRegistro by remember(productId) { mutableStateOf<LoteProducto?>(null) }
    // Confirmación al terminar una entrada que nació en el alta de producto:
    // la persona decide si sigue con otra ficha o vuelve al inventario.
    var mostrarConfirmacionCreacion by rememberSaveable(productId) { mutableStateOf(false) }
    // Se consume en la primera entrada: una entrada manual posterior desde la
    // misma ficha no vuelve a preguntar lo mismo.
    var accionesCreacionPendientes by rememberSaveable(productId, mostrarAccionesCreacion) {
        mutableStateOf(mostrarAccionesCreacion)
    }

    // El panel de stock avisa cuándo la nube confirmó de verdad la operación.
    // Se guarda aparte porque el ViewModel limpia `exito` al cerrar y esa señal
    // todavía decide si corresponde ofrecer "crear otro producto".
    var registroConExito by remember { mutableStateOf(false) }
    // Reclamos al proveedor: la deuda pendiente se abre desde la cabecera.
    var mostrarReclamos by remember { mutableStateOf(false) }
    var errorReclamos by remember { mutableStateOf<String?>(null) }
    var animacionExitoReclamo by remember {
        mutableStateOf<com.app.administradorfarmadon.inventario.compartido.ui.apple.TipoAnimacionAccionLote?>(null)
    }
    LaunchedEffect(estadoAjuste.exito) {
        if (estadoAjuste.exito) registroConExito = true
    }

    fun salirDeRegistro() {
        // Reinicia el flujo para que la próxima vez arranque limpio.
        ajusteInventarioViewModel.reiniciar()
        modoRegistro = null
        loteSeleccionadoParaRegistro = null
        registroConExito = false
    }

    /**
     * Cierra la tarea de stock sin perder el hilo del alta de producto.
     *
     * Si la entrada nació al crear la ficha y la nube confirmó el ingreso, se
     * ofrece seguir con otro producto o volver al inventario. Cualquier otra
     * salida vuelve directo a la ficha.
     */
    fun cerrarRegistroStock() {
        val eraEntrada = modoRegistro == ModoRegistroStock.ENTRADA
        val veniaDeCreacion = eraEntrada && registroConExito && accionesCreacionPendientes
        salirDeRegistro()
        if (veniaDeCreacion) {
            accionesCreacionPendientes = false
            mostrarConfirmacionCreacion = true
        }
    }

    val focusManagerDetail = LocalFocusManager.current
    val keyboardControllerDetail = LocalSoftwareKeyboardController.current
    val densityDetail = LocalDensity.current
    val imeVisibleDetail = WindowInsets.ime.getBottom(densityDetail) > 0
    LaunchedEffect(productId) {
        viewModel.loadProduct(productId)
    }

    DisposableEffect(productId) {
        onDispose {
            viewModel.detenerObservaciones()
        }
    }

    // Prioridad: aviso de operaciones del ViewModel. Todo aviso nace
    // en el ViewModel y sobrevive al giro (R25/UDF, lote9-1): cero fuente local.
    val avisoVm = viewModel.avisoOperacion
    val bannerMostrar: Pair<String, Boolean>? = when {
        avisoVm != null -> avisoVm.mensaje to avisoVm.esError
        else -> null
    }

    /**
     * Cierra el banner y limpia el aviso de operación (lote9-7).
     */
    fun cerrarBanner() {
        viewModel.limpiarAvisoOperacion()
    }

    ProveedorTecladoVioraSiFalta(despejarTeclado = true) {
    val tecladoVioraDetail = LocalVioraKeyboardController.current
    val isKeyboardVisibleDetail = (tecladoVioraDetail?.visible == true) || imeVisibleDetail
    BackHandler(enabled = true) {
        when {
            tecladoVioraDetail?.sesionActiva != null -> {
                tecladoVioraDetail.cerrar()
                focusManagerDetail.clearFocus(force = true)
            }
            isKeyboardVisibleDetail -> {
                keyboardControllerDetail?.hide()
                focusManagerDetail.clearFocus(force = true)
            }
            modoRegistro != null -> {
                // El panel flotante de la tarea es quien decide si puede
                // cerrarse: conserva lo escrito y pregunta antes de
                // descartarlo. Atrás no lo borra en silencio.
            }
            else -> onClose()
        }
    }

    // Panel lateral de borrado: su estado vive aquí para que empuje el
    // contenido (desplazamiento entero, sin reducirlo ni aplastarlo).
    var mostrarPanelBorrado by remember { mutableStateOf(false) }
    var procesandoBorrado by remember { mutableStateOf(false) }
    var errorBorrado by remember { mutableStateOf<String?>(null) }
    val panelProgreso by animateFloatAsState(
        targetValue = if (mostrarPanelBorrado) 1f else 0f,
        animationSpec = tween(240),
        label = "panel_borrado_push"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
    ) {
        when (uiState) {
            is ProductDetailState.Loading -> {
                CargaFichaConContexto()
            }
            is ProductDetailState.Error -> {
                ErrorFichaConReintento(
                    mensaje = uiState.message,
                    onReintentar = { viewModel.loadProduct(productId) },
                    onVolver = onClose
                )
            }
            is ProductDetailState.Success -> {
                // Blindaje: solo mostrar borrado si el producto cargado es el mismo que se pidió
                if (uiState.isDeleted && uiState.product.indice == productId) {
                    val infoVigente = if (AyudasDetalleProducto.esInfoEliminacionVigente(viewModel.infoEliminacionProductoId, productId)) {
                        viewModel.infoEliminacion
                    } else {
                        null
                    }
                    DeletedProductOverlay(
                        show = true,
                        onBack = onClose,
                        eliminadoPor = infoVigente?.email ?: "",
                        fechaEliminacion = infoVigente?.fechaStr ?: "",
                        motivoEliminacion = infoVigente?.motivo ?: ""
                    )
                } else if (uiState.isDeleted) {
                    // Estado stale de otro producto borrado → mostrar carga, no overlay ajeno
                    CargaFichaConContexto()
                } else {
                    // Lote señalado por la alerta (si sigue existiendo en la ficha):
                    // la salida abre con ese lote ya elegido en vez de FEFO.
                    val loteDeLaAlerta = remember(uiState.product.indice, loteParaSalidaId) {
                        loteParaSalidaId?.let { idBuscado ->
                            uiState.product.lotes.values.firstOrNull {
                                it.loteId == idBuscado || it.numero == idBuscado
                            }
                        }
                    }

                    // R26: si este producto y sede dejaron un intento sin confirmar,
                    // la tarea nueva se reanuda con la misma identidad para que la
                    // nube reconozca el ajuste y jamás lo duplique.
                    LaunchedEffect(modoRegistro, uiState.product.indice) {
                        when (modoRegistro) {
                            ModoRegistroStock.ENTRADA ->
                                ajusteInventarioViewModel.reanudarDuda(uiState.product, esSalida = false)
                            ModoRegistroStock.SALIDA ->
                                ajusteInventarioViewModel.reanudarDuda(uiState.product, esSalida = true)
                            ModoRegistroStock.AJUSTE -> {
                                ajusteInventarioViewModel.reanudarDuda(uiState.product, esSalida = true)
                                ajusteInventarioViewModel.reanudarDuda(uiState.product, esSalida = false)
                            }
                            null -> Unit
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { translationX = -440.dp.toPx() * panelProgreso }
                    ) {
                    ProductDetailContent(
                        p = uiState.product,
                        movements = viewModel.movements,
                        movimientosCargando = viewModel.movimientosCargando,
                        // El mes real de Analítica y Mermas se enciende al abrir
                        // esas pestañas (ver ProductDetailContent).
                        movimientosVentana = viewModel.movimientosVentana,
                        progresoBorrado = viewModel.progresoBorrado,
                        ventanaCargando = viewModel.ventanaCargando,
                        ventanaTruncada = viewModel.ventanaTruncada,
                        ventanaError = viewModel.ventanaError,
                        ritmoProveedor = viewModel.ritmoProveedor,
                        ritmoCargando = viewModel.ritmoCargando,
                        errorRitmo = viewModel.ritmoError,
                        onReintentarVentana = { viewModel.reintentarVentanaAnalitica() },
                        onNecesitaHistorialVentana = { viewModel.asegurarVentanaAnalitica() },
                        onNecesitaRitmoProveedor = { viewModel.asegurarRitmoProveedor() },
                        proveedoresDisponibles = viewModel.proveedoresDisponibles,
                        cargandoProveedores = viewModel.cargandoProveedores,
                        asignandoProveedor = viewModel.asignandoProveedor,
                        onNecesitaProveedores = { viewModel.cargarProveedores() },
                        onAsignarProveedor = { proveedor ->
                            viewModel.asignarProveedorHabitual(uiState.product.indice, proveedor)
                        },
                        corrigiendoDevolucion = viewModel.corrigiendoDevolucion,
                        onCorregirDevolucion = { movimiento ->
                            viewModel.corregirCondicionDevolucion(
                                devolucionId = movimiento.referenciaId,
                                productoId = uiState.product.indice
                            )
                        },
                        kardexError = viewModel.kardexError,
                        onReintentarKardex = { viewModel.reintentarKardex() },
                        lotesCargando = uiState.lotesCargando,
                        isPrivileged = uiState.isPrivileged,
                        precioCompartido = uiState.precioCompartido,
                        precioCompartidoError = uiState.precioCompartidoError,
                        mostrarAlcanceMultisede = uiState.mostrarAlcanceMultisede,
                        onPrevisualizarRetiroLote = { lote -> viewModel.prepararRetiroLote(lote) },
                        onMarcarRetiroLote = { lote, motivo, fuente, onComplete ->
                            viewModel.marcarRetiroLote(lote, motivo, fuente, onComplete)
                        },
                        onLiberarRetiroLote = { lote, motivo, onComplete ->
                            viewModel.liberarRetiroLote(lote, motivo, onComplete)
                        },
                        previewRetiroLote = viewModel.previewRetiroLote,
                        cargandoPreviewRetiro = viewModel.cargandoPreviewRetiro,
                        errorPreviewRetiro = viewModel.errorPreviewRetiro,
                        procesandoRetiroLote = viewModel.procesandoRetiroLote,
                        errorRetiroLote = viewModel.errorRetiroLote,
                        initialTabIndex = initialTabIndex,
                        ubicacionesDisponibles = viewModel.ubicacionesDisponibles,
                        onClose = onClose,
                        onEdit = { onEdit(uiState.product) },
                        onTabChanged = { indice ->
                            if (indice == 2 || indice == 4) viewModel.cargarMovimientos()
                            if (indice == 4) viewModel.cargarCatalogoUbicaciones()
                            onTabChanged(indice)
                        },
                        onRegistrarEntrada = {
                            loteSeleccionadoParaRegistro = null
                            modoRegistro = ModoRegistroStock.ENTRADA
                        },
                        onRegistrarSalida = { lote ->
                            loteSeleccionadoParaRegistro = lote
                            modoRegistro = ModoRegistroStock.SALIDA
                        },
                        onAjustarStock = { lote ->
                            loteSeleccionadoParaRegistro = lote
                            modoRegistro = ModoRegistroStock.AJUSTE
                        },
                        // Operaciones abiertas DENTRO del inspector del lote: misma
                        // pantalla, sin un diálogo encima de la ficha. El panel se
                        // encarga de avisar antes de descartar lo escrito.
                        contenidoAjuste = { lote, volver ->
                            PanelAjustarStock(
                                producto = uiState.product,
                                loteInicial = lote,
                                procesando = estadoAjuste.procesando,
                                mensajeError = estadoAjuste.mensajeError,
                                reintentoDisponible = estadoAjuste.reintentoDisponible,
                                errorRequiereReabrir = estadoAjuste.errorRequiereReabrir,
                                exito = estadoAjuste.exito,
                                embebido = true,
                                puedeAjustar = puedeAjustarInventario,
                                onRegistrarEntrada = { l, v, c, t, m, co ->
                                    ajusteInventarioViewModel.registrarEntrada(
                                        uiState.product, l, v, c, t, m, co
                                    )
                                },
                                onRegistrarSalida = { l, c, t, m ->
                                    ajusteInventarioViewModel.registrarSalida(
                                        uiState.product, l, c, t, m
                                    )
                                },
                                onReintentar = { ajusteInventarioViewModel.reintentar() },
                                onCorregir = { ajusteInventarioViewModel.limpiarError() },
                                onCerrarRegistro = {
                                    salirDeRegistro()
                                    volver()
                                }
                            )
                        },
                        contenidoSalida = { lote, volver ->
                            PanelSalidaStock(
                                producto = uiState.product,
                                loteInicial = lote,
                                procesando = estadoAjuste.procesando,
                                mensajeError = estadoAjuste.mensajeError,
                                reintentoDisponible = estadoAjuste.reintentoDisponible,
                                errorRequiereReabrir = estadoAjuste.errorRequiereReabrir,
                                exito = estadoAjuste.exito,
                                embebido = true,
                                onRegistrarSalida = { l, c, t, m ->
                                    ajusteInventarioViewModel.registrarSalida(
                                        uiState.product, l, c, t, m
                                    )
                                },
                                onReintentar = { ajusteInventarioViewModel.reintentar() },
                                onCorregir = { ajusteInventarioViewModel.limpiarError() },
                                onCerrarRegistro = {
                                    salirDeRegistro()
                                    volver()
                                }
                            )
                        },
                        onVerLote = { viewModel.cargarMovimientos() },
                        onDefinirPrioridad = { loteId, alTerminar ->
                            viewModel.definirLotePrioritario(uiState.product.indice, loteId) { resultado ->
                                alTerminar(resultado)
                            }
                        },
                        onCambiarBloqueo = { lote, ponerEnCuarentena, cantidad, motivo, onComplete ->
                            viewModel.cambiarBloqueoLote(uiState.product.indice, lote, ponerEnCuarentena, cantidad, motivo, onComplete)
                        },
                        onAnularIngreso = { lote, motivo, onComplete ->
                            viewModel.anularIngreso(uiState.product.indice, lote, motivo, onComplete)
                        },
                        onCorregirVencimiento = { lote, nuevoVenc, motivo, onComplete ->
                            viewModel.corregirVencimientoLote(uiState.product.indice, lote, nuevoVenc, motivo, onComplete)
                        },
                        onCorregirCosto = { lote, nuevoCosto, motivo, onComplete ->
                            viewModel.corregirCostoUnitarioLote(uiState.product.indice, lote, nuevoCosto, motivo, onComplete)
                        },
                        onCorregirProveedor = { lote, proveedorId, proveedorNombre, motivo, onComplete ->
                            viewModel.corregirProveedorLote(uiState.product.indice, lote, proveedorId, proveedorNombre, motivo, onComplete)
                        },
                        onGuardarObservaciones = { lote, texto, onComplete ->
                            viewModel.guardarObservacionesLote(uiState.product.indice, lote, texto, onComplete)
                        },
                        onEntregarMuestra = { lote, cantidad, destino, destinatario, onComplete ->
                            viewModel.entregarMuestra(uiState.product.indice, lote, cantidad, destino, destinatario, onComplete)
                        },
                        onDevolverProveedor = { lote, cantidad, guia, notaCredito, motivo, compensacion, onComplete ->
                            viewModel.registrarDevolucionProveedor(
                                productId = uiState.product.indice,
                                lote = lote,
                                cantidadDevuelta = cantidad,
                                guiaRetiro = guia,
                                notaCredito = notaCredito,
                                motivo = motivo,
                                modalidadCompensacion = compensacion
                            ) { res -> onComplete(res.aResultadoUnit()) }
                        },
                        onDarDeBaja = { lote, cantidad, motivo, onComplete ->
                            viewModel.darDeBajaRetenido(uiState.product.indice, lote, motivo, cantidad) { res ->
                                onComplete(res.aResultadoUnit())
                            }
                        },
                        reclamosProveedor = viewModel.reclamosProveedor,
                        onAbrirReclamos = {
                            errorReclamos = null
                            mostrarReclamos = true
                        },
                        hayMasMovimientos = viewModel.kardexHayMas,
                        kardexCargandoMas = viewModel.kardexCargandoMas,
                        onCargarMasKardex = { viewModel.cargarMasMovimientos() },
                        onGuardarConfiguracion = { campos, ubicacion, stockMinimo, activo, diasAlertaVencimiento, nuevoCodigo, ubicacionSecundaria, onComplete ->
                            viewModel.guardarConfiguracionYLogistica(uiState.product.indice, campos, ubicacion, stockMinimo, activo, diasAlertaVencimiento, nuevoCodigo, ubicacionSecundaria) { result ->
                                onComplete(result)
                            }
                        },
                        onGenerarCodigoUnico = { viewModel.generarCodigoInternoUnico() },
                        onCambiarConfiguracionAutomatica = { activa, onComplete ->
                            viewModel.cambiarConfiguracionAutomatica(uiState.product.indice, activa, onComplete)
                        },
                        onAplicarConfiguracionAutomatica = { min, dias, esperadoMin, esperadoDias, motivo, onComplete ->
                            viewModel.aplicarConfiguracionAutomatica(
                                uiState.product.indice, min, dias, esperadoMin, esperadoDias, motivo, onComplete
                            )
                        },
                        onVerificarDuplicadoCodigo = { codigo -> viewModel.buscarDuplicadoCodigo(codigo, uiState.product.indice) },
                        onMarcarEtiquetaImpresa = { cantidades ->
                            viewModel.marcarEtiquetaImpresa(
                                uiState.product.indice,
                                avisosEtiquetaVistos(uiState.product),
                                cantidades
                            )
                        },
                        onSolicitarEliminarBorrado = {
                            errorBorrado = null
                            viewModel.limpiarProgresoBorrado()
                            mostrarPanelBorrado = true
                        },
                        onGuardarPrecios = { presentaciones, presentacionesOriginales, conteoId, conteoOriginal, onComplete ->
                            // El aviso lo publica el ViewModel; aquí solo se avisa al que llamó.
                            viewModel.guardarPresentacionesYPrecios(
                                productId = uiState.product.indice,
                                presentaciones = presentaciones,
                                presentacionesOriginales = presentacionesOriginales,
                                presentacionConteoId = conteoId,
                                presentacionConteoOriginal = conteoOriginal,
                                onComplete = onComplete
                            )
                        },
                        guardandoPreciosEnCurso = viewModel.operacionesEnCurso.guardandoPrecios,
                        operacionesEnCurso = viewModel.operacionesEnCurso
                    )

                    when (modoRegistro) {
                        ModoRegistroStock.ENTRADA -> PanelEntradaStock(
                            producto = uiState.product,
                            procesando = estadoAjuste.procesando,
                            mensajeError = estadoAjuste.mensajeError,
                            reintentoDisponible = estadoAjuste.reintentoDisponible,
                            errorRequiereReabrir = estadoAjuste.errorRequiereReabrir,
                            exito = estadoAjuste.exito,
                            onRegistrarEntrada = { lote, venc, cant, tipo, motivo, costo ->
                                ajusteInventarioViewModel.registrarEntrada(
                                    uiState.product, lote, venc, cant, tipo, motivo, costo
                                )
                            },
                            onReintentar = { ajusteInventarioViewModel.reintentar() },
                            onCorregir = { ajusteInventarioViewModel.limpiarError() },
                            onCerrarRegistro = { cerrarRegistroStock() }
                        )

                        ModoRegistroStock.SALIDA -> PanelSalidaStock(
                            producto = uiState.product,
                            loteInicial = loteSeleccionadoParaRegistro ?: loteDeLaAlerta,
                            procesando = estadoAjuste.procesando,
                            mensajeError = estadoAjuste.mensajeError,
                            reintentoDisponible = estadoAjuste.reintentoDisponible,
                            errorRequiereReabrir = estadoAjuste.errorRequiereReabrir,
                            exito = estadoAjuste.exito,
                            onRegistrarSalida = { lote, cant, tipo, motivo ->
                                ajusteInventarioViewModel.registrarSalida(
                                    uiState.product, lote, cant, tipo, motivo
                                )
                            },
                            onReintentar = { ajusteInventarioViewModel.reintentar() },
                            onCorregir = { ajusteInventarioViewModel.limpiarError() },
                            onCerrarRegistro = { cerrarRegistroStock() }
                        )

                        ModoRegistroStock.AJUSTE -> {
                            PanelAjustarStock(
                                producto = uiState.product,
                                loteInicial = loteSeleccionadoParaRegistro,
                                procesando = estadoAjuste.procesando,
                                mensajeError = estadoAjuste.mensajeError,
                                reintentoDisponible = estadoAjuste.reintentoDisponible,
                                errorRequiereReabrir = estadoAjuste.errorRequiereReabrir,
                                puedeAjustar = puedeAjustarInventario,
                                onRegistrarEntrada = { lote, venc, cant, tipo, motivo, costo ->
                                    ajusteInventarioViewModel.registrarEntrada(
                                        uiState.product, lote, venc, cant, tipo, motivo, costo
                                    )
                                },
                                onRegistrarSalida = { lote, cant, tipo, motivo ->
                                    ajusteInventarioViewModel.registrarSalida(
                                        uiState.product, lote, cant, tipo, motivo
                                    )
                                },
                                onReintentar = { ajusteInventarioViewModel.reintentar() },
                                onCorregir = { ajusteInventarioViewModel.limpiarError() },
                                onCerrarRegistro = { cerrarRegistroStock() },
                                exito = estadoAjuste.exito
                            )
                        }

                        null -> Unit
                    }
                    }
                }
            }
        }
        val productoReclamos = (uiState as? ProductDetailState.Success)?.product
        if (mostrarReclamos && productoReclamos != null) {
            PanelReclamosProveedor(
                producto = productoReclamos,
                reclamos = viewModel.reclamosProveedor,
                procesando = viewModel.resolviendoReclamo,
                error = errorReclamos,
                onCerrar = {
                    if (!viewModel.resolviendoReclamo && animacionExitoReclamo == null) {
                        mostrarReclamos = false
                    }
                },
                onRegistrarNota = { reclamo, numero ->
                    errorReclamos = null
                    viewModel.resolverReclamoProveedor(
                        reclamo = reclamo,
                        resolucion = EstadoReclamoProveedor.RESOLUCION_NOTA_CREDITO,
                        // El motivo real del retiro viaja con la nota: así el
                        // detalle del saldo explica el "por qué", no solo el número.
                        detalle = listOf(
                            reclamo.motivo.trim(),
                            "Nota de crédito N° $numero"
                        ).filter { it.isNotBlank() }.joinToString(" · "),
                        notaCreditoNumero = numero,
                        cantidadTexto = com.app.administradorfarmadon.inventario.compartido.logica
                            .FormatoCantidadInventario.formatear(
                                reclamo.cantidadDevuelta,
                                uiState.product
                            )
                    ) { res ->
                        if (res.isFailure) errorReclamos = res.exceptionOrNull()?.message
                        else animacionExitoReclamo =
                            com.app.administradorfarmadon.inventario.compartido.ui.apple.TipoAnimacionAccionLote.RESOLVER_PROVEEDOR
                    }
                },
                onRecibirReposicion = { reclamo, reemplazo ->
                    errorReclamos = null
                    viewModel.registrarReposicionReclamo(
                        reemplazo = reemplazo,
                        reclamo = reclamo
                    ) { res ->
                        if (res.isFailure) errorReclamos = res.exceptionOrNull()?.message
                        else animacionExitoReclamo =
                            com.app.administradorfarmadon.inventario.compartido.ui.apple.TipoAnimacionAccionLote.RESOLVER_PROVEEDOR
                    }
                },
                onCerrarReclamo = { reclamo, detalle ->
                    errorReclamos = null
                    viewModel.resolverReclamoProveedor(
                        reclamo = reclamo,
                        resolucion = EstadoReclamoProveedor.RESOLUCION_RECHAZADO,
                        detalle = detalle
                    ) { res ->
                        if (res.isFailure) errorReclamos = res.exceptionOrNull()?.message
                        else animacionExitoReclamo =
                            com.app.administradorfarmadon.inventario.compartido.ui.apple.TipoAnimacionAccionLote.RESOLVER_BAJA
                    }
                },
                onConfirmarReembolso = { reclamo, medio, referencia, entrarACaja ->
                    errorReclamos = null
                    viewModel.registrarReembolsoProveedor(
                        reclamo = reclamo,
                        medioLabel = medio,
                        referencia = referencia,
                        entrarACaja = entrarACaja
                    ) { res ->
                        if (res.isFailure) errorReclamos = res.exceptionOrNull()?.message
                        else animacionExitoReclamo =
                            com.app.administradorfarmadon.inventario.compartido.ui.apple.TipoAnimacionAccionLote.RESOLVER_REEMBOLSO
                    }
                },
                animacionExito = animacionExitoReclamo,
                onAnimacionExitoTerminada = {
                    animacionExitoReclamo = null
                    if (viewModel.reclamosProveedor.none {
                            EstadoReclamoProveedor.estaPendiente(it.estado)
                        }
                    ) {
                        mostrarReclamos = false
                    }
                },
                productosReemplazo = viewModel.productosReemplazo,
                buscandoReemplazo = viewModel.buscandoReemplazo,
                errorBusquedaReemplazo = viewModel.errorBusquedaReemplazo,
                onBuscarReemplazo = { texto, reclamo ->
                    viewModel.buscarProductosReemplazo(
                        texto = texto,
                        proveedorId = reclamo.proveedorId,
                        productoOriginalId = reclamo.productoId
                    )
                }
            )
        }

        if (mostrarPanelBorrado || panelProgreso > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(enabled = !procesandoBorrado) { mostrarPanelBorrado = false }
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
                    .graphicsLayer { translationX = (1f - panelProgreso) * 440.dp.toPx() }
            ) {
                PanelBorradoProductoApple(
                    productoNombre = (uiState as? ProductDetailState.Success)?.product?.nombre.orEmpty(),
                    progreso = viewModel.progresoBorrado,
                    procesando = procesandoBorrado,
                    error = errorBorrado,
                    onConfirmar = {
                        errorBorrado = null
                        procesandoBorrado = true
                        viewModel.eliminarProductoDefinitivo(
                            (uiState as? ProductDetailState.Success)?.product?.indice.orEmpty(),
                            MOTIVO_BORRADO_PRODUCTO
                        ) { res ->
                            procesandoBorrado = false
                            if (res.isSuccess) {
                                mostrarPanelBorrado = false
                                onClose()
                            } else {
                                errorBorrado = TraductorErroresHumanos
                                    .traducir(res.exceptionOrNull(), "eliminar el producto")
                                    .texto()
                            }
                        }
                    },
                    onCerrar = { mostrarPanelBorrado = false }
                )
            }
        }

        BannerAvisoFicha(
            aviso = bannerMostrar,
            onCerrar = { cerrarBanner() }
        )

        // Cierre del ciclo "crear producto → cargar stock": la persona decide
        // si sigue con otra ficha o vuelve al inventario. Alerta Apple, sin
        // botones de sistema ni salidas automáticas a ciegas.
        if (mostrarConfirmacionCreacion) {
            DialogoAccionApple(
                icono = Icons.Outlined.CheckCircle,
                colorIcono = EstiloApple.verde,
                titulo = "Stock cargado",
                mensaje = "El producto ya tiene existencias. ¿Qué quieres hacer ahora?",
                onCerrar = { mostrarConfirmacionCreacion = false },
                textoPrincipal = "Crear otro producto",
                onPrincipal = {
                    mostrarConfirmacionCreacion = false
                    onCrearOtroProducto()
                },
                textoSecundario = "Ir al inventario",
                onSecundario = {
                    mostrarConfirmacionCreacion = false
                    onClose()
                }
            )
        }
    }
    }
}

/**
 * Espera de la ficha con contexto (lote9-9).
 *
 * Dice qué se carga en vez de un círculo mudo.
 */
@Composable
private fun CargaFichaConContexto() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(color = FDColors.Primary, strokeWidth = 2.5.dp)
            Text(
                text = AyudasDetalleProducto.mensajeCargaFicha(),
                style = FDType.Body.copy(color = FDColors.TextSecondary, fontSize = 13.sp)
            )
        }
    }
}

/**
 * Error de la ficha con causa y dos salidas (lote9-6).
 *
 * Muestra qué pasó en palabras simples y ofrece reintentar o volver a
 * la lista. Nada crudo en inglés llega a la persona.
 *
 * @param mensaje Causa lista para mostrar.
 * @param onReintentar Vuelve a pedir la ficha.
 * @param onVolver Regresa a la lista.
 */
@Composable
private fun ErrorFichaConReintento(
    mensaje: String,
    onReintentar: () -> Unit,
    onVolver: () -> Unit
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = FDColors.Error,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = mensaje,
                style = FDType.Body.copy(color = FDColors.TextPrimary, fontSize = 14.sp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(onClick = onReintentar) {
                    Text("Reintentar")
                }
                OutlinedButton(onClick = onVolver) {
                    Text("Volver")
                }
            }
        }
    }
}

/**
 * Aviso flotante de la ficha.
 *
 * Los éxitos se retiran solos a los pocos segundos para no dejar un banner
 * fijo tapando la pantalla. Los errores permanecen hasta que la persona los
 * cierra, porque ocultar una causa real sería deshonesto.
 *
 * @param aviso Par de texto y si es error (nulo esconde el banner).
 * @param onCerrar Limpia el aviso en todas sus fuentes.
 */
@Composable
private fun BannerAvisoFicha(
    aviso: Pair<String, Boolean>?,
    onCerrar: () -> Unit
) {
    LaunchedEffect(aviso?.first, aviso?.second) {
        if (aviso != null && !aviso.second) {
            delay(2800)
            onCerrar()
        }
    }
    AnimatedVisibility(
        visible = aviso != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
    ) {
        aviso?.let { (msg, isError) ->
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                Surface(
                    color = if (isError) FDColors.Error.copy(alpha = 0.95f) else FDColors.Success.copy(alpha = 0.95f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (isError) FDColors.Error else FDColors.Success),
                    tonalElevation = 6.dp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isError) Icons.Outlined.ErrorOutline else Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.size(10.dp))
                        Text(
                            text = msg,
                            style = FDType.Body.copy(color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = onCerrar,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Cerrar aviso",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Convierte el resultado financiero en el Result<Unit> que consumen los paneles.
 *
 * @return Éxito si la operación se aplicó o ya estaba aplicada; si no, el motivo real.
 */
private fun ResultadoOperacionFinanciera.aResultadoUnit(): Result<Unit> =
    if (esExitosaOYaAplicada) {
        Result.success(Unit)
    } else {
        val causa = when (this) {
            is ResultadoOperacionFinanciera.Conflicto -> motivo
            is ResultadoOperacionFinanciera.ErrorPermanente -> causa
            is ResultadoOperacionFinanciera.ErrorReintentable -> causa
            is ResultadoOperacionFinanciera.Desconocido -> motivo
            is ResultadoOperacionFinanciera.Cancelada -> motivo
            else -> "No se pudo completar la operación."
        }
        Result.failure(IllegalStateException(causa))
    }
