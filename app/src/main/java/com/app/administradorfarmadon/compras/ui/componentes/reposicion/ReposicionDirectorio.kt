package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.logica.agregarCarrosPlaceholder
import com.app.administradorfarmadon.compras.logica.clavesCarritoGrupo
import com.app.administradorfarmadon.compras.logica.esProveedorPlaceholder
import com.app.administradorfarmadon.compras.logica.resolverProveedorConAviso
import com.app.administradorfarmadon.compras.ui.componentes.CampoBuscadorModerno
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import java.util.Locale

/**
 * Índice-libro de Reposición: cada proveedor es un capítulo con su pedido.
 * Cabecera con totales vivos + tarjetas de capítulo (avatar, RUC, críticos,
 * pedido en curso). Al elegir un capítulo, el panel abre su detalle.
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
    proveedores: List<Proveedor> = emptyList()
) {
    // Totales vivos del índice (se recalculan con cada trazo del pedido).
    val totalCapitulos = gruposFiltrados.size
    val totalProductos = remember(gruposFiltrados) { gruposFiltrados.values.sumOf { it.size } }
    val capitulosEnPedido = remember(gruposFiltrados, pedidosPorProveedor) {
        gruposFiltrados.keys.count { clave ->
            val esSinProveedor = esProveedorPlaceholder(clave)
            val carro = if (esSinProveedor) {
                agregarCarrosPlaceholder(pedidosPorProveedor)
            } else {
                val ficha = resolverProveedorConAviso(id = clave, ruc = clave, nombre = clave, proveedores = proveedores).first
                clavesCarritoGrupo(clave, ficha).firstNotNullOfOrNull { pedidosPorProveedor[it] } ?: emptyMap()
            }
            carro.any { it.value > 0 }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(s.padCardLarge)
    ) {
        // Buscador arriba como único elemento de cabecera
        CampoBuscadorModerno(
            busqueda = busquedaProducto,
            onBusquedaChange = onCambiarBusqueda,
            placeholder = "Buscar producto o categoría…",
            altura = s.inputMinH
        )

        Spacer(modifier = Modifier.height(s.gapMedium))

        // Lomo del libro: título + totales vivos
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    "ÍNDICE DE PROVEEDORES",
                    style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp),
                    color = FDColors.TextTertiary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$totalCapitulos proveedores · $totalProductos productos",
                    style = FDType.BodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary
                )
            }
            if (capitulosEnPedido > 0) {
                Surface(
                    color = FDColors.Primary.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(s.radiusChip),
                    border = BorderStroke(0.8.dp, FDColors.Primary.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = "$capitulosEnPedido con pedido",
                        style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Black),
                        color = FDColors.Primary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Inset Grouped Table Card (iPadOS Style)
        Surface(
            color = FDColors.Surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(0.8.dp, FDColors.Border),
            modifier = Modifier.fillMaxSize()
        ) {
            val itemsList = gruposFiltrados.entries.toList()
            LazyColumn(
                state = listaState,
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(
                    items = itemsList,
                    key = { _, entry -> entry.key }
                ) { index, (claveGrupo, productos) ->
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
                        clavesCarritoGrupo(claveGrupo, ficha).firstNotNullOfOrNull { pedidosPorProveedor[it] } ?: emptyMap()
                    }

                    FilaProveedorDirectorio(
                        proveedorNombre = nombreVisible,
                        proveedorFicha = ficha,
                        avisoAmbiguedad = avisoAmbiguedad,
                        productos = productos,
                        carroProv = carroProv,
                        simboloMoneda = simboloMoneda,
                        esSinProveedor = esSinProveedor,
                        s = s,
                        onClick = { onAbrirProveedor(claveGrupo) }
                    )

                    if (index < itemsList.lastIndex) {
                        HorizontalDivider(
                            color = FDColors.Border.copy(alpha = 0.4f),
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 14.dp)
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
    proveedorFicha: com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor?,
    avisoAmbiguedad: String? = null,
    productos: List<PharmProduct>,
    carroProv: Map<String, Int>,
    simboloMoneda: String,
    esSinProveedor: Boolean,
    s: MedidaAdaptativa,
    onClick: () -> Unit
) {
    val productosEnPedido = carroProv.count { it.value > 0 }
    val unidadesEnPedido = carroProv.values.sum()
    val subtotalProv = productos.sumOf { (carroProv[it.id] ?: 0) * it.purchasePrice }
    val iniciales = proveedorNombre.trim().take(2).uppercase().ifBlank { "··" }
    val lineaSecundaria = when {
        esSinProveedor -> "${productos.size} productos sin afiliar · vincúlalos desde su ficha"
        proveedorFicha != null && proveedorFicha.idFiscal.isNotBlank() ->
            "${productos.size} productos · RUC ${proveedorFicha.idFiscal}"
        avisoAmbiguedad != null ->
            "${productos.size} productos · $avisoAmbiguedad"
        else -> "${productos.size} productos suministrados"
    }

    // Fila Inset Grouped limpia estilo iPadOS (sin cajas oscuras anidadas)
    Surface(
        onClick = onClick,
        color = if (productosEnPedido > 0) FDColors.Primary.copy(alpha = 0.08f) else Color.Transparent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Sello del capítulo: iniciales
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (productosEnPedido > 0) FDColors.Primary.copy(alpha = 0.16f)
                        else FDColors.SurfaceElevated
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = iniciales,
                    style = FDType.Numeric.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    color = if (productosEnPedido > 0) FDColors.Primary else FDColors.TextSecondary
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (esSinProveedor) "SIN PROVEEDOR" else proveedorNombre,
                    style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 13.5.sp),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = lineaSecundaria,
                    style = FDType.BodySmall.copy(fontSize = 11.5.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (productosEnPedido > 0) {
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        color = FDColors.Primary.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.8.dp, FDColors.Primary.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "$unidadesEnPedido und en pedido · $simboloMoneda ${String.format(Locale.US, "%.2f", subtotalProv)}",
                            style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.Primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Ver catálogo",
                tint = FDColors.TextTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
