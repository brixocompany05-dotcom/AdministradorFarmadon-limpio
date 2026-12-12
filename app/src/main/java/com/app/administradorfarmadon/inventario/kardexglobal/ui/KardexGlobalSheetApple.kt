package com.app.administradorfarmadon.inventario.kardexglobal.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.comunes.ShimmerBlock
import com.app.administradorfarmadon.inventario.kardexglobal.logica.KardexGlobalUiState
import com.app.administradorfarmadon.inventario.kardexglobal.modelo.CategoriaKardex
import com.app.administradorfarmadon.inventario.kardexglobal.modelo.MovimientoKardexGlobal
import com.app.administradorfarmadon.inventario.kardexglobal.modelo.RangoFechaKardex
import java.util.Locale

/**
 * Vista integrada estilo Apple iPadOS para consultar el Kardex del inventario de esta sede
 * y exportar movimientos o inventario actual a CSV/Excel (R31, R34).
 */
@Composable
fun KardexGlobalSheetApple(
    uiState: KardexGlobalUiState,
    sucursalActualNombre: String,
    mostrarTraslados: Boolean = false,
    onBusquedaChange: (String) -> Unit,
    onSeleccionarRango: (RangoFechaKardex) -> Unit,
    onSeleccionarCategoria: (CategoriaKardex) -> Unit,
    onCargarMas: () -> Unit,
    onExportarKardex: () -> Unit,
    onExportarInventario: () -> Unit,
    onCerrar: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
    ) {
        // Cabecera abierta sobre el lienzo (sin chip de sede redundante)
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
                    text = "Kardex del inventario",
                    color = EstiloApple.textoTitulo,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!uiState.cargando) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista)
                            .toqueApple(enabled = !uiState.exportando, onClick = onExportarInventario)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = EstiloApple.textoTitulo,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Inventario Excel",
                            color = EstiloApple.textoTitulo,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (!uiState.exportando && uiState.movimientosVisibles.isNotEmpty()) {
                                    EstiloApple.acento
                                } else {
                                    EstiloApple.acento.copy(alpha = 0.38f)
                                }
                            )
                            .toqueApple(
                                enabled = !uiState.exportando && uiState.movimientosVisibles.isNotEmpty(),
                                onClick = onExportarKardex
                            )
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (uiState.exportando) {
                            CargaApple(size = 13.dp, strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = "Kardex Excel",
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
        // Controles espaciosos directos sobre el lienzo (sin tarjeta envolvente)
        if (!uiState.cargando) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    BuscadorApple(
                        texto = uiState.busqueda,
                        onTextoCambiado = onBusquedaChange,
                        marcador = if (uiState.hayMas) "Buscar en cargados (producto, lote, ref)…" else "Buscar producto, lote, referencia o responsable…",
                        onEnviar = {},
                        forma = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    )

                    SegmentedAppleKardex(
                        opciones = RangoFechaKardex.entries,
                        seleccionada = uiState.rangoFecha,
                        etiqueta = { it.etiqueta },
                        onSeleccionar = onSeleccionarRango
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        val huboTraslados = uiState.movimientosCargados.any {
                            it.categoria == CategoriaKardex.TRASLADOS
                        }
                        val categoriasVisibles = CategoriaKardex.entries.filter {
                            it != CategoriaKardex.TRASLADOS || mostrarTraslados || huboTraslados
                        }
                        categoriasVisibles.forEach { cat ->
                            val activo = cat == uiState.categoria
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .toqueApple { onSeleccionarCategoria(cat) }
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = cat.etiqueta,
                                    color = if (activo) EstiloApple.acento else EstiloApple.textoSecundario,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium
                                )
                                Box(
                                    modifier = Modifier
                                        .width(if (activo) 22.dp else 0.dp)
                                        .height(2.dp)
                                        .clip(CircleShape)
                                        .background(if (activo) EstiloApple.acento else Color.Transparent)
                                )
                            }
                        }
                    }

                    Text(
                        text = "${uiState.movimientosVisibles.size} movimientos mostrados",
                        color = EstiloApple.textoSecundario,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum")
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
        } else {
            Spacer(modifier = Modifier.height(10.dp))
        }

        // ÚNICA TARJETA: Tabla agrupada limpia en el centro
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .padding(top = 8.dp, bottom = 18.dp)
        ) {
            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.fillMaxSize()
            ) {
                        when {
                            uiState.cargando -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    repeat(9) { idx ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.width(136.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                ShimmerBlock(modifier = Modifier.width(105.dp).height(12.dp))
                                                ShimmerBlock(modifier = Modifier.width(75.dp).height(10.dp))
                                            }
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                ShimmerBlock(modifier = Modifier.fillMaxWidth(0.55f).height(13.dp))
                                                ShimmerBlock(modifier = Modifier.fillMaxWidth(0.35f).height(10.dp))
                                            }
                                            ShimmerBlock(modifier = Modifier.width(96.dp).height(13.dp))
                                            ShimmerBlock(modifier = Modifier.width(44.dp).height(13.dp))
                                        }
                                        if (idx < 8) {
                                            HorizontalDivider(
                                                color = EstiloApple.bordeTarjeta.copy(alpha = 0.55f),
                                                thickness = 0.5.dp
                                            )
                                        }
                                    }
                                }
                            }
                            uiState.movimientosVisibles.isEmpty() -> {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "No hay movimientos registrados en este rango.",
                                        color = EstiloApple.textoSecundario,
                                        fontSize = 13.5.sp
                                    )
                                }
                            }
                            else -> {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    // Cabecera de columnas
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(EstiloApple.fondoPista.copy(alpha = 0.45f))
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "FECHA · RESPONSABLE",
                                            style = EstiloApple.tituloColumna,
                                            modifier = Modifier.width(150.dp)
                                        )
                                        Text(
                                            text = "PRODUCTO · DETALLE",
                                            style = EstiloApple.tituloColumna,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "MOVIMIENTO",
                                            style = EstiloApple.tituloColumna,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.width(160.dp)
                                        )
                                        Text(
                                            text = "SALDO",
                                            style = EstiloApple.tituloColumna,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.width(88.dp)
                                        )
                                    }
                                    HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)

                                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                                        itemsIndexed(
                                            items = uiState.movimientosVisibles,
                                            key = { _, item -> item.id }
                                        ) { index, mov ->
                                            FilaMovimientoKardex(mov)
                                            if (index < uiState.movimientosVisibles.lastIndex) {
                                                HorizontalDivider(
                                                    color = EstiloApple.bordeTarjeta.copy(alpha = 0.55f),
                                                    thickness = 0.5.dp,
                                                    modifier = Modifier.padding(horizontal = 16.dp)
                                                )
                                            }
                                        }

                                        if (uiState.hayMas) {
                                            item(key = "cargar_mas") {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 14.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .clip(CircleShape)
                                                            .background(EstiloApple.fondoPista)
                                                            .toqueApple(enabled = !uiState.cargandoMas, onClick = onCargarMas)
                                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        if (uiState.cargandoMas) {
                                                            CargaApple(size = 14.dp, strokeWidth = 2.dp)
                                                        }
                                                        Text(
                                                            text = if (uiState.cargandoMas) "Cargando…" else "Cargar más movimientos",
                                                            color = EstiloApple.acento,
                                                            fontSize = 12.5.sp,
                                                            fontWeight = FontWeight.SemiBold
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
                }
            }
}

