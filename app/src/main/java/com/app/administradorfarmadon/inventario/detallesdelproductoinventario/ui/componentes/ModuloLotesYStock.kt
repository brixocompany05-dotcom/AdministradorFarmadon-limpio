package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.ArrowUpRight
import compose.icons.feathericons.ChevronRight
import compose.icons.feathericons.Clock
import compose.icons.feathericons.CreditCard
import compose.icons.feathericons.Edit3
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.FileText
import compose.icons.feathericons.MessageSquare
import compose.icons.feathericons.Package
import compose.icons.feathericons.Plus
import compose.icons.feathericons.Sliders
import compose.icons.feathericons.Truck
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnalisisGeminiLote
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnalizadorGeminiLotes
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.MotorDiagnosticoLotes
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.TipoEstadoFarmadon
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.VendibilidadLote
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.MINIMO_ITEMS_PARA_MOSTRAR_BUSCADOR
import com.app.administradorfarmadon.inventario.compartido.ui.apple.recuerdoFlingAppleSuave
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PreviewRetiroLote
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AyudasDetalleProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.OperacionesEnCurso
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailMapper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.SaludVencimientoLote
import java.util.Locale

/**
 * Módulo de Existencias y Lotes — Apple Inspector Style (Enterprise SaaS).
 *
 * Arquitectura modular en 3 capas (Regla R4, R5, R23) con UDF estricto y SSOT (Regla R25):
 * - Panel Izquierdo: Tabla de existencias en tiempo real con búsqueda instantánea y filtros por salud.
 * - Panel Derecho: Inspector Hero con alternancia fluida entre Ficha Técnica, Historial Exclusivo y Gestión Sanitaria.
 *
 * @param p Fachada canónica de datos del producto [MoldeProductos].
 * @param totalStock Existencia física total consolidada del producto.
 * @param stockMinimo Umbral de alerta de reposición.
 * @param valorTotalInventario Inversión total monetizada en stock.
 * @param nearestExpiryLote Lote más próximo a caducar.
 * @param diasVencimiento Días restantes para el vencimiento más cercano.
 * @param isPrivileged Indica si el usuario cuenta con permisos administrativos/encargado.
 * @param onVerKardexDelLote Callback para filtrar el kardex general por número de lote.
 * @param onRegistrarEntrada Callback para abrir el diálogo de ingreso manual de stock.
 * @param onRegistrarSalida Callback para abrir el diálogo de egreso / baja de stock.
 * @param onAjustarStock Callback para cuadrar el conteo físico del lote que se
 *   está mirando (o del lote en uso) contra el sistema.
 * @param onVerLote Callback para inspeccionar un lote específico.
 * @param onDefinirPrioridad Callback para establecer o remover la prioridad manual de caja.
 * @param onCambiarBloqueo Callback para retener o liberar unidades en cuarentena sanitaria.
 * @param onAnularIngreso Callback para revertir una entrada errónea de lote sin ventas.
 * @param onCorregirVencimiento Callback para corregir la fecha física de expiración del lote.
 */
