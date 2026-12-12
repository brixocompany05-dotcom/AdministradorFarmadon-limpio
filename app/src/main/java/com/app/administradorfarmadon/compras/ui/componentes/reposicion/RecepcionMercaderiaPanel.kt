package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.Check
import compose.icons.feathericons.ChevronLeft
import compose.icons.feathericons.Plus
import compose.icons.feathericons.RotateCcw
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.SesionViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.VioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.despejarTecladoViora
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import androidx.compose.runtime.collectAsState
import com.app.administradorfarmadon.compras.modelo.CausaDiferenciaPapel
import com.app.administradorfarmadon.compras.modelo.ItemRecepcionEntrega
import com.app.administradorfarmadon.compras.modelo.LoteExistenteVista
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle
import com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado
import com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado.ResultadoEscaneoRecepcion
import com.app.administradorfarmadon.compartido.escaneo.ObservadorEscanerHid
import com.app.administradorfarmadon.compartido.escaneo.ReglasEscanerHid
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.CreditoDisponibleNota
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AlertaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoEtiquetaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import kotlinx.coroutines.delay

/**
 * Pantalla completa de Recepción Física de Mercadería de Compras.
 *
 * Ocupa todo el ancho y alto disponibles (no es un diálogo) para que la tabla de
 * productos respire y las columnas no se aplasten en tablet horizontal.
 *
 * Arquitectura modular y responsabilidades claras:
 * - Cabecera fija con proveedor, número de orden y salida segura.
 * - Columna izquierda (60%): [RecepcionMatrizProductos] (tabla industrial, lotes, vencimiento, costos).
 * - Columna derecha (40%): [RecepcionPanelLiquidacion] (cuadre financiero, comprobante, pagos, saldo a favor).
 * - Alertas modales: [DialogoAgregarProductoAdicionalFactura], selector de vencimiento y alertas de descuadre.
 */
