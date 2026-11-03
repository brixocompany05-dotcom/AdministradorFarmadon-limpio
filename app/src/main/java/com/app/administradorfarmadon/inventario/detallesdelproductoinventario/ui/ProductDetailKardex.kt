package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.AssignmentReturn
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.*
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AyudasDetalleProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailMapper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

/**
 * Módulo de Kardex y Trazabilidad estilo Apple iPadOS Human Interface Guidelines.
 *
 * Características de diseño profesional:
 * - Estilo Inset Grouped con agrupación cronológica por mes (OCTUBRE 2026, SEPTIEMBRE 2026).
 * - Segmented Control nativo de Apple con contadores por categoría (Todos, Ventas, Compras, Mermas, Devoluciones, Ajustes).
 * - Indicadores KPI de cabecera con resumen instantáneo de entradas, salidas y volumen de operaciones.
 * - Iconografía semántica en squircles redondeados (RoundedCornerShape(10.dp)) con tintes pastel suaves.
 * - Trazabilidad y referencias limpias: sanitiza hashes y UUIDs internos de base de datos, eliminando
 *   redundancias de texto para mostrar comprobantes legibles (Ticket B001-000004, Comprobante FC012, Proveedor).
 * - Variación de stock en alto contraste (signo verdadero − / +), saldo de inventario e impacto monetario.
 * - Diálogo modal de auditoría profunda inmutable con tarjeta de diseño Apple.
 */