@Composable
fun ModuloLotesYStock(
    p: MoldeProductos,
    lotesCargando: Boolean = false,
    movements: List<com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario> = emptyList(),
    reclamosPendientes: Int = 0,
    onAbrirReclamos: () -> Unit = {},
    totalStock: Double,
    stockMinimo: Double,
    valorTotalInventario: Double,
    nearestExpiryLote: LoteProducto?,
    diasVencimiento: Int?,
    isPrivileged: Boolean,
    operacionesEnCurso: OperacionesEnCurso = OperacionesEnCurso(),
    onVerKardexDelLote: (loteNumero: String) -> Unit = {},
    onRegistrarEntrada: () -> Unit,
    onRegistrarSalida: (LoteProducto?) -> Unit,
    onAjustarStock: (LoteProducto?) -> Unit = {},
    onVerLote: (LoteProducto) -> Unit = {},
    onDefinirPrioridad: (String?, (Result<Unit>) -> Unit) -> Unit = { _, _ -> },
    onCambiarBloqueo: (LoteProducto, Boolean, Double, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _, _ -> },
    onAnularIngreso: (LoteProducto, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _ -> },
    onCorregirVencimiento: (LoteProducto, String, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onCorregirCosto: (LoteProducto, Double, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onCorregirProveedor: (LoteProducto, String, String, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _, _ -> },
    onGuardarObservaciones: (LoteProducto, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _ -> },
    proveedoresDisponibles: List<com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor> = emptyList(),
    cargandoProveedores: Boolean = false,
    onNecesitaProveedores: () -> Unit = {},
    onEntregarMuestra: (LoteProducto, Double, String, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _, _ -> },
    onDevolverProveedor: (LoteProducto, Double, String, String, String, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _, _, _, _ -> },
    onDarDeBaja: (LoteProducto, Double, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onPrevisualizarRetiroLote: (LoteProducto) -> Unit = {},
    onMarcarRetiroLote: (LoteProducto, String, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onLiberarRetiroLote: (LoteProducto, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _ -> },
    previewRetiroLote: PreviewRetiroLote? = null,
    cargandoPreviewRetiro: Boolean = false,
    errorPreviewRetiro: String? = null,
    procesandoRetiroLote: Boolean = false,
    errorRetiroLote: String? = null,
    mostrarAlcanceMultisede: Boolean = false,
    loteInicialParaAbrir: String? = null,
    onLoteInicialConsumido: () -> Unit = {},
    contenidoAjuste: (@Composable (LoteProducto, () -> Unit) -> Unit)? = null,
    contenidoSalida: (@Composable (LoteProducto, () -> Unit) -> Unit)? = null
) {
    // Ajustar mueve stock sin factura: solo quien opera inventario ve la acción.
    // (La acción vive en el inspector de cada lote.)

    // 1. SSOT: una sola ordenación resuelve el lote que sale primero y la
    // tabla. El lote en consumo queda en la primera posición, así que se
    // deriva de la misma lista y no se filtran/ordenan los lotes dos veces
    // cuando el producto acumula muchos.
    val ordenados = remember(p.lotes, p.lotePrioritarioId, p.fefoAutomatico, p.precioCompra) {
        ProductDetailMapper.ordenarLotesParaConsumo(
            lotes = p.lotes.values,
            prioridadId = p.lotePrioritarioId,
            fefoAutomatico = p.fefoAutomatico,
            precioCompraReferencia = p.precioCompra
        )
    }

    // Si ningún lote es vendible (muestra, sin costo, agotado), no hay lote
    // activo: la tabla lo dice con su motivo y no inventa una salida.
    val loteEnUso = remember(ordenados, p.precioCompra) {
        ordenados.firstOrNull { VendibilidadLote.esVendible(it, p.precioCompra) }
    }

    val tieneStockActivo = remember(p.lotes) {
        p.lotes.values.any { it.cantidad > 0.001 || it.cantidadBloqueada > 0.001 }
    }

    // 3. Estado local de búsqueda y filtrado.
    // La clave es el PRODUCTO, no el mapa de lotes: cuando otra terminal vende o
    // ingresa stock, la escucha en vivo no debe borrar la búsqueda, el filtro ni
    // la selección que la persona está usando en ese momento (R22).
    var busquedaLote by remember(p.indice) { mutableStateOf("") }
    var filtroEstadoLote by remember(p.indice) {
        mutableStateOf(if (!tieneStockActivo && p.lotes.isNotEmpty()) FiltroEstadoLote.AGOTADOS else FiltroEstadoLote.TODOS)
    }

    val diasVentana = remember(p.diasAlertaVencimiento) {
        ProductDetailMapper.diasAlertaVencimientoEfectivo(p)
    }

    val conteosLotes = remember(ordenados, diasVentana) {
        var vig = 0
        var porV = 0
        var venc = 0
        var cuar = 0
        var agot = 0
        var todosActivos = 0

        ordenados.forEach { lote ->
            val salud = ProductDetailMapper.clasificarVencimientoLote(lote.vencimiento, diasVentana)
            val tieneStock = lote.cantidad > 0.001
            val tieneBloqueo = lote.cantidadBloqueada > 0.001

            if (tieneStock || tieneBloqueo) {
                todosActivos++
            }
            val estaVencido = salud == SaludVencimientoLote.VENCIDO
            if (tieneBloqueo && !estaVencido) {
                cuar++
            }
            if (estaVencido && (tieneStock || tieneBloqueo)) {
                venc++
            }
            if (tieneStock && !tieneBloqueo) {
                when (salud) {
                    SaludVencimientoLote.VENCIDO -> Unit
                    SaludVencimientoLote.POR_VENCER -> porV++
                    SaludVencimientoLote.VIGENTE -> vig++
                    // Sin fecha legible no es "vigente": se queda visible en
                    // Todos con su insignia "Sin fecha" para corregirla.
                    SaludVencimientoLote.SIN_FECHA -> Unit
                }
            } else if (!tieneStock && !tieneBloqueo) {
                agot++
            }
        }
        if (todosActivos == 0 && agot > 0) {
            todosActivos = agot
        }
        ConteosSaludLotes(
            todos = todosActivos,
            vigentes = vig,
            porVencer = porV,
            vencidos = venc,
            cuarentena = cuar,
            agotados = agot
        )
    }

    val mostrarBuscadorLotes =
        ordenados.size >= MINIMO_ITEMS_PARA_MOSTRAR_BUSCADOR || busquedaLote.isNotBlank()
    val mostrarControlesLotes = ordenados.size >= 4 || busquedaLote.isNotBlank()
    val lotesFiltrados = remember(ordenados, busquedaLote, filtroEstadoLote, tieneStockActivo, mostrarControlesLotes, diasVentana) {
        if (!mostrarControlesLotes) return@remember ordenados.filter { lote ->
            lote.cantidad > 0.001 || lote.cantidadBloqueada > 0.001 || !tieneStockActivo
        }
        val q = busquedaLote.trim().lowercase()
        ordenados.filter { lote ->
            val salud = ProductDetailMapper.clasificarVencimientoLote(lote.vencimiento, diasVentana)
            val estaVencido = salud == SaludVencimientoLote.VENCIDO
            val estaPorVencer = salud == SaludVencimientoLote.POR_VENCER
            val tieneBloqueo = lote.cantidadBloqueada > 0.001
            val tieneStock = lote.cantidad > 0.001
            val esVigente = tieneStock && !tieneBloqueo && salud == SaludVencimientoLote.VIGENTE
            val estaAgotado = !tieneStock && !tieneBloqueo

            val coincideFiltro = when (filtroEstadoLote) {
                FiltroEstadoLote.TODOS -> tieneStock || tieneBloqueo || !tieneStockActivo
                FiltroEstadoLote.VIGENTES -> esVigente
                FiltroEstadoLote.POR_VENCER -> tieneStock && !tieneBloqueo && estaPorVencer
                FiltroEstadoLote.VENCIDOS -> (tieneStock || tieneBloqueo) && estaVencido
                FiltroEstadoLote.CUARENTENA -> tieneBloqueo && !estaVencido
                FiltroEstadoLote.AGOTADOS -> estaAgotado
            }

            val coincideBusqueda = if (q.isBlank()) true else {
                lote.numero.lowercase().contains(q) ||
                lote.vencimiento.lowercase().contains(q)
            }

            coincideFiltro && coincideBusqueda
        }
    }

    // 4. Lote bajo gestión en diálogo Apple
    var loteParaGestionarNumero by remember(p.indice) { mutableStateOf<String?>(null) }
    // 4.1. Operación abierta DENTRO del inspector (ajustar o sacar stock).
    // Vive aquí para que el fondo no cierre el panel mientras hay trabajo escrito.
    var vistaInspector by remember(p.indice) { mutableStateOf(VistaInspectorLote.DETALLE) }
    LaunchedEffect(loteParaGestionarNumero) {
        vistaInspector = VistaInspectorLote.DETALLE
    }
    LaunchedEffect(loteParaGestionarNumero, p.lotes) {
        val numero = loteParaGestionarNumero ?: return@LaunchedEffect
        if (p.lotes.values.none { it.numero.equals(numero, ignoreCase = true) }) {
            loteParaGestionarNumero = null
        }
    }
    // Llegada desde Analítica: abre el inspector del lote tocado y consume el
    // aviso para que un segundo toque vuelva a funcionar (R33).
    LaunchedEffect(loteInicialParaAbrir, p.lotes) {
        val numero = loteInicialParaAbrir ?: return@LaunchedEffect
        val lote = p.lotes.values.firstOrNull { it.numero.equals(numero, ignoreCase = true) }
        if (lote != null) {
            loteParaGestionarNumero = lote.numero
        }
        onLoteInicialConsumido()
    }
    val loteParaGestionar = remember(p.lotes, loteParaGestionarNumero) {
        if (loteParaGestionarNumero != null) {
            p.lotes.values.firstOrNull { it.numero == loteParaGestionarNumero }
        } else null
    }
    // La tabla conserva su posición, pero cuando cambia el lote que sale
    // primero se desplaza al inicio para mostrar la rotación sin que la
    // persona tenga que buscarla (R33).
    val listStateLotes = rememberLazyListState()
    LaunchedEffect(p.lotePrioritarioId, p.fefoAutomatico) {
        if (listStateLotes.firstVisibleItemIndex > 0) {
            listStateLotes.animateScrollToItem(0)
        }
    }
    // Un solo cambio de prioridad a la vez: el botón se bloquea, la fila no
    // cambia de lote y el error se muestra en el inspector que lo pidió.
    var prioridadEnCurso by remember { mutableStateOf(false) }
    val definirPrioridad: (String?, (Result<Unit>) -> Unit) -> Unit = { id, terminar ->
        if (!prioridadEnCurso) {
            prioridadEnCurso = true
            onDefinirPrioridad(id) { resultado ->
                prioridadEnCurso = false
                terminar(resultado)
            }
        }
    }



    if (p.lotes.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                border = BorderStroke(0.5.dp, FDColors.Border),
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val hayReclamosPendientes = reclamosPendientes > 0
                    val tuvoMovimientos = movements.isNotEmpty()
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .background(
                                if (hayReclamosPendientes) EstiloApple.ambar.copy(alpha = 0.14f)
                                else EstiloApple.fondoPista,
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (hayReclamosPendientes) FeatherIcons.Clock else FeatherIcons.Package,
                            contentDescription = null,
                            tint = if (hayReclamosPendientes) EstiloApple.ambar else EstiloApple.grisIcono,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (hayReclamosPendientes) "Sin unidades en estantería" else "Sin existencias",
                            style = EstiloApple.tituloSeccion,
                            color = FDColors.TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = when {
                                hayReclamosPendientes -> if (reclamosPendientes == 1) {
                                    "Tienes 1 reclamo pendiente esperando respuesta del proveedor."
                                } else {
                                    "Tienes $reclamosPendientes reclamos pendientes esperando respuesta del proveedor."
                                }
                                tuvoMovimientos -> "Las unidades de este producto ya salieron de estantería."
                                else -> "Este producto aún no tiene unidades ingresadas en estantería."
                            },
                            style = EstiloApple.cuerpo.copy(color = FDColors.TextSecondary),
                            textAlign = TextAlign.Center
                        )
                    }

                    if (hayReclamosPendientes) {
                        BotonPastilla(
                            texto = if (reclamosPendientes == 1) "Resolver reclamo" else "Resolver reclamos ($reclamosPendientes)",
                            onClick = onAbrirReclamos,
                            icono = FeatherIcons.CheckCircle,
                            principal = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .bounceClick()
                        )
                        if (isPrivileged) {
                            BotonPastilla(
                                texto = "Ingresar stock",
                                onClick = onRegistrarEntrada,
                                icono = FeatherIcons.Plus,
                                principal = false,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bounceClick()
                            )
                        }
                    } else {
                        if (isPrivileged) {
                            BotonPastilla(
                                texto = if (tuvoMovimientos) "Ingresar stock" else "Ingresar stock inicial",
                                onClick = onRegistrarEntrada,
                                icono = FeatherIcons.Plus,
                                principal = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bounceClick()
                            )
                        }
                    }
                }
            }
        }
    } else {
        // Cálculos SSOT de venta y lote foco
        val precioUnitario = remember(p) {
            if (p.precioVenta > 0) p.precioVenta
            else p.presentaciones.firstOrNull()?.precioventa ?: 0.0
        }
        val loteFoco = loteEnUso ?: nearestExpiryLote ?: ordenados.firstOrNull()
        val necesitaReposicion = totalStock <= 0.001 || (stockMinimo > 0.0 && totalStock <= stockMinimo + 0.001)
        val colorStockTotal = when {
            totalStock <= 0.001 -> EstiloApple.rojo
            stockMinimo > 0.0 && totalStock <= stockMinimo + 0.001 -> EstiloApple.ambar
            else -> EstiloApple.verde
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val esTabletAncho = maxWidth >= 820.dp
            val diagnosticoLote = remember(p, movements, loteEnUso) {
                MotorDiagnosticoLotes.evaluar(p, movements, loteEnUso)
            }
            var analisisGeminiLote by remember(p.indice, diagnosticoLote) {
                mutableStateOf(
                    diagnosticoLote?.let { AnalizadorGeminiLotes.obtenerDeCache(p, it) }
                )
            }
            var analizandoGeminiLote by remember(p.indice, diagnosticoLote) { mutableStateOf(false) }

            LaunchedEffect(p.indice, diagnosticoLote) {
                if (diagnosticoLote == null) {
                    analisisGeminiLote = null
                    analizandoGeminiLote = false
                    return@LaunchedEffect
                }
                val cached = AnalizadorGeminiLotes.obtenerDeCache(p, diagnosticoLote)
                if (cached != null) {
                    analisisGeminiLote = cached
                    analizandoGeminiLote = false
                    return@LaunchedEffect
                }
                analizandoGeminiLote = true
                val pidObjetivo = p.indice
                val res = AnalizadorGeminiLotes.analizar(p, diagnosticoLote)
                if (p.indice == pidObjetivo) {
                    if (res != null) analisisGeminiLote = res
                    analizandoGeminiLote = false
                }
            }

            val panelListaLotes: @Composable (Modifier) -> Unit = { modPanel ->
                Surface(
                    modifier = modPanel,
                    shape = RoundedCornerShape(26.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    shadowElevation = 1.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Lotes activos",
                                style = EstiloApple.tituloSeccion.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = EstiloApple.textoTitulo
                            )
                            Text(
                                text = if (p.fefoAutomatico) "Orden FEFO" else "Prioridad manual",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = EstiloApple.textoMuted
                            )
                        }

                        // Resumen compacto de stock total del producto sin tarjeta extra
                        Surface(
                            color = EstiloApple.fondoPista.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(colorStockTotal)
                                    )
                                    Text(
                                        text = "Total: ${FormatoCantidadInventario.formatear(totalStock, p)}",
                                        style = EstiloApple.cuerpoPequeno.copy(
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = EstiloApple.textoTitulo
                                    )
                                    Text(
                                        text = if (stockMinimo > 0.0) {
                                            "· Mín. ${FormatoCantidadInventario.formatear(stockMinimo, p)}"
                                        } else {
                                            "· Sin mínimo"
                                        },
                                        style = EstiloApple.auxiliar.copy(
                                            fontSize = 11.5.sp,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = EstiloApple.textoSecundario
                                    )
                                }
                                if (necesitaReposicion && isPrivileged) {
                                    Text(
                                        text = "Reponer",
                                        style = EstiloApple.auxiliar.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = EstiloApple.acento,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onRegistrarEntrada() }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        if (reclamosPendientes > 0) {
                            Surface(
                                color = EstiloApple.fondoTarjeta,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .bounceClick()
                                    .clickable { onAbrirReclamos() }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(EstiloApple.ambar)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (reclamosPendientes == 1) {
                                                "1 reclamo pendiente al proveedor"
                                            } else {
                                                "$reclamosPendientes reclamos pendientes al proveedor"
                                            },
                                            style = EstiloApple.cuerpoPequeno.copy(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = FDColors.TextPrimary
                                        )
                                        Text(
                                            text = "Toca para cerrar con nota, reposición o reembolso",
                                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                            color = FDColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = FeatherIcons.ChevronRight,
                                        contentDescription = null,
                                        tint = FDColors.TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        if (!tieneStockActivo) {
                            Surface(
                                color = EstiloApple.ambar.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(0.5.dp, EstiloApple.ambar.copy(alpha = 0.28f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Existencias activas agotadas · mostrando historial de lotes",
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                    color = EstiloApple.ambar,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        if (mostrarControlesLotes) {
                            BarraAccionesLotes(
                                busqueda = busquedaLote,
                                onBusquedaChange = { busquedaLote = it },
                                mostrarBuscador = mostrarBuscadorLotes,
                                onRegistrarEntrada = onRegistrarEntrada
                            )
                            BarraFiltrosLotes(
                                filtroSeleccionado = filtroEstadoLote,
                                onFiltroChange = { filtroEstadoLote = it },
                                conteos = conteosLotes,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)

                        val hayFiltroActivo = mostrarControlesLotes &&
                            (busquedaLote.isNotBlank() || filtroEstadoLote != FiltroEstadoLote.TODOS)

                        if (lotesFiltrados.isEmpty()) {
                            if (hayFiltroActivo) {
                                VacioFiltradoLotes(
                                    busqueda = busquedaLote,
                                    filtro = filtroEstadoLote,
                                    onLimpiar = {
                                        busquedaLote = ""
                                        filtroEstadoLote = FiltroEstadoLote.TODOS
                                    }
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = esTabletAncho)
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No hay lotes con existencias activas.",
                                        style = EstiloApple.auxiliar,
                                        color = EstiloApple.textoMuted,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listStateLotes,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (esTabletAncho) Modifier.weight(1f) else Modifier.heightIn(max = 360.dp)),
                                flingBehavior = recuerdoFlingAppleSuave()
                            ) {
                                itemsIndexed(
                                    items = lotesFiltrados,
                                    key = { _, lote -> "lote|${lote.loteId.ifBlank { lote.numero }}" },
                                    contentType = { _, _ -> "lote" }
                                ) { indice, lote ->
                                    val isAct = lote == loteEnUso
                                    val dias = ProductDetailMapper.diasHastaVencer(lote.vencimiento)
                                    val esPri = ProductDetailMapper.esLotePrioritario(lote, p.lotePrioritarioId)
                                    val esVendibleLote = VendibilidadLote.esVendible(lote, p.precioCompra)
                                    val isSeleccionado = loteParaGestionarNumero != null &&
                                        lote.numero.equals(loteParaGestionarNumero, ignoreCase = true)

                                    FilaLoteBentoApple(
                                        lote = lote,
                                        producto = p,
                                        dias = dias,
                                        esLoteEnUso = isAct,
                                        esPrioritario = esPri,
                                        esVendible = esVendibleLote,
                                        esSeleccionado = isSeleccionado,
                                        onSeleccionar = {
                                            if (vistaInspector == VistaInspectorLote.DETALLE && !prioridadEnCurso) {
                                                loteParaGestionarNumero = lote.numero
                                            }
                                        }
                                    )
                                    if (indice < lotesFiltrados.lastIndex) {
                                        HorizontalDivider(
                                            color = EstiloApple.bordeTarjeta,
                                            thickness = 0.5.dp,
                                            modifier = Modifier.padding(start = 50.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (isPrivileged) {
                            HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onRegistrarEntrada() }
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(EstiloApple.acento.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = FeatherIcons.Plus,
                                        contentDescription = null,
                                        tint = EstiloApple.acento,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Text(
                                    text = "Ingresar nuevo lote",
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = EstiloApple.acento
                                )
                            }
                        }
                    }
                }
            }

            if (esTabletAncho) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (diagnosticoLote != null) {
                        AgenteLotesCondicionalApple(
                            diagnostico = diagnosticoLote,
                            analisisGemini = analisisGeminiLote,
                            analizando = analizandoGeminiLote,
                            onLiberarLote = { cb ->
                                onCambiarBloqueo(
                                    diagnosticoLote.loteObjetivo,
                                    false,
                                    diagnosticoLote.loteObjetivo.cantidadBloqueada,
                                    "Liberación tras revisión",
                                    cb
                                )
                            },
                            onDarDeBaja = { cb ->
                                val cantBaja = diagnosticoLote.unidadesAfectadas
                                    .coerceAtLeast(diagnosticoLote.loteObjetivo.cantidadBloqueada)
                                    .coerceAtLeast(diagnosticoLote.loteObjetivo.cantidad)
                                onDarDeBaja(
                                    diagnosticoLote.loteObjetivo,
                                    cantBaja,
                                    "Baja directa desde asistente",
                                    cb
                                )
                            },
                            onPriorizarLote = { cb ->
                                val idPrioridad = diagnosticoLote.loteObjetivo.loteId
                                    .ifBlank { diagnosticoLote.loteObjetivo.numero }
                                definirPrioridad(idPrioridad, cb)
                            },
                            onAbrirDetalle = {
                                if (vistaInspector == VistaInspectorLote.DETALLE && !prioridadEnCurso) {
                                    loteParaGestionarNumero = diagnosticoLote.loteObjetivo.numero
                                }
                            }
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        panelListaLotes(
                            Modifier
                                .weight(0.9f)
                                .fillMaxHeight()
                        )
                        TarjetaLoteActualBento(
                            producto = p,
                            lote = loteFoco,
                            esLoteEnUso = loteFoco != null && loteFoco == loteEnUso,
                            totalStock = totalStock,
                            stockMinimo = stockMinimo,
                            precioUnitario = precioUnitario,
                            esTabletAncho = true,
                            onConfigurarLote = { lote ->
                                if (vistaInspector == VistaInspectorLote.DETALLE && !prioridadEnCurso) {
                                    loteParaGestionarNumero = lote.numero
                                }
                            },
                            modifier = Modifier
                                .weight(1.1f)
                                .fillMaxHeight()
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (diagnosticoLote != null) {
                        AgenteLotesCondicionalApple(
                            diagnostico = diagnosticoLote,
                            analisisGemini = analisisGeminiLote,
                            analizando = analizandoGeminiLote,
                            onLiberarLote = { cb ->
                                onCambiarBloqueo(
                                    diagnosticoLote.loteObjetivo,
                                    false,
                                    diagnosticoLote.loteObjetivo.cantidadBloqueada,
                                    "Liberación tras revisión",
                                    cb
                                )
                            },
                            onDarDeBaja = { cb ->
                                val cantBaja = diagnosticoLote.unidadesAfectadas
                                    .coerceAtLeast(diagnosticoLote.loteObjetivo.cantidadBloqueada)
                                    .coerceAtLeast(diagnosticoLote.loteObjetivo.cantidad)
                                onDarDeBaja(
                                    diagnosticoLote.loteObjetivo,
                                    cantBaja,
                                    "Baja directa desde asistente",
                                    cb
                                )
                            },
                            onPriorizarLote = { cb ->
                                val idPrioridad = diagnosticoLote.loteObjetivo.loteId
                                    .ifBlank { diagnosticoLote.loteObjetivo.numero }
                                definirPrioridad(idPrioridad, cb)
                            },
                            onAbrirDetalle = {
                                if (vistaInspector == VistaInspectorLote.DETALLE && !prioridadEnCurso) {
                                    loteParaGestionarNumero = diagnosticoLote.loteObjetivo.numero
                                }
                            }
                        )
                    }
                    panelListaLotes(Modifier.fillMaxWidth())
                    TarjetaLoteActualBento(
                        producto = p,
                        lote = loteFoco,
                        esLoteEnUso = loteFoco != null && loteFoco == loteEnUso,
                        totalStock = totalStock,
                        stockMinimo = stockMinimo,
                        precioUnitario = precioUnitario,
                        esTabletAncho = false,
                        onConfigurarLote = { lote ->
                            if (vistaInspector == VistaInspectorLote.DETALLE && !prioridadEnCurso) {
                                loteParaGestionarNumero = lote.numero
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

        // Inspector lateral deslizable Apple Pro (Slide-Over)
        AnimatedVisibility(
            visible = loteParaGestionar != null,
            enter = slideInHorizontally(
                initialOffsetX = { fullWidth -> fullWidth },
                animationSpec = tween(260, easing = FastOutSlowInEasing)
            ),
            exit = slideOutHorizontally(
                targetOffsetX = { fullWidth -> fullWidth },
                animationSpec = tween(200, easing = FastOutSlowInEasing)
            ),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            AnimatedContent(
                targetState = loteParaGestionar?.claveIdentidad,
                transitionSpec = {
                    fadeIn(animationSpec = tween(160)) togetherWith
                        fadeOut(animationSpec = tween(100))
                },
                label = "CambioLoteInspector"
            ) { claveLote ->
                val loteActual = p.lotes.values.firstOrNull {
                    it.claveIdentidad == claveLote
                }
                if (loteActual != null) {
                    LaunchedEffect(loteActual.claveIdentidad) {
                        onVerLote(loteActual)
                    }
                    InspectorGestionLote(
                        lote = loteActual,
                        p = p,
                        movements = movements,
                        loteEnUso = loteEnUso,
                        isPrivileged = isPrivileged,
                        operacionesEnCurso = operacionesEnCurso,
                        onDefinirPrioridad = definirPrioridad,
                        prioridadEnCurso = prioridadEnCurso,
                        onCambiarBloqueo = onCambiarBloqueo,
                        onAnularIngreso = onAnularIngreso,
                        onCorregirVencimiento = onCorregirVencimiento,
                        onCorregirCosto = onCorregirCosto,
                        onCorregirProveedor = onCorregirProveedor,
                        onGuardarObservaciones = onGuardarObservaciones,
                        proveedoresDisponibles = proveedoresDisponibles,
                        cargandoProveedores = cargandoProveedores,
                        onNecesitaProveedores = onNecesitaProveedores,
                        onEntregarMuestra = onEntregarMuestra,
                        onDevolverProveedor = onDevolverProveedor,
                        onDarDeBaja = onDarDeBaja,
                        onPrevisualizarRetiroLote = onPrevisualizarRetiroLote,
                        onMarcarRetiroLote = onMarcarRetiroLote,
                        onLiberarRetiroLote = onLiberarRetiroLote,
                        previewRetiroLote = previewRetiroLote,
                        cargandoPreviewRetiro = cargandoPreviewRetiro,
                        errorPreviewRetiro = errorPreviewRetiro,
                        procesandoRetiroLote = procesandoRetiroLote,
                        errorRetiroLote = errorRetiroLote,
                        mostrarAlcanceMultisede = mostrarAlcanceMultisede,
                        onVerKardexDelLote = onVerKardexDelLote,
                        onAjustarStock = { lote -> onAjustarStock(lote) },
                        onRegistrarSalida = onRegistrarSalida,
                        vista = vistaInspector,
                        onVistaChange = { vistaInspector = it },
                        contenidoAjuste = contenidoAjuste,
                        contenidoSalida = contenidoSalida,
                        onCerrar = { loteParaGestionarNumero = null },
                        modifier = Modifier
                            .fillMaxHeight()
                            .clickable(enabled = false) {}
                    )
                }
            }
        }
        }
    }
}

/**
 * Tarjeta derecha de Lote Actual: muestra el lote en uso (o próximo en lista)
 * con su stock, vencimiento, costo/venta, trazabilidad y acciones directas.
 */
@Composable
private fun TarjetaLoteActualBento(
    producto: MoldeProductos,
    lote: LoteProducto?,
    esLoteEnUso: Boolean,
    totalStock: Double,
    stockMinimo: Double,
    precioUnitario: Double,
    esTabletAncho: Boolean,
    onConfigurarLote: (LoteProducto) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 1.dp,
        modifier = modifier
    ) {
        if (lote == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Selecciona o ingresa un lote para ver su información.",
                    style = EstiloApple.auxiliar,
                    color = EstiloApple.textoMuted,
                    textAlign = TextAlign.Center
                )
            }
            return@Surface
        }

        AnimatedContent(
            targetState = lote.claveIdentidad,
            transitionSpec = {
                (fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                    scaleIn(initialScale = 0.98f, animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy))) togetherWith
                    (fadeOut(tween(120)) + scaleOut(targetScale = 0.98f, animationSpec = tween(120)))
            },
            label = "TransicionLoteActual"
        ) { _ ->

        val diasRestantes = remember(lote.vencimiento) {
            lote.vencimiento.takeIf { it.isNotBlank() }?.let { ProductDetailMapper.diasHastaVencer(it) }
        }
        val esPrioritario = remember(lote, producto.lotePrioritarioId) {
            ProductDetailMapper.esLotePrioritario(lote, producto.lotePrioritarioId)
        }
        val esVendible = remember(lote, producto.precioCompra) {
            VendibilidadLote.esVendible(lote, producto.precioCompra)
        }
        val costoUnitario = remember(lote, producto.precioCompra) {
            lote.costoCompraUnitario.takeIf { it > 0.001 }
                ?: lote.costoUltimoIngresoUnitario.takeIf { it > 0.001 }
                ?: producto.precioCompra.takeIf { it > 0.001 }
                ?: 0.0
        }
        val hayCosto = costoUnitario > 0.001
        val hayPrecio = precioUnitario > 0.001
        val margenUnitario = if (hayCosto && hayPrecio && precioUnitario > 0.001) {
            ((precioUnitario - costoUnitario) / precioUnitario) * 100.0
        } else null

        val diasVentana = remember(producto.diasAlertaVencimiento) {
            ProductDetailMapper.diasAlertaVencimientoEfectivo(producto)
        }
        val saludVencimiento = remember(lote.vencimiento, diasVentana) {
            ProductDetailMapper.clasificarVencimientoLote(lote.vencimiento, diasVentana)
        }
        val colorEstado = when {
            lote.retiroLoteActivo -> EstiloApple.rojo
            lote.cantidadBloqueada > 0.001 -> EstiloApple.ambar
            saludVencimiento == SaludVencimientoLote.VENCIDO -> EstiloApple.rojo
            saludVencimiento == SaludVencimientoLote.POR_VENCER -> EstiloApple.ambar
            !esVendible && lote.cantidad > 0.001 -> EstiloApple.ambar
            lote.cantidad <= 0.001 -> EstiloApple.textoMuted
            else -> EstiloApple.verde
        }
        val etiquetaEstado = when {
            lote.retiroLoteActivo -> "Retiro activo"
            lote.cantidadBloqueada > 0.001 && lote.cantidad <= 0.001 -> "En cuarentena"
            saludVencimiento == SaludVencimientoLote.VENCIDO -> "Vencido"
            saludVencimiento == SaludVencimientoLote.POR_VENCER -> "Por vencer"
            !esVendible && lote.cantidad > 0.001 -> "Sin costo · no se vende"
            lote.cantidad <= 0.001 -> "Agotado"
            else -> "Vigente"
        }

        val progresoStock = when {
            lote.cantidad <= 0.001 -> 0f
            totalStock > 0.001 -> (lote.cantidad / totalStock).toFloat().coerceIn(0.12f, 1f)
            stockMinimo > 0.0 -> (lote.cantidad / (stockMinimo * 2.0)).toFloat().coerceIn(0.12f, 1f)
            else -> 0.72f
        }
        val colorAnilloVence = when (saludVencimiento) {
            SaludVencimientoLote.SIN_FECHA -> EstiloApple.textoMuted
            SaludVencimientoLote.VENCIDO -> EstiloApple.rojo
            SaludVencimientoLote.POR_VENCER -> EstiloApple.ambar
            SaludVencimientoLote.VIGENTE -> EstiloApple.verde
        }
        val fraccionVence = when {
            diasRestantes == null -> 0f
            diasRestantes <= 0 -> 1f
            else -> (1f - (diasRestantes / 365f)).coerceIn(0.12f, 0.92f)
        }
        val textoDiasVence = when {
            diasRestantes == null -> "—"
            diasRestantes < 0 -> "Venc."
            else -> "${diasRestantes}d"
        }

        val documentoIngreso = remember(lote) {
            listOf(lote.tipoDocumento, lote.nroFactura)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
                .ifBlank {
                    lote.origen.takeIf { it.isNotBlank() }?.replace('_', ' ')
                        ?: lote.fecha.takeIf { it.isNotBlank() }
                        ?: "Ingreso directo"
                }
        }
        val reglaSalida = when {
            esPrioritario -> "Prioritario manual (sale primero)"
            producto.fefoAutomatico -> "FEFO automático (vence primero)"
            else -> "Orden manual"
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (esTabletAncho) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Cabecera del lote actual
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (esLoteEnUso) "LOTE ACTUAL EN USO" else "PRÓXIMO LOTE EN LISTA",
                        style = EstiloApple.tituloColumna.copy(fontSize = 10.5.sp),
                        color = EstiloApple.textoMuted
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = lote.numero.ifBlank { "Sin código" },
                            style = EstiloApple.tituloSeccion.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = EstiloApple.textoTitulo,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (esPrioritario) {
                            Surface(
                                color = EstiloApple.acento.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "Prioritario",
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = EstiloApple.acento,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
                Surface(
                    color = colorEstado.copy(alpha = 0.12f),
                    shape = CircleShape
                ) {
                    Text(
                        text = etiquetaEstado,
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = colorEstado,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            // 2. Métricas visuales del lote (Stock | Vencimiento | Costo y venta)
            Surface(
                color = EstiloApple.fondoPista.copy(alpha = 0.50f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    // Stock del lote
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "STOCK LOTE",
                            style = EstiloApple.tituloColumna.copy(fontSize = 10.sp),
                            color = EstiloApple.textoMuted
                        )
                        Text(
                            text = FormatoCantidadInventario.formatear(lote.cantidad, producto),
                            style = EstiloApple.cifra.copy(
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = EstiloApple.textoTitulo,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                        ) {
                            if (progresoStock > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progresoStock)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(colorEstado)
                                )
                            }
                        }
                        Text(
                            text = "Total producto: ${FormatoCantidadInventario.formatear(totalStock, producto)}",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                            color = EstiloApple.textoSecundario,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    VerticalDivider(
                        color = EstiloApple.bordeTarjeta,
                        thickness = 0.5.dp,
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(vertical = 12.dp)
                    )

                    // Vencimiento del lote
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val colorPista = EstiloApple.fondoPista
                        Box(
                            modifier = Modifier.size(44.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokePx = 4.dp.toPx()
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
                                if (fraccionVence > 0f) {
                                    drawArc(
                                        color = colorAnilloVence,
                                        startAngle = -90f,
                                        sweepAngle = 360f * fraccionVence,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                    )
                                }
                            }
                            Text(
                                text = textoDiasVence,
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = EstiloApple.textoTitulo,
                                maxLines = 1
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "VENCIMIENTO",
                                style = EstiloApple.tituloColumna.copy(fontSize = 10.sp),
                                color = EstiloApple.textoMuted
                            )
                            Text(
                                text = lote.vencimiento.ifBlank { "Sin fecha" },
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = EstiloApple.textoTitulo,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    diasRestantes == null -> "Corregir fecha"
                                    diasRestantes < 0 -> "Caducado"
                                    diasRestantes == 0 -> "Vence hoy"
                                    else -> "En $diasRestantes días"
                                },
                                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                                color = colorAnilloVence,
                                maxLines = 1
                            )
                        }
                    }

                    VerticalDivider(
                        color = EstiloApple.bordeTarjeta,
                        thickness = 0.5.dp,
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(vertical = 12.dp)
                    )

                    // Costo y precio de venta
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "COSTO UNITARIO",
                            style = EstiloApple.tituloColumna.copy(fontSize = 10.sp),
                            color = EstiloApple.textoMuted
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (hayCosto) MonedaHelper.formatearSimple(costoUnitario) else "Sin costo",
                                style = EstiloApple.cifra.copy(
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (hayCosto) EstiloApple.textoTitulo else EstiloApple.ambar,
                                maxLines = 1
                            )
                            if (margenUnitario != null) {
                                val esPositivo = margenUnitario >= 0.0
                                val colorMargen = if (esPositivo) EstiloApple.verde else EstiloApple.rojo
                                Text(
                                    text = "${if (esPositivo) "+" else ""}${String.format(Locale.US, "%.0f", margenUnitario)}%",
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = colorMargen
                                )
                            }
                        }
                        Text(
                            text = if (hayPrecio) "Venta ${MonedaHelper.formatearSimple(precioUnitario)}" else "Sin precio de venta",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                            color = EstiloApple.textoSecundario,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 3. Ficha de trazabilidad del lote
            Surface(
                color = EstiloApple.fondoPista.copy(alpha = 0.40f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    FilaDatoLoteBento(
                        icono = FeatherIcons.Truck,
                        etiqueta = "Proveedor",
                        valor = lote.proveedorNombre.ifBlank { "Sin proveedor registrado" }
                    )
                    HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                    FilaDatoLoteBento(
                        icono = FeatherIcons.FileText,
                        etiqueta = "Documento / ingreso",
                        valor = documentoIngreso
                    )
                    HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                    FilaDatoLoteBento(
                        icono = FeatherIcons.Clock,
                        etiqueta = "Regla de salida",
                        valor = reglaSalida
                    )
                    if (lote.nroFactura.isNotBlank() || lote.condicionPago != "CONTADO" || lote.estadoPago != "PAGADO") {
                        HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                        FilaDatoLoteBento(
                            icono = FeatherIcons.CreditCard,
                            etiqueta = "Condición de pago",
                            valor = "${lote.condicionPago} · ${lote.estadoPago}"
                        )
                    }
                    if (lote.cantidadBloqueada > 0.001) {
                        HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                        val detalleBloqueo = if (lote.motivoBloqueo.isNotBlank()) {
                            "${FormatoCantidadInventario.formatear(lote.cantidadBloqueada, producto)} (${lote.motivoBloqueo})"
                        } else {
                            FormatoCantidadInventario.formatear(lote.cantidadBloqueada, producto)
                        }
                        FilaDatoLoteBento(
                            icono = FeatherIcons.AlertCircle,
                            etiqueta = "Unidades retenidas",
                            valor = detalleBloqueo,
                            colorValor = EstiloApple.ambar
                        )
                    }
                    if (lote.ventasRegistradas > 0.001) {
                        HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                        FilaDatoLoteBento(
                            icono = FeatherIcons.Package,
                            etiqueta = "Unidades vendidas",
                            valor = FormatoCantidadInventario.formatear(lote.ventasRegistradas, producto)
                        )
                    }
                    if (lote.retiroLoteActivo) {
                        HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                        FilaDatoLoteBento(
                            icono = FeatherIcons.AlertCircle,
                            etiqueta = "Motivo de retiro",
                            valor = lote.retiroLoteMotivo.ifBlank { "Retiro sanitario activo" },
                            colorValor = EstiloApple.rojo
                        )
                    }
                    if (lote.observaciones.isNotBlank()) {
                        HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                        FilaDatoLoteBento(
                            icono = FeatherIcons.MessageSquare,
                            etiqueta = "Observaciones",
                            valor = lote.observaciones
                        )
                    }
                }
            }

            if (esTabletAncho) {
                Spacer(modifier = Modifier.weight(1f))
            }

            // 4. Acción directa única sobre el lote actual (ajustes y salidas viven dentro del inspector)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BotonPastilla(
                    texto = "Configurar lote",
                    icono = FeatherIcons.Sliders,
                    principal = true,
                    onClick = { onConfigurarLote(lote) },
                    modifier = Modifier.bounceClick()
                )
            }
        }
        }
    }
}

@Composable
private fun FilaDatoLoteBento(
    icono: ImageVector,
    etiqueta: String,
    valor: String,
    colorValor: Color = EstiloApple.textoTitulo
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = EstiloApple.textoMuted,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = etiqueta,
                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                color = EstiloApple.textoSecundario
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = valor,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = colorValor,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Fila limpia y sobria de lote activo dentro del Bento Grid de Lotes.
 */
@Composable
private fun FilaLoteBentoApple(
    lote: LoteProducto,
    producto: MoldeProductos,
    dias: Int?,
    esLoteEnUso: Boolean,
    esPrioritario: Boolean,
    esVendible: Boolean,
    esSeleccionado: Boolean,
    onSeleccionar: () -> Unit
) {
    val diasVentana = ProductDetailMapper.diasAlertaVencimientoEfectivo(producto)
    val saludVenc = ProductDetailMapper.clasificarVencimientoLote(lote.vencimiento, diasVentana)
    val estaAgotado = lote.cantidad <= 0.001 && lote.cantidadBloqueada <= 0.001
    val estaVencido = saludVenc == SaludVencimientoLote.VENCIDO
    val estaPorVencer = saludVenc == SaludVencimientoLote.POR_VENCER
    val tieneBloqueo = lote.cantidadBloqueada > 0.001

    val estadoTexto = when {
        estaAgotado -> "Agotado"
        estaVencido -> "Vencido"
        tieneBloqueo && lote.cantidad <= 0.001 -> "En retención"
        tieneBloqueo -> "Retención parcial"
        dias == null -> "Sin fecha"
        estaPorVencer -> "Por vencer"
        else -> "Vigente"
    }

    val colorBadge = when {
        estaAgotado -> EstiloApple.textoMuted
        estaVencido -> EstiloApple.rojo
        tieneBloqueo || estaPorVencer -> EstiloApple.ambar
        else -> EstiloApple.verde
    }

    val motivoNoVendible = if (!esVendible) {
        VendibilidadLote.motivoNoVendible(lote, producto.precioCompra)
    } else null

    val etiquetaUnica: Pair<String, Color>? = when {
        esLoteEnUso -> "Sale primero" to EstiloApple.verde
        esPrioritario -> "Prioritario" to EstiloApple.acento
        motivoNoVendible != null -> motivoNoVendible to EstiloApple.ambar
        tieneBloqueo && lote.cantidad <= 0.001 -> "Retenido" to EstiloApple.ambar
        else -> null
    }

    val cantidadMostrada = if (lote.cantidad > 0.001) {
        FormatoCantidadInventario.formatear(lote.cantidad, producto)
    } else if (lote.cantidadBloqueada > 0.001) {
        FormatoCantidadInventario.formatear(lote.cantidadBloqueada, producto)
    } else {
        "0"
    }

    val subtituloLinea = buildList {
        add(if (lote.vencimiento.isNotBlank()) "Vence ${lote.vencimiento}" else "Sin fecha")
        if (!tieneBloqueo) add(estadoTexto)
        if (lote.costoCompraUnitario > 0.001) {
            add("Costo ${MonedaHelper.formatearSimple(lote.costoCompraUnitario)}")
        }
    }.joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (esSeleccionado) EstiloApple.acento.copy(alpha = 0.06f) else Color.Transparent)
            .clickable { onSeleccionar() }
            .padding(vertical = 11.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colorBadge.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = FeatherIcons.Package,
                contentDescription = null,
                tint = colorBadge,
                modifier = Modifier.size(17.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = lote.numero.ifBlank { "Sin código" },
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = EstiloApple.textoTitulo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                etiquetaUnica?.let { (texto, color) ->
                    Surface(
                        color = color.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = texto,
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = color,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = subtituloLinea,
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = EstiloApple.textoSecundario,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (tieneBloqueo) {
                val etiquetaRetencion = if (lote.cantidad <= 0.001) "En retención" else "Retención parcial"
                Text(
                    text = "$etiquetaRetencion · ${FormatoCantidadInventario.formatear(lote.cantidadBloqueada, producto)} retenido",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = EstiloApple.ambar,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Text(
            text = when {
                tieneBloqueo && lote.cantidad <= 0.001 -> "0 disp."
                tieneBloqueo -> "$cantidadMostrada disp."
                else -> cantidadMostrada
            },
            style = EstiloApple.cuerpo.copy(
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = EstiloApple.textoTitulo,
            maxLines = 1
        )

        Icon(
            imageVector = FeatherIcons.ChevronRight,
            contentDescription = "Ver lote",
            tint = EstiloApple.textoMuted,
            modifier = Modifier.size(16.dp)
        )
    }
}


