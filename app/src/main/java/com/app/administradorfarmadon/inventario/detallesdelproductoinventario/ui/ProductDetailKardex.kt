package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.AssignmentReturn
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.stockVendible
import com.app.administradorfarmadon.inventario.compartido.ui.apple.*
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AyudasDetalleProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailMapper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.DialogoAppleConfirmacion
import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** Segmento que repite un comprobante ya presente en la misma referencia. */
private val REGEX_COMPROBANTE_REPETIDO =
    Regex("^\\(?Comprobante\\s+([^)]+)\\)?$", RegexOption.IGNORE_CASE)

/** Separadores de la referencia para comparar tickets completos, no pedazos. */
private val REGEX_SEPARADOR_REFERENCIA = Regex("[^A-Za-z0-9-]+")

/**
 * Módulo de Kardex y Trazabilidad estilo Apple iPadOS Human Interface Guidelines.
 *
 * Características de diseño profesional:
 * - Estilo Inset Grouped con agrupación cronológica por mes (OCTUBRE 2026, SEPTIEMBRE 2026).
 * - Segmented Control nativo de Apple con contadores por categoría (Todos, Ventas, Entradas, Mermas, Devoluciones, Ajustes).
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
    filtroCategoriaInicial: String = "TODOS",
    movimientosCargando: Boolean = false,
    kardexError: String? = null,
    onReintentarKardex: () -> Unit = {},
    hayMasMovimientos: Boolean = false,
    cargandoMasMovimientos: Boolean = false,
    onCargarMasMovimientos: () -> Unit = {},
    /** true si la persona puede corregir stock (dueño o administración). */
    puedeCorregirDevolucion: Boolean = false,
    /** true mientras una corrección de devolución está en curso. */
    corrigiendoDevolucion: Boolean = false,
    /**
     * Corrige una devolución marcada como dañada/vencida cuando el producto
     * estaba en buen estado: devuelve la mercadería al lote y anula la merma.
     * No toca el dinero ni la nota de crédito.
     */
    onCorregirDevolucion: (MovimientoInventario) -> Unit = {}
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
                CargaApple(size = 20.dp, strokeWidth = 2.5.dp, color = EstiloApple.acento)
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
        var filtroSeleccionado by remember(p.indice, filtroCategoriaInicial) {
            mutableStateOf(filtroCategoriaInicial)
        }
        var filtroPresentacion by remember(p.indice) { mutableStateOf("TODAS") }
        var busquedaKardex by remember(p.indice, busquedaInicial) { mutableStateOf(busquedaInicial) }
        var movimientoSeleccionado by remember(p.indice) { mutableStateOf<MovimientoInventario?>(null) }
        var correccionPendiente by remember(p.indice) { mutableStateOf<MovimientoInventario?>(null) }

        val hoy = remember { Calendar.getInstance() }
        val anoActual = hoy.get(Calendar.YEAR)
        val mesActual = hoy.get(Calendar.MONTH) // 0-based
        val claveMesActual = String.format(Locale.US, "%04d-%02d", anoActual, mesActual + 1)

        var anoStepper by remember(p.indice) { mutableStateOf(anoActual) }
        var mesStepper by remember(p.indice) { mutableStateOf(mesActual) }

        // Clave de filtrado: "TODOS" o "YYYY-MM"
        // Si el producto registra movimientos en el mes en curso, enfoca dicho mes;
        // en caso contrario, selecciona "TODOS" para ver su historial sin pantallas vacías al abrir.
        // El mes elegido pertenece a la persona, no al último snapshot: si
        // llega un movimiento nuevo mientras recorre el historial, la lista
        // no debe saltar ni volver al mes actual. Solo se inicializa una vez
        // por producto, cuando ya hay movimientos reales para decidir.
        var mesSeleccionado by remember(p.indice) {
            val tieneEnMesActual = movements.any { claveMesKardex(it) == claveMesActual }
            mutableStateOf(if (tieneEnMesActual) claveMesActual else "TODOS")
        }

        val onMesAnterior = {
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, anoStepper)
                set(Calendar.MONTH, mesStepper)
                add(Calendar.MONTH, -1)
            }
            anoStepper = cal.get(Calendar.YEAR)
            mesStepper = cal.get(Calendar.MONTH)
            mesSeleccionado = String.format(Locale.US, "%04d-%02d", anoStepper, mesStepper + 1)
        }

        val puedeAvanzarMes = (anoStepper < anoActual) || (anoStepper == anoActual && mesStepper < mesActual)

        val onMesSiguiente = {
            if (puedeAvanzarMes) {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.YEAR, anoStepper)
                    set(Calendar.MONTH, mesStepper)
                    add(Calendar.MONTH, 1)
                }
                anoStepper = cal.get(Calendar.YEAR)
                mesStepper = cal.get(Calendar.MONTH)
                mesSeleccionado = String.format(Locale.US, "%04d-%02d", anoStepper, mesStepper + 1)
            }
        }

        val onIrAHoy = {
            anoStepper = anoActual
            mesStepper = mesActual
            mesSeleccionado = claveMesActual
        }

        val onToggleHistorialCompleto = {
            mesSeleccionado = if (mesSeleccionado == "TODOS") {
                String.format(Locale.US, "%04d-%02d", anoStepper, mesStepper + 1)
            } else {
                "TODOS"
            }
        }

        LaunchedEffect(p.indice, busquedaInicial) {
            if (busquedaInicial.isNotBlank()) {
                val matchPres = p.presentaciones.firstOrNull {
                    it.nombre.equals(busquedaInicial, ignoreCase = true) ||
                    it.presentacionId.equals(busquedaInicial, ignoreCase = true) ||
                    it.empaque.equals(busquedaInicial, ignoreCase = true)
                }
                if (matchPres != null) {
                    // El filtro usa el nombre del formato real ("Tableta",
                    // "Blíster"), no el nombre comercial con contenido.
                    filtroPresentacion = FormatoCantidadInventario.nombreFormatoVisible(
                        matchPres.empaque.ifBlank { matchPres.nombre }
                    )
                    busquedaKardex = ""
                } else {
                    busquedaKardex = busquedaInicial
                }
            }
        }

        val movimientosFiltrados = remember(movements, filtroSeleccionado, filtroPresentacion, busquedaKardex, mesSeleccionado) {
            val q = busquedaKardex.trim().lowercase()
            movements.filter { mov ->
                val tipo = mov.tipo.uppercase()
                val coincideMes = mesSeleccionado == "TODOS" || claveMesKardex(mov) == mesSeleccionado
                val coincideFiltro = when (filtroSeleccionado) {
                    "ENTRADAS" -> esMovimientoEntradaKardex(mov)
                    "SALIDAS" -> esMovimientoSalidaKardex(mov)
                    "VENTAS" -> esMovimientoDeVenta(tipo)
                    "MERMAS" -> (tipo.contains("MERMA") && !tipo.startsWith("ANULACION_MERMA")) || tipo.contains("BAJA") || tipo.contains("DESTRUC") || tipo.contains("SALIDA_AJUSTE")
                    "DEVOLUCIONES" -> tipo.contains("DEVOLUCION") || tipo.contains("CANJE") || tipo.contains("RECLAMO")
                    "AJUSTES" -> (tipo.contains("AJUSTE") || tipo.contains("BLOQUEO") || tipo.contains("CUARENTENA") || tipo.contains("ANULACION") || tipo.contains("CORRECCION")) && !tipo.contains("MUESTRA")
                    "MUESTRAS" -> tipo.contains("MUESTRA")
                    else -> true
                }
                // El formato se resuelve con la MISMA descomposición que muestra
                // la cifra: si salió 1 tableta, pertenece a "Tableta"; no se
                // adivina por el texto de la referencia ni por un campo vacío.
                val coincidePresentacion = if (filtroPresentacion == "TODAS") true else {
                    FormatoCantidadInventario
                        .descomponer(kotlin.math.abs(mov.cantidad), p)
                        .any {
                            FormatoCantidadInventario.nombreFormatoVisible(it.formato)
                                .equals(filtroPresentacion, ignoreCase = true)
                        }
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
                coincideFiltro && coincidePresentacion && coincideBusqueda && coincideMes
            }
        }

        // Movimientos correspondientes al alcance del mes enfocado o a todo el historial
        val movimientosScopeMes = remember(movements, mesSeleccionado) {
            if (mesSeleccionado == "TODOS") movements
            else movements.filter { claveMesKardex(it) == mesSeleccionado }
        }

        // Totales reales de entradas y salidas del periodo enfocado
        val resumenPeriodo = remember(movimientosScopeMes) {
            var entradas = 0.0
            var salidas = 0.0
            val puntos = mutableListOf<Float>()
            movimientosScopeMes.asReversed().forEach { mov ->
                if (!mov.anulada && !esAjusteSinStockKardex(mov.tipo)) {
                    val signo = if (abs(mov.cantidadTotal) > 0.0001) mov.cantidadTotal else mov.cantidad
                    if (signo > 0.0) {
                        entradas += abs(mov.cantidad)
                    } else if (signo < 0.0) {
                        salidas += abs(mov.cantidad)
                    }
                    puntos.add(mov.stockResultante.toFloat().coerceAtLeast(0f))
                }
            }
            Triple(entradas, salidas, puntos)
        }

        // Contadores por categoría para las pastillas de filtro
        val conteosCategorias = remember(movimientosScopeMes) {
            val c = mutableMapOf<String, Int>()
            c["TODOS"] = movimientosScopeMes.size
            c["ENTRADAS"] = movimientosScopeMes.count { esMovimientoEntradaKardex(it) }
            c["SALIDAS"] = movimientosScopeMes.count { esMovimientoSalidaKardex(it) }
            c["AJUSTES"] = movimientosScopeMes.count {
                val t = it.tipo.uppercase()
                (t.contains("AJUSTE") || t.contains("BLOQUEO") || t.contains("CUARENTENA") || t.contains("ANULACION") || t.contains("CORRECCION")) &&
                    !t.contains("MUESTRA")
            }
            c["MUESTRAS"] = movimientosScopeMes.count { it.tipo.uppercase().contains("MUESTRA") }
            c["DEVOLUCIONES"] = movimientosScopeMes.count {
                val t = it.tipo.uppercase()
                t.contains("DEVOLUCION") || t.contains("CANJE") || t.contains("RECLAMO")
            }
            c
        }

        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            val esDosColumnas = maxWidth >= 720.dp

            val columnaResumen: @Composable (Modifier) -> Unit = { mod ->
                ColumnaResumenKardexBento(
                    producto = p,
                    entradasPeriodo = resumenPeriodo.first,
                    salidasPeriodo = resumenPeriodo.second,
                    puntosTendencia = resumenPeriodo.third,
                    anoStepper = anoStepper,
                    mesStepper = mesStepper,
                    mesSeleccionado = mesSeleccionado,
                    puedeAvanzarMes = puedeAvanzarMes,
                    onMesAnterior = onMesAnterior,
                    onMesSiguiente = onMesSiguiente,
                    onIrAHoy = onIrAHoy,
                    onToggleHistorialCompleto = onToggleHistorialCompleto,
                    modifier = mod
                )
            }

            val tarjetaMovimientos: @Composable (Modifier) -> Unit = { mod ->
                TarjetaMovimientosKardexBento(
                    producto = p,
                    movimientosFiltrados = movimientosFiltrados,
                    movimientosScopeMes = movimientosScopeMes,
                    busqueda = busquedaKardex,
                    onBusquedaChange = { busquedaKardex = it },
                    filtroTipo = filtroSeleccionado,
                    onFiltroTipoChange = { filtroSeleccionado = it },
                    filtroPresentacion = filtroPresentacion,
                    onFiltroPresentacionChange = { filtroPresentacion = it },
                    conteosCategorias = conteosCategorias,
                    kardexError = kardexError,
                    onReintentarKardex = onReintentarKardex,
                    hayMasMovimientos = hayMasMovimientos,
                    cargandoMasMovimientos = cargandoMasMovimientos,
                    onCargarMasMovimientos = onCargarMasMovimientos,
                    hayFiltrosActivos = AyudasDetalleProducto.hayFiltrosKardexActivos(
                        filtroSeleccionado,
                        filtroPresentacion,
                        busquedaKardex
                    ) || mesSeleccionado != "TODOS",
                    onLimpiarFiltros = {
                        filtroSeleccionado = "TODOS"
                        filtroPresentacion = "TODAS"
                        busquedaKardex = ""
                        mesSeleccionado = "TODOS"
                    },
                    onSeleccionarMovimiento = { movimientoSeleccionado = it },
                    modifier = mod
                )
            }

            if (esDosColumnas) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    columnaResumen(Modifier.width(296.dp))
                    tarjetaMovimientos(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    columnaResumen(Modifier.fillMaxWidth())
                    tarjetaMovimientos(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        }

        // ── 3. DIÁLOGO MODERNO DE AUDITORÍA PROFUNDA ──
        movimientoSeleccionado?.let { mov ->
            DialogoAuditoriaMovimiento(
                mov = mov,
                producto = p,
                onCerrar = { movimientoSeleccionado = null },
                correccionDisponible = puedeCorregirDevolucion &&
                    !mov.anulada &&
                    esMovimientoCorregible(mov),
                onPedirCorreccion = { correccionPendiente = mov }
            )
        }

        // ── 4. CONFIRMACIÓN DE LA CORRECCIÓN ──
        correccionPendiente?.let { mov ->
            val devolucion = mov.referenciaNumero.substringBefore(" (").ifBlank { "esta devolución" }
            // La confirmación también habla en presentaciones reales.
            val cantidadLegible = FormatoCantidadInventario
                .formatear(kotlin.math.abs(mov.cantidad), p)
                .ifBlank {
                    AyudasDetalleProducto.formatearCantidadExacta(kotlin.math.abs(mov.cantidad)) +
                        " " + mov.unidadVisual.ifBlank { p.empaque.ifBlank { "unidad" } }
                }
            val lote = mov.loteNumero.ifBlank { "su lote original" }
            DialogoAppleConfirmacion(
                titulo = "Corregir la devolución",
                mensaje = "La devolución $devolucion se registró como producto no apto. " +
                    "Se devolverán $cantidadLegible a $lote y la merma quedará anulada.",
                detalleAdicional = "El dinero ya devuelto y la nota de crédito no cambian.",
                textoConfirmar = if (corrigiendoDevolucion) "Corrigiendo…" else "Corregir devolución",
                textoCancelar = "Cancelar",
                esDestructivo = false,
                icono = Icons.AutoMirrored.Outlined.AssignmentReturn,
                onConfirmar = {
                    if (!corrigiendoDevolucion) {
                        onCorregirDevolucion(mov)
                        correccionPendiente = null
                    }
                },
                onCancelar = { correccionPendiente = null }
            )
        }
    }
}

