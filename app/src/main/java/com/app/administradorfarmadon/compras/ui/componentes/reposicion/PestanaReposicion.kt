package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import com.app.administradorfarmadon.compras.modelo.*
import com.app.administradorfarmadon.compras.logica.MaquinaEstadosPedido
import com.app.administradorfarmadon.compras.logica.agregarCarrosPlaceholder
import com.app.administradorfarmadon.compras.logica.carritoMostradoDeFicha
import com.app.administradorfarmadon.compras.logica.claveLocalProveedor
import com.app.administradorfarmadon.compras.logica.clavesCarritoGrupo
import com.app.administradorfarmadon.compras.logica.esProveedorPlaceholder
import com.app.administradorfarmadon.compras.logica.filtrarGruposDirectorio
import com.app.administradorfarmadon.compras.logica.productosDelCarrito
import com.app.administradorfarmadon.compras.logica.resolverProveedorConAviso
import com.app.administradorfarmadon.compras.logica.resolverProveedorUnico
import com.app.administradorfarmadon.compras.logica.resumirCarritoProveedor
import com.app.administradorfarmadon.compras.ui.componentes.reposicion.*
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct

/**
 * Pestaña Reposición — raíz delgada.
 * Decide entre dos vistas:
 *  - Directorio de proveedores + panel de pedidos en camino (dos columnas).
 *  - Detalle del proveedor elegido (workspace con catálogo y carrito).
 * "REALIZAR PEDIDO" envía directo: sin pantallas intermedias; el resultado
 * (éxito o error real) llega desde el ViewModel.
 *
 * El grupo "Sin Proveedor" es un pedido más: se arman las cantidades y al final
 * se elige un proveedor real para todo el carrito, con opción de guardarlo como
 * habitual. Nunca se autogenera un proveedor.
 */