@Composable
fun RecepcionMercaderiaPanel(
    pedido: PedidoCompra,
    facturaExistente: FacturaCompra? = null,
    procesando: Boolean = false,
    indiceLotes: Map<String, List<LoteExistenteVista>> = emptyMap(),
    saldoAFavorDisponible: Double = 0.0,
    /** Notas y devoluciones que formaron el saldo a favor, para mostrarlo sin secretos. */
    creditosSaldoAFavor: List<CreditoDisponibleNota> = emptyList(),
    metodosPago: List<InstanciaPago> = emptyList(),
    facturasExistentes: List<FacturaCompra> = emptyList(),
    catalogoProductos: List<PharmProduct> = emptyList(),
    categorias: List<CategoriaProducto> = emptyList(),
    errorServidor: String? = null,
    errorIndiceLotes: String? = null,
    mostrarAvisoOrdenCerrada: Boolean = false,
    mostrarAvisoOrdenActualizada: Boolean = false,
    presenciaAjena: String? = null,
    onActualizarOrden: () -> Unit = {},
    nuevoProductoRecienCreado: PharmProduct? = null,
    onConsumirNuevoProducto: () -> Unit = {},
    onRegistrarNuevoProducto: (proveedorId: String, proveedorNombre: String) -> Unit = { _, _ -> },
    simboloMoneda: String = "",
    onDismiss: () -> Unit,
    onAsentarRecepcion: (
        numeroFactura: String,
        condicionPago: String,
        fechaVencimientoPago: String,
        fechaEmisionPapel: String,
        montoFactura: Double,
        montoPagado: Double,
        metodoPago: String,
        pagosRecepcion: List<PagoDetalle>,
        saldoAFavorUsado: Double,
        itemsRecepcion: List<ItemRecepcionEntrega>,
        cerrarConAjuste: Boolean,
        notasActa: String,
        causaDiferencia: String,
        detalleDiferencia: String,
        faltantesDescartados: List<String>
    ) -> Unit
) {
    // El formulario vive mientras dura la recepción (mismo pedido y misma factura):
    // jamás se recrea por cambio de versión (eso borraba todo lo escrito, R10/R22).
    val estado = remember(pedido.id, facturaExistente?.id) {
        val prefijo = SessionManager.sucursalIdEfectiva.takeIf { it.isNotBlank() }?.take(3)?.uppercase() ?: "SC"
        RecepcionMercaderiaEstado(pedido, indiceLotes, facturaExistente, saldoAFavorDisponible, metodosPago, facturasExistentes, catalogoProductos, prefijo)
    }

    // Si la orden cambió en vivo (otro usuario agregó productos o ajustó cantidades),
    // la nueva versión se FUSIONA dentro del formulario abierto conservando intacto
    // cada lote, vencimiento, costo y dato de comprobante ya escrito (R10, R22, SSOT).
    LaunchedEffect(pedido.version) {
        estado.fusionarOrdenActualizada(pedido)
    }

    LaunchedEffect(indiceLotes) {
        if (indiceLotes.isNotEmpty()) {
            estado.actualizarIndiceLotes(indiceLotes)
        }
    }

    LaunchedEffect(nuevoProductoRecienCreado) {
        val prod = nuevoProductoRecienCreado
        if (prod != null) {
            estado.agregarProductoAdicional(prod)
            onConsumirNuevoProducto()
        }
    }

    var indexFilaEnFoco by remember { mutableIntStateOf(-1) }
    var mostrarConfirmacionDescuadre by remember { mutableStateOf(false) }
    var rootY by remember { mutableFloatStateOf(0f) }
    var mostrarPanelAgregarAdicional by remember { mutableStateOf(false) }
    var mostrarAvisoDescartar by remember { mutableStateOf(false) }

    val intentarCerrar = {
        if (!procesando) {
            if (estado.hayDatosSinGuardar) {
                mostrarAvisoDescartar = true
            } else {
                onDismiss()
            }
        }
    }

    // ── Escaneo con pistola (dispositivo HID) ──
    // La pantalla intercepta el teclado ANTES que cualquier campo, botón o
    // BackHandler. Por eso el ENTER de la pistola nunca cierra la recepción ni
    // activa el botón de volver (la causa del cierre inesperado).
    val observadorEscaner = remember { ObservadorEscanerHid() }
    var resultadoEscaneo by remember { mutableStateOf<ResultadoEscaneoRecepcion?>(null) }
    var codigoSinCoincidencia by remember { mutableStateOf<String?>(null) }

    val capturaEscaneoHabilitada = !mostrarPanelAgregarAdicional &&
        !mostrarConfirmacionDescuadre &&
        !mostrarAvisoDescartar

    // Los avisos informativos se retiran solos: no piden un clic de "Cerrar".
    LaunchedEffect(resultadoEscaneo) {
        val actual = resultadoEscaneo
        val seCierraSolo = actual is ResultadoEscaneoRecepcion.Exito ||
            actual is ResultadoEscaneoRecepcion.CodigoAsignado ||
            actual is ResultadoEscaneoRecepcion.SinProductosPendientes
        if (seCierraSolo) {
            delay(4000L)
            if (resultadoEscaneo === actual) {
                resultadoEscaneo = null
            }
        }
    }

    val entregarCodigoEscaneado: (String) -> Unit = entrega@{ codigo ->
        if (!capturaEscaneoHabilitada || procesando) return@entrega
        if (estado.edicionBloqueada(procesando, presenciaAjena)) return@entrega
        when (val resultado = estado.procesarCodigoEscaneado(codigo)) {
            is ResultadoEscaneoRecepcion.RequiereElegirProductoParaCodigo -> {
                resultadoEscaneo = null
                codigoSinCoincidencia = resultado.codigo
            }
            null -> Unit
            else -> resultadoEscaneo = resultado
        }
    }

    val manejarTeclaEscaner: (KeyEvent) -> Boolean = teclado@{ evento ->
        if (evento.type != KeyEventType.KeyDown) return@teclado false
        val ahora = SystemClock.uptimeMillis()
        when (evento.key) {
            Key.Enter, Key.NumPadEnter -> {
                // "Caliente" = el Enter llegó pegado al código: es de la pistola.
                val caliente = observadorEscaner.entradaCaliente(ahora)
                val codigo = observadorEscaner.terminador(ahora)
                when {
                    codigo != null -> {
                        entregarCodigoEscaneado(codigo)
                        true
                    }
                    caliente || observadorEscaner.esSufijoResidual(ahora) -> true
                    else -> false
                }
            }
            Key.Tab -> {
                val caliente = observadorEscaner.entradaCaliente(ahora)
                val codigo = observadorEscaner.terminadorTab(ahora)
                when {
                    codigo != null -> {
                        entregarCodigoEscaneado(codigo)
                        true
                    }
                    caliente -> true
                    else -> false
                }
            }
            Key.Escape -> {
                observadorEscaner.reiniciar()
                codigoSinCoincidencia = null
                true
            }
            else -> {
                // Los caracteres se OBSERVAN (no se consumen): el campo enfocado
                // decide si los deja pasar. Así la escritura manual sigue igual.
                val unicode = evento.nativeKeyEvent.unicodeChar
                if (unicode != 0) {
                    val caracter = unicode.toChar()
                    if (ReglasEscanerHid.esCaracterDeCodigo(caracter)) {
                        observadorEscaner.caracter(caracter, ahora)
                    }
                }
                false
            }
        }
    }

    // El teclado abierto se detecta aquí (Viora en pantalla o IME del sistema) para despejar
    // botones inferiores y que todo campo quede siempre legible arriba del teclado (R18).
    val densidadTeclado = LocalDensity.current
    val tecladoPadre = LocalVioraKeyboardController.current
    val tecladoRecepcion = LocalVioraKeyboardController.current
    val tecladoVioraHabilitado by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
    val tecladoVioraVisible = tecladoRecepcion?.visible == true && tecladoVioraHabilitado
    val tecladoAbierto = WindowInsets.ime.getBottom(densidadTeclado) > 0 || tecladoVioraVisible
    val focusManagerRecepcion = LocalFocusManager.current

    BackHandler(enabled = !procesando) {
        if (tecladoVioraVisible) {
            tecladoRecepcion?.cerrar()
            focusManagerRecepcion.clearFocus(force = true)
        } else if (mostrarPanelAgregarAdicional) {
            mostrarPanelAgregarAdicional = false
        } else if (codigoSinCoincidencia != null) {
            codigoSinCoincidencia = null
        } else {
            intentarCerrar()
        }
    }

    DisposableEffect(Unit) {
        tecladoPadre?.cerrar()
        onDispose { tecladoRecepcion?.cerrar() }
    }

    CompositionLocalProvider(LocalVioraKeyboardController provides tecladoRecepcion) {
    Surface(
        // Escudo de toque: la pantalla completa tapa la app de fondo y no deja
        // que un toque en una zona vacía active pestañas o botones de atrás.
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {},
        color = EstiloApple.fondoAgrupado
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .despejarTecladoViora()
                .onGloballyPositioned { rootY = it.positionInRoot().y }
                .onPreviewKeyEvent { evento -> manejarTeclaEscaner(evento) }
        ) {
            val tienePendientesSinLlenar = estado.items.any { it.cantidadPendiente > 0 && it.cantidadRecibir.isBlank() }
            val edicionBloqueada = estado.edicionBloqueada(procesando, presenciaAjena)

            val tutorialRecepcionId = when {
                estado.usarSaldoAFavor || estado.saldoAFavorDisponible > 0.01 -> "compras_aplicar_saldo_recepcion"
                pedido.recepciones.isNotEmpty() || facturaExistente != null -> "compras_recibir_pendiente"
                estado.numeroFactura.isBlank() || RecepcionMercaderiaEstado.esSinComprobante(estado.numeroFactura) -> "compras_recibir_sin_factura"
                else -> "compras_recibir_con_factura"
            }

            CabeceraRecepcionMercaderia(
                pedido = pedido,
                procesando = procesando,
                edicionBloqueada = edicionBloqueada,
                puedeDeshacerLlenado = estado.puedeDeshacerLlenado,
                tienePendientesSinLlenar = tienePendientesSinLlenar,
                compacta = tecladoAbierto,
                tutorialId = tutorialRecepcionId,
                // La cabecera solo anuncia el estado; el saldo a favor se explica
                // y se aplica en su banner del panel de liquidación (R15).
                onAgregarProductoAdicional = {
                    if (!edicionBloqueada) {
                        tecladoRecepcion?.cerrar()
                        focusManagerRecepcion.clearFocus(force = true)
                        mostrarPanelAgregarAdicional = true
                    }
                },
                onRecibirTodo = { estado.completarCantidadesPendientes() },
                onDeshacerCantidades = { estado.deshacerLlenado() },
                onCerrar = intentarCerrar
            )
            AvisoFlotanteOrdenActualizada(
                visible = mostrarAvisoOrdenActualizada,
                onActualizar = onActualizarOrden,
                onDescartar = intentarCerrar
            )
            AvisoFlotanteOrdenCerrada(
                visible = mostrarAvisoOrdenCerrada,
                onEntendido = { if (!procesando) onDismiss() }
            )
            AvisoFlotantePresenciaAjena(nombre = presenciaAjena)


            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = if (tecladoAbierto) 8.dp else 14.dp)
            ) {
                val anchoDisponible = maxWidth
                // Proporción equilibrada 64% Productos / 36% Liquidación en tablet horizontal.
                val anchoLiquidacion = (anchoDisponible * 0.36f).coerceIn(340.dp, 440.dp)

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Panel Izquierdo: Matriz de Cotejo Apple con toda la altura disponible
                    RecepcionMatrizProductos(
                        estado = estado,
                        simboloMoneda = simboloMoneda,
                        indiceLotes = indiceLotes,
                        procesando = procesando,
                        presenciaAjena = presenciaAjena,
                        tecladoAbierto = tecladoAbierto,
                        indexFilaEnFoco = indexFilaEnFoco,
                        rootY = rootY,
                        onFilaEnFoco = { idx, _ ->
                            indexFilaEnFoco = idx
                        },
                        onDescartarFaltante = { productoId -> estado.descartarFaltante(productoId) },
                        resultadoEscaneo = resultadoEscaneo,
                        onCerrarResultadoEscaneo = { resultadoEscaneo = null },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )

                    if (mostrarPanelAgregarAdicional && presenciaAjena == null) {
                        // Panel Lateral Apple Integrado (Slide-Over Inspector): Cero diálogos móviles
                        PanelAgregarProductoAdicionalFacturaApple(
                            catalogoProductos = catalogoProductos,
                            proveedorId = pedido.proveedorId,
                            proveedorNombre = pedido.proveedorNombre,
                            productosEnOrden = estado.items.map { it.productoId }.toSet(),
                            procesando = procesando,
                            onProductoSeleccionado = { prod ->
                                estado.agregarProductoAdicional(prod)
                            },
                            onRegistrarNuevoProducto = { provId, provNom ->
                                mostrarPanelAgregarAdicional = false
                                onRegistrarNuevoProducto(provId, provNom)
                            },
                            onCerrar = { mostrarPanelAgregarAdicional = false },
                            modifier = Modifier
                                .width(anchoLiquidacion)
                                .fillMaxHeight()
                        )
                    } else {
                        // Panel Derecho: Liquidación Ejecutiva Apple
                        RecepcionPanelLiquidacion(
                            estado = estado,
                            simboloMoneda = simboloMoneda,
                            creditosSaldoAFavor = creditosSaldoAFavor,
                            procesando = procesando,
                            errorServidor = errorServidor,
                            errorIndiceLotes = errorIndiceLotes,
                            rootY = rootY,
                            onLiquidacionYChange = { },
                            presenciaAjena = presenciaAjena,
                            tecladoAbierto = tecladoAbierto,
                            onConfirmarDescuadreYAsentar = {
                                if (procesando) return@RecepcionPanelLiquidacion
                                tecladoRecepcion?.cerrar()
                                focusManagerRecepcion.clearFocus(force = true)
                                val items = estado.construirItemsAAsentar()
                                if (items != null) {
                                    if (estado.hayDescuadrePapel) {
                                        mostrarConfirmacionDescuadre = true
                                        return@RecepcionPanelLiquidacion
                                    }
                                    estado.onErrorMostrado()
                                    onAsentarRecepcion(
                                        estado.numeroFactura.trim().uppercase(),
                                        estado.condicionPago,
                                        if (estado.condicionPago == "Crédito") estado.fechaPagoCredito() ?: "" else "",
                                        estado.fechaEmisionFinal,
                                        estado.montoPapelManual ?: 0.0,
                                        estado.montoPagadoParaAsentar,
                                        estado.metodoPagoParaAsentar,
                                        estado.pagosParaAsentar,
                                        estado.saldoAFavorParaAsentar,
                                        items,
                                        false,
                                        "",
                                        "",
                                        "",
                                        estado.items.filter { it.faltanteDescartado }.map { it.productoId }
                                    )
                                }
                            },
                            modifier = Modifier
                                .width(anchoLiquidacion)
                                .fillMaxHeight()
                        )
                    }
                }
            }

            // Píldoras rápidas de salto entre campos sobre el dock Viora
            AnimatedVisibility(
                visible = tecladoVioraVisible
            ) {
                tecladoRecepcion?.sesionActiva?.let { sesionActual ->
                    PanelTecladoRecepcionAcoplado(
                        controller = tecladoRecepcion,
                        sesionActual = sesionActual,
                        estado = estado,
                        indiceLotes = indiceLotes,
                        indexFilaEnFoco = indexFilaEnFoco,
                        simboloMoneda = simboloMoneda,
                        edicionBloqueada = edicionBloqueada,
                        onOcultar = {
                            tecladoRecepcion?.cerrar()
                            focusManagerRecepcion.clearFocus(force = true)
                        }
                    )
                }
            }
        }

        // ── CASO B: selector del código sin coincidencia ──
        // Panel superpuesto en la MISMA ventana (nunca un diálogo): la recepción
        // no se cierra por accidente y la pistola sigue capturada por la pantalla.
        AnimatedVisibility(
            visible = codigoSinCoincidencia != null,
            enter = fadeIn(animationSpec = tween(140)) + slideInVertically(animationSpec = tween(140)) { it / 8 },
            exit = fadeOut(animationSpec = tween(120)) + slideOutVertically(animationSpec = tween(120)) { it / 8 },
            modifier = Modifier.fillMaxSize()
        ) {
            codigoSinCoincidencia?.let { codigo ->
                SelectorCodigoBarrasRecepcion(
                    codigo = codigo,
                    estado = estado,
                    indiceLotes = indiceLotes,
                    productoSugeridoId = estado.items.getOrNull(indexFilaEnFoco)?.productoId,
                    onConfirmar = { productoId, loteNumero ->
                        estado.asignarCodigoBarrasConLote(productoId, loteNumero, codigo)
                        codigoSinCoincidencia = null
                        val fila = estado.items.firstOrNull { it.productoId == productoId }
                        val resumen = "Código " + codigo + " · " + (fila?.productoNombre ?: "") +
                            if (loteNumero.isNotBlank()) " · Lote " + loteNumero else ""
                        resultadoEscaneo = ResultadoEscaneoRecepcion.CodigoAsignado(
                            indexFila = estado.items.indexOfFirst { it.productoId == productoId },
                            codigo = codigo,
                            productoNombre = fila?.productoNombre.orEmpty(),
                            resumenAccion = resumen
                        )
                    },
                    onCancelar = { codigoSinCoincidencia = null }
                )
            }
        }

        // Alerta de confirmación de descuadre papel vs recibido (nunca bloquea la
        // mercadería: exige registrar la causa para poder actuar después).
        if (mostrarConfirmacionDescuadre) {
            DialogoDescuadreApple(
                textoDescuadre = estado.textoDescuadrePapel(simboloMoneda),
                causaSeleccionada = estado.causaDiferenciaPapel,
                onCausa = { estado.onCausaDiferenciaChanged(it) },
                detalle = estado.detalleDiferenciaPapel,
                onDetalle = { estado.onDetalleDiferenciaChanged(it) },
                procesando = procesando,
                onAsentar = {
                    mostrarConfirmacionDescuadre = false
                    val items = estado.construirItemsAAsentar() ?: return@DialogoDescuadreApple
                    estado.onErrorMostrado()
                    onAsentarRecepcion(
                        estado.numeroFactura.trim().uppercase(),
                        estado.condicionPago,
                        if (estado.condicionPago == "Crédito") estado.fechaPagoCredito() ?: "" else "",
                        estado.fechaEmisionFinal,
                        estado.montoPapelManual ?: 0.0,
                        estado.montoPagadoParaAsentar,
                        estado.metodoPagoParaAsentar,
                        estado.pagosParaAsentar,
                        estado.saldoAFavorParaAsentar,
                        items,
                        false,
                        estado.notasActaDescuadre(simboloMoneda),
                        estado.causaDiferenciaPapel,
                        estado.detalleDiferenciaPapel.trim(),
                        estado.items.filter { it.faltanteDescartado }.map { it.productoId }
                    )
                },
                onVolver = { mostrarConfirmacionDescuadre = false }
            )
        }

        // Alerta de descarte de cambios
        if (mostrarAvisoDescartar) {
            AlertaApple(
                titulo = "Hay datos sin guardar",
                mensaje = "Has ingresado datos en esta recepción. Si sales ahora, se perderán las cantidades y lotes digitados.",
                textoPrimario = "Descartar",
                onPrimario = {
                    mostrarAvisoDescartar = false
                    onDismiss()
                },
                icono = FeatherIcons.AlertTriangle,
                colorIcono = EstiloApple.rojo,
                textoSecundario = "Seguir editando",
                onSecundario = { mostrarAvisoDescartar = false },
                destructiva = true
            )
        }
    }
    }
}

