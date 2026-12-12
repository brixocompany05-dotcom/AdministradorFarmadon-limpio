package com.app.administradorfarmadon.ventas.ui

import androidx.compose.ui.res.painterResource
import com.app.administradorfarmadon.R
import compose.icons.FeatherIcons
import compose.icons.feathericons.CreditCard
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.input.key.*
import android.os.SystemClock
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import com.app.administradorfarmadon.compartido.escaneo.ObservadorEscanerHid
import com.app.administradorfarmadon.compartido.escaneo.ReglasEscanerHid
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.despejarTecladoViora
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.disenotemaapp.ui.FarmadonAppTheme
import java.util.Locale
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.ventas.cierrecaja.ui.SubmoduloCierreCaja
import com.app.administradorfarmadon.ventas.cierrecaja.ui.SubmoduloHistorialCaja
import com.app.administradorfarmadon.ventas.compartido.logica.PosNavState
import com.app.administradorfarmadon.ventas.compartido.logica.esTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.ui.POSSideSheet
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaViewModel
import com.app.administradorfarmadon.ventas.nuevaventa.ui.SubmoduloNuevaVenta
import com.app.administradorfarmadon.ventas.ventasdia.ui.SubmoduloVentasDia

/**
 * PANTALLA PRINCIPAL DE VENTAS / POS (R1/R3/R8).
 * Administra los submódulos: Nueva Venta, Ventas del Día, Cierre de Caja y Devoluciones.
 * Las devoluciones NO son destino de la isla: cada comprobante tiene su hoja propia.
 * Incluye navegación fluida con pestañas animadas, atajos de teclado F1-F3 e indicadores de turno en vivo.
 *
 * Zoom gobernado canónicamente por la clase Padre [PadreDisenoFarmadon] al 95%.
 */