@Composable
fun PestanaReposicion(
    productosAgrupadosPorProveedor: Map<String, List<PharmProduct>>,
    pedidosActivos: List<PedidoProveedor>,
    pedidosAbiertos: List<PedidoCompra> = emptyList(),
    proveedores: List<Proveedor> = emptyList(),
    pedidosPorProveedor: Map<String, Map<String, Int>>,
    contribuidoresCarrito: Map<String, Map<String, Map<String, AporteCarrito>>> = emptyMap(),
    enviandoPedido: Boolean = false,
    generacionContexto: Int = 0,
    onModificarCantidadProducto: (PharmProduct, Int) -> Unit,
    onModificarCantidadEnCarrito: (String, String, Int) -> Unit = { _, _, _ -> },
    onRealizarPedido: (PedidoProveedor) -> Unit = {},
    onLimpiarPedidoProveedor: (String) -> Unit,
    onQuitarProductoDelCarrito: (String, String) -> Unit = { _, _ -> },
    onMoverPedidoSinProveedor: (Proveedor, Boolean, ((Result<Unit>) -> Unit)?) -> Unit = { _, _, _ -> },
    onCrearProveedor: () -> Unit = {},
    enCaminoPorProducto: Map<String, ProductoEnCamino> = emptyMap(),
    productoPendienteConfirmar: PharmProduct? = null,
    cantidadExtraPropuesta: Int = 0,
    onConfirmarAdicionExtra: () -> Unit = {},
    onDescartarAdicionExtra: () -> Unit = {},
    onVincularProducto: (PharmProduct, Proveedor, Int, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onRecibirMercaderia: (PedidoCompra) -> Unit = {},
    onCerrarConAjuste: (PedidoCompra, ((Boolean, String) -> Unit)?) -> Unit = { _, _ -> },
    onCancelarPedido: (String, ((Boolean, String) -> Unit)?) -> Unit = { _, _ -> },
    onDescartarFaltantes: (PedidoCompra, List<String>, (Boolean, String) -> Unit) -> Unit = { _, _, _ -> },
    anexandoFactura: Boolean = false,
    errorAnexarFactura: String? = null,
    onAnexarFactura: (
        pedidoId: String,
        numeroFactura: String,
        monto: Double,
        condicion: String,
        vencimiento: String,
        emision: String,
        metodoPago: String,
        numeroComprobante: String,
        causaDiferencia: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    listaState: LazyListState = LazyListState(),
    /**
     * El catálogo base todavía no respondió del servidor. Con esto la columna
     * izquierda declara "cargando" con verdad y nunca un vacío falso (R3).
     */
    catalogoCargando: Boolean = true,
    /** Causa real del fallo al cargar el catálogo (solo de esta escucha, no de otras). */
    catalogoError: String? = null,
    /** Carga/error propios de la escucha de "En camino" (no se confunden con otros fallos). */
    pedidosCargando: Boolean = true,
    pedidosError: String? = null,
    /** El servidor confirmó que hay más órdenes abiertas que las cargadas. */
    hayMasAbiertos: Boolean = false,
    /** Ampliación de la ventana de "En camino" en curso. */
    cargandoMasAbiertos: Boolean = false,
    /** Causa real del último fallo al ampliar la ventana (se muestra al pie). */
    errorMasAbiertos: String? = null,
    onCargarMasPedidos: () -> Unit = {},
    envioExitosoProveedor: String? = null,
    unidadesExitoEnvio: Int = 0,
    envioExitosoNumeroOrden: String? = null,
    envioExitosoEstado: String? = null,
    proveedoresConTrabajoPendiente: Set<String> = emptySet(),
    onReintentar: () -> Unit = {},
    onProveedorAbiertoChange: (Boolean) -> Unit = {},
    onProveedorSeleccionadoChange: (String?) -> Unit = {},
    simboloMoneda: String = "",
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()

    // Navegación local de la pestaña: qué proveedor está abierto y qué búsqueda se usa.
    // Sin filtros por pestaña: una sola lista de proveedores (incluye SIN PROVEEDOR como fila).
    // La generación de contexto como clave resetea estos estados al cambiar de sucursal:
    // un diálogo de la sede anterior no debe sobrevivir sobre datos de la sede nueva.
    var proveedorAbierto by rememberSaveable(generacionContexto) { mutableStateOf<String?>(null) }
    var busquedaProducto by rememberSaveable(generacionContexto) { mutableStateOf("") }
    // Selector del proveedor para el pedido armado sin proveedor.
    var elegirProveedorPedido by rememberSaveable(generacionContexto) { mutableStateOf(false) }
    var moviendoPedidoSinProveedor by remember { mutableStateOf(false) }
    var errorMoverPedido by remember { mutableStateOf<String?>(null) }
    // Celebración del envío: el panel derecho muestra el éxito 2 segundos y se
    // cierra solo (sin toast). Vive solo en la composición: si se sale antes,
    // al volver se celebra lo pendiente una vez y se consume.
    var exitoMostrado by remember { mutableStateOf(false) }

    // La pantalla afina: con pedido abierto las pestañas se ocultan, al volver
    // reaparecen. Al desmontar (cambio de pestaña) siempre se liberan.
    LaunchedEffect(proveedorAbierto) {
        onProveedorAbiertoChange(proveedorAbierto != null)
        onProveedorSeleccionadoChange(proveedorAbierto)
    }
    DisposableEffect(Unit) {
        onDispose {
            onProveedorAbiertoChange(false)
            onProveedorSeleccionadoChange(null)
        }
    }

    // Resumen del pedido sin proveedor para el selector final y su confirmación.
    val productosSinProveedor = remember(productosAgrupadosPorProveedor) {
        productosAgrupadosPorProveedor.entries
            .filter { esProveedorPlaceholder(it.key) }
            .flatMap { it.value }
            .distinctBy { it.id }
    }
    val carroSinProveedor = remember(pedidosPorProveedor) {
        agregarCarrosPlaceholder(pedidosPorProveedor)
    }
    val resumenSinProveedor = remember(productosSinProveedor, carroSinProveedor) {
        resumirCarritoProveedor(productosSinProveedor, carroSinProveedor)
    }

    val focusManagerRepo = LocalFocusManager.current
    val keyboardControllerRepo = LocalSoftwareKeyboardController.current
    val densityRepo = LocalDensity.current
    val isKeyboardVisibleRepo =
        androidx.compose.foundation.layout.WindowInsets.ime.getBottom(densityRepo) > 0

    val hayAlgoQueCerrarRepo = isKeyboardVisibleRepo ||
        productoPendienteConfirmar != null ||
        (proveedorAbierto != null && !exitoMostrado && !enviandoPedido)

    BackHandler(enabled = hayAlgoQueCerrarRepo) {
        when {
            isKeyboardVisibleRepo -> {
                keyboardControllerRepo?.hide()
                focusManagerRepo.clearFocus(force = true)
            }

            productoPendienteConfirmar != null -> onDescartarAdicionExtra()
            // Durante la celebración o el envío en vuelo no se sale a medias.
            proveedorAbierto != null -> if (!exitoMostrado && !enviandoPedido) proveedorAbierto = null
        }
    }

    // Escudo anti doble pedido
    productoPendienteConfirmar?.let { prod ->
        DialogoAntiDoblePedido(
            prod = prod,
            info = enCaminoPorProducto[prod.id],
            cantidadExtraPropuesta = cantidadExtraPropuesta,
            onConfirmar = onConfirmarAdicionExtra,
            onDescartar = onDescartarAdicionExtra
        )
    }

    // El detalle celebra el éxito en su panel derecho con una animación local.
    // NO se consume el evento aquí: el banner global de ComprasScreen muestra el
    // resultado y la persona lo cierra con ENTENDIDO cuando realmente lo leyó.
    LaunchedEffect(envioExitosoProveedor) {
        if (envioExitosoProveedor == null) {
            // Si el evento se limpió (ENTENDIDO, cambio de sede), liberar la animación
            // para no bloquear onVolver ni onModificarCantidad.
            exitoMostrado = false
            return@LaunchedEffect
        }
        val prov = envioExitosoProveedor
        val abierto = proveedorAbierto
        val coincide = if (abierto == null) false else {
            val esSinProv = esProveedorPlaceholder(abierto)
            if (esSinProv) {
                esProveedorPlaceholder(prov)
            } else {
                val ficha = resolverProveedorConAviso(
                    id = abierto,
                    ruc = abierto,
                    nombre = abierto,
                    proveedores = proveedores
                ).first
                abierto == prov ||
                    (ficha != null && (ficha.id == prov || ficha.nombre.equals(prov, ignoreCase = true)))
            }
        }
        if (coincide) {
            exitoMostrado = true
            kotlinx.coroutines.delay(2000)
            exitoMostrado = false
            if (proveedorAbierto == abierto) {
                proveedorAbierto = null
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        BoxWithConstraints(
                modifier = Modifier.fillMaxSize()
            ) {
                val totalWidth = maxWidth
                val isPantallaGrande = totalWidth >= 960.dp
                val isPantallaMediana = totalWidth in 720.dp..959.dp

                val paddingHorizontal =
                    if (isPantallaGrande) 24.dp else if (isPantallaMediana) 16.dp else 12.dp
                val paddingVertical = if (isPantallaGrande) 16.dp else 12.dp
                val espacioEntreColumnas = if (isPantallaGrande) 20.dp else 12.dp
                val paddingTarjeta = if (isPantallaGrande) 18.dp else 14.dp

                // Directorio: una sola lista. La búsqueda encuentra proveedores
                // (nombre, RUC, contacto) y productos; los capítulos que coinciden
                // por ficha se conservan completos para poder abrirlos y pedir.
                // Un proveedor puede tener un pedido armado sin tener catálogo
                // propio (productos que se dejan sin proveedor habitual). Debe
                // seguir apareciendo en el directorio para poder abrirlo y enviar.
                val gruposConPedido = remember(
                    productosAgrupadosPorProveedor,
                    pedidosPorProveedor,
                    proveedores
                ) {
                    val base = productosAgrupadosPorProveedor.toMutableMap()
                    pedidosPorProveedor.forEach { (clave, carro) ->
                        val tieneUnidades = carro.any { it.value > 0 }
                        if (clave !in base && tieneUnidades && !esProveedorPlaceholder(clave)) {
                            val ficha = resolverProveedorUnico(
                                id = clave,
                                ruc = clave,
                                nombre = clave,
                                proveedores = proveedores
                            )
                            if (ficha != null && ficha.activo) {
                                base[clave] = emptyList()
                            }
                        }
                    }
                    base.toMap()
                }
                val gruposFiltrados = remember(
                    gruposConPedido,
                    busquedaProducto,
                    proveedores
                ) {
                    filtrarGruposDirectorio(
                        grupos = gruposConPedido,
                        busqueda = busquedaProducto,
                        proveedores = proveedores
                    )
                }
                val productosGlobales = remember(productosAgrupadosPorProveedor) {
                    productosAgrupadosPorProveedor.values.flatten().distinctBy { it.id }
                }

                val listaStatePedidos = rememberLazyListState()

                val pedidosEnCaminoList = remember(pedidosAbiertos) {
                    pedidosAbiertos.filter { MaquinaEstadosPedido.perteneceAEnCamino(it.estado) }
                }
                val cantPedidosEnCamino = pedidosEnCaminoList.size
                val montoTotalComprometido = remember(pedidosEnCaminoList) {
                    pedidosEnCaminoList.sumOf { it.totalInversion }
                }
                // R7 & F3: "Sin proveedor" es un grupo de productos huérfanos, no un proveedor.
                // Solo se cuentan los proveedores reales del catálogo.
                val cantProveedoresReales = remember(gruposConPedido) {
                    gruposConPedido.keys.count { !esProveedorPlaceholder(it) }
                }
                val cantSinAfiliar = productosSinProveedor.size

                // Detección simétrica de scroll: deslizar en CUALQUIERA de las dos listas
                // contrae la cabecera suavemente para dar máxima altura útil a las columnas.
                // Al volver al tope superior (0), se expande de nuevo con suavidad.
                val algunPanelConScroll by remember {
                    derivedStateOf {
                        (listaState.firstVisibleItemIndex > 0 || listaState.firstVisibleItemScrollOffset > 30) ||
                        (listaStatePedidos.firstVisibleItemIndex > 0 || listaStatePedidos.firstVisibleItemScrollOffset > 30)
                    }
                }
                val mostrarResumen = !algunPanelConScroll && proveedorAbierto == null

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = paddingHorizontal,
                            end = paddingHorizontal,
                            top = if (proveedorAbierto != null) 0.dp else paddingVertical,
                            bottom = paddingVertical
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AnimatedVisibility(
                        visible = mostrarResumen,
                        enter = expandVertically(animationSpec = tween(220)) + fadeIn(animationSpec = tween(180)),
                        exit = shrinkVertically(animationSpec = tween(220)) + fadeOut(animationSpec = tween(180))
                    ) {
                        FranjaResumenReposicion(
                            cantPedidosEnCamino = cantPedidosEnCamino,
                            montoComprometido = montoTotalComprometido,
                            simboloMoneda = simboloMoneda,
                            cantProveedores = cantProveedoresReales,
                            cantSinAfiliar = cantSinAfiliar
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(espacioEntreColumnas)
                    ) {
                    if (proveedorAbierto != null) {
                        val claveAbierta = proveedorAbierto ?: return@Row
                        val esSinProveedorAbierto = esProveedorPlaceholder(claveAbierta)
                        val (fichaAbierta, _) = if (esSinProveedorAbierto) Pair(null, null) else {
                            resolverProveedorConAviso(
                                id = claveAbierta,
                                ruc = claveAbierta,
                                nombre = claveAbierta,
                                proveedores = proveedores
                            )
                        }
                        val nombreVisible = if (esSinProveedorAbierto) "Sin Proveedor" else (fichaAbierta?.nombre?.takeIf { it.isNotBlank() } ?: claveAbierta)
                        val carroAbierto = if (esSinProveedorAbierto) {
                            agregarCarrosPlaceholder(pedidosPorProveedor)
                        } else {
                            carritoMostradoDeFicha(
                                claves = clavesCarritoGrupo(claveAbierta, fichaAbierta),
                                pedidosPorProveedor = pedidosPorProveedor,
                                ficha = fichaAbierta,
                                proveedores = proveedores
                            )
                        }

                        val targetProvId = (fichaAbierta?.id ?: claveAbierta).trim().takeIf {
                            it.isNotBlank() && !esProveedorPlaceholder(it)
                        }
                        val targetProvNombre = (fichaAbierta?.nombre ?: claveAbierta).trim()

                        val coincideProveedorOrden = remember(esSinProveedorAbierto, targetProvId, targetProvNombre) {
                            { provIdDoc: String, provNombreDoc: String ->
                                if (esSinProveedorAbierto) {
                                    esProveedorPlaceholder(provNombreDoc)
                                } else {
                                    when {
                                        targetProvId != null && provIdDoc.isNotBlank() -> provIdDoc == targetProvId
                                        targetProvId != null && provIdDoc.isBlank() -> false
                                        else -> provNombreDoc.isNotBlank() && provNombreDoc.equals(targetProvNombre, ignoreCase = true)
                                    }
                                }
                            }
                        }

                        Box(modifier = Modifier.fillMaxSize()) {
                            // Catálogo propio del proveedor abierto.
                            val productosBase = remember(claveAbierta, productosAgrupadosPorProveedor) {
                                if (esSinProveedorAbierto) {
                                    productosAgrupadosPorProveedor.entries
                                        .filter { esProveedorPlaceholder(it.key) }
                                        .flatMap { it.value }
                                } else {
                                    productosAgrupadosPorProveedor[claveAbierta]
                                        ?: (fichaAbierta?.id?.let { productosAgrupadosPorProveedor[it] })
                                        ?: (fichaAbierta?.nombre?.let { productosAgrupadosPorProveedor[it] })
                                        ?: emptyList()
                                }
                            }
                            // El catálogo visible suma las líneas que están en el carrito
                            // aunque el producto no tenga este proveedor como habitual:
                            // así se pueden ajustar cantidades antes de enviar.
                            val productosDetalle = remember(productosBase, productosGlobales, carroAbierto) {
                                val enPedido = productosDelCarrito(
                                    catalogoProveedor = productosBase,
                                    catalogoGlobal = productosGlobales.ifEmpty { productosBase },
                                    carro = carroAbierto
                                )
                                (productosBase + enPedido).distinctBy { it.id }
                            }
                            val idsAfiliados = remember(productosBase) {
                                productosBase.mapTo(HashSet()) { it.id }
                            }
                            ReposicionDetalleProveedor(
                                proveedorNombre = nombreVisible,
                                productos = productosDetalle,
                                productosGlobales = productosGlobales,
                                idsProductosAfiliados = idsAfiliados,
                                carroProv = carroAbierto,
                                enCaminoPorProducto = enCaminoPorProducto,
                                proveedores = proveedores,
                                simboloMoneda = simboloMoneda,
                                esSinProveedor = esSinProveedorAbierto,
                                pedidoActivo = remember(pedidosActivos, coincideProveedorOrden) {
                                    pedidosActivos.firstOrNull { p ->
                                        coincideProveedorOrden(p.proveedorId, p.proveedorNombre)
                                    }
                                },
                                enviandoPedido = enviandoPedido,
                                s = s,
                                ordenEnCamino = remember(pedidosAbiertos, coincideProveedorOrden) {
                                    pedidosAbiertos
                                        .filter { orden ->
                                            coincideProveedorOrden(orden.proveedorId, orden.proveedorNombre) &&
                                                MaquinaEstadosPedido.perteneceAEnCamino(orden.estado)
                                        }
                                        .maxByOrNull { it.fechaEmisionMs }
                                },
                                contribuidoresProv = if (esSinProveedorAbierto) {
                                    contribuidoresCarrito["Sin Proveedor"].orEmpty()
                                } else {
                                    clavesCarritoGrupo(claveAbierta, fichaAbierta)
                                        .firstNotNullOfOrNull { contribuidoresCarrito[it] }
                                        .orEmpty()
                                },
                                mostrarExitoEnvio = exitoMostrado,
                                unidadesExito = unidadesExitoEnvio,
                                numeroOrdenExito = envioExitosoNumeroOrden,
                                estadoExito = envioExitosoEstado.orEmpty().ifBlank { "estado no confirmado" },
                                tieneTrabajoPendiente = proveedoresConTrabajoPendiente.any { prov ->
                                    prov == claveAbierta || prov == fichaAbierta?.id || prov.equals(fichaAbierta?.nombre ?: claveAbierta, ignoreCase = true)
                                },
                                onVolver = { if (!exitoMostrado && !enviandoPedido) proveedorAbierto = null },
                                onModificarCantidad = { prod, delta ->
                                    if (!exitoMostrado) onModificarCantidadProducto(prod, delta)
                                },
                                onLimpiarPedido = {
                                    if (!exitoMostrado) {
                                        // R1: usar clave canónica (id si existe, nombre si no).
                                        val claveCola = if (esSinProveedorAbierto) "Sin Proveedor" else {
                                            claveLocalProveedor(fichaAbierta?.id ?: "", fichaAbierta?.nombre ?: claveAbierta)
                                        }
                                        onLimpiarPedidoProveedor(claveCola)
                                    }
                                },
                                onQuitarProductoCarrito = { prodId ->
                                    if (!exitoMostrado) {
                                        val claveCola = if (esSinProveedorAbierto) "Sin Proveedor" else {
                                            claveLocalProveedor(fichaAbierta?.id ?: "", fichaAbierta?.nombre ?: claveAbierta)
                                        }
                                        onQuitarProductoDelCarrito(claveCola, prodId)
                                    }
                                },
                                onRealizarPedido = { pedido ->
                                    // El panel NO se cierra aquí: celebra 2 s y se cierra
                                    // solo cuando el envío termina con éxito. Si falla,
                                    // la persona queda donde estaba para reintentar.
                                    if (!exitoMostrado) onRealizarPedido(pedido)
                                },
                                onElegirProveedorParaPedido = {
                                    if (!exitoMostrado && !enviandoPedido) {
                                        errorMoverPedido = null
                                        elegirProveedorPedido = true
                                    }
                                },
                                onModificarCantidadPedido = { prod, delta ->
                                    if (!exitoMostrado) {
                                        onModificarCantidadEnCarrito(claveAbierta, prod.id, delta)
                                    }
                                },
                                onVincular = if (exitoMostrado) null else onVincularProducto
                            )
                        }
                    } else {
                        // ── Columna izquierda: directorio de proveedores y productos ──
                        // MITAD Y MITAD: los dos paneles miden lo mismo y viven en
                        // superficies separadas. El reparto desigual (58/42) hacía
                        // pensar que el directorio era "lo importante" y el panel
                        // de pedidos un resto.
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            // La tarjeta del directorio se dibuja desde el primer
                            // fotograma: mientras el catálogo llega se ve el mismo
                            // panel con su esqueleto y el contenido entra con un
                            // fundido. Antes esta columna no tenía tarjeta: el panel
                            // izquierdo aparecía un segundo después que el derecho,
                            // de golpe y sin aviso (R18, R22).
                            val proveedoresActivos = remember(proveedores) { proveedores.filter { it.activo } }
                            Crossfade(
                                targetState = productosAgrupadosPorProveedor.isNotEmpty(),
                                animationSpec = tween(220),
                                label = "directorioReposicion"
                            ) { catalogoListo ->
                                if (catalogoListo) {
                                    ReposicionDirectorio(
                                        gruposFiltrados = gruposFiltrados,
                                        pedidosPorProveedor = pedidosPorProveedor,
                                        simboloMoneda = simboloMoneda,
                                        busquedaProducto = busquedaProducto,
                                        s = s,
                                        listaState = listaState,
                                        onCambiarBusqueda = { busquedaProducto = it },
                                        onAbrirProveedor = { proveedorAbierto = it },
                                        proveedores = proveedoresActivos,
                                        gruposCompletos = productosAgrupadosPorProveedor,
                                        productosGlobales = productosGlobales
                                    )
                                } else {
                                    PanelDirectorioEnEspera(
                                        cargando = catalogoCargando,
                                        error = catalogoError,
                                        cantProveedores = proveedoresActivos.size
                                    )
                                }
                            }
                        }

                        // ── Columna derecha: pedidos en camino por recibir ──
                        // El mismo ancho que el directorio: son dos paneles
                        // independientes, no uno principal y uno secundario.
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            ReposicionPanelPedidos(
                                pedidosAbiertos = pedidosAbiertos,
                                simboloMoneda = simboloMoneda,
                                s = s,
                                listaState = listaStatePedidos,
                                paddingTarjeta = paddingTarjeta,
                                pedidosCargando = pedidosCargando,
                                pedidosError = pedidosError,
                                hayMasAbiertos = hayMasAbiertos,
                                cargandoMasAbiertos = cargandoMasAbiertos,
                                errorMasAbiertos = errorMasAbiertos,
                                onCargarMas = onCargarMasPedidos,
                                onReintentar = onReintentar,
                                onRecibirMercaderia = onRecibirMercaderia,
                                onCerrarConAjuste = onCerrarConAjuste,
                                onCancelarPedido = onCancelarPedido,
                                onDescartarFaltantes = onDescartarFaltantes,
                                anexandoFactura = anexandoFactura,
                                errorAnexarFactura = errorAnexarFactura,
                                onAnexarFactura = onAnexarFactura
                            )
                        }
                    }
                }
            }
        }

    if (elegirProveedorPedido) {
        DialogoElegirProveedorPedido(
            proveedores = proveedores,
            simboloMoneda = simboloMoneda,
            unidades = resumenSinProveedor.unidades,
            productos = resumenSinProveedor.items.size,
            subtotal = resumenSinProveedor.subtotal,
            guardando = moviendoPedidoSinProveedor,
            error = errorMoverPedido,
            onConfirmar = { proveedor, guardarComoHabitual ->
                moviendoPedidoSinProveedor = true
                errorMoverPedido = null
                onMoverPedidoSinProveedor(proveedor, guardarComoHabitual) { resultado ->
                    moviendoPedidoSinProveedor = false
                    resultado
                        .onSuccess {
                            elegirProveedorPedido = false
                            proveedorAbierto = proveedor.id.ifBlank { proveedor.nombre }
                        }
                        .onFailure { error ->
                            errorMoverPedido = error.message?.takeIf { it.isNotBlank() }
                                ?: "No se pudo pasar el pedido."
                        }
                }
            },
            onCrearProveedor = onCrearProveedor,
            onDismiss = {
                if (!moviendoPedidoSinProveedor) {
                    elegirProveedorPedido = false
                    errorMoverPedido = null
                }
            }
        )
    }
}
}

/**
 * Franja ejecutiva minimalista de métricas de reposición y despacho.
 * Limpia, desahogada y con tipografía legible a distancia.
 * Se contrae suavemente al deslizar cualquiera de los dos paneles hacia abajo.
 */
@Composable
private fun FranjaResumenReposicion(
    cantPedidosEnCamino: Int,
    montoComprometido: Double,
    simboloMoneda: String,
    cantProveedores: Int,
    cantSinAfiliar: Int = 0,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Métrica 1: En camino por recibir
        Surface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
            shadowElevation = if (FDColors.isDark) 0.dp else 1.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (FDColors.isDark) Color(0xFF0C4A6E).copy(alpha = 0.5f) else Color(0xFFE0F2FE)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalShipping,
                        contentDescription = null,
                        tint = if (FDColors.isDark) Color(0xFF38BDF8) else Color(0xFF0369A1),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "En camino por recibir",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                        color = EstiloApple.textoSecundario
                    )
                    Text(
                        text = if (cantPedidosEnCamino == 1) {
                            "1 pedido · $simboloMoneda ${String.format(Locale.US, "%.2f", montoComprometido)}"
                        } else {
                            "$cantPedidosEnCamino pedidos · $simboloMoneda ${String.format(Locale.US, "%.2f", montoComprometido)}"
                        },
                        style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
                        color = EstiloApple.textoTitulo
                    )
                }
            }
        }

        // Métrica 2: Proveedores en catálogo / Por reponer
        Surface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
            shadowElevation = if (FDColors.isDark) 0.dp else 1.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (FDColors.isDark) Color(0xFF78350F).copy(alpha = 0.5f) else Color(0xFFFEF3C7)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Inventory2,
                        contentDescription = null,
                        tint = if (FDColors.isDark) Color(0xFFFBBF24) else Color(0xFFB45309),
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "Por reponer",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                        color = EstiloApple.textoSecundario
                    )
                    val textoBaseProveedores = when (cantProveedores) {
                        1 -> "1 proveedor"
                        else -> "$cantProveedores proveedores"
                    }
                    val textoResumenProveedores = if (cantSinAfiliar > 0) {
                        "$textoBaseProveedores · $cantSinAfiliar sin afiliar"
                    } else {
                        "$textoBaseProveedores registrados"
                    }
                    Text(
                        text = textoResumenProveedores,
                        style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
                        color = EstiloApple.textoTitulo
                    )
                }
            }
        }
    }
}