@Composable
private fun FilaMovimientoKardex(mov: MovimientoKardexGlobal) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.width(150.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = mov.fechaTexto,
                color = EstiloApple.textoTitulo,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = mov.usuarioNombre,
                color = EstiloApple.textoSecundario,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = mov.productoNombre,
                color = EstiloApple.textoTitulo,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val detalles = buildList {
                if (mov.loteNumero.isNotBlank()) add("Lote ${mov.loteNumero}")
                if (mov.vencimiento.isNotBlank()) add("Vence ${mov.vencimiento}")
                if (mov.referencia.isNotBlank()) add(mov.referencia)
                if (mov.motivo.isNotBlank() && mov.motivo != mov.referencia) add(mov.motivo)
            }
            if (detalles.isNotEmpty()) {
                Text(
                    text = detalles.joinToString(" · "),
                    color = EstiloApple.textoSecundario,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Column(
            modifier = Modifier.width(160.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val cantFmt = fmtCantKardex(kotlin.math.abs(mov.cantidad))
            val textoCant = when {
                kotlin.math.abs(mov.cantidad) < 0.0001 -> "—"
                mov.esEgreso -> "−$cantFmt ${mov.empaque}"
                else -> "+$cantFmt ${mov.empaque}"
            }
            val colorCant = when {
                kotlin.math.abs(mov.cantidad) < 0.0001 -> EstiloApple.textoSecundario
                mov.esEgreso -> EstiloApple.rojo
                else -> EstiloApple.verde
            }
            Text(
                text = textoCant.trim(),
                color = colorCant,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = mov.etiquetaTipo,
                color = EstiloApple.textoSecundario,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier.width(88.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            Text(
                text = mov.stockResultante?.let { fmtCantKardex(it) } ?: "—",
                color = EstiloApple.textoTitulo,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun <T> SegmentedAppleKardex(
    opciones: List<T>,
    seleccionada: T,
    etiqueta: (T) -> String,
    onSeleccionar: (T) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        opciones.forEach { opcion ->
            val activo = opcion == seleccionada
            Text(
                text = etiqueta(opcion),
                color = if (activo) Color.White else EstiloApple.textoSecundario,
                fontSize = 12.5.sp,
                fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (activo) EstiloApple.acento else EstiloApple.fondoPista)
                    .toqueApple { onSeleccionar(opcion) }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}

private fun fmtCantKardex(valor: Double): String {
    return if (valor % 1.0 == 0.0) valor.toLong().toString()
    else String.format(Locale.US, "%.1f", valor)
}