@Composable
internal fun ModuloKardexYAuditoria(
    movements: List<MovimientoInventario>,
    p: MoldeProductos,
    busquedaInicial: String = "",
    movimientosCargando: Boolean = false,
    kardexError: String? = null,
    onReintentarKardex: () -> Unit = {},
    hayMasMovimientos: Boolean = false,
    cargandoMasMovimientos: Boolean = false,
    onCargarMasMovimientos: () -> Unit = {}
) {
    if (movimientosCargando && movements.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(color = EstiloApple.acento, strokeWidth = 2.5.dp)
                Text(
                    text = "Sincronizando bitácora de movimientos…",
                    style = FDType.Body.copy(color = FDColors.TextSecondary, fontSize = 13.sp, fontFamily = InterPremium)
                )
            }
        }
    } else if (kardexError != null && movements.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                EstadoVacioApple(
                    icono = Icons.Outlined.CloudOff,
                    titulo = "No se pudieron cargar los movimientos del Kardex",
                    detalle = kardexError
                )
                BotonPastilla(
                    texto = "Reintentar conexión",
                    onClick = onReintentarKardex,
                    destacado = true
                )
            }
        }
    } else if (movements.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            EstadoVacioApple(
                icono = Icons.Outlined.History,
                titulo = "Sin movimientos registrados en Kardex",
                detalle = "Las compras, dispensaciones en mostrador, mermas y ajustes aparecerán aquí en tiempo real."
            )
        }
    } else {
        var filtroSeleccionado by remember(p.indice) { mutableStateOf("TODOS") }
        var filtroPresentacion by remember(p.indice) { mutableStateOf("TODAS") }
        var busquedaKardex by remember(p.indice, busquedaInicial) { mutableStateOf(busquedaInicial) }
        var movimientoSeleccionado by remember(p.indice) { mutableStateOf<MovimientoInventario?>(null) }

        LaunchedEffect(p.indice, busquedaInicial) {
            if (busquedaInicial.isNotBlank()) {
                val matchPres = p.presentaciones.firstOrNull {
                    it.nombre.equals(busquedaInicial, ignoreCase = true) ||
                    it.presentacionId.equals(busquedaInicial, ignoreCase = true) ||
                    it.empaque.equals(busquedaInicial, ignoreCase = true)
                }
                if (matchPres != null) {
                    filtroPresentacion = matchPres.nombre.ifBlank { matchPres.empaque }
                    busquedaKardex = ""
                } else {
                    busquedaKardex = busquedaInicial
                }
            }
        }

        val movimientosFiltrados = remember(movements, filtroSeleccionado, filtroPresentacion, busquedaKardex) {
            val q = busquedaKardex.trim().lowercase()
            movements.filter { mov ->
                val tipo = mov.tipo.uppercase()
                val coincideFiltro = when (filtroSeleccionado) {
                    "ENTRADAS" -> tipo.contains("ENTRADA") || tipo.contains("COMPRA") || tipo.contains("INGRESO") || tipo.contains("REABASTECIMIENTO") || tipo.contains("CREACION") || (mov.cantidad > 0 && !tipo.contains("DESBLOQUEO") && !tipo.contains("VENTA"))
                    "VENTAS" -> (tipo.contains("VENTA") && !tipo.startsWith("ANULACION")) || tipo.contains("DISPENS")
                    "MERMAS" -> tipo.contains("MERMA") || tipo.contains("BAJA") || tipo.contains("DESTRUC") || tipo.contains("SALIDA_AJUSTE")
                    "DEVOLUCIONES" -> tipo.contains("DEVOLUCION") || tipo.contains("CANJE") || tipo.contains("RECLAMO")
                    "AJUSTES" -> tipo.contains("AJUSTE") || tipo.contains("BLOQUEO") || tipo.contains("CUARENTENA") || tipo.contains("ANULACION") || tipo.contains("CORRECCION")
                    else -> true
                }
                val coincidePresentacion = if (filtroPresentacion == "TODAS") true else {
                    val presNorm = filtroPresentacion.lowercase()
                    mov.presentacionId.equals(filtroPresentacion, ignoreCase = true) ||
                    mov.unidadVisual.lowercase().contains(presNorm) ||
                    mov.presentacionNombre.lowercase().contains(presNorm) ||
                    mov.referencia.lowercase().contains(presNorm)
                }
                val coincideBusqueda = if (q.isBlank()) true else {
                    mov.tipo.lowercase().contains(q) ||
                    ProductDetailMapper.formatearTipoMovimiento(mov.tipo).lowercase().contains(q) ||
                    mov.usuarioNombre.lowercase().contains(q) ||
                    mov.referencia.lowercase().contains(q) ||
                    mov.loteNumero.lowercase().contains(q) ||
                    mov.unidadVisual.lowercase().contains(q) ||
                    mov.presentacionNombre.lowercase().contains(q) ||
                    mov.referenciaNumero.lowercase().contains(q)
                }
                coincideFiltro && coincidePresentacion && coincideBusqueda
            }
        }

        // Agrupación de movimientos por mes y año para diseño Inset Grouped de iPadOS
        val gruposPorMes = remember(movimientosFiltrados) {
            agruparMovimientosPorMes(movimientosFiltrados)
        }

        // Totales calculados de entradas y salidas para la cinta de auditoría
        val metricasGenerales = remember(movements, p) {
            var entradas = 0.0
            var salidas = 0.0
            for (m in movements) {
                val tipo = m.tipo.uppercase()
                val esVenta = (tipo.contains("VENTA") && !tipo.startsWith("ANULACION")) || tipo.contains("DISPENS")
                val esMerma = tipo.contains("MERMA") || tipo == "BAJA_LOTE" || tipo.contains("DESTRUC")
                val esEgreso = m.cantidad < 0 || tipo.startsWith("SALIDA_") || esVenta || esMerma
                if (esEgreso) {
                    salidas += abs(m.cantidad)
                } else if (m.cantidad > 0) {
                    entradas += m.cantidad
                }
            }
            Triple(entradas, salidas, movements.size)
        }

        // Contadores por categoría para el Segmented Control
        val conteosCategorias = remember(movements) {
            val c = mutableMapOf<String, Int>()
            c["TODOS"] = movements.size
            c["VENTAS"] = movements.count {
                val t = it.tipo.uppercase()
                (t.contains("VENTA") && !t.startsWith("ANULACION")) || t.contains("DISPENS")
            }
            c["ENTRADAS"] = movements.count {
                val t = it.tipo.uppercase()
                t.contains("ENTRADA") || t.contains("COMPRA") || t.contains("INGRESO") || t.contains("REABASTECIMIENTO") || t.contains("CREACION") || (it.cantidad > 0 && !t.contains("DESBLOQUEO") && !t.contains("VENTA"))
            }
            c["MERMAS"] = movements.count {
                val t = it.tipo.uppercase()
                t.contains("MERMA") || t.contains("BAJA") || t.contains("DESTRUC") || t.contains("SALIDA_AJUSTE")
            }
            c["DEVOLUCIONES"] = movements.count {
                val t = it.tipo.uppercase()
                t.contains("DEVOLUCION") || t.contains("CANJE") || t.contains("RECLAMO")
            }
            c["AJUSTES"] = movements.count {
                val t = it.tipo.uppercase()
                t.contains("AJUSTE") || t.contains("BLOQUEO") || t.contains("CUARENTENA") || t.contains("ANULACION") || t.contains("CORRECCION")
            }
            c
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 1040.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Aviso sutil en caso de conexión interrumpida
                if (kardexError != null) {
                    Surface(
                        color = EstiloApple.ambar.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.5.dp, EstiloApple.ambar.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = EstiloApple.ambar,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Conexión interrumpida · mostrando los últimos movimientos sincronizados",
                                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            BotonPastilla(
                                texto = "Reconectar",
                                onClick = onReintentarKardex
                            )
                        }
                    }
                }

                // ── 1. TARJETA INSET SUPERIOR: BÚSQUEDA, RESUMEN KPI Y CONTROL SEGMENTADO ──
                BarraControlesKardexApple(
                    busqueda = busquedaKardex,
                    onBusquedaChange = { busquedaKardex = it },
                    filtroTipo = filtroSeleccionado,
                    onFiltroTipoChange = { filtroSeleccionado = it },
                    filtroPresentacion = filtroPresentacion,
                    onFiltroPresentacionChange = { filtroPresentacion = it },
                    presentaciones = p.presentaciones,
                    totalFiltrados = movimientosFiltrados.size,
                    totalGeneral = movements.size,
                    totalEntradas = metricasGenerales.first,
                    totalSalidas = metricasGenerales.second,
                    unidadPrincipal = p.empaque.ifBlank { p.unidadBase.ifBlank { "unid" } },
                    conteosCategorias = conteosCategorias
                )

                // ── 2. CONTENIDO PRINCIPAL: LISTA INSET GROUPED O ESTADO VACÍO ──
                if (movimientosFiltrados.isEmpty()) {
                    VacioFiltradoConLimpieza(
                        hayFiltros = AyudasDetalleProducto.hayFiltrosKardexActivos(filtroSeleccionado, filtroPresentacion, busquedaKardex),
                        onLimpiar = {
                            filtroSeleccionado = "TODOS"
                            filtroPresentacion = "TODAS"
                            busquedaKardex = ""
                        }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        gruposPorMes.forEach { grupo ->
                            item(key = "header_${grupo.clave}") {
                                Text(
                                    text = grupo.titulo,
                                    style = EstiloApple.tituloGrupo.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.5.sp
                                    ),
                                    color = EstiloApple.grisGrupo,
                                    modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 2.dp)
                                )
                            }

                            item(key = "card_${grupo.clave}") {
                                Surface(
                                    color = EstiloApple.fondoTarjeta,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        grupo.movimientos.forEachIndexed { index, mov ->
                                            FilaMovimientoKardexApple(
                                                mov = mov,
                                                producto = p,
                                                onSeleccionar = { movimientoSeleccionado = mov }
                                            )
                                            if (index < grupo.movimientos.size - 1) {
                                                HorizontalDivider(
                                                    color = EstiloApple.separador.copy(alpha = 0.35f),
                                                    thickness = 0.5.dp,
                                                    modifier = Modifier.padding(start = 68.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "paginacion_footer") {
                            PiePaginacionKardex(
                                hayMas = hayMasMovimientos,
                                cargando = cargandoMasMovimientos,
                                onCargarMas = onCargarMasMovimientos
                            )
                        }
                    }
                }
            }
        }

        // ── 3. DIÁLOGO MODERNO DE AUDITORÍA PROFUNDA ──
        movimientoSeleccionado?.let { mov ->
            DialogoAuditoriaMovimiento(
                mov = mov,
                producto = p,
                onCerrar = { movimientoSeleccionado = null }
            )
        }
    }
}

/**
 * Agrupa movimientos cronológicamente por mes y año para presentación Inset Grouped de Apple.
 */
private data class GrupoMesKardex(
    val clave: String,
    val titulo: String,
    val movimientos: List<MovimientoInventario>
)

private fun agruparMovimientosPorMes(
    movimientos: List<MovimientoInventario>
): List<GrupoMesKardex> {
    if (movimientos.isEmpty()) return emptyList()

    val mapaGrupos = linkedMapOf<String, MutableList<MovimientoInventario>>()
    val mapaTitulos = mutableMapOf<String, String>()

    for (mov in movimientos) {
        val ms = if (mov.fechaMs > 0L) mov.fechaMs else ProductDetailMapper.parseFechaEpochMillis(mov.fecha)
        val (clave, titulo) = if (ms > 0L) {
            try {
                val fecha = Instant.ofEpochMilli(ms)
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
                val mesNombre = fecha.month.getDisplayName(TextStyle.FULL, Locale.forLanguageTag("es-ES")).uppercase()
                val k = "${fecha.year}-${fecha.monthValue.toString().padStart(2, '0')}"
                val t = "$mesNombre ${fecha.year}"
                k to t
            } catch (_: Exception) {
                "ANTERIOR" to "HISTORIAL ANTERIOR"
            }
        } else {
            "ANTERIOR" to "HISTORIAL ANTERIOR"
        }

        mapaGrupos.getOrPut(clave) { mutableListOf() }.add(mov)
        if (!mapaTitulos.containsKey(clave)) {
            mapaTitulos[clave] = titulo
        }
    }

    return mapaGrupos.map { (clave, lista) ->
        GrupoMesKardex(
            clave = clave,
            titulo = mapaTitulos[clave] ?: "HISTORIAL",
            movimientos = lista
        )
    }
}

/**
 * Barra superior de controles, búsqueda y Segmented Control nativo de Apple.
 */
@Composable
private fun BarraControlesKardexApple(
    busqueda: String,
    onBusquedaChange: (String) -> Unit,
    filtroTipo: String,
    onFiltroTipoChange: (String) -> Unit,
    filtroPresentacion: String,
    onFiltroPresentacionChange: (String) -> Unit,
    presentaciones: List<com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto>,
    totalFiltrados: Int,
    totalGeneral: Int,
    totalEntradas: Double,
    totalSalidas: Double,
    unidadPrincipal: String,
    conteosCategorias: Map<String, Int>
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Fila 1: Buscador y KPIs de auditoría en pastillas sutiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BuscadorApple(
                    texto = busqueda,
                    onTextoCambiado = onBusquedaChange,
                    marcador = "Buscar por lote, ticket, comprobante o autor…",
                    modifier = Modifier.weight(1f)
                )

                // Resumen de auditoría en KPIs Apple
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (totalEntradas > 0.0) {
                        Surface(
                            color = EstiloApple.verde.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "+${AyudasDetalleProducto.formatearCantidadExacta(totalEntradas)} $unidadPrincipal",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                color = EstiloApple.verde,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }

                    if (totalSalidas > 0.0) {
                        Surface(
                            color = EstiloApple.rojo.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "−${AyudasDetalleProducto.formatearCantidadExacta(totalSalidas)} $unidadPrincipal",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                color = EstiloApple.rojo,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Surface(
                        color = EstiloApple.fondoPista,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (totalFiltrados == totalGeneral) "$totalGeneral movs" else "$totalFiltrados de $totalGeneral",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = FDColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Fila 2: Segmented Control nativo de Apple para categorías de movimiento
            val segmentos = listOf(
                SegmentoApple("TODOS", "Todos", conteo = conteosCategorias["TODOS"]),
                SegmentoApple("VENTAS", "Ventas", conteo = conteosCategorias["VENTAS"]),
                SegmentoApple("ENTRADAS", "Compras", conteo = conteosCategorias["ENTRADAS"]),
                SegmentoApple("MERMAS", "Mermas", conteo = conteosCategorias["MERMAS"]),
                SegmentoApple("DEVOLUCIONES", "Devoluciones", conteo = conteosCategorias["DEVOLUCIONES"]),
                SegmentoApple("AJUSTES", "Ajustes", conteo = conteosCategorias["AJUSTES"])
            )

            Box(modifier = Modifier.fillMaxWidth()) {
                SegmentoAppleControl(
                    segmentos = segmentos,
                    seleccionado = filtroTipo,
                    onSeleccion = onFiltroTipoChange,
                    modifier = Modifier.fillMaxWidth(),
                    altoMinSegmento = 32.dp
                )
            }

            // Fila 3: Filtro por formato/presentación si el producto tiene más de una
            if (presentaciones.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "FORMATO",
                        style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp),
                        color = EstiloApple.grisGrupo
                    )

                    val segFormatos = buildList {
                        add(SegmentoApple("TODAS", "Todos"))
                        presentaciones.forEach { pres ->
                            val nom = pres.nombre.ifBlank { pres.empaque.ifBlank { "Formato" } }
                            add(SegmentoApple(nom, nom))
                        }
                    }

                    SegmentoAppleControl(
                        segmentos = segFormatos,
                        seleccionado = filtroPresentacion,
                        onSeleccion = onFiltroPresentacionChange,
                        compacta = true,
                        altoMinSegmento = 26.dp
                    )
                }
            }
        }
    }
}

