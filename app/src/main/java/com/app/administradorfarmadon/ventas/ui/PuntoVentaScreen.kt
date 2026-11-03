package com.app.administradorfarmadon.ventas.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.disenotemaapp.ui.FarmadonAppTheme
import java.util.Locale
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.cierrecaja.ui.SubmoduloCierreCaja
import com.app.administradorfarmadon.ventas.compartido.logica.PosNavState
import com.app.administradorfarmadon.ventas.compartido.logica.esTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.ui.POSSideSheet
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.devoluciones.ui.SubmoduloDevoluciones
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaViewModel
import com.app.administradorfarmadon.ventas.nuevaventa.ui.SubmoduloNuevaVenta
import com.app.administradorfarmadon.ventas.ventasdia.ui.SubmoduloVentasDia

/**
 * PANTALLA PRINCIPAL DE VENTAS / POS (R1/R3/R8).
 * Administra los submódulos: Nueva Venta, Ventas del Día, Cierre de Caja y Devoluciones.
 * Incluye navegación fluida con pestañas animadas, atajos de teclado F1-F4 e indicadores de turno en vivo.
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

    // El carrito y estado del POS vive a nivel de pantalla general para sobrevivir a cambios de pestaña
    val nuevaVentaViewModel: NuevaVentaViewModel = viewModel()
    val uiStateVenta by nuevaVentaViewModel.uiState.collectAsState()

    val pestanaEfectiva = remember(pestanaInicial) {
        PosNavState.resolverPestana(pestanaInicial)
    }

    var submoduloActivo by rememberSaveable { mutableStateOf(pestanaEfectiva) }
    var ventaParaDevolver by remember { mutableStateOf<Venta?>(null) }
    var ventaParaVer by remember { mutableStateOf<Venta?>(null) }
    var mostrarConfirmacionSalida by remember { mutableStateOf(false) }
    var mostrarAvisoCobroEnVuelo by remember { mutableStateOf(false) }
    var islaExpandida by remember { mutableStateOf(false) }

    // Buffer para captura global de escáner físico de código de barras
    var barcodeBuffer by remember { mutableStateOf("") }
    var lastScanKeyTimeMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(pestanaInicial) {
        if (!pestanaInicial.isNullOrBlank()) {
            submoduloActivo = pestanaInicial
            PosNavState.pestanaActiva = pestanaInicial
        }
    }

    LaunchedEffect(submoduloActivo) {
        PosNavState.pestanaActiva = submoduloActivo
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
        if (PosNavState.tecladoTactilVisible) {
            PosNavState.tecladoTactilVisible = false
            return@BackHandler
        }
        if (uiStateVenta.procesandoCobro) {
            mostrarAvisoCobroEnVuelo = true
        } else {
            intentarSalir()
        }
    }

        Box(
            modifier = Modifier.fillMaxSize()
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown) {
                        when (keyEvent.key) {
                            Key.F1, Key.F2, Key.F3, Key.F4 -> {
                                if (uiStateVenta.procesandoCobro) {
                                    mostrarAvisoCobroEnVuelo = true
                                    true
                                } else {
                                    submoduloActivo = when (keyEvent.key) {
                                        Key.F1 -> "NUEVA VENTA"
                                        Key.F2 -> "VENTAS DEL DÍA"
                                        Key.F3 -> "CIERRE DE CAJA"
                                        else -> "DEVOLUCIONES"
                                    }
                                    true
                                }
                            }
                            Key.Enter, Key.NumPadEnter -> {
                                if (submoduloActivo == "NUEVA VENTA" && barcodeBuffer.trim().length >= 3) {
                                    val codigo = barcodeBuffer.trim()
                                    barcodeBuffer = ""
                                    nuevaVentaViewModel.escanearCodigoBarras(codigo)
                                    true
                                } else {
                                    barcodeBuffer = ""
                                    false
                                }
                            }
                            else -> {
                                if (submoduloActivo == "NUEVA VENTA") {
                                    val char = keyEvent.nativeKeyEvent.unicodeChar
                                    if (char != 0) {
                                        val now = System.currentTimeMillis()
                                        // Las pistolas de código de barras emiten ráfagas ultrarrápidas (< 80ms)
                                        if (now - lastScanKeyTimeMs > 80L) {
                                            barcodeBuffer = ""
                                        }
                                        lastScanKeyTimeMs = now
                                        val c = char.toChar()
                                        if (!c.isISOControl() && (c.isLetterOrDigit() || c == '-' || c == '_')) {
                                            barcodeBuffer += c
                                        }
                                    }
                                }
                                false
                            }
                        }
                    } else false
                },
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
        // Espacio libre superior para que la Dynamic Island flote sin tapar el contenido de la pantalla.
        // Se reduce con resorte suave cuando el teclado de búsqueda está visible para ganar espacio útil vertical.
        val espaciadorSuperior by animateDpAsState(
            targetValue = if (PosNavState.tecladoTactilVisible) 2.dp else 44.dp,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
            label = "espaciadorSuperiorPos"
        )
        Spacer(modifier = Modifier.height(espaciadorSuperior))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AnimatedContent(
                targetState = submoduloActivo,
                transitionSpec = {
                    fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
                },
                label = "transicion_submodulos_pos"
            ) { pestana ->
                when (pestana) {
                    "NUEVA VENTA" -> SubmoduloNuevaVenta(
                        simboloMoneda = simboloMoneda,
                        viewModel = nuevaVentaViewModel,
                        onNavigate = { ruta ->
                            if (ruta == "caja" || ruta == "CIERRE DE CAJA") {
                                submoduloActivo = "CIERRE DE CAJA"
                            } else {
                                onNavigate(ruta)
                            }
                        },
                        onVerVenta = { venta ->
                            ventaParaVer = venta
                            submoduloActivo = "VENTAS DEL DÍA"
                        }
                    )
                    "VENTAS DEL DÍA" -> SubmoduloVentasDia(
                        simboloMoneda = simboloMoneda,
                        ventaInicial = ventaParaVer,
                        onVentaConsumida = { ventaParaVer = null },
                        onDevolver = { v ->
                            ventaParaDevolver = v
                            submoduloActivo = "DEVOLUCIONES"
                        },
                        onBuscarEnDevoluciones = {
                            ventaParaDevolver = null
                            submoduloActivo = "DEVOLUCIONES"
                        },
                        onAbrirCaja = { submoduloActivo = "CIERRE DE CAJA" }
                    )
                    "CIERRE DE CAJA" -> SubmoduloCierreCaja(simboloMoneda)
                    "DEVOLUCIONES" -> SubmoduloDevoluciones(
                        simboloMoneda = simboloMoneda,
                        ventaInicial = ventaParaDevolver,
                        onVentaConsumida = { ventaParaDevolver = null },
                        onAbrirCaja = { submoduloActivo = "CIERRE DE CAJA" }
                    )
                }
            }
        }
    }

    // ── OVERLAY DISMISS FLUIDO APPLE: AL TOCAR CUALQUIER LADO FUERA SE CIERRA Y SE QUEDA EN EL SUBMÓDULO ACTUAL ──
    if (islaExpandida) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    islaExpandida = false
                }
        )
    }

    // ── DYNAMIC ISLAND REAL APPLE (FLOTA EN EL CENTRO SUPERIOR) ──
    // Se oculta fluidamente hacia arriba cuando el teclado táctil está activo para despejar la vista
    AnimatedVisibility(
        visible = !PosNavState.tecladoTactilVisible,
        enter = fadeIn(animationSpec = tween(180)) + slideInVertically(animationSpec = tween(220)) { -it },
        exit = fadeOut(animationSpec = tween(140)) + slideOutVertically(animationSpec = tween(180)) { -it },
        modifier = Modifier.align(Alignment.TopCenter)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            CapsulaNavegacionPosApple(
                expandida = islaExpandida,
                onToggleExpandida = { islaExpandida = it },
                submoduloActivo = submoduloActivo,
                totalItemsCarrito = uiStateVenta.totalItems,
                procesandoCobro = uiStateVenta.procesandoCobro,
                onSeleccionarPestana = { nuevaPestana ->
                    submoduloActivo = nuevaPestana
                },
                onBloqueadoPorCobro = {
                    mostrarAvisoCobroEnVuelo = true
                }
            )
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

/**
 * Pestaña descriptiva para la navegación en el POS estilo Apple Floating Island.
 */
