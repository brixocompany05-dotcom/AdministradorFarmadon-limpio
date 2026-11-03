package com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailMapper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.ContenidoAnulacionInline
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.ContenidoCuarentenaInline
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.ContenidoFicha
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.ContenidoHistorialLote

@Composable
internal fun ContenidoEstadoPremium(
    producto: MoldeProductos,
    loteSeleccionado: LoteProducto?,
    onSeleccionarLote: (LoteProducto?) -> Unit,
    vistaLote: String,
    onCambiarVistaLote: (String) -> Unit,
    isPrivileged: Boolean,
    movimientos: List<MovimientoInventario>,
    onDefinirPrioridad: (String?, () -> Unit) -> Unit,
    onCambiarBloqueo: (LoteProducto, Boolean, Double, String, (Result<Unit>) -> Unit) -> Unit,
    onAnularIngreso: (LoteProducto, String, (Result<Unit>) -> Unit) -> Unit,
    onCorregirVencimiento: (LoteProducto, String, String, (Result<Unit>) -> Unit) -> Unit,
    s: MedidaAdaptativa,
    onCerrar: () -> Unit = {}
) {
    val loteEfectivo = loteSeleccionado ?: remember(producto.lotes) {
        val disponibles = producto.lotes.values.filter { it.cantidad > 0.001 || it.cantidadBloqueada > 0.001 }
        ProductDetailMapper.ordenarLotesParaConsumo(disponibles, if (producto.fefoAutomatico) "" else producto.lotePrioritarioId).firstOrNull()
    }

    if (loteEfectivo != null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
            ) {
                DetalleDeEstadoLote(
                    producto = producto,
                    lote = loteEfectivo,
                    vistaActual = vistaLote,
                    onCambiarVista = onCambiarVistaLote,
                    onCerrar = onCerrar,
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
    } else {
        EmptyStatePanel(
            mensaje = "No hay lote disponible para gestionar.",
            s = s
        )
    }
}

@Composable
internal fun DetalleDeEstadoLote(
    producto: MoldeProductos,
    lote: LoteProducto,
    vistaActual: String,
    onCambiarVista: (String) -> Unit,
    onCerrar: () -> Unit,
    isPrivileged: Boolean,
    movimientos: List<MovimientoInventario>,
    onDefinirPrioridad: (String?, () -> Unit) -> Unit,
    onCambiarBloqueo: (LoteProducto, Boolean, Double, String, (Result<Unit>) -> Unit) -> Unit,
    onAnularIngreso: (LoteProducto, String, (Result<Unit>) -> Unit) -> Unit,
    onCorregirVencimiento: (LoteProducto, String, String, (Result<Unit>) -> Unit) -> Unit,
    s: MedidaAdaptativa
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
                esControlado = producto.clasificacionControl.uppercase() in listOf(
                    "PSICOTROPICO", "CONTROLADO", "ESTUPEFACIENTE", "ESTUPEFACIENTES",
                    "RECETA_MEDICA", "ANTIBIOTICO"
                ) || producto.requiereReceta
            )
        }
    }
}

@Composable
internal fun EmptyStatePanel(mensaje: String, s: MedidaAdaptativa) {
    Box(Modifier.fillMaxSize().padding(s.padScreenH), contentAlignment = Alignment.Center) {
        Text(mensaje, style = FDType.BodySmall, color = FDColors.TextTertiary, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun SeleccionarLote(
    lotes: List<LoteProducto>,
    seleccionadoNumero: String?,
    onSeleccionar: (LoteProducto) -> Unit,
    s: MedidaAdaptativa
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
                    textAlign = TextAlign.Center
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

/**
 * Estado del lote en pantalla propia: una sola tarea, sin pestañas ni mezcla.
 *
 * La persona llega desde la ficha tocando un lote ("Ver" o "Gestionar lote")
 * y encuentra directo la ficha del lote con su historial, cuarentena,
 * prioridad y anulación. Volver regresa a la ficha del producto.
 *
 * @param producto Ficha del producto dueño de los lotes.
 * @param loteInicial Lote que se muestra primero (el tocado en la ficha).
 * @param isPrivileged Verdadero si puede gestionar sin restricción.
 * @param movimientos Historial real para el historial del lote.
 * @param onDefinirPrioridad Marca o quita el lote principal.
 * @param onCambiarBloqueo Pone o saca de cuarentena.
 * @param onAnularIngreso Anula el ingreso del lote.
 * @param onCorregirVencimiento Corrige la fecha de vencimiento.
 * @param onVolver Vuelve a la ficha.
 */
@Composable
fun WorkspaceEstadoDelLote(
    producto: MoldeProductos,
    loteInicial: LoteProducto?,
    isPrivileged: Boolean,
    movimientos: List<MovimientoInventario>,
    onDefinirPrioridad: (String?, () -> Unit) -> Unit,
    onCambiarBloqueo: (LoteProducto, Boolean, Double, String, (Result<Unit>) -> Unit) -> Unit,
    onAnularIngreso: (LoteProducto, String, (Result<Unit>) -> Unit) -> Unit,
    onCorregirVencimiento: (LoteProducto, String, String, (Result<Unit>) -> Unit) -> Unit,
    onVolver: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()
    var loteSeleccionado by remember(loteInicial) { mutableStateOf(loteInicial) }
    var vistaLote by remember { mutableStateOf("FICHA") }
    var mensajeAvisoLote by remember { mutableStateOf<String?>(null) }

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
        } else if (loteVivo != sel) {
            loteSeleccionado = loteVivo
        }
    }

    /**
     * Vuelve un nivel dentro del estado del lote: de la sub-vista a la ficha,
     * de la ficha a la lista (si entró sin lote fijo) y de ahí a la ficha.
     */
    fun volverUnNivel() {
        when {
            vistaLote != "FICHA" -> vistaLote = "FICHA"
            else -> onVolver()
        }
    }

    Column(modifier.fillMaxSize().background(FDColors.Background)) {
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
                        "Estado del lote",
                        style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp),
                        color = FDColors.TextTertiary
                    )
                    Text(
                        producto.nombre,
                        style = FDType.Heading3.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            loteSeleccionado?.let { sel ->
                Surface(
                    color = FDColors.Primary.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(100.dp),
                    border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.25f))
                ) {
                    Text(
                        "Lote ${sel.numero.ifBlank { "—" }}",
                        style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black),
                        color = FDColors.Primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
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

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            color = FDColors.Surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.5.dp, FDColors.Border)
        ) {
            Box(Modifier.fillMaxSize()) {
                ContenidoEstadoPremium(
                    producto = producto,
                    loteSeleccionado = loteSeleccionado,
                    onSeleccionarLote = { loteSeleccionado = it; vistaLote = "FICHA" },
                    vistaLote = vistaLote,
                    onCambiarVistaLote = { vistaLote = it },
                    isPrivileged = isPrivileged,
                    movimientos = movimientos,
                    onDefinirPrioridad = onDefinirPrioridad,
                    onCambiarBloqueo = onCambiarBloqueo,
                    onAnularIngreso = onAnularIngreso,
                    onCorregirVencimiento = onCorregirVencimiento,
                    s = s,
                    onCerrar = { volverUnNivel() }
                )
            }
        }
    }
}