/**
 * Predicado unificado de entradas de inventario para filtros y métricas del Kardex.
 */
private fun esMovimientoEntradaKardex(mov: MovimientoInventario): Boolean {
    val tipo = mov.tipo.uppercase()
    return tipo.contains("ENTRADA") ||
        tipo.contains("COMPRA") ||
        tipo.contains("INGRESO") ||
        tipo.contains("REABASTECIMIENTO") ||
        tipo.contains("CREACION") ||
        (mov.cantidad > 0 && !tipo.contains("DESBLOQUEO") && !esMovimientoDeVenta(tipo))
}

/**
 * Predicado unificado de salidas de inventario (ventas, mermas, bajas y retiros).
 */
private fun esMovimientoSalidaKardex(mov: MovimientoInventario): Boolean {
    val tipo = mov.tipo.uppercase()
    if (tipo.contains("MUESTRA")) return false
    if (tipo.startsWith("ANULACION_MERMA")) return false
    return esMovimientoDeVenta(tipo) ||
        tipo.contains("MERMA") ||
        tipo.contains("BAJA") ||
        tipo.contains("DESTRUC") ||
        tipo.contains("SALIDA_AJUSTE") ||
        (mov.cantidad < 0 && !tipo.contains("AJUSTE") && !tipo.contains("BLOQUEO") && !tipo.contains("CUARENTENA"))
}

