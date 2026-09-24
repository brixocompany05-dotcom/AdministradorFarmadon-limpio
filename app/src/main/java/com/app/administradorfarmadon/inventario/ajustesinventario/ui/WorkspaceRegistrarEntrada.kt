@file:Suppress("DEPRECATION")

package com.app.administradorfarmadon.inventario.ajustesinventario.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.ajustesinventario.logica.AjusteInventarioViewModel
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleFisico
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.ContenidoAnulacionInline
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.ContenidoCuarentenaInline
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.ContenidoDevolucionInline
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.ContenidoFicha
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.ContenidoHistorialLote
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailMapper

/**
 * PUERTA ÚNICA de lotes y movimientos. Todo lo que le pasa al stock o al lote vive aquí:
 *  1 · ENTRAR (compra → Compras; o no compra: muestra/regalo/sobrante/primera carga)
 *  2 · SALIR  (devolver al proveedor con documento; o daño/pérdida/error de conteo)
 *  3 · ESTADO (prioridad FEFO, cuarentena, anular ingreso) del lote seleccionado
 */
@Composable
fun WorkspaceRegistrarEntrada(
    producto: MoldeProductos,
    ajusteInventarioViewModel: AjusteInventarioViewModel,
    loteInicial: LoteProducto? = null,
    isPrivileged: Boolean = false,
    movimientos: List<com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario> = emptyList(),
    onVolver: () -> Unit,
    onDefinirPrioridad: (String?, () -> Unit) -> Unit = { _, _ -> },
    onCorregirVencimiento: (LoteProducto, String, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onCambiarBloqueo: (LoteProducto, Boolean, Double, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _, _ -> },
    onRegistrarDevolucion: (LoteProducto, Double, String, String, String, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _, _, _, _ -> },
    onRegistrarCanje: (LoteProducto, Double, String, String, String, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _, _, _, _ -> },
    onAnularIngreso: (LoteProducto, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()
    val estado by ajusteInventarioViewModel.state.collectAsState()

    var grupo by remember { mutableStateOf("ENTRADA") } 
    var loteSeleccionado by remember { mutableStateOf<LoteProducto?>(loteInicial) }
    var vistaLote by remember { mutableStateOf("FICHA") }
    var enDevolucion by remember { mutableStateOf(false) }
    var mensajeAvisoLote by remember { mutableStateOf<String?>(null) }

    val onSeleccionarLoteInterno: (LoteProducto?) -> Unit = { loteSeleccionado = it; vistaLote = "FICHA" }

    LaunchedEffect(loteInicial) {
        if (loteInicial != null) {
            grupo = "ESTADO"
            loteSeleccionado = loteInicial
            vistaLote = "FICHA"
        }
    }

    // BLINDAJE DE CARRERAS Y CERO ESTADO OBSOLETO:
    // Si otro usuario/caja agota el lote o lo retira en tiempo real, se expulsa el
    // panel de inmediato sin permitir interactuar con datos fantasma o viejos (R14).
    LaunchedEffect(producto.lotes) {
        val sel = loteSeleccionado ?: return@LaunchedEffect
        val loteVivo = producto.lotes.values.firstOrNull { l ->
            (sel.loteId.isNotBlank() && l.loteId.equals(sel.loteId, true)) ||
            l.numero.trim().equals(sel.numero.trim(), true)
        }
        if (loteVivo == null || (loteVivo.cantidad <= 0.001 && loteVivo.cantidadBloqueada <= 0.001)) {
            mensajeAvisoLote = "El lote ${sel.numero} se acaba de agotar o fue retirado en otra terminal."
            loteSeleccionado = null
            vistaLote = "FICHA"
            enDevolucion = false
        } else if (loteVivo != sel) {
            loteSeleccionado = loteVivo
        }
    }

    LaunchedEffect(estado.mostrandoDialogo) {
        if (!estado.mostrandoDialogo && estado.producto != null) {
            ajusteInventarioViewModel.reiniciar()
        }
    }

    fun volverUnNivel() {
        if (estado.procesando || estado.exito) return
        when {
            estado.mostrandoDialogo -> ajusteInventarioViewModel.cerrar()
            grupo == "SALIDA" && enDevolucion -> enDevolucion = false
            grupo == "ESTADO" && vistaLote != "FICHA" -> vistaLote = "FICHA"
            grupo == "ESTADO" && loteSeleccionado != null -> loteSeleccionado = null
            else -> onVolver()
        }
    }

    val lotesConStock = remember(producto.lotes) {
        producto.lotes.values.filter { it.cantidad > 0.001 || it.cantidadBloqueada > 0.001 }.sortedByDescending { it.cantidad }
    }
    val tieneStockActivo = lotesConStock.isNotEmpty()

    LaunchedEffect(tieneStockActivo) {
        if (!tieneStockActivo && (grupo == "SALIDA" || grupo == "ESTADO")) {
            grupo = "ENTRADA"
            loteSeleccionado = null
            enDevolucion = false
        }
    }

    val pasoActual = when {
        estado.mostrandoDialogo -> if (grupo == "ENTRADA") "1 · Algo entró" else "2 · Algo sale"
        grupo == "ENTRADA" -> "1 · Registro de Entrada"
        grupo == "SALIDA" && enDevolucion -> "2 · Devolver al proveedor"
        grupo == "SALIDA" -> "2 · Registro de Salida"
        else -> "3 · Estado del lote"
    }

    Column(modifier.fillMaxSize().background(FDColors.Background)) {
        // CABECERA (Enterprise Standard)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = s.padScreenH, vertical = s.padCard),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(s.xs)) {
                IconButton(onClick = { volverUnNivel() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = FDColors.TextPrimary)
                }
                Column {
                    Text(
                        pasoActual,
                        style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp),
                        color = FDColors.TextTertiary
                    )
                    Text(
                        producto.nombre,
                        style = FDType.Heading3.copy(fontSize = s.textSubtitle.value.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                color = FDColors.Primary.copy(alpha = 0.08f),
                shape = FDShapes.Full,
                border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.25f))
            ) {
                val empaqueProducto = (producto.empaque.ifBlank { producto.unidadBase }).ifBlank { "und" }
                val disp = producto.stockDisponibleFisico
                val dispStr = if (disp % 1.0 == 0.0) disp.toInt().toString() else String.format(java.util.Locale.US, "%.2f", disp).trimEnd('0').trimEnd('.')
                val bloqTotal = lotesConStock.sumOf { it.cantidadBloqueada }
                val bloqStr = if (bloqTotal % 1.0 == 0.0) bloqTotal.toInt().toString() else String.format(java.util.Locale.US, "%.2f", bloqTotal).trimEnd('0').trimEnd('.')
                val textoStock = if (bloqTotal > 0.001) "Stock actual: $dispStr $empaqueProducto ($bloqStr en cuarentena)" else "Stock actual: $dispStr $empaqueProducto"
                Text(
                    textoStock,
                    style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black),
                    color = FDColors.Primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
        
        HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f), thickness = 0.5.dp)

        mensajeAvisoLote?.let { aviso ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = s.padScreenH, vertical = 6.dp),
                color = FDColors.WarningSubtle,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.WarningAmber, null, tint = FDColors.Warning, modifier = Modifier.size(18.dp))
                        Text(
                            aviso,
                            style = FDType.Caption.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = FDColors.TextPrimary)
                        )
                    }
                    IconButton(onClick = { mensajeAvisoLote = null }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Close, "Cerrar aviso", tint = FDColors.TextSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        Row(Modifier.fillMaxSize()) {
            // SIDEBAR SaaS MINIMALISTA (Background-Integrated)
            Surface(
                modifier = Modifier.width(196.dp).fillMaxHeight(),
                color = FDColors.Background, // Mismo color que la cabecera para integración total
                border = BorderStroke(0.dp, Color.Transparent)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ItemSidebarSaaS("1 · Entrar", Icons.Default.LocalShipping, grupo == "ENTRADA", habilitado = true) {
                        if (!estado.procesando && !estado.exito) { grupo = "ENTRADA"; enDevolucion = false }
                    }
                    ItemSidebarSaaS(
                        titulo = "2 · Salir",
                        icono = Icons.Default.DeleteOutline,
                        seleccionado = grupo == "SALIDA",
                        habilitado = tieneStockActivo,
                        badge = if (!tieneStockActivo) "Sin stock" else null
                    ) {
                        if (!estado.procesando && !estado.exito && tieneStockActivo) { grupo = "SALIDA"; enDevolucion = false }
                    }
                    ItemSidebarSaaS(
                        titulo = "3 · Estado del lote",
                        icono = Icons.Default.Lock,
                        seleccionado = grupo == "ESTADO",
                        habilitado = tieneStockActivo,
                        badge = if (!tieneStockActivo) "Sin lotes" else null
                    ) {
                        if (!estado.procesando && !estado.exito && tieneStockActivo) { grupo = "ESTADO"; vistaLote = "FICHA" }
                    }
                }
            }

            // ESPACIO DE TRABAJO (SaaS Workspace - Sin bordes internos redundantes)
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                color = FDColors.Surface,
                shape = RoundedCornerShape(topStart = 16.dp), // Solo redondeo en la esquina interna
                border = BorderStroke(0.dp, Color.Transparent)
            ) {
                Box(Modifier.fillMaxSize()) {
                    when {
                        estado.mostrandoDialogo -> {
                            DialogoAjusteInventario(
                                producto = producto,
                                procesando = estado.procesando,
                                mensajeError = estado.mensajeError,
                                exito = estado.exito,
                                onReintentar = { ajusteInventarioViewModel.reintentar() },
                                direccionInicial = if (grupo == "ENTRADA") "ENTRADA" else "SALIDA",
                                onDismiss = { ajusteInventarioViewModel.cerrar() },
                                onRegistrarEntrada = { lote, venc, cant, tipo, motivo ->
                                    ajusteInventarioViewModel.registrarEntrada(producto, lote, venc, cant, tipo, motivo)
                                },
                                onRegistrarSalida = { lote, cant, tipo, motivo ->
                                    ajusteInventarioViewModel.registrarSalida(producto, lote, cant, tipo, motivo)
                                }
                            )
                        }

                        grupo == "ENTRADA" -> ContenidoEntradaPremium(
                            producto = producto,
                            ajusteInventarioViewModel = ajusteInventarioViewModel,
                            loteInicial = loteSeleccionado,
                            exito = estado.exito,
                            procesando = estado.procesando,
                            mensajeError = estado.mensajeError,
                            onReintentar = { ajusteInventarioViewModel.reintentar() },
                            s = s
                        )

                        grupo == "SALIDA" && enDevolucion -> {
                            val lote = loteSeleccionado
                            if (lote == null) {
                                EmptyStatePanel(mensaje = "Este producto no tiene lotes con stock para devolver.", s = s)
                            } else {
                                ContenidoDevolucionInline(
                                    product = producto,
                                    lote = lote,
                                    onVolver = { loteSeleccionado = null },
                                    onDismissDrawer = { loteSeleccionado = null; enDevolucion = false },
                                    onRegistrarDevolucion = onRegistrarDevolucion,
                                    onRegistrarCanje = onRegistrarCanje
                                )
                            }
                        }

                        grupo == "SALIDA" && !tieneStockActivo -> {
                            EmptyStatePanel(
                                mensaje = "Este producto aún no tiene existencias físicas para registrar salidas o mermas.",
                                s = s
                            )
                        }

                        grupo == "SALIDA" -> ContenidoSalidaPremium(
                            producto = producto,
                            ajusteInventarioViewModel = ajusteInventarioViewModel,
                            loteInicial = loteSeleccionado,
                            exito = estado.exito,
                            procesando = estado.procesando,
                            mensajeError = estado.mensajeError,
                            onReintentar = { ajusteInventarioViewModel.reintentar() },
                            onIrADevolucion = { lote ->
                                loteSeleccionado = lote ?: loteSeleccionado ?: lotesConStock.firstOrNull()
                                enDevolucion = true
                            },
                            s = s
                        )

                        grupo == "ESTADO" && !tieneStockActivo -> {
                            EmptyStatePanel(
                                mensaje = "Este producto no tiene lotes registrados. Para gestionar vencimientos, prioridades o cuarentena, primero debes ingresar mercadería.",
                                s = s
                            )
                        }

                        grupo == "ESTADO" -> ContenidoEstadoPremium(
                            producto = producto,
                            loteSeleccionado = loteSeleccionado,
                            onSeleccionarLote = onSeleccionarLoteInterno,
                            vistaLote = vistaLote,
                            onCambiarVistaLote = { vistaLote = it },
                            isPrivileged = isPrivileged,
                            movimientos = movimientos,
                            onDefinirPrioridad = onDefinirPrioridad,
                            onCambiarBloqueo = onCambiarBloqueo,
                            onAnularIngreso = onAnularIngreso,
                            onCorregirVencimiento = onCorregirVencimiento,
                            s = s
                        )
            }
        }
    }
}
    }
}

