package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.app.administradorfarmadon.compras.logica.agregarCarrosPlaceholder
import com.app.administradorfarmadon.compras.logica.carritoMostradoDeFicha
import com.app.administradorfarmadon.compras.logica.clavesCarritoGrupo
import com.app.administradorfarmadon.compras.logica.esProveedorPlaceholder
import com.app.administradorfarmadon.compras.logica.productosDelCarrito
import com.app.administradorfarmadon.compras.logica.resolverProveedorConAviso
import com.app.administradorfarmadon.compras.logica.resumirCarritoProveedor
import com.app.administradorfarmadon.compras.modelo.ResumenPedidoCarrito
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PanelDocumentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.ReglaDocumentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import java.util.Locale

/**
 * Índice-libro de Reposición: cada proveedor es un capítulo con su pedido.
 *
 * Es UN panel continuo, no una página con un buscador suelto arriba y una
 * tarjeta abajo. El buscador vive dentro de la superficie (así se ve: la pista
 * gris contrasta con el panel blanco o carbón) y debajo arranca la lista de
 * proveedores, sin título ni subtítulo que roben altura y repitan lo que la
 * lista ya dice.
 *
 * Unidades y dinero del pedido se calculan siempre sobre el catálogo íntegro del proveedor
 * con [resumirCarritoProveedor], para que la fila coincida al céntimo con el panel derecho
 * aunque el buscador recorte la lista visible.
 *
 * @param gruposFiltrados Catálogo ya recortado por el buscador (solo para la lista visible).
 * @param gruposCompletos Catálogo íntegro por grupo: fuente del resumen real del pedido.
 */
