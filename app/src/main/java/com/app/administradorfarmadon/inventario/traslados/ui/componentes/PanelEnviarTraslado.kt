package com.app.administradorfarmadon.inventario.traslados.ui.componentes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaAccionLoteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.traslados.logica.LineaBorradorTraslado
import com.app.administradorfarmadon.inventario.traslados.logica.TrasladosReglas
import com.app.administradorfarmadon.inventario.traslados.logica.TrasladosUiState
import compose.icons.FeatherIcons
import compose.icons.feathericons.ArrowRight
import compose.icons.feathericons.Check
import compose.icons.feathericons.MapPin
import compose.icons.feathericons.Minus
import compose.icons.feathericons.Package
import compose.icons.feathericons.Plus
import compose.icons.feathericons.Send
import compose.icons.feathericons.X

/**
 * Panel de creación y envío de traslado entre sedes (42% catálogo / 58% hoja de envío).
 *
 * Sigue estética Apple HIG + M3E 2026+: superficies limpias de una sola capa,
 * listas Inset Grouped con divisores de 0.5dp, cifras tabulares (`tnum`) y cero
 * tarjetas anidadas.
 */
@Composable
internal fun PanelEnviarTraslado(
    uiState: TrasladosUiState,
    sucursalActualNombre: String,
    otrasSedes: List<Sucursal>,
    productosOrigen: List<PharmProduct>,
    onSeleccionarDestino: (String, String) -> Unit,
    onBusquedaChange: (String) -> Unit,
    onAgregarProducto: (PharmProduct) -> Unit,
    onCambiarLoteLinea: (Int, String) -> Unit,
    onCambiarCantidadLinea: (Int, Double) -> Unit,
    onAgregarOtroLote: (Int) -> Unit,
    onQuitarLinea: (Int) -> Unit,
    onNotaChange: (String) -> Unit,
    onEnviarTraslado: () -> Unit,
    modifier: Modifier = Modifier
) {
    val productosFiltrados = remember(productosOrigen, uiState.busquedaProducto) {
        TrasladosReglas.productosTransferibles(productosOrigen, uiState.busquedaProducto)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        BarraRutaTraslado(
            sucursalActualNombre = sucursalActualNombre,
            otrasSedes = otrasSedes,
            destinoSeleccionadoId = uiState.sucursalDestinoId,
            onSeleccionarDestino = onSeleccionarDestino
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val esTabletAncho = maxWidth >= 820.dp
            if (esTabletAncho) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    PanelCatalogoOrigen(
                        busqueda = uiState.busquedaProducto,
                        productosFiltrados = productosFiltrados,
                        productosOrigen = productosOrigen,
                        onBusquedaChange = onBusquedaChange,
                        onAgregarProducto = onAgregarProducto,
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight()
                    )
                    PanelHojaEnvio(
                        uiState = uiState,
                        onCambiarLoteLinea = onCambiarLoteLinea,
                        onCambiarCantidadLinea = onCambiarCantidadLinea,
                        onAgregarOtroLote = onAgregarOtroLote,
                        onQuitarLinea = onQuitarLinea,
                        onNotaChange = onNotaChange,
                        onEnviarTraslado = onEnviarTraslado,
                        modifier = Modifier
                            .weight(0.56f)
                            .fillMaxHeight()
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    PanelCatalogoOrigen(
                        busqueda = uiState.busquedaProducto,
                        productosFiltrados = productosFiltrados,
                        productosOrigen = productosOrigen,
                        onBusquedaChange = onBusquedaChange,
                        onAgregarProducto = onAgregarProducto,
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxWidth()
                    )
                    PanelHojaEnvio(
                        uiState = uiState,
                        onCambiarLoteLinea = onCambiarLoteLinea,
                        onCambiarCantidadLinea = onCambiarCantidadLinea,
                        onAgregarOtroLote = onAgregarOtroLote,
                        onQuitarLinea = onQuitarLinea,
                        onNotaChange = onNotaChange,
                        onEnviarTraslado = onEnviarTraslado,
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun BarraRutaTraslado(
    sucursalActualNombre: String,
    otrasSedes: List<Sucursal>,
    destinoSeleccionadoId: String,
    onSeleccionarDestino: (String, String) -> Unit
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(EstiloApple.fondoPista),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FeatherIcons.MapPin,
                        contentDescription = null,
                        tint = EstiloApple.textoSecundario,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Column {
                    Text(
                        text = "Origen",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                        color = EstiloApple.textoMuted
                    )
                    Text(
                        text = sucursalActualNombre.ifBlank { "Sede actual" },
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = EstiloApple.textoTitulo,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Icon(
                imageVector = FeatherIcons.ArrowRight,
                contentDescription = null,
                tint = EstiloApple.textoMuted,
                modifier = Modifier.size(16.dp)
            )

            Text(
                text = "Destino:",
                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                color = EstiloApple.textoSecundario
            )

            if (otrasSedes.isEmpty()) {
                Text(
                    text = "No hay otras sedes activas",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                    color = EstiloApple.textoMuted
                )
            } else {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    otrasSedes.forEach { sede ->
                        val elegida = sede.id == destinoSeleccionadoId
                        PildoraDestinoSede(
                            nombre = sede.nombre,
                            elegida = elegida,
                            onClick = { onSeleccionarDestino(sede.id, sede.nombre) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PildoraDestinoSede(
    nombre: String,
    elegida: Boolean,
    onClick: () -> Unit
) {
    val fondo by animateColorAsState(
        targetValue = if (elegida) EstiloApple.acento.copy(alpha = 0.12f) else EstiloApple.fondoPista,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "fondoDestino"
    )
    val borde by animateColorAsState(
        targetValue = if (elegida) EstiloApple.acento else EstiloApple.bordeTarjeta,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "bordeDestino"
    )
    Row(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clip(CircleShape)
            .background(fondo)
            .border(
                width = if (elegida) 1.dp else 0.5.dp,
                color = borde,
                shape = CircleShape
            )
            .toqueApple(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (elegida) {
            Icon(
                imageVector = FeatherIcons.Check,
                contentDescription = null,
                tint = EstiloApple.acento,
                modifier = Modifier.size(13.dp)
            )
        }
        Text(
            text = nombre,
            color = if (elegida) EstiloApple.acento else EstiloApple.textoTitulo,
            fontSize = 13.sp,
            fontWeight = if (elegida) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PanelCatalogoOrigen(
    busqueda: String,
    productosFiltrados: List<PharmProduct>,
    productosOrigen: List<PharmProduct>,
    onBusquedaChange: (String) -> Unit,
    onAgregarProducto: (PharmProduct) -> Unit,
    modifier: Modifier = Modifier
) {
    TarjetaAccionLoteApple(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Disponible en esta sede",
                style = EstiloApple.tituloSeccion.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = EstiloApple.textoTitulo
            )
            Text(
                text = "${productosFiltrados.size} mostrados",
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontFeatureSettings = "tnum"),
                color = EstiloApple.textoMuted
            )
        }

        BuscadorApple(
            texto = busqueda,
            onTextoCambiado = onBusquedaChange,
            marcador = "Buscar o escanear producto",
            onEnviar = {
                val q = busqueda.trim()
                val exacto = productosOrigen.firstOrNull { prod ->
                    TrasladosReglas.tieneStockTransferible(prod) &&
                        (prod.code.equals(q, ignoreCase = true) ||
                            prod.secondaryCodes.any { c -> c.equals(q, ignoreCase = true) })
                } ?: productosFiltrados.singleOrNull()
                if (exacto != null) {
                    onAgregarProducto(exacto)
                    onBusquedaChange("")
                }
            },
            forma = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
        )

        if (productosFiltrados.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = FeatherIcons.Package,
                        contentDescription = null,
                        tint = EstiloApple.textoMuted,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = if (busqueda.isBlank()) {
                            "No hay productos con stock disponible para trasladar."
                        } else {
                            "Sin coincidencias para \"$busqueda\"."
                        },
                        style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                        color = EstiloApple.textoSecundario,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                itemsIndexed(
                    items = productosFiltrados,
                    key = { _, prod -> prod.id },
                    contentType = { _, _ -> "catalogo_traslado" }
                ) { indice, prod ->
                    if (indice > 0) {
                        HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                    }
                    FilaProductoCatalogoTraslado(
                        producto = prod,
                        onAgregar = { onAgregarProducto(prod) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FilaProductoCatalogoTraslado(
    producto: PharmProduct,
    onAgregar: () -> Unit
) {
    val stockVisible = remember(producto) { TrasladosReglas.stockTransferibleVisible(producto) }
    val unidad = producto.empaque.ifBlank { "und" }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .toqueApple(onClick = onAgregar)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = producto.name,
                color = EstiloApple.textoTitulo,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = buildString {
                    append("${TrasladosReglas.formatearCantidad(stockVisible)} $unidad disponibles")
                    if (producto.code.isNotBlank()) {
                        append(" · ${producto.code}")
                    }
                },
                style = EstiloApple.auxiliar.copy(
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = EstiloApple.textoSecundario,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = FeatherIcons.Plus,
                contentDescription = "Agregar al envío",
                tint = EstiloApple.acento,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun PanelHojaEnvio(
    uiState: TrasladosUiState,
    onCambiarLoteLinea: (Int, String) -> Unit,
    onCambiarCantidadLinea: (Int, Double) -> Unit,
    onAgregarOtroLote: (Int) -> Unit,
    onQuitarLinea: (Int) -> Unit,
    onNotaChange: (String) -> Unit,
    onEnviarTraslado: () -> Unit,
    modifier: Modifier = Modifier
) {
    TarjetaAccionLoteApple(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Productos a enviar",
                style = EstiloApple.tituloSeccion.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = EstiloApple.textoTitulo
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            if (uiState.borrador.isNotEmpty()) EstiloApple.acento else EstiloApple.textoMuted
                        )
                )
                Text(
                    text = if (uiState.borrador.isEmpty()) {
                        "Sin ítems"
                    } else {
                        "${uiState.totalLineas} ${if (uiState.totalLineas == 1) "línea" else "líneas"} · ${TrasladosReglas.formatearCantidad(uiState.totalUnidades)} unid."
                    },
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = EstiloApple.textoSecundario
                )
            }
        }

        if (uiState.borrador.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = FeatherIcons.Send,
                        contentDescription = null,
                        tint = EstiloApple.textoMuted,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = "Toca un producto de la izquierda para armar el traslado.",
                        style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                        color = EstiloApple.textoSecundario,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                itemsIndexed(
                    items = uiState.borrador,
                    key = { idx, linea -> "${linea.producto.id}_${linea.loteSeleccionado.numero}_$idx" },
                    contentType = { _, _ -> "linea_borrador_traslado" }
                ) { idx, linea ->
                    if (idx > 0) {
                        HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                    }
                    val lotesUsadosProd = uiState.borrador
                        .filter { it.producto.id == linea.producto.id }
                        .map { it.loteSeleccionado.numero }
                        .toSet()
                    val tieneOtroLoteLibre = linea.lotesDisponibles.any { it.numero !in lotesUsadosProd }
                    FilaBorradorTrasladoLimpia(
                        linea = linea,
                        tieneOtroLoteLibre = tieneOtroLoteLibre,
                        habilitado = !uiState.enviando,
                        onCambiarLote = { onCambiarLoteLinea(idx, it) },
                        onCambiarCantidad = { onCambiarCantidadLinea(idx, it) },
                        onAgregarOtroLote = { onAgregarOtroLote(idx) },
                        onQuitar = { onQuitarLinea(idx) }
                    )
                }
            }
        }

        HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)

        CampoNotaTraslado(
            nota = uiState.nota,
            habilitado = !uiState.enviando,
            onNotaChange = onNotaChange
        )

        val puedeEnviar = !uiState.enviando &&
            uiState.borrador.isNotEmpty() &&
            uiState.sucursalDestinoId.isNotBlank()
        val textoBoton = when {
            uiState.enviando -> "Enviando traslado…"
            uiState.sucursalDestinoId.isBlank() -> "Elige una sede destino"
            uiState.borrador.isEmpty() -> "Agrega productos"
            else -> "Enviar a ${uiState.sucursalDestinoNombre}"
        }
        BotonPastilla(
            texto = textoBoton,
            icono = FeatherIcons.Send,
            principal = true,
            habilitado = puedeEnviar,
            cargando = uiState.enviando,
            onClick = onEnviarTraslado,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .bounceClick()
        )
    }
}

@Composable
private fun FilaBorradorTrasladoLimpia(
    linea: LineaBorradorTraslado,
    tieneOtroLoteLibre: Boolean,
    habilitado: Boolean,
    onCambiarLote: (String) -> Unit,
    onCambiarCantidad: (Double) -> Unit,
    onAgregarOtroLote: () -> Unit,
    onQuitar: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp, horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = linea.producto.name,
                color = EstiloApple.textoTitulo,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable(enabled = habilitado, onClick = onQuitar),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = FeatherIcons.X,
                    contentDescription = "Quitar línea",
                    tint = EstiloApple.textoMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Lotes disponibles (FEFO)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            linea.lotesDisponibles.forEach { lote ->
                val activo = lote.numero == linea.loteSeleccionado.numero
                val venceTexto = if (lote.vencimiento.isNotBlank()) " · ${lote.vencimiento}" else ""
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (activo) EstiloApple.acento.copy(alpha = 0.12f)
                            else EstiloApple.fondoPista
                        )
                        .border(
                            width = if (activo) 1.dp else 0.5.dp,
                            color = if (activo) EstiloApple.acento else EstiloApple.bordeTarjeta,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .toqueApple(enabled = habilitado) { onCambiarLote(lote.numero) }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "${lote.numero}$venceTexto (${TrasladosReglas.formatearCantidad(lote.disponible)})",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.sp,
                            fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (activo) EstiloApple.acento else EstiloApple.textoSecundario
                    )
                }
            }
        }

        // Stepper cómodo (- / +), edición inline y accesos rápidos sin duplicación
        val puedeRestar = habilitado && linea.cantidad > 1.0001
        val puedeSumar = habilitado && linea.cantidad + 0.0001 < linea.loteSeleccionado.disponible
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BotonStepperCircular(
                    icono = FeatherIcons.Minus,
                    descripcion = "Restar",
                    habilitado = puedeRestar,
                    onClick = { onCambiarCantidad(linea.cantidad - 1.0) }
                )

                val cantTexto = TrasladosReglas.formatearCantidad(linea.cantidad)
                BasicTextFieldAutoAjustable(
                    value = cantTexto,
                    onValueChange = { raw ->
                        val limpio = raw.filter { it.isDigit() || it == '.' }
                        val num = limpio.toDoubleOrNull()
                        if (num != null && num >= 1.0) {
                            onCambiarCantidad(num.coerceAtMost(linea.loteSeleccionado.disponible))
                        }
                    },
                    enabled = habilitado,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = TextStyle(
                        color = EstiloApple.textoTitulo,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        fontFeatureSettings = "tnum"
                    ),
                    cursorBrush = SolidColor(EstiloApple.acento),
                    modifier = Modifier
                        .widthIn(min = 44.dp, max = 68.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(EstiloApple.fondoPista)
                        .border(0.5.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 7.dp)
                        .vioraKeyboard(
                            idCampo = "traslado_cant_${linea.producto.id}_${linea.loteSeleccionado.numero}",
                            etiqueta = "Cantidad (${linea.producto.name})",
                            valorActual = cantTexto,
                            modo = ModoTecladoViora.NUMERICO_DECIMAL,
                            longitudMaxima = 8,
                            alCambiarValor = { raw ->
                                val limpio = raw.filter { it.isDigit() || it == '.' }
                                val num = limpio.toDoubleOrNull()
                                if (num != null && num >= 1.0) {
                                    onCambiarCantidad(num.coerceAtMost(linea.loteSeleccionado.disponible))
                                }
                            }
                        )
                )

                BotonStepperCircular(
                    icono = FeatherIcons.Plus,
                    descripcion = "Sumar",
                    habilitado = puedeSumar,
                    onClick = { onCambiarCantidad(linea.cantidad + 1.0) }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (tieneOtroLoteLibre) {
                    PildoraAccionCantidad(
                        texto = "+ Otro lote",
                        habilitado = habilitado,
                        onClick = onAgregarOtroLote
                    )
                }
                val disp = linea.loteSeleccionado.disponible
                val mitad = kotlin.math.floor(disp / 2.0).coerceAtLeast(1.0)
                if (disp >= 2.0 && kotlin.math.abs(linea.cantidad - mitad) > 0.0001) {
                    PildoraAccionCantidad(
                        texto = "Mitad",
                        habilitado = habilitado,
                        onClick = { onCambiarCantidad(mitad) }
                    )
                }
                if (disp > 1.0001 && linea.cantidad + 0.0001 < disp) {
                    PildoraAccionCantidad(
                        texto = "Todo",
                        habilitado = habilitado,
                        onClick = { onCambiarCantidad(disp) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BotonStepperCircular(
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    descripcion: String,
    habilitado: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (habilitado) EstiloApple.fondoPista else EstiloApple.fondoPista.copy(alpha = 0.45f))
            .border(0.5.dp, EstiloApple.bordeTarjeta, CircleShape)
            .toqueApple(enabled = habilitado, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icono,
            contentDescription = descripcion,
            tint = if (habilitado) EstiloApple.textoTitulo else EstiloApple.textoMuted,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun PildoraAccionCantidad(
    texto: String,
    habilitado: Boolean,
    onClick: () -> Unit
) {
    Text(
        text = texto,
        color = if (habilitado) EstiloApple.acento else EstiloApple.textoMuted,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(CircleShape)
            .background(EstiloApple.fondoPista)
            .border(0.5.dp, EstiloApple.bordeTarjeta, CircleShape)
            .toqueApple(enabled = habilitado, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    )
}

@Composable
private fun CampoNotaTraslado(
    nota: String,
    habilitado: Boolean,
    onNotaChange: (String) -> Unit
) {
    BasicTextFieldAutoAjustable(
        value = nota,
        onValueChange = onNotaChange,
        enabled = habilitado,
        singleLine = true,
        textStyle = TextStyle(color = EstiloApple.textoTitulo, fontSize = 13.5.sp),
        cursorBrush = SolidColor(EstiloApple.acento),
        modifier = Modifier
            .fillMaxWidth()
            .vioraKeyboard(
                idCampo = "traslado_nota",
                etiqueta = "Nota opcional",
                valorActual = nota,
                modo = ModoTecladoViora.ALFANUMERICO,
                placeholder = "Nota opcional (ej. Reposición urgente)",
                alCambiarValor = onNotaChange
            ),
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(EstiloApple.fondoPista)
                    .border(0.5.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (nota.isEmpty()) {
                        Text(
                            text = "Nota opcional (ej. Reposición urgente)",
                            color = EstiloApple.textoMuted,
                            fontSize = 13.sp
                        )
                    }
                    inner()
                }
                if (nota.isNotEmpty() && habilitado) {
                    Icon(
                        imageVector = FeatherIcons.X,
                        contentDescription = "Limpiar nota",
                        tint = EstiloApple.textoMuted,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { onNotaChange("") }
                    )
                }
            }
        }
    )
}
