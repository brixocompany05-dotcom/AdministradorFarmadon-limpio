package com.app.administradorfarmadon.compras.ui.componentes.proveedores

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import compose.icons.FeatherIcons
import compose.icons.feathericons.X
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.compras.ui.componentes.historial.recordarFlingHistorialControlado
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import java.util.Locale

/**
 * Vista 2 (Directorio) de la pestaña Proveedores bajo estética Apple Editorial:
 * - Cabecera limpia (`Proveedores` + subtítulo contextual + botón de texto puro `Nuevo proveedor`).
 * - Tarjeta única de 3 métricas globales (`PROVEEDORES ACTIVOS` · `TOTAL POR PAGAR` · `PRODUCTOS AFILIADOS`).
 * - Pestañas de texto puro con subrayado (`Activos` · `Con saldo` · `Archivados`) y buscador derecho.
 * - Tabla espaciosa de 7 columnas sobre `LazyColumn` con scroll controlado (`12-cerebro-diseno` §R31, §R34).
 */
@Composable
fun PanelDirectorioProveedores(
    proveedores: List<Proveedor>,
    todosLosProductos: List<PharmProduct>,
    todosLosProveedores: List<Proveedor>,
    facturasTodas: List<FacturaCompra> = emptyList(),
    sucursalNombre: String = "",
    listaState: LazyListState,
    onSeleccionarProveedor: (String) -> Unit,
    onCrearProveedor: () -> Unit,
    simboloMoneda: String = "",
    mostrarSedesCompartidas: Boolean = false,
    modifier: Modifier = Modifier
) {
    var busquedaProveedor by rememberSaveable { mutableStateOf("") }
    var filtroRapido by rememberSaveable { mutableStateOf("ACTIVOS") } // ACTIVOS | CON_SALDO | ARCHIVADOS

    val listaBase = todosLosProveedores.ifEmpty { proveedores }

    val conteoProductosPorProveedor = remember(todosLosProductos, listaBase) {
        val conteos = HashMap<String, Int>(listaBase.size)
        listaBase.forEach { conteos[it.id] = 0 }
        for (prod in todosLosProductos) {
            val id = prod.proveedorId.trim()
            if (id.isNotEmpty() && conteos.containsKey(id)) {
                conteos[id] = conteos[id]!! + 1
            }
        }
        conteos
    }

    val deudaPorProveedor = remember(facturasTodas) {
        val deudas = HashMap<String, Double>()
        for (factura in facturasTodas) {
            val idProv = factura.proveedorId.trim()
            if (idProv.isNotEmpty() && !factura.esAnulada && !factura.esTotalmentePagada) {
                deudas[idProv] = (deudas[idProv] ?: 0.0) + factura.saldoPendienteReal.coerceAtLeast(0.0)
            }
        }
        deudas
    }

    val activos = remember(listaBase) { listaBase.filter { it.activo } }
    val archivados = remember(listaBase) { listaBase.filter { !it.activo } }
    val conSaldo = remember(activos, deudaPorProveedor) {
        activos.filter { (deudaPorProveedor[it.id] ?: 0.0) > 0.01 || it.saldoAFavor > 0.01 }
    }

    val proveedoresFiltrados = remember(listaBase, busquedaProveedor, filtroRapido, deudaPorProveedor) {
        val q = busquedaProveedor.trim().lowercase(Locale.ROOT)
        listaBase.filter { prov ->
            val deuda = deudaPorProveedor[prov.id] ?: 0.0
            val coincideFiltro = when (filtroRapido) {
                "ACTIVOS" -> prov.activo
                "CON_SALDO" -> prov.activo && (deuda > 0.01 || prov.saldoAFavor > 0.01)
                "ARCHIVADOS" -> !prov.activo
                else -> true
            }
            if (!coincideFiltro) return@filter false
            if (q.isBlank()) return@filter true
            prov.nombre.lowercase(Locale.ROOT).contains(q) ||
                prov.idFiscal.lowercase(Locale.ROOT).contains(q) ||
                prov.contacto.lowercase(Locale.ROOT).contains(q) ||
                prov.telefono.lowercase(Locale.ROOT).contains(q)
        }
    }

    // Pre-mapeo inmutable R34: cero formateos durante scroll
    val itemsProveedorUi = remember(proveedoresFiltrados, conteoProductosPorProveedor, deudaPorProveedor, simboloMoneda, mostrarSedesCompartidas) {
        proveedoresFiltrados.map { prov ->
            mapearItemProveedorUi(
                proveedor = prov,
                cantidadProductos = conteoProductosPorProveedor[prov.id] ?: 0,
                deudaPendiente = deudaPorProveedor[prov.id] ?: 0.0,
                simboloMoneda = simboloMoneda,
                mostrarSedesCompartidas = mostrarSedesCompartidas
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listaState,
            modifier = Modifier
                .widthIn(max = 1360.dp)
                .fillMaxSize(),
            flingBehavior = recordarFlingHistorialControlado(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp)
        ) {
            // ── 1. Filtros + buscador + Nuevo proveedor en una sola barra limpia ──
            item(key = "filtros_dir") {
                BarraFiltrosDirectorioProveedoresApple(
                    filtroRapido = filtroRapido,
                    cantActivos = activos.size,
                    cantConSaldo = conSaldo.size,
                    cantArchivados = archivados.size,
                    busqueda = busquedaProveedor,
                    onSeleccionarFiltro = { filtroRapido = it },
                    onBusquedaChange = { busquedaProveedor = it },
                    onCrearProveedor = onCrearProveedor
                )
                Spacer(Modifier.height(16.dp))
            }

            // ── 4. Tabla espaciosa de proveedores (cabecera fija en tabla + filas lazy R34) ──
            item(key = "tabla_cabecera") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                        .background(EstiloApple.fondoTarjeta)
                        .bordeSeccionTablaApple(
                            color = FDColors.Border,
                            esSuperior = true,
                            esInferior = false
                        )
                ) {
                    CabeceraTablaProveedoresApple()
                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.7f), thickness = 0.5.dp)
                }
            }

            if (itemsProveedorUi.isEmpty()) {
                item(key = "tabla_vacia") {
                    EstadoVacioTablaProveedoresApple(
                        hayFiltro = busquedaProveedor.isNotBlank() || filtroRapido != "ACTIVOS",
                        busqueda = busquedaProveedor,
                        onRestaurarFiltro = {
                            busquedaProveedor = ""
                            filtroRapido = "ACTIVOS"
                        }
                    )
                }
            } else {
                itemsIndexed(
                    items = itemsProveedorUi,
                    key = { _, item -> item.id }
                ) { indice, item ->
                    val esUltimo = indice == itemsProveedorUi.lastIndex
                    val formaFila = if (esUltimo) {
                        RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp)
                    } else {
                        RoundedCornerShape(0.dp)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(formaFila)
                            .background(EstiloApple.fondoTarjeta)
                            .bordeSeccionTablaApple(
                                color = FDColors.Border,
                                esSuperior = false,
                                esInferior = esUltimo
                            )
                    ) {
                        FilaTablaProveedorApple(
                            item = item,
                            onAbrir = { onSeleccionarProveedor(item.id) }
                        )
                        if (!esUltimo) {
                            HorizontalDivider(
                                color = FDColors.Border.copy(alpha = 0.6f),
                                thickness = 0.5.dp
                            )
                        }
                    }
                }
            }

            item(key = "espacio_inferior") {
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
internal fun ColumnaMetricaGlobalApple(
    etiqueta: String,
    valor: String,
    subtexto: String,
    colorValor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.tituloColumna,
            color = FDColors.TextTertiary,
            maxLines = 1
        )
        Text(
            text = valor,
            style = EstiloApple.cifra.copy(
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.5).sp,
                fontFeatureSettings = "tnum"
            ),
            color = colorValor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtexto,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 12.5.sp,
                fontFeatureSettings = "tnum"
            ),
            color = FDColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BarraFiltrosDirectorioProveedoresApple(
    filtroRapido: String,
    cantActivos: Int,
    cantConSaldo: Int,
    cantArchivados: Int,
    busqueda: String,
    onSeleccionarFiltro: (String) -> Unit,
    onBusquedaChange: (String) -> Unit,
    onCrearProveedor: () -> Unit
) {
    val opciones = listOf(
        "ACTIVOS" to "Activos ($cantActivos)",
        "CON_SALDO" to "Con saldo ($cantConSaldo)",
        "ARCHIVADOS" to "Archivados ($cantArchivados)"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                opciones.forEach { (clave, etiqueta) ->
                    val activo = filtroRapido == clave
                    Column(
                        modifier = Modifier.toqueApple(enabled = true, onClick = { onSeleccionarFiltro(clave) }),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = etiqueta,
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 14.sp,
                                fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (activo) FDColors.TextPrimary else FDColors.TextSecondary,
                            maxLines = 1,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        Box(
                            modifier = Modifier
                                .height(2.dp)
                                .width(if (activo) 44.dp else 0.dp)
                                .background(if (activo) EstiloApple.acento else Color.Transparent)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BuscadorLimpioProveedoresApple(
                    valor = busqueda,
                    placeholder = "Buscar droguería, RUC o asesor…",
                    idCampo = "dir_buscar_proveedor",
                    etiquetaCampo = "Buscar proveedor",
                    onValorChange = onBusquedaChange,
                    modifier = Modifier
                        .width(260.dp)
                        .height(38.dp)
                )

                Surface(
                    onClick = onCrearProveedor,
                    shape = RoundedCornerShape(10.dp),
                    color = EstiloApple.acento
                ) {
                    Box(
                        modifier = Modifier
                            .height(38.dp)
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Nuevo proveedor",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = FDColors.Border, thickness = 0.5.dp)
    }
}

@Composable
internal fun BuscadorLimpioProveedoresApple(
    valor: String,
    placeholder: String,
    idCampo: String,
    etiquetaCampo: String,
    onValorChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val estadoTexto = rememberTextoSincronizado(valor, onValorChange)
    val textoVisible = estadoTexto.value.text

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                        idCampo = idCampo,
                        etiqueta = etiquetaCampo,
                        valorActual = textoVisible,
                        modo = ModoTecladoViora.ALFANUMERICO,
                        placeholder = placeholder,
                        alCambiarValor = { estadoTexto.onTextoDirecto(it) }
                    ),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (textoVisible.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                color = FDColors.TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                }
            )
            if (valor.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .toqueApple(enabled = true, onClick = { onValorChange("") }),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FeatherIcons.X,
                        contentDescription = "Limpiar búsqueda",
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EstadoVacioTablaProveedoresApple(
    hayFiltro: Boolean,
    busqueda: String,
    onRestaurarFiltro: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp))
            .background(EstiloApple.fondoTarjeta)
            .bordeSeccionTablaApple(
                color = FDColors.Border,
                esSuperior = false,
                esInferior = true
            )
            .padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "No hay proveedores en esta vista",
            style = EstiloApple.cuerpo.copy(
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium
            ),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = if (busqueda.isNotBlank()) {
                "No se encontraron resultados para «$busqueda»."
            } else {
                "Cambia el filtro seleccionado o registra un nuevo proveedor."
            },
            style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
            color = FDColors.TextSecondary,
            textAlign = TextAlign.Center
        )
        if (hayFiltro) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Restaurar filtro",
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = EstiloApple.acento,
                modifier = Modifier
                    .toqueApple(enabled = true, onClick = onRestaurarFiltro)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

/**
 * Dibuja un borde fino continuo alrededor de bloques consecutivos en un `LazyColumn`,
 * cerrando solo las esquinas superior o inferior según corresponda para que toda la tabla
 * luzca como una única superficie `14.dp` sin líneas dobles internas (R34).
 */
internal fun Modifier.bordeSeccionTablaApple(
    color: Color,
    esSuperior: Boolean,
    esInferior: Boolean
): Modifier = drawBehind {
    val trazo = 0.5.dp.toPx()
    val mitad = trazo / 2f
    val r = 14.dp.toPx().coerceAtMost(minOf(size.width, size.height) / 2f)
    val w = size.width
    val h = size.height

    val path = Path().apply {
        when {
            esSuperior && esInferior -> {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        left = mitad,
                        top = mitad,
                        right = w - mitad,
                        bottom = h - mitad,
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r)
                    )
                )
            }
            esSuperior -> {
                moveTo(mitad, h)
                lineTo(mitad, r + mitad)
                arcTo(
                    rect = Rect(mitad, mitad, mitad + 2f * r, mitad + 2f * r),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(w - r - mitad, mitad)
                arcTo(
                    rect = Rect(w - mitad - 2f * r, mitad, w - mitad, mitad + 2f * r),
                    startAngleDegrees = 270f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(w - mitad, h)
            }
            esInferior -> {
                moveTo(mitad, 0f)
                lineTo(mitad, h - r - mitad)
                arcTo(
                    rect = Rect(mitad, h - mitad - 2f * r, mitad + 2f * r, h - mitad),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = -90f,
                    forceMoveTo = false
                )
                lineTo(w - r - mitad, h - mitad)
                arcTo(
                    rect = Rect(w - mitad - 2f * r, h - mitad - 2f * r, w - mitad, h - mitad),
                    startAngleDegrees = 90f,
                    sweepAngleDegrees = -90f,
                    forceMoveTo = false
                )
                lineTo(w - mitad, 0f)
            }
            else -> {
                // Solo laterales
                drawLine(color = color, start = Offset(mitad, 0f), end = Offset(mitad, h), strokeWidth = trazo)
                drawLine(color = color, start = Offset(w - mitad, 0f), end = Offset(w - mitad, h), strokeWidth = trazo)
                return@drawBehind
            }
        }
    }
    drawPath(path = path, color = color, style = Stroke(width = trazo))
}
