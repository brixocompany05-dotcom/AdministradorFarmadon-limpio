package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.modelo.AporteCarrito
import com.app.administradorfarmadon.compras.modelo.ItemPedidoCompra
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.modelo.PedidoProveedor
import com.app.administradorfarmadon.compras.modelo.ProductoEnCamino
import com.app.administradorfarmadon.compras.logica.claveUsuarioCarrito
import com.app.administradorfarmadon.compras.logica.esProductoPorAgotarse
import com.app.administradorfarmadon.compras.logica.filtrarProductosCatalogo
import com.app.administradorfarmadon.compras.logica.haceCuantoTexto
import com.app.administradorfarmadon.compras.logica.idsFueraDeInventario
import com.app.administradorfarmadon.compras.logica.lineaAportesProd
import com.app.administradorfarmadon.compras.logica.nombreCortoColaborador
import com.app.administradorfarmadon.compras.logica.productosDelCarrito
import com.app.administradorfarmadon.compras.logica.resumenEquipoEnVivo
import com.app.administradorfarmadon.compras.logica.resumirCarritoProveedor
import com.app.administradorfarmadon.compras.modelo.puedeEnviarPedido
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AlertaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AvisoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.ControlCantidadApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoVacioApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.NotaEnLineaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import java.util.Locale

