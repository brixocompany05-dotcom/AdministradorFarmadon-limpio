package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.WarningAmber
import compose.icons.FeatherIcons
import compose.icons.feathericons.Check
import compose.icons.feathericons.ChevronDown
import compose.icons.feathericons.ChevronLeft
import compose.icons.feathericons.X
import compose.icons.feathericons.Trash2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.logica.claveUsuarioCarrito
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.logica.PresentacionCompraHelper
import com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor
import com.app.administradorfarmadon.compras.logica.esProductoPorAgotarse
import com.app.administradorfarmadon.compras.logica.filtrarProductosCatalogo
import com.app.administradorfarmadon.compras.logica.haceCuantoTexto
import com.app.administradorfarmadon.compras.logica.idsFueraDeInventario
import com.app.administradorfarmadon.compras.logica.nombreCortoColaborador
import com.app.administradorfarmadon.compras.logica.productosDelCarrito
import com.app.administradorfarmadon.compras.logica.resumenEquipoEnVivo
import com.app.administradorfarmadon.compras.logica.resumirCarritoProveedor
import com.app.administradorfarmadon.compras.modelo.AporteCarrito
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.modelo.PedidoProveedor
import com.app.administradorfarmadon.compras.modelo.ProductoEnCamino
import com.app.administradorfarmadon.compras.modelo.SeleccionPresentacionCarrito
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AlertaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoVacioApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.MINIMO_ITEMS_PARA_MOSTRAR_BUSCADOR
import com.app.administradorfarmadon.inventario.compartido.ui.apple.NotaEnLineaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PresentacionResumen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Panel derecho unificado de armado de pedido (72% del ancho, tarjeta blanca única #FFFFFF, bordes 20.dp).
 * Rediseño estricto según las reglas visuales Apple iPadOS + M3E.
 */
@Composable
fun ReposicionDetalleProveedor(
    proveedorNombre: String,
    productos: List<PharmProduct>,
    carroProv: Map<String, Int>,
    enCaminoPorProducto: Map<String, ProductoEnCamino>,
    proveedores: List<Proveedor>,
    simboloMoneda: String,
    esSinProveedor: Boolean,
    pedidoActivo: PedidoProveedor?,
    enviandoPedido: Boolean,
    s: MedidaAdaptativa,
    productosGlobales: List<PharmProduct> = emptyList(),
    idsProductosAfiliados: Set<String> = emptySet(),
    ordenEnCamino: PedidoCompra? = null,
    ordenesAbiertasProveedor: List<PedidoCompra> = emptyList(),
    pedidoConExpediente: PedidoCompra? = null,
    contribuidoresProv: Map<String, Map<String, AporteCarrito>> = emptyMap(),
    presentacionesProv: Map<String, SeleccionPresentacionCarrito> = emptyMap(),
    onSeleccionarPresentacion: (PharmProduct, PresentacionResumen) -> Unit = { _, _ -> },
    mostrarExitoEnvio: Boolean = false,
    unidadesExito: Int = 0,
    numeroOrdenExito: String? = null,
    estadoExito: String = "",
    tieneTrabajoPendiente: Boolean = false,
    moviendoPedidoSinProveedor: Boolean = false,
    errorMoverPedido: String? = null,
    onVolver: () -> Unit,
    onModificarCantidad: (PharmProduct, Int) -> Unit,
    onModificarCantidadPedido: (PharmProduct, Int) -> Unit = { _, _ -> },
    onLimpiarPedido: () -> Unit,
    onRealizarPedido: (PedidoProveedor) -> Unit,
    onElegirProveedorParaPedido: () -> Unit = {},
    onAsignarProveedorDirecto: ((Proveedor, Boolean) -> Unit)? = null,
    onQuitarProductoCarrito: (String) -> Unit = {},
    onRecibirMercaderia: (PedidoCompra) -> Unit = {},
    onVincular: ((PharmProduct, Proveedor, Int, (Result<Unit>) -> Unit) -> Unit)? = null,
    onVincularMasivo: ((List<String>, Proveedor, (Result<Unit>) -> Unit) -> Unit)? = null
) {
    var busquedaLocal by rememberSaveable(proveedorNombre) { mutableStateOf("") }
    var clicEnviado by remember { mutableStateOf(false) }

    // Asignación masiva de proveedor (solo en el grupo sin proveedor):
    // selección múltiple efímera de esta pantalla; se limpia al cambiar de grupo.
    var modoAsignacionMasiva by remember(proveedorNombre) { mutableStateOf(false) }
    var seleccionadosMasivo by remember(proveedorNombre) { mutableStateOf<Set<String>>(emptySet()) }
    var proveedorElegidoMasivo by remember(proveedorNombre) { mutableStateOf<Proveedor?>(null) }
    var errorMasivo by remember(proveedorNombre) { mutableStateOf<String?>(null) }
    var asignandoMasivoUi by remember { mutableStateOf(false) }
    var pasoAsignacionMasiva by remember(proveedorNombre) { mutableStateOf(1) }
    var busquedaProveedorMasivo by remember(proveedorNombre) { mutableStateOf("") }
    var mostrarModalOrdenes by remember { mutableStateOf(false) }
    var modalSelectedChoice by remember { mutableStateOf<String>("NEW") }

    // Estado local para edición de costos unitarios: valor confirmado por tecla
    // (costosLocales) y texto crudo del campo activo (SSOT del teclado Apple).
    var costosLocales by remember { mutableStateOf(mapOf<String, Double>()) }
    var textosCosto by remember { mutableStateOf(mapOf<String, String>()) }
    val tecladoPedidos = LocalVioraKeyboardController.current

    // Píldora flotante compacta de Stock Bajo
    var bannerJustCompleted by remember { mutableStateOf(false) }
    val bannerScaleAnim = remember { Animatable(1f) }
    val coroutineScope = rememberCoroutineScope()

    val focusManager = LocalFocusManager.current

    LaunchedEffect(enviandoPedido) {
        if (!enviandoPedido) {
            clicEnviado = false
        }
    }

    val miUsuarioKey = remember {
        claveUsuarioCarrito(SessionManager.nombreUsuario, SessionManager.idCajera)
    }
    var ahoraTik by remember { mutableLongStateOf(HoraServidor.ahoraMs()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            ahoraTik = HoraServidor.ahoraMs()
        }
    }

    val productosActualizados = remember(productos, costosLocales) {
        productos.map { prod ->
            val costoModificado = costosLocales[prod.id]
            if (costoModificado != null && costoModificado >= 0.0) {
                prod.copy(purchasePrice = costoModificado)
            } else {
                prod
            }
        }
    }

    // Al abrir el teclado Apple en una celda de costo, el texto crudo arranca
    // desde el costo actual formateado (o vacío si aún no tiene costo).
    val sesionTecladoId = tecladoPedidos?.sesionActiva?.idCampo
    LaunchedEffect(sesionTecladoId) {
        if (sesionTecladoId != null && sesionTecladoId.startsWith("costo-")) {
            val prodId = sesionTecladoId.removePrefix("costo-")
            val prod = productosActualizados.firstOrNull { it.id == prodId } ?: return@LaunchedEffect
            val inicial = if (prod.purchasePrice > 0.001) {
                String.format(Locale.US, "%.2f", prod.purchasePrice)
            } else {
                ""
            }
            textosCosto = textosCosto + (prodId to inicial)
        }
    }

    val catalogoGlobal = remember(productosActualizados, productosGlobales) {
        if (productosGlobales.isEmpty()) productosActualizados else productosGlobales
    }
    val productosCarrito = remember(productosActualizados, catalogoGlobal, carroProv) {
        productosDelCarrito(productosActualizados, catalogoGlobal, carroProv)
    }
    val resumenPedido = remember(productosCarrito, carroProv, presentacionesProv) {
        resumirCarritoProveedor(productosCarrito, carroProv, presentacionesProv)
    }
    val itemsPedido = resumenPedido.items
    val subtotal = resumenPedido.subtotal

    val idsHuerfanos = remember(carroProv, catalogoGlobal) {
        idsFueraDeInventario(carroProv, catalogoGlobal)
    }
    val modoExpediente = pedidoConExpediente != null
    val bloqueoCatalogo = enviandoPedido || mostrarExitoEnvio || moviendoPedidoSinProveedor || modoExpediente
    val pedidoPendiente = pedidoConExpediente

    val fichaProveedor = remember(pedidoActivo, proveedorNombre, proveedores) {
        pedidoActivo?.let { p ->
            proveedores.find { it.id.isNotBlank() && it.id == p.proveedorId }
                ?: proveedores.find { it.nombre.trim().equals(p.proveedorNombre.trim(), ignoreCase = true) }
        } ?: proveedores.find { it.nombre.trim().equals(proveedorNombre.trim(), ignoreCase = true) }
    }

    val openOrdersList = remember(ordenesAbiertasProveedor, ordenEnCamino) {
        if (ordenesAbiertasProveedor.isNotEmpty()) {
            ordenesAbiertasProveedor
        } else if (ordenEnCamino != null) {
            listOf(ordenEnCamino)
        } else {
            emptyList()
        }
    }

    val construirPedidoFinal = { sumarAOrden: Boolean ->
        val items = itemsPedido.map { (p, cantidad, _) ->
            PresentacionCompraHelper.construirItemPedido(
                producto = p,
                cantidad = cantidad,
                seleccion = presentacionesProv[p.id]
            )
        }
        when {
            esSinProveedor -> PedidoProveedor(
                proveedorId = "",
                proveedorNombre = "Sin Proveedor",
                proveedorRuc = "",
                proveedorTelefono = "",
                items = items,
                sumarAOrdenExistente = false
            )
            pedidoActivo != null -> pedidoActivo.copy(
                items = items,
                sumarAOrdenExistente = sumarAOrden
            )
            fichaProveedor != null -> PedidoProveedor(
                proveedorId = fichaProveedor.id.ifBlank { fichaProveedor.nombre },
                proveedorNombre = fichaProveedor.nombre.ifBlank { proveedorNombre },
                proveedorRuc = fichaProveedor.idFiscal,
                proveedorTelefono = fichaProveedor.telefono,
                items = items,
                sumarAOrdenExistente = sumarAOrden
            )
            else -> PedidoProveedor(
                proveedorId = "",
                proveedorNombre = proveedorNombre,
                items = items,
                sumarAOrdenExistente = sumarAOrden
            )
        }
    }

    val productosOrdenados = remember(productosActualizados, busquedaLocal) {
        filtrarProductosCatalogo(productosActualizados, busquedaLocal)
            .sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    val lowStockItems = remember(productosActualizados, carroProv) {
        productosActualizados.filter { p ->
            p.stock < p.minStock && (carroProv[p.id] ?: 0) == 0
        }
    }

    val listaProductosState = rememberLazyListState()
    LaunchedEffect(busquedaLocal, proveedorNombre) {
        listaProductosState.scrollToItem(0)
    }

    // Panel derecho: superficie del tema (claro/oscuro), RoundedCornerShape(20.dp)
    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(20.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 1.dp
    ) {
        if (mostrarExitoEnvio) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                AnimacionExitoPedido(
                    proveedorNombre = proveedorNombre,
                    unidades = unidadesExito,
                    numeroOrden = numeroOrdenExito,
                    estado = estadoExito
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 0.dp)
            ) {

                // ── 1. Cabecera limpia: Nombre + Subtítulo RUC/Órdenes + Buscador Cápsula ──
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (!modoAsignacionMasiva || pasoAsignacionMasiva == 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            if (modoAsignacionMasiva) {
                                Text(
                                    text = "Elige los productos",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.2).sp
                                    ),
                                    color = FDColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (pasoAsignacionMasiva == 1) {
                                    Text(
                                        text = if (seleccionadosMasivo.size == 1) "1 seleccionado" else "${seleccionadosMasivo.size} seleccionados",
                                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                        color = FDColors.TextSecondary,
                                        maxLines = 1
                                    )
                                }
                            } else {
                                Text(
                                    text = if (esSinProveedor) "Sin proveedor habitual" else proveedorNombre,
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.2).sp
                                    ),
                                    color = FDColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Buscador tipo cápsula (altura 40.dp, fondo #F3F4F6)
                        if (!modoExpediente && !(modoAsignacionMasiva && pasoAsignacionMasiva == 2) && (productos.size >= MINIMO_ITEMS_PARA_MOSTRAR_BUSCADOR || busquedaLocal.isNotEmpty())) {
                            Surface(
                                modifier = Modifier
                                    .width(260.dp)
                                    .height(40.dp),
                                shape = CircleShape,
                                color = EstiloApple.fondoPista
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = null,
                                        tint = FDColors.TextTertiary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    val estadoBusqueda = rememberTextoSincronizado(busquedaLocal) { busquedaLocal = it }
                                    BasicTextFieldAutoAjustable(
                                        value = estadoBusqueda.value,
                                        onValueChange = { estadoBusqueda.onValueChange(it) },
                                        textStyle = EstiloApple.cuerpo.copy(
                                            fontSize = 13.sp,
                                            color = FDColors.TextPrimary
                                        ),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .vioraKeyboard(
                                                idCampo = "pedidos-filtro",
                                                etiqueta = "Filtrar productos",
                                                valorActual = busquedaLocal,
                                                modo = ModoTecladoViora.ALFANUMERICO,
                                                alCambiarValor = { busquedaLocal = it }
                                            ),
                                        decorationBox = { innerTextField ->
                                            Box(contentAlignment = Alignment.CenterStart) {
                                                if (busquedaLocal.isEmpty()) {
                                                    Text(
                                                        text = "Filtrar medicamento o código…",
                                                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                                        color = FDColors.TextTertiary
                                                    )
                                                }
                                                innerTextField()
                                            }
                                        }
                                    )
                                    if (busquedaLocal.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .toqueApple(enabled = true) { busquedaLocal = "" },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Limpiar filtro",
                                                tint = FDColors.TextTertiary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Cierre visible del panel: vuelve al listado de pedidos (onVolver ya estaba cableado).
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .padding(start = 10.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                                .toqueApple(enabled = true, onClick = {
                                    if (modoAsignacionMasiva) {
                                        modoAsignacionMasiva = false
                                        pasoAsignacionMasiva = 1
                                        seleccionadosMasivo = emptySet()
                                        proveedorElegidoMasivo = null
                                        errorMasivo = null
                                    } else {
                                        onVolver()
                                    }
                                }),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar panel del proveedor",
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // ── Asignación masiva (solo grupo sin proveedor): una cosa a la vez ──
                    }
                    if (esSinProveedor && !modoExpediente && onVincularMasivo != null) {
                        if (modoAsignacionMasiva) {
                            if (pasoAsignacionMasiva == 2) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (pasoAsignacionMasiva == 2) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(EstiloApple.fondoPista)
                                            .clickable { pasoAsignacionMasiva = 1 },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = FeatherIcons.ChevronLeft,
                                            contentDescription = "Volver a productos",
                                            tint = FDColors.TextPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Elige el proveedor",
                                        style = EstiloApple.cuerpo.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                                        color = FDColors.TextPrimary,
                                        maxLines = 1
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(EstiloApple.fondoPista)
                                        .clickable {
                                            modoAsignacionMasiva = false
                                            pasoAsignacionMasiva = 1
                                            seleccionadosMasivo = emptySet()
                                            proveedorElegidoMasivo = null
                                            errorMasivo = null
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = FeatherIcons.X,
                                        contentDescription = "Cerrar asignación",
                                        tint = FDColors.TextPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            }
                        } else {
                            BotonPastilla(
                                texto = "Asignar productos a proveedor",
                                onClick = { modoAsignacionMasiva = true },
                                principal = true,
                                habilitado = !bloqueoCatalogo && productosOrdenados.isNotEmpty()
                            )
                        }
                    }

                    // ── Píldora compacta de Stock Bajo: gris traslúcido serio, acción como enlace ──
                    if (!bloqueoCatalogo && !modoAsignacionMasiva) {
                        if (bannerJustCompleted) {
                            Box {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFDCFCE7),
                                    border = BorderStroke(1.dp, Color(0xFF86EFAC)),
                                    modifier = Modifier
                                        .height(38.dp)
                                        .wrapContentWidth()
                                        .graphicsLayer {
                                            scaleX = bannerScaleAnim.value
                                            scaleY = bannerScaleAnim.value
                                        }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = Color(0xFF166534),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "¡Listo! Sumado al pedido",
                                            style = EstiloApple.auxiliar.copy(
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = Color(0xFF166534)
                                        )
                                    }
                                }
                            }
                        } else if (lowStockItems.isNotEmpty()) {
                            val countText = if (lowStockItems.size == 1) {
                                "Hay 1 producto con stock bajo"
                            } else {
                                "Hay ${lowStockItems.size} productos con stock bajo"
                            }
                            Box {
                                Surface(
                                    shape = CircleShape,
                                    color = EstiloApple.fondoCampo.copy(alpha = 0.72f),
                                    border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
                                    modifier = Modifier
                                        .height(38.dp)
                                        .wrapContentWidth()
                                        .clip(CircleShape)
                                        .toqueApple(enabled = true) {
                                            coroutineScope.launch {
                                                bannerScaleAnim.animateTo(
                                                    targetValue = 1.04f,
                                                    animationSpec = tween(90, easing = FastOutSlowInEasing)
                                                )
                                                bannerScaleAnim.animateTo(
                                                    targetValue = 1f,
                                                    animationSpec = tween(90, easing = FastOutSlowInEasing)
                                                )
                                            }

                                            lowStockItems.forEach { prod ->
                                                val enRuta = enCaminoPorProducto[prod.id]?.unidades ?: 0
                                                val deficit = if (prod.minStock > 0) {
                                                    (prod.minStock - prod.stock - enRuta).coerceAtLeast(1)
                                                } else {
                                                    1
                                                }
                                                if (esSinProveedor || prod.id in idsProductosAfiliados) {
                                                    onModificarCantidad(prod, deficit)
                                                } else {
                                                    onModificarCantidadPedido(prod, deficit)
                                                }
                                            }

                                            bannerJustCompleted = true
                                            coroutineScope.launch {
                                                delay(1800)
                                                bannerJustCompleted = false
                                            }
                                        }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    ) {
                                        Text(
                                            text = countText,
                                            style = EstiloApple.auxiliar.copy(
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Normal
                                            ),
                                            color = FDColors.TextSecondary
                                        )
                                        Text(
                                            text = "Sumar automático",
                                            style = EstiloApple.auxiliar.copy(
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                textDecoration = TextDecoration.Underline
                                            ),
                                            color = FDColors.TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ── Cabecera limpia de Tabla con anchos fijos alineados con las celdas ──
                    if (!modoAsignacionMasiva || pasoAsignacionMasiva == 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PRODUCTO",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.5.sp
                            ),
                            color = FDColors.TextTertiary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "COSTO UNIT.",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.5.sp
                            ),
                            color = FDColors.TextTertiary,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(124.dp)
                        )
                        if (!modoAsignacionMasiva) {
                            Text(
                                text = "CANTIDAD",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.5.sp
                                ),
                                color = FDColors.TextTertiary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(132.dp)
                            )
                        }
                    }
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = EstiloApple.separador)

                // Avisos en línea
                val equipoEnVivo = remember(contribuidoresProv, ahoraTik) {
                    resumenEquipoEnVivo(contribuidoresProv)
                }
                if (equipoEnVivo.size > 1) {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        NotaEnLineaApple(
                            icono = Icons.Default.People,
                            texto = "Equipo en vivo: " + equipoEnVivo.joinToString(" · ") { m ->
                                val quien = if (m.nombre == miUsuarioKey && miUsuarioKey != "Sistema") "Tú" else nombreCortoColaborador(m.nombre)
                                val tiempo = haceCuantoTexto(m.ultimoMs, ahoraTik)
                                if (tiempo.isBlank()) "$quien ${m.unidades}" else "$quien ${m.unidades} ($tiempo)"
                            },
                            color = FDColors.TextPrimary
                        )
                    }
                }

                if (idsHuerfanos.isNotEmpty()) {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        NotaEnLineaApple(
                            icono = Icons.Default.WarningAmber,
                            texto = if (idsHuerfanos.size == 1) "1 producto ya no existe en inventario: quítalo." else "${idsHuerfanos.size} productos ya no existen: quítalos.",
                            color = Color(0xFFF59E0B),
                            accionTexto = "Quitar",
                            onAccion = { idsHuerfanos.forEach(onQuitarProductoCarrito) }
                        )
                    }
                }

                // ── Tabla de productos (filas de 64.dp, fondo blanco puro #FFFFFF) ──
                if (pedidoPendiente != null) {
                    EstadoPedidoConExpediente(
                        pedido = pedidoPendiente,
                        simboloMoneda = simboloMoneda,
                        modifier = Modifier.weight(1f)
                    )
                } else if (modoAsignacionMasiva && pasoAsignacionMasiva == 2) {
                    val estadoBusquedaProv = rememberTextoSincronizado(busquedaProveedorMasivo) { busquedaProveedorMasivo = it }
                    val proveedoresOrdenados = remember(proveedores, busquedaProveedorMasivo) {
                        val consulta = busquedaProveedorMasivo.trim()
                        proveedores
                            .filter { it.activo }
                            .sortedWith(
                                compareBy<Proveedor> { it.nombre.trim().lowercase(Locale.ROOT) }
                                    .thenBy { it.idFiscal.trim() }
                            )
                            .filter { prov ->
                                consulta.isEmpty() ||
                                    prov.nombre.contains(consulta, ignoreCase = true) ||
                                    prov.idFiscal.contains(consulta, ignoreCase = true)
                            }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .width(320.dp)
                                .height(44.dp),
                            shape = CircleShape,
                            color = EstiloApple.fondoPista
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = FDColors.TextTertiary,
                                    modifier = Modifier.size(15.dp)
                                )
                                BasicTextFieldAutoAjustable(
                                    value = estadoBusquedaProv.value,
                                    onValueChange = { estadoBusquedaProv.onValueChange(it) },
                                    textStyle = EstiloApple.cuerpo.copy(
                                        fontSize = 13.sp,
                                        color = FDColors.TextPrimary
                                    ),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .vioraKeyboard(
                                            idCampo = "asig-masiva-prov-buscar",
                                            etiqueta = "Buscar proveedor",
                                            valorActual = busquedaProveedorMasivo,
                                            modo = ModoTecladoViora.ALFANUMERICO,
                                            alCambiarValor = { busquedaProveedorMasivo = it }
                                        ),
                                    decorationBox = { innerTextField ->
                                        Box(contentAlignment = Alignment.CenterStart) {
                                            if (busquedaProveedorMasivo.isEmpty()) {
                                                Text(
                                                    text = "Buscar proveedor o RUC…",
                                                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                                    color = FDColors.TextTertiary
                                                )
                                            }
                                            innerTextField()
                                        }
                                    }
                                )
                                if (busquedaProveedorMasivo.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .toqueApple(enabled = true) { busquedaProveedorMasivo = "" },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Limpiar búsqueda",
                                            tint = FDColors.TextTertiary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (errorMasivo != null) {
                            Text(
                                text = errorMasivo.orEmpty(),
                                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                color = EstiloApple.rojo
                            )
                        }
                        when {
                            proveedores.isEmpty() -> Text(
                                text = "No hay proveedores activos. Créalos en la pestaña Proveedores.",
                                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                color = FDColors.TextSecondary
                            )
                            proveedoresOrdenados.isEmpty() -> Text(
                                text = "Sin coincidencias para «${busquedaProveedorMasivo.trim()}».",
                                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                color = FDColors.TextSecondary
                            )
                            else -> Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                proveedoresOrdenados.forEach { prov ->
                                    val elegido = proveedorElegidoMasivo?.id == prov.id && prov.id.isNotBlank()
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (elegido) EstiloApple.acento.copy(alpha = 0.08f) else Color.Transparent)
                                            .clickable(enabled = !asignandoMasivoUi) { proveedorElegidoMasivo = if (elegido) null else prov }
                                            .padding(horizontal = 12.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(EstiloApple.fondoPista),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = prov.nombre.trim().take(2).uppercase().ifBlank { "··" },
                                                style = EstiloApple.cuerpoPequeno.copy(
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = FDColors.TextSecondary
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = prov.nombre,
                                                style = EstiloApple.cuerpoPequeno.copy(
                                                    fontSize = 16.sp,
                                                    fontWeight = if (elegido) FontWeight.SemiBold else FontWeight.Medium
                                                ),
                                                color = FDColors.TextPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val rucProv = prov.idFiscal.trim()
                                            if (rucProv.isNotBlank()) {
                                                Text(
                                                    text = "RUC $rucProv",
                                                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                                    color = FDColors.TextSecondary,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        if (elegido) {
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(EstiloApple.acento),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = FeatherIcons.Check,
                                                    contentDescription = "Proveedor elegido",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (productosOrdenados.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EstadoVacioApple(
                            icono = if (busquedaLocal.isNotBlank()) Icons.Default.SearchOff else Icons.Default.Inventory2,
                            titulo = if (busquedaLocal.isNotBlank()) "Sin coincidencias" else "Sin productos",
                            detalle = if (busquedaLocal.isNotBlank()) "Ningún producto coincide con «${busquedaLocal.trim()}»." else "Este proveedor no tiene productos asignados."
                        )
                    }
                } else {
                    LazyColumn(
                        state = listaProductosState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(productosOrdenados, key = { it.id }) { prod ->
                            val cantidadPedida = carroProv[prod.id] ?: 0

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (modoAsignacionMasiva && prod.id in seleccionadosMasivo) {
                                            EstiloApple.acento.copy(alpha = 0.07f)
                                        } else {
                                            EstiloApple.fondoTarjeta
                                        }
                                    )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(76.dp)
                                        .then(
                                            if (modoAsignacionMasiva) {
                                                Modifier.clickable {
                                                    seleccionadosMasivo = if (prod.id in seleccionadosMasivo) {
                                                        seleccionadosMasivo - prod.id
                                                    } else {
                                                        seleccionadosMasivo + prod.id
                                                    }
                                                }
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (modoAsignacionMasiva) {
                                        val marcado = prod.id in seleccionadosMasivo
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(if (marcado) EstiloApple.acento else Color.Transparent)
                                                .border(
                                                    1.5.dp,
                                                    if (marcado) FDColors.TextPrimary else EstiloApple.bordeTarjeta,
                                                    CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (marcado) {
                                                Icon(
                                                    imageVector = FeatherIcons.Check,
                                                    contentDescription = "Seleccionado",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }
                                    // Columna 1: PRODUCTO — nombre con su selector de presentación al lado;
                                    // el aviso de stock bajo (con el mínimo) solo si aplica, bien pequeño.
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        val presentacionesValidas = remember(prod.presentaciones) {
                                            prod.presentaciones.filter { !it.esSoloConteo }
                                                .sortedByDescending { it.unidades }
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = prod.name,
                                                style = EstiloApple.cuerpo.copy(
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    letterSpacing = (-0.1).sp
                                                ),
                                                color = FDColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (presentacionesValidas.size > 1) {
                                                PildoraSelectorPresentacion(
                                                    producto = prod,
                                                    seleccion = presentacionesProv[prod.id],
                                                    presentacionesValidas = presentacionesValidas,
                                                    simboloMoneda = simboloMoneda,
                                                    bloqueado = bloqueoCatalogo,
                                                    onSeleccionar = { onSeleccionarPresentacion(prod, it) }
                                                )
                                            }
                                        }
                                        if (prod.stock < prod.minStock) {
                                            Text(
                                                text = "● Bajo · mín. ${prod.minStock}",
                                                style = EstiloApple.auxiliar.copy(
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Normal,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = EstiloApple.ambar,
                                                maxLines = 1,
                                                modifier = Modifier.padding(top = 2.dp)
                                            )
                                        }
                                    }

                                    // Columna 2: COSTO UNIT. (124.dp, precio a la derecha con aire antes de Cantidad)
                                    Box(
                                        modifier = Modifier
                                            .width(124.dp)
                                            .padding(end = 24.dp),
                                        contentAlignment = Alignment.CenterEnd
                                    ) {
                                        val costoActual = prod.purchasePrice
                                        val costoTexto = if (costoActual > 0.001) {
                                            "$simboloMoneda ${String.format(Locale.US, "%.2f", costoActual)}"
                                        } else {
                                            ""
                                        }
                                        // Precio como texto tabular limpio: sin caja ni relleno.
                                        // El toque abre el teclado Apple del panel (el IME del
                                        // sistema está vetado en la app) y el costo se aplica vivo
                                        // en cada tecla desde `costosLocales`, fuente única que
                                        // alimenta columna, resumen y pedido final.
                                        Box(
                                            contentAlignment = Alignment.CenterEnd,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 36.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .vioraKeyboard(
                                                    idCampo = "costo-${prod.id}",
                                                    etiqueta = prod.name,
                                                    valorActual = textosCosto[prod.id]
                                                        ?: if (costoActual > 0.001) {
                                                            String.format(Locale.US, "%.2f", costoActual)
                                                        } else "",
                                                    modo = ModoTecladoViora.NUMERICO_DECIMAL,
                                                    habilitado = !bloqueoCatalogo && !modoAsignacionMasiva,
                                                    longitudMaxima = 9,
                                                    alCambiarValor = { nuevo ->
                                                        val limpio = nuevo.trim().replace(',', '.')
                                                        val parsed = limpio.toDoubleOrNull()
                                                        when {
                                                            limpio.isEmpty() ->
                                                                costosLocales = costosLocales - prod.id
                                                            parsed != null && parsed >= 0.0 ->
                                                                costosLocales = costosLocales + (prod.id to parsed)
                                                        }
                                                        textosCosto = textosCosto + (prod.id to nuevo)
                                                    },
                                                    alListo = { focusManager.clearFocus(force = true) }
                                                )
                                                .toqueApple(enabled = !bloqueoCatalogo && !modoAsignacionMasiva) {
                                                    focusManager.clearFocus(force = true)
                                                }
                                        ) {
                                            Text(
                                                text = costoTexto,
                                                style = EstiloApple.cuerpo.copy(
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Normal,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = if (costoActual > 0.001) FDColors.TextPrimary else FDColors.TextTertiary
                                            )
                                        }
                                    }

                                    // Columna 3: CANTIDAD (Modifier.width(132.dp), alineado a la derecha)
                                    if (!modoAsignacionMasiva) {
                                    Box(
                                        modifier = Modifier.width(132.dp),
                                        contentAlignment = Alignment.CenterEnd
                                    ) {
                                        if (cantidadPedida > 0) {
                                            Surface(
                                                shape = RoundedCornerShape(99.dp),
                                                color = EstiloApple.fondoPista,
                                                modifier = Modifier.height(44.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                    modifier = Modifier.padding(6.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(36.dp)
                                                            .clip(CircleShape)
                                                            .toqueApple(enabled = !bloqueoCatalogo && !modoAsignacionMasiva) {
                                                                if (esSinProveedor || prod.id in idsProductosAfiliados) {
                                                                    onModificarCantidad(prod, -1)
                                                                } else {
                                                                    onModificarCantidadPedido(prod, -1)
                                                                }
                                                            },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = "−",
                                                            style = EstiloApple.cuerpo.copy(
                                                                fontSize = 15.sp,
                                                                fontWeight = FontWeight.Bold
                                                            ),
                                                            color = FDColors.TextPrimary
                                                        )
                                                    }

                                                    Text(
                                                        text = cantidadPedida.toString(),
                                                        style = EstiloApple.cuerpo.copy(
                                                            fontSize = 16.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontFeatureSettings = "tnum"
                                                        ),
                                                        color = FDColors.TextPrimary,
                                                        modifier = Modifier.width(30.dp),
                                                        textAlign = TextAlign.Center
                                                    )

                                                    Box(
                                                        modifier = Modifier
                                                            .size(36.dp)
                                                            .clip(CircleShape)
                                                            .toqueApple(enabled = !bloqueoCatalogo && !modoAsignacionMasiva) {
                                                                if (esSinProveedor || prod.id in idsProductosAfiliados) {
                                                                    onModificarCantidad(prod, 1)
                                                                } else {
                                                                    onModificarCantidadPedido(prod, 1)
                                                                }
                                                            },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = "+",
                                                            style = EstiloApple.cuerpo.copy(
                                                                fontSize = 15.sp,
                                                                fontWeight = FontWeight.Bold
                                                            ),
                                                            color = FDColors.TextPrimary
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            Surface(
                                                shape = RoundedCornerShape(99.dp),
                                                color = EstiloApple.fondoCampo,
                                                border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
                                                modifier = Modifier
                                                    .height(44.dp)
                                                    .clip(RoundedCornerShape(99.dp))
                                                    .toqueApple(enabled = !bloqueoCatalogo && !modoAsignacionMasiva) {
                                                        if (esSinProveedor || prod.id in idsProductosAfiliados) {
                                                            onModificarCantidad(prod, 1)
                                                        } else {
                                                            onModificarCantidadPedido(prod, 1)
                                                        }
                                                    }
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.padding(horizontal = 14.dp)
                                                ) {
                                                    Text(
                                                        text = "+ Agregar",
                                                        style = EstiloApple.auxiliar.copy(
                                                            fontSize = 13.5.sp,
                                                            fontWeight = FontWeight.Medium
                                                        ),
                                                        color = FDColors.TextPrimary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    }
                                }
                            }
                        }
                    }
                }

                // ── Pie de resumen ──
                HorizontalDivider(color = EstiloApple.separador, thickness = 1.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(EstiloApple.fondoTarjeta)
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val itemsText = if (modoAsignacionMasiva) {
                        if (seleccionadosMasivo.size == 1) "1 seleccionado" else "${seleccionadosMasivo.size} seleccionados"
                    } else if (itemsPedido.size == 1) {
                        "1 producto"
                    } else {
                        "${itemsPedido.size} productos"
                    }
                    Column {
                        if (!modoAsignacionMasiva) {
                            Text(
                                text = itemsText,
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Normal,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = FDColors.TextTertiary
                            )
                        }
                        if (!modoAsignacionMasiva) {
                            Text(
                                text = "Total: $simboloMoneda ${String.format(Locale.US, "%.2f", subtotal)}",
                                style = EstiloApple.cifra.copy(
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = FDColors.TextPrimary
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (modoAsignacionMasiva && pasoAsignacionMasiva == 2) {
                            BotonPastilla(
                                texto = if (asignandoMasivoUi) {
                                    "Asignando…"
                                } else if (seleccionadosMasivo.size == 1) {
                                    "Asignar a 1 producto"
                                } else {
                                    "Asignar a ${seleccionadosMasivo.size} productos"
                                },
                                onClick = {
                                    val prov = proveedorElegidoMasivo ?: return@BotonPastilla
                                    asignandoMasivoUi = true
                                    errorMasivo = null
                                    onVincularMasivo?.invoke(seleccionadosMasivo.toList(), prov) { res ->
                                        asignandoMasivoUi = false
                                        if (res.isSuccess) {
                                            modoAsignacionMasiva = false
                                            pasoAsignacionMasiva = 1
                                            seleccionadosMasivo = emptySet()
                                            proveedorElegidoMasivo = null
                                        } else {
                                            errorMasivo = res.exceptionOrNull()?.message
                                                ?: "No se pudo asignar en masa."
                                        }
                                    }
                                },
                                principal = true,
                                cargando = asignandoMasivoUi,
                                habilitado = seleccionadosMasivo.isNotEmpty() && proveedorElegidoMasivo != null && !asignandoMasivoUi,
                                modifier = Modifier.height(44.dp)
                            )
                        } else {
                            if (itemsPedido.isNotEmpty()) {
                            // Vaciar como ícono de tacho (M3 Expressive): se encoge con rebote al presionarlo.
                            val interaccionVaciar = remember { MutableInteractionSource() }
                            val presionadoVaciar by interaccionVaciar.collectIsPressedAsState()
                            val escalaVaciar by animateFloatAsState(
                                targetValue = if (presionadoVaciar) 0.82f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                label = "escalaVaciar"
                            )
                            val rotacionVaciar by animateFloatAsState(
                                targetValue = if (presionadoVaciar) -8f else 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                label = "rotacionVaciar"
                            )
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .graphicsLayer {
                                        scaleX = escalaVaciar
                                        scaleY = escalaVaciar
                                        rotationZ = rotacionVaciar
                                    }
                                    .clickable(
                                        interactionSource = interaccionVaciar,
                                        indication = null,
                                        enabled = !bloqueoCatalogo
                                    ) {
                                        onLimpiarPedido()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = FeatherIcons.Trash2,
                                    contentDescription = "Vaciar carrito",
                                    tint = FDColors.TextSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        val openCount = openOrdersList.size
                        val mainBtnLabel = if (openCount == 0) "Confirmar pedido" else "Continuar →"

                        BotonPastilla(
                            texto = if (modoAsignacionMasiva) "Continuar" else if (enviandoPedido) "Enviando…" else mainBtnLabel,
                            onClick = {
                                if (modoAsignacionMasiva) {
                                    pasoAsignacionMasiva = 2
                                    return@BotonPastilla
                                }
                                if (itemsPedido.isEmpty() || enviandoPedido) return@BotonPastilla

                                if (openCount == 0) {
                                    clicEnviado = true
                                    val pedidoFinal = construirPedidoFinal(false)
                                    onRealizarPedido(pedidoFinal)
                                } else {
                                    modalSelectedChoice = openOrdersList.firstOrNull()?.numeroOrden ?: "NEW"
                                    mostrarModalOrdenes = true
                                }
                            },
                            principal = true,
                            habilitado = if (modoAsignacionMasiva) {
                                seleccionadosMasivo.isNotEmpty()
                            } else {
                                itemsPedido.isNotEmpty() && !enviandoPedido
                            },
                            cargando = enviandoPedido,
                            modifier = Modifier.height(44.dp)
                        )
                        }
                    }
                }
            }
        }
    }

    // ── Modal Paso 2: Dialog real con DialogProperties(usePlatformDefaultWidth = false) centrado en toda la pantalla ──
    if (mostrarModalOrdenes) {
        Dialog(
            onDismissRequest = { mostrarModalOrdenes = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { mostrarModalOrdenes = false },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = EstiloApple.fondoTarjeta,
                    shadowElevation = 16.dp,
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .wrapContentHeight()
                        .padding(24.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { /* Evita cerrar al hacer clic dentro del modal */ }
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        // Encabezado del modal
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "¿Dónde guardamos este pedido?",
                                    style = EstiloApple.tituloSeccion.copy(
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.3).sp
                                    ),
                                    color = FDColors.TextPrimary
                                )
                                Text(
                                    text = "$proveedorNombre · ${itemsPedido.size} ${if (itemsPedido.size == 1) "producto" else "productos"} · $simboloMoneda ${String.format(Locale.US, "%.2f", subtotal)}",
                                    style = EstiloApple.auxiliar.copy(fontSize = 13.sp, fontFeatureSettings = "tnum"),
                                    color = FDColors.TextSecondary,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.fondoPista)
                                    .toqueApple(enabled = true) { mostrarModalOrdenes = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cerrar modal",
                                    tint = FDColors.TextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        // Lista de tarjetas tipo Radio
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            openOrdersList.forEach { ord ->
                                val isSelected = modalSelectedChoice == ord.numeroOrden || modalSelectedChoice == ord.id
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isSelected) EstiloApple.fondoPista else EstiloApple.fondoPista,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 0.5.dp,
                                        color = if (isSelected) FDColors.TextPrimary else EstiloApple.bordeTarjeta
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .toqueApple(enabled = true) {
                                            modalSelectedChoice = ord.numeroOrden.ifBlank { ord.id }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .border(2.dp, if (isSelected) FDColors.TextPrimary else EstiloApple.bordeTarjeta, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .clip(CircleShape)
                                                        .background(FDColors.TextPrimary)
                                                )
                                            }
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = ord.numeroOrden.ifBlank { "ORD-${ord.id.take(4)}" },
                                                    style = EstiloApple.cuerpo.copy(
                                                        fontSize = 14.5.sp,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = if (isSelected) FDColors.TextPrimary else FDColors.TextPrimary
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(99.dp),
                                                    color = Color(0xFFDCFCE7)
                                                ) {
                                                    Text(
                                                        text = "Abierta",
                                                        style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
                                                        color = Color(0xFF166534),
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }

                                            val itemsText = if (ord.totalProductos == 1) "1 producto" else "${ord.totalProductos} productos"
                                            val montoOrdText = "$simboloMoneda ${String.format(Locale.US, "%.2f", ord.totalInversion)}"
                                            Text(
                                                text = "$itemsText ($montoOrdText)",
                                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontFeatureSettings = "tnum"),
                                                color = FDColors.TextSecondary,
                                                modifier = Modifier.padding(top = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            val isNewSelected = modalSelectedChoice == "NEW"
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isNewSelected) EstiloApple.fondoPista else EstiloApple.fondoPista,
                                border = BorderStroke(
                                    width = if (isNewSelected) 1.5.dp else 0.5.dp,
                                    color = if (isNewSelected) FDColors.TextPrimary else EstiloApple.bordeTarjeta
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .toqueApple(enabled = true) { modalSelectedChoice = "NEW" }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .border(2.dp, if (isNewSelected) FDColors.TextPrimary else EstiloApple.bordeTarjeta, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isNewSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(FDColors.TextPrimary)
                                            )
                                        }
                                    }

                                    Column {
                                        Text(
                                            text = "+ Crear orden nueva aparte",
                                            style = EstiloApple.cuerpo.copy(
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (isNewSelected) FDColors.TextPrimary else FDColors.TextPrimary
                                        )
                                        Text(
                                            text = "Se generará un pedido independiente",
                                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                            color = FDColors.TextSecondary,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Botones inferiores del modal
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BotonPastilla(
                                texto = "Volver",
                                onClick = { mostrarModalOrdenes = false },
                                principal = false,
                                modifier = Modifier.height(44.dp)
                            )

                            val confirmLabel = if (modalSelectedChoice == "NEW") "Crear orden nueva" else "Sumar a $modalSelectedChoice"
                            BotonPastilla(
                                texto = confirmLabel,
                                onClick = {
                                    mostrarModalOrdenes = false
                                    clicEnviado = true
                                    val debeSumar = modalSelectedChoice != "NEW"
                                    val pedidoFinal = construirPedidoFinal(debeSumar)
                                    onRealizarPedido(pedidoFinal)
                                },
                                principal = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            )
                        }
                    }
                }
            }
        }
    }

}

@Composable
private fun EstadoPedidoConExpediente(
    pedido: PedidoCompra,
    simboloMoneda: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.LocalShipping,
                contentDescription = null,
                tint = FDColors.TextPrimary,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = "Orden ${pedido.numeroOrden} en proceso",
                style = EstiloApple.cuerpo.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextPrimary
            )
            Text(
                text = "Hay una factura/recepción en curso para este proveedor. Recíbela para continuar armando nuevos pedidos.",
                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Píldora discreta `Caja ▾` de la segunda línea del catálogo; solo existe cuando
 * el producto ofrece más de una presentación comprable. Al elegir otro empaque
 * delega en el gestor del carrito, que reinicia la cantidad a 0 y recalcula el
 * costo unitario de la línea.
 */
@Composable
private fun PildoraSelectorPresentacion(
    producto: PharmProduct,
    seleccion: SeleccionPresentacionCarrito?,
    presentacionesValidas: List<PresentacionResumen>,
    simboloMoneda: String,
    bloqueado: Boolean,
    onSeleccionar: (PresentacionResumen) -> Unit
) {
    val focusManager = LocalFocusManager.current
    var menuAbierto by remember { mutableStateOf(false) }

    Box {
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = EstiloApple.fondoPista,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .toqueApple(enabled = !bloqueado) {
                    focusManager.clearFocus(force = true)
                    menuAbierto = true
                }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp)
            ) {
                Text(
                    text = PresentacionCompraHelper.nombreVisible(producto, seleccion),
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1
                )
                Icon(
                    imageVector = FeatherIcons.ChevronDown,
                    contentDescription = "Cambiar presentación",
                    tint = FDColors.TextTertiary,
                    modifier = Modifier.size(11.dp)
                )
            }
        }
        DropdownMenu(
            expanded = menuAbierto,
            onDismissRequest = { menuAbierto = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = EstiloApple.fondoTarjeta,
            tonalElevation = 0.dp,
            shadowElevation = 14.dp,
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
        ) {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                presentacionesValidas.forEach { pres ->
                    OpcionMenuPresentacion(
                        producto = producto,
                        pres = pres,
                        esActiva = PresentacionCompraHelper.esPresentacionActiva(producto, seleccion, pres),
                        simboloMoneda = simboloMoneda,
                        onElegida = {
                            menuAbierto = false
                            onSeleccionar(pres)
                        }
                    )
                }
            }
        }
    }
}

/**
 * Opción del menú: nombre del empaque, su equivalencia en contenido y su costo
 * unitario real recordado o estimado (marcado con `≈`). La presentación activa
 * solo cierra el menú: elegir la misma no borra la cantidad ya pedida.
 */
@Composable
private fun OpcionMenuPresentacion(
    producto: PharmProduct,
    pres: PresentacionResumen,
    esActiva: Boolean,
    simboloMoneda: String,
    onElegida: () -> Unit
) {
    val recordado = PresentacionCompraHelper.costoRecordado(producto, pres.id, pres.nombre)
    val esCostoRecordado = recordado != null && recordado.costo > 0.0
    val costo = PresentacionCompraHelper.costoUnitario(producto, pres.id, pres.nombre)
    val nombreVisible = CalculoFinancieroFactura.nombrePresentacionVisible(pres.nombre)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .toqueApple { if (!esActiva) onElegida() }
            .padding(horizontal = 16.dp, vertical = 11.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = nombreVisible,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = if (esActiva) FDColors.TextPrimary else FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val unidadContenido = pres.unidadMedida.ifBlank { producto.contentUnit }
            if (pres.unidades > 1 && unidadContenido.isNotBlank()) {
                Text(
                    text = "1 $nombreVisible = ${pres.unidades} $unidadContenido",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp)
                )
            }
        }
        if (costo > 0.0) {
            Text(
                text = (if (esCostoRecordado) "" else "≈ ") +
                    "$simboloMoneda " + String.format(Locale.US, "%.2f", costo),
                style = EstiloApple.auxiliar.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = FDColors.TextPrimary,
                maxLines = 1
            )
        }
        if (esActiva) {
            Icon(
                imageVector = FeatherIcons.Check,
                contentDescription = "Presentación activa",
                tint = FDColors.TextPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
