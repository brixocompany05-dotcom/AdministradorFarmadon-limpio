package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.demanda.modelo.DemandaPerdidaItem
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
import com.app.administradorfarmadon.compras.logica.tieneExpediente
import com.app.administradorfarmadon.compras.ui.componentes.reposicion.*
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PresentacionResumen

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
    onPrepararPedidoSugerido: () -> Unit = {},
    puedePrepararPedidoSugerido: Boolean = false,
    onModificarCantidadEnCarrito: (String, String, Int) -> Unit = { _, _, _ -> },
    onRealizarPedido: (PedidoProveedor) -> Unit = {},
    onLimpiarPedidoProveedor: (String) -> Unit,
    onQuitarProductoDelCarrito: (String, String) -> Unit = { _, _ -> },
    onMoverPedidoSinProveedor: (Proveedor, Boolean, ((Result<Unit>) -> Unit)?) -> Unit = { _, _, _ -> },
    onCrearProveedor: () -> Unit = {},
    enCaminoPorProducto: Map<String, ProductoEnCamino> = emptyMap(),
    onVincularProducto: (PharmProduct, Proveedor, Int, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onVincularProductosMasivo: ((List<String>, Proveedor, (Result<Unit>) -> Unit) -> Unit)? = null,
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
    presentacionesCarrito: Map<String, Map<String, SeleccionPresentacionCarrito>> = emptyMap(),
    onSeleccionarPresentacionCarrito: (String, String, String, PharmProduct, PresentacionResumen) -> Unit = { _, _, _, _, _ -> },
    demandaPerdidaPendiente: List<DemandaPerdidaItem> = emptyList(),
    demandaPerdidaError: String? = null,
    procesandoDemandaId: String? = null,
    onPedirDesdeDemanda: (DemandaPerdidaItem) -> Unit = {},
    onCrearFichaDesdeDemanda: (DemandaPerdidaItem) -> Unit = {},
    onDescartarDemanda: (DemandaPerdidaItem) -> Unit = {},
    simboloMoneda: String = "",
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()
    var mostrarPanelDemanda by rememberSaveable(generacionContexto) { mutableStateOf(false) }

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

    // El flujo maestro-detalle resuelve el pedido en el panel derecho, manteniendo
    // siempre visibles las pestañas superiores y el directorio izquierdo.
    LaunchedEffect(proveedorAbierto) {
        onProveedorAbiertoChange(false)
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
    val seleccionesSinProveedor = presentacionesCarrito["Sin Proveedor"].orEmpty()
    val resumenSinProveedor = remember(productosSinProveedor, carroSinProveedor, seleccionesSinProveedor) {
        resumirCarritoProveedor(productosSinProveedor, carroSinProveedor, seleccionesSinProveedor)
    }

    val focusManagerRepo = LocalFocusManager.current
    val keyboardControllerRepo = LocalSoftwareKeyboardController.current
    val densityRepo = LocalDensity.current
    val isKeyboardVisibleRepo =
        androidx.compose.foundation.layout.WindowInsets.ime.getBottom(densityRepo) > 0

    val hayAlgoQueCerrarRepo = isKeyboardVisibleRepo ||
        (proveedorAbierto != null && !exitoMostrado && !enviandoPedido)

    BackHandler(enabled = hayAlgoQueCerrarRepo) {
        when {
            isKeyboardVisibleRepo -> {
                keyboardControllerRepo?.hide()
                focusManagerRepo.clearFocus(force = true)
            }

            // Durante la celebración o el envío en vuelo no se sale a medias.
            proveedorAbierto != null -> if (!exitoMostrado && !enviandoPedido) proveedorAbierto = null
        }
    }

    // El detalle celebra el éxito en su panel derecho con una animación local.
    // El evento se consume solo desde ComprasScreen: ninguna persona tiene que
    // cerrar un aviso para seguir trabajando (R22 / R32).
    LaunchedEffect(envioExitosoNumeroOrden) {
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
                            if (ficha != null && ficha.activo && ficha.id !in base) {
                                base[ficha.id.ifBlank { clave }] = emptyList()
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

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = paddingHorizontal,
                            end = paddingHorizontal,
                            top = paddingVertical,
                            bottom = paddingVertical
                        )
                ) {
                    val hayProveedorAbierto = proveedorAbierto != null
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(espacioEntreColumnas)
                    ) {
                        // ── Columna izquierda: 28% directorio Proveedores (superficie del tema, abraza su contenido) ──
                        Box(
                            modifier = Modifier
                                .weight(0.28f)
                                .wrapContentHeight()
                                .clip(RoundedCornerShape(20.dp))
                                .background(EstiloApple.fondoTarjeta)
                                .border(0.5.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(20.dp))
                                .padding(12.dp)
                        ) {
                            val proveedoresActivos = remember(proveedores) { proveedores.filter { it.activo } }
                            if (productosAgrupadosPorProveedor.isNotEmpty()) {
                                ReposicionDirectorio(
                                    gruposFiltrados = gruposFiltrados,
                                    pedidosPorProveedor = pedidosPorProveedor,
                                    simboloMoneda = simboloMoneda,
                                    busquedaProducto = busquedaProducto,
                                    s = s,
                                    listaState = listaState,
                                    onCambiarBusqueda = { busquedaProducto = it },
                                    onAbrirProveedor = { clave ->
                                        if (!exitoMostrado && !enviandoPedido && !moviendoPedidoSinProveedor) {
                                            errorMoverPedido = null
                                            proveedorAbierto = if (proveedorAbierto == clave) null else clave
                                        }
                                    },
                                    proveedorSeleccionado = proveedorAbierto,
                                    onPrepararPedidoSugerido = onPrepararPedidoSugerido,
                                    puedePrepararPedidoSugerido = puedePrepararPedidoSugerido,
                                    enviandoPedido = enviandoPedido,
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

                        // ── Columna derecha: 72% Catálogo del proveedor / Pedidos en camino ──
                        // Sin superficie propia (como siempre): su contenido manda, sin caja vacía alrededor.
                        Box(
                            modifier = Modifier
                                .weight(0.72f)
                                .fillMaxHeight()
                        ) {
                            val claveAbierta = proveedorAbierto
                            if (claveAbierta != null) {
                                val esSinProveedorAbierto = esProveedorPlaceholder(claveAbierta)
                                val (fichaAbierta, _) = if (esSinProveedorAbierto) Pair(null, null) else {
                                    resolverProveedorConAviso(
                                        id = claveAbierta,
                                        ruc = claveAbierta,
                                        nombre = claveAbierta,
                                        proveedores = proveedores
                                    )
                                }
                                val nombreVisible = if (esSinProveedorAbierto) {
                                    "Sin Proveedor"
                                } else {
                                    fichaAbierta?.nombre?.takeIf { it.isNotBlank() } ?: claveAbierta
                                }
                                val carroAbierto = if (esSinProveedorAbierto) {
                                    agregarCarrosPlaceholder(pedidosPorProveedor)
                                } else {
                                    carritoMostradoDeFicha(
                                        claves = clavesCarritoGrupo(claveAbierta, fichaAbierta),
                                        pedidosPorProveedor = pedidosPorProveedor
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
                                val seleccionesAbiertas = remember(
                                    claveAbierta,
                                    fichaAbierta,
                                    presentacionesCarrito
                                ) {
                                    if (esSinProveedorAbierto) {
                                        presentacionesCarrito["Sin Proveedor"].orEmpty()
                                    } else {
                                        clavesCarritoGrupo(claveAbierta, fichaAbierta)
                                            .firstNotNullOfOrNull { presentacionesCarrito[it] }
                                            .orEmpty()
                                    }
                                }

                                val ordenesAbiertasProv = remember(pedidosAbiertos, coincideProveedorOrden) {
                                    pedidosAbiertos.filter { orden ->
                                        coincideProveedorOrden(orden.proveedorId, orden.proveedorNombre) &&
                                            MaquinaEstadosPedido.perteneceAEnCamino(orden.estado)
                                    }.sortedByDescending { it.fechaEmisionMs }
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
                                    ordenesAbiertasProveedor = ordenesAbiertasProv,
                                    ordenEnCamino = remember(pedidosAbiertos, coincideProveedorOrden) {
                                        pedidosAbiertos
                                            .filter { orden ->
                                                coincideProveedorOrden(orden.proveedorId, orden.proveedorNombre) &&
                                                    MaquinaEstadosPedido.admiteSumarProductos(
                                                        estado = orden.estado,
                                                        recepcionesCount = orden.recepciones.size,
                                                        unidadesRecibidas = orden.totalUnidadesRecibidas,
                                                        montoFacturado = orden.montoFacturadoReal
                                                    )
                                            }
                                            .maxByOrNull { it.fechaEmisionMs }
                                    },
                                    pedidoConExpediente = remember(pedidosAbiertos, coincideProveedorOrden) {
                                        pedidosAbiertos
                                            .filter { orden ->
                                                coincideProveedorOrden(orden.proveedorId, orden.proveedorNombre) &&
                                                    tieneExpediente(orden)
                                            }
                                            .maxByOrNull { it.fechaEmisionMs }
                                    },
                                    onRecibirMercaderia = onRecibirMercaderia,
                                    contribuidoresProv = if (esSinProveedorAbierto) {
                                        contribuidoresCarrito["Sin Proveedor"].orEmpty()
                                    } else {
                                        clavesCarritoGrupo(claveAbierta, fichaAbierta)
                                            .firstNotNullOfOrNull { contribuidoresCarrito[it] }
                                            .orEmpty()
                                    },
                                    presentacionesProv = seleccionesAbiertas,
                                    onSeleccionarPresentacion = { prod, pres ->
                                        onSeleccionarPresentacionCarrito(
                                            claveAbierta,
                                            targetProvId.orEmpty(),
                                            targetProvNombre,
                                            prod,
                                            pres
                                        )
                                    },
                                    mostrarExitoEnvio = exitoMostrado,
                                    unidadesExito = unidadesExitoEnvio,
                                    numeroOrdenExito = envioExitosoNumeroOrden,
                                    estadoExito = envioExitosoEstado.orEmpty().ifBlank { "estado no confirmado" },
                                    tieneTrabajoPendiente = proveedoresConTrabajoPendiente.any { prov ->
                                        prov == claveAbierta || prov == fichaAbierta?.id || prov.equals(fichaAbierta?.nombre ?: claveAbierta, ignoreCase = true)
                                    },
                                    moviendoPedidoSinProveedor = moviendoPedidoSinProveedor,
                                    errorMoverPedido = errorMoverPedido,
                                    onVolver = {
                                        if (!exitoMostrado && !enviandoPedido && !moviendoPedidoSinProveedor) {
                                            errorMoverPedido = null
                                            proveedorAbierto = null
                                        }
                                    },
                                    onModificarCantidad = { prod, delta ->
                                        if (!exitoMostrado) onModificarCantidadProducto(prod, delta)
                                    },
                                    onLimpiarPedido = {
                                        if (!exitoMostrado) {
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
                                        if (!exitoMostrado) onRealizarPedido(pedido)
                                    },
                                    onElegirProveedorParaPedido = {
                                        if (!exitoMostrado && !enviandoPedido && !moviendoPedidoSinProveedor) {
                                            errorMoverPedido = null
                                            elegirProveedorPedido = true
                                        }
                                    },
                                    onAsignarProveedorDirecto = { proveedor, guardarComoHabitual ->
                                        if (!exitoMostrado && !enviandoPedido && !moviendoPedidoSinProveedor) {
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
                                        }
                                    },
                                    onModificarCantidadPedido = { prod, delta ->
                                        if (!exitoMostrado) {
                                            onModificarCantidadEnCarrito(claveAbierta, prod.id, delta)
                                        }
                                    },
                                    onVincular = if (exitoMostrado) null else onVincularProducto,
                                    onVincularMasivo = if (exitoMostrado) null else onVincularProductosMasivo
                                )
                            } else {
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
                                    demandaPerdidaCount = demandaPerdidaPendiente.size,
                                    onAbrirDemandaPerdida = { mostrarPanelDemanda = true },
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

    if (mostrarPanelDemanda) {
        PanelDemandaPerdidaReposicion(
            items = demandaPerdidaPendiente,
            farmaciaId = SessionManager.clienteIdGarantizado,
            sucursalId = SessionManager.sucursalIdEfectiva,
            procesandoDemandaId = procesandoDemandaId,
            errorLectura = demandaPerdidaError,
            onCerrar = { mostrarPanelDemanda = false },
            onPedirAgotado = onPedirDesdeDemanda,
            onCrearFicha = { item ->
                mostrarPanelDemanda = false
                onCrearFichaDesdeDemanda(item)
            },
            onDescartar = onDescartarDemanda
        )
    }
}
}

/**
 * Superficie en espera del directorio mientras el catálogo base no está disponible.
 *
 * Dibuja **la misma superficie** de una sola capa que [ReposicionDirectorio]
 * para que el panel izquierdo exista desde el primer fotograma sin parpadeos.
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
        modifier = Modifier.fillMaxWidth().wrapContentHeight(),
        shape = RoundedCornerShape(EstiloApple.radioPanel),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, FDColors.Border),
        shadowElevation = if (FDColors.isDark) 0.dp else 1.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth().wrapContentHeight()) {
            CabeceraDirectorioEnEspera(cantProveedores = cantProveedores)
            PistaBuscadorEnEspera()
            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.35f), thickness = 0.5.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                when {
                    cargando -> {
                        repeat(3) { idx ->
                            EsqueletoFilaProveedor(alfa = alfaEsqueleto)
                            if (idx < 2) {
                                HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.35f), thickness = 0.5.dp)
                            }
                        }
                        Text(
                            text = "Cargando proveedores y productos…",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = EstiloApple.textoMuted,
                            modifier = Modifier.padding(top = 12.dp)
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
 * Cabecera de la superficie en espera, idéntica a la del directorio real para que el
 * panel no cambie de forma al llegar la lista. El contador solo se dibuja cuando
 * ya se conoce: nunca se muestra un "0 proveedores" que no es verdad (R3).
 */
@Composable
private fun CabeceraDirectorioEnEspera(cantProveedores: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Proveedores",
            style = EstiloApple.cuerpo.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
            color = FDColors.TextPrimary
        )
        if (cantProveedores > 0) {
            Text(
                text = "· $cantProveedores",
                style = EstiloApple.auxiliar.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                color = FDColors.TextTertiary
            )
        }
    }
}

/**
 * Pista del buscador con la misma altura que la real: evita que la superficie salte
 * cuando entra la lista definitiva.
 */
@Composable
private fun PistaBuscadorEnEspera() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, bottom = 14.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp),
            shape = RoundedCornerShape(10.dp),
            color = EstiloApple.fondoPista
        ) {}
    }
}

/**
 * Fila-esqueleto de un proveedor de una sola capa (sin tarjetas anidadas).
 *
 * @param alfa Opacidad del pulso suave que indica que la pantalla está trabajando.
 */
@Composable
private fun EsqueletoFilaProveedor(alfa: Float) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(alfa)
            .padding(vertical = 14.dp),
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
                    .fillMaxWidth(0.75f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(EstiloApple.fondoPista)
            )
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