private data class PestanaPos(
    val key: String,
    val titulo: String,
    val emoji: String,
    val contador: Int = 0
)

/**
 * CÁPSULA DYNAMIC ISLAND REAL APPLE (R18, R22).
 *
 * Morfología orgánica idéntica a iOS / iPadOS:
 * - Fondo negro puro (#000000) con borde translúcido sutil.
 * - Estado compacto: Píldora curva perfecta (220dp ancho, 38dp alto) que no estorba.
 * - Expansión elástica: La misma píldora crece en ancho y alto con física de resorte (Spring)
 *   revelando los 4 destinos en cápsulas de vidrio sin botón ✕.
 * - Cierre orgánico: Al tocar fuera de la isla, se repliega de inmediato permaneciendo en la vista actual.
 */
@Composable
private fun CapsulaNavegacionPosApple(
    expandida: Boolean,
    onToggleExpandida: (Boolean) -> Unit,
    submoduloActivo: String,
    totalItemsCarrito: Int,
    procesandoCobro: Boolean,
    onSeleccionarPestana: (String) -> Unit,
    onBloqueadoPorCobro: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pestanas = remember(totalItemsCarrito) {
        listOf(
            PestanaPos("NUEVA VENTA", "Nueva Venta", "🛍️", totalItemsCarrito),
            PestanaPos("VENTAS DEL DÍA", "Ventas del Día", "📊"),
            PestanaPos("CIERRE DE CAJA", "Arqueo y Cierre", "💼"),
            PestanaPos("DEVOLUCIONES", "Devoluciones", "🔄")
        )
    }

    val pestanaActual = pestanas.firstOrNull { it.key == submoduloActivo } ?: pestanas.first()

    // Animaciones de morfología de resorte Apple
    val anchoAnimado by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (expandida) 610.dp else 220.dp,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.76f, stiffness = 420f),
        label = "ancho_dynamic_island"
    )
    val altoAnimado by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (expandida) 56.dp else 38.dp,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.76f, stiffness = 420f),
        label = "alto_dynamic_island"
    )
    val radioBordeAnimado by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (expandida) 28.dp else 19.dp,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.76f, stiffness = 420f),
        label = "radio_dynamic_island"
    )

    Surface(
        onClick = {
            if (!expandida) onToggleExpandida(true)
        },
        shape = RoundedCornerShape(radioBordeAnimado),
        color = Color.Black,
        border = BorderStroke(1.dp, Color(0x33FFFFFF)),
        shadowElevation = 10.dp,
        modifier = modifier
            .width(anchoAnimado)
            .height(altoAnimado)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = expandida,
                transitionSpec = {
                    fadeIn(animationSpec = tween(150, delayMillis = 60)) togetherWith
                        fadeOut(animationSpec = tween(100))
                },
                label = "contenido_dynamic_island"
            ) { estaExpandida ->
                if (estaExpandida) {
                    // ── CONTENIDO EXPANDIDO DENTRO DEL ISLAND (4 BOTONES A ANCHO COMPLETO SIN BOTÓN X) ──
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pestanas.forEach { pestana ->
                            val esActiva = submoduloActivo == pestana.key

                            Surface(
                                onClick = {
                                    onToggleExpandida(false)
                                    if (procesandoCobro) {
                                        onBloqueadoPorCobro()
                                    } else {
                                        onSeleccionarPestana(pestana.key)
                                    }
                                },
                                shape = RoundedCornerShape(20.dp),
                                color = if (esActiva) Color(0xFF2563EB) else Color(0x14FFFFFF),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = pestana.emoji, fontSize = 14.sp)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = pestana.titulo,
                                        fontFamily = com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium,
                                        fontSize = 12.sp,
                                        fontWeight = if (esActiva) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (esActiva) Color.White else Color(0xFFCCCCCC)
                                    )

                                    if (pestana.contador > 0) {
                                        Spacer(Modifier.width(4.dp))
                                        Surface(
                                            color = Color(0xFFEF4444),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = "${pestana.contador}",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // ── CONTENIDO COMPACTO DEL DYNAMIC ISLAND ──
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = pestanaActual.emoji,
                                fontSize = 14.sp
                            )
                            Text(
                                text = pestanaActual.titulo,
                                fontFamily = com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (pestanaActual.contador > 0) {
                                Surface(
                                    color = Color(0xFF2563EB),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "${pestanaActual.contador}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                                    )
                                }
                            }
                            // Indicador dinámico sutil Apple (punto brillante cian)
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF38BDF8))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "POS Pantalla Principal Rediseñada", showBackground = true, widthDp = 1024, heightDp = 600)
@Composable
fun PreviewPuntoVentaScreen() {
    FarmadonAppTheme {
        PuntoVentaScreen()
    }
}