/**
 * Tarjeta del directorio mientras el catálogo base no está disponible.
 *
 * Dibuja **la misma superficie** que [ReposicionDirectorio] (cabecera, pista del
 * buscador y filas) para que el panel izquierdo exista desde el primer fotograma.
 * Antes, mientras el catálogo cargaba, esta columna no dibujaba tarjeta: se veía
 * solo un texto suelto sobre el fondo y, al llegar los datos, la tarjeta aparecía
 * de golpe un segundo después que el panel derecho, sin animación ni aviso.
 *
 * Distingue los tres estados con verdad (R3): cargando (esqueleto animado),
 * error real (con su motivo) y vacío real (sin productos registrados).
 *
 * @param cargando true mientras la lectura del catálogo sigue en curso.
 * @param error Causa real del fallo de la carga del catálogo, si lo hay.
 * @param cantProveedores Proveedores activos ya conocidos para la cabecera.
 */
@Composable
private fun PanelDirectorioEnEspera(
    cargando: Boolean,
    error: String?,
    cantProveedores: Int
) {
    val pulso = rememberInfiniteTransition(label = "pulsoDirectorioEnEspera")
    val alfaEsqueleto by pulso.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "alfaEsqueletoDirectorio"
    )

    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(18.dp),
        color = EstiloApple.fondoPanel,
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        shadowElevation = if (FDColors.isDark) 0.dp else 1.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            CabeceraDirectorioEnEspera(cantProveedores = cantProveedores)
            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.4f), thickness = 1.dp)
            PistaBuscadorEnEspera()
            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.4f), thickness = 1.dp)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(EstiloApple.fondoLienzoInterior)
                    .padding(PaddingValues(12.dp)),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    cargando -> {
                        repeat(3) { EsqueletoFilaProveedor(alfa = alfaEsqueleto) }
                        Text(
                            text = "Cargando proveedores y productos…",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = EstiloApple.textoMuted,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }

                    error != null -> MensajeDirectorioEnEspera(
                        titulo = "No se pudo cargar el catálogo",
                        detalle = "Motivo real: $error. Usa el botón Reintentar de arriba."
                    )

                    else -> MensajeDirectorioEnEspera(
                        titulo = "Catálogo de productos vacío",
                        detalle = "No se encontraron productos registrados en el inventario. " +
                            "Al agregar productos y asignarles proveedor, se organizarán aquí."
                    )
                }
            }
        }
    }
}

