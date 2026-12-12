package com.app.administradorfarmadon.inventario.etiquetasmasivas.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.etiquetasmasivas.logica.EtiquetasMasivasUiState
import com.app.administradorfarmadon.inventario.etiquetasmasivas.logica.EtiquetasMasivasViewModel
import com.app.administradorfarmadon.inventario.etiquetasmasivas.logica.FiltroEtiquetasMasivas
import com.app.administradorfarmadon.inventario.etiquetasmasivas.logica.ItemEtiquetaMasiva
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import java.util.Locale

/**
 * Modal estilo Apple iPadOS para selección e impresión masiva de etiquetas (código de barras y precio).
 */
@Composable
fun EtiquetasMasivasSheetApple(
    uiState: EtiquetasMasivasUiState,
    sucursalActualNombre: String,
    productosSede: List<PharmProduct>,
    catalogoItems: List<ItemEtiquetaMasiva>,
    onBusquedaChange: (String) -> Unit,
    onSeleccionarFiltro: (FiltroEtiquetasMasivas) -> Unit,
    onToggleIncluirPrecio: (Boolean) -> Unit,
    onAjustarCopias: (String, Int) -> Unit,
    onSeleccionarPendientes: () -> Unit,
    onLimpiarSeleccion: () -> Unit,
    onImprimir: () -> Unit,
    onCerrar: () -> Unit
) {
    val filtrados = remember(catalogoItems, uiState.busqueda, uiState.filtro, uiState.copiasPorClave) {
        val q = uiState.busqueda.trim().lowercase(Locale.getDefault())
        catalogoItems.filter { item ->
            val cumpleFiltro = when (uiState.filtro) {
                FiltroEtiquetasMasivas.TODOS -> true
                FiltroEtiquetasMasivas.CON_STOCK -> item.tieneStock
                FiltroEtiquetasMasivas.SELECCIONADOS -> (uiState.copiasPorClave[item.clave] ?: 0) > 0
            }
            val cumpleBusq = q.isBlank() ||
                item.tituloImpresion.lowercase(Locale.getDefault()).contains(q) ||
                item.codigoFinal.lowercase(Locale.getDefault()).contains(q)
            cumpleFiltro && cumpleBusq
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
    ) {
        // Cabecera abierta sobre el lienzo (sin caja ni bordes)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .padding(top = 18.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .toqueApple(onClick = onCerrar)
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = "Volver a Inventario",
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "Inventario",
                        color = EstiloApple.acento,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Text(
                    text = "Etiquetas masivas",
                    color = EstiloApple.textoTitulo,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (uiState.incluirPrecio) "Con precio" else "Solo código",
                    color = if (uiState.incluirPrecio) EstiloApple.acento else EstiloApple.textoSecundario,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (uiState.incluirPrecio) EstiloApple.acento.copy(alpha = 0.12f)
                            else EstiloApple.fondoPista
                        )
                        .toqueApple { onToggleIncluirPrecio(!uiState.incluirPrecio) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                )

                val puedeImprimir = !uiState.imprimiendo && uiState.totalEtiquetas > 0
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (puedeImprimir) EstiloApple.acento else EstiloApple.fondoPista)
                        .toqueApple(enabled = puedeImprimir, onClick = onImprimir)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (uiState.imprimiendo) {
                        CargaApple(size = 13.dp, strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Print,
                            contentDescription = null,
                            tint = if (puedeImprimir) Color.White else EstiloApple.textoMuted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    val textoImprimir = when {
                        uiState.imprimiendo && uiState.progresoImpresion != null ->
                            "Generando ${uiState.progresoImpresion.first} de ${uiState.progresoImpresion.second}…"
                        uiState.imprimiendo -> "Imprimiendo…"
                        uiState.totalEtiquetas > 0 -> "Imprimir (${uiState.totalEtiquetas})"
                        else -> "Imprimir"
                    }
                    Text(
                        text = textoImprimir,
                        color = if (puedeImprimir) Color.White else EstiloApple.textoMuted,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.7f), thickness = 0.5.dp)

                // Filtros y acciones rápidas
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BuscadorApple(
                            texto = uiState.busqueda,
                            onTextoCambiado = onBusquedaChange,
                            marcador = "Buscar producto o código de barras…",
                            onEnviar = {},
                            forma = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                        )

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(EstiloApple.fondoPista)
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            FiltroEtiquetasMasivas.entries.forEach { opcion ->
                                val activo = opcion == uiState.filtro
                                Text(
                                    text = opcion.etiqueta,
                                    color = if (activo) EstiloApple.textoTitulo else EstiloApple.textoSecundario,
                                    fontSize = 12.sp,
                                    fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (activo) EstiloApple.fondoTarjeta else Color.Transparent)
                                        .toqueApple { onSeleccionarFiltro(opcion) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Seleccionar con stock",
                                color = EstiloApple.acento,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(EstiloApple.acento.copy(alpha = 0.10f))
                                    .toqueApple(onClick = onSeleccionarPendientes)
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                            if (uiState.totalEtiquetas > 0) {
                                Text(
                                    text = "Limpiar selección",
                                    color = EstiloApple.textoSecundario,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(EstiloApple.fondoPista)
                                        .toqueApple(onClick = onLimpiarSeleccion)
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Text(
                            text = "${uiState.totalItemsSeleccionados} ítems · ${uiState.totalEtiquetas} etiquetas",
                            color = EstiloApple.textoSecundario,
                            fontSize = 12.sp
                        )
                    }

                    uiState.error?.let { msg ->
                        Surface(
                            color = EstiloApple.rojo.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = msg,
                                color = EstiloApple.rojo,
                                fontSize = 12.5.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    uiState.mensajeExito?.let { msg ->
                        Surface(
                            color = EstiloApple.verde.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = msg,
                                color = EstiloApple.verde,
                                fontSize = 12.5.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                // Tabla agrupada
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 18.dp)
                ) {
                    Surface(
                        color = EstiloApple.fondoTarjeta,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (filtrados.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "No hay productos para mostrar en este filtro.",
                                    color = EstiloApple.textoSecundario,
                                    fontSize = 13.5.sp
                                )
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(EstiloApple.fondoPista.copy(alpha = 0.45f))
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "PRODUCTO · CÓDIGO",
                                        style = EstiloApple.tituloColumna,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "PRECIO",
                                        style = EstiloApple.tituloColumna,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(100.dp)
                                    )
                                    Text(
                                        text = "COPIAS",
                                        style = EstiloApple.tituloColumna,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(140.dp)
                                    )
                                }
                                HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)

                                LazyColumn(modifier = Modifier.fillMaxSize()) {
                                    itemsIndexed(
                                        items = filtrados,
                                        key = { _, item -> item.clave }
                                    ) { index, item ->
                                        val copias = uiState.copiasPorClave[item.clave] ?: 0
                                        FilaEtiquetaMasiva(
                                            item = item,
                                            copias = copias,
                                            onAjustarCopias = { nuevas -> onAjustarCopias(item.clave, nuevas) }
                                        )
                                        if (index < filtrados.lastIndex) {
                                            HorizontalDivider(
                                                color = EstiloApple.bordeTarjeta.copy(alpha = 0.55f),
                                                thickness = 0.5.dp,
                                                modifier = Modifier.padding(horizontal = 16.dp)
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

@Composable
private fun FilaEtiquetaMasiva(
    item: ItemEtiquetaMasiva,
    copias: Int,
    onAjustarCopias: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = item.tituloImpresion,
                color = EstiloApple.textoTitulo,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val codigoTxt = item.codigoFinal.ifBlank { "Sin código registrado" }
            Text(
                text = codigoTxt,
                color = if (item.codigoFinal.isBlank()) EstiloApple.rojo else EstiloApple.textoSecundario,
                fontSize = 11.5.sp
            )
        }

        Text(
            text = if (item.precioVenta > 0.0) String.format(Locale.US, "S/ %.2f", item.precioVenta) else "Sin precio",
            color = EstiloApple.textoTitulo,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.width(100.dp)
        )

        Row(
            modifier = Modifier.width(140.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (copias <= 0) {
                Text(
                    text = "+ Agregar",
                    color = EstiloApple.acento,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(EstiloApple.acento.copy(alpha = 0.10f))
                        .toqueApple(enabled = item.codigoFinal.isNotBlank()) { onAjustarCopias(1) }
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista)
                            .toqueApple { onAjustarCopias(copias - 1) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Restar",
                            tint = EstiloApple.textoTitulo,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = copias.toString(),
                        color = EstiloApple.textoTitulo,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.widthIn(min = 20.dp),
                        textAlign = TextAlign.Center
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista)
                            .toqueApple { onAjustarCopias(copias + 1) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Sumar",
                            tint = EstiloApple.textoTitulo,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}
