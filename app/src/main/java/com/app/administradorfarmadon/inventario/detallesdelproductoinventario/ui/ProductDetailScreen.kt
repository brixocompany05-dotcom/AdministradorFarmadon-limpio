package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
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
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DialogoAccionApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.componentes_maestros.ui.DeletedProductOverlay
import com.app.administradorfarmadon.inventario.ajustesinventario.logica.AjusteInventarioViewModel
import com.app.administradorfarmadon.inventario.ajustesinventario.logica.ModoRegistroStock
import com.app.administradorfarmadon.inventario.ajustesinventario.ui.WorkspaceRegistroStock
import com.app.administradorfarmadon.inventario.ajustesinventario.ui.mensajeVolverDuranteGuardado
import com.app.administradorfarmadon.inventario.ajustesinventario.ui.puedeVolverDuranteOperacion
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

    fun salirDeRegistro() {
        // Reinicia el flujo para que la próxima vez arranque limpio.
        ajusteInventarioViewModel.reiniciar()
        modoRegistro = null
        loteSeleccionadoParaRegistro = null
    }

    val focusManagerDetail = LocalFocusManager.current
    val keyboardControllerDetail = LocalSoftwareKeyboardController.current
    val densityDetail = LocalDensity.current
    val isKeyboardVisibleDetail = WindowInsets.ime.getBottom(densityDetail) > 0
    BackHandler(enabled = true) {
        if (isKeyboardVisibleDetail) {
            keyboardControllerDetail?.hide()
            focusManagerDetail.clearFocus(force = true)
        } else {
            when {
                modoRegistro != null -> {
                    // Mismo guardián que el botón visible "Ficha": con un guardado
                    // en vuelo no se sale ni se descarta la respuesta en silencio.
                    val estadoAjuste = ajusteInventarioViewModel.state.value
                    if (puedeVolverDuranteOperacion(estadoAjuste.procesando, estadoAjuste.exito)) {
                        salirDeRegistro()
                    } else {
                        ajusteInventarioViewModel.avisar(mensajeVolverDuranteGuardado())
                    }
                }
                else -> onClose()
            }
        }
    }

    LaunchedEffect(productId) {
        viewModel.loadProduct(productId)
        viewModel.cargarCatalogoUbicaciones()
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
                } else if (modoRegistro != null) {
                    // Lote señalado por la alerta (si sigue existiendo en la ficha):
                    // la salida abre con ese lote ya elegido en vez de FEFO.
                    val loteDeLaAlerta = remember(uiState.product.indice, loteParaSalidaId) {
                        loteParaSalidaId?.let { idBuscado ->
                            uiState.product.lotes.values.firstOrNull {
                                it.loteId == idBuscado || it.numero == idBuscado
                            }
                        }
                    }
                    WorkspaceRegistroStock(
                        producto = uiState.product,
                        ajusteInventarioViewModel = ajusteInventarioViewModel,
                        modo = modoRegistro ?: ModoRegistroStock.ENTRADA,
                        loteInicial = loteSeleccionadoParaRegistro ?: loteDeLaAlerta,
                        onVolver = {
                            // Ojo: este callback también corre al cancelar la
                            // entrada. Solo se pregunta qué sigue si de verdad
                            // hubo un ingreso asentado.
                            val huboExito = ajusteInventarioViewModel.state.value.exito
                            val eraEntrada = modoRegistro == ModoRegistroStock.ENTRADA
                            salirDeRegistro()
                            if (eraEntrada && huboExito && accionesCreacionPendientes) {
                                accionesCreacionPendientes = false
                                mostrarConfirmacionCreacion = true
                            }
                        }
                    )
                } else {
                    ProductDetailContent(
                        p = uiState.product,
                        movements = viewModel.movements,
                        movimientosCargando = viewModel.movimientosCargando,
                        // El mes real de Analítica y Mermas se enciende al abrir
                        // esas pestañas (ver ProductDetailContent).
                        movimientosVentana = viewModel.movimientosVentana,
                        ventanaCargando = viewModel.ventanaCargando,
                        ventanaTruncada = viewModel.ventanaTruncada,
                        ventanaError = viewModel.ventanaError,
                        onReintentarVentana = { viewModel.reintentarVentanaAnalitica() },
                        onNecesitaHistorialVentana = { viewModel.asegurarVentanaAnalitica() },
                        kardexError = viewModel.kardexError,
                        onReintentarKardex = { viewModel.reintentarKardex() },
                        isPrivileged = uiState.isPrivileged,
                        initialTabIndex = initialTabIndex,
                        ubicacionesDisponibles = viewModel.ubicacionesDisponibles,
                        onClose = onClose,
                        onEdit = { onEdit(uiState.product) },
                        onTabChanged = onTabChanged,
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
                        onVerLote = { /* Se gestiona en el panel lateral de ModuloLotesYStock */ },
                        onDefinirPrioridad = { loteId, alTerminar ->
                            viewModel.definirLotePrioritario(uiState.product.indice, loteId) { alTerminar() }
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
                        hayMasMovimientos = viewModel.kardexHayMas,
                        kardexCargandoMas = viewModel.kardexCargandoMas,
                        onCargarMasKardex = { viewModel.cargarMasMovimientos() },
                        onGuardarConfiguracion = { campos, ubicacion, stockMinimo, activo, diasAlertaVencimiento, nuevoCodigo, ubicacionSecundaria, fefoAutomatico, onComplete ->
                            viewModel.guardarConfiguracionYLogistica(uiState.product.indice, campos, ubicacion, stockMinimo, activo, diasAlertaVencimiento, nuevoCodigo, ubicacionSecundaria, fefoAutomatico) { result ->
                                onComplete(result)
                            }
                        },
                        onGenerarCodigoUnico = { viewModel.generarCodigoInternoUnico() },
                        onVerificarDuplicadoCodigo = { codigo -> viewModel.buscarDuplicadoCodigo(codigo, uiState.product.indice) },
                        onMarcarEtiquetaImpresa = {
                            viewModel.marcarEtiquetaImpresa(
                                uiState.product.indice,
                                avisosEtiquetaVistos(uiState.product)
                            )
                        },
                        onEliminarProducto = { product, motivo, onComplete ->
                            viewModel.eliminarProductoDefinitivo(product.indice, motivo) { result ->
                                onComplete(result)
                                // El aviso lo publica el ViewModel; aquí solo se cierra al terminar.
                                if (result.isSuccess) onClose()
                            }
                        },
                        onEliminadoExito = { onClose() },
                        onGuardarPrecios = { presentaciones, presentacionesOriginales, onComplete ->
                            // El aviso lo publica el ViewModel; aquí solo se avisa al que llamó.
                            viewModel.guardarPresentacionesYPrecios(uiState.product.indice, presentaciones, presentacionesOriginales, onComplete)
                        },
                        guardandoPreciosEnCurso = viewModel.operacionesEnCurso.guardandoPrecios,
                        operacionesEnCurso = viewModel.operacionesEnCurso
                    )
                }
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
 * Banner que se queda hasta que la persona lo cierra (lote9-7).
 *
 * Muestra el texto completo, sin recortes ni auto-ocultado. El botón de
 * cierre limpia el aviso para que nada pegado reaparezca.
 *
 * @param aviso Par de texto y si es error (nulo esconde el banner).
 * @param onCerrar Limpia el aviso en todas sus fuentes.
 */
@Composable
private fun BannerAvisoFicha(
    aviso: Pair<String, Boolean>?,
    onCerrar: () -> Unit
) {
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
