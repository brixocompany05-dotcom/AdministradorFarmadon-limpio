package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.modelo.AporteCarrito
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.modelo.PedidoProveedor
import com.app.administradorfarmadon.compras.modelo.ProductoEnCamino
import com.app.administradorfarmadon.compras.logica.claveUsuarioCarrito
import com.app.administradorfarmadon.compras.logica.esProductoPorAgotarse
import com.app.administradorfarmadon.compras.logica.filtrarProductosCatalogo
import com.app.administradorfarmadon.compras.logica.haceCuantoTexto
import com.app.administradorfarmadon.compras.logica.lineaAportesProd
import com.app.administradorfarmadon.compras.logica.nombreCortoColaborador
import com.app.administradorfarmadon.compras.logica.resumenEquipoEnVivo
import com.app.administradorfarmadon.compras.logica.resumirCarritoProveedor
import com.app.administradorfarmadon.compras.ui.componentes.CampoBuscadorModerno
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonSecundario
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import java.util.Locale

/**
 * Pantalla de Reposición de un proveedor: se siente como una vista nueva de
 * escritorio. Barra superior arriba (volver + nombre + acción real), y debajo
 * dos zonas sin cajas anidadas: catálogo (izquierda) y carrito (derecha).
 * Las acciones del carrito viven dentro del carrito, nunca fuera.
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
    ordenEnCamino: PedidoCompra? = null,
    contribuidoresProv: Map<String, Map<String, AporteCarrito>> = emptyMap(),
    mostrarExitoEnvio: Boolean = false,
    unidadesExito: Int = 0,
    numeroOrdenExito: String? = null,
    estadoExito: String = "EN CAMINO",
    tieneTrabajoPendiente: Boolean = false,
    onVolver: () -> Unit,
    onModificarCantidad: (PharmProduct, Int) -> Unit,
    onLimpiarPedido: () -> Unit,
    onRealizarPedido: (PedidoProveedor) -> Unit,
    onVincular: ((PharmProduct, Proveedor, Int) -> Unit)? = null
) {
    var busquedaLocal by remember { mutableStateOf("") }
    var confirmarVaciado by remember { mutableStateOf(false) }
    // Dos filtros y nada más: lo que está bien y lo que se acaba (incluye agotados).
    var filtroEstado by remember { mutableStateOf("POR_AGOTARSE") } // "POR_AGOTARSE" | "EN_ORDEN"
    // Mi firma en el balde (misma regla con la que firmo al tocar) y reloj vivo
    // para el "hace cuánto": el tiempo se refresca solo cada minuto.
    val miUsuarioKey = remember {
        claveUsuarioCarrito(SessionManager.nombreUsuario, SessionManager.idCajera)
    }
    var ahoraTik by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000)
            ahoraTik = System.currentTimeMillis()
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
    val listaEstado = if (filtroEstado == "POR_AGOTARSE") porAgotarseVisibles else enOrdenVisibles

    // Pedido en vivo desde la capa lógica (mismo orden del catálogo).
    val resumenPedido = remember(productos, carroProv) {
        resumirCarritoProveedor(productos, carroProv)
    }
    val itemsPedido = resumenPedido.items
    val unidadesPedidas = resumenPedido.unidades
    val subtotal = resumenPedido.subtotal

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = s.padScreenH, end = s.padScreenH, top = 2.dp, bottom = s.padScreenV)
    ) {
        // ── Barra superior de pantalla ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(s.gapMedium)
        ) {
            FDBotonSecundario(
                texto = "VOLVER",
                onClick = onVolver,
                icono = Icons.AutoMirrored.Filled.ArrowBack,
                modifier = Modifier.height(38.dp)
            )

            Text(
                text = if (esSinProveedor) "Medicamentos pendientes de asignar proveedor" else proveedorNombre,
                style = FDType.Heading1.copy(fontSize = s.textTitle.value.sp),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        HorizontalDivider(
            color = FDColors.Border.copy(alpha = 0.5f),
            thickness = s.separatorH,
            modifier = Modifier.padding(top = s.gapMedium)
        )

        if (ordenEnCamino != null) {
            Surface(
                color = FDColors.Primary.copy(alpha = 0.08f),
                shape = RoundedCornerShape(s.radiusCard),
                border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = s.gapSmall)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.LocalShipping,
                        contentDescription = null,
                        tint = FDColors.Primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ORDEN EN CAMINO ABIERTA: ${ordenEnCamino.numeroOrden}",
                            style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Black),
                            color = FDColors.Primary
                        )
                        Text(
                            text = "Este proveedor ya tiene ${ordenEnCamino.items.size} productos (${ordenEnCamino.totalUnidades} unidades) en camino. Los productos que agregues aquí se sumarán directamente a esta orden.",
                            style = FDType.BodySmall.copy(fontSize = 11.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }
            }
        }

        if (enviandoPedido) {
            Surface(
                color = FDColors.Warning.copy(alpha = 0.12f),
                shape = RoundedCornerShape(s.radiusCard),
                border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = s.gapSmall)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = FDColors.Warning
                    )
                    Text(
                        text = "Enviando pedido a proveedor… Las cantidades y el carrito están bloqueados hasta confirmar.",
                        style = FDType.BodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary
                    )
                }
            }
        }

        // ── Workspace enmarcado: un solo cuadro que abraza catálogo y carrito ──
        Surface(
            color = FDColors.Surface,
            shape = RoundedCornerShape(s.radiusCard),
            border = BorderStroke(s.borderWidth, FDColors.Border),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(s.padCard),
                horizontalArrangement = Arrangement.spacedBy(s.gapLarge)
            ) {
            // Zona izquierda: catálogo del proveedor
            Column(
                modifier = Modifier
                    .weight(1.3f)
                    .fillMaxHeight()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(s.gapMedium)
                ) {
                    CampoBuscadorModerno(
                        busqueda = busquedaLocal,
                        onBusquedaChange = { busquedaLocal = it },
                        placeholder = "Buscar producto o categoría…",
                        altura = s.inputMinH
                    )
                }

                Spacer(modifier = Modifier.height(s.gapSmall))

                Spacer(modifier = Modifier.height(s.gapSmall))

                // iOS Segmented Picker Container
                Surface(
                    color = FDColors.InputBackground,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.8.dp, FDColors.InputBorder),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            "POR_AGOTARSE" to "POR AGOTARSE",
                            "EN_ORDEN" to "EN ORDEN"
                        ).forEach { (clave, etiqueta) ->
                            val conteo = if (clave == "POR_AGOTARSE") porAgotarseVisibles.size else enOrdenVisibles.size
                            val seleccionado = filtroEstado == clave
                            Surface(
                                onClick = { filtroEstado = clave },
                                shape = RoundedCornerShape(8.dp),
                                color = if (seleccionado) FDColors.SurfaceElevated else Color.Transparent,
                                border = if (seleccionado) BorderStroke(0.8.dp, FDColors.Border) else null
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = etiqueta,
                                        style = FDType.Label.copy(
                                            fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 11.sp,
                                            letterSpacing = 0.5.sp
                                        ),
                                        color = if (seleccionado) FDColors.TextPrimary else FDColors.TextSecondary
                                    )
                                    Surface(
                                        color = if (seleccionado) FDColors.Primary.copy(alpha = 0.12f) else Color.Transparent,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "$conteo",
                                            style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                            color = if (seleccionado) FDColors.Primary else FDColors.TextTertiary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (listaEstado.isEmpty()) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when {
                                productos.isEmpty() -> "Este proveedor aún no tiene productos afiliados."
                                busquedaLocal.isNotBlank() -> "Ningún producto coincide con la búsqueda."
                                filtroEstado == "POR_AGOTARSE" -> "Todo en orden: nada por agotarse."
                                else -> "Nada en orden por aquí: todo está por agotarse."
                            },
                            style = FDType.BodySmall.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth()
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
                                enviandoPedido = enviandoPedido,
                                onModificarCantidad = { delta -> onModificarCantidad(prod, delta) },
                                onVincular = onVincular
                            )
                        }
                    }
                }
            }

            // Separador vertical entre catálogo y pedido
            VerticalDivider(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(vertical = s.gapSmall),
                thickness = 1.dp,
                color = FDColors.Border.copy(alpha = 0.5f)
            )

            // Zona derecha: carrito o panel informativo de asignación de proveedor
            if (mostrarExitoEnvio) {
                Box(
                    modifier = Modifier
                        .weight(0.75f)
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
            } else if (esSinProveedor) {
                Column(
                    modifier = Modifier
                        .weight(0.75f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(s.gapMedium)
                ) {
                    Text(
                        text = "ASIGNACIÓN DE PROVEEDOR",
                        style = FDType.Heading3.copy(
                            fontWeight = FontWeight.Black,
                            fontSize = s.textBody.value.sp
                        ),
                        color = FDColors.TextPrimary
                    )

                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f))

                    Surface(
                        color = FDColors.Primary.copy(alpha = 0.06f),
                        shape = RoundedCornerShape(s.radiusCard),
                        border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(s.padCard),
                            verticalArrangement = Arrangement.spacedBy(s.gapSmall)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.People,
                                    contentDescription = null,
                                    tint = FDColors.Primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Medicamentos Huérfanos",
                                    style = FDType.Heading3.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                    color = FDColors.Primary
                                )
                            }

                            Text(
                                text = "Estos medicamentos con stock bajo aún no tienen un proveedor asignado. En 'Sin Proveedor' no existe pedido de compra directo.",
                                style = FDType.BodySmall.copy(fontSize = 12.sp),
                                color = FDColors.TextSecondary
                            )

                            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f))

                            Text(
                                text = "Pasos para reponer:\n1. Pulsa [ Asignar a... ] en el producto que deseas pedir.\n2. Selecciona el proveedor correspondiente de la lista.\n3. El medicamento pasará inmediatamente al borrador de pedido de ese proveedor.",
                                style = FDType.BodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                                color = FDColors.TextPrimary
                            )
                        }
                    }
                }
            } else {
            Column(
                modifier = Modifier
                    .weight(0.75f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(s.gapSmall)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "PEDIDO",
                        style = FDType.Heading3.copy(
                            fontWeight = FontWeight.Black,
                            fontSize = s.textBody.value.sp
                        ),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        text = if (itemsPedido.isEmpty()) "vacío"
                        else "${itemsPedido.size} productos · $unidadesPedidas unidades",
                        style = FDType.Label.copy(
                            fontSize = s.textLabel.value.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (itemsPedido.isEmpty()) FDColors.TextTertiary else FDColors.Primary
                    )
                }

                HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f))

                val equipoEnVivo = remember(contribuidoresProv, ahoraTik) {
                    resumenEquipoEnVivo(contribuidoresProv)
                }
                if (equipoEnVivo.size > 1) {
                    Surface(
                        color = FDColors.Primary.copy(alpha = 0.06f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.People, null, tint = FDColors.Primary, modifier = Modifier.size(13.dp))
                            Text(
                                text = "Equipo en vivo: " + equipoEnVivo.joinToString(" · ") { m ->
                                    val quien = if (m.nombre == miUsuarioKey && miUsuarioKey != "Sistema") "Tú" else nombreCortoColaborador(m.nombre)
                                    val tiempo = haceCuantoTexto(m.ultimoMs, ahoraTik)
                                    if (tiempo.isBlank()) "$quien ${m.unidades}" else "$quien ${m.unidades} ($tiempo)"
                                },
                                style = FDType.BodySmall.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.Primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (itemsPedido.isEmpty()) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Aún no agregaste productos. Usa los botones [+] del catálogo.",
                            style = FDType.BodySmall.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(s.gapSmall * 0.8f)
                    ) {
                        items(itemsPedido, key = { it.producto.id }) { (prod, cant, subtotalItem) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = prod.name,
                                        style = FDType.Body.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp
                                        ),
                                        color = FDColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$cant ${prod.empaque.ifBlank { "Und" }} x $simboloMoneda ${String.format(Locale.US, "%.2f", prod.purchasePrice)}",
                                        style = FDType.BodySmall.copy(fontSize = 11.sp),
                                        color = FDColors.TextTertiary
                                    )
                                    // Lo mío + lo de cada compañero con su hora: el balde
                                    // es de todos pero cada aporte tiene dueño y tiempo.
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
                                                style = FDType.BodySmall.copy(fontSize = 9.5.sp),
                                                color = FDColors.TextTertiary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "$simboloMoneda ${String.format(Locale.US, "%.2f", subtotalItem)}",
                                    style = FDType.Numeric.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Black
                                    ),
                                    color = FDColors.TextPrimary
                                )
                            }
                            // Raya entre productos del carrito: gris visible en claro,
                            // gris blanquecino en oscuro (100% token, sin color fijo).
                            HorizontalDivider(color = FDColors.TextTertiary.copy(alpha = 0.55f))
                        }
                    }
                }

                // Pie del carrito: total + referencia + acciones (dentro del carrito)
                Column(verticalArrangement = Arrangement.spacedBy(s.gapSmall)) {
                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "SUBTOTAL ESTIMADO",
                            style = FDType.Label.copy(
                                fontSize = s.textLabel.value.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = FDColors.TextSecondary
                        )
                        Text(
                            text = "$simboloMoneda ${String.format(Locale.US, "%.2f", subtotal)}",
                            style = FDType.Heading1.copy(
                                fontWeight = FontWeight.Black,
                                fontSize = s.textSubtitle.value.sp
                            ),
                            color = FDColors.TextPrimary
                        )
                    }

                    Text(
                        text = "Precios de referencia de la última compra. Si cambian, se actualizan al recibir la mercadería.",
                        style = FDType.BodySmall.copy(fontSize = 10.5.sp),
                        color = FDColors.TextTertiary
                    )

                    // B2 (raíz): el mínimo de despacho del proveedor se evalúa contra el
                    // subtotal real del carrito y se dice a la vista, no se queda como
                    // adorno en la ficha. Avisa, no bloquea (decisión del dueño).
                    val proveedorActual = remember(pedidoActivo, proveedores) {
                        pedidoActivo?.let { p ->
                            proveedores.find { it.id.isNotBlank() && it.id == p.proveedorId }
                                ?: proveedores.find { it.nombre.trim().equals(p.proveedorNombre.trim(), ignoreCase = true) }
                        }
                    }
                    val montoMinimo = proveedorActual?.montoMinimoPedido ?: 0.0
                    if (montoMinimo > 0 && subtotal > 0 && subtotal < montoMinimo) {
                        Text(
                            text = "Este pedido no llega al mínimo de despacho del proveedor ($simboloMoneda ${String.format(Locale.US, "%.2f", montoMinimo)}). Faltan $simboloMoneda ${String.format(Locale.US, "%.2f", montoMinimo - subtotal)}.",
                            style = FDType.BodySmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.Warning
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(s.gapSmall)
                    ) {
                        if (itemsPedido.isNotEmpty()) {
                            IconButton(
                                onClick = { if (!enviandoPedido) confirmarVaciado = true },
                                enabled = !enviandoPedido,
                                modifier = Modifier
                                    .size(s.btnMediumH)
                                    .border(
                                        s.borderWidth,
                                        if (enviandoPedido) FDColors.Border else FDColors.Warning.copy(alpha = 0.45f),
                                        RoundedCornerShape(s.radiusButton)
                                    )
                                    .alpha(if (enviandoPedido) 0.4f else 1f)
                            ) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "Vaciar pedido",
                                    tint = if (enviandoPedido) FDColors.TextTertiary else FDColors.Warning,
                                    modifier = Modifier.size(s.iconSmall)
                                )
                            }
                        }

                        // Estándar global: primario negro+blanco en claro, marfil+negro
                        // en oscuro (se invierte solo con el tema). Apagado: mismo
                        // botón atenuado, sin perder contraste.
                        val puedeEnviar = com.app.administradorfarmadon.compras.modelo.puedeEnviarPedido(
                            tieneItems = pedidoActivo?.tieneItems == true,
                            enviandoPedido = enviandoPedido,
                            tieneTrabajoPendiente = tieneTrabajoPendiente
                        )
                        Button(
                            onClick = { pedidoActivo?.let(onRealizarPedido) },
                            enabled = puedeEnviar,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = FDColors.Primary,
                                contentColor = FDColors.PrimaryText,
                                disabledContainerColor = FDColors.Primary,
                                disabledContentColor = FDColors.PrimaryText
                            ),
                            shape = RoundedCornerShape(s.radiusButton),
                            modifier = Modifier
                                .weight(1f)
                                .height(s.btnMediumH)
                                .alpha(if (puedeEnviar) 1f else 0.45f)
                        ) {
                            if (enviandoPedido) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(s.iconSmall),
                                    color = FDColors.PrimaryText,
                                    strokeWidth = 2.dp
                                )
                            } else if (tieneTrabajoPendiente) {
                                Text(
                                    text = "ESPERANDO CAMBIOS ANTERIORES…",
                                    style = FDType.Label.copy(
                                        fontWeight = FontWeight.Black,
                                        fontSize = s.textLabel.value.sp,
                                        letterSpacing = 0.4.sp
                                    ),
                                    color = FDColors.PrimaryText
                                )
                            } else {
                                Text(
                                    text = if (ordenEnCamino != null) "SUMAR A ORDEN (${ordenEnCamino.numeroOrden})" else "REALIZAR PEDIDO",
                                    style = FDType.Label.copy(
                                        fontWeight = FontWeight.Black,
                                        fontSize = s.textLabel.value.sp,
                                        letterSpacing = 0.4.sp
                                    ),
                                    color = FDColors.PrimaryText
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

    // Confirmación contextual antes de vaciar el pedido
    if (confirmarVaciado) {
        AlertDialog(
            onDismissRequest = { confirmarVaciado = false },
            containerColor = FDColors.SurfaceElevated,
            title = {
                Text(
                    "¿Vaciar el pedido?",
                    style = FDType.Heading3.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = FDColors.TextPrimary
                )
            },
            text = {
                Text(
                    "Se quitarán todos los productos agregados al pedido de $proveedorNombre. Esta acción no se puede deshacer.",
                    style = FDType.Body.copy(fontSize = 12.5.sp),
                    color = FDColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmarVaciado = false
                        onLimpiarPedido()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FDColors.Primary,
                        contentColor = FDColors.PrimaryText
                    ),
                    shape = RoundedCornerShape(s.radiusInput * 0.75f)
                ) {
                    Text(
                        "SÍ, VACIAR",
                        style = FDType.Label.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        ),
                        color = FDColors.PrimaryText
                    )
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { confirmarVaciado = false },
                    shape = RoundedCornerShape(s.radiusInput * 0.75f)
                ) {
                    Text(
                        "CANCELAR",
                        style = FDType.Label.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = FDColors.Primary
                    )
                }
            }
        )
    }
}
