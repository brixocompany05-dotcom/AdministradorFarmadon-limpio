package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterLogic
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterState
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.ProveedorFiltroInventario
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.SortOption
import java.util.Locale

fun textoEncabezadoFiltros(filtrados: Int, total: Int, deTodaLaSede: Boolean): String = when {
    total <= 0 && deTodaLaSede -> "Sin productos"
    total <= 0 -> "Cargando…"
    else -> "$filtrados de $total"
}

fun textoConteoProductos(conteo: Int): String = when {
    conteo <= 0 -> "0"
    conteo == 1 -> "1"
    else -> "$conteo"
}

/**
 * Panel flotante de filtros simple y directo al estilo Apple iPadOS.
 *
 * Muestra únicamente lo esencial sin duplicar las pestañas principales:
 * 1. Categoría (si existen)
 * 2. Opciones rápidas (Con receta / Refrigerados, solo si existen productos)
 * 3. Ubicación (si existen ubicaciones)
 * 4. Ordenar (control segmentado de 1 toque: A–Z | Recientes | Antiguos)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterSidePanel(
    filterState: InventarioFilterState,
    products: List<PharmProduct>,
    modifier: Modifier = Modifier,
    onClose: () -> Unit,
    onToggleEstadoStock: (String) -> Unit,
    onToggleClasificacion: (String) -> Unit,
    onToggleCategoria: (String) -> Unit,
    onToggleProveedor: (String) -> Unit,
    onPrecioMaxChanged: (Float) -> Unit,
    onUbicacionChanged: (String) -> Unit,
    onToggleSoloConLotes: () -> Unit,
    onToggleRequiereReceta: () -> Unit,
    onToggleSoloRefrigerados: () -> Unit,
    onToggleStockBajoMinimo: () -> Unit,
    onToggleSoloSinPrecio: () -> Unit = {},
    onToggleSoloAgotados: () -> Unit = {},
    onClearAll: () -> Unit,
    ubicaciones: List<String> = emptyList(),
    categorias: List<String> = emptyList(),
    proveedores: List<ProveedorFiltroInventario> = emptyList(),
    opcionesCompletas: Boolean = true,
    opcionOrden: SortOption? = SortOption.ALFABETICO_AZ,
    onSortSelected: (SortOption) -> Unit = {}
) {
    val conteoFiltrados = remember(products, filterState) {
        InventarioFilterLogic.applyFilters(products, filterState).size
    }
    val filtrosActivos = remember(filterState) {
        InventarioFilterLogic.contarFiltrosActivos(filterState)
    }

    val conteosCat = remember(products, categorias) {
        categorias.associateWith { cat ->
            products.count { InventarioFilterLogic.categoriasDe(it).contains(cat) }
        }
    }
    val categoriasDisponibles = remember(categorias, conteosCat) {
        categorias.filter { (conteosCat[it] ?: 0) > 0 }
    }

    val countReceta = remember(products) { products.count { InventarioFilterLogic.esReceta(it) } }
    val countRefrigerado = remember(products) { products.count { InventarioFilterLogic.esRefrigerado(it) } }
    val countSinPrecio = remember(products) { products.count { InventarioFilterLogic.esSinPrecio(it) } }
    val countAgotados = remember(products) { products.count { InventarioFilterLogic.esAgotado(it) } }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
        ) {
            // Cabecera compacta Apple
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Filtros",
                        color = EstiloApple.textoTitulo,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = textoEncabezadoFiltros(conteoFiltrados, products.size, opcionesCompletas),
                        color = EstiloApple.textoSecundario,
                        fontSize = 12.5.sp,
                        style = EstiloApple.auxiliar.copy(fontFeatureSettings = "tnum")
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (filtrosActivos > 0) {
                        Text(
                            text = "Limpiar",
                            color = EstiloApple.rojo,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .toqueApple(onClick = onClearAll)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "Listo",
                        color = EstiloApple.acento,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .toqueApple(onClick = onClose)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }

            HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f), thickness = 0.5.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // 1. Ordenar (control segmentado directo de 1 toque)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ORDENAR",
                        style = EstiloApple.tituloColumna
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(EstiloApple.fondoPista)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val opcionesOrden = listOf(
                            SortOption.ALFABETICO_AZ to "A–Z",
                            SortOption.FECHA_CREACION to "Recientes",
                            SortOption.FECHA_ANTIGUOS to "Antiguos"
                        )
                        opcionesOrden.forEach { (op, etiqueta) ->
                            val activo = opcionOrden == op
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (activo) EstiloApple.segmentoActivo else Color.Transparent)
                                    .toqueApple(enabled = !activo) { onSortSelected(op) }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = etiqueta,
                                    color = if (activo) EstiloApple.textoTitulo else EstiloApple.textoSecundario,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // 2. Categoría (solo si existen categorías con productos)
                if (categoriasDisponibles.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "CATEGORÍA",
                            style = EstiloApple.tituloColumna
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            categoriasDisponibles.forEach { cat ->
                                val seleccionado = cat in filterState.categorias
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (seleccionado) EstiloApple.acento else EstiloApple.fondoPista)
                                        .toqueApple { onToggleCategoria(cat) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = cat,
                                        color = if (seleccionado) Color.White else EstiloApple.textoTitulo,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                    Text(
                                        text = (conteosCat[cat] ?: 0).toString(),
                                        color = if (seleccionado) Color.White.copy(alpha = 0.85f) else EstiloApple.textoSecundario,
                                        fontSize = 11.5.sp,
                                        style = EstiloApple.auxiliar.copy(fontFeatureSettings = "tnum")
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Ubicación (solo si existen ubicaciones)
                if (ubicaciones.isNotEmpty()) {
                    SelectorUbicacionApple(
                        valorActual = filterState.ubicacion.ifBlank { "Todas" },
                        opciones = listOf("Todas") + ubicaciones,
                        onSeleccionar = { elegida ->
                            onUbicacionChanged(if (elegida == "Todas") "" else elegida)
                        }
                    )
                }

                // 4. Condición (solo si hay casos en la sede o el filtro ya está encendido)
                val mostrarReceta = countReceta > 0 || filterState.requiereReceta
                val mostrarRefrigerado = countRefrigerado > 0 || filterState.soloRefrigerados
                val mostrarSinPrecio = countSinPrecio > 0 || filterState.soloSinPrecio
                val mostrarAgotados = countAgotados > 0 || filterState.soloAgotados
                if (mostrarReceta || mostrarRefrigerado || mostrarSinPrecio || mostrarAgotados) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "CONDICIÓN",
                            style = EstiloApple.tituloColumna,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                        if (mostrarReceta) {
                            FilaSwitchSimple(
                                etiqueta = "Con receta médica",
                                conteo = countReceta,
                                checked = filterState.requiereReceta,
                                onCheckedChange = { onToggleRequiereReceta() }
                            )
                        }
                        if (mostrarRefrigerado) {
                            FilaSwitchSimple(
                                etiqueta = "Refrigerados",
                                conteo = countRefrigerado,
                                checked = filterState.soloRefrigerados,
                                onCheckedChange = { onToggleSoloRefrigerados() }
                            )
                        }
                        if (mostrarSinPrecio) {
                            FilaSwitchSimple(
                                etiqueta = "Sin precio de venta",
                                conteo = countSinPrecio,
                                checked = filterState.soloSinPrecio,
                                onCheckedChange = { onToggleSoloSinPrecio() }
                            )
                        }
                        if (mostrarAgotados) {
                            FilaSwitchSimple(
                                etiqueta = "Solo agotados (0)",
                                conteo = countAgotados,
                                checked = filterState.soloAgotados,
                                onCheckedChange = { onToggleSoloAgotados() }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectorUbicacionApple(
    valorActual: String,
    opciones: List<String>,
    onSeleccionar: (String) -> Unit
) {
    var expandido by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "UBICACIÓN",
            style = EstiloApple.tituloColumna
        )
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(EstiloApple.fondoPista)
                    .clickable { expandido = true }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = valorActual,
                    color = EstiloApple.textoTitulo,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = EstiloApple.textoSecundario,
                    modifier = Modifier.size(18.dp)
                )
            }

            DropdownMenu(
                expanded = expandido,
                onDismissRequest = { expandido = false },
                containerColor = EstiloApple.fondoTarjeta
            ) {
                opciones.forEach { op ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = op,
                                color = if (op == valorActual) EstiloApple.acento else EstiloApple.textoTitulo,
                                fontSize = 13.5.sp,
                                fontWeight = if (op == valorActual) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            expandido = false
                            onSeleccionar(op)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FilaSwitchSimple(
    etiqueta: String,
    conteo: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = etiqueta,
                color = EstiloApple.textoTitulo,
                fontSize = 13.5.sp
            )
            Text(
                text = conteo.toString(),
                color = EstiloApple.textoMuted,
                fontSize = 12.sp,
                style = EstiloApple.auxiliar.copy(fontFeatureSettings = "tnum")
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = EstiloApple.verde,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = EstiloApple.fondoCampo,
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

fun precioComoTexto(precioMax: Float): String =
    if (precioMax >= Float.MAX_VALUE) "" else String.format(Locale.US, "%.2f", precioMax)