@Composable
fun PuntoVentaScreen(
    pestanaInicial: String? = null,
    onVolver: () -> Unit = {},
    onNavigate: (String) -> Unit = {}
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        UxPrefs.init(context)
    }

    val simboloMoneda = SessionManager.monedaSimbolo.ifBlank { "S/" }
    // El cajero cobra y cierra su turno; devoluciones y anulaciones son
    // operaciones de dinero reservadas a supervisor, administrador o dueño.
    val puedeOperarDinero = PuertaDueno.puedeOperarDinero(SessionManager.rol)

    // El carrito y estado del POS vive a nivel de sesión/actividad para abrir al instante sin recargar al cambiar de módulo
    val owner = LocalContext.current as? androidx.lifecycle.ViewModelStoreOwner
    val nuevaVentaViewModel: NuevaVentaViewModel =
        if (owner != null) viewModel(viewModelStoreOwner = owner) else viewModel()
    val uiStateVenta by nuevaVentaViewModel.uiState.collectAsState()

    val pestanaEfectiva = remember(pestanaInicial) {
        PosNavState.resolverPestana(pestanaInicial)
    }

    var submoduloActivo by rememberSaveable {
        mutableStateOf(pestanaEfectiva)
    }
    var ventaParaVer by remember { mutableStateOf<Venta?>(null) }
    var mostrarConfirmacionSalida by remember { mutableStateOf(false) }
    var mostrarAvisoCobroEnVuelo by remember { mutableStateOf(false) }

    // Captura global de escáner físico de código de barras.
    // Observa la ráfaga a NIVEL DE PANTALLA: el código se arma sin que el
    // buscador tenga el foco y el terminador se consume aquí, antes de que
    // llegue al botón de volver o a la acción del campo (R26/R27).
    val observadorEscaner = remember {
        ObservadorEscanerHid(esCodigoAceptado = ReglasEscanerHid::pareceCodigoDeBarras)
    }

    LaunchedEffect(pestanaInicial) {
        if (!pestanaInicial.isNullOrBlank()) {
            submoduloActivo = pestanaInicial
            PosNavState.pestanaActiva = pestanaInicial
        }
    }

    val tecladoPos = LocalVioraKeyboardController.current
    val tecladoEnPantallaHabilitado by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
    val tecladoVioraVisibleEnPos = tecladoPos?.visible == true && tecladoEnPantallaHabilitado
    val focusManagerPos = LocalFocusManager.current

    LaunchedEffect(tecladoEnPantallaHabilitado) {
        if (!tecladoEnPantallaHabilitado) {
            tecladoPos?.cerrar()
            PosNavState.tecladoTactilVisible = false
        }
    }

    LaunchedEffect(tecladoVioraVisibleEnPos) {
        PosNavState.tecladoTactilVisible = tecladoVioraVisibleEnPos
    }

    LaunchedEffect(submoduloActivo) {
        PosNavState.pestanaActiva = submoduloActivo
        tecladoPos?.cerrar()
        PosNavState.tecladoTactilVisible = false
    }

    val hayItemsEnCarrito = uiStateVenta.carrito.isNotEmpty()
    val debeConfirmarSalida = hayItemsEnCarrito

    val intentarSalir: () -> Unit = {
        if (debeConfirmarSalida) {
            mostrarConfirmacionSalida = true
        } else {
            onVolver()
        }
    }

    BackHandler(enabled = true) {
        if (tecladoVioraVisibleEnPos || (PosNavState.tecladoTactilVisible && tecladoEnPantallaHabilitado)) {
            tecladoPos?.cerrar()
            PosNavState.tecladoTactilVisible = false
            focusManagerPos.clearFocus(force = true)
            return@BackHandler
        }
        if (uiStateVenta.procesandoCobro) {
            mostrarAvisoCobroEnVuelo = true
        } else {
            intentarSalir()
        }
    }

        CompositionLocalProvider(LocalVioraKeyboardController provides tecladoPos) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(EstiloApple.fondoAgrupado)
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .despejarTecladoViora()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val ahora = SystemClock.uptimeMillis()
                    val esSufijoPistola = observadorEscaner.esSufijoResidual(ahora)
                    when (keyEvent.key) {
                        Key.Enter, Key.NumPadEnter -> {
                            // Sufijo residual que deja la pistola tras el código:
                            // se consume sin efecto para no disparar nada más.
                            if (esSufijoPistola) return@onPreviewKeyEvent true
                            val codigo = observadorEscaner.terminador(ahora)
                            if (codigo != null && submoduloActivo == "NUEVA VENTA") {
                                nuevaVentaViewModel.escanearCodigoBarras(codigo)
                                true
                            } else {
                                false
                            }
                        }
                        Key.Tab -> {
                            val codigo = observadorEscaner.terminadorTab(ahora)
                            if (codigo != null && submoduloActivo == "NUEVA VENTA") {
                                nuevaVentaViewModel.escanearCodigoBarras(codigo)
                                true
                            } else {
                                false
                            }
                        }
                        Key.Escape -> {
                            if (esSufijoPistola) return@onPreviewKeyEvent true
                            if (observadorEscaner.hayRafagaConfirmada) {
                                observadorEscaner.reiniciar()
                                true
                            } else {
                                false
                            }
                        }
                        else -> {
                            // Los caracteres imprimibles NO se consumen aquí: los
                            // consume el campo enfocado (si lo hay) para que la
                            // escritura manual siga normal. El observador solo
                            // aprende el ritmo para saber si es una ráfaga.
                            val unicode = keyEvent.nativeKeyEvent.unicodeChar
                            if (unicode != 0) {
                                val c = unicode.toChar()
                                if (ReglasEscanerHid.esCaracterDeCodigo(c)) {
                                    observadorEscaner.caracter(c, ahora)
                                }
                            }
                            false
                        }
                    }
                },
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
        val tecladoPosActivo = PosNavState.tecladoTactilVisible && tecladoEnPantallaHabilitado

        // Barra superior moderna integrada (sin tarjetas flotantes ni chips de Android)
        if (!tecladoPosActivo) {
            BarraNavegacionPosModerna(
                submoduloActivo = submoduloActivo,
                totalItemsCarrito = uiStateVenta.totalItems,
                totalVenta = uiStateVenta.total,
                simboloMoneda = simboloMoneda,
                procesandoCobro = uiStateVenta.procesandoCobro,
                fiadoActivo = uiStateVenta.posConfig.fiado.activo,
                onAbrirCuentasPorCobrar = { onNavigate("cuentas_por_cobrar") },
                onSeleccionarPestana = { nuevaPestana ->
                    submoduloActivo = nuevaPestana
                },
                onBloqueadoPorCobro = {
                    mostrarAvisoCobroEnVuelo = true
                }
            )
        }

        // Pestañas pre-calentadas en memoria: 0 ms de retraso y cero reconstrucciones al alternar
        val visitados = remember {
            mutableStateMapOf(
                "NUEVA VENTA" to true,
                "VENTAS DEL DÍA" to true,
                "CIERRE DE CAJA" to true,
                "HISTORIAL CAJA" to true
            )
        }

        // Al volver a Vender, la frescura de stock/precios se reintenta si
        // su escucha había caído (si está sana, no hace nada).
        LaunchedEffect(submoduloActivo) {
            if (submoduloActivo == "NUEVA VENTA") {
                nuevaVentaViewModel.reintentarFrescura()
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (visitados["NUEVA VENTA"] == true) {
                val activo = submoduloActivo == "NUEVA VENTA"
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(if (activo) 1f else 0f)
                        .graphicsLayer { alpha = if (activo) 1f else 0f }
                        .background(EstiloApple.fondoAgrupado)
                ) {
                    SubmoduloNuevaVenta(
                        simboloMoneda = simboloMoneda,
                        viewModel = nuevaVentaViewModel,
                        onNavigate = { ruta ->
                            if (ruta == "caja" || ruta == "CIERRE DE CAJA") {
                                submoduloActivo = "CIERRE DE CAJA"
                            } else if (ruta == "VENTAS DEL DÍA") {
                                submoduloActivo = "VENTAS DEL DÍA"
                            } else {
                                onNavigate(ruta)
                            }
                        }
                    )
                }
            }
            if (visitados["VENTAS DEL DÍA"] == true) {
                val activo = submoduloActivo == "VENTAS DEL DÍA"
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(if (activo) 1f else 0f)
                        .graphicsLayer { alpha = if (activo) 1f else 0f }
                        .background(EstiloApple.fondoAgrupado)
                ) {
                    SubmoduloVentasDia(
                        simboloMoneda = simboloMoneda,
                        ventaInicial = ventaParaVer,
                        onVentaConsumida = { ventaParaVer = null },
                        onBuscarEnDevoluciones = {},
                        onDevolverEnDevoluciones = { _ -> },
                        onAbrirCaja = { submoduloActivo = "CIERRE DE CAJA" },
                        esVisible = activo
                    )
                }
            }
            if (visitados["CIERRE DE CAJA"] == true) {
                val activo = submoduloActivo == "CIERRE DE CAJA"
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(if (activo) 1f else 0f)
                        .graphicsLayer { alpha = if (activo) 1f else 0f }
                        .background(EstiloApple.fondoAgrupado)
                ) {
                    SubmoduloCierreCaja(simboloMoneda = simboloMoneda, esVisible = activo)
                }
            }
            if (visitados["HISTORIAL CAJA"] == true) {
                val activo = submoduloActivo == "HISTORIAL CAJA"
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(if (activo) 1f else 0f)
                        .graphicsLayer { alpha = if (activo) 1f else 0f }
                        .background(EstiloApple.fondoAgrupado)
                ) {
                    SubmoduloHistorialCaja(simboloMoneda = simboloMoneda, esVisible = activo)
                }
            }
        }
    }

    // ── DIÁLOGO DE CONFIRMACIÓN DE SALIDA UNIFICADO ──
    LaunchedEffect(uiStateVenta.procesandoCobro) {
        if (!uiStateVenta.procesandoCobro) mostrarAvisoCobroEnVuelo = false
    }
    POSSideSheet(
        visible = mostrarAvisoCobroEnVuelo || mostrarConfirmacionSalida,
        onClose = {
            if (mostrarAvisoCobroEnVuelo) mostrarAvisoCobroEnVuelo = false
            if (mostrarConfirmacionSalida) mostrarConfirmacionSalida = false
        },
        cerrable = true,
        titulo = if (mostrarAvisoCobroEnVuelo) "Terminando el cobro…" else "¿Salir del Punto de Venta?",
        contenido = {
            if (mostrarAvisoCobroEnVuelo) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        "La venta se está registrando en este momento. Espera a que termine: si sales ahora no sabrás si se cobró o no.",
                        style = FDType.Body,
                        color = FDColors.TextSecondary
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        "Tienes ${uiStateVenta.carrito.size} producto(s) agregados en el carrito de venta. Si sales ahora, los ítems agregados se descartarán.",
                        style = FDType.Body,
                        color = FDColors.TextSecondary
                    )
                }
            }
        },
        acciones = {
            if (mostrarAvisoCobroEnVuelo) {
                Button(
                    onClick = { mostrarAvisoCobroEnVuelo = false },
                    shape = FDShapes.Small,
                    colors = ButtonDefaults.buttonColors(containerColor = FDColors.Primary)
                ) {
                    Text("Entendido", style = FDType.Label.copy(fontWeight = FontWeight.Bold))
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { mostrarConfirmacionSalida = false },
                        modifier = Modifier.weight(1f).height(42.dp),
                        shape = FDShapes.Small
                    ) {
                        Text("Quedarse", color = FDColors.TextPrimary, style = FDType.Label.copy(fontWeight = FontWeight.Bold))
                    }
                    Button(
                        onClick = {
                            mostrarConfirmacionSalida = false
                            nuevaVentaViewModel.vaciarCarrito()
                            onVolver()
                        },
                        modifier = Modifier.weight(1.3f).height(42.dp),
                        shape = FDShapes.Small,
                        colors = ButtonDefaults.buttonColors(containerColor = FDColors.Error)
                    ) {
                        Text("Salir y descartar", style = FDType.Label.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
        }
    )

    }
    }
}