/**
 * Fila de movimiento estilo Apple con squircle suave, trazabilidad higienizada y delta en alto contraste.
 */
@Composable
private fun FilaMovimientoKardexApple(
    mov: MovimientoInventario,
    producto: MoldeProductos,
    onSeleccionar: () -> Unit
) {
    val metaVisual = remember(mov, producto) {
        calcularMetaVisualMovimiento(mov, producto)
    }

    Surface(
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSeleccionar() }
            .bounceClick()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Icono de Evento en Squircle Apple (RoundedCornerShape(10.dp))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(metaVisual.colorFondo),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = metaVisual.icono,
                    contentDescription = null,
                    tint = metaVisual.colorTexto,
                    modifier = Modifier.size(20.dp)
                )
            }

            // 2. Columna Central: Tipo de Operación, Referencia Higienizada, Lote y Trazabilidad
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.5.dp)
            ) {
                // Título de la operación + Pill de Lote discreto
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = ProductDetailMapper.formatearTipoMovimiento(mov.tipo),
                        style = EstiloApple.cuerpo.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (mov.loteNumero.isNotBlank()) {
                        InsigniaCapsula(
                            texto = "Lote ${mov.loteNumero}",
                            color = FDColors.TextSecondary
                        )
                    }
                }

                // Referencia limpia (sin UUIDs crudos ni duplicación de lote)
                val referenciaLimpia = remember(mov.referencia, mov.loteNumero) {
                    sanitizarReferenciaKardex(mov.referencia, mov.loteNumero)
                }
                if (referenciaLimpia.isNotBlank()) {
                    Text(
                        text = referenciaLimpia,
                        style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Metadatos limpios: Autor y Fecha relativa en tipografía ligera
                val autor = remember(mov.usuarioNombre) {
                    AyudasDetalleProducto.nombreResponsableKardex(mov.usuarioNombre)
                }
                val fechaTexto = remember(mov.fecha) {
                    ProductDetailMapper.formatRelativeDate(mov.fecha)
                }
                Text(
                    text = "$autor · $fechaTexto",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // 3. Columna Derecha: Variación de Stock, Saldo Resultante e Impacto Económico
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = metaVisual.textoVariacion,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = metaVisual.colorVariacion,
                    maxLines = 1
                )

                if (metaVisual.textoEquivalenciaFisica.isNotBlank()) {
                    Text(
                        text = metaVisual.textoEquivalenciaFisica,
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                        color = FDColors.TextTertiary,
                        maxLines = 1
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tieneSaldoValido = mov.stockResultante > 0.0001 || (mov.stockResultante == 0.0 && mov.stockAnterior > 0.0001)
                    if (tieneSaldoValido && !metaVisual.esAjusteSinStock) {
                        Text(
                            text = "Saldo: ${AyudasDetalleProducto.formatearCantidadExacta(mov.stockResultante)} ${producto.unidadBase.ifBlank { "unid" }}",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextTertiary,
                            maxLines = 1
                        )
                    }

                    if (mov.costoTotal > 0.0) {
                        if (tieneSaldoValido && !metaVisual.esAjusteSinStock) {
                            Text(
                                text = "·",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = FDColors.TextTertiary
                            )
                        }
                        Text(
                            text = MonedaHelper.formatearSimple(mov.costoTotal),
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (metaVisual.esEgreso) FDColors.TextSecondary else EstiloApple.verde,
                            maxLines = 1
                        )
                    }
                }
            }

            // 4. Chevron iOS sutil
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Ver detalle",
                tint = EstiloApple.grisIcono.copy(alpha = 0.5f),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

/**
 * Limpia y humaniza la referencia técnica del kardex:
 * - Elimina UUIDs de orden o de transacción (e.g. fe50113f-a6c1-4c6b-b87d-4c6c73394e24).
 * - Elimina la redundancia del número de lote si ya se muestra en el badge.
 * - Formatea tickets de venta (B001-000004) como comprobantes claros.
 */
internal fun sanitizarReferenciaKardex(raw: String, loteNumero: String): String {
    if (raw.isBlank()) return ""

    // 1. Quitar UUIDs de base de datos
    val uuidRegex = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
    var texto = raw.replace(uuidRegex, "")
        .replace("Recepción de orden", "")
        .trim()

    // 2. Dividir por viñetas y limpiar fragmentos
    val segmentos = texto.split("·")
        .map { it.trim().trim('(', ')') }
        .filter { it.isNotBlank() }

    val loteNorm = loteNumero.trim().lowercase()
    val resultado = mutableListOf<String>()
    val vistos = mutableSetOf<String>()

    for (seg in segmentos) {
        val segLower = seg.lowercase()
        // Omitir redundancia del número de lote si ya está en la etiqueta de cabecera
        if (loteNorm.isNotBlank() && (segLower.startsWith("lote:") || segLower.startsWith("lote "))) {
            continue
        }
        val limpio = seg.replace(Regex("\\s+"), " ").trim()
        if (limpio.isNotBlank() && vistos.add(limpio.lowercase())) {
            val humanizado = if (Regex("^[BFTbft]\\d{3}-\\d+").matches(limpio)) {
                "Ticket $limpio"
            } else {
                limpio
            }
            resultado.add(humanizado)
        }
    }

    return resultado.joinToString(" · ")
}

/**
 * Metadatos visuales calculados para cada tipo de movimiento.
 */
private data class MetaVisualMovimiento(
    val icono: ImageVector,
    val colorTexto: Color,
    val colorFondo: Color,
    val textoVariacion: String,
    val colorVariacion: Color,
    val textoEquivalenciaFisica: String,
    val esEgreso: Boolean,
    val esAjusteSinStock: Boolean
)

private fun calcularMetaVisualMovimiento(
    mov: MovimientoInventario,
    p: MoldeProductos
): MetaVisualMovimiento {
    val tipoUpper = mov.tipo.uppercase()
    val esCuarentena = tipoUpper == "BLOQUEO_CUARENTENA_LOTE"
    val esLiberacion = tipoUpper == "DESBLOQUEO_LOTE"
    val esAjustePrecio = tipoUpper == "AJUSTE_PRECIOS_PRESENTACIONES" || tipoUpper == "AJUSTE_PRECIO"
    val esCreacion = tipoUpper == "CREACION_PRODUCTO"
    val esCorreccionVenc = tipoUpper == "CORRECCION_VENCIMIENTO"
    val esVenta = (tipoUpper.contains("VENTA") && !tipoUpper.startsWith("ANULACION")) || tipoUpper.contains("DISPENS")
    val esCompra = tipoUpper.contains("COMPRA") || tipoUpper == "INGRESO_INICIAL" || tipoUpper == "REABASTECIMIENTO"
    val esMerma = tipoUpper.contains("MERMA") || tipoUpper == "BAJA_LOTE" || tipoUpper.contains("DESTRUC")
    val esDevolucion = tipoUpper.contains("DEVOLUCION") || tipoUpper.contains("CANJE")
    val esEgreso = mov.cantidad < 0 || tipoUpper.startsWith("SALIDA_") || esVenta || esMerma

    val cantAbs = abs(mov.cantidad)
    val cantStr = AyudasDetalleProducto.formatearCantidadExacta(cantAbs)
    val empaqueMostrar = mov.unidadVisual.ifBlank { p.empaque.ifBlank { "unid" } }

    val cantFisicaAbs = abs(mov.cantidadTotal)
    val cantFisicaStr = AyudasDetalleProducto.formatearCantidadExacta(cantFisicaAbs)
    val hayEquivalencia = cantFisicaAbs > 0.0 && abs(cantFisicaAbs - cantAbs) > 0.001 && !esAjustePrecio && !esCreacion && !esCorreccionVenc
    val textoEquiv = if (hayEquivalencia) {
        val signo = if (esEgreso) "−" else "+"
        "($signo$cantFisicaStr ${p.unidadBase.ifBlank { "unid" }})"
    } else ""

    val (icono, colorTexto, colorFondo) = when {
        esVenta -> Triple(Icons.Outlined.ShoppingCart, EstiloApple.acento, EstiloApple.acento.copy(alpha = 0.12f))
        esCompra -> Triple(Icons.Outlined.Inventory2, EstiloApple.verde, EstiloApple.verde.copy(alpha = 0.12f))
        esCuarentena -> Triple(Icons.Outlined.Lock, EstiloApple.ambar, EstiloApple.ambar.copy(alpha = 0.12f))
        esLiberacion -> Triple(Icons.Outlined.LockOpen, EstiloApple.turquesa, EstiloApple.turquesa.copy(alpha = 0.12f))
        esMerma -> Triple(Icons.Outlined.DeleteOutline, EstiloApple.rojo, EstiloApple.rojo.copy(alpha = 0.12f))
        esDevolucion -> Triple(Icons.AutoMirrored.Outlined.AssignmentReturn, EstiloApple.ambar, EstiloApple.ambar.copy(alpha = 0.12f))
        esAjustePrecio -> Triple(Icons.Outlined.Sell, EstiloApple.purpura, EstiloApple.purpura.copy(alpha = 0.12f))
        esCorreccionVenc -> Triple(Icons.Outlined.Schedule, EstiloApple.ambar, EstiloApple.ambar.copy(alpha = 0.12f))
        else -> Triple(Icons.Outlined.History, EstiloApple.grafito, EstiloApple.fondoPista)
    }

    val (textoVar, colorVar) = when {
        esCuarentena -> "−$cantStr $empaqueMostrar" to EstiloApple.ambar
        esLiberacion -> "+$cantStr $empaqueMostrar" to EstiloApple.turquesa
        esAjustePrecio -> "Precio Actualizado" to EstiloApple.purpura
        esCreacion -> "Alta Catálogo" to EstiloApple.acento
        esCorreccionVenc -> "Vencimiento Corregido" to EstiloApple.ambar
        mov.cantidad == 0.0 -> "—" to FDColors.TextSecondary
        esEgreso -> "−$cantStr $empaqueMostrar" to EstiloApple.rojo
        else -> "+$cantStr $empaqueMostrar" to EstiloApple.verde
    }

    return MetaVisualMovimiento(
        icono = icono,
        colorTexto = colorTexto,
        colorFondo = colorFondo,
        textoVariacion = textoVar,
        colorVariacion = colorVar,
        textoEquivalenciaFisica = textoEquiv,
        esEgreso = esEgreso,
        esAjusteSinStock = esAjustePrecio || esCreacion || esCorreccionVenc
    )
}

/**
 * Ficha premium de auditoría: al tocar un movimiento se abre su detalle
 * completo en la tarjeta Inset de iOS.
 */
@Composable
private fun DialogoAuditoriaMovimiento(
    mov: MovimientoInventario,
    producto: MoldeProductos,
    onCerrar: () -> Unit
) {
    val meta = remember(mov, producto) { calcularMetaVisualMovimiento(mov, producto) }
    val tieneSaldoValido = mov.stockResultante > 0.0001 || (mov.stockResultante == 0.0 && mov.stockAnterior > 0.0001)
    val saldoTxt = if (tieneSaldoValido) {
        "${AyudasDetalleProducto.formatearCantidadExacta(mov.stockResultante)} ${producto.unidadBase.ifBlank { "unid" }}"
    } else {
        "No registrado en este movimiento"
    }
    val costoTxt = if (mov.costoTotal > 0.0) MonedaHelper.formatearSimple(mov.costoTotal) else "Sin impacto monetario"
    val refNum = mov.referenciaNumero.ifBlank { mov.referenciaId.ifBlank { "—" } }

    DialogoDetalleApple(
        icono = meta.icono,
        colorIcono = meta.colorTexto,
        titulo = ProductDetailMapper.formatearTipoMovimiento(mov.tipo),
        subtitulo = listOfNotNull(
            mov.fecha.ifBlank { null },
            mov.loteNumero.takeIf { it.isNotBlank() }?.let { "Lote $it" }
        ).joinToString(" · "),
        onCerrar = onCerrar
    ) {
        DatoFilaApple("Impacto en stock", meta.textoVariacion, colorValor = meta.colorVariacion)
        LineaFina()
        DatoFilaApple("Saldo resultante", saldoTxt)
        LineaFina()
        DatoFilaApple(
            "Impacto económico",
            costoTxt,
            colorValor = if (mov.costoTotal > 0.0) EstiloApple.acento else FDColors.TextTertiary
        )
        LineaFina()
        DatoFilaApple("Lote asociado", mov.loteNumero.ifBlank { "Sin lote asignado" })
        LineaFina()
        DatoFilaApple("Responsable", AyudasDetalleProducto.nombreResponsableKardex(mov.usuarioNombre))
        LineaFina()
        DatoFilaApple("N° comprobante / ticket", refNum, colorValor = FDColors.TextSecondary)
        val referenciaLimpia = sanitizarReferenciaKardex(mov.referencia, mov.loteNumero)
        if (referenciaLimpia.isNotBlank()) {
            LineaFina()
            BloqueTextoApple("Detalle y contexto", referenciaLimpia)
        }
        if (mov.id.isNotBlank()) {
            LineaFina()
            DatoFilaApple(
                "ID de auditoría",
                mov.id,
                mono = true,
                colorValor = FDColors.TextTertiary
            )
        }
    }
}

/**
 * Estado vacío cuando los filtros ocultan todo, ofreciendo limpiar filtros.
 */
@Composable
private fun VacioFiltradoConLimpieza(
    hayFiltros: Boolean,
    onLimpiar: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            EstadoVacioApple(
                icono = Icons.Outlined.SearchOff,
                titulo = if (hayFiltros) {
                    "No se encontraron movimientos para el filtro aplicado"
                } else {
                    "No hay movimientos para mostrar"
                },
                detalle = if (hayFiltros) {
                    "Prueba con otra categoría o quita la búsqueda para ver todo el historial."
                } else {
                    "Las compras, dispensaciones y mermas aparecerán aquí en tiempo real."
                }
            )
            if (hayFiltros) {
                BotonPastilla(
                    texto = "Limpiar filtros",
                    onClick = onLimpiar,
                    destacado = true
                )
            }
        }
    }
}

/**
 * Pie de paginación real del Kardex al estilo Apple.
 */
@Composable
private fun PiePaginacionKardex(
    hayMas: Boolean,
    cargando: Boolean,
    onCargarMas: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        when {
            cargando -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = EstiloApple.acento,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Cargando movimientos anteriores…",
                        style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                }
            }
            hayMas -> {
                BotonPastilla(
                    texto = "Cargar más movimientos",
                    onClick = onCargarMas,
                    habilitado = !cargando
                )
            }
            else -> {
                Text(
                    text = "Todos los movimientos cargados · historial completo",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextTertiary
                )
            }
        }
    }
}