@Composable
fun ReposicionDirectorio(
    gruposFiltrados: Map<String, List<PharmProduct>>,
    pedidosPorProveedor: Map<String, Map<String, Int>>,
    simboloMoneda: String,
    busquedaProducto: String,
    s: MedidaAdaptativa,
    listaState: LazyListState,
    onCambiarBusqueda: (String) -> Unit,
    onAbrirProveedor: (String) -> Unit,
    proveedores: List<Proveedor> = emptyList(),
    gruposCompletos: Map<String, List<PharmProduct>> = emptyMap(),
    productosGlobales: List<PharmProduct> = emptyList()
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    // Cada búsqueda empieza desde arriba: nunca se aterriza en la mitad de
    // una lista que ya cambió de tamaño.
    LaunchedEffect(busquedaProducto) {
        listaState.scrollToItem(0)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(18.dp),
        color = EstiloApple.fondoPanel,
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        shadowElevation = if (FDColors.isDark) 0.dp else 1.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── Barra Superior del Directorio (Header del Panel) ──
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
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE2E8F0))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${proveedores.count { it.activo }}",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF334155)
                        )
                    }
                }
                Text(
                    text = "Scroll interno",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                    color = EstiloApple.textoMuted
                )
            }

            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.4f), thickness = 1.dp)

            // ── Buscador Estilo iPadOS Moderno (Con borde fino y caja limpia) ──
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
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = EstiloApple.textoMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        BasicTextField(
                            value = busquedaProducto,
                            onValueChange = onCambiarBusqueda,
                            textStyle = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, color = EstiloApple.textoTitulo),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            decorationBox = { innerTextField ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (busquedaProducto.isEmpty()) {
                                        Text(
                                            text = "Buscar proveedor o producto...",
                                            style = EstiloApple.auxiliar.copy(fontSize = 13.5.sp),
                                            color = EstiloApple.textoMuted
                                        )
                                    }
                                    innerTextField()
                                }
                            }
                        )
                    }
                }
            }

            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.4f), thickness = 1.dp)

            val itemsList = gruposFiltrados.entries.toList()
            if (itemsList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(s.padCardLarge),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            tint = FDColors.TextTertiary,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "Sin coincidencias",
                            style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.TextPrimary
                        )
                        Text(
                            text = "No encontramos proveedores ni productos para \"${busquedaProducto.trim()}\". Revisa el texto o limpia la búsqueda.",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                            color = FDColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        BotonPastilla(
                            texto = "Limpiar búsqueda",
                            onClick = { onCambiarBusqueda("") }
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listaState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(EstiloApple.fondoLienzoInterior),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(
                        items = itemsList,
                        key = { _, entry -> entry.key }
                    ) { _, (claveGrupo, productos) ->
                        val esSinProveedor = esProveedorPlaceholder(claveGrupo)
                        val (ficha, avisoAmbiguedad) = if (esSinProveedor) Pair(null, null) else {
                            resolverProveedorConAviso(
                                id = claveGrupo,
                                ruc = claveGrupo,
                                nombre = claveGrupo,
                                proveedores = proveedores
                            )
                        }
                        val nombreVisible = ficha?.nombre ?: claveGrupo
                        val carroProv = if (esSinProveedor) {
                            agregarCarrosPlaceholder(pedidosPorProveedor)
                        } else {
                            carritoMostradoDeFicha(
                                claves = clavesCarritoGrupo(claveGrupo, ficha),
                                pedidosPorProveedor = pedidosPorProveedor,
                                ficha = ficha,
                                proveedores = proveedores
                            )
                        }
                        val catalogoCompleto = if (esSinProveedor) {
                            gruposCompletos.entries.filter { esProveedorPlaceholder(it.key) }.flatMap { it.value }
                        } else {
                            gruposCompletos[claveGrupo]
                                ?: ficha?.id?.let { gruposCompletos[it] }
                                ?: ficha?.nombre?.let { gruposCompletos[it] }
                                ?: productos
                        }
                        val productosPedido = productosDelCarrito(
                            catalogoProveedor = catalogoCompleto,
                            catalogoGlobal = productosGlobales.ifEmpty { catalogoCompleto },
                            carro = carroProv
                        )
                        val resumenPedido = resumirCarritoProveedor(productosPedido, carroProv)

                        FilaProveedorDirectorio(
                            proveedorNombre = nombreVisible,
                            proveedorFicha = ficha,
                            avisoAmbiguedad = avisoAmbiguedad,
                            productos = productos,
                            resumenPedido = resumenPedido,
                            simboloMoneda = simboloMoneda,
                            esSinProveedor = esSinProveedor,
                            s = s,
                            totalProductos = catalogoCompleto.size,
                            onClick = { onAbrirProveedor(claveGrupo) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaProveedorDirectorio(
    proveedorNombre: String,
    proveedorFicha: Proveedor?,
    avisoAmbiguedad: String? = null,
    productos: List<PharmProduct>,
    resumenPedido: ResumenPedidoCarrito,
    simboloMoneda: String,
    esSinProveedor: Boolean,
    s: MedidaAdaptativa,
    totalProductos: Int = productos.size,
    onClick: () -> Unit
) {
    val productosEnPedido = resumenPedido.items.size
    val unidadesEnPedido = resumenPedido.unidades
    val subtotalProv = resumenPedido.subtotal
    val iniciales = if (esSinProveedor) "SP" else proveedorNombre.trim().take(2).uppercase().ifBlank { "··" }

    // Colores semánticos del avatar adaptados a Tema Claro y Oscuro
    val colorFondoAvatar = when {
        esSinProveedor -> if (FDColors.isDark) Color(0xFF452205) else Color(0xFFFEF3C7)
        productosEnPedido > 0 -> if (FDColors.isDark) Color(0xFF0C4A6E).copy(alpha = 0.5f) else Color(0xFFE0F2FE)
        else -> if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF1F5F9)
    }
    val colorTextoAvatar = when {
        esSinProveedor -> if (FDColors.isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
        productosEnPedido > 0 -> if (FDColors.isDark) Color(0xFF38BDF8) else Color(0xFF0369A1)
        else -> if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF475569)
    }

    // Subtítulo limpio y sin saturación de texto
    val conteo = when {
        productos.isEmpty() && productosEnPedido > 0 ->
            "$productosEnPedido en pedido · sin catálogo"
        productos.size < totalProductos -> "${productos.size} de $totalProductos productos"
        else -> "${productos.size} productos"
    }
    val lineaSecundaria = when {
        esSinProveedor -> "$conteo sin afiliar"
        proveedorFicha != null && proveedorFicha.idFiscal.isNotBlank() ->
            "RUC ${proveedorFicha.idFiscal} · $conteo"
        avisoAmbiguedad != null -> "$conteo · $avisoAmbiguedad"
        else -> "$conteo en catálogo"
    }

    // Tarjeta individual estilo Apple iPadOS (con borde, fondo y sombra adaptativa)
    val colorTarjeta = if (productosEnPedido > 0) {
        if (FDColors.isDark) Color(0xFF0F2438) else Color(0xFFF0F9FF)
    } else {
        EstiloApple.fondoTarjeta
    }
    val bordeTarjetaColor = if (productosEnPedido > 0) {
        EstiloApple.acento
    } else {
        EstiloApple.bordeTarjeta
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .toqueApple(enabled = true, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = colorTarjeta,
        border = BorderStroke(
            width = if (productosEnPedido > 0) 1.5.dp else 1.dp,
            color = bordeTarjetaColor
        ),
        shadowElevation = if (FDColors.isDark) 0.dp else 0.5.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Fila 1: Avatar + Nombre + Flecha
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colorFondoAvatar),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = iniciales,
                        style = EstiloApple.auxiliar.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                        color = colorTextoAvatar
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (esSinProveedor) "Sin proveedor habitual" else proveedorNombre,
                        style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.Bold, fontSize = 14.5.sp),
                        color = EstiloApple.textoTitulo,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = lineaSecundaria,
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = EstiloApple.textoSecundario,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = "Ver catálogo",
                    tint = EstiloApple.textoMuted,
                    modifier = Modifier.size(16.dp)
                )
            }

            // Fila 2: Separador tenue + Estado dedicado (espacio de respeto, cero hacinamiento)
            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.35f), thickness = 1.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                when {
                    productosEnPedido > 0 -> {
                        InsigniaCapsula(
                            texto = "$unidadesEnPedido und · $simboloMoneda ${String.format(Locale.US, "%.2f", subtotalProv)}",
                            color = EstiloApple.acento,
                            icono = Icons.Default.ShoppingCart
                        )
                    }
                    esSinProveedor -> {
                        InsigniaCapsula(
                            texto = "$totalProductos por afiliar",
                            color = EstiloApple.ambar,
                            icono = Icons.Default.Warning
                        )
                    }
                    else -> {
                        // Dice el hecho real: no hay unidades armadas en el carrito.
                        // "Al día" sonaba a stock sano y ocultaba la reposición pendiente (R3).
                        Text(
                            text = "Sin pedido armado",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                            color = EstiloApple.textoMuted
                        )
                    }
                }

                Text(
                    text = "Abrir ›",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                    color = EstiloApple.acento
                )
            }
        }
    }
}