/**
 * Pestaña descriptiva para la navegación en el POS estilo Apple Floating Island.
 */
private data class PestanaPos(
    val key: String,
    val titulo: String,
    val tituloCorto: String,
    val iconoResId: Int,
    val atajo: String,
    val contador: Int = 0
)

/**
 * Isla flotante del POS estilo Dynamic Island de iOS/iPadOS.
 *
 * Dos estados vivos sobre la misma píldora (vidrio en claro, negra en
 * oscuro, sin velar el fondo): compacta estrecha y fija (destino actual +
 * estado con palabra, o actividad de cobro con total) y expandida (los 3
 * destinos en glifos de trazo fino + atajo F), con resorte Apple (Medium,
 * sin rebote). Se cierra tocando la isla o tocando fuera.
 * Las devoluciones NO son un destino: cada comprobante tiene su hoja propia.
 *
 * @param expandida muestra los 3 destinos; el toque en la isla alterna.
 * @param totalVenta total vivo para la actividad de cobro.
 * @param simboloMoneda símbolo del contrato del negocio (F3).
 */
@Composable
private fun BarraNavegacionPosModerna(
    submoduloActivo: String,
    totalItemsCarrito: Int,
    totalVenta: Double,
    simboloMoneda: String,
    procesandoCobro: Boolean,
    fiadoActivo: Boolean,
    onAbrirCuentasPorCobrar: () -> Unit,
    onSeleccionarPestana: (String) -> Unit,
    onBloqueadoPorCobro: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pestanas = remember(totalItemsCarrito) {
        listOf(
            PestanaPos("NUEVA VENTA", "Nueva Venta", "Vender", R.drawable.ic_pos_vender, "", totalItemsCarrito),
            PestanaPos("VENTAS DEL DÍA", "Ventas del Día", "Ventas", R.drawable.ic_pos_ventas, ""),
            PestanaPos("CIERRE DE CAJA", "Arqueo y Cierre", "Caja", R.drawable.ic_pos_caja, ""),
            PestanaPos("HISTORIAL CAJA", "Historial de Cierres", "Historial", R.drawable.ic_pos_historial, "")
        )
    }

    val esOscuro = FDColors.isDark
    val textoActivo = if (esOscuro) androidx.compose.ui.graphics.Color(0xFFF8FAFC) else androidx.compose.ui.graphics.Color(0xFF1D1D1F)
    val textoInactivo = if (esOscuro) androidx.compose.ui.graphics.Color(0xFF8E8E93) else androidx.compose.ui.graphics.Color(0xFF6E6E73)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            contentAlignment = Alignment.Center
        ) {
            if (procesandoCobro) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Payments,
                        contentDescription = null,
                        tint = EstiloApple.ambar,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Cobrando $simboloMoneda ${String.format(Locale.US, "%.2f", totalVenta)}…",
                        style = FDType.Label.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = textoActivo),
                        maxLines = 1
                    )
                }
            } else {
                BoxWithConstraints(
                    modifier = Modifier
                        .width(460.dp)
                        .fillMaxHeight()
                        .background(
                            EstiloApple.fondoPista,
                            androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
                        )
                        .padding(3.dp)
                ) {

                    Row(modifier = Modifier.fillMaxSize()) {
                        pestanas.forEach { pestana ->
                            val esActiva = submoduloActivo == pestana.key
                            val colorContenido = if (esActiva) textoActivo else textoInactivo

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(
                                        if (esActiva) EstiloApple.fondoTarjeta else androidx.compose.ui.graphics.Color.Transparent,
                                        androidx.compose.foundation.shape.RoundedCornerShape(11.dp)
                                    )
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        if (procesandoCobro) {
                                            onBloqueadoPorCobro()
                                        } else {
                                            onSeleccionarPestana(pestana.key)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(id = pestana.iconoResId),
                                        contentDescription = pestana.titulo,
                                        tint = colorContenido,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = pestana.tituloCorto,
                                        style = FDType.Label.copy(
                                            fontSize = 13.sp,
                                            fontWeight = if (esActiva) FontWeight.Bold else FontWeight.Medium,
                                            color = if (esActiva) textoActivo else textoInactivo
                                        ),
                                        maxLines = 1
                                    )
                                    if (pestana.contador > 0) {
                                        Box(
                                            modifier = Modifier
                                                .background(EstiloApple.grafito, androidx.compose.foundation.shape.CircleShape)
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = "${pestana.contador}",
                                                style = FDType.Numeric.copy(
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = androidx.compose.ui.graphics.Color.White
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (fiadoActivo) {
                    Surface(
                        onClick = onAbrirCuentasPorCobrar,
                        shape = RoundedCornerShape(12.dp),
                        color = EstiloApple.fondoTarjeta,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 20.dp)
                            .height(38.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = FeatherIcons.CreditCard,
                                contentDescription = "Cuentas por cobrar",
                                tint = EstiloApple.textoSecundario,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Por cobrar",
                                style = FDType.Label.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textoActivo
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Insignia de conteo de la isla: acento de iOS, números tabulares.
 *
 * @param contador ítems del carrito del destino.
 */
@Composable
private fun InsigniaContadorIsla(contador: Int) {
    Surface(
        color = EstiloApple.acento,
        shape = RoundedCornerShape(9.dp)
    ) {
        Text(
            text = "$contador",
            style = FDType.Numeric.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                fontFeatureSettings = "tnum",
                color = EstiloApple.textoSobreAcentoIsla
            ),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Preview(name = "POS Pantalla Principal Rediseñada", showBackground = true, widthDp = 1024, heightDp = 600)
@Composable
fun PreviewPuntoVentaScreen() {
    FarmadonAppTheme {
        PuntoVentaScreen()
    }
}