/**
 * Cabecera de la tarjeta en espera, idéntica a la del directorio real para que el
 * panel no cambie de forma al llegar la lista. El contador solo se dibuja cuando
 * ya se conoce: nunca se muestra un "0 proveedores" que no es verdad (R3).
 */
@Composable
private fun CabeceraDirectorioEnEspera(cantProveedores: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoCabeceraPanel)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Proveedores",
                style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                color = EstiloApple.textoTitulo
            )
            if (cantProveedores > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE2E8F0))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "$cantProveedores",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                        color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF334155)
                    )
                }
            }
        }
        Text(
            text = "Scroll interno",
            style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
            color = EstiloApple.textoMuted
        )
    }
}

/**
 * Pista del buscador con la misma altura que la real: evita que la tarjeta salte
 * cuando entra la lista definitiva.
 */
@Composable
private fun PistaBuscadorEnEspera() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoPanel)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().height(42.dp),
            shape = RoundedCornerShape(12.dp),
            color = EstiloApple.fondoPista,
            border = BorderStroke(1.dp, EstiloApple.bordeTarjeta)
        ) {}
    }
}

/**
 * Fila-esqueleto de un proveedor: mismo alto y misma estructura que la tarjeta
 * real (avatar, dos líneas y pie) para que el cambio no mueva la pantalla.
 *
 * @param alfa Opacidad del pulso suave que indica que la pantalla está trabajando.
 */
@Composable
private fun EsqueletoFilaProveedor(alfa: Float) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(alfa),
        shape = RoundedCornerShape(14.dp),
        color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(EstiloApple.fondoPista)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(EstiloApple.fondoPista)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.8f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(EstiloApple.fondoPista)
                    )
                }
            }
            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.35f), thickness = 1.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .height(18.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(EstiloApple.fondoPista)
                )
                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(11.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(EstiloApple.fondoPista)
                )
            }
        }
    }
}

/**
 * Mensaje honesto dentro de la tarjeta del directorio: error real con su motivo o
 * vacío real cuando la carga terminó sin productos. Nunca se usa como sustituto de
 * "todavía no llegó la data" (R3, R28).
 *
 * @param titulo Titular en lenguaje simple.
 * @param detalle Explicación con el motivo real o el siguiente paso.
 */
@Composable
private fun MensajeDirectorioEnEspera(
    titulo: String,
    detalle: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = titulo,
            style = EstiloApple.cuerpo.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = detalle,
            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
            color = FDColors.TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}