@Composable
private fun ItemSidebarSaaS(
    titulo: String,
    icono: ImageVector,
    seleccionado: Boolean,
    habilitado: Boolean = true,
    badge: String? = null,
    onClick: () -> Unit
) {
    Surface(
        onClick = { if (habilitado) onClick() },
        color = if (seleccionado) FDColors.Primary.copy(alpha = 0.08f) else Color.Transparent,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                icono,
                null,
                tint = when {
                    !habilitado -> FDColors.TextTertiary.copy(alpha = 0.35f)
                    seleccionado -> FDColors.Primary
                    else -> FDColors.TextTertiary
                },
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = titulo,
                modifier = Modifier.weight(1f),
                style = FDType.Label.copy(
                    fontSize = 12.sp,
                    fontWeight = if (seleccionado) FontWeight.Black else FontWeight.SemiBold
                ),
                color = when {
                    !habilitado -> FDColors.TextTertiary.copy(alpha = 0.35f)
                    seleccionado -> FDColors.Primary
                    else -> FDColors.TextSecondary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (badge != null) {
                Surface(
                    color = FDColors.SurfaceElevated,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(0.5.dp, FDColors.Border)
                ) {
                    Text(
                        text = badge,
                        style = FDType.Caption.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextTertiary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ContenidoEstadoPremium(
    producto: MoldeProductos,
    loteSeleccionado: LoteProducto?,
    onSeleccionarLote: (LoteProducto?) -> Unit,
    vistaLote: String,
    onCambiarVistaLote: (String) -> Unit,
    isPrivileged: Boolean,
    movimientos: List<com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario>,
    onDefinirPrioridad: (String?, () -> Unit) -> Unit,
    onCambiarBloqueo: (LoteProducto, Boolean, Double, String, (Result<Unit>) -> Unit) -> Unit,
    onAnularIngreso: (LoteProducto, String, (Result<Unit>) -> Unit) -> Unit,
    onCorregirVencimiento: (LoteProducto, String, String, (Result<Unit>) -> Unit) -> Unit,
    s: com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
) {
    val lotesConStock = remember(producto.lotes, producto.lotePrioritarioId, producto.fefoAutomatico) {
        ProductDetailMapper.ordenarLotesParaConsumo(
            producto.lotes.values.filter { it.cantidad > 0.001 || it.cantidadBloqueada > 0.001 },
            if (producto.fefoAutomatico) "" else producto.lotePrioritarioId
        )
    }

    // Selección automática si solo hay uno
    LaunchedEffect(lotesConStock) {
        if (lotesConStock.size == 1 && loteSeleccionado == null) {
            onSeleccionarLote(lotesConStock.first())
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val esAncho = maxWidth >= 720.dp
        if (esAncho) {
            Row(Modifier.fillMaxSize()) {
                // MASTER: Lista de Lotes
                Column(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                        .padding(s.padScreenH),
                    verticalArrangement = Arrangement.spacedBy(s.gapMedium)
                ) {
                    Text("LOTES CON STOCK", style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp), color = FDColors.TextTertiary)
                    Text(
                        "Historial, cuarentena, prioridad de consumo o anulación.",
                        style = FDType.Caption.copy(fontSize = 10.5.sp),
                        color = FDColors.TextTertiary
                    )
                    if (lotesConStock.isEmpty()) {
                        Text("No hay lotes disponibles", style = FDType.BodySmall, color = FDColors.TextTertiary)
                    } else {
                        TablaLotesAnimada(
                            lotes = lotesConStock,
                            seleccionadoNumero = loteSeleccionado?.numero,
                            onSeleccionar = { numero -> lotesConStock.firstOrNull { it.numero == numero }?.let(onSeleccionarLote) },
                            s = s,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                
                VerticalDivider(color = FDColors.Border.copy(alpha = 0.4f), thickness = s.separatorH)
                
                // DETAIL: Panel de Gestión
                Box(Modifier.weight(0.58f).fillMaxHeight()) {
                    if (loteSeleccionado != null) {
                        DetalleDeEstadoLote(
                            producto = producto,
                            lote = loteSeleccionado,
                            vistaActual = vistaLote,
                            onCambiarVista = onCambiarVistaLote,
                            onCerrar = { /* Master-Detail: se queda abierto el último */ },
                            isPrivileged = isPrivileged,
                            movimientos = movimientos,
                            onDefinirPrioridad = onDefinirPrioridad,
                            onCambiarBloqueo = onCambiarBloqueo,
                            onAnularIngreso = onAnularIngreso,
                            onCorregirVencimiento = onCorregirVencimiento,
                            s = s
                        )
                    } else {
                        EmptyStatePanel(
                            mensaje = "Selecciona un lote a la izquierda para gestionar su estado.",
                            s = s
                        )
                    }
                }
            }
        } else {
            // MODO ESTRECHO: Secuencial
            if (loteSeleccionado == null) {
                SeleccionarLote(
                    lotes = lotesConStock,
                    seleccionadoNumero = null,
                    onSeleccionar = onSeleccionarLote,
                    s = s
                )
            } else {
                DetalleDeEstadoLote(
                    producto = producto,
                    lote = loteSeleccionado,
                    vistaActual = vistaLote,
                    onCambiarVista = onCambiarVistaLote,
                    onCerrar = { onSeleccionarLote(null) }, 
                            isPrivileged = isPrivileged,
                            movimientos = movimientos,
                            onDefinirPrioridad = onDefinirPrioridad,
                            onCambiarBloqueo = onCambiarBloqueo,
                            onAnularIngreso = onAnularIngreso,
                            onCorregirVencimiento = onCorregirVencimiento,
                            s = s
                        )
            }
        }
    }
}

@Composable
private fun DetalleDeEstadoLote(
    producto: MoldeProductos,
    lote: LoteProducto,
    vistaActual: String,
    onCambiarVista: (String) -> Unit,
    onCerrar: () -> Unit,
    isPrivileged: Boolean,
    movimientos: List<com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario>,
    onDefinirPrioridad: (String?, () -> Unit) -> Unit,
    onCambiarBloqueo: (LoteProducto, Boolean, Double, String, (Result<Unit>) -> Unit) -> Unit,
    onAnularIngreso: (LoteProducto, String, (Result<Unit>) -> Unit) -> Unit,
    onCorregirVencimiento: (LoteProducto, String, String, (Result<Unit>) -> Unit) -> Unit,
    s: com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
) {
    when (vistaActual) {
        "HISTORIAL" -> ContenidoHistorialLote(
            lote = lote,
            movimientos = movimientos,
            onVolver = { onCambiarVista("FICHA") },
            onDismissDrawer = onCerrar
        )
        "CUARENTENA" -> ContenidoCuarentenaInline(
            product = producto,
            lote = lote,
            onVolver = { onCambiarVista("FICHA") },
            onDismissDrawer = onCerrar,
            onCambiarBloqueo = onCambiarBloqueo
        )
        "ANULACION" -> ContenidoAnulacionInline(
            product = producto,
            lote = lote,
            onVolver = { onCambiarVista("FICHA") },
            onDismissDrawer = onCerrar,
            onAnularLote = onAnularIngreso
        )
        else -> {
            val diasVenc = ProductDetailMapper.diasHastaVencer(lote.vencimiento)
            val colorVenc = ProductDetailMapper.colorVencimiento(diasVenc)
            ContenidoFicha(
                product = producto,
                lote = lote,
                fefoAutomatico = producto.fefoAutomatico,
                esEsteElLotePrioritario = producto.lotePrioritarioId.isNotBlank() &&
                    (producto.lotePrioritarioId.equals(lote.loteId, true) || producto.lotePrioritarioId.equals(lote.numero, true)),
                onDefinirPrioridad = { marcar, alTerminar ->
                    onDefinirPrioridad(if (marcar) lote.loteId.ifBlank { lote.numero } else null) { alTerminar() }
                },
                onCorregirVencimiento = { nuevo, motivo, alTerminar ->
                    onCorregirVencimiento(lote, nuevo, motivo, alTerminar)
                },
                isPrivileged = isPrivileged,
                onDismiss = onCerrar,
                onAbrirCuarentena = { onCambiarVista("CUARENTENA") },
                onAbrirHistorial = { onCambiarVista("HISTORIAL") },
                onAbrirAnulacion = { onCambiarVista("ANULACION") },
                diasVencimiento = diasVenc,
                colorVencimiento = colorVenc,
                estaEnCuarentena = lote.cantidadBloqueada > 0,
                esRefrigerado = producto.temperaturaAlmacenamiento == "REFRIGERACION",
                esControlado = producto.clasificacionControl.uppercase() in listOf("PSICOTROPICO", "CONTROLADO", "ESTUPEFACIENTE") || producto.requiereReceta
            )
        }
    }
}

@Composable
private fun EmptyStatePanel(mensaje: String, s: com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa) {
    Box(Modifier.fillMaxSize().padding(s.padScreenH), contentAlignment = Alignment.Center) {
        Text(mensaje, style = FDType.BodySmall, color = FDColors.TextTertiary, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ContenidoEntradaPremium(
    producto: MoldeProductos,
    ajusteInventarioViewModel: AjusteInventarioViewModel,
    loteInicial: LoteProducto?,
    exito: Boolean,
    procesando: Boolean,
    mensajeError: String?,
    onReintentar: () -> Unit,
    s: com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
) {
    // Formulario de entrada sin compra integrado totalmente en el Workspace.
    // Usamos direccionInicial = "ENTRADA" porque ya estamos en la pestaña de entrada.
    Box(Modifier.fillMaxSize()) {
        DialogoAjusteInventario(
            producto = producto,
            direccionInicial = "ENTRADA",
            loteEntradaInicial = loteInicial,
            exito = exito,
            procesando = procesando,
            mensajeError = mensajeError,
            onReintentar = onReintentar,
            onDismiss = { /* In-place workspace */ },
            onRegistrarEntrada = { lote, venc, cant, tipo, motivo ->
                ajusteInventarioViewModel.registrarEntrada(producto, lote, venc, cant, tipo, motivo)
            },
            onRegistrarSalida = { lote, cant, tipo, motivo ->
                ajusteInventarioViewModel.registrarSalida(producto, lote, cant, tipo, motivo)
            }
        )
    }
}

@Composable
private fun ContenidoSalidaPremium(
    producto: MoldeProductos,
    ajusteInventarioViewModel: AjusteInventarioViewModel,
    loteInicial: LoteProducto?,
    exito: Boolean,
    procesando: Boolean,
    mensajeError: String?,
    onReintentar: () -> Unit,
    onIrADevolucion: (LoteProducto?) -> Unit,
    s: com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
) {
    // Formulario de salida sin documento (merma/pérdida/error) integrado.
    // Si elige "Devolución", se le redirige al flujo formal.
    Box(Modifier.fillMaxSize()) {
        DialogoAjusteInventario(
            producto = producto,
            direccionInicial = "SALIDA",
            loteSalidaInicial = loteInicial,
            exito = exito,
            procesando = procesando,
            mensajeError = mensajeError,
            onReintentar = onReintentar,
            onDismiss = { /* In-place workspace */ },
            onRegistrarEntrada = { lote, venc, cant, tipo, motivo ->
                ajusteInventarioViewModel.registrarEntrada(producto, lote, venc, cant, tipo, motivo)
            },
            onRegistrarSalida = { lote, cant, tipo, motivo ->
                ajusteInventarioViewModel.registrarSalida(producto, lote, cant, tipo, motivo)
            },
            onMotivoEspecialClick = { tipo, lote ->
                if (tipo == "DEVOLUCION") onIrADevolucion(lote)
            }
        )
    }
}

@Composable
private fun SeleccionarLote(
    lotes: List<LoteProducto>,
    seleccionadoNumero: String?,
    onSeleccionar: (LoteProducto) -> Unit,
    s: com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(s.padScreenH),
        verticalArrangement = Arrangement.spacedBy(s.gapMedium),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(1f))
        Text("3 · Estado y Trazabilidad de Lote", style = FDType.Heading3.copy(fontSize = 17.sp, fontWeight = FontWeight.Black), color = FDColors.TextPrimary)
        Text("Toca un lote con stock para cambiar su prioridad o estado.", style = FDType.BodySmall.copy(fontSize = 13.sp), color = FDColors.TextSecondary)

        if (lotes.isEmpty()) {
            Surface(
                color = FDColors.Warning.copy(alpha = 0.1f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.3f))
            ) {
                Text(
                    "Este producto no tiene lotes con stock disponible en este momento.",
                    modifier = Modifier.padding(24.dp),
                    style = FDType.Body.copy(color = FDColors.Warning, fontWeight = FontWeight.Bold),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        } else {
            TablaLotesAnimada(
                lotes = lotes,
                seleccionadoNumero = seleccionadoNumero,
                onSeleccionar = { numero -> lotes.firstOrNull { it.numero.equals(numero, true) }?.let(onSeleccionar) },
                s = s,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.weight(1.2f))
    }
}