/**
 * Indica si el tipo de movimiento no altera el conteo físico del stock.
 */
private fun esAjusteSinStockKardex(tipo: String): Boolean {
    val t = tipo.uppercase()
    return t == "AJUSTE_PRECIOS_PRESENTACIONES" ||
        t == "AJUSTE_PRECIO" ||
        t == "CREACION_PRODUCTO" ||
        t == "CORRECCION_VENCIMIENTO"
}

/**
 * Columna izquierda del diseño Bento Grid de Kardex:
 * anillo de stock actual, tarjetas de entradas/salidas, sparkline de tendencia y selector de mes.
 */
@Composable
private fun ColumnaResumenKardexBento(
    producto: MoldeProductos,
    entradasPeriodo: Double,
    salidasPeriodo: Double,
    puntosTendencia: List<Float>,
    anoStepper: Int,
    mesStepper: Int,
    mesSeleccionado: String,
    puedeAvanzarMes: Boolean,
    onMesAnterior: () -> Unit,
    onMesSiguiente: () -> Unit,
    onIrAHoy: () -> Unit,
    onToggleHistorialCompleto: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stockDisponible = remember(producto.lotes) { producto.stockVendible }
    val stockMinimo = producto.stockMinimoBase
    val unidadTexto = producto.empaque.ifBlank { producto.unidadBase.ifBlank { "unid" } }.lowercase()

    val calLabel = remember(anoStepper, mesStepper) {
        Calendar.getInstance().apply {
            set(Calendar.YEAR, anoStepper)
            set(Calendar.MONTH, mesStepper)
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }
    val mesCorto = remember(calLabel) {
        SimpleDateFormat("MMM", Locale.forLanguageTag("es-ES")).format(calLabel.time)
            .replace(".", "")
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
    }
    val mesLargo = remember(calLabel) {
        SimpleDateFormat("MMMM", Locale.forLanguageTag("es-ES")).format(calLabel.time)
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Tarjeta Stock actual con anillo + Entradas / Salidas integradas
        TarjetaStockActualKardex(
            stockDisponible = stockDisponible,
            stockMinimo = stockMinimo,
            unidadTexto = unidadTexto,
            entradasPeriodo = entradasPeriodo,
            salidasPeriodo = salidasPeriodo
        )

        // 2. Tarjeta Tendencia con sparkline suave
        TarjetaTendenciaKardex(
            puntos = puntosTendencia,
            stockActual = stockDisponible.toFloat(),
            etiquetaPeriodo = if (mesSeleccionado == "TODOS") "Histórico" else "$mesCorto $anoStepper"
        )

        // 3. Selector de mes inferior tipo cápsula
        TarjetaSelectorMesKardex(
            etiquetaMes = if (mesSeleccionado == "TODOS") "Historial completo" else "$mesLargo $anoStepper",
            puedeAvanzarMes = puedeAvanzarMes && mesSeleccionado != "TODOS",
            esHistorialCompleto = mesSeleccionado == "TODOS",
            onMesAnterior = onMesAnterior,
            onMesSiguiente = onMesSiguiente,
            onToggleHistorialCompleto = onToggleHistorialCompleto,
            onIrAHoy = onIrAHoy
        )
    }
}

/**
 * Tarjeta de stock actual con indicador circular tipo Apple Fitness / Health
 * y grilla de Entradas / Salidas del periodo.
 */
@Composable
private fun TarjetaStockActualKardex(
    stockDisponible: Double,
    stockMinimo: Double,
    unidadTexto: String,
    entradasPeriodo: Double,
    salidasPeriodo: Double
) {
    val colorAnillo = when {
        stockDisponible <= 0.0001 -> EstiloApple.rojo
        stockMinimo > 0.0 && stockDisponible <= stockMinimo + 0.001 -> EstiloApple.ambar
        else -> EstiloApple.verde
    }
    val fraccion = when {
        stockDisponible <= 0.0001 -> 0f
        stockMinimo > 0.0 -> (stockDisponible / (stockMinimo * 2.0)).toFloat().coerceIn(0.12f, 1f)
        else -> 0.72f
    }
    val colorPista = EstiloApple.fondoPista

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Stock actual",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = EstiloApple.textoTitulo
                )
                Text(
                    text = if (stockMinimo > 0.0) {
                        "Mínimo ${AyudasDetalleProducto.formatearCantidadExacta(stockMinimo)}"
                    } else {
                        "Sin mínimo"
                    },
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = EstiloApple.textoSecundario
                )
            }

            Box(
                modifier = Modifier.size(134.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 12.dp.toPx()
                    val diameter = size.minDimension - strokePx
                    val topLeft = Offset(strokePx / 2f, strokePx / 2f)
                    val arcSize = Size(diameter, diameter)

                    drawArc(
                        color = colorPista,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    if (fraccion > 0f) {
                        drawArc(
                            color = colorAnillo,
                            startAngle = -90f,
                            sweepAngle = 360f * fraccion,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = AyudasDetalleProducto.formatearCantidadExacta(stockDisponible),
                        style = EstiloApple.tituloGrande.copy(
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = EstiloApple.textoTitulo,
                        maxLines = 1
                    )
                    Text(
                        text = unidadTexto,
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = EstiloApple.textoSecundario,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TarjetaKpiKardex(
                    titulo = "Entradas",
                    valor = if (entradasPeriodo > 0.0) "+${AyudasDetalleProducto.formatearCantidadExacta(entradasPeriodo)}" else "0",
                    colorValor = if (entradasPeriodo > 0.0) EstiloApple.verde else EstiloApple.textoTitulo,
                    modifier = Modifier.weight(1f)
                )
                TarjetaKpiKardex(
                    titulo = "Salidas",
                    valor = if (salidasPeriodo > 0.0) "−${AyudasDetalleProducto.formatearCantidadExacta(salidasPeriodo)}" else "0",
                    colorValor = if (salidasPeriodo > 0.0) EstiloApple.rojo else EstiloApple.textoTitulo,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Bloque compacto de métrica numérica para Entradas y Salidas del periodo.
 */
@Composable
private fun TarjetaKpiKardex(
    titulo: String,
    valor: String,
    colorValor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoPista,
        shape = RoundedCornerShape(15.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = titulo,
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = EstiloApple.textoSecundario
            )
            Text(
                text = valor,
                style = EstiloApple.cifra.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = colorValor,
                maxLines = 1
            )
        }
    }
}

/**
 * Tarjeta de tendencia con gráfico Bezier suave de evolución de stock en el periodo.
 */
@Composable
private fun TarjetaTendenciaKardex(
    puntos: List<Float>,
    stockActual: Float,
    etiquetaPeriodo: String
) {
    val serie = remember(puntos, stockActual) {
        when {
            puntos.size >= 2 -> puntos
            puntos.size == 1 -> listOf(puntos.first(), puntos.first())
            else -> listOf(stockActual.coerceAtLeast(0f), stockActual.coerceAtLeast(0f))
        }
    }
    val colorVerde = EstiloApple.verde
    val colorAmbar = EstiloApple.ambar
    val colorAcento = EstiloApple.acento

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tendencia",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = EstiloApple.textoSecundario
                )
                Text(
                    text = etiquetaPeriodo,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = EstiloApple.textoMuted
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                val minVal = serie.minOrNull() ?: 0f
                val maxVal = serie.maxOrNull() ?: 1f
                val range = (maxVal - minVal).takeIf { it > 0.001f } ?: 1f
                val padV = 6.dp.toPx()
                val usableH = (size.height - padV * 2).coerceAtLeast(1f)
                val stepX = if (serie.size > 1) size.width / (serie.size - 1) else size.width

                val coords = serie.mapIndexed { idx, v ->
                    val x = idx * stepX
                    val norm = if (maxVal - minVal <= 0.001f) 0.5f else (v - minVal) / range
                    val y = size.height - padV - (norm * usableH)
                    Offset(x, y)
                }

                val strokePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 0 until coords.lastIndex) {
                        val p0 = coords[i]
                        val p1 = coords[i + 1]
                        val cx = (p0.x + p1.x) / 2f
                        cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(strokePath)
                    lineTo(coords.last().x, size.height)
                    lineTo(coords.first().x, size.height)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            colorAmbar.copy(alpha = 0.16f),
                            Color.Transparent
                        )
                    )
                )

                drawPath(
                    path = strokePath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(colorVerde, colorAmbar, colorAcento)
                    ),
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
    }
}

/**
 * Selector de mes tipo cápsula en la parte inferior de la columna de resumen.
 */
@Composable
private fun TarjetaSelectorMesKardex(
    etiquetaMes: String,
    puedeAvanzarMes: Boolean,
    esHistorialCompleto: Boolean,
    onMesAnterior: () -> Unit,
    onMesSiguiente: () -> Unit,
    onToggleHistorialCompleto: () -> Unit,
    onIrAHoy: () -> Unit
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onMesAnterior,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ChevronLeft,
                    contentDescription = "Mes anterior",
                    tint = EstiloApple.textoTitulo,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onToggleHistorialCompleto() }
                    .padding(vertical = 4.dp)
            ) {
                Text(
                    text = etiquetaMes,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = if (esHistorialCompleto) EstiloApple.acento else EstiloApple.textoTitulo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (esHistorialCompleto) {
                    Text(
                        text = "Tocar para volver al mes",
                        style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                        color = EstiloApple.textoMuted,
                        modifier = Modifier.clickable { onIrAHoy() }
                    )
                }
            }

            IconButton(
                onClick = onMesSiguiente,
                enabled = puedeAvanzarMes,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Mes siguiente",
                    tint = if (puedeAvanzarMes) EstiloApple.textoTitulo else EstiloApple.textoMuted.copy(alpha = 0.35f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Tarjeta principal derecha con buscador, píldoras de categoría y lista perezosa de movimientos.
 */
@Composable
private fun TarjetaMovimientosKardexBento(
    producto: MoldeProductos,
    movimientosFiltrados: List<MovimientoInventario>,
    movimientosScopeMes: List<MovimientoInventario>,
    busqueda: String,
    onBusquedaChange: (String) -> Unit,
    filtroTipo: String,
    onFiltroTipoChange: (String) -> Unit,
    filtroPresentacion: String,
    onFiltroPresentacionChange: (String) -> Unit,
    conteosCategorias: Map<String, Int>,
    kardexError: String?,
    onReintentarKardex: () -> Unit,
    hayMasMovimientos: Boolean,
    cargandoMasMovimientos: Boolean,
    onCargarMasMovimientos: () -> Unit,
    hayFiltrosActivos: Boolean,
    onLimpiarFiltros: () -> Unit,
    onSeleccionarMovimiento: (MovimientoInventario) -> Unit,
    modifier: Modifier = Modifier
) {
    val formatosDisponibles = remember(movimientosScopeMes, producto) {
        val conteo = linkedMapOf<String, Int>()
        movimientosScopeMes.forEach { mov ->
            val formatosDelMovimiento = FormatoCantidadInventario
                .descomponer(kotlin.math.abs(mov.cantidad), producto)
                .map { FormatoCantidadInventario.nombreFormatoVisible(it.formato) }
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase() }
            formatosDelMovimiento.forEach { formato ->
                conteo[formato] = (conteo[formato] ?: 0) + 1
            }
        }
        val jerarquia = jerarquiaFormatos(producto).map { it.lowercase() }
        conteo.entries.sortedWith(
            compareBy(
                {
                    jerarquia.indexOf(it.key.lowercase())
                        .takeIf { indice -> indice >= 0 }
                        ?: Int.MAX_VALUE
                },
                { it.key.lowercase() }
            )
        )
    }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 0.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Cabecera de la tarjeta: Título "Movimientos" + Buscador
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Movimientos",
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = EstiloApple.textoTitulo
                )

                BuscadorApple(
                    texto = busqueda,
                    onTextoCambiado = onBusquedaChange,
                    marcador = "Buscar...",
                    modifier = Modifier.widthIn(min = 180.dp, max = 260.dp)
                )
            }

            // Píldoras de filtro por categoría
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PastillaFiltroKardex(
                    etiqueta = "Todos",
                    activo = filtroTipo == "TODOS",
                    onClick = { onFiltroTipoChange("TODOS") }
                )
                PastillaFiltroKardex(
                    etiqueta = "Entradas",
                    activo = filtroTipo == "ENTRADAS",
                    onClick = { onFiltroTipoChange("ENTRADAS") }
                )
                PastillaFiltroKardex(
                    etiqueta = "Salidas",
                    activo = filtroTipo == "SALIDAS",
                    onClick = { onFiltroTipoChange("SALIDAS") }
                )
                PastillaFiltroKardex(
                    etiqueta = "Ajustes",
                    activo = filtroTipo == "AJUSTES",
                    onClick = { onFiltroTipoChange("AJUSTES") }
                )
                PastillaFiltroKardex(
                    etiqueta = "Muestras",
                    activo = filtroTipo == "MUESTRAS",
                    onClick = { onFiltroTipoChange("MUESTRAS") }
                )
                if (filtroTipo == "DEVOLUCIONES" || (conteosCategorias["DEVOLUCIONES"] ?: 0) > 0) {
                    PastillaFiltroKardex(
                        etiqueta = "Devoluciones",
                        activo = filtroTipo == "DEVOLUCIONES",
                        onClick = { onFiltroTipoChange("DEVOLUCIONES") }
                    )
                }
            }

            // Filtro secundario por formato físico (solo si hay 2+ presentaciones distintas)
            if (formatosDisponibles.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Formato",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                        color = EstiloApple.textoMuted
                    )
                    formatosDisponibles.forEach { (nombre, conteo) ->
                        val activo = filtroPresentacion.equals(nombre, ignoreCase = true)
                        ElementoFormatoKardex(
                            etiqueta = nombre,
                            conteo = conteo,
                            activo = activo,
                            onClick = {
                                onFiltroPresentacionChange(if (activo) "TODAS" else nombre)
                            }
                        )
                    }
                }
            }

            // Aviso sutil en caso de conexión interrumpida
            if (kardexError != null) {
                Surface(
                    color = EstiloApple.ambar.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.5.dp, EstiloApple.ambar.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudOff,
                            contentDescription = null,
                            tint = EstiloApple.ambar,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Conexión interrumpida · mostrando últimos movimientos",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                            color = EstiloApple.textoTitulo,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        BotonPastilla(
                            texto = "Reconectar",
                            onClick = onReintentarKardex
                        )
                    }
                }
            }

            HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)

            if (movimientosFiltrados.isEmpty()) {
                VacioFiltradoConLimpieza(
                    hayFiltros = hayFiltrosActivos,
                    onLimpiar = onLimpiarFiltros
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    flingBehavior = recuerdoFlingAppleSuave()
                ) {
                    itemsIndexed(
                        items = movimientosFiltrados,
                        key = { indice, mov ->
                            "mov_${mov.id.ifBlank { indice.toString() }}"
                        },
                        contentType = { _, _ -> "movimiento_kardex" }
                    ) { indice, mov ->
                        FilaMovimientoKardexApple(
                            mov = mov,
                            producto = producto,
                            onSeleccionar = { onSeleccionarMovimiento(mov) }
                        )
                        if (indice < movimientosFiltrados.lastIndex) {
                            HorizontalDivider(
                                color = EstiloApple.bordeTarjeta,
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(start = 52.dp)
                            )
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
}

/**
 * Píldora de categoría para la barra de filtros de Movimientos.
 */
@Composable
private fun PastillaFiltroKardex(
    etiqueta: String,
    activo: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (activo) EstiloApple.textoTitulo else Color.Transparent,
        shape = CircleShape,
        modifier = Modifier
            .clip(CircleShape)
            .clickable { onClick() }
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(
                fontSize = 12.5.sp,
                fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (activo) EstiloApple.fondoTarjeta else EstiloApple.textoSecundario,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}

/**
 * Elemento compacto de filtro por formato físico.
 */
@Composable
private fun ElementoFormatoKardex(
    etiqueta: String,
    conteo: Int,
    activo: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(
                fontSize = 12.sp,
                fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium,
                color = if (activo) EstiloApple.acento else EstiloApple.textoSecundario
            ),
            maxLines = 1
        )
        Text(
            text = conteo.toString(),
            style = EstiloApple.auxiliar.copy(
                fontSize = 11.sp,
                color = if (activo) EstiloApple.acento else EstiloApple.textoMuted
            )
        )
    }
}

/**
 * Orden físico del producto: envase maestro, presentaciones declaradas y
 * unidad de contenido al final.
 *
 * @param producto Ficha del producto.
 * @return Nombres de formato en el orden en que se cuenta la mercadería.
 */
private fun jerarquiaFormatos(producto: MoldeProductos): List<String> {
    val contenido = producto.contenido.trim().replace(',', '.').toDoubleOrNull()
        ?.takeIf { it > 0.0 }
        ?: 0.0
    val base = producto.empaque.ifBlank { producto.unidadBase }
    val unidadContenido = FormatoCantidadInventario
        .nombreUnidadVisible(producto.contenidoUnidad)

    // El orden físico lo manda cuánto contiene cada envase: la caja (10
    // blísters) va antes que el blíster, y la tableta al final.
    val piezas = mutableListOf<Pair<String, Double>>()
    piezas += base to 1.0
    if (contenido > 0.0) {
        producto.presentaciones.forEach { presentacion ->
            if (com.app.administradorfarmadon.inventario.compartido.logica.UnidadVentaHelper.esPresentacionEnvaseMaestro(
                    presentacion = presentacion,
                    empaqueMaestro = producto.empaque,
                    contenidoMaestroTexto = producto.contenido,
                    unidadContenidoMaestro = producto.contenidoUnidad
                )
            ) {
                return@forEach
            }
            val nombre = presentacion.empaque.ifBlank { presentacion.nombre }
            val factor = if (com.app.administradorfarmadon.inventario.compartido.logica.UnidadVentaHelper.esCantidadMedidaEnEnvases(
                    presentacion = presentacion,
                    empaqueMaestro = producto.empaque,
                    unidadContenidoMaestro = producto.contenidoUnidad
                )
            ) {
                presentacion.cantidad
            } else {
                presentacion.cantidad / contenido
            }
            if (nombre.isNotBlank() && factor > 0.0) {
                piezas += nombre to factor
            }
        }
        if (!FormatoCantidadInventario.esUnidadDeMedida(unidadContenido)) {
            piezas += unidadContenido to (1.0 / contenido)
        }
    }

    return piezas
        .sortedByDescending { it.second }
        .map { FormatoCantidadInventario.nombreFormatoVisible(it.first) }
        .filter { it.isNotBlank() }
        .distinctBy { it.lowercase() }
}

/**
 * Fila de movimiento estilo Apple con squircle suave, trazabilidad higienizada y delta en alto contraste.
 *
 * La fila se mantiene liviana a propósito: agrupa saldo y dinero en un solo
 * texto y no crea capas de animación por fila. Así el scroll no compone ni
 * mide decenas de nodos extra mientras la persona sube y baja el historial.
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
    val referenciaLimpia = remember(mov.referencia, mov.loteNumero) {
        sanitizarReferenciaKardex(mov.referencia, mov.loteNumero)
    }
    val autor = remember(mov.usuarioNombre) {
        AyudasDetalleProducto.nombreResponsableKardex(mov.usuarioNombre)
    }
    val fechaTexto = remember(mov.fecha) {
        ProductDetailMapper.formatRelativeDate(mov.fecha)
    }
    val estadoMovimiento = remember(mov.condicion, mov.corregida, mov.anulada) {
        buildList {
            if (mov.condicion.isNotBlank() && !mov.corregida) add(mov.condicion)
            if (mov.corregida) add("Corregida")
            if (mov.anulada) add("Anulada")
        }.joinToString(" · ")
    }

    val esCreacion = mov.tipo.uppercase() == "CREACION_PRODUCTO"
    val (iconoBadge, colorIcono, fondoBadge) = when {
        esCreacion -> Triple(
            Icons.Outlined.Inventory2,
            FDColors.TextSecondary,
            EstiloApple.fondoPista
        )
        metaVisual.esAjusteSinStock -> Triple(
            metaVisual.icono,
            FDColors.TextSecondary,
            EstiloApple.fondoPista
        )
        metaVisual.esEgreso -> Triple(
            Icons.Default.Remove,
            EstiloApple.rojo,
            EstiloApple.fondoPista
        )
        else -> Triple(
            Icons.Default.Add,
            EstiloApple.verde,
            EstiloApple.fondoPista
        )
    }

    val subtituloLinea = remember(autor, fechaTexto, referenciaLimpia, mov.loteNumero, estadoMovimiento) {
        buildList {
            add("$autor · $fechaTexto")
            if (referenciaLimpia.isNotBlank()) add(referenciaLimpia)
            if (mov.loteNumero.isNotBlank()) add("Lote ${mov.loteNumero}")
            if (estadoMovimiento.isNotBlank()) add(estadoMovimiento)
        }.joinToString(" · ")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSeleccionar() }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Insignia circular pastel con ícono + / − / catálogo
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(fondoBadge),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = iconoBadge,
                contentDescription = null,
                tint = colorIcono,
                modifier = Modifier.size(18.dp)
            )
        }

        // 2. Columna central: título y subtítulo limpio
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = ProductDetailMapper.formatearTipoMovimiento(mov.tipo),
                style = EstiloApple.cuerpo.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp
                ),
                color = EstiloApple.textoTitulo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtituloLinea,
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = EstiloApple.textoSecundario,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // 3. Columna derecha: variación o cápsula "Nuevo" + saldo resultante
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (esCreacion) {
                Surface(
                    color = EstiloApple.acento.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "Nuevo",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = EstiloApple.acento,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            } else {
                val colorDelta = when {
                    metaVisual.esAjusteSinStock || mov.cantidad == 0.0 -> EstiloApple.textoTitulo
                    metaVisual.esEgreso -> EstiloApple.rojo
                    else -> EstiloApple.verde
                }
                Text(
                    text = metaVisual.textoVariacion,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colorDelta,
                    maxLines = 1
                )

                val tieneSaldoValido = mov.stockResultante > 0.0001 ||
                    (mov.stockResultante == 0.0 && mov.stockAnterior > 0.0001)
                if (tieneSaldoValido && !metaVisual.esAjusteSinStock) {
                    Text(
                        text = "Saldo ${FormatoCantidadInventario.formatear(mov.stockResultante, producto)}",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.5.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = EstiloApple.textoMuted,
                        maxLines = 1
                    )
                }
            }
        }

        // 4. Chevron sutil
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Ver detalle",
            tint = EstiloApple.textoMuted,
            modifier = Modifier.size(16.dp)
        )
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

    // Los movimientos viejos de cuarentena guardaban el saldo crudo dentro del
    // motivo ("(Saldo: 4.34000000000000003 disp / 0.01 bloq)"). El Kardex ya
    // muestra el saldo real en presentaciones, así que ese texto no se repite.
    val sinSaldoCrudo = Regex("\\(\\s*Saldo:.*?disp\\s*/.*?bloq\\s*\\)", RegexOption.DOT_MATCHES_ALL)
        .replace(raw, "")
        .trim()

    // 1. Quitar UUIDs de base de datos
    val uuidRegex = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
    var texto = sinSaldoCrudo.replace(uuidRegex, "")
        .replace("Recepción de orden", "")
        .trim()

    // 2. Dividir por viñetas y limpiar fragmentos
    val segmentos = texto.split("·")
        .map { it.trim() }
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

    // 3. Quitar el comprobante repetido: "F001-4444 · Prov: X · (Comprobante F001-4444)".
    //    El ticket ya se lee al inicio; repetirlo alarga la fila sin aportar
    //    nada y obliga a medir texto de más en cada movimiento. Si el
    //    comprobante es la única mención del ticket, se conserva.
    val sinComprobanteRepetido = resultado.filterIndexed { indice, segmento ->
        val comprobante = REGEX_COMPROBANTE_REPETIDO
            .find(segmento)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
        if (comprobante.isNullOrBlank()) {
            true
        } else {
            !resultado.indices.any { otro ->
                otro != indice && resultado[otro]
                    .split(REGEX_SEPARADOR_REFERENCIA)
                    .any { token -> token.equals(comprobante, ignoreCase = true) }
            }
        }
    }

    return sinComprobanteRepetido.joinToString(" · ")
}