/**
 * Panel del teclado Apple acoplado al pie de la columna izquierda durante la recepción,
 * manteniendo visible y operable en todo momento el panel de liquidación y el botón
 * «Asentar recepción» (R31 / R32).
 */
@Composable
private fun PanelTecladoRecepcionAcoplado(
    controller: VioraKeyboardController?,
    sesionActual: SesionViora,
    estado: RecepcionMercaderiaEstado,
    indiceLotes: Map<String, List<LoteExistenteVista>>,
    indexFilaEnFoco: Int,
    simboloMoneda: String,
    edicionBloqueada: Boolean,
    onOcultar: () -> Unit
) {
    val filaActiva = estado.items.getOrNull(indexFilaEnFoco.coerceAtLeast(0))
        ?: estado.items.firstOrNull { !it.esCompleta }
        ?: estado.items.firstOrNull()

    data class CampoAccesoRecepcion(
        val id: String,
        val etiquetaPill: String,
        val etiquetaTeclado: String,
        val valorActual: String,
        val modo: ModoTecladoViora,
        val placeholder: String,
        val maxLen: Int,
        val habilitar: Boolean,
        val onChange: (String) -> Unit
    )

    val camposRapidos = buildList {
        if (filaActiva != null && !filaActiva.esCompleta) {
            add(
                CampoAccesoRecepcion(
                    id = "rec_cant_${filaActiva.productoId}",
                    etiquetaPill = "Cantidad",
                    etiquetaTeclado = "Cantidad · ${filaActiva.productoNombre}",
                    valorActual = filaActiva.cantidadRecibir,
                    modo = ModoTecladoViora.NUMERICO_ENTERO,
                    placeholder = "0",
                    maxLen = 6,
                    habilitar = !edicionBloqueada,
                    onChange = { str ->
                        filaActiva.cantidadRecibir = str.filter { it.isDigit() }
                        estado.invalidarDeshacerLlenado()
                    }
                )
            )
            add(
                CampoAccesoRecepcion(
                    id = "rec_lote_${filaActiva.productoId}",
                    etiquetaPill = "Lote",
                    etiquetaTeclado = "Lote",
                    valorActual = filaActiva.loteNumero,
                    modo = ModoTecladoViora.CODIGO_DOCUMENTO,
                    placeholder = "LOT-01",
                    maxLen = 60,
                    habilitar = !edicionBloqueada,
                    onChange = { entrada ->
                        val nuevoLote = entrada.uppercase()
                            .replace("\n", "")
                            .replace("\r", "")
                            .replace("\t", "")
                        filaActiva.loteNumero = nuevoLote
                        val loteExistente = filaActiva.loteExistenteMismoProducto(indiceLotes)
                        if (loteExistente != null &&
                            loteExistente.vencimiento.isNotBlank() &&
                            filaActiva.vencimiento.isBlank()
                        ) {
                            filaActiva.vencimiento = loteExistente.vencimiento
                        }
                    }
                )
            )
            add(
                CampoAccesoRecepcion(
                    id = "rec_costo_${filaActiva.productoId}",
                    etiquetaPill = "Costo",
                    etiquetaTeclado = "Costo ($simboloMoneda)",
                    valorActual = filaActiva.costoUnitario,
                    modo = ModoTecladoViora.NUMERICO_DECIMAL,
                    placeholder = filaActiva.costoReferenciaPlaceholder,
                    maxLen = 14,
                    habilitar = !edicionBloqueada,
                    onChange = { entrada ->
                        filaActiva.costoUnitario = entrada.filter { c ->
                            c.isDigit() || c == '.' || c == ','
                        }
                        filaActiva.costoModificado = true
                    }
                )
            )
            add(
                CampoAccesoRecepcion(
                    id = "rec_bonif_${filaActiva.productoId}",
                    etiquetaPill = "Bonif.",
                    etiquetaTeclado = "Bonif.",
                    valorActual = filaActiva.bonificacionGratis,
                    modo = ModoTecladoViora.NUMERICO_ENTERO,
                    placeholder = "0",
                    maxLen = 6,
                    habilitar = !edicionBloqueada,
                    onChange = { entrada ->
                        filaActiva.bonificacionGratis = entrada.filter { it.isDigit() }
                    }
                )
            )
        }
        if (!estado.facturaContinua) {
            add(
                CampoAccesoRecepcion(
                    id = "rec_num_factura",
                    etiquetaPill = "Comprobante",
                    etiquetaTeclado = "N° de comprobante",
                    valorActual = estado.numeroFactura,
                    modo = ModoTecladoViora.CODIGO_DOCUMENTO,
                    placeholder = "F001-0000",
                    maxLen = 40,
                    habilitar = !edicionBloqueada,
                    onChange = { estado.onFacturaChanged(it) }
                )
            )
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioPanel),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 4.dp)
        ) {
            if (camposRapidos.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    camposRapidos.forEach { campo ->
                        val activo = sesionActual.idCampo == campo.id
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = if (activo) EstiloApple.acento else EstiloApple.fondoPista,
                            border = BorderStroke(
                                0.5.dp,
                                if (activo) EstiloApple.acento else EstiloApple.bordeSubbloque
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .clickable(enabled = campo.habilitar) {
                                    controller?.abrirCampo(
                                        idCampo = campo.id,
                                        etiqueta = campo.etiquetaTeclado,
                                        valorActual = campo.valorActual,
                                        modo = campo.modo,
                                        placeholder = campo.placeholder,
                                        longitudMaxima = campo.maxLen,
                                        alCambiarValor = campo.onChange
                                    )
                                }
                        ) {
                            Text(
                                text = campo.etiquetaPill,
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = if (activo) Color.White else FDColors.TextSecondary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

        }
    }
}

/**
 * Cabecera fija de la pantalla de recepción: salida segura, proveedor, orden y acciones rápidas.
 *
 * La salida se bloquea mientras la recepción se está asentando para que nadie
 * cierre la pantalla a mitad de una escritura.
 *
 * @param pedido Orden de compra que se está recibiendo.
 * @param procesando Indica si la recepción se está guardando en Firebase.
 * @param edicionBloqueada Indica si otra persona tiene tomada la orden o se está guardando.
 * @param puedeDeshacerLlenado Indica si existe un llenado rápido previo que puede revertirse.
 * @param tienePendientesSinLlenar Indica si quedan filas pendientes sin cantidad capturada.
 * @param onAgregarProductoAdicional Abre el selector para agregar un producto adicional.
 * @param onRecibirTodo Completa en un toque las cantidades pendientes de la orden.
 * @param onDeshacerCantidades Restaura las cantidades previas al llenado rápido.
 * @param onCerrar Acción de volver a compras (pide confirmación si hay datos escritos).
 */
@Composable
private fun CabeceraRecepcionMercaderia(
    pedido: PedidoCompra,
    procesando: Boolean,
    edicionBloqueada: Boolean = false,
    puedeDeshacerLlenado: Boolean = false,
    tienePendientesSinLlenar: Boolean = false,
    compacta: Boolean = false,
    tutorialId: String = "compras_recibir_con_factura",
    onAgregarProductoAdicional: () -> Unit = {},
    onRecibirTodo: () -> Unit = {},
    onDeshacerCantidades: () -> Unit = {},
    onCerrar: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = if (compacta) 6.dp else 10.dp, bottom = if (compacta) 6.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, FDColors.Border),
                modifier = Modifier
                    .size(38.dp)
                    .toqueApple(enabled = !procesando, onClick = onCerrar)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = FeatherIcons.ChevronLeft,
                        contentDescription = "Volver a compras",
                        tint = FDColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = pedido.proveedorNombre,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = CircleShape,
                        color = EstiloApple.fondoPista
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (procesando) EstiloApple.ambar else EstiloApple.acento)
                            )
                            Text(
                                text = if (procesando) "Asentando…" else "En recepción",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = FDColors.TextSecondary
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Recepción física de orden ·",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(EstiloApple.fondoPista)
                            .padding(horizontal = 6.dp, vertical = 1.5.dp)
                    ) {
                        Text(
                            text = pedido.numeroOrden.ifBlank { "SIN-ORDEN" },
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, FDColors.Border),
                    modifier = Modifier
                        .toqueApple(
                            enabled = !edicionBloqueada,
                            onClick = onAgregarProductoAdicional
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = FeatherIcons.Plus,
                            contentDescription = null,
                            tint = if (!edicionBloqueada) FDColors.TextPrimary else FDColors.TextTertiary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Agregar producto",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (!edicionBloqueada) FDColors.TextPrimary else FDColors.TextTertiary,
                            maxLines = 1
                        )
                    }
                }

                if (puedeDeshacerLlenado) {
                    BotonPastilla(
                        texto = "Deshacer todo",
                        onClick = onDeshacerCantidades,
                        icono = FeatherIcons.RotateCcw,
                        destacado = true,
                        habilitado = !edicionBloqueada
                    )
                } else if (tienePendientesSinLlenar) {
                    BotonPastilla(
                        texto = "Recibir todo",
                        onClick = onRecibirTodo,
                        icono = FeatherIcons.Check,
                        principal = true,
                        habilitado = !edicionBloqueada
                    )
                }

                BotonGuiaDirecta(tutorialId = tutorialId)
            }
        }
        SeparadorFino()
    }
}

