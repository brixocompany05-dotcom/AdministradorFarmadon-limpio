package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.TipoEstadoFarmadon
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.OperacionesEnCurso
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailMapper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario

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
 * @param movements Historial completo de movimientos de inventario / kardex.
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
    totalStock: Double,
    stockMinimo: Double,
    valorTotalInventario: Double,
    nearestExpiryLote: LoteProducto?,
    diasVencimiento: Int?,
    isPrivileged: Boolean,
    operacionesEnCurso: OperacionesEnCurso = OperacionesEnCurso(),
    movements: List<MovimientoInventario> = emptyList(),
    onVerKardexDelLote: (loteNumero: String) -> Unit = {},
    onRegistrarEntrada: () -> Unit,
    onRegistrarSalida: (LoteProducto?) -> Unit,
    onAjustarStock: (LoteProducto?) -> Unit = {},
    onVerLote: (LoteProducto) -> Unit = {},
    onDefinirPrioridad: (String?, () -> Unit) -> Unit = { _, _ -> },
    onCambiarBloqueo: (LoteProducto, Boolean, Double, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _, _ -> },
    onAnularIngreso: (LoteProducto, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _ -> },
    onCorregirVencimiento: (LoteProducto, String, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> }
) {
    // Ajustar mueve stock sin factura: solo quien opera inventario ve la acción.
    val puedeAjustar = remember { PuertaDueno.puedeOperarDinero(SessionManager.rol) }

    // 1. SSOT: Resolución canónica del lote en consumo activo (FEFO o prioridad asignada)
    val loteEnUso = remember(p.lotes, p.lotePrioritarioId, p.fefoAutomatico) {
        ProductDetailMapper.resolverLoteEnConsumo(p.lotes.values, p.lotePrioritarioId, p.fefoAutomatico)
    }

    val esPrioridadManualActiva = remember(p.lotePrioritarioId, loteEnUso) {
        loteEnUso != null && ProductDetailMapper.esLotePrioritario(loteEnUso, p.lotePrioritarioId)
    }

    val fuente = when {
        loteEnUso == null -> "Sin dispensación"
        esPrioridadManualActiva -> "Lote principal asignado"
        p.fefoAutomatico -> "Dispensación FEFO automática"
        else -> "FEFO de respaldo"
    }

    // 2. Ordenación canónica con el lote en consumo activo posicionado en primer lugar
    val ordenados = remember(p.lotes, p.lotePrioritarioId, p.fefoAutomatico) {
        ProductDetailMapper.ordenarLotesParaConsumo(p.lotes.values, p.lotePrioritarioId, p.fefoAutomatico)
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

    val conteosLotes = remember(ordenados) {
        var vig = 0
        var porV = 0
        var venc = 0
        var cuar = 0
        var agot = 0
        var todosActivos = 0

        ordenados.forEach { lote ->
            val dias = ProductDetailMapper.diasHastaVencer(lote.vencimiento)
            val tieneStock = lote.cantidad > 0.001
            val tieneBloqueo = lote.cantidadBloqueada > 0.001

            if (tieneStock || tieneBloqueo) {
                todosActivos++
            }
            if (tieneBloqueo) {
                cuar++
            }
            if (tieneStock) {
                when {
                    dias != null && dias < 0 -> venc++
                    dias != null && dias in 0..30 -> porV++
                    else -> vig++
                }
            } else if (!tieneBloqueo) {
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

    val mostrarControlesLotes = ordenados.size >= 4
    val lotesFiltrados = remember(ordenados, busquedaLote, filtroEstadoLote, tieneStockActivo, mostrarControlesLotes) {
        if (!mostrarControlesLotes) return@remember ordenados.filter { lote ->
            lote.cantidad > 0.001 || lote.cantidadBloqueada > 0.001 || !tieneStockActivo
        }
        val q = busquedaLote.trim().lowercase()
        ordenados.filter { lote ->
            val dias = ProductDetailMapper.diasHastaVencer(lote.vencimiento)
            val estaVencido = dias != null && dias < 0
            val estaPorVencer = dias != null && dias in 0..30
            val esVigente = lote.cantidad > 0.001 && (dias == null || dias > 30)
            val tieneBloqueo = lote.cantidadBloqueada > 0.001
            val tieneStock = lote.cantidad > 0.001
            val estaAgotado = !tieneStock && !tieneBloqueo

            val coincideFiltro = when (filtroEstadoLote) {
                FiltroEstadoLote.TODOS -> tieneStock || tieneBloqueo || !tieneStockActivo
                FiltroEstadoLote.VIGENTES -> esVigente
                FiltroEstadoLote.POR_VENCER -> tieneStock && estaPorVencer
                FiltroEstadoLote.VENCIDOS -> tieneStock && estaVencido
                FiltroEstadoLote.CUARENTENA -> tieneBloqueo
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
    LaunchedEffect(loteParaGestionarNumero, p.lotes) {
        val numero = loteParaGestionarNumero ?: return@LaunchedEffect
        if (p.lotes.values.none { it.numero.equals(numero, ignoreCase = true) }) {
            loteParaGestionarNumero = null
        }
    }
    val loteParaGestionar = remember(p.lotes, loteParaGestionarNumero) {
        if (loteParaGestionarNumero != null) {
            p.lotes.values.firstOrNull { it.numero == loteParaGestionarNumero }
        } else null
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
                    Box(
                        modifier = Modifier
                        .size(72.dp)
                        .background(EstiloApple.fondoPista, CircleShape),
                        contentAlignment = Alignment.Center
                        ) {
                        Icon(
                        imageVector = Icons.Outlined.Inventory2,
                        contentDescription = null,
                        tint = EstiloApple.grisIcono,
                        modifier = Modifier.size(32.dp)
                        )
                        }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Sin existencias",
                            style = EstiloApple.tituloSeccion,
                            color = FDColors.TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Este producto aún no tiene unidades ingresadas en estantería.",
                            style = EstiloApple.cuerpo.copy(color = FDColors.TextSecondary),
                            textAlign = TextAlign.Center
                        )
                    }

                    BotonPastilla(
                        texto = "Ingresar stock inicial",
                        onClick = onRegistrarEntrada,
                        icono = Icons.Default.Add,
                        principal = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .bounceClick()
                    )

                    Text(
                        text = "Para carga física sin factura. Si compraste con factura de proveedor, regístralo en Compras.",
                        style = EstiloApple.auxiliar.copy(color = FDColors.TextTertiary),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            // PANELES DE TRABAJO: en tablet van lado a lado; en teléfono se apilan
        // para que ninguna columna quede aplastada (R18/R22).
        val panelTabla: @Composable (Modifier) -> Unit = { modificadorPanel ->
            // PANEL IZQUIERDO: TABLA DE LOTES
            Surface(
                modifier = modificadorPanel,
                shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, FDColors.Border)
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    val conStock = ordenados.filter { it.cantidad > 0.001 || it.cantidadBloqueada > 0.001 }

                    BarraAccionesLotes(
                        totalLotes = if (conStock.isNotEmpty()) conStock.size else ordenados.size,
                        puedeAjustar = puedeAjustar,
                        onAjustarStock = { onAjustarStock(loteEnUso) },
                        onRegistrarEntrada = onRegistrarEntrada,
                        onRegistrarSalida = { onRegistrarSalida(loteEnUso) }
                    )

                    if (!tieneStockActivo) {
                        Surface(
                            color = FDColors.Warning.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                            border = BorderStroke(0.5.dp, FDColors.Warning.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .background(FDColors.Warning.copy(alpha = 0.16f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Inventory2,
                                        contentDescription = null,
                                        tint = FDColors.Warning,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Text(
                                    text = "Existencias activas agotadas. Mostrando historial de lotes registrados.",
                                    style = EstiloApple.cuerpoPequeno.copy(color = FDColors.Warning),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (mostrarControlesLotes) {
                        BarraBusquedaYFiltrosLotes(
                            busqueda = busquedaLote,
                            onBusquedaChange = { busquedaLote = it },
                            filtroSeleccionado = filtroEstadoLote,
                            onFiltroChange = { filtroEstadoLote = it },
                            conteos = conteosLotes,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                        )
                    }

                    CabeceraTablaLotes()
                    HorizontalDivider(color = FDColors.Border, thickness = 1.dp)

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
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "No hay lotes con existencias activas.",
                                    style = FDType.BodySmall,
                                    color = FDColors.TextTertiary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            items(lotesFiltrados, key = { "lote|${it.loteId.ifBlank { it.numero }}" }) { lote ->
                                val isAct = lote == loteEnUso
                                val dias = ProductDetailMapper.diasHastaVencer(lote.vencimiento)
                                val (tipoBadge, textoEstado) = when {
                                    lote.cantidad <= 0.001 && lote.cantidadBloqueada <= 0.001 -> TipoEstadoFarmadon.NEUTRO to "Agotado"
                                    lote.cantidadBloqueada > 0.001 && lote.cantidad <= 0.001 -> TipoEstadoFarmadon.ALERTA to "Cuarentena"
                                    lote.cantidadBloqueada > 0.001 -> TipoEstadoFarmadon.ALERTA to "Cuarentena parcial"
                                    dias == null -> TipoEstadoFarmadon.NEUTRO to "Sin fecha"
                                    dias < 0 -> TipoEstadoFarmadon.PELIGRO to "Vencido"
                                    dias <= 30 -> TipoEstadoFarmadon.ALERTA to "Vence $dias d"
                                    else -> TipoEstadoFarmadon.EXITO to "Vigente"
                                }
                                val esPri = ProductDetailMapper.esLotePrioritario(lote, p.lotePrioritarioId)

                                val isSeleccionado = loteParaGestionarNumero != null && lote.numero.equals(loteParaGestionarNumero, ignoreCase = true)

                                FilaLoteItem(
                                    lote = lote,
                                    isAct = isAct,
                                    isSeleccionado = isSeleccionado,
                                    esPri = esPri,
                                    tipoBadge = tipoBadge,
                                    textoEstado = textoEstado,
                                    p = p,
                                    onSeleccionarLote = { loteParaGestionarNumero = lote.numero },
                                    onGestionarLote = { loteParaGestionarNumero = lote.numero },
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }
                    }
                }
            }
        }

        // PANEL COMPLETO DESAHOGADO ESTILO APPLE PRO
        panelTabla(Modifier.fillMaxSize())

        // Scrim suave estilo macOS / iPadOS
        AnimatedVisibility(
            visible = loteParaGestionar != null,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.12f))
                    .clickable { loteParaGestionarNumero = null }
            )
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
            if (loteParaGestionar != null) {
                InspectorGestionLote(
                    lote = loteParaGestionar,
                    p = p,
                    loteEnUso = loteEnUso,
                    isPrivileged = isPrivileged,
                    operacionesEnCurso = operacionesEnCurso,
                    onDefinirPrioridad = onDefinirPrioridad,
                    onCambiarBloqueo = onCambiarBloqueo,
                    onAnularIngreso = onAnularIngreso,
                    onCorregirVencimiento = onCorregirVencimiento,
                    onRegistrarSalida = onRegistrarSalida,
                    onCerrar = { loteParaGestionarNumero = null },
                    modifier = Modifier
                        .fillMaxHeight()
                        .widthIn(min = 400.dp, max = 440.dp)
                        .clickable(enabled = false) {}
                )
            }
        }
        }
    }
}