/**
 * Pantalla de Reposición y armado de pedido de compra bajo el estándar SaaS Apple iPadOS.
 *
 * Estructura de dos columnas principales:
 * - Columna Izquierda: Panel de Catálogo con buscador, selector por segmentos («Por reponer», «En orden», «Todos»)
 *   y tarjetas de producto con icono clínico universal, stock semántico y control stepper ergonómico.
 * - Columna Derecha: Panel de Orden de Compra / Carrito con resumen en vivo, lista de ítems compactos,
 *   y pie tipo checkout con subtotal transparente y botón principal de emisión.
 *
 * Cumple con el estándar de Clean Architecture y SSOT (Fuente Única de Verdad).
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
    contribuidoresProv: Map<String, Map<String, AporteCarrito>> = emptyMap(),
    mostrarExitoEnvio: Boolean = false,
    unidadesExito: Int = 0,
    numeroOrdenExito: String? = null,
    estadoExito: String = "",
    tieneTrabajoPendiente: Boolean = false,
    onVolver: () -> Unit,
    onModificarCantidad: (PharmProduct, Int) -> Unit,
    onModificarCantidadPedido: (PharmProduct, Int) -> Unit = { _, _ -> },
    onLimpiarPedido: () -> Unit,
    onRealizarPedido: (PedidoProveedor) -> Unit,
    onElegirProveedorParaPedido: () -> Unit = {},
    onQuitarProductoCarrito: (String) -> Unit = {},
    onVincular: ((PharmProduct, Proveedor, Int, (Result<Unit>) -> Unit) -> Unit)? = null
) {
    var busquedaLocal by rememberSaveable { mutableStateOf("") }
    var confirmarVaciado by remember { mutableStateOf(false) }
    var clicEnviado by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    // Filtros de catálogo: "POR_AGOTARSE" (Por reponer) | "EN_ORDEN" | "TODOS"
    var filtroEstado by rememberSaveable { mutableStateOf("POR_AGOTARSE") }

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
            kotlinx.coroutines.delay(60_000)
            ahoraTik = HoraServidor.ahoraMs()
        }
    }

    val productosVisibles = remember(productos, busquedaLocal) {
        filtrarProductosCatalogo(productos, busquedaLocal)
    }

    val porAgotarseVisibles = remember(productosVisibles) {
        productosVisibles.filter { esProductoPorAgotarse(it) }
    }
    val enOrdenVisibles = remember(productosVisibles) {
        productosVisibles.filterNot { esProductoPorAgotarse(it) }
    }
    val listaEstado = when (filtroEstado) {
        "POR_AGOTARSE" -> porAgotarseVisibles
        "EN_ORDEN" -> enOrdenVisibles
        else -> productosVisibles
    }
    val listaProductosState = rememberLazyListState()

    LaunchedEffect(busquedaLocal, filtroEstado) {
        listaProductosState.scrollToItem(0)
    }

    val catalogoGlobal = remember(productos, productosGlobales) {
        if (productosGlobales.isEmpty()) productos else productosGlobales
    }
    val productosCarrito = remember(productos, catalogoGlobal, carroProv) {
        productosDelCarrito(productos, catalogoGlobal, carroProv)
    }
    val resumenPedido = remember(productosCarrito, carroProv) {
        resumirCarritoProveedor(productosCarrito, carroProv)
    }
    val itemsPedido = resumenPedido.items
    val unidadesPedidas = resumenPedido.unidades
    val subtotal = resumenPedido.subtotal
    val itemsSinPrecio = itemsPedido.count { it.producto.purchasePrice <= 0.0 }
    val idsHuerfanos = remember(carroProv, catalogoGlobal) {
        idsFueraDeInventario(carroProv, catalogoGlobal)
    }
    val bloqueoCatalogo = enviandoPedido || mostrarExitoEnvio

    val fichaProveedor = remember(pedidoActivo, proveedorNombre, proveedores) {
        pedidoActivo?.let { p ->
            proveedores.find { it.id.isNotBlank() && it.id == p.proveedorId }
                ?: proveedores.find { it.nombre.trim().equals(p.proveedorNombre.trim(), ignoreCase = true) }
        } ?: proveedores.find { it.nombre.trim().equals(proveedorNombre.trim(), ignoreCase = true) }
    }
    val pedidoParaEnviar = remember(pedidoActivo, fichaProveedor, itemsPedido, proveedorNombre) {
        val items = itemsPedido.map { (p, cantidad, _) ->
            ItemPedidoCompra(
                productoId = p.id,
                productoNombre = p.name,
                presentacion = p.empaque.ifBlank { "Und" },
                categoria = p.category,
                codigo = p.code,
                precioCompra = Math.round(p.purchasePrice * 100.0) / 100.0,
                cantidad = cantidad
            )
        }
        when {
            pedidoActivo != null -> pedidoActivo.copy(items = items)
            fichaProveedor != null -> PedidoProveedor(
                proveedorId = fichaProveedor.id.ifBlank { fichaProveedor.nombre },
                proveedorNombre = fichaProveedor.nombre.ifBlank { proveedorNombre },
                proveedorRuc = fichaProveedor.idFiscal,
                proveedorTelefono = fichaProveedor.telefono,
                items = items
            )
            else -> null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = s.padScreenH, end = s.padScreenH, top = 2.dp, bottom = s.padScreenV)
    ) {
        // ── Barra Superior de Navegación Apple iPadOS ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (FDColors.isDark) Color(0xFF27272A) else Color(0xFFF1F5F9))
                        .border(1.dp, FDColors.Border, CircleShape)
                        .toqueApple(
                            enabled = !enviandoPedido && !mostrarExitoEnvio,
                            onClick = onVolver
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = if (enviandoPedido || mostrarExitoEnvio) {
                            FDColors.TextTertiary
                        } else {
                            FDColors.TextPrimary
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (esSinProveedor) "Pedido sin proveedor" else proveedorNombre,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (!esSinProveedor && fichaProveedor?.idFiscal?.isNotBlank() == true) {
                            Surface(
                                shape = CircleShape,
                                color = EstiloApple.acento.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = "RUC ${fichaProveedor.idFiscal}",
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = EstiloApple.acento,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = if (esSinProveedor) {
                            "Arma el pedido y elige el proveedor al final"
                        } else {
                            "${listaEstado.size} productos en catálogo · Selecciona cantidades para emitir la orden"
                        },
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Indicador contextual a la derecha (orden en camino o mínimo de despacho)
            if (ordenEnCamino != null) {
                Surface(
                    shape = CircleShape,
                    color = EstiloApple.acento.copy(alpha = 0.12f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "🚚 Orden ${ordenEnCamino.numeroOrden} en camino",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = EstiloApple.acento
                        )
                    }
                }
            } else if (!esSinProveedor && fichaProveedor != null && fichaProveedor.montoMinimoPedido > 0.0) {
                Surface(
                    shape = CircleShape,
                    color = EstiloApple.ambar.copy(alpha = 0.12f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "📦 Mín. despacho: $simboloMoneda ${String.format(Locale.US, "%.2f", fichaProveedor.montoMinimoPedido)}",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = EstiloApple.ambar
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(s.gapSmall))

        ordenEnCamino?.let { BannerOrdenEnCaminoDetalle(ordenEnCamino = it, s = s) }

        if (enviandoPedido) {
            BannerEnviandoPedidoDetalle(s = s)
        }

        Spacer(modifier = Modifier.height(6.dp))

        // ── Espacio Principal de 2 Columnas (Catálogo y Pedido) ──
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val compacto = maxWidth < 920.dp
            val pesoCatalogo = if (compacto) 1.15f else 1.25f
            val pesoCarrito = if (compacto) 0.85f else 1.0f

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // ── COLUMNA 1: Catálogo del Proveedor ──
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(1.dp, FDColors.Border),
                    modifier = Modifier
                        .weight(pesoCatalogo)
                        .fillMaxHeight()
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Cabecera del Panel Catálogo
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (FDColors.isDark) Color(0xFF18181A) else Color(0xFFFAFAFC))
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Catálogo",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = FDColors.TextPrimary
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE2E8F0)
                                ) {
                                    Text(
                                        text = "${listaEstado.size}",
                                        style = EstiloApple.auxiliar.copy(
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = FDColors.TextPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Text(
                                text = "Toca + para agregar",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                                color = FDColors.TextTertiary
                            )
                        }

                        SeparadorFino()

                        // Buscador y Selector por Segmentos
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(EstiloApple.fondoTarjeta)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BuscadorApple(
                                texto = busquedaLocal,
                                onTextoCambiado = { busquedaLocal = it },
                                marcador = "Buscar por producto, código o categoría...",
                                modifier = Modifier.fillMaxWidth(),
                                onEnviar = {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                }
                            )

                            SegmentoAppleControl(
                                segmentos = listOf(
                                    SegmentoApple("POR_AGOTARSE", "Por reponer", porAgotarseVisibles.size),
                                    SegmentoApple("EN_ORDEN", "En orden", enOrdenVisibles.size),
                                    SegmentoApple("TODOS", "Todos", productosVisibles.size)
                                ),
                                seleccionado = filtroEstado,
                                onSeleccion = { filtroEstado = it },
                                modifier = Modifier.wrapContentWidth(),
                                colorPista = EstiloApple.fondoCampo
                            )
                        }

                        SeparadorFino()

                        // Lista de Productos del Catálogo
                        if (listaEstado.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .background(if (FDColors.isDark) Color(0xFF121214) else Color(0xFFF8FAFC))
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val tituloVacio: String
                                    val detalleVacio: String
                                    var accionVacio: Pair<String, () -> Unit>? = null
                                    when {
                                        productos.isEmpty() && carroProv.isNotEmpty() -> {
                                            tituloVacio = "Sin catálogo en este proveedor"
                                            detalleVacio = "Los productos ya están en el pedido. Puedes enviarlos así o volver a «Sin proveedor» para agregar más."
                                        }
                                        productos.isEmpty() -> {
                                            tituloVacio = "Sin productos afiliados"
                                            detalleVacio = "Este proveedor todavía no tiene productos en su catálogo."
                                        }
                                        busquedaLocal.isNotBlank() && productosVisibles.isEmpty() -> {
                                            tituloVacio = "Sin resultados"
                                            detalleVacio = "Nada coincide con «${busquedaLocal.trim()}» en el catálogo de este proveedor."
                                            accionVacio = "Limpiar búsqueda" to { busquedaLocal = "" }
                                        }
                                        busquedaLocal.isNotBlank() && filtroEstado == "POR_AGOTARSE" && enOrdenVisibles.isNotEmpty() -> {
                                            tituloVacio = "Sin resultados en «Por reponer»"
                                            detalleVacio = "Hay ${enOrdenVisibles.size} producto(s) en «En orden»."
                                            accionVacio = "Ver en orden (${enOrdenVisibles.size})" to {
                                                filtroEstado = "EN_ORDEN"
                                            }
                                        }
                                        busquedaLocal.isNotBlank() && filtroEstado == "EN_ORDEN" && porAgotarseVisibles.isNotEmpty() -> {
                                            tituloVacio = "Sin resultados en «En orden»"
                                            detalleVacio = "Hay ${porAgotarseVisibles.size} producto(s) en «Por reponer»."
                                            accionVacio = "Ver por reponer (${porAgotarseVisibles.size})" to {
                                                filtroEstado = "POR_AGOTARSE"
                                            }
                                        }
                                        filtroEstado == "POR_AGOTARSE" -> {
                                            tituloVacio = "Todo en orden"
                                            detalleVacio = "Ningún producto está por reponer con este proveedor."
                                            if (productosVisibles.isNotEmpty()) {
                                                accionVacio = "Ver todos (${productosVisibles.size})" to {
                                                    filtroEstado = "TODOS"
                                                }
                                            }
                                        }
                                        filtroEstado == "EN_ORDEN" -> {
                                            tituloVacio = "Todos requieren reposición"
                                            detalleVacio = "Todo el catálogo se encuentra por reponer."
                                            if (porAgotarseVisibles.isNotEmpty()) {
                                                accionVacio = "Ver por reponer (${porAgotarseVisibles.size})" to {
                                                    filtroEstado = "POR_AGOTARSE"
                                                }
                                            }
                                        }
                                        else -> {
                                            tituloVacio = "Sin resultados"
                                            detalleVacio = "Ningún producto coincide con la búsqueda."
                                        }
                                    }
                                    EstadoVacioApple(
                                        icono = if (busquedaLocal.isNotBlank()) {
                                            Icons.Default.SearchOff
                                        } else {
                                            Icons.Default.Inventory2
                                        },
                                        titulo = tituloVacio,
                                        detalle = detalleVacio
                                    )
                                    accionVacio?.let { (texto, accion) ->
                                        BotonPastilla(
                                            texto = texto,
                                            onClick = accion,
                                            destacado = true
                                        )
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listaProductosState,
                                contentPadding = PaddingValues(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .background(if (FDColors.isDark) Color(0xFF121214) else Color(0xFFF8FAFC))
                            ) {
                                items(listaEstado, key = { it.id }) { prod ->
                                    FilaProductoDetalleProveedor(
                                        prod = prod,
                                        cantPedir = carroProv[prod.id] ?: 0,
                                        enCamino = enCaminoPorProducto[prod.id]?.unidades ?: 0,
                                        simboloMoneda = simboloMoneda,
                                        esSinProveedor = esSinProveedor,
                                        proveedores = proveedores,
                                        s = s,
                                        enviandoPedido = bloqueoCatalogo,
                                        onModificarCantidad = { delta ->
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                            if (esSinProveedor || prod.id in idsProductosAfiliados) {
                                                onModificarCantidad(prod, delta)
                                            } else {
                                                onModificarCantidadPedido(prod, delta)
                                            }
                                        },
                                        onVincular = if (prod.id in idsProductosAfiliados) onVincular else null
                                    )
                                }
                            }
                        }
                    }
                }

                // ── COLUMNA 2: Pedido / Orden de Compra (Checkout) ──
                if (mostrarExitoEnvio) {
                    Box(
                        modifier = Modifier
                            .weight(pesoCarrito)
                            .fillMaxHeight(),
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
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = EstiloApple.fondoTarjeta,
                        border = BorderStroke(1.dp, FDColors.Border),
                        modifier = Modifier
                            .weight(pesoCarrito)
                            .fillMaxHeight()
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Cabecera del Panel Orden de Compra
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (FDColors.isDark) Color(0xFF18181A) else Color(0xFFFAFAFC))
                                    .padding(horizontal = 16.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (esSinProveedor) "Pedido sin proveedor" else "Orden de Compra",
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = FDColors.TextPrimary
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE2E8F0)
                                    ) {
                                        Text(
                                            text = when {
                                                itemsPedido.isEmpty() && idsHuerfanos.isEmpty() -> "0 ítems"
                                                idsHuerfanos.isEmpty() -> "${itemsPedido.size} ${if (itemsPedido.size == 1) "ítem" else "ítems"} · $unidadesPedidas und"
                                                else -> "${itemsPedido.size} ítems · ${idsHuerfanos.size} huérfanos"
                                            },
                                            style = EstiloApple.auxiliar.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = FDColors.TextPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                if (itemsPedido.isNotEmpty() || idsHuerfanos.isNotEmpty()) {
                                    Text(
                                        text = "Vaciar",
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = EstiloApple.rojo,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .clickable(enabled = !enviandoPedido) {
                                                confirmarVaciado = true
                                            }
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            SeparadorFino()

                            // Avisos Contextuales si aplican
                            val equipoEnVivo = remember(contribuidoresProv, ahoraTik) {
                                resumenEquipoEnVivo(contribuidoresProv)
                            }
                            if (equipoEnVivo.size > 1) {
                                Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                                    NotaEnLineaApple(
                                        icono = Icons.Default.People,
                                        texto = "Equipo en vivo: " + equipoEnVivo.joinToString(" · ") { m ->
                                            val quien = if (m.nombre == miUsuarioKey && miUsuarioKey != "Sistema") {
                                                "Tú"
                                            } else {
                                                nombreCortoColaborador(m.nombre)
                                            }
                                            val tiempo = haceCuantoTexto(m.ultimoMs, ahoraTik)
                                            if (tiempo.isBlank()) "$quien ${m.unidades}" else "$quien ${m.unidades} ($tiempo)"
                                        },
                                        color = EstiloApple.acento
                                    )
                                }
                            }

                            if (idsHuerfanos.isNotEmpty()) {
                                Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                                    NotaEnLineaApple(
                                        icono = Icons.Default.WarningAmber,
                                        texto = if (idsHuerfanos.size == 1) {
                                            "Hay 1 producto que ya no está en el inventario: quítalo para poder enviar."
                                        } else {
                                            "Hay ${idsHuerfanos.size} productos que ya no están en el inventario: quítalos para poder enviar."
                                        },
                                        color = EstiloApple.ambar,
                                        accionTexto = if (idsHuerfanos.size == 1) {
                                            "Quitar"
                                        } else {
                                            "Quitar ${idsHuerfanos.size}"
                                        },
                                        onAccion = { idsHuerfanos.forEach(onQuitarProductoCarrito) }
                                    )
                                }
                            }

                            // Contenido del Carrito (Scroll o Estado Vacío)
                            if (itemsPedido.isEmpty() && idsHuerfanos.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .background(if (FDColors.isDark) Color(0xFF121214) else Color(0xFFF8FAFC))
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(EstiloApple.fondoTarjeta)
                                                .border(1.dp, FDColors.Border, RoundedCornerShape(16.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ShoppingCart,
                                                contentDescription = null,
                                                tint = FDColors.TextTertiary,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                        Text(
                                            text = "Aquí va tu pedido",
                                            style = EstiloApple.cuerpo.copy(
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = FDColors.TextPrimary,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = "Toca + Agregar en el catálogo para armar la orden.",
                                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                            color = FDColors.TextSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .background(if (FDColors.isDark) Color(0xFF121214) else Color(0xFFF8FAFC))
                                ) {
                                    items(itemsPedido, key = { it.producto.id }) { (prod, cant, subtotalItem) ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = EstiloApple.fondoTarjeta,
                                            border = BorderStroke(1.dp, FDColors.Border),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                // Icono Clínico Universal Neutro
                                                Box(
                                                    modifier = Modifier
                                                        .size(32.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(if (FDColors.isDark) Color(0xFF27272A) else Color(0xFFF1F5F9)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Medication,
                                                        contentDescription = null,
                                                        tint = if (FDColors.isDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }

                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = prod.name,
                                                        style = EstiloApple.cuerpo.copy(
                                                            fontSize = 13.5.sp,
                                                            fontWeight = FontWeight.SemiBold
                                                        ),
                                                        color = FDColors.TextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = if (prod.purchasePrice > 0.0) {
                                                            "$cant ${prod.empaque.ifBlank { "Und" }} × $simboloMoneda ${String.format(Locale.US, "%.2f", prod.purchasePrice)}"
                                                        } else {
                                                            "$cant ${prod.empaque.ifBlank { "Und" }} · sin precio"
                                                        },
                                                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                                        color = FDColors.TextTertiary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )

                                                    val lineaAportes = remember(contribuidoresProv[prod.id], miUsuarioKey, ahoraTik) {
                                                        lineaAportesProd(contribuidoresProv[prod.id].orEmpty(), miUsuarioKey, ahoraTik)
                                                    }
                                                    if (lineaAportes.isNotBlank()) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                        ) {
                                                            Icon(
                                                                Icons.Default.Person,
                                                                contentDescription = null,
                                                                tint = FDColors.TextTertiary.copy(alpha = 0.7f),
                                                                modifier = Modifier.size(10.dp)
                                                            )
                                                            Text(
                                                                text = lineaAportes,
                                                                style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                                                                color = FDColors.TextTertiary,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }

                                                Column(
                                                    horizontalAlignment = Alignment.End,
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(
                                                        text = "$simboloMoneda ${String.format(Locale.US, "%.2f", subtotalItem)}",
                                                        style = EstiloApple.cuerpo.copy(
                                                            fontSize = 13.5.sp,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = FDColors.TextPrimary,
                                                        maxLines = 1
                                                    )
                                                    ControlCantidadApple(
                                                        cantidad = cant,
                                                        onRestar = {
                                                            if (esSinProveedor || prod.id in idsProductosAfiliados) {
                                                                onModificarCantidad(prod, -1)
                                                            } else {
                                                                onModificarCantidadPedido(prod, -1)
                                                            }
                                                        },
                                                        onSumar = {
                                                            if (esSinProveedor || prod.id in idsProductosAfiliados) {
                                                                onModificarCantidad(prod, 1)
                                                            } else {
                                                                onModificarCantidadPedido(prod, 1)
                                                            }
                                                        },
                                                        habilitado = !bloqueoCatalogo
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // ── Pie del Carrito tipo Checkout ──
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(EstiloApple.fondoTarjeta)
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SeparadorFino()

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Total estimado",
                                            style = EstiloApple.cuerpo.copy(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = FDColors.TextSecondary
                                        )
                                        Text(
                                            text = "Costo base del inventario · Se confirma en recepción",
                                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                                            color = FDColors.TextTertiary
                                        )
                                    }

                                    Text(
                                        text = if (itemsSinPrecio > 0) {
                                            "$simboloMoneda ${String.format(Locale.US, "%.2f", subtotal)} (parcial)"
                                        } else {
                                            "$simboloMoneda ${String.format(Locale.US, "%.2f", subtotal)}"
                                        },
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-0.4).sp
                                        ),
                                        color = if (itemsSinPrecio > 0) EstiloApple.ambar else FDColors.TextPrimary
                                    )
                                }

                                if (itemsSinPrecio > 0) {
                                    Text(
                                        text = if (itemsSinPrecio == 1) {
                                            "1 producto no tiene precio de compra: el subtotal es parcial y su costo se confirma al recibir."
                                        } else {
                                            "$itemsSinPrecio productos no tienen precio de compra: el subtotal es parcial y su costo se confirma al recibir."
                                        },
                                        style = EstiloApple.auxiliar.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = EstiloApple.ambar
                                    )
                                }

                                val montoMinimo = fichaProveedor?.montoMinimoPedido ?: 0.0
                                if (montoMinimo > 0 && subtotal > 0 && subtotal < montoMinimo) {
                                    Text(
                                        text = "Este pedido no llega al mínimo de despacho del proveedor ($simboloMoneda ${String.format(Locale.US, "%.2f", montoMinimo)}). Faltan $simboloMoneda ${String.format(Locale.US, "%.2f", montoMinimo - subtotal)}.",
                                        style = EstiloApple.auxiliar.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = EstiloApple.ambar
                                    )
                                }

                                val proveedorArchivado = fichaProveedor?.activo == false
                                val proveedorValido = !esSinProveedor &&
                                    proveedorNombre.isNotBlank() &&
                                    !proveedorNombre.equals("SIN PROVEEDOR", ignoreCase = true) &&
                                    !proveedorNombre.equals("Sin proveedor asignado", ignoreCase = true) &&
                                    !proveedorArchivado &&
                                    pedidoParaEnviar != null &&
                                    pedidoParaEnviar.proveedorId.isNotBlank() &&
                                    pedidoParaEnviar.proveedorId != "SIN_PROVEEDOR"

                                val puedeEnviar = idsHuerfanos.isEmpty() && puedeEnviarPedido(
                                    tieneItems = itemsPedido.isNotEmpty(),
                                    enviandoPedido = enviandoPedido,
                                    tieneTrabajoPendiente = tieneTrabajoPendiente,
                                    proveedorValido = proveedorValido
                                )
                                val puedeElegirProveedor = esSinProveedor &&
                                    itemsPedido.isNotEmpty() &&
                                    idsHuerfanos.isEmpty() &&
                                    !enviandoPedido &&
                                    !tieneTrabajoPendiente

                                if (proveedorArchivado) {
                                    Text(
                                        text = "Este proveedor está archivado: no admite pedidos nuevos. Reactívalo desde Proveedores para poder pedirle.",
                                        style = EstiloApple.auxiliar.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = EstiloApple.ambar
                                    )
                                } else if (!esSinProveedor && !proveedorValido && itemsPedido.isNotEmpty()) {
                                    Text(
                                        text = "Asigna un proveedor a cada producto para poder pedirlo.",
                                        style = EstiloApple.auxiliar.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = EstiloApple.ambar
                                    )
                                }
                                if (idsHuerfanos.isNotEmpty()) {
                                    Text(
                                        text = "Quita las líneas sin inventario para poder enviar el pedido.",
                                        style = EstiloApple.auxiliar.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = EstiloApple.ambar
                                    )
                                }

                                val accionHabilitada = if (esSinProveedor) {
                                    puedeElegirProveedor
                                } else {
                                    puedeEnviar && !clicEnviado
                                }

                                Button(
                                    onClick = {
                                        if (esSinProveedor) {
                                            if (puedeElegirProveedor) {
                                                focusManager.clearFocus()
                                                keyboardController?.hide()
                                                onElegirProveedorParaPedido()
                                            }
                                        } else if (!clicEnviado && puedeEnviar) {
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                            clicEnviado = true
                                            pedidoParaEnviar?.let(onRealizarPedido)
                                        }
                                    },
                                    enabled = accionHabilitada,
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EstiloApple.acento,
                                        disabledContainerColor = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE2E8F0),
                                        contentColor = Color.White,
                                        disabledContentColor = FDColors.TextTertiary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                ) {
                                    if (!esSinProveedor && enviandoPedido) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = Color.White
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Enviando pedido…",
                                            style = EstiloApple.cuerpo.copy(
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.LocalShipping,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = when {
                                                tieneTrabajoPendiente -> "Esperando cambios…"
                                                esSinProveedor -> "Elegir proveedor y pedir"
                                                ordenEnCamino != null -> "Sumar a la orden ${ordenEnCamino.numeroOrden}"
                                                else -> "Enviar pedido al proveedor"
                                            },
                                            style = EstiloApple.cuerpo.copy(
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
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

    if (confirmarVaciado) {
        AlertaApple(
            titulo = "¿Vaciar el pedido?",
            mensaje = "Se quitarán todos los productos del pedido compartido de $proveedorNombre, incluidos los que agregaron tus compañeros desde otras tablets. Esta acción no se puede deshacer.",
            textoPrimario = "Vaciar pedido",
            onPrimario = {
                confirmarVaciado = false
                onLimpiarPedido()
            },
            icono = Icons.Default.DeleteOutline,
            colorIcono = EstiloApple.rojo,
            textoSecundario = "Cancelar",
            onSecundario = { confirmarVaciado = false },
            destructiva = true
        )
    }
}

/**
 * Banner informativo que alerta sobre una orden de reposición abierta en camino para el proveedor.
 *
 * @param ordenEnCamino Datos de la orden abierta actualmente en camino.
 * @param s Medidas adaptativas para espaciados y radios.
 */
@Composable
private fun BannerOrdenEnCaminoDetalle(
    ordenEnCamino: PedidoCompra,
    s: MedidaAdaptativa
) {
    AvisoApple(
        icono = Icons.Default.LocalShipping,
        colorIcono = EstiloApple.acento,
        titulo = "Orden ${ordenEnCamino.numeroOrden} en camino",
        texto = "Este proveedor ya tiene ${ordenEnCamino.items.size} productos (${ordenEnCamino.totalUnidades} unidades) en camino. Lo que agregues aquí se suma a esa orden.",
        modifier = Modifier.padding(top = s.gapSmall)
    )
}

/**
 * Banner de advertencia y bloqueo visual mostrado mientras se realiza el envío del pedido al proveedor.
 *
 * @param s Medidas adaptativas para espaciados y radios.
 */
@Composable
private fun BannerEnviandoPedidoDetalle(
    s: MedidaAdaptativa
) {
    Surface(
        color = EstiloApple.ambar.copy(alpha = 0.10f),
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = s.gapSmall)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = EstiloApple.ambar
            )
            Text(
                text = "Enviando el pedido al proveedor… El carrito queda bloqueado hasta confirmar.",
                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                color = FDColors.TextSecondary
            )
        }
    }
}