/**
 * Pantalla de espera mientras se resuelven los lotes e historial de la orden.
 *
 * Reemplaza al antiguo diálogo de carga para que la recepción nunca aparezca
 * como una ventana flotante.
 */
@Composable
fun RecepcionMercaderiaCargando() {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {},
        color = EstiloApple.fondoAgrupado
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CargaApple(
                    size = 28.dp,
                    strokeWidth = 2.5.dp,
                    color = EstiloApple.acento
                )
                Text(
                    text = "Preparando la recepción",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = "Verificando lotes e historial del pedido",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                    color = FDColors.TextSecondary
                )
            }
        }
    }
}

/**
 * Diálogo de iOS para registrar por qué el papel no cuadra con lo recibido.
 *
 * No es una alerta de sí/no: necesita una causa obligatoria y una nota libre.
 * Por eso usa una tarjeta de iOS con las causas como filas de selección y un
 * campo de detalle; la acción principal solo se activa cuando hay una causa.
 *
 * @param textoDescuadre Explicación del descuadre ya calculada por el estado.
 * @param causaSeleccionada Causa elegida (vacía mientras no elija).
 * @param onCausa Aviso al elegir una causa.
 * @param detalle Nota libre escrita por la persona.
 * @param onDetalle Aviso con la nota nueva.
 * @param procesando true mientras se asienta la recepción.
 * @param onAsentar Confirma el asiento con la diferencia.
 * @param onVolver Cierra el diálogo para seguir revisando.
 */
