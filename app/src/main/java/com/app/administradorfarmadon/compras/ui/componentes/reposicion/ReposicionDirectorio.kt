package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import compose.icons.FeatherIcons
import compose.icons.feathericons.ChevronRight
import compose.icons.feathericons.Search
import compose.icons.feathericons.Tag
import compose.icons.feathericons.X
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.logica.carritoMostradoDeFicha
import com.app.administradorfarmadon.compras.logica.clavesCarritoGrupo
import com.app.administradorfarmadon.compras.logica.esProveedorPlaceholder
import com.app.administradorfarmadon.compras.logica.productosDelCarrito
import com.app.administradorfarmadon.compras.logica.resolverProveedorConAviso
import com.app.administradorfarmadon.compras.logica.resumirCarritoProveedor
import com.app.administradorfarmadon.compras.modelo.ResumenPedidoCarrito
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.MINIMO_ITEMS_PARA_MOSTRAR_BUSCADOR
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import java.util.Locale

/**
 * Directorio de proveedores para Reposición bajo el estándar 2026 Apple iPadOS + M3E.
 * Panel izquierdo (28% del ancho, superficie del tema según claro/oscuro).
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
    proveedorSeleccionado: String? = null,
    onPrepararPedidoSugerido: () -> Unit = {},
    puedePrepararPedidoSugerido: Boolean = false,
    enviandoPedido: Boolean = false,
    proveedores: List<Proveedor> = emptyList(),
    gruposCompletos: Map<String, List<PharmProduct>> = emptyMap(),
    productosGlobales: List<PharmProduct> = emptyList()
) {
    LaunchedEffect(busquedaProducto) {
        listaState.scrollToItem(0)
    }

    val totalGruposDirectorio = remember(gruposCompletos, gruposFiltrados) {
        gruposCompletos.ifEmpty { gruposFiltrados }.size
    }
    val mostrarBuscador = busquedaProducto.isNotEmpty() ||
        totalGruposDirectorio >= MINIMO_ITEMS_PARA_MOSTRAR_BUSCADOR

    Column(
        modifier = Modifier.fillMaxWidth().wrapContentHeight(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Título limpio "Proveedores" (Sin texto "Elige uno" ni botón "Pedir faltantes")
        Text(
            text = "Proveedores",
            style = EstiloApple.tituloSeccion.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp
            ),
            color = FDColors.TextPrimary,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        )

        // Buscador compacto cápsula
        if (mostrarBuscador) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp),
                shape = CircleShape,
                color = EstiloApple.fondoCampo,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = FeatherIcons.Search,
                        contentDescription = null,
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(15.dp)
                    )
                    val estadoTexto = rememberTextoSincronizado(busquedaProducto, onCambiarBusqueda)
                    val textoVisible = estadoTexto.value.text
                    BasicTextFieldAutoAjustable(
                        value = estadoTexto.value,
                        onValueChange = { estadoTexto.onValueChange(it) },
                        textStyle = EstiloApple.cuerpo.copy(
                            fontSize = 13.sp,
                            color = FDColors.TextPrimary
                        ),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .vioraKeyboard(
                                idCampo = "rep_buscar_directorio",
                                etiqueta = "Buscar proveedor o producto",
                                valorActual = textoVisible,
                                modo = ModoTecladoViora.ALFANUMERICO,
                                placeholder = "Buscar proveedor...",
                                alCambiarValor = { estadoTexto.onTextoDirecto(it) }
                            ),
                        decorationBox = { innerTextField ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (textoVisible.isEmpty()) {
                                    Text(
                                        text = "Buscar proveedor...",
                                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                        color = FDColors.TextTertiary
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                    if (busquedaProducto.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .toqueApple(enabled = true, onClick = { onCambiarBusqueda("") }),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = FeatherIcons.X,
                                contentDescription = "Limpiar búsqueda",
                                tint = FDColors.TextTertiary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }

        val itemsList = gruposFiltrados.entries.toList()
        if (itemsList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (busquedaProducto.isNotBlank()) "Sin coincidencias" else "Sin proveedores",
                        style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                        color = FDColors.TextPrimary
                    )
                    if (busquedaProducto.isNotBlank()) {
                        BotonPastilla(
                            texto = "Limpiar búsqueda",
                            onClick = { onCambiarBusqueda("") }
                        )
                    }
                }
            }
        } else {
            val proveedoresReales = remember(itemsList) {
                itemsList.filterNot { esProveedorPlaceholder(it.key) }
            }
            val sinProveedorEntry = remember(itemsList) {
                itemsList.firstOrNull { esProveedorPlaceholder(it.key) }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (proveedoresReales.isNotEmpty()) {
                    LazyColumn(
                        state = listaState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 560.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(
                            items = proveedoresReales,
                            key = { _, entry -> entry.key }
                        ) { _, (claveGrupo, productos) ->
                            val (ficha, avisoAmbiguedad) = resolverProveedorConAviso(
                                id = claveGrupo,
                                ruc = claveGrupo,
                                nombre = claveGrupo,
                                proveedores = proveedores
                            )
                            val nombreVisible = ficha?.nombre ?: claveGrupo
                            val carroProv = carritoMostradoDeFicha(
                                claves = clavesCarritoGrupo(claveGrupo, ficha),
                                pedidosPorProveedor = pedidosPorProveedor
                            )
                            val catalogoCompleto = gruposCompletos[claveGrupo]
                                ?: ficha?.id?.let { gruposCompletos[it] }
                                ?: ficha?.nombre?.let { gruposCompletos[it] }
                                ?: productos
                            val productosPedido = productosDelCarrito(
                                catalogoProveedor = catalogoCompleto,
                                catalogoGlobal = productosGlobales.ifEmpty { catalogoCompleto },
                                carro = carroProv
                            )
                            val resumenPedido = resumirCarritoProveedor(productosPedido, carroProv)

                            val estaSeleccionado = remember(proveedorSeleccionado, claveGrupo, ficha) {
                                proveedorSeleccionado != null && (
                                    proveedorSeleccionado == claveGrupo ||
                                        (ficha != null && (proveedorSeleccionado == ficha.id || proveedorSeleccionado.equals(ficha.nombre, ignoreCase = true)))
                                    )
                            }

                            FilaProveedorDirectorio(
                                proveedorNombre = nombreVisible,
                                proveedorFicha = ficha,
                                avisoAmbiguedad = avisoAmbiguedad,
                                productos = productos,
                                resumenPedido = resumenPedido,
                                esSinProveedor = false,
                                seleccionado = estaSeleccionado,
                                totalProductos = catalogoCompleto.size,
                                onClick = { onAbrirProveedor(claveGrupo) }
                            )
                        }
                    }
                }

                // "Sin proveedor habitual" al pie como fila discreta
                if (sinProveedorEntry != null) {
                    val claveSinProv = sinProveedorEntry.key
                    val totalSinProv = gruposCompletos.entries
                        .filter { esProveedorPlaceholder(it.key) }
                        .sumOf { it.value.size }
                        .takeIf { it > 0 }
                        ?: sinProveedorEntry.value.size
                    val sinProvSel = proveedorSeleccionado != null && esProveedorPlaceholder(proveedorSeleccionado)

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .toqueApple(enabled = true, onClick = { onAbrirProveedor(claveSinProv) }),
                        shape = RoundedCornerShape(12.dp),
                        color = if (sinProvSel) EstiloApple.fondoCampo else Color.Transparent,
                        border = if (sinProvSel) BorderStroke(1.5.dp, FDColors.TextPrimary) else null
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = FeatherIcons.Tag,
                                contentDescription = null,
                                tint = if (sinProvSel) FDColors.TextPrimary else FDColors.TextTertiary,
                                modifier = Modifier.size(16.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    text = "Sin proveedor habitual",
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = if (sinProvSel) FDColors.TextPrimary else FDColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (totalSinProv == 1) "1 producto por asignar" else "$totalSinProv productos por asignar",
                                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                    color = FDColors.TextTertiary,
                                    maxLines = 1
                                )
                            }
                            Icon(
                                imageVector = FeatherIcons.ChevronRight,
                                contentDescription = "Abrir productos sin proveedor",
                                tint = if (sinProvSel) FDColors.TextPrimary else FDColors.TextTertiary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fila compacta de proveedor (~72.dp, bordes 16.dp) sin divisiones internas.
 */
@Composable
private fun FilaProveedorDirectorio(
    proveedorNombre: String,
    proveedorFicha: Proveedor?,
    avisoAmbiguedad: String? = null,
    productos: List<PharmProduct>,
    resumenPedido: ResumenPedidoCarrito,
    esSinProveedor: Boolean,
    seleccionado: Boolean = false,
    totalProductos: Int = productos.size,
    onClick: () -> Unit
) {
    val iniciales = if (esSinProveedor) "SP" else proveedorNombre.trim().take(2).uppercase().ifBlank { "··" }

    val rucTexto = proveedorFicha?.idFiscal?.takeIf { it.isNotBlank() }?.let { "RUC $it" } ?: "Sin RUC"

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (seleccionado) EstiloApple.fondoCampo else Color.Transparent,
        border = if (seleccionado) BorderStroke(1.5.dp, FDColors.TextPrimary) else null,
        shadowElevation = if (seleccionado) 1.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .clip(RoundedCornerShape(16.dp))
            .toqueApple(enabled = true, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(EstiloApple.fondoPista),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = iniciales,
                    style = EstiloApple.auxiliar.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextSecondary
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (esSinProveedor) "Sin proveedor habitual" else proveedorNombre,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = rucTexto,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = FDColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
