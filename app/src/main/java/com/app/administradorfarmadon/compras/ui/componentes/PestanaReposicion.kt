package com.app.administradorfarmadon.compras.ui.componentes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.modelo.*
import com.app.administradorfarmadon.compras.logica.MaquinaEstadosPedido
import com.app.administradorfarmadon.compras.logica.agregarCarrosPlaceholder
import com.app.administradorfarmadon.compras.logica.clavesCarritoGrupo
import com.app.administradorfarmadon.compras.logica.esProveedorPlaceholder
import com.app.administradorfarmadon.compras.logica.filtrarProductosCatalogo
import com.app.administradorfarmadon.compras.logica.resolverProveedorConAviso
import com.app.administradorfarmadon.compras.ui.componentes.reposicion.*
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct

/**
 * Pestaña Reposición — raíz delgada.
 * Decide entre dos vistas:
 *  - Directorio de proveedores + panel de pedidos en camino (dos columnas).
 *  - Detalle del proveedor elegido (workspace con catálogo y carrito).
 * "REALIZAR PEDIDO" envía directo: sin pantallas intermedias; el resultado
 * (éxito o error real) llega desde el ViewModel.
 */
@Composable
fun PestanaReposicion(
    productosAgrupadosPorProveedor: Map<String, List<PharmProduct>>,
    pedidosActivos: List<PedidoProveedor>,
    pedidosGuardados: List<PedidoCompra> = emptyList(),
    proveedores: List<Proveedor> = emptyList(),
    pedidosPorProveedor: Map<String, Map<String, Int>>,
    contribuidoresCarrito: Map<String, Map<String, Map<String, AporteCarrito>>> = emptyMap(),
    enviandoPedido: Boolean = false,
    onModificarCantidadProducto: (PharmProduct, Int) -> Unit,
    onRealizarPedido: (PedidoProveedor) -> Unit = {},
    onLimpiarPedidoProveedor: (String) -> Unit,
    enCaminoPorProducto: Map<String, ProductoEnCamino> = emptyMap(),
    productoPendienteConfirmar: PharmProduct? = null,
    cantidadExtraPropuesta: Int = 0,
    onConfirmarAdicionExtra: () -> Unit = {},
    onDescartarAdicionExtra: () -> Unit = {},
    onVincularProducto: (PharmProduct, Proveedor, Int) -> Unit = { _, _, _ -> },
    onRecibirMercaderia: (PedidoCompra) -> Unit = {},
    onCerrarConAjuste: (PedidoCompra, ((Boolean, String) -> Unit)?) -> Unit = { _, _ -> },
    onDescartarProducto: (String, String, ((Boolean, String) -> Unit)?) -> Unit = { _, _, _ -> },
    onCancelarPedido: (String, ((Boolean, String) -> Unit)?) -> Unit = { _, _ -> },
    listaState: LazyListState = LazyListState(),
    cargando: Boolean = false,
    errorEscucha: String? = null,
    envioExitosoProveedor: String? = null,
    unidadesExitoEnvio: Int = 0,
    envioExitosoNumeroOrden: String? = null,
    envioExitosoEstado: String? = null,
    proveedoresConTrabajoPendiente: Set<String> = emptySet(),
    onReintentar: () -> Unit = {},
    onConsumirEnvioExitoso: () -> Unit = {},
    onProveedorAbiertoChange: (Boolean) -> Unit = {},
    onProveedorSeleccionadoChange: (String?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()
    val simboloMoneda = SessionManager.monedaSimbolo.ifBlank { "S/" }

    // Navegación local de la pestaña: qué proveedor está abierto y qué búsqueda se usa.
    // Sin filtros por pestaña: una sola lista de proveedores (incluye SIN PROVEEDOR como fila).
    var proveedorAbierto by rememberSaveable { mutableStateOf<String?>(null) }
    var busquedaProducto by rememberSaveable { mutableStateOf("") }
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

    val focusManagerRepo = LocalFocusManager.current
    val keyboardControllerRepo = LocalSoftwareKeyboardController.current
    val densityRepo = LocalDensity.current
    val isKeyboardVisibleRepo =
        androidx.compose.foundation.layout.WindowInsets.ime.getBottom(densityRepo) > 0

    BackHandler(enabled = true) {
        when {
            isKeyboardVisibleRepo -> {
                keyboardControllerRepo?.hide(); focusManagerRepo.clearFocus(force = true)
            }

            productoPendienteConfirmar != null -> onDescartarAdicionExtra()
            // Durante la celebración no se sale a medias: termina sola en 2 s.
            proveedorAbierto != null -> if (!exitoMostrado) proveedorAbierto = null
            else -> {}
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

    // El detalle celebra el éxito en su panel derecho y se cierra solo a los
    // 2 segundos. Si el evento no es de este detalle, solo se consume.
    // Si falla, la persona queda en su borrador para reintentar — jamás se le bota.
    LaunchedEffect(envioExitosoProveedor) {
        val prov = envioExitosoProveedor ?: return@LaunchedEffect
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
            proveedorAbierto = null
        }
        onConsumirEnvioExitoso()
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
                val espacioEntreColumnas = if (isPantallaGrande) 16.dp else 12.dp
                val paddingTarjeta = if (isPantallaGrande) 18.dp else 14.dp

                // Directorio: una sola lista (búsqueda por texto). Sin pestañas de filtro.
                // Incluye a los sin afiliar como una fila más; nada se esconde.
                val gruposFiltrados = remember(productosAgrupadosPorProveedor, busquedaProducto) {
                    productosAgrupadosPorProveedor.mapValues { (_, prods) ->
                        filtrarProductosCatalogo(prods, busquedaProducto)
                    }.filter { it.value.isNotEmpty() }
                }

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = paddingHorizontal,
                            end = paddingHorizontal,
                            top = if (proveedorAbierto != null) 0.dp else paddingVertical,
                            bottom = paddingVertical
                        ),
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
                            clavesCarritoGrupo(claveAbierta, fichaAbierta).firstNotNullOfOrNull { pedidosPorProveedor[it] } ?: emptyMap()
                        }

                        Box(modifier = Modifier.fillMaxSize()) {
                            // Lista estable por proveedor abierto: los toques al carrito
                            // no la reconstruyen (los filtros de abajo no parpadean).
                            val productosDetalle = remember(claveAbierta, productosAgrupadosPorProveedor) {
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
                            ReposicionDetalleProveedor(
                                proveedorNombre = nombreVisible,
                                productos = productosDetalle,
                                carroProv = carroAbierto,
                                enCaminoPorProducto = enCaminoPorProducto,
                                proveedores = proveedores,
                                simboloMoneda = simboloMoneda,
                                esSinProveedor = esSinProveedorAbierto,
                                pedidoActivo = pedidosActivos.firstOrNull { p ->
                                    if (esSinProveedorAbierto) {
                                        esProveedorPlaceholder(p.proveedorNombre)
                                    } else {
                                        (fichaAbierta?.id?.isNotBlank() == true && p.proveedorId == fichaAbierta.id) ||
                                            p.proveedorId == claveAbierta ||
                                            p.proveedorNombre.equals(fichaAbierta?.nombre ?: claveAbierta, ignoreCase = true)
                                    }
                                },
                                enviandoPedido = enviandoPedido,
                                s = s,
                                ordenEnCamino = pedidosGuardados.firstOrNull { orden ->
                                    val coincideProv = if (esSinProveedorAbierto) {
                                        esProveedorPlaceholder(orden.proveedorNombre)
                                    } else {
                                        (fichaAbierta?.id?.isNotBlank() == true && orden.proveedorId == fichaAbierta.id) ||
                                            orden.proveedorId == claveAbierta ||
                                            orden.proveedorNombre.equals(fichaAbierta?.nombre ?: claveAbierta, ignoreCase = true)
                                    }
                                    coincideProv && MaquinaEstadosPedido.perteneceAEnCamino(orden.estado)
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
                                estadoExito = envioExitosoEstado ?: "EN CAMINO",
                                tieneTrabajoPendiente = proveedoresConTrabajoPendiente.any { prov ->
                                    prov == claveAbierta || prov == fichaAbierta?.id || prov.equals(fichaAbierta?.nombre ?: claveAbierta, ignoreCase = true)
                                },
                                onVolver = { if (!exitoMostrado) proveedorAbierto = null },
                                onModificarCantidad = { prod, delta ->
                                    if (!exitoMostrado) onModificarCantidadProducto(prod, delta)
                                },
                                onLimpiarPedido = {
                                    if (!exitoMostrado) {
                                        val claveCola = if (esSinProveedorAbierto) "Sin Proveedor" else (fichaAbierta?.nombre?.takeIf { it.isNotBlank() } ?: claveAbierta)
                                        onLimpiarPedidoProveedor(claveCola)
                                    }
                                },
                                onRealizarPedido = { pedido ->
                                    // El panel NO se cierra aquí: celebra 2 s y se cierra
                                    // solo cuando el envío termina con éxito. Si falla,
                                    // la persona queda donde estaba para reintentar.
                                    if (!exitoMostrado) onRealizarPedido(pedido)
                                },
                                onVincular = if (exitoMostrado) null else onVincularProducto
                            )
                        }
                    } else {
                        // Columna izquierda: Directorio de proveedores y productos para armar pedidos (~58%)
                        Box(
                            modifier = Modifier
                                .weight(1.35f)
                                .fillMaxHeight()
                        ) {
                            Surface(
                                color = FDColors.Surface,
                                shape = RoundedCornerShape(s.radiusCard),
                                border = BorderStroke(s.borderWidth, FDColors.Border),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                // Verdad del catálogo: cargando / error / vacío real / lista.
                                // "Vacío" solo se declara cuando la carga terminó SIN error;
                                // jamás se confunde con "aún no llega la data".
                                if (productosAgrupadosPorProveedor.isEmpty()) {
                                    Box(
                                        modifier = Modifier.fillMaxSize().padding(s.padCardLarge),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        when {
                                            errorEscucha != null -> Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(s.gapMedium)
                                            ) {
                                                Text(
                                                    text = "No se pudo cargar el catálogo",
                                                    style = FDType.Heading2.copy(fontSize = 17.sp),
                                                    color = FDColors.TextPrimary,
                                                    textAlign = TextAlign.Center
                                                )
                                                Text(
                                                    text = "Motivo real: $errorEscucha. Usa el botón REINTENTAR de arriba.",
                                                    style = FDType.Body.copy(fontSize = 13.sp),
                                                    color = FDColors.TextSecondary,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                            cargando -> Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(s.gapMedium)
                                            ) {
                                                CircularProgressIndicator(color = FDColors.Primary, modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                                                Text(
                                                    text = "Cargando catálogo de productos…",
                                                    style = FDType.Body.copy(fontSize = 13.5.sp),
                                                    color = FDColors.TextSecondary,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                            else -> Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(s.gapMedium)
                                            ) {
                                                Text(
                                                    text = "Catálogo de Productos Vacío",
                                                    style = FDType.Heading2.copy(fontSize = 17.sp),
                                                    color = FDColors.TextPrimary
                                                )
                                                Text(
                                                    text = "No se encontraron productos registrados en el inventario. Al agregar productos y asignarles proveedor, se organizarán aquí.",
                                                    style = FDType.Body.copy(fontSize = 13.sp),
                                                    color = FDColors.TextSecondary,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    ReposicionDirectorio(
                                        gruposFiltrados = gruposFiltrados,
                                        pedidosPorProveedor = pedidosPorProveedor,
                                        simboloMoneda = simboloMoneda,
                                        busquedaProducto = busquedaProducto,
                                        s = s,
                                        listaState = listaState,
                                        onCambiarBusqueda = { busquedaProducto = it },
                                        onAbrirProveedor = { proveedorAbierto = it },
                                        proveedores = proveedores
                                    )
                                }
                            }
                        }

                        // Columna derecha: Pedidos en camino por recibir (con botón Recibir Mercadería) (~42%)
                        Box(
                            modifier = Modifier
                                .weight(0.95f)
                                .fillMaxHeight()
                        ) {
                            ReposicionPanelPedidos(
                                pedidosGuardados = pedidosGuardados,
                                simboloMoneda = simboloMoneda,
                                s = s,
                                paddingTarjeta = paddingTarjeta,
                                cargando = cargando,
                                errorEscucha = errorEscucha,
                                onReintentar = onReintentar,
                                onRecibirMercaderia = onRecibirMercaderia,
                                onCerrarConAjuste = onCerrarConAjuste,
                                onDescartarProducto = onDescartarProducto,
                                onCancelarPedido = onCancelarPedido
                            )
                        }
                    }
                }
            }
    }
}