@Composable
private fun DialogoDescuadreApple(
    textoDescuadre: String,
    causaSeleccionada: String,
    onCausa: (String) -> Unit,
    detalle: String,
    onDetalle: (String) -> Unit,
    procesando: Boolean,
    onAsentar: () -> Unit,
    onVolver: () -> Unit
) {
    Dialog(
        onDismissRequest = onVolver,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AplicarBloqueoTecladoVentana()
        ContenedorVentanaConTecladoViora {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (FDColors.isDark) 0.70f else 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 470.dp)
                        .padding(24.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, FDColors.Border),
                    shadowElevation = 16.dp
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(EstiloApple.ambar.copy(alpha = 0.12f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = FeatherIcons.AlertTriangle,
                                contentDescription = null,
                                tint = EstiloApple.ambar,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = "El papel no cuadra con lo recibido",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextPrimary
                        )
                    }
                    Text(
                        text = textoDescuadre +
                            "\n\nSi asientas así, el stock entrará por las filas y la deuda quedará por el monto del papel. Esta diferencia quedará escrita en el acta.",
                        style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                    Text(
                        text = "¿Por qué no cuadra?",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextSecondary
                    )
                    listOf(
                        CausaDiferenciaPapel.COSTO_MAL_CAPTURADO to "Costo mal capturado — el stock está bien, el precio está mal",
                        CausaDiferenciaPapel.PROVEEDOR_ENTREGO_DE_MAS to "Proveedor entregó de más — el papel está bien"
                    ).forEach { (valor, titulo) ->
                        val sel = causaSeleccionada == valor
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (sel) {
                                        EstiloApple.acento.copy(alpha = 0.10f)
                                    } else {
                                        EstiloApple.fondoCampo
                                    }
                                )
                                .toqueApple(
                                    enabled = !procesando,
                                    onClick = { onCausa(valor) }
                                )
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (sel) EstiloApple.acento else Color.Transparent
                                    )
                                    .border(
                                        1.5.dp,
                                        if (sel) EstiloApple.acento else FDColors.TextTertiary,
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (sel) {
                                    Icon(
                                        imageVector = FeatherIcons.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            Text(
                                text = titulo,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = if (sel) FontWeight.Medium else FontWeight.Normal
                                ),
                                color = FDColors.TextPrimary
                            )
                        }
                    }
                    if (causaSeleccionada.isBlank()) {
                        Text(
                            text = "Elige una causa para asentar: sin causa no se puede guardar la diferencia.",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = EstiloApple.rojo
                        )
                    }
                    CampoEtiquetaApple(
                        valor = detalle,
                        onValorCambio = onDetalle,
                        etiqueta = "Detalle (opcional)",
                        placeholder = "Ej. la factura trae 3 cajas más",
                        habilitado = !procesando
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BotonPastilla(
                            texto = "Volver a revisar",
                            onClick = onVolver,
                            habilitado = !procesando,
                            modifier = Modifier.weight(1f)
                        )
                        BotonPastilla(
                            texto = "Asentar igual",
                            onClick = onAsentar,
                            principal = true,
                            habilitado = !procesando && causaSeleccionada.isNotBlank(),
                            cargando = procesando,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    }
                }
            }
        }
    }
}