/**
 * Clave "yyyy-MM" del mes de un movimiento, en la zona del equipo.
 *
 * @param mov Movimiento del Kardex.
 * @return Clave del mes, o vacío si el movimiento no tiene fecha válida.
 */
private fun claveMesKardex(mov: MovimientoInventario): String =
    if (mov.fechaMs <= 0L) "" else claveMesKardexDeMs(mov.fechaMs)

/**
 * Convierte una fecha en la clave "yyyy-MM".
 *
 * @param fechaMs Fecha real del movimiento.
 * @return Clave comparable del mes.
 */
private fun claveMesKardexDeMs(fechaMs: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = fechaMs }
    return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
}

/**
 * Dice si el movimiento es una venta al cliente.
 *
 * No basta con buscar "VENTA" dentro del nombre: "INVENTARIO" también la
 * contiene y convertía el ajuste inicial en una venta falsa.
 *
 * @param tipoUpper Tipo de movimiento ya en mayúsculas.
 * @return true solo para ventas y dispensaciones reales.
 */
private fun esMovimientoDeVenta(tipoUpper: String): Boolean {
    if (tipoUpper.startsWith("ANULACION")) return false
    return tipoUpper.startsWith("SALIDA_VENTA") ||
        tipoUpper.startsWith("VENTA") ||
        tipoUpper.contains("DISPENS")
}

