package com.app.administradorfarmadon.ventas.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.cierrecaja.ui.SubmoduloCierreCaja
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
 * Ajuste fijo del módulo: la letra del POS se ve 15% más pequeña (EscalaLetraPOS)
 * y el espacio se compacta apenas 6% (CompactacionPOS) para no comerse el área
 * del dedo en botones y controles de toque.
 */
private const val EscalaLetraPOS = 0.85f
private const val CompactacionPOS = 0.94f

@Composable
fun PuntoVentaScreen(
    pestanaInicial: String = "NUEVA VENTA",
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

    var submoduloActivo by remember { mutableStateOf(pestanaInicial) }
    var ventaParaDevolver by remember { mutableStateOf<Venta?>(null) }
    var ventaParaVer by remember { mutableStateOf<Venta?>(null) }
    var mostrarConfirmacionSalida by remember { mutableStateOf(false) }
    var mostrarAvisoCobroEnVuelo by remember { mutableStateOf(false) }

    LaunchedEffect(pestanaInicial) {
        submoduloActivo = pestanaInicial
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
        if (uiStateVenta.procesandoCobro) {
            mostrarAvisoCobroEnVuelo = true
        } else {
            intentarSalir()
        }
    }

    // Zoom del POS: letra 15% menor; el espacio apenas se compacta para proteger el toque.
    val densidadBase = LocalDensity.current
    val densidadPOS = remember(densidadBase) {
        Density(
            density = densidadBase.density * CompactacionPOS,
            fontScale = densidadBase.fontScale * (EscalaLetraPOS / CompactacionPOS)
        )
    }

    CompositionLocalProvider(LocalDensity provides densidadPOS) {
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
                            else -> false
                        }
                    } else false
                },
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
        // ── PESTAÑAS OPERATIVAS POS (SIN CONTENEDOR TIPO CARD, SIN SEDE PRINCIPAL) ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val opciones = listOf(
                Pair("NUEVA VENTA", Icons.Default.AddShoppingCart),
                Pair("VENTAS DEL DÍA", Icons.Default.History),
                Pair("CIERRE DE CAJA", Icons.Default.AccountBalanceWallet),
                Pair("DEVOLUCIONES", Icons.AutoMirrored.Filled.AssignmentReturn)
            )

            opciones.forEach { (titulo, icono) ->
                val isSel = submoduloActivo == titulo

                // Pestaña sobria con línea inferior: sin pastilla, sin borde (aspecto empresa, no teléfono).
                // La línea se dibuja al ancho del contenido (drawBehind): jamás empuja a las demás pestañas.
                Column(
                    modifier = Modifier.clickable {
                        if (uiStateVenta.procesandoCobro) {
                            mostrarAvisoCobroEnVuelo = true
                        } else {
                            submoduloActivo = titulo
                        }
                    }.padding(horizontal = 14.dp, vertical = 8.dp)
                        .drawBehind {
                            val linea = 2.dp.toPx()
                            drawLine(
                                color = if (isSel) FDColors.Primary else Color.Transparent,
                                start = Offset(0f, size.height + 6.dp.toPx()),
                                end = Offset(size.width, size.height + 6.dp.toPx()),
                                strokeWidth = linea
                            )
                        },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = icono,
                            contentDescription = null,
                            tint = if (isSel) FDColors.Primary else FDColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = titulo,
                            style = FDType.Label.copy(
                                fontSize = 12.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                letterSpacing = 0.3.sp
                            ),
                            color = if (isSel) FDColors.Primary else FDColors.TextSecondary
                        )

                        // Contador de carrito o indicador de estado de caja
                        if (titulo == "NUEVA VENTA" && uiStateVenta.totalItems > 0) {
                            Surface(
                                color = if (isSel) FDColors.Primary else FDColors.Primary.copy(alpha = 0.2f),
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "${uiStateVenta.totalItems}",
                                    style = FDType.Caption.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSel) FDColors.PrimaryText else FDColors.Primary
                                    ),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        } else if (titulo == "CIERRE DE CAJA") {
                            val esTurnoVencido = uiStateVenta.estadoCaja.esTurnoVencido
                            val cajaAbierta = uiStateVenta.cajaAbierta
                            if (esTurnoVencido) {
                                Surface(
                                    color = FDColors.Warning,
                                    shape = CircleShape
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.PriorityHigh,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(10.dp)
                                        )
                                        Text(
                                            text = "CIERRE PENDIENTE",
                                            style = FDType.Caption.copy(
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        )
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (cajaAbierta) FDColors.Success else FDColors.Warning)
                                )
                            }
                        }
                    }
                }
            }
        }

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
                    Text("ENTENDIDO", style = FDType.Label.copy(fontWeight = FontWeight.Black))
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
                        Text("QUEDARSE", color = FDColors.TextPrimary, style = FDType.Label.copy(fontWeight = FontWeight.Bold))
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
                        Text("SALIR Y DESCARTAR", style = FDType.Label.copy(fontWeight = FontWeight.Black))
                    }
                }
            }
        }
    )
        }
    }
}