/**
 * Prefijo corto del dinero en la fila del Kardex.
 *
 * El monto de una devolución es el costo de lo que volvió, no una venta; el de
 * una merma es la pérdida. Sin esta palabra el número queda ambiguo.
 *
 * @param tipo Tipo de movimiento registrado.
 * @return "Costo ", "Venta " o vacío cuando el monto no cambia de nombre.
 */
private fun prefijoMontoKardex(tipo: String): String {
    val t = tipo.uppercase()
    return when {
        esMovimientoDeVenta(t) -> "Venta "
        t.startsWith("ENTRADA_") -> "Costo "
        t.contains("MERMA") || t == "BAJA_LOTE" || t.contains("DESTRUC") -> "Costo "
        else -> ""
    }
}

/**
 * Nombre completo del monto en la ficha de auditoría del movimiento.
 *
 * @param tipo Tipo de movimiento registrado.
 * @return Etiqueta que explica qué representa esa cifra.
 */
private fun etiquetaMontoKardex(tipo: String): String {
    val t = tipo.uppercase()
    return when {
        t == "ANULACION_MERMA_DEVOLUCION" -> "Costo devuelto al inventario"
        esMovimientoDeVenta(t) -> "Total de la venta"
        t.startsWith("ENTRADA_DEVOLUCION") -> "Costo de lo devuelto"
        t.contains("MERMA") || t == "BAJA_LOTE" || t.contains("DESTRUC") -> "Costo de la merma"
        t.startsWith("ENTRADA_") -> "Costo de la entrada"
        t.contains("COMPRA") || t.contains("RECEPCION") -> "Costo de la compra"
        else -> "Impacto económico"
    }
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
    val esCorreccionDevolucion = tipoUpper == "ANULACION_MERMA_DEVOLUCION"
    val esCuarentena = tipoUpper == "BLOQUEO_CUARENTENA_LOTE"
    val esLiberacion = tipoUpper == "DESBLOQUEO_LOTE"
    val esAjustePrecio = tipoUpper == "AJUSTE_PRECIOS_PRESENTACIONES" || tipoUpper == "AJUSTE_PRECIO"
    val esCreacion = tipoUpper == "CREACION_PRODUCTO"
    val esCorreccionVenc = tipoUpper == "CORRECCION_VENCIMIENTO"
    val esVenta = esMovimientoDeVenta(tipoUpper)
    val esCompra = tipoUpper.contains("COMPRA") || tipoUpper == "INGRESO_INICIAL" || tipoUpper == "REABASTECIMIENTO"
    val esMerma = !esCorreccionDevolucion &&
        (tipoUpper.contains("MERMA") || tipoUpper == "BAJA_LOTE" || tipoUpper.contains("DESTRUC"))
    val esDevolucion = tipoUpper.contains("DEVOLUCION") || tipoUpper.contains("CANJE")
    // El SIGNO del movimiento es la verdad del stock: "ENTRADA_AJUSTE_
    // INVENTARIO_INICIAL" contiene la palabra "VENTA" y antes se pintaba como
    // salida (−2) cuando en realidad ingresó (+2). Nadie debe leer al revés su
    // propio inventario.
    val signoFisico = if (abs(mov.cantidadTotal) > 0.0001) mov.cantidadTotal else mov.cantidad
    val esEgreso = signoFisico < 0.0

    val cantAbs = abs(mov.cantidad)
    // La cifra habla el idioma real del producto: "1 blíster", nunca
    // "0.1 caja". Es el mismo formateador del stock (R25): Kardex y ficha no
    // pueden contar la misma mercadería de dos maneras.
    val cantidadLegible = if (cantAbs > 0.0001) {
        FormatoCantidadInventario.formatear(cantAbs, p)
    } else {
        AyudasDetalleProducto.formatearCantidadExacta(cantAbs) + " " +
            mov.unidadVisual.ifBlank { p.empaque.ifBlank { "unid" } }
    }

    val cantFisicaAbs = abs(mov.cantidadTotal)
    val contenidoPorEmpaque = p.contenido.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
    val unidadContenido = p.contenidoUnidad.trim().ifBlank { p.unidadBase.ifBlank { "unid" } }
    val cantidadContenido = if (contenidoPorEmpaque > 0.0) {
        cantFisicaAbs * contenidoPorEmpaque
    } else {
        cantFisicaAbs
    }
    val unidadEquivalencia = if (contenidoPorEmpaque > 0.0) {
        unidadContenido
    } else {
        p.empaque.ifBlank { "unid" }
    }
    val cantFisicaStr = AyudasDetalleProducto.formatearCantidadExacta(cantidadContenido)
    val hayEquivalencia = cantFisicaAbs > 0.0 && abs(cantFisicaAbs - cantAbs) > 0.001 && !esAjustePrecio && !esCreacion && !esCorreccionVenc
    val textoEquiv = if (hayEquivalencia) {
        val signo = if (esEgreso) "−" else "+"
        "($signo$cantFisicaStr $unidadEquivalencia)"
    } else ""

    val (icono, colorTexto, colorFondo) = when {
        esCorreccionDevolucion -> Triple(Icons.AutoMirrored.Outlined.AssignmentReturn, EstiloApple.turquesa, EstiloApple.turquesa.copy(alpha = 0.12f))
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
        esCuarentena -> "−$cantidadLegible" to FDColors.TextPrimary
        esLiberacion -> "+$cantidadLegible" to FDColors.TextPrimary
        esAjustePrecio -> "Precio Actualizado" to FDColors.TextPrimary
        esCreacion -> "Alta Catálogo" to FDColors.TextPrimary
        esCorreccionVenc -> "Vencimiento Corregido" to FDColors.TextPrimary
        mov.cantidad == 0.0 -> "—" to FDColors.TextSecondary
        esEgreso -> "−$cantidadLegible" to FDColors.TextPrimary
        else -> "+$cantidadLegible" to FDColors.TextPrimary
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
 *
 * Si el movimiento es una devolución (o la merma que esa devolución generó) y
 * la persona puede corregir stock, el pie ofrece la corrección en un botón
 * ancho y aparte de los datos.
 */
@Composable
private fun DialogoAuditoriaMovimiento(
    mov: MovimientoInventario,
    producto: MoldeProductos,
    onCerrar: () -> Unit,
    correccionDisponible: Boolean = false,
    onPedirCorreccion: (() -> Unit)? = null
) {
    val meta = remember(mov, producto) { calcularMetaVisualMovimiento(mov, producto) }
    val esEntregaMuestra = mov.tipo.trim().uppercase() == "SALIDA_MUESTRA"
    val costoTxt = if (mov.costoTotal > 0.0) MonedaHelper.formatearSimple(mov.costoTotal) else "Sin registro de costo"
    val refNum = mov.referenciaNumero.ifBlank { mov.referenciaId.ifBlank { "—" } }

    DialogoDetalleApple(
        icono = meta.icono,
        colorIcono = meta.colorTexto,
        titulo = ProductDetailMapper.formatearTipoMovimiento(mov.tipo),
        subtitulo = ProductDetailMapper.formatRelativeDate(mov.fecha),
        onCerrar = onCerrar,
        accionSecundaria = if (correccionDisponible && onPedirCorreccion != null) {
            {
                BotonPastilla(
                    texto = "Corregir: el producto estaba apto",
                    onClick = {
                        onCerrar()
                        onPedirCorreccion()
                    },
                    destacado = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            null
        }
    ) {
        // Ticket breve y estructurado (R31): solo dato preciso, sin ID de
        // auditoría, sin bloque de contexto repetido y sin divisores por fila.
        Text(
            text = "Movimiento",
            style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp),
            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
        )
        DatoFilaApple("Impacto", meta.textoVariacion)
        if (mov.anulada) {
            DatoFilaApple("Estado", "Anulada por corrección")
        }
        if (mov.corregida) {
            DatoFilaApple("Estado", "Corregida a producto apto")
        }
        if (!meta.esAjusteSinStock) {
            if (esEntregaMuestra) {
                // La muestra no tiene costo real: se muestra su valor de
                // referencia y se aclara que no se cobra.
                DatoFilaApple(
                    "Valor referencial",
                    "${MonedaHelper.formatearSimple(mov.valorReferencialTotal)}  ·  no se cobra",
                    colorValor = FDColors.TextPrimary
                )
            } else {
                DatoFilaApple(
                    etiquetaMontoKardex(mov.tipo),
                    costoTxt,
                    colorValor = FDColors.TextPrimary
                )
            }
        }
        DatoFilaApple("Lote", mov.loteNumero.ifBlank { "Sin lote asignado" })
        DatoFilaApple("Ticket", refNum, colorValor = FDColors.TextSecondary)

        Text(
            text = "Registro",
            style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp),
            modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
        )
        DatoFilaApple("Responsable", AyudasDetalleProducto.nombreResponsableKardex(mov.usuarioNombre))
        if (esEntregaMuestra && mov.destino.isNotBlank()) {
            DatoFilaApple(
                "Destino",
                com.app.administradorfarmadon.inventario.compartido.logica.ReglasSalidaMuestra
                    .etiquetaDestino(mov.destino),
                colorValor = FDColors.TextSecondary
            )
        }
        if (mov.condicion.isNotBlank()) {
            DatoFilaApple("Condición", mov.condicion, colorValor = FDColors.TextPrimary)
        }
        if (mov.motivo.isNotBlank()) {
            DatoFilaApple("Motivo", mov.motivo, colorValor = FDColors.TextSecondary)
        }
    }
}

/**
 * Dice si un movimiento puede corregirse a "producto apto".
 *
 * Es la devolución de cliente (su entrada) o la merma que esa MISMA devolución
 * generó. Una merma manual no se corrige aquí: no tiene devolución detrás.
 *
 * @param mov Movimiento del Kardex.
 * @return true si la corrección de condición tiene sentido.
 */
private fun esMovimientoCorregible(mov: MovimientoInventario): Boolean {
    if (mov.corregida || mov.anulada) return false
    val t = mov.tipo.uppercase()
    if (t.startsWith("ANULACION_MERMA")) return false
    val esEntradaDevolucion = t.startsWith("ENTRADA_DEVOLUCION")
    val esMermaDeDevolucion = t.contains("MERMA") && mov.referenciaId.startsWith("dev_")
    return esEntradaDevolucion || esMermaDeDevolucion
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
                    CargaApple(
                        color = EstiloApple.acento,
                        strokeWidth = 2.dp,
                        size = 16.dp
                    )
                    Text(
                        text = "Cargando movimientos anteriores…",
                        style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                        color = EstiloApple.textoSecundario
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
